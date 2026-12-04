<div align="center">

# Notevora (Project Notely)

**Privacy-first, local-first, open-source encrypted Android Notes, Voice Recorder, Offline `whisper.cpp` Transcription, Handwriting & On-Device OCR Productivity Platform**

[![Notevora CI](https://github.com/sureshsoudararajan/Notevora/actions/workflows/ci.yml/badge.svg)](https://github.com/sureshsoudararajan/Notevora/actions/workflows/ci.yml)
[![Notevora Release](https://github.com/sureshsoudararajan/Notevora/actions/workflows/release.yml/badge.svg)](https://github.com/sureshsoudararajan/Notevora/actions/workflows/release.yml)
![Platform](https://img.shields.io/badge/Platform-Android-3DDC84?logo=android&logoColor=white)
![API](https://img.shields.io/badge/API-26%2B%20(Android%208.0%2B)-brightgreen)
![Kotlin](https://img.shields.io/badge/Kotlin-2.2.10-7F52FF?logo=kotlin&logoColor=white)
[![License: GPL v3+](https://img.shields.io/badge/License-GPL--3.0--or--later-blue.svg)](https://www.gnu.org/licenses/gpl-3.0)

</div>

---

**Notevora** (`com.notevora.notely`) is a 19-module Jetpack Compose productivity platform engineered for Android 8.0+ (`minSdk 26`, `targetSdk 37`, `compileSdk 37.2`) with end-to-end local **AES-256-GCM + Argon2id** encryption, native **`whisper.cpp` offline speech-to-text**, multi-page drawing canvases, on-device **ML Kit OCR**, and Material 3 personalization—completely usable offline without an account.

---

## Privacy & Security Guarantees

- **Zero Accounts, Telemetry, or Cloud Lock-In:** All notes, folders, tags, checklists, recordings, transcripts, drawings, OCR scans, reminders, and attachments are encrypted locally at rest (`android:allowBackup="false"`, zero ads/analytics) — see [PRIVACY_POLICY.md](PRIVACY_POLICY.md).
- **App Lock ≠ Encryption:** Every note field, filename, and binary file is encrypted with a 256-bit random Data Encryption Key (DEK) protected by Android Keystore and/or Argon2id user KEKs ([SECURITY.md](SECURITY.md)).
- **Zero Plaintext Temp Files for Media:** Media3 audio/video playback streams `ChunkedEncryptedFile` (`NVEC`) blocks in memory via `EncryptedAudioDataSource`, and `whisper.cpp` decodes PCM audio in volatile RAM before zeroing buffers.
- **Minimal Network Usage (`INTERNET`):** Used strictly when you explicitly download offline Whisper GGML speech models (with SHA-256 integrity checks) or manually invoke **Import URL / Fetch OG Preview** to extract Open Graph metadata & thumbnails.

---

## Screenshots

| Home Vault | Folders | Settings & Security | Favorites | Search Vault |
| :---: | :---: | :---: | :---: | :---: |
| <img src="docs/screenshots/Screenshot_20261203-213635_Notevora.png" alt="Notevora Home Screen" width="180" /> | <img src="docs/screenshots/Screenshot_20261203-213638_Notevora.png" alt="Notevora Folders Screen" width="180" /> | <img src="docs/screenshots/Screenshot_20261203-213645_Notevora.png" alt="Notevora Settings Screen" width="180" /> | <img src="docs/screenshots/Screenshot_20261203-213648_Notevora.png" alt="Notevora Favorites Screen" width="180" /> | <img src="docs/screenshots/Screenshot_20261203-213652_Notevora.png" alt="Notevora Search Vault Screen" width="180" /> |

> Screenshot source files live under [`docs/screenshots/`](docs/screenshots/).

---

## Architecture Overview

Notevora follows Clean Architecture + MVVM across 19 Gradle modules with unidirectional Compose `StateFlow` pipelines and strict encryption isolation.

```mermaid
flowchart TB
    APP[":app<br/>MainActivity, NotelyNavHost, Workers, R8 Rules"] --> FEAT["Feature Modules<br/>:feature-notes · :feature-editor · :feature-voice · :feature-transcription<br/>:feature-handwriting · :feature-ocr · :feature-search · :feature-backup · :feature-security · :feature-settings"]
    APP --> CORE_UI[":core-ui<br/>Material 3 Theme, 11 Palettes, Color Wheel, Recovery Dialogs, UPI QR"]
    FEAT --> DOMAIN[":domain<br/>Pure Kotlin Domain Models & Repository Contracts"]
    FEAT --> CORE_UI
    DATA[":data<br/>Encrypted Repositories, OpenGraph Client, Portable Backups"] --> DOMAIN
    DATA --> CORE_SEC[":core-security<br/>VaultCryptoManager, AES-256-GCM, Argon2id, Keystore, Chunked NVEC"]
    DATA --> CORE_DB[":core-database<br/>Room 2.8 Encrypted Vault Entities & DAOs"]
    DATA --> CORE_AUD[":core-audio<br/>VoiceRecordingService, Media3 ExoPlayer, EncryptedAudioDataSource"]
    DATA --> CORE_SP[":core-speech<br/>whisper.cpp JNI, Resumable ModelDownloader, SHA-256 Verifier"]
```

---

## Core Features

### Encrypted Notes, Rich Text & Organization
- **Rich-Text & Markdown Editor + Viewer:** Supports `H1`/`H2`/`H3`, **Bold**, *Italic*, Underline (`__text__`), ~~Strikethrough~~, Highlights (`==text==`), Font Size, Text Color, Bullet & Numbered lists, cursor-inserted Checklists (`- [ ] `), Hyperlinks (`[label](url)`), Code blocks, Blockquotes, Horizontal Dividers, Undo/Redo, Revision History, Word/Char/Reading-time metrics, and clean Viewer rendering.
- **URL Open Graph Importer:** Fetches webpage `og:title`, `og:description`, `og:site_name`, and `og:image` thumbnails from Home SpeedDial or Note Editor and stores thumbnails encrypted inside the vault.
- **Organization & Productivity Hub:** Nested folders with Recycle Bin restore, inline **Folder & Tags** creation inside every note, Tags/Labels with long-press rename/color/delete options, long-press Pin/Unpin & Favorite/Unfavorite toggles, per-note palette colors applied both on cards and inside the editor, **Calendar** with direct **Create Note** per chosen date, per-note **Date & Time** picker preserving custom timestamps, Timeline, Daily/Weekly notes, Reminders, and instant in-memory search.

### Voice Recording & Offline `whisper.cpp` Transcription
- **Foreground Voice Recorder:** 16 kHz mono PCM WAV capture with live waveform, pause/resume, interrupted-session crash recovery, external audio import, and Media3 encrypted playback (`0.5x–2.0x`, skip ±10s, lock-screen controls, timestamped bookmarks).
- **Offline Speech-to-Text (`whisper.cpp`):** Native C++/JNI Whisper inference with downloadable multilingual models (13+ languages with pause/resume/cancel & SHA-256 verification), live `0%–100%` progress reporting, synchronized auto-scroll transcript player, inline segment editing, exit confirmation guards, and one-tap **Insert into Note**.

### Handwriting, OCR & Encrypted Attachment Viewers
- **Drawing Canvas:** Pen, Pencil, Highlighter, Eraser, brush sizes, HSV Color Wheel, multi-page support, **Smart Palm Rejection** + **Stylus Only** mode, and full unclipped multi-page **PNG** & **PDF** export.
- **On-Device OCR:** CameraX + storage capture, crop/rotate/contrast boost, multi-page Google ML Kit text extraction cleanly on-device.
- **In-Note Encrypted Attachment Viewer:** Built-in zoomable Image viewer, Music/Audio playback controls, Media3 encrypted streaming Video player, scrollable `PdfRenderer` PDF viewer, and plain/code document viewer.

### Security, App Lock & Portable Backups
- **App Lock:** 4/6/8-digit PIN, Password, BiometricPrompt, Device Credential fallback, configurable timeout, lock-on-screen-off, `FLAG_SECURE`, and notification redaction.
- **Recovery & Portable Backups:** Prompts `.txt` recovery key export on first launch, upon enabling App Lock, and on every key regeneration; supports encrypted `.notelyrecovery` and cross-device `.notelybackup` (`Argon2id` + `AES-256-GCM` + `SHA-256`) with selective restore.

---

## Downloading & Verifying Official Releases

Signed multi-architecture APKs, universal debug APK, R8 `mapping.txt`, and `SHA256SUMS.txt` are published automatically on [GitHub Releases](https://github.com/sureshsoudararajan/Notevora/releases) whenever a release tag (`v*`) is pushed.

### Release Asset Matrix (`v1.0.0`)

| Asset File | Target Devices / Purpose | Variant |
| :--- | :--- | :--- |
| `notevora-v1.0.0-arm64-v8a.apk` | Modern 64-bit ARM phones & tablets (**Recommended**) | Signed Release (R8) |
| `notevora-v1.0.0-armeabi-v7a.apk` | Older 32-bit ARM devices | Signed Release (R8) |
| `notevora-v1.0.0-x86_64.apk` | Android x86_64 emulators / Chromebooks | Signed Release (R8) |
| `notevora-v1.0.0-universal.apk` | Fat APK containing all 3 native ABIs | Signed Release (R8) |
| `notevora-v1.0.0-debug.apk` | Single universal debug APK containing all 3 native ABIs | Debug |
| `notevora-v1.0.0-mapping.txt` | R8 de-obfuscation symbol map for release builds | Symbol Mapping |
| `SHA256SUMS.txt` | Sorted SHA-256 digests covering all `.apk` & `mapping.txt` files | Integrity Manifest |

Verify downloaded assets before installing:

```bash
sha256sum -c SHA256SUMS.txt --ignore-missing
adb install -r notevora-v1.0.0-arm64-v8a.apk
```

---

## Project Structure

```text
Notevora/
├── app/                         # MainActivity, NotelyNavHost, Workers, Signing & R8 ProGuard rules
├── core/                        # Dispatchers, AppResult, Formatters, TextMetricsCalculator, OpenGraphParser
├── core-audio/                  # VoiceRecordingService, Media3 ExoPlayer, EncryptedAudioDataSource
├── core-database/               # Room encrypted-field entities & DAOs
├── core-security/               # VaultCryptoManager, Argon2id, Keystore, ChunkedEncryptedFile, Backup/Recovery codecs
├── core-speech/                 # whisper.cpp C++/JNI bridge, ModelDownloadManager, SpeechTranscriptionCoordinator
├── core-ui/                     # Material 3 theme, 11 presets, Color Wheel, RecoverySecretSaveDialog, SupportDeveloperCard, UPI QR
├── data/                        # Repository implementations, OpenGraph OkHttp fetcher, Backup engine
├── domain/                      # Pure Kotlin models & repository contracts
├── feature-notes/               # Home, Productivity Hub, Folders, Tags, Archive, Trash, Calendar, Timeline, Attachments
├── feature-editor/              # Rich-text + Markdown editor/viewer, URL OG importer, In-App Attachment viewers
├── feature-voice/               # Voice recorder, waveform, Audio Player, Voice Bookmarks
├── feature-transcription/       # Synchronized transcript player, progress indicator, Speech Language Manager
├── feature-handwriting/         # Multi-page canvas, Smart Palm Rejection, Stylus-Only mode, PNG/PDF export
├── feature-ocr/                 # CameraX + ML Kit on-device OCR scanner & page tools
├── feature-search/              # Local vault search with category filters
├── feature-backup/              # Encrypted Backup/Restore, Import/Export, Recovery Key Manager
├── feature-security/            # App Lock gate, Biometrics, Encryption Dashboard
├── feature-settings/            # Preferences, Theme customizer, Storage Dashboard, About & Diagnostics
├── docs/
│   ├── ARCHITECTURE.md          # Detailed system architecture
│   └── screenshots/             # UI screenshots (Home, Folders, Settings, Favorites, Search)
└── .github/workflows/           # GitHub Actions CI (`ci.yml`) & signed Multi-ABI Release (`release.yml`)
```

---

## Building from Source

### Prerequisites

| Component | Version / Requirement |
| :--- | :--- |
| **JDK** | Java 21 (Temurin recommended; `compileOptions` Java 21) |
| **Gradle Wrapper** | `9.6.0` |
| **Android Gradle Plugin** | `9.5.3` |
| **Kotlin** | `2.2.10` (KSP `2.3.14`) |
| **Android SDK** | `compileSdk 37` (minor API 2), `targetSdk 37`, `minSdk 26` |
| **NDK & CMake** | Android NDK `28.2.13676358`, CMake `3.31.5` |

### Local Build & Verification

```bash
# 1. Clone the repository (includes whisper.cpp submodule/sources)
git clone git@github.com:sureshsoudararajan/Notevora.git
cd Notevora

# 2. Run unit tests and build debug + R8 releaseLike APKs
chmod +x gradlew
./gradlew :core:test :domain:test :core-ui:testDebugUnitTest :core-security:testDebugUnitTest :core-audio:testDebugUnitTest :feature-editor:testDebugUnitTest :app:assembleDebug :app:assembleReleaseLike --no-daemon --max-workers=2
```

### Building Signed Multi-Architecture Releases Locally

```bash
export RELEASE_KEYSTORE_PATH="/absolute/path/to/notevora-release.keystore"
export RELEASE_KEYSTORE_PASSWORD="your-keystore-password"
export RELEASE_KEY_ALIAS="your-key-alias"
export RELEASE_KEY_PASSWORD="your-key-password"

./gradlew :app:assembleRelease -PenableAbiSplits=true --no-daemon
./gradlew :app:assembleDebug --no-daemon
```

Optional maintainer UPI QR override (`BuildConfig.DEVELOPER_UPI_ID` in `:core-ui`):

```bash
./gradlew :app:assembleDebug -PnotevoraDeveloperUpiId=your-upi-id@bank
# or export NOTEVORA_DEVELOPER_UPI_ID=your-upi-id@bank
```

---

## CI/CD & GitHub Actions Secrets

- **Continuous Integration ([.github/workflows/ci.yml](.github/workflows/ci.yml)):** Runs on every push/PR to `main`. Validates the Gradle wrapper, sets up JDK 21 & Android SDK (`setup-android@v4`), installs NDK `28.2.13676358` + CMake `3.31.5`, caches Gradle packages, executes unit tests and `lintDebug`, and builds `debug` + R8 `releaseLike` APKs.
- **Automated Signed Releases ([.github/workflows/release.yml](.github/workflows/release.yml)):** Triggered by `v*` tag pushes or manual `workflow_dispatch`. Validates secrets & semver tag format, runs unit tests, builds signed per-ABI (`arm64-v8a`, `armeabi-v7a`, `x86_64`) + `universal` release APKs (`-PenableAbiSplits=true`) and a single universal debug APK, verifies every release APK signature with `apksigner verify --print-certs`, packages `mapping.txt` and `SHA256SUMS.txt`, and publishes the GitHub Release.
- **Required Repository Secrets (4):**
  - `RELEASE_KEYSTORE_BASE64`: Base64-encoded JKS/PKCS12 signing keystore (`base64 -w 0 notevora-release.keystore`)
  - `RELEASE_KEYSTORE_PASSWORD`: Keystore password
  - `RELEASE_KEY_ALIAS`: Signing key alias inside the keystore
  - `RELEASE_KEY_PASSWORD`: Signing key password

---

## Support & Project Docs

- **Developer:** **Suresh Soundararajan** — Sponsor ongoing open-source maintenance via [GitHub Sponsors](https://github.com/sponsors/sureshsoudararajan) or the in-app **Settings → About Notevora → Support Developer** card.
- **Documentation:** [Changelog](CHANGELOG.md) · [Development Status](DEVELOPMENT_STATUS.md) · [Architecture](docs/ARCHITECTURE.md) · [Privacy Policy](PRIVACY_POLICY.md) · [Security Policy](SECURITY.md) · [Third-Party Licenses](THIRD_PARTY_LICENSES.md)
- **Contributing:** See [CONTRIBUTING.md](CONTRIBUTING.md) and [CODE_OF_CONDUCT.md](CODE_OF_CONDUCT.md).
- **License:** Distributed under the **GNU General Public License v3.0 or later** (`GNU GPL-3.0-or-later`).
