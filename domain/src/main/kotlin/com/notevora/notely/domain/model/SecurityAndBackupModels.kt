package com.notevora.notely.domain.model

import kotlinx.serialization.Serializable

enum class LockMethod {
    NONE,
    PIN,
    PASSWORD,
}

enum class LockTimeout(val label: String, val durationMs: Long) {
    IMMEDIATE("Immediately", 0L),
    SECONDS_30("After 30 seconds", 30_000L),
    MINUTES_1("After 1 minute", 60_000L),
    MINUTES_5("After 5 minutes", 300_000L),
    MINUTES_15("After 15 minutes", 900_000L),
    NEVER("Never automatically", Long.MAX_VALUE),
}

data class AppLockConfig(
    val isEnabled: Boolean = false,
    val lockMethod: LockMethod = LockMethod.NONE,
    val pinLength: Int = 6,
    val biometricEnabled: Boolean = false,
    val deviceCredentialFallback: Boolean = false,
    val lockTimeout: LockTimeout = LockTimeout.IMMEDIATE,
    val lockOnScreenOff: Boolean = true,
    val protectRecentsAndScreenshots: Boolean = true,
    val hideSensitiveNotifications: Boolean = true,
)

data class SecurityStatus(
    val isVaultInitialized: Boolean = false,
    val encryptionAlgorithm: String = "AES-256-GCM",
    val kdfAlgorithm: String = "Argon2id",
    val keyProtectionStatus: String = "Android Keystore Hardware-Backed",
    val isDatabaseEncrypted: Boolean = true,
    val isMediaEncrypted: Boolean = true,
    val isBackupEncryptionSupported: Boolean = true,
    val isRecoveryKeyConfigured: Boolean = false,
    val recoveryKeyConfirmedAtMs: Long? = null,
    val lastBackupAtMs: Long? = null,
    val lastBackupEncrypted: Boolean = false,
    val appLockEnabled: Boolean = false,
)

@Serializable
data class BackupManifest(
    val formatVersion: Int = 1,
    val appName: String = "Notevora",
    val createdAtMs: Long,
    val kdfAlgorithm: String = "Argon2id",
    val kdfSaltBase64: String,
    val kdfIterations: Int,
    val kdfMemoryKb: Int,
    val kdfParallelism: Int,
    val noteCount: Int,
    val folderCount: Int,
    val tagCount: Int,
    val recordingCount: Int,
    val drawingCount: Int,
    val attachmentCount: Int,
    val ocrCount: Int,
    val reminderCount: Int,
    val payloadSha256Hex: String,
)

enum class DuplicateResolution {
    SKIP,
    REPLACE,
    KEEP_BOTH,
}

enum class ExportFormat {
    ENCRYPTED_BACKUP,
    MARKDOWN,
    PLAIN_TEXT,
    PDF,
    ORIGINAL_AUDIO,
    PNG_DRAWING,
}

data class BackupPreview(
    val manifest: BackupManifest,
    val folders: List<Folder>,
    val noteTitlesById: Map<String, String>,
    val totalPayloadBytes: Long,
)
