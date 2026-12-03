package com.notevora.notely.domain.repository

import com.notevora.notely.core.common.AppResult
import com.notevora.notely.domain.model.AppLockConfig
import com.notevora.notely.domain.model.BackupPreview
import com.notevora.notely.domain.model.DuplicateResolution
import com.notevora.notely.domain.model.ExportFormat
import com.notevora.notely.domain.model.LockMethod
import com.notevora.notely.domain.model.SecurityStatus
import kotlinx.coroutines.flow.Flow

interface SecurityAndBackupRepository {
    fun observeAppLockConfig(): Flow<AppLockConfig>
    fun observeSecurityStatus(): Flow<SecurityStatus>
    fun observeIsLocked(): Flow<Boolean>

    suspend fun ensureVaultInitialized(): AppResult<String?>
    suspend fun setupPinOrPassword(method: LockMethod, secret: CharArray, pinLength: Int = 6): AppResult<String>
    suspend fun verifyPinOrPassword(secret: CharArray): AppResult<Boolean>
    suspend fun unlockWithBiometricSuccess(): AppResult<Unit>
    suspend fun lockNow()
    suspend fun updateAppLockConfig(config: AppLockConfig): AppResult<Unit>
    suspend fun disableAppLock(currentSecret: CharArray): AppResult<Boolean>

    suspend fun changePassword(currentSecret: CharArray, newMethod: LockMethod, newSecret: CharArray, newPinLength: Int): AppResult<Unit>
    suspend fun generateRecoverySecret(): AppResult<String>
    suspend fun confirmRecoverySecretSaved(): AppResult<Unit>
    suspend fun recoverWithSecret(recoverySecret: String, newMethod: LockMethod, newSecret: CharArray, newPinLength: Int): AppResult<Unit>
    suspend fun exportRecoveryFile(targetUriString: String, protectionPassword: CharArray): AppResult<Unit>

    suspend fun exportEncryptedBackup(
        targetUriString: String,
        backupPassword: CharArray,
        selectedNoteIds: Set<String>? = null,
        selectedFolderId: String? = null,
    ): AppResult<Unit>

    suspend fun inspectEncryptedBackup(
        sourceUriString: String,
        backupPasswordOrRecovery: CharArray,
    ): AppResult<BackupPreview>

    suspend fun importEncryptedBackup(
        sourceUriString: String,
        backupPasswordOrRecovery: CharArray,
        selectedNoteIds: Set<String>? = null,
        duplicateResolution: DuplicateResolution = DuplicateResolution.SKIP,
    ): AppResult<Int>

    suspend fun verifyBackupIntegrity(sourceUriString: String, backupPasswordOrRecovery: CharArray): AppResult<Boolean>

    suspend fun exportNotesDocument(
        noteIds: Set<String>,
        format: ExportFormat,
        targetUriString: String,
    ): AppResult<Unit>
}
