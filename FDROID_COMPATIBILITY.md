# F-Droid compatibility

**Status on 5 December 2026.** Zaman's tagged RC built with fdroidserver 2.4.6 and passed its source and binary scans. Official inclusion still requires public licensed source, redistributable assets and F-Droid's review. The checked-in recipe is a disabled draft. [Release audit](RELEASE_AUDIT.md) · [Draft metadata](fdroid/metadata/com.studytimer.app.yml)

## Inclusion checks

| Official requirement | Zaman evidence |
| --- | --- |
| Public, buildable FLOSS source | Clean builds passed from Git. The remote is private and the owner has not chosen a root license. |
| Freely licensed dependencies from accepted sources | Release modules resolve from Google Maven and Maven Central. 142 external module coordinates declare or inherit Apache-2.0 and one declares BSD-3-Clause. Debug tooling, KSP/Room's compiler and JUnit are outside the shipped runtime. |
| Redistributable assets | Four bundled font families have OFL notices in the repository. The launcher art and two WAV alerts need a documented rights chain. The prepared source bundles the four OFL notices and third-party library notices. |
| Tracking, ads and network | Neither the app's manifest nor the built APK requests internet. Source inspection, dependency resolution and the binary scanner found no proprietary tracker or ad SDK. |
| No private build inputs | A cold Gradle build succeeded using the tracked code and public dependency repositories, without a copied `local.properties` or release keystore. F-Droid generated its own SDK path files. |
| Upstream listing and identity | The draft uses `com.studytimer.app`. Fastlane text, a 512-pixel icon, three phone screenshots and a version-code changelog are prepared locally. fdroidserver read all four English text fields, indexed the icon and imported all three phone screenshots. They must be in the selected public release revision. |

F-Droid accepts specified trusted Maven sources for FLOSS libraries. An allowed repository by itself does not establish the license of an individual artifact. Artwork and fonts also need redistribution rights. Maintainers make the final inclusion decision. [Inclusion policy](https://f-droid.org/en/docs/Inclusion_Policy/) · [Submission guide](https://f-droid.org/en/docs/Submitting_to_F-Droid_Quick_Start_Guide/) · [Listing format](https://f-droid.org/en/docs/All_About_Descriptions_Graphics_and_Screenshots/)

F-Droid also expects active public development for at least three months unless the app has demonstrated users, its author maintains other F-Droid apps, or it was developed for an event. Zaman’s audited history ran from 29 November to 1 December in a private repo. No exemption was evidenced. A public GitHub release can begin that period. [Quality control criteria](https://f-droid.org/en/docs/Inclusion_Policy/#quality-control)

## Build recipe

| Field | Value tested or prepared |
| --- | --- |
| Source | `https://github.com/yi435/Zaman.git`, Git tag `v0.1.0-rc.1`, commit `2a903e2674614ce7fc08ce612ea7239f4344affb` |
| Version | `0.1.0-rc.1` / `2` |
| Module | `subdir: app`, no flavor, `gradle: [yes]` runs `assembleRelease` |
| Local equivalent | From root, `./gradlew :app:assembleRelease` |
| Unsigned APK | `app/build/outputs/apk/release/app-release-unsigned.apk` |
| F-Droid test output | `tmp/com.studytimer.app_2.apk` in the fdroiddata working directory |
| SDK and host | Platform 35, Build Tools 36.0.0, Linux with OpenJDK 25, Gradle 9.4.1. No app-specific NDK toolchain. |

AGP 9.1.1 lists minimum Gradle 9.3.1, JDK 17, Build Tools 36.0.0 and built-in Kotlin 2.2.10. Zaman pins the Gradle **daemon** to 25. Gradle supports running on Java 25 from 9.1.0. F-Droid documents JDK 25 on Debian Trixie. Its fdroiddata CI uses the Trixie buildserver image. The draft installs Debian's headless JDK 25 so the daemon can use a local JDK without following its Foojay download URLs. The project targets Java 17 bytecode. No AGP, Kotlin or SDK upgrade is required by these checks. [AGP compatibility](https://developer.android.com/build/releases/agp-9-1-0-release-notes) · [Gradle compatibility](https://docs.gradle.org/9.4.1/userguide/compatibility.html) · [F-Droid toolchains](https://f-droid.org/en/docs/Reproducible_Builds/) · [Debian package](https://packages.debian.org/trixie/openjdk-25-jdk-headless) · [fdroiddata CI](https://gitlab.com/fdroid/fdroiddata/-/blob/master/.gitlab-ci.yml)

### Local F-Droid verification

The disabled draft parsed with `fdroid readmeta`. On a temporary enabled copy with the production URL, `fdroid lint com.studytimer.app` reported exactly one finding, the missing approved project license (default `Unknown`). Disabled entries skip app lint, so linting only the disabled file would give a misleading result.

For the build, the local fixture enabled the entry and pointed `Repo` at a local Git mirror of the pinned commit. A checked-out source directory supplied the initial Git timestamp for the standalone fdroidserver run. JDK 25 was already installed, so the host runner skipped the VM-only `sudo` step. F-Droid selected Gradle 9.4.1 using its own wrapper, removed the upstream wrapper JAR during source scanning, built the app and scanned its DEX and signing blocks. No scanner exceptions, forced builds or ignored findings were used.

```sh
fdroid build --test --no-tarball --scan-binary --stop com.studytimer.app:2
```

The F-Droid result exactly matched both local Gradle release outputs. The unsigned RC had no APK Signing Block. The private tester APK contained ordinary verity padding (`0x42726577`). F-Droid identifies encrypted dependency metadata by a different ID (`0x504B4453`), which was absent from the inspected artifacts. AGP generated a dependency-data intermediate during assembly, but it was absent from that APK. Recheck the final signed artifact for extra blocks if signing through AGP. [F-Droid wrapper](https://gitlab.com/fdroid/gradlew-fdroid) · [Metadata reference](https://f-droid.org/en/docs/Build_Metadata_Reference/)

### Independent environment and signature rehearsal

On the same physical machine, a fresh copy of the **official fdroiddata Trixie CI image** built the tag using Debian OpenJDK 25.0.5.1, newly installed Android Platform 35 and Build Tools 36.0.0, and `gradlew-fdroid` at `ac23ffb5285c0c0961a677e310dd58ef90531057`. The image digest was `sha256:dee12d536b891127ee984a699ce6542486f652b740f9f8ed56a9fa5b9c8a2bf2`. The unsigned SHA-256 matched the host builds. This was a local run of the CI image. A second build with the seven new notice files also matched the prepared host APK. Launching the wrapper from Java 21 with Debian JDK 25 installed verified that the daemon criteria work without changing the system default. An official F-Droid submission or production build has not occurred.

Signing details mattered even with identical unsigned bytes. A temporary copy signed with Build Tools 36.0.0 defaults installed on the emulator, but fdroidserver's signature copier rejected its v1 compression. A v2/v3-only trial with default ZIP realignment also failed verification. With the **same existing test key**, `--v1-signing-enabled false --v2-signing-enabled true --v3-signing-enabled true --v4-signing-enabled false --alignment-preserved true`, fdroidserver's `verify_apks` succeeded against **both** the local F-Droid output and the clean Debian build. These were scratch artifacts. Record signing tool/version and alignment settings if the owner chooses developer signing. [F-Droid notes on apksigner](https://f-droid.org/en/docs/Reproducible_Builds/)

## Choose a signing path before distribution

| Decision | F-Droid signs its build | Developer signs, F-Droid reproduces |
| --- | --- | --- |
| Who signs | F-Droid builds the public source and signs its APK with its app key. | The owner signs a release APK. F-Droid independently builds the source and verifies the result using the upstream signature. |
| Benefit | Simplest route to a first F-Droid release. The owner can distribute solely through F-Droid without managing a production key. | GitHub and F-Droid can distribute APKs with the same certificate. Users can switch between them and receive compatible updates. |
| Maintenance | A separately developer-signed APK uses another certificate. To switch, users normally export, uninstall, install and restore. | The owner must protect the production key and keep build tools, source, unsigned bytes and upstream binary URLs reproducible. A verification mismatch blocks that release. |
| Metadata when approved | Use the normal source recipe and omit upstream binary verification fields. | Set a versioned `Binaries` URL (or build-level `binary`) and the real public certificate SHA-256 in `AllowedAPKSigningKeys` and verify the signed binary with F-Droid tooling. |

**Recommendation.** If F-Droid will be the primary download, let F-Droid sign. If seamless GitHub ↔ F-Droid updates are a release requirement, choose developer signing before issuing the first public APK and run a verification rehearsal with that exact signed APK. The existing RC is debug-signed. Testers should save wanted drafts and export a backup before changing to either production certificate. The matching unsigned builds are encouraging evidence for reproducibility, but neither signing path has been selected and no production signature has been verified. [Reproducible builds](https://f-droid.org/en/docs/Reproducible_Builds/) · [F-Droid signing](https://f-droid.org/en/docs/Signing_Process/)

## Moving the draft to fdroiddata

After owner approval, include the license, notices, metadata, screenshots and changelog in a public source revision. Select a stable version and a higher unused version code. Pin its exact commit, update the version fields and changelog filename, fill the approved SPDX license and clear `Disabled`. Keep automatic updates off until the release tag convention is settled. Then run metadata lint, source/binary scanning and the build again in a local fdroiddata checkout. Open a submission only when the owner is ready. [Step-by-step submission guide](https://f-droid.org/en/docs/Submitting_to_F-Droid_Quick_Start_Guide/)
