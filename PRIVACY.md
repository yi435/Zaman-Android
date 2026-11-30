# Privacy & Data Ownership

Zaman (`com.studytimer.app`) is a **100% offline, local-only** Android application.

## 1. Offline Guarantees & Manifest Permissions

- **No network access**: `AndroidManifest.xml` does **not** declare `android.permission.INTERNET` or `ACCESS_NETWORK_STATE`.
- **No accounts, analytics, crash reporting, ads, or remote AI**: Zero SDK telemetry, zero cloud sync, and zero outbound requests.
- **Permissions declared (strictly local OS features)**:
  - `android.permission.SCHEDULE_EXACT_ALARM` — optional special access on Android 12+ for exact background timer completion alarms (falls back cleanly to inexact alarms if denied).
  - `android.permission.RECEIVE_BOOT_COMPLETED` — reconciles and reschedules an active timer after device reboot.
  - `android.permission.POST_NOTIFICATIONS` — optional runtime permission on Android 13+ for completion alerts, requested only from Settings.
  - No external storage permissions (`READ_EXTERNAL_STORAGE`, `WRITE_EXTERNAL_STORAGE`, `READ_MEDIA_IMAGES`, `READ_MEDIA_AUDIO`) are declared; JSON export uses SAF `CreateDocument`, and optional clock background photo and custom alert sound imports use SAF `OpenDocument`.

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
   - Convenience selection (`last_selected_subject_id`).
   - Appearance, clock style & screen settings (`theme_mode`, `accent_palette`, `keep_screen_on_while_running`, `clock_font_style`, `clock_background_style`, `has_custom_clock_background`, `clock_background_revision`).
   - Global transition switches (`global_auto_start_break`, `global_auto_start_next_focus`) and completion alert settings (`completion_sound`, `completion_vibration_enabled`, `custom_sound_file_name`, `custom_sound_display_name`, `custom_sound_revision`).
3. **App-private imported local media (`files/clock_background.jpg` & `files/custom_sounds/`, optional)**:
   - Custom alert sound clips are created only if you explicitly pick an audio file via **Settings > Alert Sound & Vibration > Import Local Sound** (`OpenDocument`, capped at 10 MB, verified decodable before atomic commit). Only `files/custom_sounds/` is exposed via a non-exported `FileProvider` (`${applicationId}.soundprovider`, `grantUriPermissions="true"`) with read grants strictly to Android's SystemUI/framework notification player, and deleted when replaced or removed.
4. **App-private imported clock background (`files/clock_background.jpg`, optional)**:
   - Created only if you explicitly pick a photo via Full Screen > Background > **Import Photo** (`OpenDocument`). Stored as a downscaled JPEG (`<= 1920px` longest edge) in private app storage, atomically replaced on re-import, and deleted when you tap **Remove Photo**.
5. **Ephemeral UI state (not persisted to disk)**:
   - One-off Study Block Planner results live in `CompanionViewModel` memory only and are discarded on process death or when cleared.

## 4. User-Directed Export Scope & Destination

- **Settings > Data & privacy > Export JSON** opens Android's Storage Access Framework (`ActivityResultContracts.CreateDocument`, MIME type `application/json`, default filename `studytimer-export-YYYY-MM-DD.json`).
- **Destination control**: Writes UTF-8 JSON strictly to the document URI you choose. Zero hidden temporary files or background copies are created.
- **Included in export (`schemaVersion = 1`)**: Export metadata (`schemaVersion`, `appPackage`, `appVersionName`, `exportedAtWallMs`, `exportedAtIsoUtc`, `subjectCount`, `sessionCount`), `subjects`, and saved `sessions` read inside a single consistent Room transaction.
- **Not included in export**: Unsaved completion drafts, 7-day subject study goals (`subject_goals_v1`), app preferences/presets, imported clock photo (`clock_background.jpg`), imported custom alert sounds (`files/custom_sounds/`), and ephemeral planner state.
- **Import limitation**: Export is a readable, versioned archive for backup and inspection; **in-app JSON import is not included in this prototype**.
- Once exported outside the app sandbox, the exported file is governed by the destination storage provider you selected.

## 5. Deletion Semantics (Individual & Bulk)

- **Individual deletion**: Sessions can be deleted from History; drafts can be discarded individually from the Drafts inbox; 7-day study goals can be deleted from Stats; subjects can be deleted from Subjects (retaining linked sessions with `subjectId = NULL` and removing any 7-day goals for that deleted subject); imported clock photos can be deleted via **Remove Photo** inside Full Screen > Background.
- **Bulk erase (`Settings > Data & privacy > Erase Study Data`)**:
  - Requires explicit confirmation and runs inside a serialized Room transaction coordinated with `TimerRepository`.
  - **Deletes**: All rows in `study_sessions`, `subjects`, and `completion_drafts`; all 7-day study goals (`subject_goals_v1`); `last_selected_subject_id`; any active `one_session_override_v1`; and resets `active_timer_state` to `IDLE` with incremented `generation` and cancelled `AlarmManager` alarms so queued broadcasts cannot resurrect data.
  - **Preserves**: Theme, accent, clock font/background/photo, keep-screen-on, alert sound/vibration preferences, base timer settings, and saved timer presets.
- **Uninstall / Android "Clear storage"**: Removes the entire private app sandbox (`study_timer.db`, `study_timer_prefs.preferences_pb`, and `clock_background.jpg`), leaving any files you exported to external destinations untouched.
- **No cryptographic/hardware secure-erase claim**: In-app deletion uses standard SQLite `DELETE` and Android file deletion APIs. SQLite freelist pages, WAL remnants prior to checkpoint/vacuum, and flash wear-leveling blocks managed by the OS/storage controller are **not** cryptographically overwritten.
