package com.notevora.notely.core.security.backup

import com.notevora.notely.core.security.crypto.CryptoPrimitives
import com.notevora.notely.domain.model.BackupManifest
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.io.OutputStream
import java.nio.charset.StandardCharsets
import java.util.Base64
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

/**
 * Portable encrypted ZIP backup container (.notelybackup).
 *
 * Structure:
 * - manifest.json: BackupManifest containing Argon2id salt/params, counts, and SHA-256 of payload.enc
 * - payload.enc: AES-256-GCM encrypted inner ZIP bytes (using AAD = "NOTELY_PORTABLE_BACKUP_V1")
 *
 * Completely independent of Android Keystore so backups restore on any compatible device.
 */
object PortableBackupCodec {

    private const val MANIFEST_ENTRY = "manifest.json"
    private const val PAYLOAD_ENTRY = "payload.enc"
    private const val AAD_TAG = "NOTELY_PORTABLE_BACKUP_V1"
    private const val MAX_ENTRY_BYTES = 512L * 1024L * 1024L // 512 MB guard against zip bombs

    private val json = Json {
        prettyPrint = true
        ignoreUnknownKeys = true
    }

    data class BackupCounts(
        val noteCount: Int,
        val folderCount: Int,
        val tagCount: Int,
        val recordingCount: Int,
        val drawingCount: Int,
        val attachmentCount: Int,
        val ocrCount: Int,
        val reminderCount: Int,
    )

    data class DecodedBackup(
        val manifest: BackupManifest,
        val innerArchiveFiles: Map<String, ByteArray>,
    )

    fun writeEncryptedBackup(
        output: OutputStream,
        backupPassword: CharArray,
        innerArchiveFiles: Map<String, ByteArray>,
        counts: BackupCounts,
        kdfConfig: CryptoPrimitives.Argon2Config = CryptoPrimitives.Argon2Config(),
    ): BackupManifest {
        require(backupPassword.isNotEmpty()) { "Backup password cannot be empty" }

        val innerZipOut = ByteArrayOutputStream()
        ZipOutputStream(innerZipOut).use { zos ->
            innerArchiveFiles.forEach { (path, bytes) ->
                val safePath = sanitizeZipPath(path)
                zos.putNextEntry(ZipEntry(safePath))
                zos.write(bytes)
                zos.closeEntry()
            }
        }
        val innerZipBytes = innerZipOut.toByteArray()

        val salt = CryptoPrimitives.randomBytes(16)
        val key = CryptoPrimitives.deriveKeyArgon2id(backupPassword, salt, kdfConfig)
        val encryptedPayload = try {
            CryptoPrimitives.encryptAesGcm(
                keyBytes = key,
                plaintext = innerZipBytes,
                aad = AAD_TAG.toByteArray(StandardCharsets.UTF_8),
            )
        } finally {
            CryptoPrimitives.zeroize(key, innerZipBytes)
        }

        val shaHex = CryptoPrimitives.sha256Hex(encryptedPayload)
        val manifest = BackupManifest(
            formatVersion = 1,
            createdAtMs = System.currentTimeMillis(),
            kdfSaltBase64 = Base64.getEncoder().encodeToString(salt),
            kdfIterations = kdfConfig.iterations,
            kdfMemoryKb = kdfConfig.memoryKb,
            kdfParallelism = kdfConfig.parallelism,
            noteCount = counts.noteCount,
            folderCount = counts.folderCount,
            tagCount = counts.tagCount,
            recordingCount = counts.recordingCount,
            drawingCount = counts.drawingCount,
            attachmentCount = counts.attachmentCount,
            ocrCount = counts.ocrCount,
            reminderCount = counts.reminderCount,
            payloadSha256Hex = shaHex,
        )

        ZipOutputStream(output).use { outerZip ->
            outerZip.putNextEntry(ZipEntry(MANIFEST_ENTRY))
            outerZip.write(json.encodeToString(manifest).toByteArray(StandardCharsets.UTF_8))
            outerZip.closeEntry()

            outerZip.putNextEntry(ZipEntry(PAYLOAD_ENTRY))
            outerZip.write(encryptedPayload)
            outerZip.closeEntry()

            outerZip.finish()
            outerZip.flush()
        }
        return manifest
    }

    fun readAndDecryptBackup(
        input: InputStream,
        backupPassword: CharArray,
    ): DecodedBackup {
        var manifestBytes: ByteArray? = null
        var encryptedPayloadBytes: ByteArray? = null

        ZipInputStream(input).use { zis ->
            var entry = zis.nextEntry
            while (entry != null) {
                if (!entry.isDirectory) {
                    val data = readBoundedEntry(zis, MAX_ENTRY_BYTES)
                    when (entry.name) {
                        MANIFEST_ENTRY -> manifestBytes = data
                        PAYLOAD_ENTRY -> encryptedPayloadBytes = data
                    }
                }
                zis.closeEntry()
                entry = zis.nextEntry
            }
        }

        val mBytes = manifestBytes ?: error("Corrupted backup: missing manifest.json")
        val pBytes = encryptedPayloadBytes ?: error("Corrupted backup: missing payload.enc")

        val manifest = json.decodeFromString<BackupManifest>(String(mBytes, StandardCharsets.UTF_8))
        require(manifest.formatVersion == 1) { "Unsupported backup format version: ${manifest.formatVersion}" }

        val actualSha = CryptoPrimitives.sha256Hex(pBytes)
        require(actualSha == manifest.payloadSha256Hex) { "Backup integrity verification failed (SHA-256 mismatch)" }

        val salt = Base64.getDecoder().decode(manifest.kdfSaltBase64)
        val key = CryptoPrimitives.deriveKeyArgon2id(
            secret = backupPassword,
            salt = salt,
            config = CryptoPrimitives.Argon2Config(
                iterations = manifest.kdfIterations,
                memoryKb = manifest.kdfMemoryKb,
                parallelism = manifest.kdfParallelism,
            ),
        )

        val innerZipBytes = try {
            CryptoPrimitives.decryptAesGcm(
                keyBytes = key,
                ivAndCiphertext = pBytes,
                aad = AAD_TAG.toByteArray(StandardCharsets.UTF_8),
            )
        } finally {
            CryptoPrimitives.zeroize(key)
        }

        val files = linkedMapOf<String, ByteArray>()
        var totalDecoded = 0L
        ZipInputStream(ByteArrayInputStream(innerZipBytes)).use { innerZis ->
            var entry = innerZis.nextEntry
            while (entry != null) {
                if (!entry.isDirectory) {
                    val safeName = sanitizeZipPath(entry.name)
                    val entryBytes = readBoundedEntry(innerZis, MAX_ENTRY_BYTES - totalDecoded)
                    totalDecoded += entryBytes.size
                    files[safeName] = entryBytes
                }
                innerZis.closeEntry()
                entry = innerZis.nextEntry
            }
        }
        CryptoPrimitives.zeroize(innerZipBytes)
        return DecodedBackup(manifest, files)
    }

    private fun readBoundedEntry(zis: ZipInputStream, maxBytes: Long): ByteArray {
        val out = ByteArrayOutputStream()
        val buf = ByteArray(16384)
        var total = 0L
        while (true) {
            val r = zis.read(buf)
            if (r < 0) break
            total += r
            require(total <= maxBytes) { "Backup entry exceeds safe size limit" }
            out.write(buf, 0, r)
        }
        return out.toByteArray()
    }

    private fun sanitizeZipPath(raw: String): String {
        val normalized = raw.replace('\\', '/').trimStart('/')
        require(!normalized.contains("..")) { "Unsafe zip path rejected: $raw" }
        return normalized
    }
}
