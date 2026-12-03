# Notevora Architecture Specification

## 1. Overview
**Notevora (Project Notely)** is an open-source, privacy-first, local-first Android productivity platform built with Kotlin, Jetpack Compose (Material 3), Clean Architecture + MVVM, Room, BouncyCastle Argon2id + AES-256-GCM encryption, AndroidX Media3, Google ML Kit OCR, and native `whisper.cpp` offline transcription.

- **Package ID:** `com.notevora.notely`
- **License:** `GNU GPL-3.0-or-later`
- **Min SDK:** 26 (Android 8.0)
- **Target / Compile SDK:** 37 / 37.2

## 2. Multi-Module Structure (19 Modules)

```
Notevora/
├── app/                      # MainActivity, NotelyNavHost, Workers, Signing & R8 ProGuard rules
├── core/                     # Dispatchers, AppResult, Formatters, TextMetricsCalculator, OpenGraphParser
├── domain/                   # Pure Kotlin domain models & repository interfaces
├── core-security/            # VaultCryptoManager, Argon2id, Keystore, ChunkedEncryptedFile, PortableBackup & Recovery codecs
├── core-database/            # Room entities & DAOs for encrypted fields & FTS/index lookups
├── core-audio/               # VoiceRecordingService, Media3 ExoPlayer, EncryptedAudioDataSource
├── core-speech/              # whisper.cpp C++/JNI engine + WhisperProgressCallback + ModelDownloadManager
├── core-ui/                  # Material 3 themes, presets, ColorWheelPicker, SupportDeveloperCard, UPI QR, RecoverySecretSaveDialog
├── data/                     # Repository implementations, OpenGraph OkHttp client, backup & restore orchestration
├── feature-notes/            # Home Dashboard, Productivity Hub, Folders, Tags, Archive, Trash, Calendar, Timeline, Attachments
├── feature-editor/           # Rich-text + Markdown editor & RichNoteViewer, URL OG importer, In-App Attachment Viewers
├── feature-voice/            # Foreground voice recorder, live waveform, Media3 playback, Voice Bookmarks
├── feature-transcription/    # Synchronized transcript player, live 0–100% progress bar, Speech Language Manager
├── feature-handwriting/      # Multi-page canvas, Smart Palm Rejection & Stylus-Only mode, unclipped PNG & PDF export
├── feature-ocr/              # CameraX capture, rotate/enhance tools, multi-page on-device ML Kit OCR
├── feature-search/           # Encrypted vault search & type filters
├── feature-backup/           # .notelybackup archives, .notelyrecovery export, Recovery Key Manager
├── feature-security/         # App Lock gate, PIN/Password setup, Biometrics, Encryption Dashboard
└── feature-settings/         # Preferences, Theme Customizer, Storage Dashboard, Diagnostics & About
```

## 3. Security, Media & Speech Pipelines
- **Vault Initialization & Lock Separation:** On initial launch, a 256-bit DEK is generated and wrapped independently with Android Keystore and a Crockford recovery key. Enabling App Lock wraps a copy of the DEK under an Argon2id KEK without re-encrypting stored notes or binary blobs.
- **Chunked Media Streaming:** Binary media (`vault_audio`, `vault_attachments`, `vault_drawings`, `vault_ocr`) uses 64 KB authenticated `AES-256-GCM` chunks (`NVEC`), enabling `O(1)` range reads in `EncryptedAudioDataSource` for both encrypted audio recordings and in-note audio/video playback without plaintext temp files.
- **Offline Speech Inference (`whisper.cpp`):** Decrypted WAV audio is converted directly to volatile `FloatArray` PCM in memory and decoded via JNI with real-time `whisper_progress_callback` + elapsed-time smoothing updates emitted over `VoiceAndSpeechRepository.observeTranscriptionProgress()`.
