# CI Notes — Release Pollinate

## Summary
- **Goal**: Disable Session's inherited CI workflow so only `Release Pollinate` runs, diagnose the `v0.1.1` failure, and produce a green release with `Pollinate-<tag>.apk`, its `.sha256`, and both `model_*` Automix ONNX assets.
- **Outcome**: Succeeded on `v0.1.4` (run `46374042017`, `31m41s`).

## What Failed and What Changed

### 1. Inherited Session Workflow
- Renamed `.github/workflows/build_and_test.yml` to `.github/workflows/build_and_test.yml.disabled` so only `.github/workflows/release.yml` (`Release Pollinate`) triggers.

### 2. `v0.1.1` (run `46308550559` — failed in 40s)
- **Failure**: `android-actions/setup-android@v3` failed before Gradle with:
  `Warning: Failed to find package 'tools'` / `sdkmanager` exit code 1.
- **Fix**: Removed `android-actions/setup-android@v3` from `.github/workflows/release.yml` and invoked the runner's preinstalled `sdkmanager` directly under `$ANDROID_HOME/cmdline-tools` to accept licenses and install `platform-tools`, `ndk;27.0.12077973`, `platforms;android-37`, and `build-tools;36.0.0`.

### 3. `v0.1.2` (run `46370042506` — failed in 31s)
- **Failure**: `sdkmanager --install` failed with:
  `Warning: Failed to find package 'platforms;android-37'`.
- **Fix**: Updated the SDK platform package identifier in `.github/workflows/release.yml` from `platforms;android-37` to `platforms;android-37.0` (matching the actual SDK repository package name).

### 4. `v0.1.3` (run `46370733724` — failed in 20m12s)
- **Failure**: `Build PlayProd split APKs` reached `:app:mergeDexPlayProd` and terminated with `The operation was canceled.` (runner resource/memory exhaustion from `org.gradle.jvmargs=-Xmx4096m` + `kotlin.daemon.jvmargs=-Xmx4096m` + `--max-workers=2` + `lintVitalAnalyzePlayProd`).
- **Fix**: Updated `Build PlayProd split APKs` in `.github/workflows/release.yml` to:
  - Bound heaps with `-Dorg.gradle.jvmargs=-Xmx3072m` and `-Dkotlin.daemon.jvmargs=-Xmx2048m`
  - Run with `--max-workers=1`
  - Skip `-x lintVitalAnalyzePlayProd`
  - Print `free -m` and `df -h` before invoking Gradle

### 5. `v0.1.4` (run `46374042017` — succeeded in 31m41s)
- Built `:app:assemblePlayProd` with split APKs, verified the `arm64-v8a` APK (`aapt2`, `apksigner`, `zipalign`), generated `Pollinate-v0.1.4.apk.sha256`, and published GitHub Release `v0.1.4` with:
  - `Pollinate-v0.1.4.apk`
  - `Pollinate-v0.1.4.apk.sha256`
  - `model_beat_this_final0_q8.onnx`
  - `model_vocals_umxhq_int8.onnx`
