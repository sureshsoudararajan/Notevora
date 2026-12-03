# Privacy Policy — Notevora (Notely)

**Effective Date:** December 3, 2026

Notevora (Project Notely) is built around a strict **privacy-first, local-first, offline-capable** architecture.

## 1. Data Collection
- **No Account Required:** Notevora does not require registration, login, email addresses, or phone numbers.
- **Zero Telemetry & Ads:** Notevora contains zero advertising SDKs, zero third-party analytics, and zero behavioral tracking.
- **No Cloud Storage:** All notes, checklists, voice recordings, transcripts, drawings, OCR scans, reminders, folders, tags, and attachments remain strictly on your device in encrypted local storage.

## 2. Permissions Transparency
- **Microphone (`RECORD_AUDIO`):** Used strictly when you explicitly tap Record to capture encrypted voice notes. Never records in the background without an ongoing foreground notification initiated by you.
- **Camera (`CAMERA`):** Used strictly when you open the on-device OCR document scanner. Images are processed locally via ML Kit Text Recognition and stored encrypted on your device.
- **Internet (`INTERNET`):** Used exclusively when you manually initiate downloading an offline Whisper speech recognition language model in Language Manager. Voice recordings are never uploaded without explicit user consent.
- **Biometrics (`USE_BIOMETRIC`):** Used solely for local Android BiometricPrompt authentication when enabled in App Lock Settings.
- **Notifications (`POST_NOTIFICATIONS`):** Used for foreground voice recording status, media playback controls, and local note reminders (with sensitive titles redacted by default).

## 3. Backups
- Android cloud auto-backup (`android:allowBackup`) is disabled so unencrypted data never leaves the device.
- User-initiated `.notelybackup` exports are encrypted end-to-end with your chosen backup password via Argon2id and AES-256-GCM.
