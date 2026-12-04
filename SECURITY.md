# Security Policy & Encryption Architecture — Notevora

## 1. Threat Model & Core Guarantees
- **App Lock ≠ Encryption:** App Lock protects the unlocked UI session (`PIN`, Password, Biometrics, `FLAG_SECURE`), whereas persistent vault data is encrypted at rest independently of App Lock.
- **Complete Local Encryption:** Note titles, contents, rich-text formatting spans, checklists, folder names, tag names, revision snapshots, voice recordings, transcript segments, bookmarks, drawings, OCR results, attachment filenames, attachment payloads, reminders, and search history are encrypted before storage.
- **Zero Plaintext Audio Temp Files:**
  - Media3 playback streams `ChunkedEncryptedFile` (`NVEC`) blocks in RAM via [EncryptedAudioDataSource.kt](core-audio/src/main/kotlin/com/notevora/notely/core/audio/player/EncryptedAudioDataSource.kt).
  - Offline `whisper.cpp` transcription decrypts WAV/PCM audio into volatile memory (`FloatArray`) and zeroes buffers immediately after inference.

## 2. Cryptographic Primitives & Key Separation
- **Symmetric Cipher:** `AES-256-GCM` (`AES/GCM/NoPadding`, 128-bit authentication tag, fresh 12-byte random IV per encryption).
- **KDF:** `Argon2id` (`ARGON2_VERSION_13`, BouncyCastle `Argon2BytesGenerator`, 32 MiB memory, 3 iterations, parallelism 2, 16-byte random salt).
- **Key Hierarchy ([VaultCryptoManager.kt](core-security/src/main/kotlin/com/notevora/notely/core/security/vault/VaultCryptoManager.kt)):**
  1. **Data Encryption Key (DEK):** Random 256-bit AES key encrypting database columns and vault files.
  2. **Device KEK:** Hardware-backed Android Keystore key (`notely_device_kek_v1`).
  3. **User Credential KEK:** Argon2id-derived key from App Lock PIN/Password (`AAD = NOTELY_USER_WRAPPED_DEK_V1`).
  4. **Recovery Secret KEK:** 256-bit Crockford-encoded recovery secret with 2-byte SHA-256 typo check (`RecoverySecretCodec`).
  5. **Encrypted Recovery Export (`.notelyrecovery`):** Wraps the recovery-wrapped DEK bundle with an independent protection password via Argon2id + AES-256-GCM + SHA-256. Never exports hardware Keystore keys.

## 3. Database & Binary Storage
- **Room Vault (`notely_encrypted_vault.db`):** Sensitive columns are encrypted via `encryptField(plaintext, aad = "$table:$rowId")`.
- **Binary Vault (`vault_audio/`, `vault_attachments/`, `vault_drawings/`, `vault_ocr/`):** Encrypted with `ChunkedEncryptedFile` (`NVEC` header, 64 KB chunks, unique 12-byte IV per chunk, `AAD = fileId || chunkIndex`) with tamper detection and constant-time range seeking.
- **Signed Release Integrity:** Official releases built by [.github/workflows/release.yml](.github/workflows/release.yml) are verified with `apksigner verify --print-certs` and distributed alongside `SHA256SUMS.txt`.

---

## Supported Versions

| Version | Supported | Notes |
| :---: | :---: | :--- |
| `1.0.x` | Yes | Initial public release (`v1.0.0`) on `main` |

---

## Reporting a Vulnerability

If you discover a security vulnerability (cryptographic implementation issue, backup codec flaw, native JNI bug, or URI/Intent validation bypass):

1. **Please do NOT open a public GitHub issue** with exploit payloads.
2. Report privately via [GitHub Security Advisories](https://github.com/sureshsoudararajan/Notevora/security/advisories/new).
3. Include reproduction steps, affected version/module, and stack trace or impact summary.

We aim to acknowledge reports within 72 hours, validate fixes with automated tests, and publish an advisory alongside the patched release.
