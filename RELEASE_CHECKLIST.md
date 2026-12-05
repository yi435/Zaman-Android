# Zaman 1.0.0 release checklist

The private preparation is **1.0.0**, version code **4**, with application ID `io.github.yi435.zaman`. Apache-2.0 and F-Droid signing are approved. The intended public tag is `v1.0.0`.

## GitHub release

1. Add the owner’s original launcher artwork and a 512 × 512 Fastlane PNG. Verify the circular crop and keep the editable source and licensing record. The preparation uses the project’s earlier vector clock. [Artwork paths](LICENSING_AUDIT.md#final-artwork)
2. Review public Git details. Earlier commits still contain a personal author email and local machine paths in old documents. The private tester release and tag were removed. GitHub still serves the unreachable artwork by its old IDs to authenticated requests. To keep those copies private, publish the cleaned history from a fresh repository and leave this one private, or recheck the old objects before changing this repository’s visibility. Testers with the old app installed can export a backup and restore it into the new app.
3. Date the stable changelog and verify version `1.0.0`, code `4`, the English listing, screenshots and `fastlane/metadata/android/en-US/changelogs/4.txt`. Clean-build and smoke-test the exact source with the final artwork. [Build instructions](docs/BUILDING.md)
4. With publication approval, make the repository public and create the source release from the annotated tag `v1.0.0`. Record when public development begins. Once F-Droid lists Zaman, link to its signed APK from the GitHub release.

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
