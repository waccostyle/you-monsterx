package ai.youmonster.app

import android.os.Build
import androidx.health.connect.client.HealthConnectClient
import androidx.health.connect.client.permission.HealthPermission
import androidx.health.connect.client.records.ActiveCaloriesBurnedRecord
import androidx.health.connect.client.records.BasalMetabolicRateRecord
import androidx.health.connect.client.records.DistanceRecord
import androidx.health.connect.client.records.ExerciseSessionRecord
import androidx.health.connect.client.records.HeartRateRecord
import androidx.health.connect.client.records.LeanBodyMassRecord
import androidx.health.connect.client.records.RestingHeartRateRecord
import androidx.health.connect.client.records.SleepSessionRecord
import androidx.health.connect.client.records.StepsRecord
import androidx.health.connect.client.records.WeightRecord
import androidx.health.connect.client.request.AggregateRequest
import androidx.health.connect.client.request.ReadRecordsRequest
import androidx.health.connect.client.time.TimeRangeFilter
import com.getcapacitor.JSObject
import com.getcapacitor.PermissionState
import com.getcapacitor.Plugin
import com.getcapacitor.PluginCall
import com.getcapacitor.PluginMethod
import com.getcapacitor.annotation.CapacitorPlugin
import com.getcapacitor.annotation.Permission
import com.getcapacitor.annotation.PermissionCallback
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/**
 * you MONSTER — Capacitor-plugin.
 *
 * Exponerar till webbkoden (window.Capacitor.Plugins.YouMonster):
 *   setAlarm({hour, minute, label})   -> riktigt systemalarm (AlarmManager)
 *   setAlarmIn({minutes, label})      -> alarm N minuter framåt
 *   requestHealthPermission()         -> { granted: Boolean }
 *   getHealthSnapshot()               -> dagens steg, distans, kcal, pass,
 *                                        vikt, muskelmassa, BMR, puls,
 *                                        vilopuls och sömn (minuter)
 *
 * Allt returneras som -1 / null när en datatyp saknas eller inte är
 * beviljad, så webbkoden kan hoppa över den istället för att visa 0.
 */
@CapacitorPlugin(
    name = "YouMonster",
    permissions = [
        Permission(
            alias = "health",
            strings = [
                HealthPermission.getReadPermission(StepsRecord::class),
                HealthPermission.getReadPermission(DistanceRecord::class),
                HealthPermission.getReadPermission(ActiveCaloriesBurnedRecord::class),
                HealthPermission.getReadPermission(ExerciseSessionRecord::class),
                HealthPermission.getReadPermission(WeightRecord::class),
                HealthPermission.getReadPermission(LeanBodyMassRecord::class),
                HealthPermission.getReadPermission(BasalMetabolicRateRecord::class),
                HealthPermission.getReadPermission(HeartRateRecord::class),
                HealthPermission.getReadPermission(RestingHeartRateRecord::class),
                HealthPermission.getReadPermission(SleepSessionRecord::class)
            ]
        )
    ]
)
class YouMonsterPlugin : Plugin() {

    private val scope = CoroutineScope(Dispatchers.Main)

    private val healthPerms = setOf(
        HealthPermission.getReadPermission(StepsRecord::class),
        HealthPermission.getReadPermission(DistanceRecord::class),
        HealthPermission.getReadPermission(ActiveCaloriesBurnedRecord::class),
        HealthPermission.getReadPermission(ExerciseSessionRecord::class),
        HealthPermission.getReadPermission(WeightRecord::class),
        HealthPermission.getReadPermission(LeanBodyMassRecord::class),
        HealthPermission.getReadPermission(BasalMetabolicRateRecord::class),
        HealthPermission.getReadPermission(HeartRateRecord::class),
        HealthPermission.getReadPermission(RestingHeartRateRecord::class),
        HealthPermission.getReadPermission(SleepSessionRecord::class)
    )

    private fun healthClient(): HealthConnectClient? {
        return try {
            if (HealthConnectClient.getSdkStatus(context) == HealthConnectClient.SDK_AVAILABLE) {
                HealthConnectClient.getOrCreate(context)
            } else null
        } catch (e: Exception) {
            null
        }
    }

    /* ---------------- Alarm ---------------- */

    @PluginMethod
    fun setAlarm(call: PluginCall) {
        val hour = call.getInt("hour") ?: 0
        val minute = call.getInt("minute") ?: 0
        val label = call.getString("label") ?: "you MONSTER"
        AlarmReceiver.ensureChannel(context)
        val ok = AlarmScheduler.setAt(context, hour, minute, label)
        val ret = JSObject()
        ret.put("ok", ok)
        call.resolve(ret)
    }

    @PluginMethod
    fun setAlarmIn(call: PluginCall) {
        val minutes = call.getInt("minutes") ?: 0
        val label = call.getString("label") ?: "you MONSTER"
        AlarmReceiver.ensureChannel(context)
        val ok = AlarmScheduler.setIn(context, minutes, label)
        val ret = JSObject()
        ret.put("ok", ok)
        call.resolve(ret)
    }

    /* ---------------- Health Connect ---------------- */

    @PluginMethod
    fun requestHealthPermission(call: PluginCall) {
        val client = healthClient()
        if (client == null) {
            val ret = JSObject(); ret.put("granted", false); ret.put("reason", "unavailable")
            call.resolve(ret); return
        }
        if (getPermissionState("health") == PermissionState.GRANTED) {
            val ret = JSObject(); ret.put("granted", true)
            call.resolve(ret); return
        }
        requestPermissionForAlias("health", call, "healthPermCallback")
    }

    @PermissionCallback
    private fun healthPermCallback(call: PluginCall) {
        val granted = getPermissionState("health") == PermissionState.GRANTED
        val ret = JSObject(); ret.put("granted", granted)
        call.resolve(ret)
    }

    @PluginMethod
    fun getHealthSnapshot(call: PluginCall) {
        val client = healthClient()
        if (client == null) {
            val ret = JSObject(); ret.put("reason", "unavailable")
            call.resolve(ret); return
        }
        scope.launch {
            val ret = JSObject()
            try {
                val granted = client.permissionController.getGrantedPermissions()
                if (!granted.containsAll(healthPerms)) {
                    ret.put("reason", "no_permission")
                    call.resolve(ret); return@launch
                }

                val zone = ZoneId.systemDefault()
                val dayStart = LocalDate.now().atStartOfDay(zone).toInstant()
                val now = Instant.now()
                val today = TimeRangeFilter.between(dayStart, now)

                // --- Aggregerade dagssiffror ---
                val agg = client.aggregate(
                    AggregateRequest(
                        metrics = setOf(
                            StepsRecord.COUNT_TOTAL,
                            DistanceRecord.DISTANCE_TOTAL,
                            ActiveCaloriesBurnedRecord.ACTIVE_CALORIES_TOTAL
                        ),
                        timeRangeFilter = today
                    )
                )
                ret.put("steps", (agg[StepsRecord.COUNT_TOTAL] ?: 0L).toInt())
                ret.put("distanceKm", (agg[DistanceRecord.DISTANCE_TOTAL]?.inKilometers ?: 0.0))
                ret.put("activeKcal", (agg[ActiveCaloriesBurnedRecord.ACTIVE_CALORIES_TOTAL]?.inKilocalories ?: 0.0))

                // --- Träningspass idag ---
                val sessions = client.readRecords(
                    ReadRecordsRequest(
                        recordType = ExerciseSessionRecord::class,
                        timeRangeFilter = today
                    )
                )
                ret.put("workouts", sessions.records.size)

                // --- Senaste vikt / muskelmassa / BMR ---
                val weight = client.readRecords(
                    ReadRecordsRequest(
                        recordType = WeightRecord::class,
                        timeRangeFilter = TimeRangeFilter.before(now),
                        ascendingOrder = false,
                        pageSize = 1
                    )
                ).records.firstOrNull()
                if (weight != null) ret.put("weightKg", weight.weight.inKilograms)

                val lean = client.readRecords(
                    ReadRecordsRequest(
                        recordType = LeanBodyMassRecord::class,
                        timeRangeFilter = TimeRangeFilter.before(now),
                        ascendingOrder = false,
                        pageSize = 1
                    )
                ).records.firstOrNull()
                if (lean != null) ret.put("leanBodyMassKg", lean.mass.inKilograms)

                val bmr = client.readRecords(
                    ReadRecordsRequest(
                        recordType = BasalMetabolicRateRecord::class,
                        timeRangeFilter = TimeRangeFilter.before(now),
                        ascendingOrder = false,
                        pageSize = 1
                    )
                ).records.firstOrNull()
                if (bmr != null) ret.put("bmr", bmr.basalMetabolicRate.inKilocaloriesPerDay)

                // --- Vilopuls (senaste) ---
                val resting = client.readRecords(
                    ReadRecordsRequest(
                        recordType = RestingHeartRateRecord::class,
                        timeRangeFilter = TimeRangeFilter.before(now),
                        ascendingOrder = false,
                        pageSize = 1
                    )
                ).records.firstOrNull()
                if (resting != null) ret.put("restingPulse", resting.beatsPerMinute)

                // --- Senaste puls (för info) ---
                val hr = client.readRecords(
                    ReadRecordsRequest(
                        recordType = HeartRateRecord::class,
                        timeRangeFilter = TimeRangeFilter.before(now),
                        ascendingOrder = false,
                        pageSize = 1
                    )
                ).records.firstOrNull()
                if (hr != null && hr.samples.isNotEmpty()) {
                    ret.put("latestPulse", hr.samples.last().beatsPerMinute)
                }

                // --- Sömn senaste natten (summerar sessioner från 18:00 igår) ---
                val sleepStart = LocalDate.now().minusDays(1).atTime(18, 0).atZone(zone).toInstant()
                val sleep = client.readRecords(
                    ReadRecordsRequest(
                        recordType = SleepSessionRecord::class,
                        timeRangeFilter = TimeRangeFilter.between(sleepStart, now)
                    )
                )
                var sleepMs = 0L
                for (s in sleep.records) {
                    sleepMs += java.time.Duration.between(s.startTime, s.endTime).toMillis()
                }
                if (sleepMs > 0) ret.put("sleepMinutes", (sleepMs / 60000L).toInt())

                call.resolve(ret)
            } catch (e: Exception) {
                ret.put("reason", e.message ?: "error")
                call.resolve(ret)
            }
        }
    }
}
