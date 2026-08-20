# Over-the-air (OTA) updates

The app checks for a newer build on every launch and from **Settings → App & updates → Check for
updates**. If a newer build is advertised it downloads the APK and launches the installer — no
manual sideloading.

## How it decides there's an update

On launch it fetches a small JSON manifest and compares its `versionCode` to the installed build's
`versionCode`. If the manifest's is higher, it prompts to update.

Manifest URL (in `AppUpdater.MANIFEST_URL`):

```
https://github.com/Soumik15630m/RollCall-Android/releases/latest/download/update.json
```

> If your GitHub username/repo differ, edit `MANIFEST_URL` in
> `app/src/main/java/com/rollcall/app/data/update/AppUpdater.kt` (and the `apkUrl` in `update.json`).
> The repo must be **public** for the app to fetch these without auth.

## Releasing a new build (the workflow)

1. Bump the version in `app/build.gradle.kts`:
   ```kotlin
   versionCode = 2      // must increase every release
   versionName = "1.1"
   ```
2. Build the release APK:
   ```bash
   ./gradlew :app:assembleRelease
   ```
   Output: `app/build/outputs/apk/release/app-release.apk`
3. Edit `update.json` — set `versionCode`, `versionName`, `notes` to match.
4. Create a **GitHub Release** (tag e.g. `v1.1`) and upload **both** assets:
   - `app-release.apk`
   - `update.json`

   Because the app hits the `releases/latest/download/…` permalink, it always resolves to the newest
   release's assets — the URL never changes.
5. Open the app → it finds the update and installs it.

## First-time install caveat

Installing an APK from outside the Play Store requires the user to allow **"Install unknown apps"**
for RollCall the first time (Android shows this prompt automatically). After that, updates are
one-tap.

## Notes

- The download uses the system DownloadManager (survives app being backgrounded) and overwrites the
  previous APK, so it never accumulates files.
- Keep signing the release with the **same key** across versions, or Android will refuse to update
  in place. (Currently the release is signed with the debug key for convenience — fine for personal
  testing; switch to a stable keystore before wider distribution.)
