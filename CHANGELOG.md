# Changelog

All notable prototype milestones for Study Timer (`com.studytimer.app`, `versionName 0.1.0`).

## Full-Screen Controls, Quick Pause, and Launcher Icon

- Replaced the full-screen action panel with a compact row of controls and added **Pure White** and **Ivory** clock backgrounds.
- Added opt-in **Quick Pause** in Settings and included it in portable backups.
- Shortened the **Today** activity chart’s hourly labels, removed the exact-alarm row from Settings, and added a link to the source repository.
- Updated the launcher icon using the supplied stopwatch artwork.

## Daily Study Target, Chart Ranges, and Compact Phone Layout
- Added an optional daily target under **Study Goals**. It appears in **Today** when enabled and is included in portable backups.
- Added hourly chart buckets for Today, daily buckets for This week, and weekly or monthly buckets for All time. Added a calendar to manual logging with typed-date entry retained.
- Shortened the History header, removed duplicate shortcuts and the planner entry, trimmed Settings copy, and kept full-screen pause and resume available on compact displays.

## Ongoing Timer Notification Actions, Native PiP & Active-Timer UI Discipline
- Added a separate quiet ongoing timer channel (`timer_ongoing_status`, `IMPORTANCE_LOW`, silent/no vibration, event-driven OS chronometer, zero foreground service) with `Pause` (while running), `Resume` (while paused), and `Finish` (study phases only) routed through non-exported `TimerNotificationActionReceiver` with strict `TimerActionTarget(mode, phase, generation, segmentId)` validation (`PauseTargeted`, `ResumeTargeted`, `FinishStudy`) so stale taps cannot alter another phase or session and `Finish` leaves a draft quietly while clearing the active notification.
- Added native Android Picture-in-Picture (`supportsPictureInPicture="true"`, zero overlay permission) when pressing Home from an active or paused full-screen clock (rendering a distraction-free same-state `PipClockView`), plus Settings toggles for PiP (default ON) and opt-in **Start sessions in Full Screen** across all modes (default OFF), both carried compatibly in `schemaVersion = 2` portable backups.
- Hid Pomodoro/Countdown timing and preset editing while a timer is active (`RUNNING`/`PAUSED`), consolidated preset creation to a single `+ New` route in each mode, and documented notification/PiP behavior in `NOTIFICATIONS.md`.

## Portable Local Backup & Restore (`schemaVersion = 2`)
- Added pure Kotlin versioned portable backup codec (`domain/export/ZamanBackupCodec.kt`, zero external dependencies) exporting logical subjects, exact-millisecond saved sessions with stable IDs, study goals (`v1` & `v2`), split Pomodoro & Countdown presets, global auto-start transitions, appearance & alert preferences, and bounded optional custom media (clock photo `<= 4 MB`, custom alert audio `<= 10 MB`), while excluding runtime alarm schedules, permission grants, active timer anchors, and unsaved drafts.
- Added strict up-front validation (`parseAndValidate`, 20 MB read ceiling, referential integrity, enum/bounds/base64 checks, safe fallback when custom media is omitted, backward compatibility with legacy `schemaVersion = 1` archives), media/channel pre-staging, and atomic deterministic Replace restore in `TimerRepository.restorePortableBackup(...)` so corrupt, invalid, cancelled, or failed restores leave existing data untouched.
- Placed direct **Save Backup**, **Restore Backup** (with validated count summary & Replace confirmation dialog), and **Erase Study Data** controls in a bottom **Backup & Data** card on `SettingsScreen`, removing the redundant Settings `Subjects` shortcut and separate `Data & privacy` drill-in screen.

## Separate Pomodoro and Countdown Presets
- Split Pomodoro and Countdown into independent preset collections, active selections, mode-scoped validators/codecs (`PomodoroPresetCodec`, `CountdownPresetCodec`), and Focus duration sheets/dialogs (Pomodoro exposes only focus/short/long/cadence + `Reset 25/5/15`; Countdown exposes only minutes + `Reset 30m`).
- Added idempotent `PresetSplitResolver` upgrade materialization so legacy mixed `v1` presets populate both Pomodoro and Countdown collections and preserve the prior active selection in both modes until each mode is changed individually, while keeping shared breaks sourced from saved Pomodoro break duration.
- Added a physical Android phone APK/`adb install -r` setup section (`minSdk 26` and same-key upgrade data preservation) to `README.md`.

## Flexible Study Goal Durations (Preset & Custom Days)
- Extended the single top **Study Goals** flow (`StudyGoalsSheet` + `StudyGoalEditorForm`) to support **1 day**, **7 days**, **1 month**, **3 months**, and **Custom days (1–365)** with live date-bounds preview and window-scaled numeric validation.
- New `v2` goals count from exact creation time to the same local clock time N calendar days/months later via `ZonedDateTime` (month-end clamping & DST-safe) and persist a stable `endAtWallMs` across time-zone changes; legacy `v1` 7-day goals preserve their original calendar dates and progress seamlessly.
- Editing a goal recalculates expiry from its original creation time (never from edit time), and expired goals remain visible while allowing a fresh goal for the same subject.

## Readable Stats Ranges, Activity Line Chart & History Mode Filtering
- Displayed exact local calendar range dates (`rangeDateLabel`) in Stats (e.g., `Mon, Nov 30 – Sun, Dec 6` for `This week`, `Nov 1 – Nov 30, 2026` for `This month`) so Monday–Sunday calendar-week rollovers are immediately legible.
- Fixed `Today` activity charts to show strictly today in both **Bars** and **Line** views, clipped `This month` weekly edge buckets strictly within the selected month, and added a **Bars / Line** toggle plotting accessible daily points strictly within the active range (including when switching to **Line** from weekly aggregate month bars).
- Kept one top **Study Goal** creation button (removing the duplicate lower `+ Add` and displaying the Study Goals card only when goals exist) and restyled **Log a session** to match the calm Reading Room palette.
- Added `Focus` / `Pomodoro` / `Countdown` / `Manual` badges (`HistorySessionFilter`) in Recent Sessions and a matching mode filter chip bar (`All`, `Focus`, `Pomodoro`, `Countdown`, `Manual`) in **See all** Session History.

## Trimmed Settings, Global Transitions & Custom Alert Controls
- Moved all named preset create/select/edit/delete and Base Default edit/reset (`25/5/15 · 30m`) controls into Focus mode's Pomodoro and Countdown duration sheets, removing the redundant timer preset and base duration cards from Settings.
- Reorganized Settings with global `Auto-start breaks` / `Auto-start next focus` switches (upgrade-safe nullable overrides applying across all presets once toggled) and Notification / Exact Alarm controls near the top, direct `Subjects` shortcut, and a quiet `Data & privacy` drill-in hosting Export JSON and Erase Study Data.
- Extended `TimerEngine` natural transitions: open-ended Focus timed breaks auto-resume the same count-up when enabled within live grace, and natural Countdown completion can auto-start the configured short break and transfer to count-up Focus after the break when auto-next is on — while keeping explicit Finish terminal, active anchors untouched on settings edits, and zero fabricated catch-up sessions.
- Added audible previews (`AlertSoundPreviewPlayer`) for built-in and custom alert tones, plus local audio import via SAF `OpenDocument` (`CustomSoundStorage`, non-exported `FileProvider` `${applicationId}.soundprovider`, revisioned custom notification channels `timer_completions_custom_v{rev}_[vib|novib]`, and safe fallback to default sound so visual notifications never break).

## Simplified Stats, Seven-Day Subject Goals, Full-Screen Clock & Opt-In Drafts
- Renamed displayed app label to **Zaman** (preserving `com.studytimer.app` & `study_timer.db`), added opt-in session saving with labeled **Drafts** inbox, explicit `Finish` vs `Finish & Save`, and inline `+ New subject` creation.
- Added Full-Screen Clock font styles (4 bundled SIL OFL 1.1 fonts), 5 contrast-verified backgrounds, atomic local photo import (`filesDir/clock_background.jpg`), and Keep-Screen-On control inside Full Screen.
- Simplified **Stats** to plain Total / Sessions / Average, removed the duplicate Session History card, renamed manual entry to **Log a session**, and added offline 7-day subject study goals (`subject_goals_v1`) with forward-looking creation cutoff, post-expiry replacement without deleting old results, and automatic cleanup on subject delete / bulk erase.

## Timer-First Reading Room Revision
- Re-centered first launch on a quiet open-ended **Focus** count-up (`TimerMode.STOPWATCH`), centered 3-tab navigation (`Stats · Focus · Settings`) with Study Planner accessible from `Stats`, Reading Room warm palette + bundled SIL OFL 1.1 STIX Two Text tabular numerals, immersive full-screen clock with tap-to-reveal controls and Back exit, and open-ended Focus manual timed breaks (`TimerCommand.StartOpenBreak`).
- Added inline Pomodoro and Countdown editors on Focus with explicit **This session only** vs. **Save as Default / Preset** choices.
- Bounded **This session only** overrides via mode-scoped `OneSessionOverride` persisted in DataStore (`one_session_override_v1`) and coordinated by `TimerEngine.reduceWithSessionOverride(...)`: one Pomodoro focus plus its immediate break (reverting to saved policy for the next focus, including `autoStartNextFocus`), one Countdown run, and consistent clearing across finish early, skip break, reset, stop cycle, mode switch, and bulk erase, with process-death recovery.

## Slice 5 — Local Data Ownership & Final Documentation
- Added pure Kotlin versioned UTF-8 JSON archive serializer (`domain/export/StudyDataExporter.kt`, `schemaVersion = 1`) exporting saved subjects and sessions with exact timestamps, durations, IDs, status, subject linkage, optional topic/notes, and manual-entry flag.
- Added **Settings > Data & Privacy** with user-directed SAF `CreateDocument` JSON export (no storage permissions, no temp files, explicit success/cancel/error feedback) and confirmed bulk **Erase Study Data** coordinated through `TimerRepository` mutex + Room transaction + alarm cancellation + bumped timer generation (preserving app preferences).
- Updated `CompanionViewModel` to clear any retained study plan referencing a deleted subject.
- Added `StudyDataExporterTest` and a bulk-erase queued-alarm non-resurrection test in `TimerEngineTest`.
- Added `README.md`, `PRIVACY.md`, `CHANGELOG.md`, `MY_LEARNING_TASK.md`, `LEARNING_MAP.md`, and refreshed `ARCHITECTURE.md`.

## Slice 4 — Offline Study Companion
- Added pure Kotlin `StudyCompanionProvider` interface and `LocalStudyCompanionProvider` (`domain/companion/StudyCompanionProvider.kt`) for exact-budget study-block planning, chapter/section distribution, and recent/weekly history summaries reusing `StudyStatisticsCalculator`.
- Replaced the Companion placeholder tab with `CompanionScreen` and `CompanionViewModel` (`Local • Offline` indicator, accountability summary, block planner, and non-disruptive Focus shortcut).
- Added `StudyCompanionProviderTest` covering budget math, short/invalid inputs, section distribution, and summary states.

## Slice 3C & Follow-Up — Local Alert Controls, Stable Sound URIs & Contrast Fixes
- Added persistent completion sound choices (`System Default`, `Gentle Chime`, `Soft Bell`, `Silent`) with bundled local WAV tones (`res/raw/chime_gentle.wav`, `res/raw/bell_soft.wav`) and independent vibration control mapped to stable Android notification channels (`AlertChannelResolver`).
- Switched bundled channel sound URIs to resource-name URIs (`android.resource://<pkg>/raw/<name>`) so persisted channels survive future AAPT numeric ID reassignment.
- Updated `Theme.kt` dark/light muted text tokens and Light+Emerald break accent to meet >= 4.5:1 WCAG contrast on standard surfaces.
- Added `AlertModelsTest`.

## Slice 3B — Appearance, Accents & Screen Behavior
- Added persistent **Dark** (first-launch default), **Light**, and live **System** theme modes, four contrast-safe accent palettes (`Indigo`, `Emerald`, `Amber`, `Rose`), and optional foreground-only `FLAG_KEEP_SCREEN_ON` while a timer is running.
- Unified semantic color tokens across Focus, Stats, Companion, and Settings and exposed labelled toggleable rows for accessibility.
- Added `AppearanceModelsTest`.

## Slice 3A — Timer Settings & Saved Local Presets
- Added Settings controls for base Pomodoro durations, long-break interval, custom countdown default, optional auto-start break / next focus, and named local presets with quick switching on Focus.
- Enforced strict non-interference: changing preferences or presets never mutates an already running or paused segment and applies cleanly to future phases.
- Added `TimerPresetValidatorTest` and policy/preset regression tests in `TimerEngineTest`.

## Slice 2B & Follow-Up — Local Calendar Statistics & Charts
- Added pure Kotlin `StudyStatisticsCalculator` (`Today`, `This week`, `This month`, `All time`) with local half-open calendar boundaries, Monday week start, DST-safe buckets, subject breakdown including `Unassigned`, and shared weekly totals alongside the reserved weekly-goal learning seam.
- Built interactive daily/weekly charts with automatic initial viewport scrolling so the default highlighted date is immediately visible.
- Added `StudyStatisticsCalculatorTest`.

## Slice 2A & Follow-Up — Local Session History, Subjects & Timing Preservation
- Added Room-backed Session History, manual session entry, edit/delete flows, Subject CRUD (`ON DELETE SET NULL`), and optional subject selection with most-recent reuse in the Focus quick-save sheet.
- Added `StudyDataValidator.validateSessionEdit(...)` with opt-in duration and date/time overrides so metadata-only edits preserve recorded millisecond timing bit-for-bit.
- Added `StudyDataValidatorTest`.

## Slice 1 & Review Fixes — Android Foundation & Reliable Focus Timer
- Bootstrapped native Kotlin/Compose Gradle wrapper project (`compileSdk 35`, `minSdk 26`), Room v1 schema (`active_timer_state`, `completion_drafts`, `study_sessions`, `subjects`), and Preferences DataStore.
- Implemented pure Kotlin `TimerEngine` (Pomodoro 25/5/15, Custom Countdown, Stopwatch), dual-clock recovery (`elapsedRealtime` + boot-count/wall-clock fallback), `AlarmManager` exact/inexact scheduling, completion notifications, and atomic completion drafts.
- Hardened privacy and UX per review: disabled automatic Android backup (`allowBackup="false"` + XML exclusion rules), kept Start one-tap with no notification permission modal, restricted Skip strictly to break phases, and enforced ordered timestamps on backward clock jumps.
- Established reserved owner learning seam in `domain/learning/WeeklyGoalProgressCalculator.kt` and initial `TimerEngineTest` / `WeeklyGoalProgressCalculatorTest` suites.
