package com.notevora.notely.feature.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.notevora.notely.core.common.AppResult
import com.notevora.notely.core.common.Formatters
import com.notevora.notely.core.speech.WhisperNativeBridge
import com.notevora.notely.domain.model.AppSettings
import com.notevora.notely.domain.model.ModelDownloadStatus
import com.notevora.notely.domain.model.SecurityStatus
import com.notevora.notely.domain.model.SpeechLanguageModel
import com.notevora.notely.domain.model.StorageBreakdown
import com.notevora.notely.domain.model.ThemeConfig
import com.notevora.notely.domain.repository.PreferencesRepository
import com.notevora.notely.domain.repository.ProductivityRepository
import com.notevora.notely.domain.repository.SecurityAndBackupRepository
import com.notevora.notely.domain.repository.VoiceAndSpeechRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

data class EngineDiagnostics(
    val cipher: String = "AES-256-GCM (128-bit tag)",
    val kdf: String = "Argon2id (32 MiB, 3 iter)",
    val keyProtection: String = "Android Keystore",
    val whisperNativeLoaded: Boolean = false,
    val downloadedModelCount: Int = 0,
    val mlKitOcrMode: String = "On-device bundled Latin recognizer",
)

data class SettingsUiState(
    val themeConfig: ThemeConfig = ThemeConfig(),
    val appSettings: AppSettings = AppSettings(),
    val storageBreakdown: StorageBreakdown = StorageBreakdown(),
    val languageModels: List<SpeechLanguageModel> = emptyList(),
    val securityStatus: SecurityStatus = SecurityStatus(),
    val diagnostics: EngineDiagnostics = EngineDiagnostics(),
    val statusMessage: String? = null,
)

@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val preferencesRepo: PreferencesRepository,
    private val productivityRepo: ProductivityRepository,
    private val voiceRepo: VoiceAndSpeechRepository,
    securityRepo: SecurityAndBackupRepository,
) : ViewModel() {

    private val _storage = MutableStateFlow(StorageBreakdown())
    private val _statusMsg = MutableStateFlow<String?>(null)

    val uiState: StateFlow<SettingsUiState> = combine(
        preferencesRepo.observeThemeConfig(),
        preferencesRepo.observeAppSettings(),
        _storage,
        voiceRepo.observeLanguageModels(),
        securityRepo.observeSecurityStatus(),
        _statusMsg,
    ) { arr ->
        @Suppress("UNCHECKED_CAST")
        val theme = arr[0] as ThemeConfig
        val settings = arr[1] as AppSettings
        val storage = arr[2] as StorageBreakdown
        @Suppress("UNCHECKED_CAST")
        val models = arr[3] as List<SpeechLanguageModel>
        val sec = arr[4] as SecurityStatus
        val msg = arr[5] as String?

        SettingsUiState(
            themeConfig = theme,
            appSettings = settings,
            storageBreakdown = storage,
            languageModels = models,
            securityStatus = sec,
            diagnostics = EngineDiagnostics(
                cipher = sec.encryptionAlgorithm,
                kdf = sec.kdfAlgorithm,
                keyProtection = sec.keyProtectionStatus,
                whisperNativeLoaded = WhisperNativeBridge.isNativeLoaded,
                downloadedModelCount = models.count { it.status == ModelDownloadStatus.DOWNLOADED },
            ),
            statusMessage = msg,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), SettingsUiState())

    init {
        refreshStorage()
    }

    fun refreshStorage() = viewModelScope.launch {
        _storage.value = productivityRepo.getStorageBreakdown()
    }

    fun clearSafeCache() = viewModelScope.launch {
        val res = productivityRepo.clearSafeCache()
        refreshStorage()
        _statusMsg.value = when (res) {
            is AppResult.Success -> "Cleared ${Formatters.formatBytes(res.data)} of temporary cache"
            is AppResult.Error -> res.error.message
        }
    }

    fun deleteUnusedSpeechModel(code: String) = viewModelScope.launch {
        voiceRepo.deleteLanguageModel(code)
        refreshStorage()
        _statusMsg.value = "Removed speech model"
    }

    fun applyThemeConfig(config: ThemeConfig) = viewModelScope.launch {
        preferencesRepo.updateThemeConfig { config }
        _statusMsg.value = "Theme applied"
    }

    fun updateAppSettings(transform: (AppSettings) -> AppSettings) = viewModelScope.launch {
        preferencesRepo.updateAppSettings(transform)
    }

    fun resetPreferences() = viewModelScope.launch {
        preferencesRepo.updateThemeConfig { ThemeConfig() }
        preferencesRepo.updateAppSettings { AppSettings() }
        _statusMsg.value = "Theme and app preferences restored to defaults"
    }

    fun clearStatusMessage() {
        _statusMsg.value = null
    }
}
