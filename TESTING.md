# Testing

## Slice 1 baseline

The first independent QA run used the Linux x86_64 Android Studio emulator and the `Pixel_7_API_35` AVD. The device reported Android 15 and API 35. All sessions created during these checks were emulator test data.

### Build and unit tests

Run the command below from the project root with the JDK and SDK paths for your host.

```bash
JAVA_HOME="$HOME/Applications/android-studio/jbr" \
ANDROID_HOME="$HOME/Android/Sdk" \
./gradlew testDebugUnitTest assembleDebug --no-daemon --rerun-tasks --console=plain
```

The build completed with 46 executed Gradle tasks. All 13 JUnit tests passed with zero failures, errors, or skips. The timer suite tests elapsed-time anchors, phase transitions, discontinuities across boots, early completion, and alarm idempotency. The learning suite checks weekly totals and the default goal-calculator fallback.

- Unit test report at `app/build/reports/tests/testDebugUnitTest/index.html`
- Debug APK at `app/build/outputs/apk/debug/app-debug.apk`

### Emulator

Boot the Pixel 7 profile from Android Studio's Device Manager. The command below launches the same profile from a terminal.

```bash
"$HOME/Android/Sdk/emulator/emulator" -avd Pixel_7_API_35
```

Use the serial shown by `adb devices -l`. The test device was `emulator-5554`.

```bash
study_adb="$HOME/Android/Sdk/platform-tools/adb"
"$study_adb" devices -l
"$study_adb" -s emulator-5554 shell getprop ro.build.version.sdk
"$study_adb" -s emulator-5554 install -r app/build/outputs/apk/debug/app-debug.apk
"$study_adb" -s emulator-5554 shell am start -W -n com.studytimer.app/.MainActivity
```

For the background completion test, grant both types of access on the test emulator and set the countdown to one minute in Focus. Confirm that the app has moved to the background before killing its process. Wait for the deadline with the screen asleep, then wake and unlock the emulator.

```bash
"$study_adb" -s emulator-5554 shell cmd appops set com.studytimer.app SCHEDULE_EXACT_ALARM allow
"$study_adb" -s emulator-5554 shell pm grant com.studytimer.app android.permission.POST_NOTIFICATIONS
"$study_adb" -s emulator-5554 shell input keyevent KEYCODE_HOME
"$study_adb" -s emulator-5554 shell am kill com.studytimer.app
"$study_adb" -s emulator-5554 shell input keyevent KEYCODE_SLEEP
```

### Observed results

| Workflow | Result |
| --- | --- |
| First launch and default Pomodoro | Displayed 25:00. The timer started and stayed active after notification permission was denied. |
| Pause, resume, and reset | The paused readout stayed fixed. Resume continued from the paused value. Reset restored 25:00. |
| Background and force-stop recovery | The running Pomodoro elapsed while away from the app and recovered on relaunch after a force-stop. |
| Stopwatch | Counted up from zero. Finish created a draft. Saving updated the session count, which persisted after force-stop and relaunch. |
| Finish early and discard | Created an early-finish draft. Discard left the saved session count unchanged. |
| Countdown, process death, and screen-off alarm | The one-minute countdown continued after the background app process disappeared. A completion notification was present with the screen asleep. Reopening revealed the draft, and saving updated the weekly total to one minute. |
| Running countdown across an Android reboot | Started a new one-minute countdown and ran `adb -s emulator-5554 reboot`. The device boot count advanced from 2 to 3. A new completion notification appeared before the app reopened. Reopening showed a single discardable draft. |
| Overdue force-stop with both permissions denied | A matching completion alarm was scheduled without exact-alarm access. Force-stop left the app process absent through the deadline. Relaunch recovered one discardable draft and left saved sessions unchanged. |
| Navigation | Opened Focus, Statistics, Companion, and Settings. The companion and customization features are pending. |

The APK permission list contained exact alarm, boot completion, and notification permissions. It contained no Internet or foreground service permission. The baseline manifest enabled Android Auto Backup, which needs correction before delivery. The baseline also showed a notification permission prompt on Start and prompted again after a denial and cold relaunch. The corrected build below addresses both issues.

## Corrected Slice 1 build

The same Gradle command ran 46 tasks and produced a new APK. All 15 JUnit tests passed. The two added tests cover break-only Skip in queued, running, and paused states and ordered session timestamps after a same-boot backward clock change. The timestamp test also verifies that actual tracked duration stays accurate.

Reinstalling with `adb -s emulator-5554 install -r` preserved the two saved sessions from the baseline run. After resetting the app's notification permission flags, Start began Pomodoro without opening a permission prompt. Starting again after a force-stop also stayed on Focus. No Skip control appeared during active focus. The optional Settings action opened the permission prompt, showed denial, and reflected the enabled state after permission was granted in Android Settings.

The built manifest sets `allowBackup=false` and references both legacy and Android 12+ exclusions. Inspection of the packaged rules confirmed database and file exclusions for automatic cloud backup and device transfer. The APK still requests no Internet or foreground service permission.

```bash
study_aapt="$HOME/Android/Sdk/build-tools/35.0.1/aapt2"
study_apk="app/build/outputs/apk/debug/app-debug.apk"
"$study_aapt" dump permissions "$study_apk"
"$study_aapt" dump xmltree --file AndroidManifest.xml "$study_apk"
"$study_aapt" dump xmltree --file res/xml/data_extraction_rules.xml "$study_apk"
"$study_aapt" dump xmltree --file res/xml/backup_rules.xml "$study_apk"
```

### Checks deferred after Slice 1

- Verify natural Pomodoro break transitions through the emulator once short focus durations can be configured in the app. The pure timer suite already covers the 25/5/15 cycle and fourth-focus long break.
- Measure background delivery timing for inexact alarms in Doze. Inexact scheduling and overdue force-stop recovery are covered above.
- Run the remaining database, subject, statistics, theme, export, and Companion checks when those features are implemented.

## Slice 2A session history and subjects

The same fresh Gradle command ran 46 tasks. All 20 tests passed with zero failures, errors, or skips. Five new tests cover subject names and manual-session inputs.

An install-in-place on `Pixel_7_API_35` preserved a stopwatch session written by Slice 1. The Room row retained its ID, exact duration, and timestamps. The upgraded History screen listed the session.

| Pixel 7 workflow | Result |
| --- | --- |
| Add and rename a subject | Blank and case-insensitive duplicate names were rejected. A 52-character name, the rename dialog, and the keyboard worked in the tested portrait layout. |
| Log a manual session | The form rejected a zero duration. Saving a 45-minute entry with a subject and topic added it to the weekly total. |
| Quick save | The completion sheet preselected the recently used subject. Saving wrote the association to the session row. |
| Delete a subject | Confirmation identified the two linked sessions. After deletion both rows remained in Room with a null subject. |
| Delete a session | Confirming the manual session deletion removed its row and returned the weekly total to its earlier value. |
| Edit only a session topic | The baseline editor incorrectly changed duration from 4,479 ms to 60,000 ms and replaced both timestamps. The regression is assigned for correction. |

### Corrected timing edits

The fresh corrected build passed 24 unit tests. Four new cases cover preserving recorded timing for metadata-only edits and applying intentional duration and date edits independently.

On the Pixel 7, reinstalling the corrected build kept the baseline data. Updating only the topic of a 2,485 ms stopwatch session preserved its ID, actual and planned durations, start, and end exactly. Changing its duration to three minutes kept its exact end timestamp. Changing the date to yesterday then kept its duration and subsecond time of day. All mutations were checked directly against the emulator's Room database. The APK still requests no Internet permission.

## Slice 2B statistics

The fresh Gradle build passed all 30 unit tests. Six new tests cover local calendar boundaries, DST, time zones, metric counts, subjects, and archived ranges.

On the Pixel 7 emulator, four manual entries exercised the date filters. They totaled 10 minutes today, 30 minutes this week, 45 minutes this month, and 85 minutes across all time. The oldest entry was dated January 1, 2000. The weekly chart showed 30 minutes, the daily chart exposed separate 20- and 10-minute bars for Saturday and Sunday, and tapping Saturday updated the detail strip. The November chart scrolled to the latest entry. In the baseline, its opening viewport still showed early November while the detail strip highlighted the latest entry.

Changing the emulator zone from `Africa/Casablanca` to `Pacific/Honolulu` with `adb -s emulator-5554 shell cmd alarm set-timezone` and reopening changed November's total from 45 to 30 minutes. Restoring the original zone and its automatic detection setting restored the 45-minute result.

Deleting Mathematics moved its 30 minutes into Unassigned and preserved the session rows. Deleting the only current-day session made Today's total zero and showed the empty chart state. The chart values and subject totals were inspected through Android's UI hierarchy. TalkBack was not exercised.

### Corrected scrolling charts

The fresh build passed 31 tests. The new test covers the default highlighted bucket and initial position for a scrollable chart. On the Pixel 7, the month view opened with the selected late-month bar visible. Horizontal scrolling still worked, and switching to Week and back restored the correct month view. The selected bar remained visible with the resolution temporarily reduced to 960x2133. The emulator was restored to its standard size after the check.

## Slice 3A timer settings and presets

The fresh build passed 38 unit tests. The seven added cases cover input and codec behavior, preservation of base preferences, active timer non-interference, idle display and Start agreement, and interval changes.

The previous APK set a 25-minute countdown. Installing Slice 3A in place preserved it. The new preset editor rejected a blank name and saved a named preset with a 1-minute focus, 1-minute short break, 2-minute long break, 2-focus cadence, and 3-minute countdown. The selection survived force-stop and another install-in-place. Switching presets while a 25-minute timer was running and editing a preset while paused left the stored timer state, segment ID, generation and clock anchor unchanged.

With both transition options enabled, real elapsed time took the emulator through a 1-minute focus, 1-minute short break, another 1-minute focus, and a running 2-minute long break. Both saved Room sessions had an exact study duration of 60,000 ms. Skip Break and Stop Cycle returned Focus to its initial position. Deleting the active preset restored the base 25/5/15 durations and the 25-minute countdown without removing the sessions.

```bash
JAVA_HOME="$HOME/Applications/android-studio/jbr" \
ANDROID_HOME="$HOME/Android/Sdk" \
./gradlew lintDebug --no-daemon --console=plain
```

Lint completed with 26 warnings and zero errors. The UI hierarchy showed that the existing auto-transition switches lacked accessible names. The appearance task includes labeling those switches.

## Slice 3B appearance and screen behavior

The fresh build passed 42 unit tests. The four new cases cover the default appearance, system-mode resolution, invalid preference fallbacks, and the keep-screen-on condition matrix.

On the Pixel 7, screenshot pixel counts confirmed dark Indigo on first launch and Light Emerald after selecting both and relaunching the app. The light status bar used the dark-icon appearance flag. Switching the emulator's night mode with `adb -s emulator-5554 shell cmd uimode night yes` and `night no` updated the System theme while Settings remained open and the active segment's ID, generation, phase, and planned duration stayed the same. The original Android setting was restored.

The UI hierarchy exposed each auto-transition switch and the keep-screen-on switch with its label and checked state. The Activity window's `KEEP_SCREEN_ON` flag was present only when the enabled setting and foreground running timer coincided. It cleared on pause, background, disabling the preference, and reset. The APK retained the same permissions and requests no wake-lock permission.

Contrast review measured white on the light Emerald break color at 4.10:1, dark muted text on the standard surface at 3.91:1, and light muted text on the canvas at 4.44:1. The next appearance follow-up corrects those informational colors.

## Slice 3C completion alerts and contrast

The fresh build passed 46 tests. The packaged app contains the Chime and Soft Bell WAVs. Both decoded locally at 22,050 Hz. The APK requests the same permissions as Slice 3B.

On the Pixel 7, `adb -s emulator-5554 shell dumpsys notification --noredact` showed the original system default channel plus separate Chime, Soft Bell, vibration-only, and fully silent channels. The sound URI and vibration flags matched the selected combination. Changing alert options during a 1-minute countdown kept its active timer state unchanged. The completion used the newest silent channel, produced a visual notification with no sound or vibration configured, and made an exact 60,000 ms draft available to save. After a force-stop, another countdown used the selected Soft Bell channel. The headless emulator checks validate notification posting and channel configuration. They do not measure acoustic playback or physical vibration.

The corrected color-pair contrast is 5.93:1 for the light Emerald break button. Dark and light muted text reached at least 4.52:1 and 4.77:1 respectively across their standard backgrounds.

### Stable resource names

A fresh corrected build passed 47 tests. An in-place install left the original registered test channel unchanged. With fresh app data, Android stored the bundled URIs as `android.resource://com.studytimer.app/raw/chime_gentle` and `android.resource://com.studytimer.app/raw/bell_soft`, with vibration settings intact. The default channel still used the system sound.

## Slice 4 local Companion

The fresh build passed 51 tests, including four Companion tests for invalid and short inputs, exact plan duration, section distribution, and history guidance.

The Pixel 7 ran with airplane mode enabled and Wi-Fi disabled. The Companion displayed empty-history guidance, rejected a zero-minute input, and produced a one-minute focus plan. It also produced a 60-minute plan for Mathematics with 55 minutes of focus, a five-minute break, and three sections distributed across two focus blocks. The plan survived tab navigation and could be cleared. Opening Focus from the plan preserved the already running segment, its ID, generation, mode and planned duration.

Saving a real 45-minute Mathematics entry from the History UI updated the weekly summary and active-day count. Deleting it brought back the empty state. The same saved record and its deletion were tested with network access disabled. The emulator's prior network configuration was restored after the checks. The APK still requests no Internet permission.


## Final v0.1.0 verification

From the project root, the combined verification completed all 55 Gradle tasks. JUnit reported 54 passed, zero failures, errors or skips. Lint reported zero errors and 30 warnings. The build produced `app/build/outputs/apk/debug/app-debug.apk`.

```bash
JAVA_HOME="$HOME/Applications/android-studio/jbr" \
ANDROID_HOME="$HOME/Android/Sdk" \
./gradlew testDebugUnitTest assembleDebug lintDebug --no-daemon --rerun-tasks --console=plain
```

Final export and erase tests used the Pixel 7 Android 15 API 35 AVD in a disposable emulator session started with `-read-only`. The fixture was a saved Mathematics session entered through the previous APK, including a topic and notes.

| Workflow | Outcome |
| --- | --- |
| Upgrade | `adb install -r` retained the fixture's ID, exact timestamps, duration, subject association, topic, and notes. |
| Cancel export | Android's file picker returned to Settings with a cancellation message. The saved session remained. |
| Save export | The Android Downloads picker wrote a UTF-8 JSON archive. The parsed schema v1 archive matched the fixture's IDs, exact times, duration, completion status, linked subject, optional text, and manual-entry flag. |
| Cancel bulk erase | Cancel left the stored session and running countdown intact. |
| Confirm bulk erase | Removing a subject, a saved session, and a pending draft reset an active countdown. The Room tables became empty, the Companion plan bound to that subject cleared, and the selected Emerald accent and one-minute countdown still applied. |
| Cross the erased timer's deadline | Waiting beyond the old deadline created no draft or session. The copy in Downloads remained readable, and a new countdown could start, pause, and reset. |

The final APK retains `allowBackup=false`, legacy backup exclusions, and Android 12+ extraction rules. It requests no Internet or storage permission. The emulator suite covers inexact alarm scheduling and recovery, while exact delivery was measured after process death, with the screen asleep, and after reboot. Inexact delivery delay in Doze, audible playback, physical vibration, and TalkBack operation were outside the measured coverage.

## Reading Room timer-first revision

A fresh `./gradlew testDebugUnitTest assembleDebug --offline --no-daemon --rerun-tasks --console=plain` build completed and passed all 63 JVM tests. The on-device checks used a separate Pixel 7 Android 15 API 35 AVD on `emulator-5556` with a test fixture from the baseline APK.

- Upgrading with `adb install -r` preserved the existing saved session and the paused Pomodoro's mode, phase, segment ID, generation, planned duration, and exact remaining time.
- Fresh install opened at `00:00` in the count-up Focus mode. Starting, taking a one-minute timed break and returning to Focus, then saving wrote the exact pre-break study time.
- Full screen hid the app navigation. The running clock advanced in full screen. Tapping the clock revealed Pause, and Back returned to the same paused timer. Android showed its standard immersive-mode hint on first entry.
- A one-off one-minute Countdown restored the 30-minute default after Finish Early.
- A one-off one-minute Pomodoro survived force-stop and relaunch, queued the selected one-minute break at completion, and restored the 25-minute saved focus length after Skip Break.

The APK retained its existing permissions and requests no Internet access.
