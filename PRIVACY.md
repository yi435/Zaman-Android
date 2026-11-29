# Privacy & Data Ownership

Study Timer is designed as a **100% offline, local-only** Android application (`com.studytimer.app`).

## 1. Offline Guarantees & Manifest Permissions

- **No network access**: `AndroidManifest.xml` does **not** declare `android.permission.INTERNET` or `ACCESS_NETWORK_STATE`.
- **No accounts, analytics, crash reporting, ads, or remote AI**: Zero SDK telemetry, zero cloud sync, and zero outbound requests.
- **Permissions declared (strictly local OS features)**:
  - `android.permission.SCHEDULE_EXACT_ALARM` — optional special access on Android 12+ for exact background timer completion alarms (falls back cleanly to inexact alarms if denied).
  - `android.permission.RECEIVE_BOOT_COMPLETED` — reconciles and reschedules an active timer after device reboot.
  - `android.permission.POST_NOTIFICATIONS` — optional runtime permission on Android 13+ for completion alerts, requested only from Settings.
  - No external storage permissions (`READ_EXTERNAL_STORAGE` / `WRITE_EXTERNAL_STORAGE`) are declared; export uses Android's system document picker (SAF).

## 2. Automatic Backup & Device Transfer Exclusion

`app/src/main/AndroidManifest.xml` sets:
- `android:allowBackup="false"`
- `android:fullBackupContent="@xml/backup_rules"`
- `android:dataExtractionRules="@xml/data_extraction_rules"`

Both `app/src/main/res/xml/backup_rules.xml` and `app/src/main/res/xml/data_extraction_rules.xml` explicitly exclude the app's root, file, database, shared preference, and external domains from Android Auto Backup (cloud backup) and device-to-device transfer so local study notes and sessions are never uploaded automatically without your action.

## 3. Stored Data & Exact On-Device Locations

All app data is stored inside Android's private app sandbox (`/data/data/com.studytimer.app/`):

1. **Room SQLite database (`databases/study_timer.db`, schema v1)**:
   - `study_sessions`: `id`, `mode`, `completionStatus`, `startedAtWallMs`, `endedAtWallMs`, `plannedDurationMs`, `durationMs`, `subjectId` (nullable FK), `topic` (nullable), `notes` (nullable), `isManualEntry`.
   - `subjects`: `id`, `name`, `colorHex`, `createdAtWallMs`.
   - `completion_drafts`: pending unsaved focus completions (`completionId`, `mode`, `phase`, `completionStatus`, `startedAtWallMs`, `endedAtWallMs`, `plannedDurationMs`, `actualDurationMs`, `createdAtWallMs`).
   - `active_timer_state`: single active/idle timer checkpoint row (`id = 1`, `mode`, `phase`, `status`, `segmentId`, `generation`, `completedFocusCountInCycle`, `plannedDurationMs`, `remainingAtAnchorMs`, `accumulatedElapsedMs`, `anchorElapsedRealtimeMs`, `anchorWallClockMs`, `anchorBootCount`, `startedWallClockMs`, `recoveryNotice`).
2. **Preferences DataStore (`files/datastore/study_timer_prefs.preferences_pb`)**:
   - Base timer settings (`focus_minutes`, `short_break_minutes`, `long_break_minutes`, `long_break_interval`, `custom_countdown_minutes`, `auto_start_break`, `auto_start_next_focus`).
   - Named timer presets (`saved_presets_json`, `active_preset_id`) and active bounded one-session override (`one_session_override_v1`, automatically cleared once the single session completes, resets, skips, switches mode, or on bulk study-data erase).
   - Convenience selection (`last_selected_subject_id`).
   - Appearance & screen settings (`theme_mode`, `accent_palette`, `keep_screen_on_while_running`).
   - Completion alert settings (`completion_sound`, `completion_vibration_enabled`).
3. **Ephemeral UI state (not persisted to disk)**:
   - Study Companion generated plans live in `CompanionViewModel` memory only and are discarded on process death or when cleared.

## 4. User-Directed Export Scope & Destination

- **Settings > Data & Privacy > Export JSON** opens Android's Storage Access Framework (`ActivityResultContracts.CreateDocument` with MIME type `application/json`, default filename `studytimer-export-YYYY-MM-DD.json`).
- **Destination control**: The app writes UTF-8 JSON strictly to the document URI you choose in the system picker (local Downloads, Documents, SD card, or any document provider you explicitly pick). No background copies or hidden temporary files are created.
- **Archive contents (`schemaVersion = 1`)**: Metadata (`schemaVersion`, `appPackage`, `appVersionName`, `exportedAtWallMs`, `exportedAtIsoUtc`, `subjectCount`, `sessionCount`), `subjects`, and `sessions` read inside a single consistent Room transaction.
- **Not included in export**: App preferences (theme, accent, alert channels, presets), pending unsaved completion drafts, and ephemeral Companion plans.
- **Import limitation**: This prototype provides readable versioned export for personal backup and inspection; **in-app JSON import is not included**.
- Once exported outside the app's sandbox, the exported file is governed by the permissions and backup/sync settings of the destination folder or storage provider you chose.

## 5. Deletion Semantics (Individual & Bulk)

- **Individual deletion**: Sessions can be deleted from History; subjects can be deleted from Subjects (preserving linked sessions by setting `subjectId = NULL`).
- **Bulk erase (`Settings > Data & Privacy > Erase Study Data`)**:
  - Requires explicit confirmation and runs inside a serialized Room transaction coordinated with `TimerRepository`.
  - **Deletes**: All rows in `study_sessions`, `subjects`, and `completion_drafts`; resets `active_timer_state` to `IDLE` while incrementing `generation` and cancelling any pending `AlarmManager` alarm so a previously queued broadcast cannot recreate drafts or sessions; clears `last_selected_subject_id` in DataStore; and automatically clears any retained Companion plan referencing a deleted subject.
  - **Preserves**: Appearance, alert preferences, base timer settings, and saved timer presets so the app remains configured for continued use.
- **Uninstall / Android "Clear storage"**: Removes the entire app sandbox (`study_timer.db` and `study_timer_prefs.preferences_pb`), leaving any files you previously exported to external destinations untouched.
- **No cryptographic/hardware secure-erase claim**: Bulk erase executes standard SQLite `DELETE` operations and updates app files via Android APIs. SQLite freelist pages, WAL journal remnants prior to checkpoint/vacuum, and flash wear-leveling blocks managed by the OS/storage controller are **not** cryptographically overwritten. Do not treat in-app deletion as forensic or hardware-level secure erasure.
