# Over-the-air (OTA) updates

The app checks for a newer build on every launch and from Settings > App and updates >
Check for updates. If a newer build is advertised it downloads the APK and launches the
installer. No manual sideloading.

## How it decides there is an update

On launch it fetches a small JSON manifest and compares its `versionCode` to the installed
build's `versionCode`. If the manifest's is higher, it prompts to update.

Manifest URL (in `AppUpdater.MANIFEST_URL`):

```
https://github.com/soumik15630m/RollCall/releases/latest/download/update.json
```

The repo must be public for the app to fetch this without auth. If you rename the repo,
update `MANIFEST_URL` in `app/src/main/java/com/rollcall/app/data/update/AppUpdater.kt`.

## Releasing a new build (automated)

Releases are built and published by GitHub Actions (`.github/workflows/release.yml`).

1. Bump the version in `app/build.gradle.kts` (versionCode must increase every release):
   ```
   versionCode = 2
   versionName = "1.1"
   ```
2. Commit, then tag and push:
   ```
   git commit -am "release 1.1"
   git tag v1.1
   git push origin v1.1
   ```
3. The workflow builds the signed release APK, generates `update.json`, and publishes a
   GitHub Release with both assets attached.
4. Open the app. It finds the update and installs it.

Because the app hits the `releases/latest/download/...` permalink, the URL never changes.

## Required CI secrets

The workflow signs the release with your keystore, supplied as encrypted repo secrets:

- `RELEASE_KEYSTORE_B64` - base64 of `signing/rollcall-release.jks`
- `RELEASE_STORE_PASSWORD`
- `RELEASE_KEY_ALIAS`
- `RELEASE_KEY_PASSWORD`

Set them once with the gh CLI, for example:

```
base64 -w0 signing/rollcall-release.jks | gh secret set RELEASE_KEYSTORE_B64
gh secret set RELEASE_STORE_PASSWORD --body "rollcall-ota"
gh secret set RELEASE_KEY_ALIAS --body "rollcall"
gh secret set RELEASE_KEY_PASSWORD --body "rollcall-ota"
```

## First-time install caveat

Installing an APK from outside the Play Store requires allowing "Install unknown apps" for
RollCall the first time (Android shows this prompt automatically). After that, updates are
one tap.

## Signing continuity

Keep signing every release with the same key, or Android refuses to update in place. This
project uses a dedicated key at `signing/rollcall-release.jks` (kept out of git; provided to
CI via the secrets above). If you were previously running a debug-signed build, uninstall it
once before installing the first release-signed build.

## Notes

- The download uses the system DownloadManager (survives the app being backgrounded) and
  overwrites the previous APK, so files never accumulate.
