# Releasing Pollinate

Releases are built and published automatically by [`.github/workflows/release.yml`](../.github/workflows/release.yml) when a `v*` tag is pushed (or via manual `workflow_dispatch`).

---

## 1. Preparing GitHub Actions Secrets

Produce each required secret from `~/snap/lxd/41283/KEYSTORE-BACKUP`:

1. **`POLLINATE_KEYSTORE_B64`** (base64-encoded keystore, single line):
   ```bash
   base64 -w0 ~/snap/lxd/41283/KEYSTORE-BACKUP/release.keystore
   ```

2. **`POLLINATE_KEYSTORE_PASSWORD`**:
   ```bash
   cat ~/snap/lxd/41283/KEYSTORE-BACKUP/release.keystore.password
   ```

3. **`POLLINATE_KEY_ALIAS`** (inspect the alias with `keytool -list`):
   ```bash
   keytool -list -keystore ~/snap/lxd/41283/KEYSTORE-BACKUP/release.keystore
   ```
   Look for the `Alias name:` line in the output (e.g., `release` or `pollinate`).

4. **`POLLINATE_KEY_PASSWORD`**:
   Use the key password (same as `release.keystore.password` unless a separate key password was set).

### Adding Secrets in GitHub
In your GitHub repository:
1. Go to **Settings → Secrets and variables → Actions**.
2. Click **New repository secret** for each of:
   - `POLLINATE_KEYSTORE_B64`
   - `POLLINATE_KEYSTORE_PASSWORD`
   - `POLLINATE_KEY_ALIAS`
   - `POLLINATE_KEY_PASSWORD`

Or via GitHub CLI:
```bash
base64 -w0 ~/snap/lxd/41283/KEYSTORE-BACKUP/release.keystore | gh secret set POLLINATE_KEYSTORE_B64
gh secret set POLLINATE_KEYSTORE_PASSWORD < ~/snap/lxd/41283/KEYSTORE-BACKUP/release.keystore.password
gh secret set POLLINATE_KEY_ALIAS --body "<alias-from-keytool>"
gh secret set POLLINATE_KEY_PASSWORD < ~/snap/lxd/41283/KEYSTORE-BACKUP/release.keystore.password
```

---

## 2. How Versions Work

Tags follow semantic versioning prefixed with `v` (e.g., `v0.1.2`):
- **`versionName`**: tag without the leading `v` (`0.1.2`).
- **`pollinate.versionCode`**: computed as `MAJOR * 10000 + MINOR * 100 + PATCH`:
  - `v0.1.0` → `100`
  - `v0.1.2` → `102`
  - `v1.2.3` → `10203`
- **`app/build.gradle.kts` APK versionCode**: `canonicalVersionCode * 10 + abiPostFix` (`arm64-v8a` uses `+2`, so `102` becomes `1022`).

---

## 3. Tagging and Publishing a Release

1. Create an annotated tag (the tag message becomes the GitHub Release body):
   ```bash
   git tag -a v0.1.2 -m "Pollinate v0.1.2: release notes here"
   ```
2. Push the tag to `origin`:
   ```bash
   git push origin v0.1.2
   ```
3. The **Release Pollinate** workflow will:
   - Build `:app:assemblePlayProd -PsplitApks=true` with JDK 21, Android SDK 37, and NDK `27.0.12077973`.
   - Verify the `arm64-v8a` APK (`network.loki.messenger.debug`, non-debuggable, no `testOnly`, `arm64-v8a` only, `apksigner verify`, `zipalign -c -P 16 4`, `FirebasePushService` present).
   - Rename the APK to `Pollinate-<tag>.apk`, generate `Pollinate-<tag>.apk.sha256`, and create the GitHub Release attaching the APK, `.sha256`, and `release-assets/model_*`.

You can also run the workflow manually from **Actions → Release Pollinate → Run workflow** and toggle `shrink` (`true`/`false`) to test R8 minification/shrinking without creating a release.

---

## 4. How Users Receive Updates

`AppUpdateChecker` polls `https://api.github.com/repos/billiepy/Pollinate/releases/latest` on app launch (configured via `pollinate.updateRepo=billiepy/Pollinate` in `gradle.properties` → `AppBrand.UPDATE_REPO`):
1. Compares `tag_name` (stripped of `v`) against `BuildConfig.VERSION_NAME`.
2. If newer, displays the **Software Update** dialog with the release notes.
3. Selects the `Pollinate-*.apk` asset, downloads it to app cache, and verifies:
   - `packageName` matches `context.packageName` (`network.loki.messenger.debug`).
   - Signing certificate SHA-256 (`GET_SIGNING_CERTIFICATES`) matches the currently installed app.
4. Hands the verified APK to the Android package installer.

---

## 5. Testing the Self-Updater

1. **Install an older `playProd` build** (e.g., `v0.1.0`, signed with the release keystore) on a test device.
2. **Publish a newer tag** (e.g., `v0.1.1`) on `billiepy/Pollinate` so the GitHub Release contains `Pollinate-v0.1.1.apk` signed with the same release keystore.
3. **Launch the older app** and confirm:
   - The **"Software Update"** dialog appears showing `"Pollinate 0.1.1 is available"` and the tag's release notes.
   - Tapping **Download** downloads the APK, passes signature verification, and opens the Android installer prompt.
4. **Verify wrong-signature rejection**:
   - Temporarily upload or test with an APK signed by a different key (e.g., a debug-signed APK named `Pollinate-v0.1.2.apk` or different package ID).
   - Confirm `AppUpdateChecker` deletes the downloaded file and surfaces `"Update APK failed package or signature verification"` without launching the installer.
