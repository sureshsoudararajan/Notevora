package com.notevora.notely.core.security.vault

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.notevora.notely.core.security.crypto.ChunkedEncryptedFile
import com.notevora.notely.core.security.crypto.CryptoPrimitives
import com.notevora.notely.core.security.crypto.RecoverySecretCodec
import com.notevora.notely.core.security.keystore.AndroidKeystoreWrapper
import com.notevora.notely.core.security.recovery.RecoveryFileCodec
import com.notevora.notely.core.security.recovery.RecoverySecretPayload
import com.notevora.notely.domain.model.AppLockConfig
import com.notevora.notely.domain.model.LockMethod
import com.notevora.notely.domain.model.LockTimeout
import com.notevora.notely.domain.model.SecurityStatus
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.io.File
import java.io.InputStream
import java.io.OutputStream
import java.nio.charset.StandardCharsets
import java.util.Base64
import javax.inject.Inject
import javax.inject.Singleton

private val Context.vaultSecurityDataStore: DataStore<Preferences> by preferencesDataStore(name = "notely_vault_security")

/**
 * Central coordinator for Notely's local encryption lifecycle:
 * - Separates 256-bit Data Encryption Key (DEK) from Device Keystore KEK, Password/PIN Argon2id KEK,
 *   and Recovery Secret Argon2id KEK.
 * - Zeroizes in-memory DEK on lock and never persists plaintext PINs, passwords, or raw DEKs.
 */
@Singleton
class VaultCryptoManager @Inject constructor(
    @ApplicationContext private val context: Context,
    private val keystoreWrapper: AndroidKeystoreWrapper,
) {
    private object Keys {
        val VAULT_INITIALIZED = booleanPreferencesKey("vault_initialized")
        val KEYSTORE_WRAPPED_DEK = stringPreferencesKey("keystore_wrapped_dek")
        val PASSWORD_WRAPPED_DEK = stringPreferencesKey("password_wrapped_dek")
        val PASSWORD_SALT = stringPreferencesKey("password_salt")
        val PASSWORD_ITER = intPreferencesKey("password_iter")
        val PASSWORD_MEM_KB = intPreferencesKey("password_mem_kb")
        val PASSWORD_PAR = intPreferencesKey("password_par")

        val RECOVERY_WRAPPED_DEK = stringPreferencesKey("recovery_wrapped_dek")
        val RECOVERY_SALT = stringPreferencesKey("recovery_salt")
        val RECOVERY_ITER = intPreferencesKey("recovery_iter")
        val RECOVERY_MEM_KB = intPreferencesKey("recovery_mem_kb")
        val RECOVERY_PAR = intPreferencesKey("recovery_par")
        val RECOVERY_HINT = stringPreferencesKey("recovery_hint")
        val RECOVERY_CONFIRMED_AT = longPreferencesKey("recovery_confirmed_at")

        val LOCK_ENABLED = booleanPreferencesKey("lock_enabled")
        val LOCK_METHOD = stringPreferencesKey("lock_method")
        val PIN_LENGTH = intPreferencesKey("pin_length")
        val BIOMETRIC_ENABLED = booleanPreferencesKey("biometric_enabled")
        val DEVICE_CRED_FALLBACK = booleanPreferencesKey("device_cred_fallback")
        val LOCK_TIMEOUT = stringPreferencesKey("lock_timeout")
        val LOCK_ON_SCREEN_OFF = booleanPreferencesKey("lock_on_screen_off")
        val PROTECT_RECENTS = booleanPreferencesKey("protect_recents")
        val HIDE_NOTIFICATIONS = booleanPreferencesKey("hide_notifications")

        val LAST_BACKUP_AT = longPreferencesKey("last_backup_at")
        val LAST_BACKUP_ENCRYPTED = booleanPreferencesKey("last_backup_encrypted")
    }

    private val mutex = Mutex()
    private val store = context.vaultSecurityDataStore
    private val kdfConfig = CryptoPrimitives.Argon2Config()

    @Volatile
    private var activeDek: ByteArray? = null

    private val _isLocked = MutableStateFlow(false)
    val isLocked: StateFlow<Boolean> = _isLocked.asStateFlow()

    private val _isVaultReady = MutableStateFlow(false)
    val isVaultReady: StateFlow<Boolean> = _isVaultReady.asStateFlow()

    private val aadUserDek = "NOTELY_USER_WRAPPED_DEK_V1".toByteArray(StandardCharsets.UTF_8)
    private val aadRecoveryDek = "NOTELY_RECOVERY_WRAPPED_DEK_V1".toByteArray(StandardCharsets.UTF_8)

    val appLockConfigFlow: Flow<AppLockConfig> = store.data.map { prefs ->
        AppLockConfig(
            isEnabled = prefs[Keys.LOCK_ENABLED] ?: false,
            lockMethod = prefs[Keys.LOCK_METHOD]?.let { runCatching { LockMethod.valueOf(it) }.getOrNull() } ?: LockMethod.NONE,
            pinLength = prefs[Keys.PIN_LENGTH] ?: 6,
            biometricEnabled = prefs[Keys.BIOMETRIC_ENABLED] ?: false,
            deviceCredentialFallback = prefs[Keys.DEVICE_CRED_FALLBACK] ?: false,
            lockTimeout = prefs[Keys.LOCK_TIMEOUT]?.let { runCatching { LockTimeout.valueOf(it) }.getOrNull() } ?: LockTimeout.IMMEDIATE,
            lockOnScreenOff = prefs[Keys.LOCK_ON_SCREEN_OFF] ?: true,
            protectRecentsAndScreenshots = prefs[Keys.PROTECT_RECENTS] ?: true,
            hideSensitiveNotifications = prefs[Keys.HIDE_NOTIFICATIONS] ?: true,
        )
    }

    val securityStatusFlow: Flow<SecurityStatus> = store.data.map { prefs ->
        SecurityStatus(
            isVaultInitialized = prefs[Keys.VAULT_INITIALIZED] ?: false,
            encryptionAlgorithm = "AES-256-GCM",
            kdfAlgorithm = "Argon2id (32 MiB, 3 iter)",
            keyProtectionStatus = keystoreWrapper.describeKeyProtectionStatus(),
            isDatabaseEncrypted = true,
            isMediaEncrypted = true,
            isBackupEncryptionSupported = true,
            isRecoveryKeyConfigured = !prefs[Keys.RECOVERY_WRAPPED_DEK].isNullOrBlank(),
            recoveryKeyConfirmedAtMs = prefs[Keys.RECOVERY_CONFIRMED_AT],
            lastBackupAtMs = prefs[Keys.LAST_BACKUP_AT],
            lastBackupEncrypted = prefs[Keys.LAST_BACKUP_ENCRYPTED] ?: false,
            appLockEnabled = prefs[Keys.LOCK_ENABLED] ?: false,
        )
    }

    /**
     * Initializes the encrypted vault on first launch or loads the DEK if app lock is disabled.
     * Returns a newly generated recovery secret ONLY on first-ever vault creation.
     */
    suspend fun ensureInitialized(): String? = mutex.withLock {
        val prefs = store.data.first()
        val initialized = prefs[Keys.VAULT_INITIALIZED] ?: false
        if (!initialized) {
            val newDek = CryptoPrimitives.generateAes256KeyBytes()
            val recoverySecret = RecoverySecretCodec.generateRecoverySecret()
            val recoverySalt = CryptoPrimitives.randomBytes(16)
            val recoveryKek = CryptoPrimitives.deriveKeyArgon2id(
                secret = recoverySecret.toCharArray(),
                salt = recoverySalt,
                config = kdfConfig,
            )
            try {
                val keystoreWrapped = keystoreWrapper.wrapDekBase64(newDek)
                val recoveryWrapped = Base64.getEncoder().encodeToString(
                    CryptoPrimitives.encryptAesGcm(recoveryKek, newDek, aadRecoveryDek),
                )
                store.edit { edit ->
                    edit[Keys.VAULT_INITIALIZED] = true
                    edit[Keys.KEYSTORE_WRAPPED_DEK] = keystoreWrapped
                    edit[Keys.RECOVERY_WRAPPED_DEK] = recoveryWrapped
                    edit[Keys.RECOVERY_SALT] = Base64.getEncoder().encodeToString(recoverySalt)
                    edit[Keys.RECOVERY_ITER] = kdfConfig.iterations
                    edit[Keys.RECOVERY_MEM_KB] = kdfConfig.memoryKb
                    edit[Keys.RECOVERY_PAR] = kdfConfig.parallelism
                    edit[Keys.RECOVERY_HINT] = recoverySecret.take(4) + "…-…" + recoverySecret.takeLast(4)
                }
                activeDek = newDek.copyOf()
                _isLocked.value = false
                _isVaultReady.value = true
                return recoverySecret
            } finally {
                CryptoPrimitives.zeroize(newDek, recoveryKek)
            }
        }

        val lockEnabled = prefs[Keys.LOCK_ENABLED] ?: false
        if (!lockEnabled) {
            if (activeDek == null) {
                val wrapped = prefs[Keys.KEYSTORE_WRAPPED_DEK]
                if (!wrapped.isNullOrBlank()) {
                    activeDek = keystoreWrapper.unwrapDekBase64(wrapped)
                }
            }
            _isLocked.value = false
            _isVaultReady.value = activeDek != null
        } else {
            if (activeDek == null) {
                _isLocked.value = true
                _isVaultReady.value = false
            } else {
                _isVaultReady.value = true
            }
        }
        return null
    }

    suspend fun setupPinOrPassword(
        method: LockMethod,
        secret: CharArray,
        pinLength: Int,
        regenerateRecovery: Boolean = true,
    ): String {
        require(method == LockMethod.PIN || method == LockMethod.PASSWORD)
        require(secret.isNotEmpty()) { "Secret cannot be empty" }
        return mutex.withLock {
            val dek = obtainCurrentOrKeystoreDekLocked()
            val salt = CryptoPrimitives.randomBytes(16)
            val kek = CryptoPrimitives.deriveKeyArgon2id(secret, salt, kdfConfig)
            try {
                val wrapped = Base64.getEncoder().encodeToString(
                    CryptoPrimitives.encryptAesGcm(kek, dek, aadUserDek),
                )
                val prefs = store.data.first()
                var generatedRecovery: String? = null
                if (regenerateRecovery || prefs[Keys.RECOVERY_WRAPPED_DEK].isNullOrBlank()) {
                    generatedRecovery = wrapWithNewRecoveryLocked(dek)
                }
                store.edit { edit ->
                    edit[Keys.LOCK_ENABLED] = true
                    edit[Keys.LOCK_METHOD] = method.name
                    edit[Keys.PIN_LENGTH] = pinLength
                    edit[Keys.PASSWORD_WRAPPED_DEK] = wrapped
                    edit[Keys.PASSWORD_SALT] = Base64.getEncoder().encodeToString(salt)
                    edit[Keys.PASSWORD_ITER] = kdfConfig.iterations
                    edit[Keys.PASSWORD_MEM_KB] = kdfConfig.memoryKb
                    edit[Keys.PASSWORD_PAR] = kdfConfig.parallelism
                }
                activeDek = dek.copyOf()
                _isLocked.value = false
                _isVaultReady.value = true
                generatedRecovery ?: (prefs[Keys.RECOVERY_HINT] ?: "Configured")
            } finally {
                CryptoPrimitives.zeroize(kek)
            }
        }
    }

    suspend fun verifyAndUnlock(secret: CharArray): Boolean = mutex.withLock {
        val prefs = store.data.first()
        val wrappedB64 = prefs[Keys.PASSWORD_WRAPPED_DEK] ?: return@withLock false
        val saltB64 = prefs[Keys.PASSWORD_SALT] ?: return@withLock false
        val cfg = CryptoPrimitives.Argon2Config(
            iterations = prefs[Keys.PASSWORD_ITER] ?: kdfConfig.iterations,
            memoryKb = prefs[Keys.PASSWORD_MEM_KB] ?: kdfConfig.memoryKb,
            parallelism = prefs[Keys.PASSWORD_PAR] ?: kdfConfig.parallelism,
        )
        val kek = CryptoPrimitives.deriveKeyArgon2id(secret, Base64.getDecoder().decode(saltB64), cfg)
        return@withLock try {
            val dek = CryptoPrimitives.decryptAesGcm(
                keyBytes = kek,
                ivAndCiphertext = Base64.getDecoder().decode(wrappedB64),
                aad = aadUserDek,
            )
            activeDek?.fill(0)
            activeDek = dek
            _isLocked.value = false
            _isVaultReady.value = true
            true
        } catch (_: Throwable) {
            false
        } finally {
            CryptoPrimitives.zeroize(kek)
        }
    }

    suspend fun unlockWithBiometric(): Boolean = mutex.withLock {
        val prefs = store.data.first()
        val wrapped = prefs[Keys.KEYSTORE_WRAPPED_DEK] ?: return@withLock false
        val dek = keystoreWrapper.unwrapDekBase64(wrapped)
        activeDek?.fill(0)
        activeDek = dek
        _isLocked.value = false
        _isVaultReady.value = true
        true
    }

    suspend fun lockNow() = mutex.withLock {
        val prefs = store.data.first()
        if (prefs[Keys.LOCK_ENABLED] == true) {
            activeDek?.fill(0)
            activeDek = null
            _isLocked.value = true
            _isVaultReady.value = false
        }
    }

    suspend fun disableAppLock(currentSecret: CharArray): Boolean {
        val ok = verifyAndUnlock(currentSecret)
        if (!ok) return false
        mutex.withLock {
            store.edit { edit ->
                edit[Keys.LOCK_ENABLED] = false
                edit[Keys.LOCK_METHOD] = LockMethod.NONE.name
                edit[Keys.BIOMETRIC_ENABLED] = false
                edit.remove(Keys.PASSWORD_WRAPPED_DEK)
                edit.remove(Keys.PASSWORD_SALT)
            }
        }
        return true
    }

    suspend fun changePassword(
        currentSecret: CharArray,
        newMethod: LockMethod,
        newSecret: CharArray,
        newPinLength: Int,
    ): Boolean {
        if (!verifyAndUnlock(currentSecret)) return false
        setupPinOrPassword(newMethod, newSecret, newPinLength, regenerateRecovery = false)
        return true
    }

    suspend fun generateNewRecoverySecret(): String = mutex.withLock {
        val dek = obtainCurrentOrKeystoreDekLocked()
        wrapWithNewRecoveryLocked(dek)
    }

    suspend fun confirmRecoverySaved() = mutex.withLock {
        store.edit { edit ->
            edit[Keys.RECOVERY_CONFIRMED_AT] = System.currentTimeMillis()
        }
    }

    suspend fun recoverWithSecret(
        recoveryInput: String,
        newMethod: LockMethod,
        newSecret: CharArray,
        newPinLength: Int,
    ): Boolean {
        val normalized = RecoverySecretCodec.normalizeAndValidate(recoveryInput) ?: return false
        val unwrapped = mutex.withLock {
            val prefs = store.data.first()
            val wrappedB64 = prefs[Keys.RECOVERY_WRAPPED_DEK] ?: return@withLock false
            val saltB64 = prefs[Keys.RECOVERY_SALT] ?: return@withLock false
            val cfg = CryptoPrimitives.Argon2Config(
                iterations = prefs[Keys.RECOVERY_ITER] ?: kdfConfig.iterations,
                memoryKb = prefs[Keys.RECOVERY_MEM_KB] ?: kdfConfig.memoryKb,
                parallelism = prefs[Keys.RECOVERY_PAR] ?: kdfConfig.parallelism,
            )
            val recoveryChars = normalized.toCharArray()
            val kek = CryptoPrimitives.deriveKeyArgon2id(recoveryChars, Base64.getDecoder().decode(saltB64), cfg)
            try {
                val dek = CryptoPrimitives.decryptAesGcm(
                    keyBytes = kek,
                    ivAndCiphertext = Base64.getDecoder().decode(wrappedB64),
                    aad = aadRecoveryDek,
                )
                activeDek?.fill(0)
                activeDek = dek
                // Refresh keystore wrap on current device too
                val ksWrapped = keystoreWrapper.wrapDekBase64(dek)
                store.edit { it[Keys.KEYSTORE_WRAPPED_DEK] = ksWrapped }
                true
            } catch (_: Throwable) {
                false
            } finally {
                CryptoPrimitives.zeroize(kek)
                CryptoPrimitives.zeroize(recoveryChars)
            }
        }
        if (!unwrapped) return false
        setupPinOrPassword(newMethod, newSecret, newPinLength, regenerateRecovery = false)
        return true
    }

    suspend fun buildPortableRecoveryFileJson(protectionPassword: CharArray): String = mutex.withLock {
        val prefs = store.data.first()
        val wrapped = prefs[Keys.RECOVERY_WRAPPED_DEK]
            ?: error("Recovery key has not been generated yet")
        val salt = prefs[Keys.RECOVERY_SALT]
            ?: error("Recovery salt missing")
        val payload = RecoverySecretPayload(
            recoveryWrappedDekBase64 = wrapped,
            recoverySaltBase64 = salt,
            recoveryIterations = prefs[Keys.RECOVERY_ITER] ?: kdfConfig.iterations,
            recoveryMemoryKb = prefs[Keys.RECOVERY_MEM_KB] ?: kdfConfig.memoryKb,
            recoveryParallelism = prefs[Keys.RECOVERY_PAR] ?: kdfConfig.parallelism,
            recoverySecretHint = prefs[Keys.RECOVERY_HINT] ?: "",
        )
        RecoveryFileCodec.createRecoveryFileJson(payload, protectionPassword, kdfConfig)
    }

    suspend fun updateAppLockConfig(config: AppLockConfig) = mutex.withLock {
        store.edit { edit ->
            edit[Keys.BIOMETRIC_ENABLED] = config.biometricEnabled
            edit[Keys.DEVICE_CRED_FALLBACK] = config.deviceCredentialFallback
            edit[Keys.LOCK_TIMEOUT] = config.lockTimeout.name
            edit[Keys.LOCK_ON_SCREEN_OFF] = config.lockOnScreenOff
            edit[Keys.PROTECT_RECENTS] = config.protectRecentsAndScreenshots
            edit[Keys.HIDE_NOTIFICATIONS] = config.hideSensitiveNotifications
        }
    }

    suspend fun recordBackupCompleted(encrypted: Boolean) = mutex.withLock {
        store.edit { edit ->
            edit[Keys.LAST_BACKUP_AT] = System.currentTimeMillis()
            edit[Keys.LAST_BACKUP_ENCRYPTED] = encrypted
        }
    }

    fun encryptField(plaintext: String, aad: String? = null): String {
        val key = requireUnlockedDek()
        return CryptoPrimitives.encryptStringBase64(key, plaintext, aad)
    }

    fun decryptField(ciphertextBase64: String, aad: String? = null): String {
        val key = requireUnlockedDek()
        return CryptoPrimitives.decryptStringBase64(key, ciphertextBase64, aad)
    }

    fun encryptBytesToFile(plaintext: ByteArray, destFile: File): Long {
        val key = requireUnlockedDek()
        return ChunkedEncryptedFile.encryptBytes(key, plaintext, destFile)
    }

    fun encryptStreamToFile(input: InputStream, destFile: File): Long {
        val key = requireUnlockedDek()
        return ChunkedEncryptedFile.encryptStream(key, input, destFile)
    }

    fun decryptFileToBytes(encryptedFile: File): ByteArray {
        val key = requireUnlockedDek()
        return ChunkedEncryptedFile.decryptAllBytes(key, encryptedFile)
    }

    fun decryptFileToStream(encryptedFile: File, output: OutputStream) {
        val key = requireUnlockedDek()
        ChunkedEncryptedFile.decryptToStream(key, encryptedFile, output)
    }

    fun readEncryptedFileLength(encryptedFile: File): Long =
        ChunkedEncryptedFile.readPlaintextLength(encryptedFile)

    fun readEncryptedFileRange(
        encryptedFile: File,
        offset: Long,
        dest: ByteArray,
        destOffset: Int,
        length: Int,
    ): Int {
        val key = requireUnlockedDek()
        return ChunkedEncryptedFile.readRange(key, encryptedFile, offset, dest, destOffset, length)
    }

    fun requireUnlockedDekCopy(): ByteArray = requireUnlockedDek().copyOf()

    private fun requireUnlockedDek(): ByteArray {
        val dek = activeDek
        check(dek != null && dek.size == CryptoPrimitives.AES_KEY_BYTES) {
            "Vault is locked; unlock before accessing encrypted data"
        }
        return dek
    }

    private suspend fun obtainCurrentOrKeystoreDekLocked(): ByteArray {
        activeDek?.let { return it }
        val prefs = store.data.first()
        val wrapped = prefs[Keys.KEYSTORE_WRAPPED_DEK]
        if (!wrapped.isNullOrBlank()) {
            val unwrapped = keystoreWrapper.unwrapDekBase64(wrapped)
            activeDek = unwrapped
            return unwrapped
        }
        val fresh = CryptoPrimitives.generateAes256KeyBytes()
        store.edit {
            it[Keys.VAULT_INITIALIZED] = true
            it[Keys.KEYSTORE_WRAPPED_DEK] = keystoreWrapper.wrapDekBase64(fresh)
        }
        activeDek = fresh
        return fresh
    }

    private suspend fun wrapWithNewRecoveryLocked(dek: ByteArray): String {
        val recoverySecret = RecoverySecretCodec.generateRecoverySecret()
        val salt = CryptoPrimitives.randomBytes(16)
        val chars = recoverySecret.toCharArray()
        val kek = CryptoPrimitives.deriveKeyArgon2id(chars, salt, kdfConfig)
        return try {
            val wrapped = Base64.getEncoder().encodeToString(
                CryptoPrimitives.encryptAesGcm(kek, dek, aadRecoveryDek),
            )
            store.edit { edit ->
                edit[Keys.RECOVERY_WRAPPED_DEK] = wrapped
                edit[Keys.RECOVERY_SALT] = Base64.getEncoder().encodeToString(salt)
                edit[Keys.RECOVERY_ITER] = kdfConfig.iterations
                edit[Keys.RECOVERY_MEM_KB] = kdfConfig.memoryKb
                edit[Keys.RECOVERY_PAR] = kdfConfig.parallelism
                edit[Keys.RECOVERY_HINT] = recoverySecret.take(4) + "…-…" + recoverySecret.takeLast(4)
                edit.remove(Keys.RECOVERY_CONFIRMED_AT)
            }
            recoverySecret
        } finally {
            CryptoPrimitives.zeroize(kek)
            CryptoPrimitives.zeroize(chars)
        }
    }
}
