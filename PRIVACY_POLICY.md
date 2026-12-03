# Privacy Policy — Notevora (Project Notely)

**Effective Date:** December 3, 2026

Notevora (Project Notely) is an open-source, privacy-first, local-first Android notes and voice productivity platform. Protecting user data on-device is fundamental to its design.

---

## 1. Zero Data Collection or Tracking
- **No Accounts or Registration:** Notevora does not require registration, login credentials, email addresses, or phone numbers.
- **Zero Telemetry & Ads:** Notevora contains zero advertising SDKs, zero analytics SDKs, zero crash reporters, and zero tracking identifiers.
- **100% Local Encrypted Storage:** Notes, checklists, voice recordings, transcripts, drawings, OCR scans, reminders, folders, tags, and attachments are stored strictly inside encrypted local storage on your device (`android:allowBackup="false"`).

## 2. Explicit Network Usage (`INTERNET`)
Notevora never opens background connections or uploads user notes or voice recordings. `android.permission.INTERNET` is used **only** when you explicitly trigger one of these actions:
1. **Downloading Offline Whisper Speech Models:** Triggered manually in **Speech Language Manager** with SHA-256 checksum verification before activation.
2. **Importing a URL / Fetching Open Graph Previews:** Triggered manually when you tap **Import URL** or **Fetch OG Preview** to retrieve page title, description, site name, and optional `og:image` thumbnail (stored encrypted locally in your note).

## 3. Permissions Transparency
- **`RECORD_AUDIO`:** Used strictly while recording voice notes via an active user-initiated `VoiceRecordingService` foreground notification.
- **`CAMERA`:** Used strictly when opening the on-device ML Kit OCR document scanner; captured pages are encrypted immediately inside `vault_ocr/`.
- **`USE_BIOMETRIC`:** Used strictly for local Android `BiometricPrompt` / Device Credential unlock when enabled in **App Lock Settings**.
- **`POST_NOTIFICATIONS`, `FOREGROUND_SERVICE_MICROPHONE`, `FOREGROUND_SERVICE_MEDIA_PLAYBACK`:** Used solely for ongoing recording status, lock-screen/notification Media3 controls, and scheduled reminders (with sensitive titles redacted by default).

## 4. Portable Backups & Recovery Keys
- Android Auto Backup (`android:allowBackup="false"`) and cloud extraction are disabled so unencrypted or Keystore-bound files never leave the device automatically.
- Portable `.notelybackup`, `.notelyrecovery`, and optional user-exported `.txt` recovery key files are created only at user-chosen Storage Access Framework destinations.
