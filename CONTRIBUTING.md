# Contributing to Notevora

Thank you for helping improve **Notevora (Project Notely)**! Bug reports, encryption hardening, `whisper.cpp` optimizations, Material 3 polish, tests, and documentation improvements are all welcome.

---

## Development Setup

### Prerequisites
- **Android Studio** (latest stable) or CLI with **JDK 21** and **Gradle Wrapper `9.6.0`**
- **Android SDK:** `compileSdk 37` (minor API 2), `targetSdk 37`, `minSdk 26`
- **Android NDK & CMake:** `ndk;28.2.13676358` and `cmake;3.31.5` (for `:core-speech` native `whisper.cpp` JNI compilation)

### Running Local Verification

Run unit tests and build both Debug and R8 `releaseLike` APKs before opening a pull request:

```bash
chmod +x gradlew
./gradlew :core:test :domain:test :core-ui:testDebugUnitTest :core-security:testDebugUnitTest :core-audio:testDebugUnitTest :feature-editor:testDebugUnitTest :app:assembleDebug :app:assembleReleaseLike --no-daemon
```

> **Low-RAM Tip:** Append `--max-workers=1` or `--max-workers=2` when running Gradle on memory-constrained environments.

---

## Project Conventions

### Architecture & Cryptography
- Follow the 19-module Clean Architecture + MVVM layout described in [docs/ARCHITECTURE.md](docs/ARCHITECTURE.md).
- Keep `:core` and `:domain` free of Android UI dependencies where pure Kotlin suffices (`OpenGraphParser`, `TextMetricsCalculator`, domain models & contracts).
- Never persist unencrypted notes, recordings, transcripts, drawings, OCR text, or attachments on disk. Always stream or decrypt sensitive media in RAM (`ChunkedEncryptedFile`, `VaultCryptoManager`).

### Privacy, Licensing & Secrets Hygiene
- Maintain **GPL-3.0-or-later** compliance across the codebase and third-party notices ([THIRD_PARTY_LICENSES.md](THIRD_PARTY_LICENSES.md)).
- Preserve Notevora's **zero-telemetry policy** ([PRIVACY_POLICY.md](PRIVACY_POLICY.md)): never add analytics, crash trackers, ads, or implicit background network requests.
- **Never commit keystores, passwords, `keystore.properties`, `signing.properties`, or `*-base64.txt` files.** Release signing uses the 4 GitHub repository secrets (`RELEASE_KEYSTORE_BASE64`, `RELEASE_KEYSTORE_PASSWORD`, `RELEASE_KEY_ALIAS`, `RELEASE_KEY_PASSWORD`) in [.github/workflows/release.yml](.github/workflows/release.yml).

### Pull Request Process
1. Fork the repository and branch from `main`.
2. Add or update unit tests for domain logic, parsers, cryptography, audio codecs, or rich-text rendering.
3. Verify debug & R8 `releaseLike` builds pass cleanly.
4. Keep commits focused and abide by [CODE_OF_CONDUCT.md](CODE_OF_CONDUCT.md).
