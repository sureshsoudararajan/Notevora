# Changelog

All notable changes to **Notevora (Project Notely)** are documented in this file.

The format is based on [Keep a Changelog](https://keepachangelog.com/en/1.1.0/), and this project adheres to [Semantic Versioning](https://semver.org/spec/v2.0.0.html).

---

## [1.0.2] - 2026-12-04

Hotfix release addressing Home UI cleanup and R8 Full Mode `MlKitInitProvider` release startup stability.

### Changed
- **Home Screen Cleanup:** Removed the redundant **Recently Edited** horizontal row from `HomeScreen`, keeping **Pinned** and **All Notes** direct and uncluttered.

### Fixed
- **R8 Release Startup Crash (`MlKitInitProvider` / `ComponentDiscovery`):** Added explicit ProGuard/R8 Full Mode keep rules for `com.google.firebase.components.ComponentRegistrar { <init>(); getComponents(); }`, `com.google.mlkit.common.**`, `com.google.mlkit.vision.**`, and bundled ML Kit text recognition classes so release APKs instantiate `CommonComponentRegistrar` and `VisionCommonRegistrar` cleanly without `NoSuchMethodException`.

---

## [1.0.1] - 2026-12-03

Major stability, UX, rich-text viewer, media attachment preview, Open Graph bookmarking, R8 release hardening, and multi-ABI CI/CD release for **Notevora**.

### Added
- **In-Note Encrypted Media & Document Viewers:** Tap or play encrypted attachments directly inside notes—pinch-to-zoom Image viewer, foreground Media3 Audio player, encrypted streaming Media3 Video player (`AttachmentCategory.VIDEO`), scrollable in-app `PdfRenderer` PDF viewer, and text/code viewer (`AttachmentViewerDialogs.kt`, `EncryptedAudioDataSource`).
- **URL Import with Open Graph Metadata & Thumbnails:** Added **Import URL** in Home quick-create SpeedDial and Note Editor (with live **Fetch OG Preview** inside the link dialog), parsing `og:title`, `og:description`, `og:site_name`, and downloading/encrypting `og:image` thumbnails locally (`OpenGraphParser`, `DrawingOcrAttachmentRepository`).
- **True Markdown & Rich-Text Viewer Mode:** Added block and inline preview rendering (`RichNoteViewer`, `RichTextRenderer`) supporting `H1`/`H2`/`H3`, underline (`__text__`), bold, italic, strikethrough, highlight (`==text==`), code blocks, blockquotes, horizontal dividers, interactive inline checklists, clickable `LinkAnnotation.Url` links, and cursor-word formatting fallbacks.
- **Smart Palm Rejection & Stylus-Only Mode:** Added multi-tier **Palm Reject** (prioritizing `Stylus`/`Eraser`/`Mouse`, rejecting resting touch contacts while stylus is active/hovering and rejecting multi-finger palm touches) paired with an explicit **Stylus Only** toggle and visible status banner (`HandwritingScreen`).
- **Live Whisper Transcription Progress & Exit Guards:** Wired `whisper.cpp` `progress_callback` through JNI (`notely_whisper_jni.cpp`, `WhisperProgressCallback`) with an elapsed-time smoothing estimator (`0%–100%`), added **Insert into Note** action + reactive DB observation in `NoteEditorViewModel`, and added confirmation dialogs before leaving active recordings or unsaved transcripts.
- **Organization, Security & UI Polish:**
  - Toggleable **Pin / Unpin** and **Favorite / Unfavorite** long-press selection actions across `HomeScreen` and `NotesFilterListScreen`.
  - Long-press option sheets on **Tags** (Filter, Rename, Color, Delete) and **Folders** (Open, Rename, Recycle Bin).
  - Applied per-note custom palette colors inside `NoteEditorScreen` (`Scaffold` & `TopAppBar`).
  - Prompted **Save `.txt` Recovery Key** (`RecoverySecretSaveDialog`) automatically upon enabling App Lock and each time a new recovery secret is generated.
  - Updated Settings & About screens with `SupportDeveloperCard` (offline UPI QR dialog + GitHub Sponsors), `EngineDiagnosticsDialog`, inline cache cleanup, and `Reset Preferences`.
- **Calendar Date Note Creation, In-Note Date & Time Picker & Inline Folder/Tag Creation:** Create notes directly for any selected day in **Calendar** (`CalendarViewScreen`), adjust any note's date & time via Material 3 DatePicker/TimePicker (preserving custom timestamps across auto-saves), and create folders/tags inline inside the in-note **Folder & Tags** bottom sheet (`NoteEditorScreen`).
- **CI/CD & Documentation:** Added GitHub Actions CI ([ci.yml](.github/workflows/ci.yml)), signed multi-ABI + universal Release packaging ([release.yml](.github/workflows/release.yml)), `.github/ISSUE_TEMPLATE/*`, [CHANGELOG.md](CHANGELOG.md), [CONTRIBUTING.md](CONTRIBUTING.md), [DEVELOPMENT_STATUS.md](DEVELOPMENT_STATUS.md), [CODE_OF_CONDUCT.md](CODE_OF_CONDUCT.md), and [docs/ARCHITECTURE.md](docs/ARCHITECTURE.md).

### Fixed
- **Untitled Notes, Empty Fields & Encrypted Backups (`0 B` fix):** Fixed `CryptoPrimitives.decryptAesGcm` (`>=` 28-byte minimum for 12-byte IV + 16-byte GCM tag) so empty encrypted strings (such as untitled notes and drawing notes with empty body text) decrypt reliably across the vault, added `ExternalPickerLockGuard` + `BackupViewModel` password persistence so App Lock Immediate mode and SAF file pickers never lock the vault mid-export or produce 0-byte `.notelybackup.zip` files, switched `.notelybackup` creation to `*/*` to avoid forced `.zip` renaming, and added non-cancellable `persistScope` saves in `NoteEditorViewModel`.
- **New Drawing Note Visibility & Race Guard:** Synchronized `HandwritingViewModel.load` and `saveToVault` with immediate `noteId`/`drawingId` allocation and `Mutex` locking so drawings and parent `NoteType.DRAWING` notes always persist and display reliably in the Home note list.
- **In-Note Move to Trash Race:** Prevented `NoteEditorScreen` dispose auto-save from overwriting `isTrashed = false` after tapping **Move to Trash**.
- **Full-Bounds Multi-Page Drawing Export:** Expanded PNG & PDF rendering bounds to cover the live canvas size plus full stroke coordinates and stitched multi-page canvases cleanly in PNG exports.
- **Checklist Cursor Placement & Navigation:** Bottom toolbar checklist insertion now inserts `- [ ] ` at the active cursor line; disabled predictive-back scrubbing (`enableOnBackInvokedCallback="false"`) for crisp gesture back navigation; fixed `OpenGraph` / R8 ProGuard keep rules (`WhisperProgressCallback`, SQLCipher, OkHttp).

---

## [1.0.0] - 2026-12-03

Initial implementation and bug-fix baseline of **Notevora (Project Notely)**.

### Added
- **Zero-Knowledge Local Encryption:** AES-256-GCM field-level Room database encryption (`VaultCryptoManager`), chunked `NVEC` file encryption (`ChunkedEncryptedFile`), Argon2id key derivation (`BouncyCastle`), Android Keystore device KEK separation, Crockford recovery secrets + `.notelyrecovery` export, and portable encrypted `.notelybackup` archives.
- **19-Module Clean Architecture + Material 3 UI:** System, Light, Dark, and AMOLED Pure Black themes, Material You dynamic colors, 11 accent presets + HSV Color Wheel + HEX/RGB picker, per-note colors, adaptive tablet `NavigationRail`, Home Productivity Hub, Calendar, Timeline, and Reminders.
- **Notes, Voice, Offline Speech, Drawing & OCR:** Rich-text + Markdown editor with undo/redo & revision history; foreground `VoiceRecordingService` with waveform & crash recovery; Media3 `EncryptedAudioDataSource` player with bookmarks; on-device `whisper.cpp` offline transcription & downloadable SHA-256-verified language models; multi-page Canvas drawing; CameraX + ML Kit on-device OCR; App Lock (`PIN` 4/6/8 digits, Password, Biometrics, `FLAG_SECURE`); `.txt` recovery key export; and folder recycle bin restore.
