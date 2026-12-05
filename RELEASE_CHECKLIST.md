# Zaman’s first public release

**Prepared privately on 5 December 2026.** The source for version `0.1.0` (code `3`) builds at `724a66f4c5856ff306033f2c0538367beab723b5`. The intended stable tag is `v0.1.0`. Public release and F-Droid submission each require the owner's approval.

## Release decisions

| Item | Status |
| --- | --- |
| Project license | Apache-2.0 approved. The root license covers the original code and generated alert tones. Existing library and font licenses still apply. [License](LICENSE) |
| Artwork and audio | Both shipped WAVs match the recovered project generator byte for byte. The supplied launcher logo and derived store icon still need a rights record or a cleared replacement. Replacing them at the tip leaves the old copies in Git history and the tester APK. [Artwork details and fallback](LICENSING_AUDIT.md#what-we-need-for-the-logo) |
| Permanent Android ID | `io.github.yi435.zaman`, using the GitHub namespace controlled by the owner. The private tester used `com.studytimer.app`. |
| Distribution and signing | Recommended plan is F-Droid signing as the primary channel. From GitHub, link to the signed F-Droid APK and the F-Droid listing after acceptance. If a GitHub-hosted file is wanted, verify and mirror the exact official APK. [Signing and submission](FDROID_COMPATIBILITY.md#signing-strategy) |

The tester and stable app can be installed side by side. Save any drafts you want to keep, choose **Settings → Backup & Data → Save Backup** in the tester, and **Restore Backup** in the stable app. Check your sessions before removing the tester. [Android application ID](https://developer.android.com/build/configure-app-module#set-application-id)

## Before making GitHub public

1. Clear the launcher and Fastlane icon, including historical copies that would become public. Verify the source commit includes the Apache-2.0 root license, third-party notices and the final app ID.
2. Review what GitHub will expose. The history scan found one personal email identity in Git author/committer records and local account paths in older README and learning notes. The history was preserved. Use a GitHub noreply address for future commits if preferred. The existing `v0.1.0-rc.1` prerelease has a debug-signed APK attached. The current README has no tester download link. Remove the attachment with owner authorization before switching visibility, or explicitly approve keeping it as a labeled historical test build after clearing its artwork.
3. Commit the approved materials, check `versionName = "0.1.0"` and `versionCode = 3`, and date the stable changelog entry when releasing. Check the English listing, screenshots and `fastlane/metadata/android/en-US/changelogs/3.txt` at the selected commit. If code 3 has already been distributed as stable, allocate a higher code for a different build.
4. From a fresh checkout of that exact commit, run `./gradlew clean testDebugUnitTest :app:assembleRelease`. Record the SHA-256 of `app/build/outputs/apk/release/app-release-unsigned.apk`. Inspect its ID, version, permissions and packaged notices. Install a test-signed copy on an emulator for smoke testing. Keep the unsigned and test-signed artifacts local. [Build and install](docs/BUILDING.md)
5. On explicit publication approval, change repository visibility in **Settings → General → Danger Zone**, tag the verified source with the annotated tag `v0.1.0`, push that tag, and create the GitHub release from it using the stable changelog. GitHub supplies source archives. The release page can link to F-Droid and the direct APK once an official signed build exists. Record the date active public development begins.
6. In a clean, unauthenticated environment, run `git ls-remote https://github.com/yi435/Zaman.git 'refs/tags/v0.1.0^{}'`. The peeled commit must equal `git rev-parse 'v0.1.0^{commit}'` in the verified checkout. Confirm an anonymous clone of that commit includes the root license, cleared art, Fastlane files and source. Add public install links to the README and GitHub release when the F-Droid listing is live.

## Before submitting to F-Droid

- [ ] Record at least three months of active **public** development or document an applicable policy exception. The repository was private at the audit, so a qualifying start date is still open. Keep links to public activity from the actual start. [Quality criteria](https://f-droid.org/en/docs/Inclusion_Policy/#quality-control)
- [ ] Replace the private preparation pin in the disabled draft with the publicly verified tagged commit. Match the file name to the final APK ID, the SPDX identifier to its root license, and both version fields to the built APK. Confirm the repository and issue tracker open without credentials.
- [ ] In a local fdroiddata checkout, enable a copy of the reviewed recipe. Run `fdroid readmeta`, `fdroid lint <application-id>`, and `fdroid build --test --no-tarball --scan-binary --stop <application-id>:3`. Inspect the resulting APK and compare it with the verified Gradle build. Keep upstream binary and signing-key fields absent for F-Droid signing. [Exact build recipe](FDROID_COMPATIBILITY.md#build-recipe)
- [ ] After separate owner approval, open a merge request adding the final recipe to fdroiddata, or file a Request for Packaging with the public source, license and release tag. F-Droid maintainers decide inclusion and sign an accepted build. [Official submission guide](https://f-droid.org/en/docs/Submitting_to_F-Droid_Quick_Start_Guide/)

[Stable and RC verification evidence](RELEASE_AUDIT.md) · [Disabled draft](fdroid/metadata/io.github.yi435.zaman.yml)
