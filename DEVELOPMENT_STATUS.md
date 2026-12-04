# Notevora Development Status (`v1.0.0`)

Current implementation, verification, and release readiness tracking for **Notevora (Project Notely)**.

## Release Checklist

| Area | Status | Notes & References |
| :--- | :---: | :--- |
| **Multi-Module Architecture** | Ready | 19 Gradle modules ([settings.gradle.kts](settings.gradle.kts), [docs/ARCHITECTURE.md](docs/ARCHITECTURE.md)) |
| **Zero-Knowledge Encryption & Vault** | Ready | AES-256-GCM fields (0-byte empty-string safe) + Chunked `NVEC` streams + Argon2id + Android Keystore + `ExternalPickerLockGuard` ([SECURITY.md](SECURITY.md)) |
| **App Lock & Recovery Save Prompts** | Ready | 4/6/8 PIN, Password, Biometrics, `FLAG_SECURE`, auto `.txt` save prompts on first launch, lock enable & regeneration |
| **Rich-Text Editor, Folders & Calendar** | Ready | Markdown & span editor, `RichNoteViewer` (`H1–H3`, `__underline__`, `==highlight==`, links, code, quotes, dividers), cursor checklists, note colors, inline Folder/Tag creation, Calendar date notes & Date/Time picker |
| **Voice Recording & Offline `whisper.cpp`** | Ready | Foreground recorder, `EncryptedAudioDataSource`, native Whisper JNI progress callback (`0%–100%`), exit guards & note insertion |
| **Handwriting Canvas & Multi-Page Export** | Ready | Smart Palm Rejection + Stylus-Only mode, full-bounds PNG stitching & multi-page PDF export |
| **On-Device OCR & URL Open Graph Import** | Ready | CameraX + ML Kit OCR, OkHttp + `OpenGraphParser` metadata + encrypted thumbnail import |
| **In-Note Encrypted Media Viewers** | Ready | In-app pinch-zoom Images, Audio mini-player, streaming encrypted Video (`ExoPlayer`), `PdfRenderer` PDFs, Text viewer |
| **ABI Splits, R8 Minify & Release CI** | Ready | R8 Full Mode + ML Kit `ComponentRegistrar` rules, `-PenableAbiSplits=true` (`arm64-v8a`, `armeabi-v7a`, `x86_64`, `universal`) + single universal debug APK + `mapping.txt` + `SHA256SUMS.txt` |

---

## Automated Test Suites

| Module | Test Suite File | Coverage Focus |
| :--- | :--- | :--- |
| `:core` | [OpenGraphParserTest.kt](core/src/test/kotlin/com/notevora/notely/core/common/OpenGraphParserTest.kt) | Open Graph `og:title`, `og:description`, relative `og:image`, and HTML entity decoding |
| `:core` | [TextMetricsCalculatorTest.kt](core/src/test/kotlin/com/notevora/notely/core/common/TextMetricsCalculatorTest.kt) | Word count, character count, and reading time calculations |
| `:core-ui` | [QrCodeGeneratorTest.kt](core-ui/src/test/kotlin/com/notevora/notely/core/ui/components/QrCodeGeneratorTest.kt) | UPI payment URI formatting and offline ISO 18004 QR matrix encoding |
| `:core-security` | [CryptoPrimitivesTest.kt](core-security/src/test/kotlin/com/notevora/notely/core/security/CryptoPrimitivesTest.kt) | AES-GCM, Argon2id, recovery checksums, `ChunkedEncryptedFile`, `.notelyrecovery`, and `.notelybackup` integrity |
| `:core-audio` | [WavAudioCodecTest.kt](core-audio/src/test/kotlin/com/notevora/notely/core/audio/recorder/WavAudioCodecTest.kt) | 16 kHz mono RIFF WAV headers, duration, and waveform amplitude computation |
| `:feature-editor` | [RichTextRendererTest.kt](feature-editor/src/test/kotlin/com/notevora/notely/feature/editor/RichTextRendererTest.kt) | Markdown delimiter stripping, `RichTextSpan` remapping, link annotations, and code fence isolation |

---

## Release Build Matrix (`v*` Tag)

When pushing a `v*` tag (such as `v1.0.0`), [.github/workflows/release.yml](.github/workflows/release.yml) builds and attaches all 7 release assets after `apksigner` signature verification:

- **Signed Release APKs (R8 Minified):** `notevora-<tag>-arm64-v8a.apk`, `notevora-<tag>-armeabi-v7a.apk`, `notevora-<tag>-x86_64.apk`, `notevora-<tag>-universal.apk`
- **Universal Debug APK:** `notevora-<tag>-debug.apk`
- **Symbol Mapping & Checksums:** `notevora-<tag>-mapping.txt`, `SHA256SUMS.txt`
