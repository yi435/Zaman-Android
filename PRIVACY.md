# Privacy & Data Ownership

Zaman (`com.studytimer.app`) is a **100% offline, local-only** Android application.

## 1. Offline Guarantees & Manifest Permissions

- **No network access**: `AndroidManifest.xml` does **not** declare `android.permission.INTERNET` or `ACCESS_NETWORK_STATE`.
- **No accounts, analytics, crash reporting, ads, or remote AI**: Zero SDK telemetry, zero cloud sync, and zero outbound requests.
- **Permissions declared (strictly local OS features)**:
  - `android.permission.SCHEDULE_EXACT_ALARM` — optional special access on Android 12+ for exact background timer completion alarms (falls back cleanly to inexact alarms if denied).
  - `android.permission.RECEIVE_BOOT_COMPLETED` — reconciles and reschedules an active timer after device reboot.
  - `android.permission.POST_NOTIFICATIONS` — optional runtime permission on Android 13+ for completion alerts, requested only from Settings.
  - No external storage permissions (`READ_EXTERNAL_STORAGE`, `WRITE_EXTERNAL_STORAGE`, `READ_MEDIA_IMAGES`, `READ_MEDIA_AUDIO`) are declared; portable backup export uses SAF `CreateDocument`, and backup restore, optional clock background photo, and custom alert sound imports use SAF `OpenDocument`.

## 2. Automatic Backup & Device Transfer Exclusion

`app/src/main/AndroidManifest.xml` sets:
- `android:allowBackup="false"`
- `android:fullBackupContent="@xml/backup_rules"`
- `android:dataExtractionRules="@xml/data_extraction_rules"`

Both `app/src/main/res/xml/backup_rules.xml` and `app/src/main/res/xml/data_extraction_rules.xml` explicitly exclude the app's root/database/sharedpref/external domains from Android Auto Backup and device-to-device transfer so local study notes, sessions, goals, and imported clock photos are never uploaded automatically.

## 3. Stored Data & Exact On-Device Locations

All app data stays inside Android's private app sandbox (`/data/data/com.studytimer.app/`):

1. **Room SQLite database (`databases/study_timer.db`, schema v1)**:
   - `study_sessions`: `id`, `mode`, `completionStatus`, `startedAtWallMs`, `endedAtWallMs`, `plannedDurationMs`, `durationMs`, `subjectId` (nullable FK, `ON DELETE SET NULL`), `topic` (nullable), `notes` (nullable), `isManualEntry`.
   - `subjects`: `id`, `name`, `colorHex`, `createdAtWallMs`.
   - `completion_drafts`: opt-in unsaved study completions waiting in the Drafts inbox (`completionId`, `mode`, `phase`, `completionStatus`, `startedAtWallMs`, `endedAtWallMs`, `plannedDurationMs`, `actualDurationMs`, `createdAtWallMs`).
   - `active_timer_state`: single active/idle timer checkpoint row (`id = 1`, `mode`, `phase`, `status`, `segmentId`, `generation`, `plannedDurationMs`, `remainingAtAnchorMs`, `accumulatedElapsedMs`, `anchorElapsedRealtimeMs`, `anchorWallClockMs`, `anchorBootCount`, `startedWallClockMs`, `completedFocusCountInCycle`, `recoveryNotice`).
2. **Preferences DataStore (`files/datastore/study_timer_prefs.preferences_pb`)**:
   - Base timer settings (`focus_minutes`, `short_break_minutes`, `long_break_minutes`, `long_break_interval`, `custom_countdown_minutes`, `auto_start_break`, `auto_start_next_focus`).
   - Separate Pomodoro and Countdown presets (`pomodoro_presets_v2`, `active_pomodoro_preset_id_v2`, `countdown_presets_v2`, `active_countdown_preset_id_v2`, `presets_split_migrated_v2`; legacy `saved_presets_json` and `active_preset_id` materialized seamlessly on upgrade) and bounded temporary one-session override (`one_session_override_v1`, automatically cleared on single-session completion, finish early, skip break, reset, mode switch, or bulk erase).
   - Subject study goals (`subject_goals_v1`, supporting `v1` legacy 7-day rows and `v2` flexible-duration rows with `durationUnit`, `durationValue`, and stable `endAtWallMs`), automatically cleaned up when their subject is deleted or on bulk study-data erase.
   - Optional daily study target (`daily_study_target_minutes`). The app computes progress from saved sessions for the current local day.
   - Convenience selection (`last_selected_subject_id`).
   - Appearance, clock style & screen settings (`theme_mode`, `accent_palette`, `keep_screen_on_while_running`, `clock_font_style`, `clock_background_style`, `has_custom_clock_background`, `clock_background_revision`, `pip_on_home_from_fullscreen`, `start_in_fullscreen`).
   - Global transition switches (`global_auto_start_break`, `global_auto_start_next_focus`) and completion alert settings (`completion_sound`, `completion_vibration_enabled`, `custom_sound_file_name`, `custom_sound_display_name`, `custom_sound_revision`).
3. **App-private imported local media (`files/clock_background.jpg` & `files/custom_sounds/`, optional)**:
   - Custom alert sound clips are created only if you explicitly pick an audio file via **Settings > Alert Sound & Vibration > Import Local Sound** (`OpenDocument`, capped at 10 MB, verified decodable before atomic commit). Only `files/custom_sounds/` is exposed via a non-exported `FileProvider` (`${applicationId}.soundprovider`, `grantUriPermissions="true"`) with read grants strictly to Android's SystemUI/framework notification player, and deleted when replaced or removed.
4. **App-private imported clock background (`files/clock_background.jpg`, optional)**:
   - Created only if you explicitly pick a photo via Full Screen > Background > **Import Photo** (`OpenDocument`). Stored as a downscaled JPEG (`<= 1920px` longest edge) in private app storage, atomically replaced on re-import, and deleted when you tap **Remove Photo**.
5. **Ephemeral UI state (not persisted to disk)**:
   - One-off Study Block Planner results live in `CompanionViewModel` memory only and are discarded on process death or when cleared.

## 4. User-Directed Portable Backup & Restore (`schemaVersion = 2`)

- **Settings > Backup & Data > Save Backup** opens Android's Storage Access Framework (`ActivityResultContracts.CreateDocument`, MIME type `application/json`, default filename `zaman-backup-YYYY-MM-DD.json`) and writes UTF-8 JSON strictly to the URI you choose.
- **Included in portable backup (`schemaVersion = 2`)**:
  - Metadata (`schemaVersion`, `format: "zaman-backup"`, `appPackage`, `appVersionName`, `exportedAtWallMs`, `exportedAtIsoUtc`, counts).
  - Logical `subjects` and saved `sessions` (stable IDs, exact millisecond `startedAtWallMs`/`endedAtWallMs`/`durationMs`, mode, status, subject linkage, topic, notes, manual flag) read inside a single consistent Room transaction.
  - Study goals (`goals`: both legacy `v1` 7-day rows and `v2` flexible-duration rows).
  - Portable `settings`: base timer durations, global auto-start switches, independent Pomodoro and Countdown presets and selections, last selected subject, daily study target, appearance, display preferences, and alert preferences.
  - Optional bounded custom `media`: embedded base64 clock background photo (`<= 4 MB` JPEG) and custom alert audio clip (`<= 10 MB`, supported audio extensions only).
- **Explicitly NOT exported**: OS notification/exact-alarm permission grants, `AlarmManager` schedules, active running/paused timer anchors, temporary one-session overrides, unsaved completion drafts, and ephemeral planner state.
- **Settings > Backup & Data > Restore Backup** (`ActivityResultContracts.OpenDocument`):
  - Enforces a 20 MB bounded read ceiling and runs full JSON, schema, referential-integrity, bounds, and media validation **before** showing the confirmation dialog or changing any app state. Corrupt, oversized, or cancelled files leave existing data 100% unchanged.
  - **Deterministic Replace policy & multi-store failure safety**: Confirmed restore snapshots current Room data and any existing clock photo, stages and verifies embedded photo/audio media and the replacement custom notification channel **before** any store write, commits Room (`generation + 1`, alarm cancelled) and DataStore preferences, and only runs best-effort cleanup on obsolete previous files/channels **after** both stores commit (never deleting newly committed assets). If DataStore fails after Room commits, Zaman runs a compensating Room + photo rollback; if a device storage fault also interrupts rollback or mid-write, Zaman reports the partial apply accurately and allows retrying the same validated backup file cleanly without creating duplicates. Legacy `schemaVersion = 1` archives restore subjects and sessions while preserving current settings and custom media.
- Once saved outside the app sandbox, a backup file is governed by the destination storage provider you selected.

## 5. Deletion Semantics (Individual & Bulk)

- **Individual deletion**: Sessions can be deleted from History; drafts can be discarded individually from the Drafts inbox; 7-day study goals can be deleted from Stats; subjects can be deleted from Subjects (retaining linked sessions with `subjectId = NULL` and removing any 7-day goals for that deleted subject); imported clock photos can be deleted via **Remove Photo** inside Full Screen > Background.
- **Bulk erase (`Settings > Backup & Data > Erase Study Data`)**:
  - Requires explicit confirmation and runs inside a serialized Room transaction coordinated with `TimerRepository`.
  - **Deletes**: All rows in `study_sessions`, `subjects`, and `completion_drafts`; all 7-day study goals (`subject_goals_v1`); `last_selected_subject_id`; any active `one_session_override_v1`; and resets `active_timer_state` to `IDLE` with incremented `generation` and cancelled `AlarmManager` alarms so queued broadcasts cannot resurrect data.
  - **Preserves**: Theme, accent, clock font/background/photo, keep-screen-on, alert sound/vibration preferences, base timer settings, and saved timer presets.
- **Uninstall / Android "Clear storage"**: Removes the entire private app sandbox (`study_timer.db`, `study_timer_prefs.preferences_pb`, and `clock_background.jpg`), leaving any files you exported to external destinations untouched.
- **No cryptographic/hardware secure-erase claim**: In-app deletion uses standard SQLite `DELETE` and Android file deletion APIs. SQLite freelist pages, WAL remnants prior to checkpoint/vacuum, and flash wear-leveling blocks managed by the OS/storage controller are **not** cryptographically overwritten.
