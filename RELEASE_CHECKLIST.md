# Zaman 1.0.0 release checklist

The private preparation is **1.0.0**, version code **4**, with application ID `io.github.yi435.zaman`. Apache-2.0 and F-Droid signing are approved. The intended public tag is `v1.0.0`.

## GitHub release

1. The owner’s redraw is installed in both launcher variants and the 512 × 512 Fastlane icon. The original PNG and Apache-2.0 terms are in the repository. [Artwork paths](LICENSING_AUDIT.md#final-artwork)
2. Review public Git details. Earlier commits still contain a personal author email and local machine paths in old documents. The private tester release and tag were removed. GitHub still serves the unreachable artwork by its old IDs to authenticated requests. To keep those copies private, publish the cleaned history from a fresh repository and leave this one private, or recheck the old objects before changing this repository’s visibility. Testers with the old app installed can export a backup and restore it into the new app.
3. Before tagging, check the version, release notes and artwork from the chosen public repository. On a phone, verify a timer completes with the screen locked, notification controls work, and a backup restores. Date the stable changelog on publication. [Build instructions](docs/BUILDING.md)
4. With publication approval, make the repository public and create the source release from the annotated tag `v1.0.0`. If publishing from a new repository, update the in-app source link and the recipe’s source and issue URLs. Record when public development begins. Once F-Droid lists Zaman, link to its signed APK from the GitHub release.

## F-Droid submission

1. F-Droid generally asks for three months of active public development. Its policy lists exceptions for a proven user base, authors who already maintain F-Droid apps, and apps developed for an event. Keep links to public activity from the actual start date. [Inclusion policy](https://f-droid.org/en/docs/Inclusion_Policy/#quality-control)
2. Verify the tag in an anonymous checkout. Copy the recipe to `metadata/io.github.yi435.zaman.yml` in fdroiddata. Set `commit` to the full SHA of the public tag and match the version fields and Apache-2.0 license. Remove `Disabled` in the submitting copy after all release gates are met. [Disabled draft](fdroid/metadata/io.github.yi435.zaman.yml)
3. Run the checks from the fdroiddata checkout.

   ```sh
   fdroid readmeta
   fdroid lint io.github.yi435.zaman
   fdroid build --test --no-tarball --scan-binary --stop io.github.yi435.zaman:4
   ```

4. With submission approval, open a merge request adding that recipe to fdroiddata, or file a Request for Packaging with the public repo, tag, license and app ID. F-Droid reviews the submission and will sign the APK if accepted. [Submission guide](https://f-droid.org/en/docs/Submitting_to_F-Droid_Quick_Start_Guide/)

[Build recipe and signing](FDROID_COMPATIBILITY.md) · [Release evidence](RELEASE_AUDIT.md)

## After launch

Use GitHub Issues for feedback. Useful bug reports include the app version, phone model, Android version and the steps to reproduce the issue. Keep the package ID and F-Droid signing path stable, raise the version code for each update, and test updates and backups before announcing them.
