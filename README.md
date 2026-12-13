# you MONSTER — Android-projekt (v4)

En fristående Android-app (Capacitor 6) som lindar in hela you MONSTER-webbappen
och kopplar in riktiga systemalarm och Health Connect.

All data sparas **lokalt i localStorage** i appens WebView, under nyckeln
`you_monster_v2026_12`. Ingen server, ingen synk, inget konto. Rensar du appens
data försvinner allt.

---

## Vad som finns i paketet

```
you-monster-android/
├── package.json                 # Capacitor-beroenden (v4.0.0)
├── capacitor.config.json        # appId ai.youmonster.app, webDir www
├── .gitignore                   # node_modules, build, keystore, local.properties
├── .github/workflows/
│   └── build-apk.yml            # bygger APK i molnet (Actions)
├── www/                         # webbappen — appens enda källa
│   ├── index.html
│   ├── manifest.json
│   └── sw.js
└── android/                     # färdigt Android Studio-projekt
    ├── settings.gradle
    ├── capacitor.settings.gradle
    ├── build.gradle
    ├── gradle.properties
    ├── gradle/wrapper/gradle-wrapper.properties
    └── app/
        ├── build.gradle         # versionCode 4 / versionName 4.0
        ├── proguard-rules.pro
        └── src/main/
            ├── AndroidManifest.xml
            ├── java/ai/youmonster/app/
            │   ├── MainActivity.kt        # registrerar pluginen
            │   ├── YouMonsterPlugin.kt    # bryggan (alarm + Health Connect)
            │   └── AlarmReceiver.kt       # notis + AlarmManager-hjälp
            └── res/
                ├── values/{strings,styles,colors}.xml
                ├── drawable/ic_launcher_foreground.xml
                └── mipmap-anydpi-v26/ic_launcher.xml
```

`android-bridge/` i zipen innehåller kopior av de tre Kotlin-filerna, för den som
vill läsa bryggan utan att gräva i Gradle-trädet. Det är samma filer som i
`android/app/src/main/java/ai/youmonster/app/`.

---

## Appens innehåll (v4)

Webbdelen är den bifogade `index.html`, orörd i stil och layout: mörkt
CRT/glitch-gränssnitt (`#0b0c10` / `#11131a` / `#161923`), neoncyan `#00f0ff`,
neonrosa `#ff3b8b`, grön `#39ff14`, monospace/terminal-känsla.

**Flikar och moduler:**

- **Fasta** — 16:8, 18:6, 20:4, Ätfönster 8h, live-timer, stopp/loggning och historik.
- **Vatten** — dagsmål från vikt (33 ml/kg), +250/+330/+500/+750 ml, ångra, nollställ, 60m-påminnelse.
- **Steg** — steg, distans, aktiva kcal, pass, +1 000/+2 500, +Incline Walk (30m), manuell siffra, ångra.
- **Meds** — Sockerfri streak + PB (dubbelklick-bekräftelse vid återställning), Koffein med 5 h halveringstid och beräknad mängd kvar vid läggdags, **Vikt** med diff & historik, **Midja** med diff/WHtR/historik, Matlåda (lager, Ät matlåda −1, +1/+3/+5, idag ätna, ångra), Protein snabb-check mot mål (vikt × 2,0 g) med ångra, Kalldusch-timer (30s/60s/2m + streak), Kreatin 5 g streak, Läggdags & Skärmstopp (−45 min).
- **Puls** — 4-trycks tap-BPM, manuell BPM-loggning, vilopuls och historik.
- **Stats / Health Connect** — synkpanel, "For Science."-sammanställning och JSON-backup.

**Ljud:** tre Web Audio-profiler — Cyber Pulse, CRT Flatline, Dual Beep — med testknapp i headern.

---

## Vad som är nytt i v4

### 1. Health Connect läser riktig data

`syncHealthConnect()` fabricerade tidigare siffror (hårdkodade 8 420 steg,
438 min sömn). Nu anropar den bryggan och läser **faktisk** data från Health
Connect. Datatyper som läses:

| Datatyp | Källa |
|---|---|
| Steg | `StepsRecord.COUNT_TOTAL` (idag) |
| Distans | `DistanceRecord.DISTANCE_TOTAL` (idag) |
| Aktiva kcal | `ActiveCaloriesBurnedRecord.ACTIVE_CALORIES_TOTAL` (idag) |
| Träningspass | `ExerciseSessionRecord` (antal idag) |
| Vikt | `WeightRecord` (senaste) |
| Muskelmassa | `LeanBodyMassRecord` (senaste) |
| BMR | `BasalMetabolicRateRecord` (senaste) |
| Puls | `HeartRateRecord` (senaste sampel) |
| Vilopuls | `RestingHeartRateRecord` (senaste) |
| Sömn | `SleepSessionRecord` (summerat från 18:00 igår) |

**Ingen kroppsfett/bodyfat** — varken läses eller visas någonstans.

I webbläsaren finns ingen Health Connect. Då visar appen rakt ut
*"Health Connect kräver Android-appen (APK)"* istället för att fylla i påhittade
siffror.

### 2. Systemalarm på alla alarmknappar

Nya knappar som sätter riktiga `AlarmManager`-alarm (ljuder med låst skärm):

| Knapp | Var | Vad den gör |
|---|---|---|
| ⏰ Alarm när fastan är klar | Fasta | räknar ut återstående minuter av valt fastefönster |
| ⏰ Systemalarm 60 min | Vatten | påminnelse om 60 min |
| ⏰ Cardio 30m / 45m / 60m | Steg | alarm när passet är klart |
| ⏰ Läggdags-alarm | Meds | alarm på inställd läggdags-tid |

Alla går genom `setSystemAlarm(hh, mm, label)` / `setSystemAlarmIn(min, label)`,
som i APK:n anropar `YouMonsterPlugin.setAlarm` / `setAlarmIn` och i webbläsaren
faller tillbaka på en toast.

---

## Bygga appen — steg för steg

> **Vill du slippa Android Studio helt?** Hoppa direkt till
> **[Bygg APK:n i molnet med GitHub Actions](#bygg-apkn-i-molnet-med-github-actions-ingen-android-studio)**.
> Den vägen kräver bara ett GitHub-konto och en webbläsare.

### 1. Förkrav

| Verktyg | Version | Not |
|---|---|---|
| **Node.js** | 18 eller 20 LTS | https://nodejs.org |
| **JDK** | 17 | Android Studio kan bunta ett eget; annars t.ex. Temurin 17 |
| **Android Studio** | senaste (Hedgehog eller nyare) | inkluderar Android SDK |

```bash
node -v       # v18.x eller v20.x
java -version # 17.x
```

### 2. Installera beroenden

```bash
cd you-monster-android
npm install
```

Hämtar `@capacitor/core`, `@capacitor/cli` och `@capacitor/android`.
`android/settings.gradle` pekar på `../node_modules/@capacitor/android/capacitor`,
så **npm install måste köras innan Gradle-sync**.

### 3. Synka webbappen in i Android-projektet

```bash
npx cap sync android
```

Kopierar `www/` in i `android/app/src/main/assets/public/` och lägger till
Capacitor-pluginen. Kör om detta **varje gång du ändrar `www/index.html`**.

### 4. Öppna i Android Studio

```bash
npx cap open android
```

Eller: Android Studio → **Open** → välj mappen `you-monster-android/android`.
Vänta på **Gradle Sync** (första gången laddar den ner Gradle 8.2 och AGP 8.2.2).
Godkänn eventuella SDK-licenser om den frågar.

### 5. Kör på telefon

1. Slå på **Utvecklarläge** + **USB-felsökning**.
2. Anslut via USB, godkänn felsökningsdialogen.
3. Välj telefonen i enhetslistan och tryck **Run ▶**.

### 6. Bygg en installerbar APK

**Debug-APK:**

```bash
cd android
./gradlew assembleDebug
```

Filen hamnar i `android/app/build/outputs/apk/debug/app-debug.apk`.

**Release-APK (signerad):** Android Studio → **Build → Generate Signed Bundle / APK
→ APK** → skapa/välj keystore → `release` → **Finish**.

> **OBS:** Projektet är statiskt kontrollerat (XML/JSON validerar, webbdelen är
> identisk med den testade webbleveransen) men **inte kompilerat här** — det finns
> ingen Android SDK i den här miljön. Första `gradlew`-körningen hos dig är det
> första riktiga bygget.

---

## Bygg APK:n i molnet med GitHub Actions (ingen Android Studio)

Projektet innehåller en färdig workflow: `.github/workflows/build-apk.yml`.
Den checkar ut repot, sätter upp JDK 17 + Node 20 + Android SDK + Gradle 8.2,
kör `npm install` och `npx cap sync android`, och bygger **både** en debug-APK
och en release-APK. Båda laddas upp som artifacts.

### 1. Skapa ett GitHub-repo

1. Gå till https://github.com/new
2. Namn t.ex. `you-monster`, välj **Private** (eller Public), klicka **Create repository**.
3. Låt sidan stå kvar — du behöver URL:en.

### 2. Ladda upp projektet

**Enklast — via webben:**

1. På den tomma reposidan: klicka **uploading an existing file**.
2. Packa upp `you-monster-android-v4.zip` på datorn.
3. Dra in **innehållet** i mappen `you-monster-android/` — alltså `package.json`,
   `capacitor.config.json`, `www/`, `android/`, `.github/` och `.gitignore`.
   > ⚠️ `.github/` och `.gitignore` är dolda filer. På macOS: `Cmd+Shift+.` i Finder.
   > Utan `.github/workflows/build-apk.yml` startar inget bygge.
4. Klicka **Commit changes**.

**Med git i terminal:**

```bash
cd you-monster-android
git init
git add -A
git commit -m "you MONSTER v4"
git branch -M main
git remote add origin https://github.com/<ditt-användarnamn>/you-monster.git
git push -u origin main
```

### 3. Starta bygget

Bygget startar **automatiskt** vid push till `main`/`master`. Manuellt:
**Actions**-fliken → **Build APK** → **Run workflow** → **Run workflow**.
Första bygget tar 5–10 minuter.

### 4. Ladda ner APK:n

1. **Actions**-fliken → klicka på den gröna körningen.
2. Scrolla ner till **Artifacts**.
3. Ladda ner **you-monster-debug-apk** (eget bruk) eller **you-monster-release-apk**
   (signerad, om secrets finns).
4. Artifacten är en `.zip` — packa upp, där ligger `.apk`-filen.

### 5. Installera på telefonen

1. Kopiera APK-filen till telefonen (USB, Drive, e-post).
2. Öppna den i filhanteraren.
3. Android frågar **"Tillåt installation från den här källan?"** → **Inställningar**
   → slå på för filhanteraren → tillbaka → **Installera**.
4. Klart. Appen heter **you MONSTER** i launcher.

> **Play Protect** kan visa "osäker app" eftersom APK:n inte kommer från Play.
> Normalt för egenbyggda appar — välj **Installera ändå**.

### 6. Signerad release-APK med keystore via GitHub Secrets

**a) Skapa keystoren** (en gång, kräver JDK):

```bash
keytool -genkeypair -v \
  -keystore release.keystore \
  -alias youmonster \
  -keyalg RSA -keysize 2048 -validity 10000 \
  -storepass DITT_LÖSENORD \
  -keypass DITT_LÖSENORD \
  -dname "CN=you MONSTER, OU=App, O=Personal, L=Stockholm, C=SE"
```

> **Spara `release.keystore` och lösenordet säkert.** Tappar du dem kan du aldrig
> uppdatera appen — du måste avinstallera och installera om med ny nyckel.

**b) Gör om keystoren till base64:**

```bash
# macOS / Linux
base64 -i release.keystore | tr -d '\n' > keystore.b64

# Windows PowerShell
[Convert]::ToBase64String([IO.File]::ReadAllBytes("release.keystore")) > keystore.b64
```

**c) Lägg in fyra secrets** i repot: **Settings → Secrets and variables → Actions
→ New repository secret**:

| Secret | Värde |
|---|---|
| `KEYSTORE_BASE64` | hela innehållet i `keystore.b64` (en enda lång rad) |
| `KEYSTORE_PASSWORD` | lösenordet du satte med `-storepass` |
| `KEY_ALIAS` | `youmonster` (aliaset från `-alias`) |
| `KEY_PASSWORD` | lösenordet du satte med `-keypass` |

Nästa bygge signerar release-APK:n automatiskt. Utan secrets byggs den ändå —
men **osignerad**, och då kan Android inte installera den.

**d) Publicera som GitHub Release (valfritt):**

```bash
git tag v4.0.0
git push origin v4.0.0
```

Då bifogas båda APK:erna releasen automatiskt — en permanent nedladdningslänk.

### Felsökning — GitHub Actions

| Problem | Orsak / lösning |
|---|---|
| Inget bygge startar | `.github/workflows/build-apk.yml` saknas (dold mapp missades) |
| `SDK location not found` | `android-actions/setup-android` ska sätta det; kolla att steget inte hoppats över |
| `Could not find :capacitor-android` | `npm install` måste köras före Gradle — det gör workflowen; kolla att `package.json` finns i repo-roten |
| Release-APK är osignerad | Secrets saknas eller har fel namn — måste vara exakt `KEYSTORE_BASE64` osv. |
| `base64: invalid input` | `keystore.b64` innehåller radbrytningar — kör `tr -d '\n'` |
| Bygget lyckas men ingen APK | Kolla **Artifacts** längst ner på körningssidan |

---

## Hur bryggorna kopplas in i webbkoden

Webbkoden anropar aldrig Android direkt. Den går via ett litet adapterobjekt
`Native` i `index.html`:

```js
const Native = {
  plugin() {
    return (window.Capacitor && window.Capacitor.Plugins
            && window.Capacitor.Plugins.YouMonster) || null;
  },
  get available() { return !!this.plugin(); },
  async setAlarm(hour, minute, label) { /* p.setAlarm({hour, minute, label}) */ },
  async setAlarmIn(minutes, label)     { /* p.setAlarmIn({minutes, label}) */ },
  async requestHealthPermission()      { /* p.requestHealthPermission() */ },
  async getHealthSnapshot()            { /* p.getHealthSnapshot() */ }
};
```

- **I webbläsaren** finns ingen `Capacitor` → `Native.available` är `false` och
  appen använder sina vanliga webbvägar.
- **I APK:n** finns `window.Capacitor.Plugins.YouMonster` → alarmknapparna går
  till `AlarmManager` och Health Connect-knappen läser riktig data.

### Metodnamn — de måste matcha exakt

| JS (`Native`) | Kotlin (`YouMonsterPlugin`) |
|---|---|
| `p.setAlarm({hour, minute, label})` | `@PluginMethod fun setAlarm(call)` |
| `p.setAlarmIn({minutes, label})` | `@PluginMethod fun setAlarmIn(call)` |
| `p.requestHealthPermission()` | `@PluginMethod fun requestHealthPermission(call)` |
| `p.getHealthSnapshot()` | `@PluginMethod fun getHealthSnapshot(call)` |

`MainActivity.kt` registrerar pluginen med `registerPlugin(YouMonsterPlugin::class.java)`
innan `super.onCreate()`, så `window.Capacitor.Plugins.YouMonster` finns när
webbkoden laddar.

### Alarm

`setSystemAlarm()` / `setSystemAlarmIn()` → `YouMonsterPlugin.setAlarm` /
`setAlarmIn` → `AlarmScheduler.setAt` / `setIn` →
`AlarmManager.setExactAndAllowWhileIdle` (eller `setAndAllowWhileIdle` om
exakt-alarm-rättighet saknas). `AlarmReceiver` visar en högprioriterad notis med
**full-screen intent**, så den syns och ljuder även med låst skärm.

### Health Connect

`syncHealthConnect()` → `Native.requestHealthPermission()` →
`Native.getHealthSnapshot()` → `YouMonsterPlugin.getHealthSnapshot`, som
aggregerar dagens siffror och läser senaste vikt/muskelmassa/BMR/puls/vilopuls
samt sömn. Allt returneras som `-1`/utelämnat när en datatyp saknas, så webbkoden
hoppar över den istället för att visa 0.

---

## Behörigheter (AndroidManifest.xml)

| Behörighet | Varför |
|---|---|
| `INTERNET` | Capacitor/WebView |
| `CAMERA` | Kamera-PPG-pulsläsaren |
| `POST_NOTIFICATIONS` | Alarmnotiser (Android 13+) |
| `SCHEDULE_EXACT_ALARM` / `USE_EXACT_ALARM` | Exakta alarm i tid |
| `USE_FULL_SCREEN_INTENT` | Alarm över låst skärm |
| `WAKE_LOCK` | Väck enheten för alarmet |
| `VIBRATE` | Vibrera vid alarm |
| `RECEIVE_BOOT_COMPLETED` | (för framtida om-schemaläggning efter omstart) |
| `ACTIVITY_RECOGNITION` | Rörelsesensor-fallback |
| `health.READ_STEPS` | Steg |
| `health.READ_DISTANCE` | Distans |
| `health.READ_ACTIVE_CALORIES_BURNED` | Aktiva kcal |
| `health.READ_EXERCISE` | Träningspass |
| `health.READ_WEIGHT` | Vikt |
| `health.READ_LEAN_BODY_MASS` | Muskelmassa |
| `health.READ_BASAL_METABOLIC_RATE` | BMR |
| `health.READ_HEART_RATE` | Puls |
| `health.READ_RESTING_HEART_RATE` | Vilopuls |
| `health.READ_SLEEP` | Sömn |

Plus `<queries>` för `com.google.android.apps.healthdata` och en `activity-alias`
med `VIEW_PERMISSION_USAGE` (Health Connects integritetsförklaring).

### Behörigheter du måste ge manuellt

- **Exakta alarm:** Android 12+ → Inställningar → Appar → you MONSTER →
  **Alarm och påminnelser** → tillåt. Utan detta fallerar alarmen till inexact.
- **Notiser:** tillåt när appen frågar första gången.
- **Health Connect:** första gången du trycker "Synka Health Connect nu" öppnas
  behörighetsdialogen. Om den inte dyker upp: installera **Health Connect** från
  Play Butik (Android 14+ har den inbyggd under Inställningar → Säkerhet och
  integritet) och ge you MONSTER läsrätt till de datatyper du vill synka.

---

## Felsökning

| Problem | Lösning |
|---|---|
| `Could not find :capacitor-android` | Kör `npm install` först, sedan Gradle Sync igen |
| `SDK location not found` | Android Studio → SDK Manager, eller sätt `sdk.dir` i `android/local.properties` |
| Alarm ljuder inte med låst skärm | Ge "Alarm och påminnelser"-rättighet + notisrättighet; kontrollera batterioptimering |
| Steg visar 0 | Health Connect har ingen stegdata, eller läsrättighet saknas |
| "Health Connect kräver Android-appen" | Du kör webbversionen — synken fungerar bara i APK:n |
| Kamera-PPG fungerar inte | Kräver kamerabehörighet; på vissa telefoner måste ficklampan vara på |
| Ändringar i `www/` syns inte | Kör `npx cap sync android` och bygg om |

---

## Integritet

- All data i `localStorage` i appens WebView — inget skickas någonstans.
- Inga analysverktyg, ingen telemetri, inga tredjeparts-SDK:er utöver Capacitor
  och Health Connect-klienten.
- Health Connect-data läses bara för att visa siffrorna i appen; inget lagras
  utanför enheten.
