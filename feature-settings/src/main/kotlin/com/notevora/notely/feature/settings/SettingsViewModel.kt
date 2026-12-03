package com.notevora.notely.feature.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.notevora.notely.core.common.AppResult
import com.notevora.notely.core.common.Formatters
import com.notevora.notely.domain.model.AppSettings
import com.notevora.notely.domain.model.SpeechLanguageModel
import com.notevora.notely.domain.model.StorageBreakdown
import com.notevora.notely.domain.model.ThemeConfig
import com.notevora.notely.domain.repository.PreferencesRepository
import com.notevora.notely.domain.repository.ProductivityRepository
import com.notevora.notely.domain.repository.VoiceAndSpeechRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

data class SettingsUiState(
    val themeConfig: ThemeConfig = ThemeConfig(),
    val appSettings: AppSettings = AppSettings(),
    val storageBreakdown: StorageBreakdown = StorageBreakdown(),
    val languageModels: List<SpeechLanguageModel> = emptyList(),
    val statusMessage: String? = null,
)

@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val preferencesRepo: PreferencesRepository,
    private val productivityRepo: ProductivityRepository,
    private val voiceRepo: VoiceAndSpeechRepository,
) : ViewModel() {

    private val _storage = MutableStateFlow(StorageBreakdown())
    private val _statusMsg = MutableStateFlow<String?>(null)

    val uiState: StateFlow<SettingsUiState> = combine(
        preferencesRepo.observeThemeConfig(),
        preferencesRepo.observeAppSettings(),
        _storage,
        voiceRepo.observeLanguageModels(),
        _statusMsg,
    ) { theme, settings, storage, models, msg ->
        SettingsUiState(
            themeConfig = theme,
            appSettings = settings,
            storageBreakdown = storage,
            languageModels = models,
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
            is AppResult.Success -> "Cleared ${Formatters.formatBytes(res.data)} of temporary cache (notes & recordings untouched)"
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

    fun clearStatusMessage() {
        _statusMsg.value = null
    }
}
