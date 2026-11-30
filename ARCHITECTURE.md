# Study Timer Architecture

## 1. System Overview & Module Layout

The application is a local-first, offline-only native Android app built with Kotlin, Jetpack Compose (Material 3, dark-first), Room, and Preferences DataStore.

- **Module structure**: Single `:app` Gradle module with strict package boundaries:
  - `com.studytimer.app.domain.timer` — Pure Kotlin timer state machine, clock samples, transition policies, and recovery logic. **Zero `android.*` imports.**
  - `com.studytimer.app.domain.model` — Domain models for sessions, subjects, drafts, and timer snapshots.
  - `com.studytimer.app.domain.learning` — Reserved owner learning seam (`WeeklyGoalProgressCalculator`) with safe default stub so weekly totals and unit tests stay green.
  - `com.studytimer.app.data.db` — Room database (`StudyTimerDatabase`), entities, DAOs, and transactional persistence.
  - `com.studytimer.app.data.prefs` — Preferences DataStore for timer defaults, transition toggles, and UI settings.
  - `com.studytimer.app.data.os` — Android `ClockProvider`, `AlarmScheduler`, `TimerAlarmReceiver`, `TimerBootReceiver`, `ExactAlarmPermissionReceiver`, and `TimerNotificationHelper`.
  - `com.studytimer.app.data.repository` — `TimerRepository` (single serialized writer owning Room transactions, `Mutex`, clock sampling, alarm scheduling, and notifications).
  - `com.studytimer.app.ui` — Compose navigation (`Focus`, `Statistics`, `Companion`, `Settings`), dark-first M3 theme, `FocusViewModel`, and Focus screen + fast Save/Discard completion sheet.
- **Offline & privacy guarantee**: The manifest declares **no `INTERNET` permission**, no analytics/telemetry SDKs, no ads, and no account layer. Automatic cloud backup and device-to-device transfer are explicitly disabled (`android:allowBackup="false"`, `res/xml/data_extraction_rules.xml` excluding all domains from both `<cloud-backup>` and `<device-transfer>` on API 31+, and `res/xml/backup_rules.xml` excluding all domains from `<full-backup-content>` on API 26–30) so local Room study data and DataStore preferences cannot leave the device automatically. Explicit user-directed export will be added in a later milestone.

---

## 2. Clock Model & Two-Clock Recovery Contract

### 2.1 Explicit Clock Samples
Every state transition and recovery check takes an explicit `ClockSample`:

```kotlin
data class ClockSample(
    val elapsedRealtimeMs: Long, // SystemClock.elapsedRealtime()
    val wallClockMs: Long,       // System.currentTimeMillis()
    val bootCount: Int?          // Settings.Global.BOOT_COUNT, null if unreadable
)
```

- `elapsedRealtimeMs` is monotonic (including deep sleep) within a single boot.
- `wallClockMs` is persisted alongside `elapsedRealtimeMs` as a reboot fallback anchor.
- `bootCount` is read from `Settings.Global.getInt(cr, Settings.Global.BOOT_COUNT)` (API 24+, no extra permission). If unavailable or throwing `SettingNotFoundException` / `SecurityException`, `bootCount` is `null`.

### 2.2 Anchored Active State
While `RUNNING`, the persisted `ActiveTimerState` stores:
- `segmentId: String` — Stable UUID minted **when the running segment starts** (reused as `completionId` for drafts and saved sessions).
- `generation: Long` — Strictly monotonic counter incremented on every start/pause/resume/reset/skip/completion mutation so stale alarms racing mutations cannot match.
- `anchorElapsedRealtimeMs: Long` — `elapsedRealtimeMs` at the most recent valid start/resume/checkpoint.
- `anchorWallClockMs: Long` — `wallClockMs` at that same checkpoint.
- `anchorBootCount: Int?` — `bootCount` at that same checkpoint.
- `remainingAtAnchorMs: Long` — For Pomodoro/Countdown: remaining milliseconds at the checkpoint.
- `accumulatedElapsedMs: Long` — For Stopwatch (and Focus/Countdown actual tracked time): elapsed study milliseconds already accrued prior to the current running anchor.

### 2.3 Same-Boot Timing & Wall-Clock Re-Anchoring
A sample is treated as **same-boot valid** when:
1. Both `anchorBootCount != null` and `sample.bootCount != null` and `sample.bootCount == anchorBootCount`, **AND**
2. `sample.elapsedRealtimeMs >= anchorElapsedRealtimeMs` (monotonic non-decreasing).

Under same-boot valid conditions:
- Elapsed delta since anchor is strictly `deltaMs = sample.elapsedRealtimeMs - anchorElapsedRealtimeMs`.
- Wall-clock jumps (NTP sync, DST, manual user clock edits) have **zero effect** on timer accuracy.
- **Wall-clock re-anchoring**: On every valid same-boot checkpoint (pause, resume, foreground reconcile checkpoint), the repository updates `anchorElapsedRealtimeMs = sample.elapsedRealtimeMs`, `anchorWallClockMs = sample.wallClockMs`, `remainingAtAnchorMs` / `accumulatedElapsedMs` atomically. Re-anchoring narrows the wall-clock drift window if the device later reboots.

### 2.4 Conservative Fallback When Boot Count Is Unavailable or Monotonic Sample Is Invalid
If `anchorBootCount == null` or `sample.bootCount == null`, OR `sample.elapsedRealtimeMs < anchorElapsedRealtimeMs` (indicating a reboot, invalid/reset monotonic counter, or corrupted sample):
- Do **not** blindly trust `elapsedRealtimeMs`.
- Treat the transition as a **wall-clock fallback recovery** (same conservative path as a confirmed reboot `sample.bootCount != anchorBootCount`):
  1. Compute raw wall delta: `wallDeltaMs = sample.wallClockMs - anchorWallClockMs`.
  2. **Clearly unreliable backward wall clock** (`wallDeltaMs < 0`):
     - Do **not** extend countdown remaining time above `remainingAtAnchorMs` and do **not** subtract from stopwatch `accumulatedElapsedMs`.
     - Transition the running segment to `PAUSED` preserving `remainingAtAnchorMs` (countdown/Pomodoro) or `accumulatedElapsedMs` (stopwatch), re-anchor to the current `ClockSample`, and set `recoveryNotice = RecoveryNotice.CLOCK_SKEW_PAUSED`.
     - Cancel any pending alarm.
  3. **Non-negative wall delta** (`wallDeltaMs >= 0`):
     - For countdown/Pomodoro: `clampedRemainingMs = (remainingAtAnchorMs - wallDeltaMs).coerceIn(0L, remainingAtAnchorMs)`. Even if the wall clock moved backward by *less* than the true age of the anchor (so `wallDeltaMs >= 0` is smaller than real elapsed time), remaining time is always clamped to `<= remainingAtAnchorMs` and never exceeds the persisted allowance.
     - For stopwatch: `newAccumulatedMs = accumulatedElapsedMs + wallDeltaMs`, re-anchored to the new boot's `ClockSample`.

### 2.5 Explicit Two-Clock Ambiguity Limitation
Wall-clock recovery across a reboot cannot disambiguate every clock change that occurred while the device was powered off (for example, an NTP forward jump or manual clock advance while powered off will make `wallDeltaMs` larger than real physical time, and a partial backward adjustment that remains `>= anchorWallClockMs` will under-count elapsed time). Same-boot wall-clock re-anchoring reduces this exposure window to time elapsed since the last checkpoint, while clamping and backward-skew pausing prevent runaway durations or fabricated negative time.

---

## 3. Timer State Machine & Transition Policies

### 3.1 Modes & Phases
- **Pomodoro**: Default `25m` Focus / `5m` Short Break / `15m` Long Break, with a Long Break queued after every **4 naturally completed** Focus segments (`completedFocusCountInCycle % 4 == 0 && completedFocusCountInCycle > 0`).
- **Custom Countdown**: User-configured single countdown segment (default `30m`, adjustable in minutes) that saves as a study session on completion or finish-early.
- **Focus** is the default for a fresh install and uses the existing `STOPWATCH` storage mode. Study time counts up from `accumulatedElapsedMs + deltaMs`. A manually started timed break uses the existing alarm scheduler and preserves the accumulated study duration. Returning from a break leaves Focus paused until the user resumes.

### 3.2 Status Lifecycle
`IDLE` → `RUNNING` ↔ `PAUSED` → (`PHASE_COMPLETED` or next phase / `IDLE`).

### 3.3 Completion, Finish Early, Skip & Reset Rules
- **Natural Focus / Countdown Completion**:
  - Creates a durable `CompletionDraft` with `completionId = activeState.segmentId`, `completionStatus = CompletionStatus.COMPLETED`, and `durationMs = plannedDurationMs`.
  - For Pomodoro Focus: increments `completedFocusCountInCycle` (every 4th naturally completed focus queues `LONG_BREAK`, otherwise `SHORT_BREAK`).
- **Finish Early** (Focus, Custom Countdown, or Stopwatch):
  - Available while `RUNNING` or `PAUSED`.
  - Records actual tracked duration `actualElapsedMs` (if `> 0`) into a durable `CompletionDraft` with `completionStatus = CompletionStatus.FINISHED_EARLY` (for Focus/Countdown) or `CompletionStatus.COMPLETED` (for Stopwatch).
  - **Does NOT increment `completedFocusCountInCycle`** for Pomodoro Focus (only naturally completed focus segments advance the long-break counter).
  - Returns the active timer to `IDLE` on the current phase/mode and cancels any pending alarm.
- **Skip Phase (Break-Only)**:
  - *Skip Break* is available exclusively during Pomodoro break phases (`SHORT_BREAK` or `LONG_BREAK`), whether queued (`IDLE`), `RUNNING`, or `PAUSED`: cancels alarm, leaves existing drafts untouched, and advances immediately to `FOCUS` (`IDLE`, or `RUNNING` if `autoStartNextFocus == true`). Resets `completedFocusCountInCycle` to `0` when skipping a `LONG_BREAK`. Does not create a session.
  - Calling `SkipPhase` during `FOCUS` (or non-Pomodoro modes) is a strict domain no-op and is not exposed in Focus controls; active Focus segments use **Finish Early**, **Reset**, or **Stop Cycle**.
- **Ordered Session Timestamps**:
  - Actual tracked `actualDurationMs` is always governed by valid monotonic timing (`elapsedRealtimeMs` within the same boot). If the device wall clock moves backward on the same boot before a segment finishes (natural completion, Finish Early, or Stopwatch Finish), history timestamps remain monotonically ordered without altering `actualDurationMs`: `endedAtWallMs = max(candidateEndWallMs, startedAtWallMs + actualDurationMs)`.
- **Reset / Stop Cycle**:
  - Cancels any pending alarm and resets active timer state (`Reset` resets current phase to `IDLE`; `Stop Cycle` resets Pomodoro to Focus 1/4 with `completedFocusCountInCycle = 0`).
  - **Never deletes existing `CompletionDraft` records** — pending drafts remain available for Save or Discard.

### 3.4 Global Transition Switches, Cross-Mode Transitions & Bounded Catch-Up Rule
- **Global transition switches**: `global_auto_start_break` and `global_auto_start_next_focus` (nullable booleans in DataStore) override preset-level transition flags once explicitly set in Settings. When `null` on upgrade, existing users retain their active preset or base setting until they toggle the global switch. Toggling transition switches never mutates an already `RUNNING` or `PAUSED` segment's anchors, remaining time, or generation.
- **Terminal explicit finish**: Explicit `Finish` / `Finish & Save` always stops in `IDLE` and never auto-starts a break or next focus.
- **Cross-mode natural completion rules**:
  - **Pomodoro**: Natural focus completion starts `SHORT_BREAK` / `LONG_BREAK` when `autoStartBreak` is on (bounded catch-up); natural break completion starts next `FOCUS` within `AUTO_START_LIVE_GRACE_MS` (`5_000L` ms) when `autoStartNextFocus` is on.
  - **Open-ended Focus (`STOPWATCH`) timed break**: Natural break completion resumes the **same** count-up Focus session (`RUNNING`, preserving exact `accumulatedElapsedMs` with zero break minutes added) when `autoStartNextFocus` is on within live grace; otherwise returns to `PAUSED` Focus without fabricating missed study time.
  - **Custom Countdown (`CUSTOM_COUNTDOWN`)**: Natural completion persists the completed draft and, when `autoStartBreak` is on, starts the configured `SHORT_BREAK` (bounded catch-up on small overrun; `IDLE` with zero fabrication if the break already elapsed). When that `SHORT_BREAK` completes naturally within live grace and `autoStartNextFocus` is on, the engine transfers to running open-ended `STOPWATCH` Focus starting at `0` (or lands in `IDLE` `STOPWATCH` on delayed recovery, or `IDLE` `CUSTOM_COUNTDOWN` when `autoStartNextFocus` is off).
- **Initial preference defaults**: `autoStartBreak = false`, `autoStartNextFocus = false`.
- **Bounded catch-up on delayed recovery** (protects against fabricating historic sessions when `autoStartBreak` and/or `autoStartNextFocus` are enabled and recovery runs long after the deadline):
  1. When an overdue `FOCUS` segment completes at `focusEndedWallMs`:
     - Always emit exactly **one** `CompletionDraft` for that Focus segment and increment `completedFocusCountInCycle`.
     - If `autoStartBreak == false`: transition to `IDLE` queued on the next break (`SHORT_BREAK` or `LONG_BREAK`).
     - If `autoStartBreak == true`: compute `overdueMs = max(0, sample.wallClockMs - focusEndedWallMs)` (or exact monotonic overrun on same boot).
       - If `overdueMs < nextBreakDurationMs`: start the Break immediately with `remainingAtAnchorMs = nextBreakDurationMs - overdueMs` anchored to `sample` (preserving accurate remaining break time) and schedule the break alarm.
       - If `overdueMs >= nextBreakDurationMs`: the Break window has **already elapsed** during the outage. Complete the break silently (no session) and stop in `IDLE` queued on the next `FOCUS` phase — **even if `autoStartNextFocus == true`**.
  2. When an overdue `BREAK` segment completes:
     - If `autoStartNextFocus == false`: transition to `IDLE` queued on `FOCUS`.
     - If `autoStartNextFocus == true`:
       - If recovery occurred within a live trigger window (`overrunMs <= AUTO_START_LIVE_GRACE_MS`, `5_000L` ms — i.e., timely alarm or foreground completion): start the next `FOCUS` segment anchored at `sample` (fresh full duration, never back-dated).
       - If `overrunMs > AUTO_START_LIVE_GRACE_MS` (delayed recovery after lock/reboot/force-stop): stop in `IDLE` queued on `FOCUS` so the app **never** auto-starts or fabricates historic focus sessions the user did not witness.

**Invariant**: A single delayed recovery call can produce **at most one** `CompletionDraft` (the single focus/countdown segment the user actually started) and can **never** loop through multiple Pomodoro cycles.

---

## 4. Persistence, Serialization & Idempotency

### 4.1 Room Schema v1 (`StudyTimerDatabase`)
All domain tables live in a single Room database so active state, drafts, and saved sessions share ACID transactions:

1. `active_timer_state` (single row, `id = 1`):
   - `mode` (`POMODORO`, `CUSTOM_COUNTDOWN`, `STOPWATCH`)
   - `phase` (`FOCUS`, `SHORT_BREAK`, `LONG_BREAK`, `CUSTOM_COUNTDOWN`, `STOPWATCH`)
   - `status` (`IDLE`, `RUNNING`, `PAUSED`)
   - `segmentId` (nullable UUID string while `IDLE`, non-null while `RUNNING`/`PAUSED`)
   - `generation` (`Long`, monotonically incremented on every mutation)
   - `plannedDurationMs`, `remainingAtAnchorMs`, `accumulatedElapsedMs`
   - `anchorElapsedRealtimeMs`, `anchorWallClockMs`, `anchorBootCount`
   - `startedWallClockMs`, `completedFocusCountInCycle`, `recoveryNotice`
2. `completion_drafts` (primary key `completionId: String`):
   - `mode`, `phase`, `completionStatus` (`COMPLETED`, `FINISHED_EARLY`)
   - `startedAtWallMs`, `endedAtWallMs`, `plannedDurationMs`, `actualDurationMs`
   - `createdAtWallMs`
3. `study_sessions` (primary key `id: String` — **same stable `completionId`**):
   - `mode`, `completionStatus`, `startedAtWallMs`, `endedAtWallMs`, `plannedDurationMs`, `durationMs`
   - `subjectId` (nullable FK to `subjects.id` with `ON DELETE SET NULL`), `topic` (nullable), `notes` (nullable)
   - `isManualEntry` (`Boolean`, default `false`)
4. `subjects` (primary key `id: String`):
   - `name` (unique, non-empty), `colorHex`, `createdAtWallMs`

### 4.2 Serialized Mutations & Idempotent Saves
- `TimerRepository` serializes all commands (`start`, `pause`, `resume`, `reset`, `finishEarly`, `skipPhase`, `stopCycle`, `reconcile`, `handleAlarm`, `saveDraft`, `discardDraft`) through a single in-process `Mutex` and Room `withTransaction`.
- **Stale/duplicate alarm protection**:
  - `PendingIntent` carries `EXTRA_SEGMENT_ID` and `EXTRA_GENERATION`.
  - `TimerAlarmReceiver` calls `goAsync()` and delegates to `TimerRepository.handleAlarm(segmentId, generation)`.
  - Inside `db.withTransaction`: if `active.status != RUNNING`, or `active.segmentId != segmentId`, or `active.generation != generation`, the alarm is stale and ignored. If valid, `TimerEngine.reconcile(...)` runs using a fresh `ClockSample` — so an alarm firing early cannot complete a segment that is not actually due (`remainingMs > 0` simply re-schedules the remaining alarm).
  - Duplicate completion attempts use `INSERT OR IGNORE` on `completion_drafts(completionId)`, making concurrent alarm + foreground reconciliation harmless.
- **Atomic Save/Discard**:
  - `saveDraft(completionId, subjectId, topic, notes)` runs inside `db.withTransaction`: loads the draft by `completionId` (returns if already consumed), executes `INSERT OR IGNORE` into `study_sessions` using `id = draft.completionId`, and deletes the draft row.
  - `discardDraft(completionId)` deletes only that draft row without mutating active timer state or cycle count.

### 4.3 DataStore Preferences, Presets & Effective Policy Contract
`UserPreferencesRepository` (Preferences DataStore) stores all timer preferences locally with zero Room schema changes:
- **Preserved Base Settings keys** (always retained as the built-in `Default` configuration):
  - `focus_minutes` (`25`, valid `1..180`), `short_break_minutes` (`5`, valid `1..60`), `long_break_minutes` (`15`, valid `1..90`), `long_break_interval` (`4`, valid `2..10`)
  - `custom_countdown_minutes` (`30`, valid `1..240`)
  - `auto_start_break` (`false`), `auto_start_next_focus` (`false`)
  - `last_selected_subject_id` (nullable string)
- **Named Presets keys** (upgrade-safe additive keys):
  - `saved_presets_json`: locally serialized list of named `TimerPreset` records (each carrying its own durations, cadence, countdown default, and auto-transition flags).
  - `active_preset_id`: nullable preset UUID. When `null`, Base Settings are active (`Default`). Switching away from or deleting an active preset resets `active_preset_id = null` and restores untouched Base Settings.
- **When policy or preset changes take effect**:
  1. **Active (`RUNNING` or `PAUSED`) segments are never disturbed**: Changing Base Settings, editing the active preset, switching presets, or deleting a preset never resets, shortens, lengthens, re-anchors, or cancels a running/paused segment or its pending alarm.
  2. **`IDLE` phases update immediately**: While `status == IDLE`, the Focus readout (`TimerEngine.computeDisplay`), persisted idle snapshot (`ApplyPolicyToIdle`), and `Start` (`TimerEngine.handleStart`) all derive duration from the current effective `TimerPolicy`, guaranteeing the displayed duration and started duration always agree.
  3. **Future phases use the latest effective policy**: When a running/paused segment completes naturally, is reset, finished early, or (for breaks) skipped, the subsequent phase uses the latest effective durations, `longBreakInterval` (`newCompletedCount >= interval` queues a Long Break safely even if cadence was lowered mid-cycle), and auto-transition flags.
- **Appearance & Screen Behavior keys** (additive DataStore keys, zero migration):
  - `theme_mode`: `"DARK"` (first-launch default), `"LIGHT"`, or `"SYSTEM"` (tracks Android `isSystemInDarkTheme()` live and updates system bar styles).
  - `accent_palette`: `"INDIGO"` (default baseline), `"EMERALD"`, `"AMBER"`, or `"ROSE"` with contrast-safe dark and light surface/on-accent tokens while preserving distinct Focus vs. Break phase colors.
  - `keep_screen_on_while_running`: `false` by default. Uses `WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON` (no wake-lock permission) strictly when `keepScreenOnWhileRunning && timerStatus == RUNNING && isUiForegrounded`, clearing immediately on pause, idle, background (`ON_PAUSE`), disable, or disposal.
- **Completion Alert keys** (additive DataStore keys, zero migration):
  - `completion_sound`: `"SYSTEM_DEFAULT"` (default), `"GENTLE_CHIME"`, `"SOFT_BELL"`, or `"SILENT"`. Built-in tones are packaged offline as `res/raw/chime_gentle.wav` and `res/raw/bell_soft.wav` (no network download, no `VIBRATE` or media permissions).
  - `completion_vibration_enabled`: `true` (default) or `false`.
- Future slices: local Companion and user-directed export.

---

### 4.5 Bounded One-Session Timer Overrides (`one_session_override_v1`)
- Inline Pomodoro and Countdown editors on Focus default to **"This session only"**, which stores a mode-scoped `OneSessionOverride(mode, config, stage)` in Preferences DataStore (`one_session_override_v1`, encoded via `OneSessionOverrideCodec`) without modifying saved Base Settings, saved named presets, or the Room v1 schema.
- **Exact lifetime (`TimerEngine.reduceWithSessionOverride`)**:
  - **Pomodoro (`POMODORO`)**: Applies strictly to **one Focus block plus its immediate break** (`ARMED -> FOCUS_RUNNING -> BREAK_QUEUED -> null`). When that immediate break completes (including with `autoStartNextFocus = true`), is skipped (`SkipPhase`), or is bypassed during a delayed overrun past an auto-started break, the override clears and the next Focus uses the saved policy. `FinishEarly`, `Reset`, `StopCycle`, idle mode switches (`SelectMode`), preset switches, and bulk study-data erasure also clear the override cleanly.
  - **Countdown (`CUSTOM_COUNTDOWN`)**: Applies strictly to **one Countdown run** (`ARMED -> FOCUS_RUNNING -> null`), clearing on completion, `FinishEarly`, `Reset`, idle mode switch, or saved-config update. If armed while an earlier Countdown is already running, the running segment keeps its original duration untouched and the armed override applies to the single upcoming Countdown.
  - **Process death recovery**: Because `one_session_override_v1` is persisted in DataStore alongside Room's `active_timer_state`, a started one-session Pomodoro focus (`FOCUS_RUNNING`) still queues its matching one-session immediate break after background process death or reboot, then reverts cleanly to saved policy on break end/skip.

## 5. Alarm Delivery, Notifications & Android 15 (API 35) Limits

### 5.1 Alarm Scheduling (`SCHEDULE_EXACT_ALARM` + Inexact Fallback)
- Manifest declares `android.permission.SCHEDULE_EXACT_ALARM` and `android.permission.RECEIVE_BOOT_COMPLETED`.
- The timer uses persisted clock anchors and `AlarmManager`. Android displays the live time in a quiet ongoing notification with a system chronometer. See [`NOTIFICATIONS.md`](NOTIFICATIONS.md) for its actions, delivery limits, and device checks.
- When scheduling a completion alarm for `triggerAtElapsedMs`:
  1. Check `alarmManager.canScheduleExactAlarms()` (API 31+).
  2. If true, attempt `alarmManager.setExactAndAllowWhileIdle(ELAPSED_REALTIME_WAKEUP, triggerAtElapsedMs, pendingIntent)`.
  3. Wrap the call in `try / catch (SecurityException)` to handle permission revocation racing the check; on `SecurityException` or when `canScheduleExactAlarms()` is false, fall back immediately to `alarmManager.setAndAllowWhileIdle(ELAPSED_REALTIME_WAKEUP, triggerAtElapsedMs, pendingIntent)` and report `AlarmPrecision.INEXACT_FALLBACK`.
- **Permission change & recovery re-evaluation**:
  - Register a receiver for `AlarmManager.ACTION_SCHEDULE_EXACT_ALARM_PERMISSION_STATE_CHANGED` (plus foreground `ON_START` reconciliation and `BOOT_COMPLETED` / `MY_PACKAGE_REPLACED`).
  - Whenever exact-alarm permission changes or recovery runs while a countdown/Pomodoro segment is `RUNNING`, re-evaluate and re-schedule the outstanding alarm with the newly available precision.
- **Non-blocking UI affordance**: When `canScheduleExactAlarms()` is false, Focus displays a dismissible/non-blocking chip/banner ("Inexact background alarms — Allow exact") opening `Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM` without ever blocking Start.

### 5.2 Completion Notifications (`POST_NOTIFICATIONS`) & Channel-Per-Combination Alerts
- Because Android 8+ `NotificationChannel` sound and vibration are immutable after creation, `AlertChannelResolver` maps each `(CompletionSound, vibrationEnabled)` pair to a dedicated, stable channel ID:
  - `(SYSTEM_DEFAULT, true)` preserves the original Slice 1 channel ID (`"timer_completions"`) so upgrades retain existing channel state and user overrides.
  - Other combinations (`default_novib`, `chime_vib`, `chime_novib`, `bell_vib`, `bell_novib`, `silent_vib`, `silent_novib`) are lazily created via `ensureChannels(...)` without ever deleting or resetting existing channels.
  - Bundled completion tone channels persist stable resource-name URIs (`android.resource://<package>/raw/chime_gentle`, `android.resource://<package>/raw/bell_soft`) instead of numeric `R.raw.*` IDs so persisted Android notification channels remain valid even if AAPT reassigns resource IDs across future APK updates.
  - `(SILENT, false)` uses `IMPORTANCE_DEFAULT`, `setSound(null, null)`, `enableVibration(false)`, and `setSilent(true)` so visual completion notifications remain visible in the shade/status bar with zero sound and zero vibration.
  - Changing alert settings reads the latest `AlertSettings` at completion notification time without modifying or re-anchoring an already-running timer or its scheduled `AlarmManager` alarm.
- **Interaction with Android system settings & OS suppression**:
  - Per-channel user overrides in Android Notification Settings (muting a channel, changing its tone/importance, disabling vibration) take precedence over the channel's initial defaults and are never reset by the app.
  - Device-wide Silent/Vibrate ringer mode, Do Not Disturb, `POST_NOTIFICATIONS` denial (API 33+), app-level notification disable, and OS Force-Stop suppress alert playback/delivery independently of app settings; timer completion math and durable Room drafts remain unaffected.
- One-tap **Start** on Focus never opens a `POST_NOTIFICATIONS` permission modal. On API 33+, notification permission is offered solely as an explicit optional user action in **Settings** (with live granted/denied/system-settings availability on both API 26–32 and API 33+).

### 5.3 Android Delivery Limits vs. Timer Accuracy
Documented separately from timer math:

| Scenario | Timer Accuracy & Draft Recovery | Background Notification Delivery |
|---|---|---|
| Screen lock / Doze (exact alarm granted) | Exact monotonic `elapsedRealtime` + atomic draft | Delivered on time via `setExactAndAllowWhileIdle` |
| Screen lock / Doze (exact alarm denied) | Exact monotonic `elapsedRealtime` on wake/reconcile | Best-effort via `setAndAllowWhileIdle` (OS may defer several minutes in Doze) |
| Process death (LMK / recents swipe) | Room state & alarms survive; reconciles cleanly | Delivered on alarm wake via `TimerAlarmReceiver` |
| Device reboot | Wall-clock fallback with clamping + skew pause; `BOOT_COMPLETED` receiver runs after first unlock | Rescheduled or fired after user unlocks device (credential-encrypted Room storage) |
| User Force-Stop | Preserved in Room; reconciled immediately on next manual launch | **Blocked by Android OS** — Force-stop cancels all alarms and suppresses `BOOT_COMPLETED` until the user manually opens the app |
| `POST_NOTIFICATIONS` denied | Unaffected — drafts and UI save prompts still work | Suppressed by OS |

---

## 6. Layer Boundaries & Reserved Learning Seam

- **`TimerEngine`** (pure Kotlin): `(ActiveTimerState, TimerCommand, ClockSample, TimerPolicy) -> EngineResult(nextState, effects)`. Zero side effects, zero Android framework calls.
- **`TimerRepository`**: Owns Room transactions, `Mutex`, `ClockProvider`, `AlarmScheduler`, `TimerNotificationHelper`. Translates `EngineEffect` items (`ScheduleAlarm`, `CancelAlarm`, `PersistDraft`, `ShowCompletionNotification`) after/within transactions. Exposes `Flow<ActiveTimerState>` and `Flow<List<CompletionDraft>>`.
- **`FocusViewModel`**: Pure UI state holder. Combines `TimerRepository` flows, `UserPreferencesRepository` flows, exact-alarm status, and a lightweight foreground display ticker (`250ms` only while `status == RUNNING` and UI is started) to compute display time via `TimerEngine.computeDisplay(state, clock.sample())`. Never touches Room or `AlarmManager`.
- **Offline Study Companion (`domain/companion/StudyCompanionProvider.kt`)**:
  - Exposes a small, pure-Kotlin `StudyCompanionProvider` interface backed by `LocalStudyCompanionProvider` (100% offline, deterministic, zero network/API keys/fake AI).
  - `buildStudyPlan(...)` allocates alternating focus/break blocks matching the user's supplied minute budget strictly (`sum == availableMinutes`, always starting and ending on `FOCUS`), distributes optional chapter/section counts across focus blocks, and validates short/invalid inputs cleanly.
  - `summarizeHistory(...)` reuses `StudyStatisticsCalculator` directly (zero duplicated calendar/stats rules) to provide today/week activity summaries and deterministic guidance across empty history, recent gaps, and active weeks.
  - Generated plans live in `CompanionViewModel` memory (surviving tab navigation and configuration changes without extra DB tables or personal data collection), and the Focus shortcut opens Focus without mutating any running timer or preset preference.
- **Reserved Owner Learning Seam (`domain/learning/WeeklyGoalProgressCalculator.kt`)**:
  - Defines `WeeklyGoalInput`, `WeeklyGoalProgress`, and `WeeklyGoalProgressCalculator` with a default `DefaultWeeklyGoalProgressCalculator` returning `WeeklyGoalProgress.NotImplemented(actualWeeklyMinutes)`.
  - Regular weekly study totals are computed independently from saved `study_sessions`, so Statistics remains usable and the default unit test suite stays green until the owner implements the calculator.

- **Local Data Ownership (`ZamanBackupCodec` and `TimerRepository`)**:
  - **Portable JSON backup and restore**: The repository reads subjects and saved sessions in one Room snapshot and adds portable preferences, goals, and supported custom media. Settings uses the Android document picker for both operations. Restore validates the archive before confirmation, stages and checks media, replaces Room records in a transaction, and commits preferences. If a later write fails, the app attempts to restore the previous Room state and clock photo. The same archive can be retried without creating duplicate rows.
  - **Coordinated bulk erase**: `TimerRepository.eraseAllStudyData()` runs under `Mutex` and a single Room `withTransaction` to reset `active_timer_state` to `IDLE` (`segmentId = null`, incremented `generation`), delete all rows from `completion_drafts`, `study_sessions`, and `subjects`, cancel any pending `AlarmManager` completion alarm, and clear `last_selected_subject_id` in DataStore. Because `generation` increments atomically inside the transaction, any already-queued alarm broadcast is rejected as a stale no-op and cannot resurrect drafts or sessions. Appearance, alert, base timer, and saved preset preferences are preserved. `CompanionViewModel` automatically clears any retained study plan whose referenced subject no longer exists.
