# Security & Encryption Architecture — Notevora (Notely)

## 1. Threat Model & Core Guarantees
- **App Lock ≠ Encryption:** App Lock protects the unlocked UI session, whereas all persistent data is encrypted at rest independently of the UI lock screen.
- **No Plaintext Persistence:** Note titles, contents, rich-text formatting spans, checklists, folder names, tag names, revision snapshots, voice recordings, transcript segments, bookmarks, drawings, OCR results, attachment filenames, attachment payloads, reminders, and search history are encrypted before storage.
- **Zero Plaintext Temp Files:**
  - Media3 playback decrypts `ChunkedEncryptedFile` blocks on the fly in memory via `EncryptedAudioDataSource` (`O(1)` chunk seeking).
  - Whisper.cpp offline transcription decrypts WAV/PCM audio into volatile memory (`FloatArray`), runs inference, and zeroes buffers immediately.

## 2. Cryptographic Primitives
- **Symmetric Cipher:** `AES-256-GCM` (`AES/GCM/NoPadding`, 128-bit authentication tag, fresh random 12-byte IV per operation).
- **Key Derivation Function (KDF):** `Argon2id` (`ARGON2_VERSION_13`, BouncyCastle `Argon2BytesGenerator`, 32 MiB memory, 3 iterations, parallelism 2, 16-byte random salt).
- **Hardware Key Protection:** Android Keystore (`AndroidKeyStore`) AES-256-GCM Key Encryption Key (`notely_device_kek_v1`, TEE/StrongBox hardware-backed when available).

## 3. Key Separation
1. **Data Encryption Key (DEK):** 256-bit random AES key encrypting user notes, database fields, and local files.
2. **Device KEK:** Non-exportable Android Keystore key wrapping the DEK on-device.
3. **User Credential KEK:** Argon2id-derived key from PIN/Password wrapping a copy of the DEK (`AAD = NOTELY_USER_WRAPPED_DEK_V1`). Changing PIN/Password only re-wraps the 32-byte DEK.
4. **Recovery Secret KEK:** 256-bit random Crockford-encoded recovery secret with 2-byte SHA-256 typo-check suffix (`RecoverySecretCodec`), deriving an Argon2id KEK to wrap a copy of the DEK.
5. **Exported Recovery File (`.notelyrecovery`):** Wraps the recovery-wrapped DEK bundle using a separate user-selected protection password via Argon2id + AES-256-GCM + SHA-256. Never contains raw Android Keystore keys.

## 4. Database & File Encryption
- **Room Database (`notely_encrypted_vault.db`):** Every sensitive column is encrypted via `VaultCryptoManager.encryptField(plaintext, aad = "$table:$rowId")` before insertion.
- **Binary Files (`vault_audio/`, `vault_attachments/`, `vault_drawings/`, `vault_ocr/`):** Encrypted with `ChunkedEncryptedFile` (`NVEC` header, 64 KB chunks, unique 12-byte IV per chunk, `AAD = fileId || chunkIndex`), supporting constant-time random-access seeking and tamper rejection via GCM tags.

## 5. Portable Cross-Device Backups (`.notelybackup`)
- Outer ZIP container holds `manifest.json` (version, KDF salt/parameters, item counts, `payloadSha256Hex`) and `payload.enc`.
- `payload.enc` is an inner archive encrypted with an independent Argon2id key derived from the user's backup password + AES-256-GCM (`AAD = NOTELY_PORTABLE_BACKUP_V1`).
- Completely independent of Android Keystore, enabling seamless cross-device restore.
- Import verifies SHA-256 + GCM tag, guards against path traversal and oversized zip entries, previews contents, and supports `SKIP`, `REPLACE`, or `KEEP_BOTH` duplicate resolution.
