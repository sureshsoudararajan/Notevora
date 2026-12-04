# Changelog

All notable changes to **Notevora (Project Notely)** are documented in this file.

The format is based on [Keep a Changelog](https://keepachangelog.com/en/1.1.0/), and this project adheres to [Semantic Versioning](https://semver.org/spec/v2.0.0.html).

---

## [1.0.0] - 2026-12-04

Initial public open-source release of **Notevora (Project Notely)** — a privacy-first, local-first Android encrypted notes, offline `whisper.cpp` voice transcription, handwriting canvas, and on-device OCR productivity platform.

### Added
- **Multi-Module Architecture & Material 3 Personalization:**
  - 19-module Clean Architecture + MVVM codebase (`:app`, `:core`, `:domain`, `:core-security`, `:core-database`, `:core-audio`, `:core-speech`, `:core-ui`, `:data`, and 10 feature modules) built with Jetpack Compose, Dagger Hilt, Room, and DataStore.
  - Material 3 adaptive UI (`NavigationBar` + tablet `NavigationRail`) with **4 theme modes** (`System default`, `Light`, `Dark`, `AMOLED Pure Black`), Material You dynamic colors, **11 accent color presets**, interactive HSV Color Wheel + HEX/RGB picker, per-note custom palette colors (rendered on note cards and inside `NoteEditorScreen`), clean Home layout (**Pinned** and **All Notes**), **Storage Dashboard**, inline cache cleanup, **Diagnostics**, and `SupportDeveloperCard` (offline UPI QR dialog + GitHub Sponsors).
- **Rich-Text & Markdown Editor, Viewer & Calendar Scheduling:**
  - Plaintext + Markdown rich-text editor supporting `H1`/`H2`/`H3`, **Bold**, *Italic*, Underline (`__text__`), ~~Strikethrough~~, Highlights (`==text==`), Font Size, Text Color, Bulleted & Numbered lists, cursor-inserted Checklists (`- [ ] `), Blockquotes, Code blocks, Horizontal Dividers, clickable Hyperlinks (`LinkAnnotation.Url`), Undo/Redo, Revision History, non-cancellable auto/manual save (including untitled notes), Word/Character/Reading-time metrics, and clean `RichNoteViewer` preview mode.
  - Productivity & date tools: **Calendar** view supporting direct **Create Note** on any selected date, in-editor **Date & Time** picker (`DatePickerDialog` + `TimePicker`) preserving custom timestamps across edits, **Timeline**, **Daily/Weekly** quick notes, and **Reminders**.
  - Keyboard-aware editor formatting bar (`imePadding` + `navigationBarsPadding`) and crisp Android gesture navigation.
- **Folders, Tags, Attachments & URL Open Graph Importer:**
  - Nested folders with Recycle Bin trash & restore, **Tags/Labels** with long-press option sheets (Filter, Rename, Color, Delete), inline **Folder & Tags** creation directly inside every note (`createFolderAndSelect` / `createTagAndSelect`), and toggleable long-press **Pin/Unpin** and **Favorite/Unfavorite** multi-selection actions.
  - **Import URL** & **Fetch OG Preview** powered by `OpenGraphParser` extracting `og:title`, `og:description`, `og:site_name`, and encrypted local `og:image` thumbnails.
  - **In-Note Encrypted Media & Document Viewers** (`AttachmentViewerDialogs`): pinch-to-zoom Image viewer, Music/Audio playback controls, encrypted streaming Media3 Video player (`AttachmentCategory.VIDEO`), scrollable `PdfRenderer` PDF viewer, and plain/code document viewer.
- **Voice Recording & Offline `whisper.cpp` Speech-to-Text:**
  - Foreground `VoiceRecordingService` (`16 kHz` mono PCM WAV) with live waveform, pause/resume, interrupted-session crash recovery, external audio import, and Media3 `EncryptedAudioDataSource` playback (`0.5x–2.0x`, ±10s skip, lock-screen controls, timestamped bookmarks).
  - Native C++/JNI `whisper.cpp` offline transcription across 13+ downloadable SHA-256-verified multilingual models with pause/resume/cancel download controls, live `0%–100%` native JNI progress callback (`WhisperProgressCallback`) + elapsed-time smoothing, synchronized auto-scroll transcript player, segment editing, exit confirmation guards, and one-tap **Insert into Note**.
- **Handwriting Canvas & On-Device ML Kit OCR:**
  - Multi-page Canvas (`Pen`, `Pencil`, `Highlighter`, `Eraser`, brush sizes, custom color picker), **Smart Palm Rejection** + **Stylus Only** mode with active banner, and unclipped full-bounds PNG stitching & multi-page PDF export.
  - CameraX + storage capture OCR scanner with rotation and contrast enhancement using bundled on-device Google ML Kit Latin Text Recognition.

### Security & Privacy
- **Zero-Knowledge Local Encryption:** `AES-256-GCM` field-level Room database encryption (`VaultCryptoManager`, supporting full ciphertext round-trips down to 0-byte plaintexts with 12-byte IV + 16-byte GCM tag), `ChunkedEncryptedFile` (`NVEC` 64 KB chunks) with in-memory media streaming (zero plaintext audio/video temp files), `Argon2id` key derivation (`BouncyCastle`), hardware-backed Android Keystore device KEK separation, and `android:allowBackup="false"`.
- **App Lock, Recovery Keys & Portable Backups:**
  - Configurable App Lock (`PIN` with remembered `4/6/8` digit length, Password, `BiometricPrompt`, Device Credential fallback, configurable timeout, lock-on-screen-off, `FLAG_SECURE`, and notification redaction) paired with `ExternalPickerLockGuard` so in-app Storage Access Framework document pickers never interrupt encrypted exports or attachments.
  - 256-bit Crockford recovery secrets with 2-byte SHA-256 checksum & canonical padding validation (`RecoverySecretCodec`), automatic `.txt` save prompts (`RecoverySecretSaveDialog`) on first launch / App Lock enable / key regeneration, encrypted `.notelyrecovery` export, and cross-device portable `.notelybackup` archives with selective note restore.

### CI/CD & Build
- Enabled R8 Full Mode minification and resource shrinking for release builds with explicit keep rules in [app/proguard-rules.pro](app/proguard-rules.pro) (`ComponentRegistrar { <init>(); getComponents(); }`, `WhisperProgressCallback`, Kotlinx Serialization, BouncyCastle, SQLCipher, OkHttp).
- Configured GitHub Actions CI ([ci.yml](.github/workflows/ci.yml)) and signed Multi-ABI (`arm64-v8a`, `armeabi-v7a`, `x86_64`) + `universal` Release & universal Debug workflows ([release.yml](.github/workflows/release.yml)) with `apksigner verify --print-certs`, R8 `mapping.txt`, and `SHA256SUMS.txt`.
