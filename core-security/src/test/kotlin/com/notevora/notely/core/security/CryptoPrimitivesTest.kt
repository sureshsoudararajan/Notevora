package com.notevora.notely.core.security

import com.notevora.notely.core.security.backup.PortableBackupCodec
import com.notevora.notely.core.security.crypto.ChunkedEncryptedFile
import com.notevora.notely.core.security.crypto.CryptoPrimitives
import com.notevora.notely.core.security.crypto.RecoverySecretCodec
import com.notevora.notely.core.security.recovery.RecoveryFileCodec
import com.notevora.notely.core.security.recovery.RecoverySecretPayload
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import javax.crypto.AEADBadTagException

class CryptoPrimitivesTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    @Test
    fun aesGcmEncryptDecryptRoundTripAndTamperRejection() {
        val key = CryptoPrimitives.generateAes256KeyBytes()
        val plaintext = "Private note secret title & voice transcript"
        val ct1 = CryptoPrimitives.encryptStringBase64(key, plaintext, aad = "note-1")
        val ct2 = CryptoPrimitives.encryptStringBase64(key, plaintext, aad = "note-1")

        assertNotEquals("Each encryption must use a fresh unique nonce/IV", ct1, ct2)
        assertEquals(plaintext, CryptoPrimitives.decryptStringBase64(key, ct1, aad = "note-1"))

        try {
            CryptoPrimitives.decryptStringBase64(key, ct1, aad = "wrong-aad")
            fail("Expected AEADBadTagException for AAD mismatch")
        } catch (_: AEADBadTagException) {
            // expected
        }

        // Empty strings (e.g. untitled note title or drawing note empty body) produce 12-byte IV + 16-byte GCM tag = 28 bytes
        val emptyCipher = CryptoPrimitives.encryptStringBase64(key, "", aad = "notes:empty")
        assertEquals("", CryptoPrimitives.decryptStringBase64(key, emptyCipher, aad = "notes:empty"))
        try {
            CryptoPrimitives.decryptStringBase64(key, emptyCipher, aad = "wrong-aad")
            fail("Expected AEADBadTagException for empty string AAD mismatch")
        } catch (_: AEADBadTagException) {
            // expected
        }
        try {
            CryptoPrimitives.decryptAesGcm(key, ByteArray(27))
            fail("Expected IllegalArgumentException for truncated 27-byte payload")
        } catch (_: IllegalArgumentException) {
            // expected
        }
    }

    @Test
    fun argon2idKeyDerivationDeterministicWithSameSalt() {
        val salt = CryptoPrimitives.randomBytes(16)
        val cfg = CryptoPrimitives.Argon2Config(iterations = 2, memoryKb = 4096, parallelism = 1)
        val k1 = CryptoPrimitives.deriveKeyArgon2id("myStrongPass!".toCharArray(), salt, cfg)
        val k2 = CryptoPrimitives.deriveKeyArgon2id("myStrongPass!".toCharArray(), salt, cfg)
        val k3 = CryptoPrimitives.deriveKeyArgon2id("wrongPass".toCharArray(), salt, cfg)

        assertArrayEquals(k1, k2)
        assertTrue(!k1.contentEquals(k3))
    }

    @Test
    fun recoverySecretChecksumDetectsTypos() {
        val secret = RecoverySecretCodec.generateRecoverySecret()
        assertNotNull(RecoverySecretCodec.normalizeAndValidate(secret))
        assertNotNull(RecoverySecretCodec.normalizeAndValidate(secret.lowercase().replace("-", " ")))

        val tampered = if (secret.last() == 'A') secret.dropLast(1) + 'B' else secret.dropLast(1) + 'A'
        assertNull("Single-char typo should be rejected by checksum", RecoverySecretCodec.normalizeAndValidate(tampered))
    }

    @Test
    fun chunkedEncryptedFileSupportsRandomAccessSeekingAndTamperDetection() {
        val key = CryptoPrimitives.generateAes256KeyBytes()
        val original = ByteArray(150_000) { idx -> ((idx * 31) % 251).toByte() }
        val encFile = tempFolder.newFile("audio.enc")

        val written = ChunkedEncryptedFile.encryptBytes(key, original, encFile)
        assertEquals(original.size.toLong(), written)
        assertEquals(original.size.toLong(), ChunkedEncryptedFile.readPlaintextLength(encFile))

        // Seek across chunk boundary (chunk size = 65536)
        val slice = ByteArray(20_000)
        val read = ChunkedEncryptedFile.readRange(key, encFile, 60_000L, slice, 0, slice.size)
        assertEquals(slice.size, read)
        assertArrayEquals(original.copyOfRange(60_000, 80_000), slice)

        val fullDecrypted = ChunkedEncryptedFile.decryptAllBytes(key, encFile)
        assertArrayEquals(original, fullDecrypted)

        // Flip a byte inside chunk payload and verify GCM tag fails
        val raw = encFile.readBytes()
        raw[ChunkedEncryptedFile.HEADER_SIZE + 25] = (raw[ChunkedEncryptedFile.HEADER_SIZE + 25].toInt() xor 0xFF).toByte()
        encFile.writeBytes(raw)
        try {
            ChunkedEncryptedFile.decryptAllBytes(key, encFile)
            fail("Tampered chunk should fail GCM verification")
        } catch (_: AEADBadTagException) {
            // expected
        }
    }

    @Test
    fun portableRecoveryFileRoundTripAndWrongPasswordRejection() {
        val cfg = CryptoPrimitives.Argon2Config(iterations = 2, memoryKb = 4096, parallelism = 1)
        val payload = RecoverySecretPayload(
            recoveryWrappedDekBase64 = "wrappedDekSample",
            recoverySaltBase64 = "saltSample",
            recoveryIterations = 2,
            recoveryMemoryKb = 4096,
            recoveryParallelism = 1,
            recoverySecretHint = "ABCD…-…WXYZ",
        )
        val jsonText = RecoveryFileCodec.createRecoveryFileJson(payload, "ProtectMe!42".toCharArray(), cfg)
        val restored = RecoveryFileCodec.decryptRecoveryFileJson(jsonText, "ProtectMe!42".toCharArray())
        assertEquals(payload, restored)

        try {
            RecoveryFileCodec.decryptRecoveryFileJson(jsonText, "WrongPass".toCharArray())
            fail("Wrong password must fail recovery decryption")
        } catch (_: AEADBadTagException) {
            // expected
        }
    }

    @Test
    fun portableEncryptedBackupRoundTripIntegrityAndWrongPasswordRejection() {
        val cfg = CryptoPrimitives.Argon2Config(iterations = 2, memoryKb = 4096, parallelism = 1)
        val files = mapOf(
            "notes/vault.json" to """{"title":"Secret Note"}""".toByteArray(),
            "audio/rec1.bin" to ByteArray(4096) { it.toByte() },
        )
        val counts = PortableBackupCodec.BackupCounts(
            noteCount = 1,
            folderCount = 0,
            tagCount = 0,
            recordingCount = 1,
            drawingCount = 0,
            attachmentCount = 0,
            ocrCount = 0,
            reminderCount = 0,
        )
        val out = ByteArrayOutputStream()
        val manifest = PortableBackupCodec.writeEncryptedBackup(
            output = out,
            backupPassword = "BackupPassword#99".toCharArray(),
            innerArchiveFiles = files,
            counts = counts,
            kdfConfig = cfg,
        )
        assertEquals(1, manifest.noteCount)
        val backupBytes = out.toByteArray()

        val decoded = PortableBackupCodec.readAndDecryptBackup(
            input = ByteArrayInputStream(backupBytes),
            backupPassword = "BackupPassword#99".toCharArray(),
        )
        assertArrayEquals(files["notes/vault.json"], decoded.innerArchiveFiles["notes/vault.json"])
        assertArrayEquals(files["audio/rec1.bin"], decoded.innerArchiveFiles["audio/rec1.bin"])

        try {
            PortableBackupCodec.readAndDecryptBackup(
                input = ByteArrayInputStream(backupBytes),
                backupPassword = "BadPassword".toCharArray(),
            )
            fail("Wrong backup password must fail")
        } catch (_: AEADBadTagException) {
            // expected
        }
    }
}
