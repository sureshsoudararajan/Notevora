# Notevora (Project Notely)

**Advanced Encrypted Android Notes, Voice Recorder, Offline Speech-to-Text, Handwriting & OCR Productivity Platform**

Licensed under **GNU GPL-3.0** · Package ID: `com.notevora.notely` · Min SDK: Android 8.0 (API 26) · Target SDK: Android 17 (API 37)

## Key Capabilities
- **Complete Local Encryption:** AES-256-GCM field-level Room database encryption + Chunked AES-256-GCM streaming file encryption (`NVEC`) + Argon2id KDF + Android Keystore hardware-backed KEK separation.
- **App Lock & Biometrics:** PIN, Password, BiometricPrompt, Device Credential fallback, inactivity timeouts, lock on screen off, `FLAG_SECURE` screenshot/recents protection, and notification content privacy.
- **Voice Recording & Media3 Playback:** Foreground microphone recording (`16 kHz` mono PCM WAV), live waveform, pause/resume, crash recovery, O(1) seekable encrypted Media3 ExoPlayer playback (`0.5x–2.0x`), background/lock-screen media controls, and timestamped voice bookmarks.
- **Real Offline Speech-to-Text (`whisper.cpp`):** Native C++/JNI integration with `whisper.cpp`, downloadable multilingual GGML models (13+ languages with pause/resume/cancel/delete and SHA-256 checksum verification), and Synchronized Transcript Player with active segment highlight, auto-scroll, tap-to-seek, and inline editing.
- **Rich-Text, Checklists, Handwriting & OCR:** Rich-text + Markdown editor with undo/redo and revision history, multi-page stylus/finger drawing canvas with palm rejection and PNG/PDF export, CameraX + ML Kit on-device OCR scanner with rotate/crop/contrast enhancement, folders, nested folders, tags, calendar, timeline, reminders, and SAF attachments.
- **Portable Encrypted Backups & Recovery:** Cross-device `.notelybackup` (Argon2id + AES-256-GCM + SHA-256) with selective restore and duplicate resolution, plus `.notelyrecovery` recovery key export and account-less recovery.
- **Material 3 Theme Engine:** System, Light, Dark, AMOLED Pure Black, Material You Dynamic Color, 11 color palettes, interactive HSV Color Wheel + HEX/RGB picker, live theme preview, and adaptive tablet NavigationRail/multi-column layouts.

## Module Architecture
`app`, `core`, `core-security`, `core-database`, `core-ui`, `core-audio`, `core-speech`, `data`, `domain`, `feature-notes`, `feature-editor`, `feature-voice`, `feature-transcription`, `feature-handwriting`, `feature-ocr`, `feature-search`, `feature-backup`, `feature-security`, `feature-settings`.

## Building & Testing
```bash
./gradlew testDebugUnitTest
./gradlew :app:assembleDebug
./gradlew :app:assembleRelease :app:bundleRelease
```
