# F-Droid compatibility

**Stable preparation · 5 December 2026.** The checked-in recipe pins the private source for Zaman 1.0.0, version code 4. The project license is Apache-2.0. The public source tag and submission approval are pending. [Owner checklist](RELEASE_CHECKLIST.md) · [Disabled draft](../../fdroid/metadata/io.github.yi435.zaman.yml)

## Inclusion checks

| Requirement | Evidence |
| --- | --- |
| Assets | The owner’s redraw is used for both the Android launcher and the store icon. Fonts retain their OFL notices, and original tones are covered by Apache-2.0. [Licensing audit](LICENSING_AUDIT.md) |
| Build inputs | The repository includes the wrapper, version catalog and Room schema. Dependencies resolve from public repositories. The RC built with an empty dependency cache and no local project configuration or release key. The stable version uses the same toolchain and dependencies. |
| Release runtime | Of 143 external module coordinates, 142 declare or inherit Apache-2.0 and one declares BSD-3-Clause. The binary includes the library and font notices. The release APK requests no internet permission, and the audited runtime contains no tracking or advertising SDK. [Runtime inventory](../release-runtime-licenses.tsv) |
| Store listing | English metadata, code-4 changelog, three screenshots and the 512 × 512 icon are ready. |
| Public development | The current inclusion policy expects at least three months of active public development unless there is a proven user base, the author maintains other F-Droid apps, or the project was developed for an event. The repository is private. A qualifying start date or exception has yet to be documented. |

F-Droid maintainers assess eligibility and make the final inclusion decision. Record the actual date and links to public development when the project opens. [Inclusion policy](https://f-droid.org/en/docs/Inclusion_Policy/) · [Quality criteria](https://f-droid.org/en/docs/Inclusion_Policy/#quality-control) · [Fastlane listing format](https://f-droid.org/en/docs/All_About_Descriptions_Graphics_and_Screenshots/)

## Build recipe

| Field | Stable preparation |
| --- | --- |
| Repository and Git pin | `https://github.com/yi435/Zaman-Android.git` · `be296b5e460e50a631ef695daafb7bf480ef8747` (private) |
| Application and version | `io.github.yi435.zaman` · `1.0.0` · code `4` |
| Build | `subdir: app`, Gradle release task with no flavor. From the repository root, run `./gradlew clean testDebugUnitTest :app:assembleRelease`. |
| Unsigned output | `app/build/outputs/apk/release/app-release-unsigned.apk`. The local F-Droid test build writes `tmp/io.github.yi435.zaman_4.apk`. |
| Build host | OpenJDK 25, Gradle 9.4.1, Android Platform 35 and Build Tools 36.0.0. No application-specific NDK build. |

AGP 9.1.1 lists minimum Gradle 9.3.1, JDK 17, Build Tools 36.0.0 and built-in Kotlin 2.2.10. Zaman pins the Gradle **daemon** to 25. Gradle supports running on Java 25 from 9.1.0. F-Droid documents JDK 25 on Debian Trixie. Its fdroiddata CI uses the Trixie buildserver image. The draft installs Debian's headless JDK 25 so the daemon can use a local JDK without following its Foojay download URLs. The project targets Java 17 bytecode. No AGP, Kotlin or SDK upgrade is required by these checks. [AGP compatibility](https://developer.android.com/build/releases/agp-9-1-0-release-notes) · [Gradle compatibility](https://docs.gradle.org/9.4.1/userguide/compatibility.html) · [F-Droid toolchains](https://f-droid.org/en/docs/Reproducible_Builds/) · [Debian package](https://packages.debian.org/trixie/openjdk-25-jdk-headless) · [fdroiddata CI](https://gitlab.com/fdroid/fdroiddata/-/blob/master/.gitlab-ci.yml)

### Validate the draft locally

The upstream draft may be published on GitHub with the source. Its disabled status signals that it is preparation for F-Droid review. Test an enabled copy in a local fdroiddata checkout. Pin the public release commit with the root license and cleared assets in the submitting copy.

```sh
fdroid readmeta
fdroid lint io.github.yi435.zaman
fdroid build --test --no-tarball --scan-binary --stop io.github.yi435.zaman:4
```

For the private rehearsal, a temporary Git URL rewrite supplied the exact commit from a local mirror. The recipe retained its production repository URL. The host already had JDK 25 and skipped the two VM-only apt commands. An enabled copy parsed, passed lint and built with fdroidserver 2.4.6. See the release audit for build evidence by revision. [Release evidence](RELEASE_AUDIT.md) · [Build metadata reference](https://f-droid.org/en/docs/Build_Metadata_Reference/)

### Release candidate reproducibility and signing rehearsal

On the same physical machine, a fresh copy of the **official fdroiddata Trixie CI image** built an earlier private release candidate using Debian OpenJDK 25.0.5.1, newly installed Android Platform 35 and Build Tools 36.0.0, and `gradlew-fdroid` at `ac23ffb5285c0c0961a677e310dd58ef90531057`. The image digest was `sha256:dee12d536b891127ee984a699ce6542486f652b740f9f8ed56a9fa5b9c8a2bf2`. The unsigned SHA-256 matched the host builds. This was a local run of the CI image. A second build with the seven new notice files also matched the prepared host APK. Launching the wrapper from Java 21 with Debian JDK 25 installed verified that the daemon criteria work without changing the system default. An official F-Droid submission or production build has not occurred.

Signing details mattered even with identical unsigned bytes. A temporary copy signed with Build Tools 36.0.0 defaults installed on the emulator, but fdroidserver's signature copier rejected its v1 compression. A v2/v3-only trial with default ZIP realignment also failed verification. With the **same existing test key**, `--v1-signing-enabled false --v2-signing-enabled true --v3-signing-enabled true --v4-signing-enabled false --alignment-preserved true`, fdroidserver's `verify_apks` succeeded against **both** the local F-Droid output and the clean Debian build. These were scratch artifacts. Record signing tool/version and alignment settings if the owner chooses developer signing. [F-Droid notes on apksigner](https://f-droid.org/en/docs/Reproducible_Builds/)

## Signing strategy

| Decision | F-Droid signs its build | Developer signs, F-Droid reproduces |
| --- | --- | --- |
| Who signs | F-Droid builds the public source and signs its APK with its app key. | The owner signs a release APK. F-Droid independently builds the source and verifies the result using the upstream signature. |
| Benefit | Simplest route to a first F-Droid release. The owner can distribute solely through F-Droid without managing a production key. | GitHub and F-Droid can distribute APKs with the same certificate. Users can switch between them and receive compatible updates. |
| Maintenance | A separately developer-signed APK uses another certificate. To switch, users normally export, uninstall, install and restore. | The owner must protect the production key and keep build tools, source, unsigned bytes and upstream binary URLs reproducible. A verification mismatch blocks that release. |
| Metadata | Use the normal source recipe and omit upstream binary verification fields. | Set a versioned `Binaries` URL (or build-level `binary`) and the real public certificate SHA-256 in `AllowedAPKSigningKeys` and verify the signed binary with F-Droid tooling. |

**Approved for Zaman.** F-Droid will build and sign the APK if the app is accepted. From GitHub Releases, link to both the F-Droid listing and the official APK so visitors can download it without installing the F-Droid client. If the release needs a GitHub attachment, mirror the exact APK after F-Droid publishes it. Match its SHA-256 to the official download and check its package, version and signing certificate. Both copies then update the same installed app. The Android package ID, signing certificate and version code govern updates. [F-Droid signing process](https://f-droid.org/en/docs/Signing_Process/) · [Android app signing](https://developer.android.com/studio/publish/app-signing)

Goodtime’s GitHub README links to F-Droid. Its `3.3.0` GitHub release has source archives and no APK attachment, and its fdroiddata recipe builds the `fdroid` Gradle variant from source without upstream binary verification fields. Zaman can use the same setup and add a direct APK link from GitHub once listed. [Goodtime](https://github.com/adrcotfas/goodtime) · [Goodtime 3.3.0](https://github.com/adrcotfas/goodtime/releases/tag/3.3.0) · [Goodtime F-Droid recipe](https://gitlab.com/fdroid/fdroiddata/-/blob/master/metadata/com.apps.adrcotfas.goodtime.yml)

If a signed GitHub APK must be available **before** F-Droid accepts Zaman, decide on developer signing before publishing the first APK. Keep the production key backed up and offline. F-Droid must independently rebuild and verify each release to publish under the same signature. A separately signed developer build and an F-Droid-signed build would need a backup, reinstall and restore to switch. [F-Droid reproducible builds](https://f-droid.org/en/docs/Reproducible_Builds/)

## Additional distribution channels

| Channel | What Zaman would need |
| --- | --- |
| Obtainium via F-Droid | When the official listing is live, users can add its package-page URL in Obtainium. Obtainium follows the listing and installs its signed APK. There is no separate approval or app catalog submission for that setup. |
| Obtainium via GitHub Releases | Attach one installable APK to the matching public release. With the approved F-Droid signing plan, copy the exact F-Droid-signed APK after publication, verify the file hash and signer, and keep its signature. Users can add the GitHub repository URL in Obtainium. |
| IzzyOnDroid | IzzyOnDroid requires public libre source, Fastlane metadata and upstream release-key-signed APKs. It prefers APKs attached to tagged releases and uses a 30 MB size guideline. Zaman’s audited unsigned APK was about 15 MB. Its published AI policy generally rejects apps whose code includes generative AI output. Zaman’s documented AI-assisted development makes acceptance unlikely. An F-Droid-signed mirror does not meet the ordinary developer-signing requirement. |

[Obtainium sources](https://wiki.obtainium.imranr.dev/sources/) · [IzzyOnDroid inclusion and AI policies](https://izzyondroid.org/docs/general/AppInclusionPolicy/)

**Recommended path.** Keep F-Droid signing and support Obtainium through the official listing first. Attach the same signed APK to GitHub Releases if users want to follow that source. A developer-signed APK for earlier GitHub installs would require approval of a different signing strategy. To let those early installations update from F-Droid, use F-Droid’s reproducible upstream-signature path and verify it before publishing the first production APK. [F-Droid reproducible builds](https://f-droid.org/en/docs/Reproducible_Builds/)

## Submission

After the owner approves public distribution, verify the public tag anonymously, then pin its full commit in the recipe and confirm the final ID, code, name and SPDX license. Keep automatic updates off for this initial draft. Once the public-development requirement is met or an exception is substantiated, rerun the three commands above with the final ID and code in fdroiddata. Obtain separate approval before opening the inclusion request or metadata merge request. [Publication and submission steps](RELEASE_CHECKLIST.md) · [Official submission guide](https://f-droid.org/en/docs/Submitting_to_F-Droid_Quick_Start_Guide/)
