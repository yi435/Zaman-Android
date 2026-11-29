# Zaman

A local-first native Android study timer and offline study companion built with Kotlin, Jetpack Compose, Room, and Preferences DataStore. No accounts, no `INTERNET` permission, no ads, no analytics, and no mandatory AI service.

## Features

- **Focus Timer (`Focus` tab)**
  - The first launch opens an open-ended **Focus** clock at `00:00`. Start in one tap, take a timed break, or use the full-screen clock.
  - **Pomodoro** and **Countdown** are available from the same screen. Edit their durations there for one session or save the timing as a default or preset. The default Pomodoro is `25/5/15` minutes with a long break every four focus blocks.
  - Pause, resume, reset, finish early, skip break, and stop cycle controls.
  - Persistent timer state across backgrounding, screen lock, process death, and device reboot using monotonic `elapsedRealtime` anchors plus boot-count/wall-clock fallback.
  - Completion alarms (`SCHEDULE_EXACT_ALARM` with automatic inexact fallback), optional completion notifications, and fast Save/Discard completion drafts with optional subject reuse, topic, and notes.
- **Statistics, History & Subjects (`Stats` tab)**
  - Local calendar-range statistics (**Today**, **This week**, **This month**, **All time**) using half-open local calendar boundaries and Monday week starts.
  - Daily and weekly activity charts, subject breakdown (including Unassigned), completed vs. total counts, and average saved session length.
  - Full session history with manual entry, metadata/timing editing (preserving exact timestamps/durations unless explicitly changed), and individual deletion.
  - Subject management (create, rename, delete with `ON DELETE SET NULL` preserving historical sessions).
- **Offline Study Planner (`Stats` → `Planner`)**
  - Local deterministic study-block planner matching your supplied minute budget and active timing rhythm, with optional saved subject and chapter/section distribution.
  - Recent and weekly accountability summary derived directly from saved Room sessions (empty history, recent gap, and active week guidance).
  - Clean `StudyCompanionProvider` domain interface backed by `LocalStudyCompanionProvider` (no network or API keys).
- **Settings & Data Ownership (`Settings` tab)**
  - Editable base Pomodoro/countdown defaults, optional auto-start break / next focus, and named local timer presets (create, select, edit, delete) without disturbing an active or paused timer.
  - Persistent **Dark** (first-launch default), **Light**, and **System** theme modes, contrast-safe accent palettes (`Indigo`, `Emerald`, `Amber`, `Rose`), and optional foreground-only keep-screen-on while running.
  - Persistent completion sound choices (`System Default`, `Gentle Chime`, `Soft Bell`, `Silent`) and independent vibration toggle mapped to stable Android notification channels.
  - Explicit user-directed **Export JSON** via Android's Storage Access Framework (`CreateDocument`, `schemaVersion = 1`) and confirmed **Erase Study Data** (preserves app preferences).

## Tech Stack & Versions

Pinned in `gradle/libs.versions.toml` and `app/build.gradle.kts`:

- **Gradle Wrapper**: `9.4.1`
- **Android Gradle Plugin (AGP)**: `9.1.1`
- **Kotlin / Compose Compiler**: `2.2.10` (`org.jetbrains.kotlin.plugin.compose`)
- **KSP**: `2.3.6`
- **SDK**: `compileSdk = 35`, `targetSdk = 35`, `minSdk = 26`, Java `17`
- **UI**: Jetpack Compose BOM `2026.03.01` (Material 3, Icons Extended), Navigation Compose `2.9.7`, Activity Compose `1.10.1`, Lifecycle `2.9.4`
- **Persistence**: Room `2.8.5` (SQLite, schema `v1` exported to `app/schemas/`), Preferences DataStore `1.1.7`
- **Async & Tests**: Kotlinx Coroutines `1.10.2`, JUnit `4.13.2`

## Opening & Building in Android Studio

1. Open the project root in Android Studio. On the Fedora test host it is `/home/zakariae/TIMER-APP`. Install Android SDK Platform 35 and select a compatible Gradle JDK. Verification used Android Studio's bundled JBR 25.
2. Let Gradle sync using the bundled wrapper (`./gradlew`).
3. Select the `app` run configuration and a target device (such as `Pixel_7_API_35`), then click **Run** or **Build > Build Bundle(s) / APK(s) > Build APK(s)**.

## Building & Testing from the Command Line

Run from the repository root with your host JDK and Android SDK paths:

```bash
JAVA_HOME="$HOME/Applications/android-studio/jbr" \
ANDROID_HOME="$HOME/Android/Sdk" \
./gradlew testDebugUnitTest assembleDebug --no-daemon
```

Artifacts produced:
- Debug APK: `app/build/outputs/apk/debug/app-debug.apk`
- Unit test report: `app/build/reports/tests/testDebugUnitTest/index.html`

## Running on Pixel 7 (Android 15, API 35, x86_64) Emulator

If the AVD is missing, open **SDK Manager** and install **Android SDK Platform 35**, **Android SDK Build-Tools**, **Android SDK Platform-Tools**, and **Android Emulator**. In **Device Manager**, choose **Create Virtual Device**, select **Pixel 7**, and download the **Android 15 / API 35 Google APIs x86_64** system image. Name the profile `Pixel_7_API_35`.

Start the profile in Device Manager or run this command from a terminal.

```bash
"$HOME/Android/Sdk/emulator/emulator" -avd Pixel_7_API_35
```

Use `adb devices -l` to find the emulator serial. Replace `emulator-5554` below if your device has a different serial. Run the install command from the project root.

```bash
ADB="$HOME/Android/Sdk/platform-tools/adb"
"$ADB" devices -l
"$ADB" -s emulator-5554 install -r app/build/outputs/apk/debug/app-debug.apk
"$ADB" -s emulator-5554 shell am start -W -n com.studytimer.app/.MainActivity
```

## Documentation & Owner Learning Exercise

- [`MY_LEARNING_TASK.md`](MY_LEARNING_TASK.md) — Self-contained guide to implement the reserved **Weekly Study-Goal Progress Calculator** (`domain/learning/WeeklyGoalProgressCalculator.kt`).
- [`LEARNING_MAP.md`](LEARNING_MAP.md) — Package-by-package codebase map and data-flow walkthrough.
- [`ARCHITECTURE.md`](ARCHITECTURE.md) — Timer state machine, dual-clock recovery, Room/DataStore contracts, notification channels, and Companion/export design.
- [`PRIVACY.md`](PRIVACY.md) — Exact local data storage, offline manifest/backup rules, export scope, and deletion semantics.
- [`TESTING.md`](TESTING.md) — Independent build and Pixel 7 API 35 emulator QA records.
- [`CHANGELOG.md`](CHANGELOG.md) — Chronological milestone summary.
