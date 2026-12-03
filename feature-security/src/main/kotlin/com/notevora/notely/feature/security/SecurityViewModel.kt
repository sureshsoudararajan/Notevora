package com.notevora.notely.feature.security

import android.content.Context
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.notevora.notely.core.common.AppResult
import com.notevora.notely.core.security.biometric.BiometricAuthHelper
import com.notevora.notely.domain.model.AppLockConfig
import com.notevora.notely.domain.model.LockMethod
import com.notevora.notely.domain.model.LockTimeout
import com.notevora.notely.domain.model.SecurityStatus
import com.notevora.notely.domain.repository.SecurityAndBackupRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

data class SecurityUiState(
    val lockConfig: AppLockConfig = AppLockConfig(),
    val status: SecurityStatus = SecurityStatus(),
    val isLocked: Boolean = false,
    val biometricHardwareAvailable: Boolean = false,
    val initialRecoverySecret: String? = null,
    val pendingLockRecoverySecret: String? = null,
    val authError: String? = null,
    val statusMessage: String? = null,
)

@HiltViewModel
class SecurityViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    private val securityRepo: SecurityAndBackupRepository,
) : ViewModel() {

    private val _initialRecovery = MutableStateFlow<String?>(null)
    private val _pendingLockRecovery = MutableStateFlow<String?>(null)
    private val _authError = MutableStateFlow<String?>(null)
    private val _statusMessage = MutableStateFlow<String?>(null)

    val uiState: StateFlow<SecurityUiState> = combine(
        securityRepo.observeAppLockConfig(),
        securityRepo.observeSecurityStatus(),
        securityRepo.observeIsLocked(),
        _initialRecovery,
        _pendingLockRecovery,
        _authError,
        _statusMessage,
    ) { arr ->
        val cfg = arr[0] as AppLockConfig
        SecurityUiState(
            lockConfig = cfg,
            status = arr[1] as SecurityStatus,
            isLocked = arr[2] as Boolean,
            biometricHardwareAvailable = BiometricAuthHelper.canAuthenticate(context, cfg.deviceCredentialFallback),
            initialRecoverySecret = arr[3] as String?,
            pendingLockRecoverySecret = arr[4] as String?,
            authError = arr[5] as String?,
            statusMessage = arr[6] as String?,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), SecurityUiState())

    init {
        viewModelScope.launch {
            val res = securityRepo.ensureVaultInitialized()
            if (res is AppResult.Success && res.data != null) {
                _initialRecovery.value = res.data
            }
        }
    }

    fun confirmInitialRecoverySaved() = viewModelScope.launch {
        securityRepo.confirmRecoverySecretSaved()
        _initialRecovery.value = null
    }

    fun confirmLockRecoverySaved() = viewModelScope.launch {
        securityRepo.confirmRecoverySecretSaved()
        _pendingLockRecovery.value = null
        _statusMessage.value = "Recovery secret confirmed"
    }

    fun unlockWithSecret(secret: String) = viewModelScope.launch {
        val chars = secret.toCharArray()
        val res = securityRepo.verifyPinOrPassword(chars)
        chars.fill('\u0000')
        when (res) {
            is AppResult.Success -> {
                if (res.data) _authError.value = null
                else _authError.value = "Incorrect PIN or password"
            }
            is AppResult.Error -> _authError.value = res.error.message
        }
    }

    fun triggerBiometricUnlock(activity: FragmentActivity) {
        val cfg = uiState.value.lockConfig
        BiometricAuthHelper.showPrompt(
            activity = activity,
            allowDeviceCredential = cfg.deviceCredentialFallback,
            onSuccess = {
                viewModelScope.launch {
                    securityRepo.unlockWithBiometricSuccess()
                    _authError.value = null
                }
            },
            onError = { err -> _authError.value = err },
        )
    }

    fun recoverWithSecret(recoveryInput: String, newSecret: String, usePassword: Boolean) = viewModelScope.launch {
        val chars = newSecret.toCharArray()
        val res = securityRepo.recoverWithSecret(
            recoverySecret = recoveryInput,
            newMethod = if (usePassword) LockMethod.PASSWORD else LockMethod.PIN,
            newSecret = chars,
            newPinLength = newSecret.length,
        )
        chars.fill('\u0000')
        when (res) {
            is AppResult.Success -> {
                _authError.value = null
                _statusMessage.value = "Vault recovered and unlocked"
            }
            is AppResult.Error -> _authError.value = res.error.message
        }
    }

    fun enablePinOrPassword(method: LockMethod, secret: String, pinLength: Int) = viewModelScope.launch {
        val chars = secret.toCharArray()
        val res = securityRepo.setupPinOrPassword(method, chars, pinLength)
        chars.fill('\u0000')
        when (res) {
            is AppResult.Success -> {
                _pendingLockRecovery.value = res.data
                _statusMessage.value = "App lock enabled (${method.name}). Save your new recovery key."
            }
            is AppResult.Error -> _statusMessage.value = res.error.message
        }
    }

    fun changePassword(current: String, method: LockMethod, newSecret: String, pinLength: Int) = viewModelScope.launch {
        val curChars = current.toCharArray()
        val newChars = newSecret.toCharArray()
        val res = securityRepo.changePassword(curChars, method, newChars, pinLength)
        curChars.fill('\u0000')
        newChars.fill('\u0000')
        _statusMessage.value = when (res) {
            is AppResult.Success -> "Credentials updated without re-encrypting media"
            is AppResult.Error -> res.error.message
        }
    }

    fun disableAppLock(currentSecret: String) = viewModelScope.launch {
        val chars = currentSecret.toCharArray()
        val res = securityRepo.disableAppLock(chars)
        chars.fill('\u0000')
        _statusMessage.value = when (res) {
            is AppResult.Success -> if (res.data) "App lock disabled (vault remains encrypted at rest)" else "Incorrect current PIN/password"
            is AppResult.Error -> res.error.message
        }
    }

    fun updateLockConfig(transform: (AppLockConfig) -> AppLockConfig) = viewModelScope.launch {
        securityRepo.updateAppLockConfig(transform(uiState.value.lockConfig))
    }

    fun lockNow() = viewModelScope.launch {
        securityRepo.lockNow()
    }

    fun clearMessages() {
        _authError.value = null
        _statusMessage.value = null
    }
}
