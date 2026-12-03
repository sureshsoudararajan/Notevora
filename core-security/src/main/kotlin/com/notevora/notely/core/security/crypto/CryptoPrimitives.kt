package com.notevora.notely.core.security.crypto

import org.bouncycastle.crypto.generators.Argon2BytesGenerator
import org.bouncycastle.crypto.params.Argon2Parameters
import java.nio.ByteBuffer
import java.nio.CharBuffer
import java.nio.charset.StandardCharsets
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Base64
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec

/**
 * Established cryptographic primitives wrapper built on standard JCA AES-256-GCM
 * and BouncyCastle Argon2id. No custom cryptographic algorithms are implemented.
 */
object CryptoPrimitives {

    const val AES_KEY_BITS = 256
    const val AES_KEY_BYTES = 32
    const val GCM_IV_BYTES = 12
    const val GCM_TAG_BITS = 128
    const val GCM_TAG_BYTES = 16

    data class Argon2Config(
        val iterations: Int = 3,
        val memoryKb: Int = 32768, // 32 MiB balanced for mobile responsiveness & brute-force resistance
        val parallelism: Int = 2,
    )

    private val secureRandom = SecureRandom()

    fun randomBytes(length: Int): ByteArray {
        val out = ByteArray(length)
        secureRandom.nextBytes(out)
        return out
    }

    fun generateAes256KeyBytes(): ByteArray {
        val gen = KeyGenerator.getInstance("AES")
        gen.init(AES_KEY_BITS, secureRandom)
        return gen.generateKey().encoded
    }

    fun secretKeyFromBytes(keyBytes: ByteArray): SecretKey {
        require(keyBytes.size == AES_KEY_BYTES) { "Expected 32-byte AES-256 key" }
        return SecretKeySpec(keyBytes, "AES")
    }

    /**
     * Encrypts plaintext with AES-256-GCM using a fresh 12-byte random IV.
     * Output format: [12-byte IV | ciphertext + 16-byte GCM tag].
     */
    fun encryptAesGcm(
        keyBytes: ByteArray,
        plaintext: ByteArray,
        aad: ByteArray? = null,
    ): ByteArray {
        val iv = randomBytes(GCM_IV_BYTES)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, secretKeyFromBytes(keyBytes), GCMParameterSpec(GCM_TAG_BITS, iv))
        if (aad != null) {
            cipher.updateAAD(aad)
        }
        val cipherBytes = cipher.doFinal(plaintext)
        return ByteBuffer.allocate(GCM_IV_BYTES + cipherBytes.size)
            .put(iv)
            .put(cipherBytes)
            .array()
    }

    /**
     * Decrypts [12-byte IV | ciphertext + 16-byte GCM tag] and verifies the authentication tag.
     */
    fun decryptAesGcm(
        keyBytes: ByteArray,
        ivAndCiphertext: ByteArray,
        aad: ByteArray? = null,
    ): ByteArray {
        require(ivAndCiphertext.size >= GCM_IV_BYTES + GCM_TAG_BYTES) {
            "Ciphertext too short to contain IV and GCM tag"
        }
        val iv = ivAndCiphertext.copyOfRange(0, GCM_IV_BYTES)
        val cipherBytes = ivAndCiphertext.copyOfRange(GCM_IV_BYTES, ivAndCiphertext.size)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, secretKeyFromBytes(keyBytes), GCMParameterSpec(GCM_TAG_BITS, iv))
        if (aad != null) {
            cipher.updateAAD(aad)
        }
        return cipher.doFinal(cipherBytes)
    }

    fun encryptStringBase64(keyBytes: ByteArray, plaintext: String, aad: String? = null): String {
        val encrypted = encryptAesGcm(
            keyBytes = keyBytes,
            plaintext = plaintext.toByteArray(StandardCharsets.UTF_8),
            aad = aad?.toByteArray(StandardCharsets.UTF_8),
        )
        return Base64.getEncoder().encodeToString(encrypted)
    }

    fun decryptStringBase64(keyBytes: ByteArray, encoded: String, aad: String? = null): String {
        val raw = Base64.getDecoder().decode(encoded)
        val decrypted = decryptAesGcm(
            keyBytes = keyBytes,
            ivAndCiphertext = raw,
            aad = aad?.toByteArray(StandardCharsets.UTF_8),
        )
        return String(decrypted, StandardCharsets.UTF_8)
    }

    /**
     * Derives a 256-bit key from a password/PIN/recovery secret using Argon2id.
     * Clears the temporary UTF-8 byte array before returning.
     */
    fun deriveKeyArgon2id(
        secret: CharArray,
        salt: ByteArray,
        config: Argon2Config = Argon2Config(),
        outputLengthBytes: Int = AES_KEY_BYTES,
    ): ByteArray {
        val charBuffer = CharBuffer.wrap(secret)
        val byteBuffer = StandardCharsets.UTF_8.encode(charBuffer)
        val secretBytes = ByteArray(byteBuffer.remaining())
        byteBuffer.get(secretBytes)
        return try {
            val params = Argon2Parameters.Builder(Argon2Parameters.ARGON2_id)
                .withVersion(Argon2Parameters.ARGON2_VERSION_13)
                .withSalt(salt)
                .withIterations(config.iterations)
                .withMemoryAsKB(config.memoryKb)
                .withParallelism(config.parallelism)
                .build()
            val generator = Argon2BytesGenerator()
            generator.init(params)
            val derived = ByteArray(outputLengthBytes)
            generator.generateBytes(secretBytes, derived)
            derived
        } finally {
            secretBytes.fill(0)
            if (byteBuffer.hasArray()) {
                byteBuffer.array().fill(0)
            }
        }
    }

    fun sha256Hex(bytes: ByteArray): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(bytes)
        return digest.joinToString("") { "%02x".format(it) }
    }

    fun constantTimeEquals(a: ByteArray, b: ByteArray): Boolean = MessageDigest.isEqual(a, b)

    fun zeroize(vararg arrays: ByteArray?) {
        arrays.forEach { it?.fill(0) }
    }

    fun zeroize(vararg chars: CharArray?) {
        chars.forEach { it?.fill('\u0000') }
    }
}
