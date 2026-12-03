package com.notevora.notely.core.security.recovery

import com.notevora.notely.core.security.crypto.CryptoPrimitives
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.nio.charset.StandardCharsets
import java.util.Base64

/**
 * Portable encrypted recovery file (.notelyrecovery).
 * Wraps the recovery-protected DEK envelope using a user-chosen protection password
 * via Argon2id + AES-256-GCM. Never contains raw Android Keystore keys.
 */
@Serializable
data class PortableRecoveryEnvelope(
    val formatVersion: Int = 1,
    val appName: String = "Notevora",
    val createdAtMs: Long,
    val kdfAlgorithm: String = "Argon2id",
    val kdfIterations: Int,
    val kdfMemoryKb: Int,
    val kdfParallelism: Int,
    val kdfSaltBase64: String,
    val encryptedSecretPayloadBase64: String,
    val payloadSha256Hex: String,
)

@Serializable
data class RecoverySecretPayload(
    val recoveryWrappedDekBase64: String,
    val recoverySaltBase64: String,
    val recoveryIterations: Int,
    val recoveryMemoryKb: Int,
    val recoveryParallelism: Int,
    val recoverySecretHint: String,
)

object RecoveryFileCodec {

    private val json = Json {
        prettyPrint = true
        ignoreUnknownKeys = true
    }

    private const val AAD_TAG = "NOTELY_RECOVERY_FILE_V1"

    fun createRecoveryFileJson(
        payload: RecoverySecretPayload,
        protectionPassword: CharArray,
        config: CryptoPrimitives.Argon2Config = CryptoPrimitives.Argon2Config(),
    ): String {
        val salt = CryptoPrimitives.randomBytes(16)
        val key = CryptoPrimitives.deriveKeyArgon2id(protectionPassword, salt, config)
        return try {
            val plaintext = json.encodeToString(payload).toByteArray(StandardCharsets.UTF_8)
            val encrypted = CryptoPrimitives.encryptAesGcm(
                keyBytes = key,
                plaintext = plaintext,
                aad = AAD_TAG.toByteArray(StandardCharsets.UTF_8),
            )
            val shaHex = CryptoPrimitives.sha256Hex(encrypted)
            val envelope = PortableRecoveryEnvelope(
                createdAtMs = System.currentTimeMillis(),
                kdfIterations = config.iterations,
                kdfMemoryKb = config.memoryKb,
                kdfParallelism = config.parallelism,
                kdfSaltBase64 = Base64.getEncoder().encodeToString(salt),
                encryptedSecretPayloadBase64 = Base64.getEncoder().encodeToString(encrypted),
                payloadSha256Hex = shaHex,
            )
            json.encodeToString(envelope)
        } finally {
            CryptoPrimitives.zeroize(key)
        }
    }

    fun decryptRecoveryFileJson(
        envelopeJson: String,
        protectionPassword: CharArray,
    ): RecoverySecretPayload {
        val envelope = json.decodeFromString<PortableRecoveryEnvelope>(envelopeJson)
        val encrypted = Base64.getDecoder().decode(envelope.encryptedSecretPayloadBase64)
        val actualSha = CryptoPrimitives.sha256Hex(encrypted)
        require(actualSha == envelope.payloadSha256Hex) { "Recovery file integrity check failed" }
        val salt = Base64.getDecoder().decode(envelope.kdfSaltBase64)
        val key = CryptoPrimitives.deriveKeyArgon2id(
            secret = protectionPassword,
            salt = salt,
            config = CryptoPrimitives.Argon2Config(
                iterations = envelope.kdfIterations,
                memoryKb = envelope.kdfMemoryKb,
                parallelism = envelope.kdfParallelism,
            ),
        )
        return try {
            val plaintext = CryptoPrimitives.decryptAesGcm(
                keyBytes = key,
                ivAndCiphertext = encrypted,
                aad = AAD_TAG.toByteArray(StandardCharsets.UTF_8),
            )
            json.decodeFromString<RecoverySecretPayload>(String(plaintext, StandardCharsets.UTF_8))
        } finally {
            CryptoPrimitives.zeroize(key)
        }
    }
}
