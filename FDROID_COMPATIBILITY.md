# F-Droid compatibility

**Stable preparation · 5 December 2026.** The checked-in recipe pins the private source for Zaman 0.1.0, version code 3. Public availability, a project license at the release commit, launcher rights and the owner's submission approval are outstanding. [Owner checklist](RELEASE_CHECKLIST.md) · [Disabled draft](fdroid/metadata/com.studytimer.app.yml)

## Inclusion checks

| Requirement | Evidence |
| --- | --- |
| Freely licensed source and assets | The draft proposes Apache-2.0. The root license awaits approval. Four font families have OFL notices. The recovered tone generator reproduces both bundled WAVs. A redistribution and adaptation grant is still needed for the supplied launcher and derived listing icon. [Licensing audit](LICENSING_AUDIT.md) |
| Build inputs | The repository includes the wrapper, version catalog and Room schema. Dependencies resolve from public repositories. The RC built with an empty dependency cache and no local project configuration or release key. The stable version uses the same toolchain and dependencies. |
| Release runtime | Of 143 external module coordinates, 142 declare or inherit Apache-2.0 and one declares BSD-3-Clause. The binary includes the library and font notices. The release APK requests no internet permission, and the audited runtime contains no tracking or advertising SDK. [Runtime inventory](docs/release-runtime-licenses.tsv) |
| Store listing | fdroidserver imported the English title, summary, description, code-3 release notes, 512 × 512 icon and three 720 × 1600 screenshots from the pinned source. The screenshots match the three README images byte for byte. |
| Public development | The current inclusion policy expects at least three months of active public development unless there is a proven user base, the author maintains other F-Droid apps, or the project was developed for an event. The repository is private. A qualifying start date or exception has yet to be documented. |

F-Droid maintainers assess eligibility and make the final inclusion decision. Record the actual date and links to public development when the project opens. [Inclusion policy](https://f-droid.org/en/docs/Inclusion_Policy/) · [Quality criteria](https://f-droid.org/en/docs/Inclusion_Policy/#quality-control) · [Fastlane listing format](https://f-droid.org/en/docs/All_About_Descriptions_Graphics_and_Screenshots/)

## Build recipe

| Field | Stable preparation |
| --- | --- |
| Repository and Git pin | `https://github.com/yi435/Zaman.git` · `58239276ee439719819d3ce64550da96e124f5a4` (private) |
| Application and version | `com.studytimer.app` · `0.1.0` · code `3` |
| Build | `subdir: app`, Gradle release task with no flavor. From the repository root, run `./gradlew clean testDebugUnitTest :app:assembleRelease`. |
| Unsigned output | `app/build/outputs/apk/release/app-release-unsigned.apk`. The local F-Droid test build writes `tmp/com.studytimer.app_3.apk`. |
| Build host | OpenJDK 25, Gradle 9.4.1, Android Platform 35 and Build Tools 36.0.0. No application-specific NDK build. |

AGP 9.1.1 lists minimum Gradle 9.3.1, JDK 17, Build Tools 36.0.0 and built-in Kotlin 2.2.10. Zaman pins the Gradle **daemon** to 25. Gradle supports running on Java 25 from 9.1.0. F-Droid documents JDK 25 on Debian Trixie. Its fdroiddata CI uses the Trixie buildserver image. The draft installs Debian's headless JDK 25 so the daemon can use a local JDK without following its Foojay download URLs. The project targets Java 17 bytecode. No AGP, Kotlin or SDK upgrade is required by these checks. [AGP compatibility](https://developer.android.com/build/releases/agp-9-1-0-release-notes) · [Gradle compatibility](https://docs.gradle.org/9.4.1/userguide/compatibility.html) · [F-Droid toolchains](https://f-droid.org/en/docs/Reproducible_Builds/) · [Debian package](https://packages.debian.org/trixie/openjdk-25-jdk-headless) · [fdroiddata CI](https://gitlab.com/fdroid/fdroiddata/-/blob/master/.gitlab-ci.yml)

### Validate the draft locally

The tracked recipe stays disabled. Its provisional `License: Apache-2.0` allows testing metadata syntax before the owner grants that license. Test an enabled copy in a local fdroiddata checkout. The submitted copy must point to the public commit that contains the actual grant.

```sh
fdroid readmeta
fdroid lint com.studytimer.app
fdroid build --test --no-tarball --scan-binary --stop com.studytimer.app:3
```

For the private rehearsal, a temporary Git URL rewrite supplied the exact commit from a local mirror. The recipe retained its production repository URL. The host already had JDK 25 and skipped the two VM-only apt commands. The local enabled recipe parsed and passed fdroidserver 2.4.6 lint. The stable verification results and artifact hash are recorded in the release audit. [Release evidence](RELEASE_AUDIT.md) · [Build metadata reference](https://f-droid.org/en/docs/Build_Metadata_Reference/)

### Release candidate reproducibility and signing rehearsal

On the same physical machine, a fresh copy of the **official fdroiddata Trixie CI image** built the RC tag `v0.1.0-rc.1` using Debian OpenJDK 25.0.5.1, newly installed Android Platform 35 and Build Tools 36.0.0, and `gradlew-fdroid` at `ac23ffb5285c0c0961a677e310dd58ef90531057`. The image digest was `sha256:dee12d536b891127ee984a699ce6542486f652b740f9f8ed56a9fa5b9c8a2bf2`. The unsigned SHA-256 matched the host builds. This was a local run of the CI image. A second build with the seven new notice files also matched the prepared host APK. Launching the wrapper from Java 21 with Debian JDK 25 installed verified that the daemon criteria work without changing the system default. An official F-Droid submission or production build has not occurred.

Signing details mattered even with identical unsigned bytes. A temporary copy signed with Build Tools 36.0.0 defaults installed on the emulator, but fdroidserver's signature copier rejected its v1 compression. A v2/v3-only trial with default ZIP realignment also failed verification. With the **same existing test key**, `--v1-signing-enabled false --v2-signing-enabled true --v3-signing-enabled true --v4-signing-enabled false --alignment-preserved true`, fdroidserver's `verify_apks` succeeded against **both** the local F-Droid output and the clean Debian build. These were scratch artifacts. Record signing tool/version and alignment settings if the owner chooses developer signing. [F-Droid notes on apksigner](https://f-droid.org/en/docs/Reproducible_Builds/)

## Signing strategy

| Decision | F-Droid signs its build | Developer signs, F-Droid reproduces |
| --- | --- | --- |
| Who signs | F-Droid builds the public source and signs its APK with its app key. | The owner signs a release APK. F-Droid independently builds the source and verifies the result using the upstream signature. |
| Benefit | Simplest route to a first F-Droid release. The owner can distribute solely through F-Droid without managing a production key. | GitHub and F-Droid can distribute APKs with the same certificate. Users can switch between them and receive compatible updates. |
| Maintenance | A separately developer-signed APK uses another certificate. To switch, users normally export, uninstall, install and restore. | The owner must protect the production key and keep build tools, source, unsigned bytes and upstream binary URLs reproducible. A verification mismatch blocks that release. |
| Metadata | Use the normal source recipe and omit upstream binary verification fields. | Set a versioned `Binaries` URL (or build-level `binary`) and the real public certificate SHA-256 in `AllowedAPKSigningKeys` and verify the signed binary with F-Droid tooling. |

**Distribution plan.** GitHub hosts source and tags. If the project is accepted, F-Droid builds from source, controls the production app key and distributes the signed APK. No production key is needed from the owner. The private tester uses a debug certificate. Save drafts and export study data before switching certificates. [F-Droid signing process](https://f-droid.org/en/docs/Signing_Process/)

## Submission

After the owner approves public distribution, verify the public tag anonymously, then pin its full commit in the recipe and confirm the final ID, code, name and SPDX license. Keep automatic updates off for this initial draft. Once the public-development requirement is met or an exception is substantiated, rerun the three commands above with the final ID and code in fdroiddata. Obtain separate approval before opening the inclusion request or metadata merge request. [Publication and submission steps](RELEASE_CHECKLIST.md) · [Official submission guide](https://f-droid.org/en/docs/Submitting_to_F-Droid_Quick_Start_Guide/)
