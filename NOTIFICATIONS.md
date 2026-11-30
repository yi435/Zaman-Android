# Zaman Notifications, Actions & Picture-in-Picture

This document specifies Zaman's (`com.studytimer.app`) exact Android notification channels, permission boundaries, stale-proof ongoing notification actions, completion alerts, and native Picture-in-Picture (PiP) behavior.

## 1. Permissions & No-Foreground-Service Design

- **No foreground service**: `AndroidManifest.xml` does **not** declare `FOREGROUND_SERVICE` or `FOREGROUND_SERVICE_SPECIAL_USE`, and does **not** run a polling timer service.
- **No overlay permission**: `AndroidManifest.xml` does **not** declare `SYSTEM_ALERT_WINDOW`. Picture-in-Picture uses native Android Activity PiP (`android:supportsPictureInPicture="true"`).
- **No mandatory permission prompts**:
  - `POST_NOTIFICATIONS` (Android 13+): optional runtime permission requested only when the user taps the notification control in Settings. If denied, ongoing and completion notifications are skipped quietly while timer persistence, alarms, and drafts keep working normally.
  - `SCHEDULE_EXACT_ALARM` (Android 12+): optional special access for on-time completion alarms, with automatic inexact fallback (`AlarmManager.setAndAllowWhileIdle`) when denied.
  - `RECEIVE_BOOT_COMPLETED`: reconciles active persisted timer anchors and reschedules alarms after reboot.

## 2. Channel Separation

| Channel ID | Purpose | Importance | Sound & Vibration |
|---|---|---|---|
| `timer_ongoing_status` | Quiet ongoing active/paused timer status & quick actions | `IMPORTANCE_LOW` | Silent (`setSound(null, null)`), vibration off, no badge |
| `timer_completions` (and built-in variants `timer_completions_*`) | Natural segment completion alerts | `IMPORTANCE_HIGH` (or `DEFAULT` for silent+no-vib) | Preserved user/system sound & vibration settings |
| `timer_completions_custom_v{rev}_[vib\|novib]` | User-imported local alert sound (`FileProvider`) | `IMPORTANCE_HIGH` | Validated imported local audio + vibration choice |

Existing built-in and custom completion channels are **never** deleted or modified by ongoing timer notifications.

## 3. Quiet Ongoing Timer Notification & Stale-Proof Actions

- **Event-driven lifecycle**: Updated exclusively on persisted timer state changes (`Start`, `Pause`, `Resume`, `Finish`, `Reset`, `Skip`, `Stop`, alarm completion, `Reconcile`, bulk erase, and backup restore) using tagged notification `(tag = "zaman_ongoing_timer", id = 2002)` so it can never collide with untagged `completionId.hashCode()` completion alerts.
- **OS chronometer**: While `RUNNING`, Android renders live elapsed/remaining time via `NotificationCompat.Builder.setUsesChronometer(true)` (`setChronometerCountDown(true)` for Pomodoro/Countdown/breaks, `false` for Focus count-up) anchored to `wallClockMs +/- remaining/elapsed`. While `PAUSED`, displays static `"Paused · MM:SS"`. While `IDLE`, notification `2002` is cancelled immediately.
- **Available actions**:
  - **Running study phase** (`Focus`, `Pomodoro Focus`, `Countdown`): `Pause`, `Finish`
  - **Paused study phase**: `Resume`, `Finish`
  - **Running break phase** (`Short Break`, `Long Break`, open-ended `Break`): `Pause` only
  - **Paused break phase**: `Resume` only
- **Non-exported receiver & exact target matching**:
  - Action `PendingIntent`s target non-exported `TimerNotificationActionReceiver` (`android:exported="false"`), carry a distinct `Intent.data` URI keyed by `zaman-timer://action/{action}/{mode}/{phase}/{generation}/{segmentId}` (`PendingIntent.FLAG_IMMUTABLE`, never overwriting previously issued PendingIntents' extras), and embed the exact `TimerActionTarget(mode, phase, generation, segmentId)`.
  - On tap, `TimerRepository.handleNotificationAction(...)` runs `Reconcile` first, then executes `PauseTargeted`, `ResumeTargeted`, or `FinishStudy` strictly when `expectedTarget.matches(currentState)` AND the expected status matches. Stale taps from an older generation, already-paused/resumed timer, or transitioned phase are guaranteed no-ops and refresh the notification to the true state.
- **Quiet `Finish` behavior**:
  - `Finish` from the ongoing notification invokes `FinishStudy(expectedTarget)`: persists a pending completion draft quietly (no completion sound or alert notification), cancels the active alarm, resets the active timer to `IDLE`, and clears notification `2002`.

## 4. Native Picture-in-Picture & Opt-In Start in Full Screen

- **Native PiP (`Settings > Appearance > Picture-in-Picture from Full Screen`, default ON on PiP-capable devices)**:
  - Pressing Home while viewing the full-screen clock with a `RUNNING` or `PAUSED` timer enters native Android PiP (`setAutoEnterEnabled` on API 31+, `onUserLeaveHint` fallback on API 26–30).
  - Renders a clean, same-state timer-only view (`PipClockView`) with zero chrome, buttons, or sheets. Never triggers when `IDLE`, outside full screen, or when disabled in Settings.
- **Opt-in Start in Full Screen (`Settings > Appearance > Start sessions in Full Screen`, default OFF)**:
  - When enabled, tapping explicit **Start** in Focus, Pomodoro, or Countdown immediately enters the in-app full-screen clock.
- Both preferences are included compatibly in `schemaVersion = 2` portable backups (older v2 backups default safely to PiP ON and Start-in-Full-Screen OFF).

## 5. Verification Status

| Check | Status | Notes |
|---|---|---|
| Unit tests (`OngoingTimerAndPipTest`, `TimerEngineTest`, `ZamanBackupCodecTest`, `AlertModelsTest`) | Verified (JVM) | Covers ongoing channel isolation, action visibility per phase/status, OS chronometer base math, stale-target rejection for Pause/Resume/Finish, quiet Finish draft creation, PiP & Start-in-Full-Screen rules, and portable backup compatibility |
| Debug APK build & manifest audit (`assembleDebug` + `aapt2`) | Verified | `supportsPictureInPicture=true`, non-exported `TimerNotificationActionReceiver`, zero `FOREGROUND_SERVICE` / `SYSTEM_ALERT_WINDOW` / `INTERNET` permissions |
| Notification permission denied | Verified on Pixel 7, API 35 | Countdown ran, paused, and finished without an ongoing card. Timer configuration stayed hidden while running or paused. |
| Native PiP | Verified on Pixel 7, API 35 | Starting with the full-screen setting enabled opened the clock. Pressing Home pinned the running Focus timer. |
| Pause, Resume, Finish | Verified on Pixel 7, API 35 | Tapping the actual notification shade buttons paused and resumed the same timer. Finish stopped it, created one draft, and removed the ongoing card. |
| Natural Countdown completion | Verified on Pixel 7, API 35 | With inexact alarms and automatic breaks enabled, the system showed a completion card and updated the separate ongoing card to the running break. |
| Physical playback, OEM power restrictions, and API 26–34 | Unverified on a physical phone | The headless emulator verifies notifications and actions. Speaker loudness, vibration, Do Not Disturb, and alarm delivery during long sleep depend on Android and device settings. |

## 6. Quick phone check

1. In **Settings**, enable notifications and **Start sessions in Full Screen**.
2. Start a timer and press Home to open the floating clock. Expand the **Active Timer** card in the notification shade to reveal its actions.
3. Tap **Pause**, then **Resume**. Tap **Finish** and confirm the card disappears and one new session appears under **Drafts**.
4. To test the completion sound, run a short Countdown to zero with the desired sound selected. **Finish** saves a quiet draft and skips the natural completion sound.
