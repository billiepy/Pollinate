# Pollinate

**Pollinate** is an Android music player and end-to-end encrypted messenger combining **Pollinate**'s audio engine, Automix, and player UI with **Session**'s decentralized onion-routed messaging and **Listen Together** jams.

## Features

- **Music Player & Streaming:** High-resolution playback, addon/source support, lyrics sharing, Replay stats, and media controls.
- **Automix:** On-device beat and vocal tracking powered by ONNX Runtime (`model_beat_this_final0_q8.onnx` and `model_vocals_umxhq_int8.onnx`), downloaded on demand from GitHub Releases.
- **Decentralized Encrypted Messaging (Session):** 1:1 chats, message requests, Groups v2, Communities, disappearing messages, voice notes, reactions, and FCM/background polling notifications.
- **Listen Together:** Real-time synchronized listening jams over Session's swarm transport with live RTT diagnostics.
- **In-App Self-Updater:** Checks `billiepy/Pollinate` GitHub Releases on launch and verifies package ID and signing certificate SHA-256 before installing updates.

## Build Steps

### Prerequisites
- **JDK 21** (Temurin or equivalent)
- **Android SDK** (`compileSdk 37`, `targetSdk 36`, `minSdk 26`)
- **Android NDK** `27.0.12077973`

### Local Debug / Prod Build
1. Configure `local.properties` with your Android SDK path (`sdk.dir=...`). For `playProd` release signing, also set:
   ```properties
   POLLINATE_STORE_FILE=/path/to/release.keystore
   POLLINATE_KEY_ALIAS=<alias>
   POLLINATE_KEYSTORE_PASSWORD=<password>
   POLLINATE_KEY_PASSWORD=<password>
   ```
   (Alternatively, `POLLINATE_PASSWORD_FILE=/path/to/password.txt` is also supported.)
2. Build the `playProd` split APKs:
   ```bash
   ./gradlew :app:assemblePlayProd -PsplitApks=true --max-workers=1
   ```
   Optional Gradle properties:
   - `-Ppollinate.versionCode=102` (default `1`)
   - `-Ppollinate.versionName=0.1.2` (default `0.1.0`)
   - `-Ppollinate.shrink=true` (enables R8 minification & resource shrinking; default `false`)
   - `-Ppollinate.updateRepo=billiepy/Pollinate` (default `billiepy/Pollinate`)

### Running Unit Tests
```bash
./gradlew :pollinate-core:app:testDebugUnitTest --max-workers=1
./gradlew :app:testPlayDebugUnitTest --max-workers=1
```

## Documentation
- [Releasing Guide](docs/RELEASING.md)
- [Manual Testing Guide](docs/TESTING.md)
- [Notices & Attributions](NOTICE.md)

## Credits
- **[Session](https://github.com/session-foundation/session-android)** (Session Technology Foundation / Oxen Privacy Tech Foundation / Signal) — decentralized messaging, swarm transport, and encryption.
- **[BitChord](https://github.com/kushagrasinghx/BitChord)** (Kushagra Singh / BitChord Project) — music player, audio DSP, Automix, and Listen Together UI.

## License
Pollinate is free software licensed under the **GNU General Public License v3.0 (GPLv3)**. See [LICENSE](LICENSE) and [NOTICE.md](NOTICE.md) for details.
