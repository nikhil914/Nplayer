# Releasing Chapter to Google Play

Repeatable checklist. Debug builds for Obtainium keep coming from every push to `main`; Play builds only come from a version tag.

## One-time setup

1. Create the upload key in Android Studio (Build > Generate Signed App Bundle > Create new): RSA, validity 25+ years, stored **outside** the repo.
2. Back up the `.jks` file, the store password, the alias and the key password in a password manager **and** an offline copy. Losing them means an upload-key reset request to Google.
3. Add GitHub secrets (repo Settings > Secrets and variables > Actions):
   - `RELEASE_KEYSTORE_BASE64`: output of `base64 -w0 upload.jks` (PowerShell: `[Convert]::ToBase64String([IO.File]::ReadAllBytes("upload.jks"))`)
   - `RELEASE_KEYSTORE_PASSWORD`, `RELEASE_KEY_ALIAS`, `RELEASE_KEY_PASSWORD`
4. For local release builds, create a git-ignored `keystore.properties` in the repo root:
   ```
   storeFile=/absolute/path/upload.jks
   storePassword=...
   keyAlias=...
   keyPassword=...
   ```
5. First upload only: upload the first `.aab` by hand in Play Console (Test and release > Testing > Internal testing) and accept the **Google-generated app signing key**. This cannot be changed later. The API can only upload to an app that already exists with a first bundle.
6. Automatic upload to the internal track (optional):
   1. Google Cloud console: create a project (or reuse one), open APIs and services > Library, enable **Google Play Android Developer API**.
   2. IAM and admin > Service accounts > Create service account (no roles needed). Open it > Keys > Add key > JSON. Keep the file out of the repo.
   3. Play Console > Users and permissions > Invite new users: paste the service account email. Under App permissions add Chapter with **Release apps to testing tracks** only (no production rights). Invite.
   4. GitHub secret `PLAY_SERVICE_ACCOUNT_JSON`: paste the whole JSON file content (not base64). Then delete the local JSON copy or store it in the password manager.
   5. Tag pushes now also upload the bundle to the internal track as a **draft** release; roll it out in Console. After the app has been published once, a manual run of the Release workflow can use status `completed` to roll out to internal testers directly. Production is always promoted by hand.

## Versioning

- `version.properties` holds `versionName` (semver). The Play versionCode is `major * 10000 + minor * 100 + patch` (1.0.0 = 10000, 1.2.3 = 10203).
- Every upload needs a new version, even after a rejected or deleted build: bump at least the patch.
- Debug builds use versionCode `1000 + run number` and versionName `<versionName>.<run>`, under the separate `.debug` package.

## Each release

1. Bump `versionName` in `version.properties`.
2. Write `docs/release/notes/<versionName>.txt` (max 500 characters, user language) and add the same to `CHANGELOG.md`.
3. If data handling changed: update the privacy policy page, `DATA_SAFETY.md` and the Console form.
4. Merge to `main`, wait for CI to pass.
5. Tag and push: `git tag v<versionName> && git push origin v<versionName>`. The Release workflow checks the tag, builds the signed `.aab`, runs release lint and unit tests, validates the bundle and saves `Chapter-<version>.aab` and `Chapter-<version>-mapping.txt` in a draft GitHub release.
6. Play Console > Test and release > Testing > Internal testing > Create new release: upload the `.aab`, paste the notes. Upload `mapping.txt` under App bundle explorer > the version > Downloads > ReTrace mapping file if Play did not pick it up from the bundle.
7. Install from the internal track, check the pre-launch report (Test and release > Testing > Pre-launch report) and fix crashes, accessibility and security findings.
8. Promote to Closed testing, then Production.
9. Production: staged rollout 10%, then 25%, 50%, 100%, one to three days apart.
10. Publish the draft GitHub release (keeps the bundle and mapping for crash decoding).

## In-app updates

The app checks Play for a newer version each time it starts (release builds installed from Play only).

- Priority 0-3: users get Play's optional update dialog. The download runs in the background and a "Restart" snackbar installs it. A declined version is offered again after 3 days.
- Priority 4-5: Play's full-screen update blocks the app until it is installed. Use only for critical fixes.
- The priority can only be set through the API: run the Release workflow by hand and pick `update_priority`. Tag pushes use 0. It cannot be changed after the release is created.
- To test: install a build from the internal track, upload a higher version, then open Play Store > Chapter once so Play sees the update before you open the app.

## Halt rule

Halt the rollout (Production > Manage release > Halt rollout) if any of these happen:

- User-perceived crash rate above 1.09% overall or 8% on one phone model (Android vitals).
- User-perceived ANR rate above 0.47% overall or 8% on one phone model.
- A new top crash cluster in this version.
- A policy warning in Inbox or Policy status.

A halted rollout can be resumed, or replaced by a fixed build with a higher version.

## After each release

- First 72 hours: Android vitals > Crashes and ANRs (deobfuscated with the mapping file), Ratings and reviews, Policy status and Inbox.
- Reply to reviews. Fix top crashes in a patch release.

## Calendar

- Every August: Google's target SDK deadline (API 37 required from 31 Aug 2027 per the April 2027 adaptive-quality announcement; confirm on the Play target API page).
- April 2027: adaptive "Tier 3" baseline for updates, and 3 foldable screenshots for listing updates.
- Yearly: check the upload key backup can be opened, check SDK warnings in App bundle explorer.
