# First public release checklist

Use this with the exact commit that will ship. The December 5 checks cover the private RC, `v0.1.0-rc.1` (code 2). A later stable tag needs its own build results.

## Verified on the RC

- [x] Recorded the Git commit, annotated tag, package name, version and SDK levels from source and the assembled APK.
- [x] Built debug and unsigned release from two clean checkouts. All 121 tests passed in each.
- [x] Installed a temporary test-signed copy of the release variant on Android 15. Exercised start, pause, resume, finish, cold restart, draft saving and Stats.
- [x] Checked release dependencies, native libraries, manifest permissions, network usage and reachable Git history for recognizable credentials.
- [x] Built and scanned the exact tagged source with local fdroidserver. Its unsigned APK matched the two Gradle outputs.
- [x] Rebuilt in F-Droid’s Trixie CI image and verified a copied test signature against its output with the alignment-preserving signing settings.
- [x] Prepared and validated English Fastlane metadata, a 512 × 512 icon, three phone screenshots, a version-code changelog and a disabled draft build recipe.

## Verified in the prepared tree

- [x] Rebuilt with the seven third-party notice files, compared each against its source, and verified all 162 original APK entries remained byte-identical. All 121 unit tests passed.

## Owner decisions before public distribution

- [ ] **Choose the source license.** Apache-2.0 is recommended for its express patent grant and compatibility with the project's Android dependencies. MIT is a shorter permissive alternative. After approval, add the official text to root `LICENSE`, identify the covered work, and use the chosen SPDX identifier in metadata. [Licensing audit](LICENSING_AUDIT.md)
- [ ] **Clear the artwork and audio.** Record the author, origin and redistribution terms of the launcher logo and both bundled WAVs. Cover the derived listing icon and project screenshots. Retain evidence for any third-party permissions. If an asset cannot be cleared, replace or remove it before distribution.
- [ ] **Confirm the permanent package ID.** The exact F-Droid and Play listings were absent in the checks. Confirm the intended namespace and the owner's authority to use it.
- [ ] **Choose a signing path.** F-Droid signing is the simpler first release. Use developer signing if cross-channel updates matter, and verify the signed APK before rollout. Keep private keys outside Git. [Signing comparison](FDROID_COMPATIBILITY.md)

## Prepare the public tag

- [ ] Verify that all required third-party notices accompany the binary and source distribution. Inspect the final APK's notices and licenses, including fonts and the BSD protobuf component. [Dependency and asset findings](LICENSING_AUDIT.md)
- [ ] Review public-facing commit author details and old documentation in Git history. Choose the stable version name and a new, higher unused version code. Include the license, notices, README, privacy statement and Fastlane metadata in the release commit.
- [ ] Rerun the clean build, unit tests, release artifact inspection and emulator smoke test from that exact commit. Test alarms, notifications, backup/restore and signed upgrade behavior on the owner's phone during the test period.
- [ ] Verify the final APK's package, version, absence of internet permission and expected public certificate with `aapt2 dump badging`, `aapt2 dump permissions` and `apksigner verify --verbose --print-certs`. Compare unsigned bytes across independent environments if using upstream signatures. Record the final SHA-256.
- [ ] When ready, authorize making the source public and creating the release. Publish only an APK signed under the chosen production strategy. Update the README's private-test link to the actual public download. If F-Droid signs first, a public source release can precede the F-Droid binary.

## Prepare the F-Droid submission

- [ ] Replace the RC pin in `fdroid/metadata/com.studytimer.app.yml` with the exact public release commit and matching version/code. Update `fastlane/metadata/android/en-US/changelogs/<code>.txt`. Confirm the icon and screenshots at that revision.
- [ ] Fill the approved license, clear the draft disable reason and check the public repository and issue URLs without authentication. Configure upstream binary verification only if the owner chose that signing path.
- [ ] Copy the recipe to `metadata/com.studytimer.app.yml` in a local fdroiddata checkout. Run `fdroid readmeta`, `fdroid lint com.studytimer.app` and `fdroid build --test --no-tarball --scan-binary com.studytimer.app:<code>`. Resolve findings and test the output.
- [ ] Document the public development history or applicable exception under F-Droid’s three-month guideline. [Official quality criteria](https://f-droid.org/en/docs/Inclusion_Policy/#quality-control)
- [ ] Seek owner approval before opening a request for inclusion or merge request. Link an F-Droid download only after the listing exists.

[Release evidence](RELEASE_AUDIT.md) · [F-Droid build notes](FDROID_COMPATIBILITY.md) · [Build and install](docs/BUILDING.md)
