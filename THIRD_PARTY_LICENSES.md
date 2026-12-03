# Third-Party Open-Source Acknowledgements

Notevora (Project Notely) is licensed under **GNU GPL-3.0-or-later** and incorporates or links against the following open-source libraries:

1. **whisper.cpp & ggml** — MIT License (https://github.com/ggml-org/whisper.cpp)
   Used for local offline multilingual speech-to-text transcription via C++/JNI.
2. **BouncyCastle Crypto APIs (`bcprov-jdk18on`)** — MIT License (https://www.bouncycastle.org/)
   Used for Argon2id password-based key derivation.
3. **AndroidX Jetpack Libraries** — Apache License 2.0
   Compose Material 3, Room, DataStore, Navigation, WorkManager, Biometric, Media3 ExoPlayer/MediaSession/UI, CameraX, Hilt.
4. **OkHttp** — Apache License 2.0 (https://square.github.io/okhttp/)
   Used for resumable HTTPS Whisper model downloads (with SHA-256 verification) and user-initiated URL Open Graph metadata/thumbnail imports.
5. **Coil** — Apache License 2.0 (https://coil-kt.github.io/coil/)
6. **Kotlinx Coroutines & Kotlinx Serialization** — Apache License 2.0
7. **SQLCipher for Android** — BSD-style Open-Source License (https://www.zetetic.net/sqlcipher/)
8. **Google ML Kit Text Recognition** — Google APIs Terms of Service / On-Device ML Kit License
   Used strictly on-device for offline document OCR extraction.
