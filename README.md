# Zaman (Offline Android Study Timer)

A local-first native Android study timer (`applicationId = com.studytimer.app`) built with Kotlin, Jetpack Compose, Room, and Preferences DataStore. No accounts, no `INTERNET` permission, no ads, no analytics, and no mandatory AI service.

## Features

- **Reading Room Focus Clock (`Focus`, center tab)**
  - Opens on a quiet, centered open-ended **Focus** count-up (`00:00`, backed by persistent stopwatch timing) with optional manual timed breaks (`1–60` min) that pause focus accumulation without adding break minutes to saved study sessions.
  - One-tap mode switching to **Pomodoro** (`25/5/15`, long break every 4 focus blocks) and **Custom Countdown** (`1–240` min), with inline duration editors directly on the timer screen and explicit **This session only** (mode-scoped, process-death-safe) vs. **Save as Default / Preset** choices.
  - Persistent timer state across backgrounding, screen lock, process death, and device reboot using monotonic `elapsedRealtime` anchors plus boot-count/wall-clock fallback, exact alarms (`SCHEDULE_EXACT_ALARM` with automatic inexact fallback), and completion notifications.
  - **Opt-in Session Saving & Draft Inbox**: Completed and finished study sessions wait in the labeled **Drafts** inbox bell until you open, save (with optional subject, inline **+ New subject** creation, topic, and notes), or discard them. Active and paused study segments expose both plain **Finish** and explicit **Finish & Save**.
  - **Full-Screen Clock**: Labeled **Full Screen** entry action hiding bottom and system bars (`Back` to exit, zero state reset), tap-to-reveal controls, 4 bundled SIL OFL 1.1 clock fonts (`Editorial Serif`, `Instrument Mono`, `Modern Sans`, `Soft Geometric`), 5 built-in contrast-verified backgrounds (`Warm Ink`, `Pure Black`, `Espresso`, `Midnight`, `Forest`), optional local photo import (`OpenDocument`), and an accessible **Keep screen on while running** switch.
- **Stats, Study Goals, History & Subjects (`Stats` tab)**
  - Plain **Total**, saved **Sessions**, and **Average** KPIs across **Today**, **This week**, **This month**, and **All time** using half-open local calendar boundaries and Monday week starts.
  - **Study Goals**: Accessible from one top **Study Goals** button on Stats. Set hours/minutes targets per subject for **1 day**, **7 days**, **1 month**, **3 months**, or **Custom days (1–365)** counted from exact creation time to the same local clock time later (DST/month-end safe, stored with a time-zone-stable end timestamp; legacy 7-day goals preserved on upgrade). Matches saved sessions by completion time (excluding drafts) and allows creating a fresh goal after expiry without deleting ended results.
  - Set an optional **Daily Target** from **Study Goals** and track progress from all of today's saved sessions. The **Today** view shows progress when the target is enabled.
  - **Study Activity** shows hourly data for Today, daily data for This week, daily or weekly bars for This month, and weekly or monthly data for All time. History includes mode filters and **Log a session** supports a calendar and typed dates.
- **Trimmed Settings, Global Transitions & Alert Controls (`Settings` tab)**
  - **Timer Transitions (global)**: `Auto-start breaks` and `Auto-start next focus` switches near the top of Settings apply globally across all presets and modes once toggled (preserving upgraded users' prior preset/base flags until explicitly changed). Natural Pomodoro transitions stay intact, open-ended Focus timed breaks auto-resume the same count-up when enabled, and natural Countdown completions can auto-start the configured short break and transfer to open-ended Focus after the break when auto-next is on. Explicit **Finish** always stops cleanly; delayed recovery never fabricates catch-up sessions.
  - **Notifications & Alarms** status and controls near the top of Settings. Expand the active timer notification for **Pause**, **Resume**, or **Finish** as applicable. On Android devices that support picture-in-picture, press Home from an active full-screen clock to keep it visible. Enable **Start sessions in Full Screen** in Appearance to open the full-screen clock when you start a timer.
  - **Alert Sound & Vibration**: Audible previews for built-in tones (`Default`, `Chime`, `Soft Bell`) and optional local audio import (`OpenDocument`, zero broad storage permissions) stored privately under `filesDir/custom_sounds/` and played via non-exported `FileProvider` (`${applicationId}.soundprovider`) through revisioned notification channels (`timer_completions_custom_v{rev}_[vib|novib]`) while preserving all prior built-in channels and visual notifications.
  - **Appearance**: Dark (first-launch default), Light, and live System theme modes with 8 WCAG-verified accents (`Amber`, `Terracotta`, `Sage`, `Emerald`, `Indigo`, `Slate`, `Plum`, `Rose`).
  - **Backup & Data** offers **Save Backup**, **Restore Backup**, and **Erase Study Data**. The portable JSON backup includes saved records, goals, local settings, presets, and supported custom media. Restore previews the file contents and asks before replacing local study data.
  - Pomodoro and Countdown have completely independent preset collections, active selections, editors, and base resets directly inside their respective Focus duration sheets (old mixed v1 presets materialize automatically into both collections on upgrade; shared breaks use saved Pomodoro break duration).

## Tech Stack & Versions

Pinned in `gradle/libs.versions.toml` and `app/build.gradle.kts`:

- **Gradle Wrapper**: `9.4.1` | **AGP**: `9.1.1` | **Kotlin / Compose Compiler**: `2.2.10` | **KSP**: `2.3.6`
- **SDK**: `compileSdk = 35`, `targetSdk = 35`, `minSdk = 26`, Java `17`
- **UI**: Jetpack Compose BOM `2026.03.01` (Material 3, Icons Extended), Navigation Compose `2.9.7`, Activity Compose `1.10.1`, Lifecycle `2.9.4`
- **Persistence**: Room `2.8.5` (`study_timer.db`, schema `v1` exported to `app/schemas/`), Preferences DataStore `1.1.7` (`study_timer_prefs.preferences_pb`)
- **Fonts**: Bundled SIL OFL 1.1 static fonts (`STIX Two Text`, `Liberation Mono`, `Cantarell`, `Comfortaa`; licenses in `LICENSES/`)
- **Async & Tests**: Kotlinx Coroutines `1.10.2`, JUnit `4.13.2`

## Opening & Building in Android Studio

1. Open `/home/zakariae/TIMER-APP` in Android Studio (JDK 17+ / bundled JBR, Android SDK Platform 35 installed).
2. Let Gradle sync using the bundled wrapper (`./gradlew`).
3. If no Android 15 emulator exists yet, open **Device Manager > Create Virtual Device**, choose **Pixel 7**, and pick a **Google APIs x86_64** system image for **Android 15 (API 35)**.
4. Select the `app` run configuration and click **Run** or **Build > Build APK(s)**.

## Building & Testing from the Command Line

```bash
JAVA_HOME="$HOME/Applications/android-studio/jbr" \
ANDROID_HOME="$HOME/Android/Sdk" \
./gradlew testDebugUnitTest assembleDebug --no-daemon
```

Artifacts produced:
- Debug APK: `app/build/outputs/apk/debug/app-debug.apk`
- Unit test report: `app/build/reports/tests/testDebugUnitTest/index.html`

## Running on Pixel 7 (Android 15, API 35, x86_64) Emulator

```bash
"$HOME/Android/Sdk/emulator/emulator" -avd Pixel_7_API_35
```

Check your connected device serial with `adb devices -l` (replace `emulator-5554` if yours differs), install with `-r` to preserve existing local data, and launch `MainActivity`:

```bash
ADB="$HOME/Android/Sdk/platform-tools/adb"
"$ADB" devices -l
"$ADB" -s emulator-5554 install -r app/build/outputs/apk/debug/app-debug.apk
"$ADB" -s emulator-5554 shell am start -W -n com.studytimer.app/.MainActivity
```

## Installing on a Physical Android Phone (Android 8.0+ / minSdk 26)

1. Confirm your phone runs **Android 8.0 (API 26) or newer** and enable **Developer options > USB debugging** (or transfer the built APK to the phone and allow **Install unknown apps** for your file manager).
2. Build the debug APK:
   ```bash
   JAVA_HOME="$HOME/Applications/android-studio/jbr" \
   ANDROID_HOME="$HOME/Android/Sdk" \
   ./gradlew assembleDebug --no-daemon
   ```
   Output APK: `app/build/outputs/apk/debug/app-debug.apk`.
3. Connect the phone over USB, confirm it appears in `adb devices -l`, and install over USB with `-d -r` (or pass `-s "$SERIAL"` if more than one USB device is connected):
   ```bash
   ADB="$HOME/Android/Sdk/platform-tools/adb"
   "$ADB" devices -l
   "$ADB" -d install -r app/build/outputs/apk/debug/app-debug.apk
   ```
4. **Preserving local study data across updates**: Always install future updates built with the **same signing key** (for example, the same local debug keystore with `adb -d install -r`). Before switching signing keys, changing phones, or uninstalling, save a portable backup via **Settings > Backup & Data > Save Backup** (`zaman-backup-YYYY-MM-DD.json`, `schemaVersion = 2`) and restore it on the target install via **Settings > Backup & Data > Restore Backup** (validates the file up front, previews counts, and replaces local data cleanly on confirmation).

## Documentation & Owner Learning Exercise

- [`MY_LEARNING_TASK.md`](MY_LEARNING_TASK.md) — Self-contained guide to implement the reserved **Weekly Study-Goal Progress Calculator** (`domain/learning/WeeklyGoalProgressCalculator.kt`).
- [`LEARNING_MAP.md`](LEARNING_MAP.md) — Package-by-package codebase map and data-flow walkthrough.
- [`ARCHITECTURE.md`](ARCHITECTURE.md) — Timer state machine, dual-clock recovery, Room/DataStore contracts, notification channels, and bounded overrides.
- [`PRIVACY.md`](PRIVACY.md) — Stored fields/locations, offline manifest/backup rules, export scope, and deletion semantics.
- [`TESTING.md`](TESTING.md) — Independent build and Pixel 7 API 35 emulator QA records.
- [`NOTIFICATIONS.md`](NOTIFICATIONS.md) — Notification behavior, device checks, and a phone test walkthrough.
- [`CHANGELOG.md`](CHANGELOG.md) — Chronological milestone summary.
