# Build and install Zaman

The audited version is `v0.1.0-rc.1`, version code 2. The repository currently requires authorized GitHub access.

## Build from source

1. Install an OpenJDK 25 JDK and point `JAVA_HOME` at it. The Gradle daemon requests version 25 even though the app targets Java 17.
2. Set `ANDROID_HOME` to an Android SDK installation. Install Platform 35, Build Tools 36.0.0, and Platform Tools. With Android SDK Command-Line Tools installed, run the following.

   ```sh
   sdkmanager "platforms;android-35" "build-tools;36.0.0" "platform-tools"
   ```

3. Clone the source, select the tag, and run the wrapper from the repository root.

   ```sh
   git clone https://github.com/yi435/Zaman.git
   cd Zaman
   git checkout v0.1.0-rc.1
   ./gradlew clean testDebugUnitTest assembleDebug assembleRelease
   ```

The first build downloads Gradle and dependencies. The repository contains the wrapper, settings and Room schema. An Android Studio installation, a copied `local.properties` file and production signing credentials are unnecessary. For a cold build Gradle needs access to its distribution and plugin repositories, Google Maven and Maven Central.

## Install a development build

Enable USB debugging, connect the phone, and accept its debugging prompt. With Android Platform Tools on your path, run the commands below.

```sh
adb devices
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

The Android plugin normally signs debug builds with the workstation’s debug certificate. Android accepts an in-place update when the package name and signing certificate match and the version code permits the update. If you switch to a build signed by another key, first **Save Backup** in Zaman and check the exported file. Then uninstall, install the new build, and **Restore Backup**. Save any drafts you want to keep before exporting.

## Inspect the release build

`app/build/outputs/apk/release/app-release-unsigned.apk` is the unsigned release output. It needs the chosen distributor's signature before installation or publication. The existing private test APK uses a debug certificate. [Signing choices and F-Droid build instructions](../FDROID_COMPATIBILITY.md)
