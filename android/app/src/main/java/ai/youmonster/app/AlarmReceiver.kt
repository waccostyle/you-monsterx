package ai.youmonster.app

import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import java.util.Calendar

/**
 * you MONSTER — AlarmReceiver.
 *
 * Tar emot AlarmManager-utslag och visar en högprioriterad notis med
 * full-screen intent, så alarmet syns och ljuder även med låst skärm.
 */
class AlarmReceiver : BroadcastReceiver() {

    companion object {
        const val CHANNEL_ID = "youmonster_alarms"
        const val CHANNEL_NAME = "you MONSTER alarm"

        fun ensureChannel(ctx: Context) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val nm = ctx.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
                if (nm.getNotificationChannel(CHANNEL_ID) == null) {
                    val ch = NotificationChannel(
                        CHANNEL_ID,
                        CHANNEL_NAME,
                        NotificationManager.IMPORTANCE_HIGH
                    ).apply {
                        description = "Fasta, vatten, medicin, cardio"
                        enableVibration(true)
                        enableLights(true)
                    }
                    nm.createNotificationChannel(ch)
                }
            }
        }
    }

    override fun onReceive(context: Context, intent: Intent) {
        ensureChannel(context)
        val label = intent.getStringExtra("label") ?: "you MONSTER"
        val id = intent.getIntExtra("id", 1)

        val open = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val contentPi = PendingIntent.getActivity(
            context, id, open,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notif = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
            .setContentTitle("you MONSTER")
            .setContentText(label)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setAutoCancel(true)
            .setContentIntent(contentPi)
            .setFullScreenIntent(contentPi, true)
            .setVibrate(longArrayOf(200, 100, 200, 100, 400))
            .build()

        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        nm.notify(id, notif)
    }
}

/**
 * Hjälpklass som sätter riktiga systemalarm via AlarmManager.
 */
object AlarmScheduler {

    /** Sätt ett alarm på ett klockslag (idag eller imorgon om tiden passerat). */
    fun setAt(ctx: Context, hour: Int, minute: Int, label: String): Boolean {
        return try {
            val am = ctx.getSystemService(Context.ALARM_SERVICE) as AlarmManager
            val cal = Calendar.getInstance().apply {
                set(Calendar.HOUR_OF_DAY, hour)
                set(Calendar.MINUTE, minute)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
                if (timeInMillis <= System.currentTimeMillis()) add(Calendar.DAY_OF_YEAR, 1)
            }
            val id = (System.currentTimeMillis() % Int.MAX_VALUE).toInt()
            val pi = pending(ctx, id, label)
            schedule(am, cal.timeInMillis, pi)
            true
        } catch (e: Exception) {
            false
        }
    }

    /** Sätt ett alarm N minuter framåt. */
    fun setIn(ctx: Context, minutes: Int, label: String): Boolean {
        return try {
            val am = ctx.getSystemService(Context.ALARM_SERVICE) as AlarmManager
            val trigger = System.currentTimeMillis() + minutes * 60_000L
            val id = (System.currentTimeMillis() % Int.MAX_VALUE).toInt()
            val pi = pending(ctx, id, label)
            schedule(am, trigger, pi)
            true
        } catch (e: Exception) {
            false
        }
    }

    private fun pending(ctx: Context, id: Int, label: String): PendingIntent {
        val intent = Intent(ctx, AlarmReceiver::class.java).apply {
            putExtra("label", label)
            putExtra("id", id)
        }
        return PendingIntent.getBroadcast(
            ctx, id, intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private fun schedule(am: AlarmManager, triggerAt: Long, pi: PendingIntent) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && !am.canScheduleExactAlarms()) {
            // Ingen exakt-alarm-rättighet: inexact (kan dröja några minuter)
            am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pi)
        } else {
            am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pi)
        }
    }
}
