# Zaman 1.0.0 release checklist

Zaman **1.0.0**, version code **4**, was published as source on 6 December 2026 with application ID `io.github.yi435.zaman` and an Apache-2.0 license. F-Droid signing is approved. [GitHub source release](https://github.com/yi435/Zaman-Android/releases/tag/v1.0.0)

## GitHub release

1. The regression test passed. Android restored and re-exported a long topic and note with both saved sessions intact.
2. The owner’s redraw is installed in both launcher variants and the 512 × 512 Fastlane icon. The original PNG and Apache-2.0 terms are in the repository. [Artwork paths](LICENSING_AUDIT.md#final-artwork)
3. Review public Git details. Earlier commits still contain a personal author email and local machine paths in old documents. The private tester release and tag were removed. The new repository starts from the cleaned history. Keep the archive private because GitHub still serves unreachable artwork there by its old IDs to authenticated requests. Testers with the old app installed can export a backup and restore it into the new app.
4. The 1.0.0 release built with 122 passing tests and zero lint errors. Before announcing an installable build, verify on a phone that a timer completes with the screen locked, notification controls work, and a backup restores. [Build instructions](../BUILDING.md)
5. The annotated tag `v1.0.0`, release notes and issue tracker are publicly accessible. Active public development starts on 6 December 2026.

## F-Droid submission

1. F-Droid generally asks for three months of active public development. Its policy lists exceptions for a proven user base, authors who already maintain F-Droid apps, and apps developed for an event. Keep links to public activity from the actual start date. [Inclusion policy](https://f-droid.org/en/docs/Inclusion_Policy/#quality-control)
2. Verify the tag in an anonymous checkout. Copy the recipe to `metadata/io.github.yi435.zaman.yml` in fdroiddata. Set `commit` to the full SHA of the public tag and match the version fields and Apache-2.0 license. The disabled draft can stay visible in the app repository. Remove `Disabled` from the submitting copy when it is ready for the official review. [Disabled draft](../../fdroid/metadata/io.github.yi435.zaman.yml)
3. Run the checks from the fdroiddata checkout.

   ```sh
   fdroid readmeta
   fdroid lint io.github.yi435.zaman
   fdroid build --test --no-tarball --scan-binary --stop io.github.yi435.zaman:4
   ```

4. Once the inclusion policy is met, open a direct merge request titled **New app: Zaman** with the prepared recipe. Include links that document public development or a qualifying exception. F-Droid reviews the submission and will sign the APK if accepted. [Submission guide](https://f-droid.org/en/docs/Submitting_to_F-Droid_Quick_Start_Guide/)

[Build recipe and signing](FDROID_COMPATIBILITY.md) · [Release evidence](RELEASE_AUDIT.md)

## After launch

Once F-Droid lists Zaman, install and verify its signed APK before adding download instructions to GitHub and announcing the installable app. Obtainium users can follow the official listing. For GitHub Releases as an Obtainium source, attach the same verified F-Droid-signed APK. [Channel options](FDROID_COMPATIBILITY.md#additional-distribution-channels) Earlier posts can invite source contributions or clearly labeled testing feedback. Use GitHub Issues for feedback. Useful bug reports include the app version, phone model, Android version and the steps to reproduce the issue. Keep the package ID and F-Droid signing path stable, raise the version code for each update, and test updates and backups before announcing them.
