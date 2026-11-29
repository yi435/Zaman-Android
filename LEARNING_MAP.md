# Codebase Learning Map

A guided map of `/home/zakariae/TIMER-APP` showing where every responsibility lives and how data flows through the app.

## 1. High-Level Architecture

The app uses a single `:app` Gradle module with strict **unidirectional data flow** and a **framework-free `domain/` package**:

```
Compose UI (ui/)  ──commands──▶  ViewModels (ui/)  ──suspend calls──▶  Repositories (data/repository/)
      ▲                                                                        │
      │ StateFlow<UiState>                                                     ▼
      └──────────────────────────  Room Flows & DataStore Flows  ◀──  Domain Engine / Calculators (domain/)
                                                                               │
                                                                               ▼
                                                                 Android OS (AlarmManager / Notifications / SAF)
```

- **Hard invariant**: `app/src/main/java/com/studytimer/app/domain/` has **zero `android.*` imports**. Every state transition, validator, stats calculation, companion planner, and JSON exporter is deterministic and JVM-testable without an emulator.

---

## 2. Directory & File Map

### Build & Manifest
- `gradle/libs.versions.toml` — Central dependency and plugin version catalog.
- `app/build.gradle.kts` — Android application configuration (`minSdk 26`, `targetSdk 35`, Compose, KSP, Room schema export).
- `app/src/main/AndroidManifest.xml` — Permissions, `MainActivity`, broadcast receivers (`TimerAlarmReceiver`, `TimerBootReceiver`, `ExactAlarmPermissionReceiver`), and `allowBackup="false"`.
- `app/src/main/res/xml/backup_rules.xml` & `data_extraction_rules.xml` — Cloud backup and device-transfer exclusions.
- `app/src/main/res/raw/chime_gentle.wav` & `bell_soft.wav` — Bundled offline completion tones.
- `app/schemas/com.studytimer.app.data.db.StudyTimerDatabase/1.json` — Exported Room v1 schema snapshot.

### Pure Kotlin Domain (`app/src/main/java/com/studytimer/app/domain/`)
- `model/TimerModels.kt` — Core timer enums/models (`TimerMode`, `TimerPhase`, `TimerStatus`, `ActiveTimerState`, `CompletionDraft`, `StudySession`, `Subject`, `ClockSample`).
- `model/TimerPresetModels.kt` — `TimerConfig`, `TimerPreset`, `TimerPreferencesSnapshot`, and `effectivePolicy`.
- `model/AppearanceModels.kt` — `ThemeMode`, `AccentPalette`, `AppearanceSettings`, and `shouldKeepScreenOn(...)`.
- `model/AlertModels.kt` — `CompletionSound`, `AlertSettings`, `AlertChannelResolver` (stable channel IDs & `/raw/<name>` URIs).
- `timer/TimerEngine.kt` — Pure state machine `(ActiveTimerState, TimerCommand, ClockSample, TimerPolicy) -> EngineResult` including dual-clock recovery, reboot clamping, and bounded catch-up.
- `validation/StudyDataValidator.kt` — Input validation for subjects, manual sessions, and exact-timing-preserving session edits.
- `validation/TimerPresetValidator.kt` — Preset/base config validation and DataStore codec (`TimerPresetCodec`).
- `stats/StudyStatisticsCalculator.kt` — Calendar-range statistics (`Today`, `This week`, `This month`, `All time`), Monday week start, DST-safe buckets, subject breakdown, and chart scroll anchor calculation.
- `companion/StudyCompanionProvider.kt` — `StudyCompanionProvider` interface and offline `LocalStudyCompanionProvider` (exact-budget study planner + real-session accountability summary).
- `export/StudyDataExporter.kt` — Versioned UTF-8 JSON archive serializer (`schemaVersion = 1`).
- `learning/WeeklyGoalProgressCalculator.kt` — **Your reserved learning exercise** + independent `computeActualWeeklyMinutes(...)`.

### Data & Android OS Integration (`app/src/main/java/com/studytimer/app/data/`)
- `db/Entities.kt`, `db/Daos.kt`, `db/StudyTimerDatabase.kt` — Room v1 tables (`active_timer_state`, `completion_drafts`, `study_sessions`, `subjects`) and DAOs.
- `prefs/UserPreferencesRepository.kt` — Preferences DataStore (`study_timer_prefs`) for base timer settings, presets, theme/accent/keep-screen-on, alert sound/vibration, and last selected subject.
- `os/ClockProvider.kt` — Supplies `ClockSample(wallClockMs, elapsedRealtimeMs, bootCount)`.
- `os/AlarmScheduler.kt` — `AlarmManager` `ELAPSED_REALTIME_WAKEUP` exact scheduling with `SecurityException` inexact fallback.
- `os/TimerNotificationHelper.kt` — Notification channel creation (never resets user overrides) and completion notification posting.
- `os/TimerReceivers.kt` — Broadcast receivers for fired alarms, `BOOT_COMPLETED`, `MY_PACKAGE_REPLACED`, and exact-alarm permission changes.
- `repository/TimerRepository.kt` — Serializes all timer mutations, alarm reconciliation, export snapshots, and bulk study-data erasure under a single `Mutex` + Room transactions.
- `repository/StudyHistoryRepository.kt` — CRUD operations for sessions and subjects.

### UI & Application Entry (`app/src/main/java/com/studytimer/app/`)
- `StudyTimerApplication.kt` — Manual dependency graph (no DI framework overhead); triggers cold-start timer reconciliation and notification channel setup.
- `MainActivity.kt` — Edge-to-edge system bars, theme/accent binding, live `FLAG_KEEP_SCREEN_ON` window flag lifecycle, and `StudyTimerApp` host.
- `ui/theme/Theme.kt` — Contrast-verified `StudyColors` dark/light palettes and accent tokens.
- `ui/navigation/StudyTimerApp.kt` — 4-tab bottom navigation (`Focus`, `Stats`, `Companion`, `Settings`) plus nested History and Subjects routes, and `ON_RESUME` clock/timezone refresh.
- `ui/focus/FocusViewModel.kt` & `FocusScreen.kt` — One-tap Focus experience, preset selector, countdown adjuster, and quick-save completion draft sheet.
- `ui/history/HistoryViewModel.kt`, `HistoryScreens.kt`, `StatsComponents.kt` — Stats overview, interactive charts, session history, manual entry/edit sheets, and subjects screen.
- `ui/companion/CompanionViewModel.kt` & `CompanionScreen.kt` — Local accountability summary and study-block planner.
- `ui/settings/SettingsViewModel.kt` & `SettingsScreen.kt` — Appearance, timer presets, base timing, alert controls, permissions, SAF JSON export, and confirmed bulk erase.

### Unit Tests (`app/src/test/java/com/studytimer/app/domain/`)
- `timer/TimerEngineTest.kt` — State transitions, dual-clock jumps, reboot fallback, policy non-interference, and stale/bulk-erase alarm guards.
- `validation/StudyDataValidatorTest.kt` & `TimerPresetValidatorTest.kt` — Input validation, codec round-trips, and exact timing preservation on metadata edits.
- `stats/StudyStatisticsCalculatorTest.kt` — Calendar boundaries, DST transitions, averages, unassigned subjects, and chart viewport anchoring.
- `model/AppearanceModelsTest.kt` & `AlertModelsTest.kt` — Theme resolution, keep-screen-on gating, channel IDs, and stable `/raw/<name>` URIs.
- `companion/StudyCompanionProviderTest.kt` — Budget-exact planning, short/invalid inputs, section distribution, and history summaries.
- `export/StudyDataExporterTest.kt` — Versioned JSON format, escaping, and ordering.
- `learning/WeeklyGoalProgressCalculatorTest.kt` — Weekly total verification and your learning-task tests.

---

## 3. Recommended Reading Order

1. Start with `domain/learning/WeeklyGoalProgressCalculator.kt` and `MY_LEARNING_TASK.md`.
2. Read `domain/model/TimerModels.kt` and `domain/timer/TimerEngine.kt` to see pure reducer design.
3. Trace `FocusScreen.kt` -> `FocusViewModel.kt` -> `TimerRepository.kt` -> `TimerEngine.kt` -> `Daos.kt` to see a full button-tap lifecycle.
4. Read `domain/stats/StudyStatisticsCalculator.kt` and `HistoryViewModel.kt` to see how Room flows drive calendar statistics without SQL date hacks.
5. Read `domain/companion/StudyCompanionProvider.kt` and `domain/export/StudyDataExporter.kt` for clean extension seams.


## 4. Working on the weekly goal exercise

Edit the calculator in `domain/learning/WeeklyGoalProgressCalculator.kt` and its JVM test class. If you write a separate calculator, use `StudyTimerApplication.kt` to wire it into the existing interface.

Treat changes to `TimerEngine.kt`, `TimerRepository.kt`, the Room schema, and the Android clock, alarm, and receiver adapters as separate work. Changes there can affect timer recovery, saved sessions, or completion delivery and warrant the timer suite and emulator checks in `TESTING.md`.
