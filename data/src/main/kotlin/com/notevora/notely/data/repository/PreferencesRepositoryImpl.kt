package com.notevora.notely.data.repository

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.notevora.notely.domain.model.AppSettings
import com.notevora.notely.domain.model.NoteSortOrder
import com.notevora.notely.domain.model.ThemeColorPreset
import com.notevora.notely.domain.model.ThemeConfig
import com.notevora.notely.domain.model.ThemeMode
import com.notevora.notely.domain.repository.PreferencesRepository
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

private val Context.appPreferencesDataStore: DataStore<Preferences> by preferencesDataStore(name = "notely_app_preferences")

@Singleton
class PreferencesRepositoryImpl @Inject constructor(
    @ApplicationContext context: Context,
) : PreferencesRepository {

    private val store = context.appPreferencesDataStore

    private object Keys {
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val USE_DYNAMIC_COLOR = booleanPreferencesKey("use_dynamic_color")
        val COLOR_PRESET = stringPreferencesKey("color_preset")
        val CUSTOM_ACCENT_ARGB = longPreferencesKey("custom_accent_argb")

        val AUTO_TRANSCRIBE = booleanPreferencesKey("auto_transcribe")
        val DEFAULT_SPEECH_LANG = stringPreferencesKey("default_speech_lang")
        val PREFER_OFFLINE_TRANSCRIPTION = booleanPreferencesKey("prefer_offline_transcription")
        val ALLOW_ONLINE_CONSENT = booleanPreferencesKey("allow_online_consent")
        val DEFAULT_PLAYBACK_SPEED = floatPreferencesKey("default_playback_speed")
        val DEFAULT_SORT_ORDER = stringPreferencesKey("default_sort_order")
        val CONFIRM_BEFORE_DELETE = booleanPreferencesKey("confirm_before_delete")
        val SHOW_PRODUCTIVITY_OVERVIEW = booleanPreferencesKey("show_productivity_overview")
        val AUTO_SAVE = booleanPreferencesKey("auto_save")
    }

    override fun observeThemeConfig(): Flow<ThemeConfig> = store.data.map { prefs ->
        ThemeConfig(
            themeMode = prefs[Keys.THEME_MODE]?.let { runCatching { ThemeMode.valueOf(it) }.getOrNull() } ?: ThemeMode.SYSTEM,
            useDynamicColor = prefs[Keys.USE_DYNAMIC_COLOR] ?: false,
            colorPreset = prefs[Keys.COLOR_PRESET]?.let { runCatching { ThemeColorPreset.valueOf(it) }.getOrNull() } ?: ThemeColorPreset.BLUE,
            customAccentArgb = prefs[Keys.CUSTOM_ACCENT_ARGB] ?: ThemeColorPreset.BLUE.seedColorArgb,
        )
    }

    override suspend fun updateThemeConfig(transform: (ThemeConfig) -> ThemeConfig) {
        store.edit { prefs ->
            val current = ThemeConfig(
                themeMode = prefs[Keys.THEME_MODE]?.let { runCatching { ThemeMode.valueOf(it) }.getOrNull() } ?: ThemeMode.SYSTEM,
                useDynamicColor = prefs[Keys.USE_DYNAMIC_COLOR] ?: false,
                colorPreset = prefs[Keys.COLOR_PRESET]?.let { runCatching { ThemeColorPreset.valueOf(it) }.getOrNull() } ?: ThemeColorPreset.BLUE,
                customAccentArgb = prefs[Keys.CUSTOM_ACCENT_ARGB] ?: ThemeColorPreset.BLUE.seedColorArgb,
            )
            val updated = transform(current)
            prefs[Keys.THEME_MODE] = updated.themeMode.name
            prefs[Keys.USE_DYNAMIC_COLOR] = updated.useDynamicColor
            prefs[Keys.COLOR_PRESET] = updated.colorPreset.name
            prefs[Keys.CUSTOM_ACCENT_ARGB] = updated.customAccentArgb
        }
    }

    override fun observeAppSettings(): Flow<AppSettings> = store.data.map { prefs ->
        AppSettings(
            autoTranscribeAfterRecording = prefs[Keys.AUTO_TRANSCRIBE] ?: true,
            defaultSpeechLanguageCode = prefs[Keys.DEFAULT_SPEECH_LANG] ?: "en",
            preferOfflineTranscription = prefs[Keys.PREFER_OFFLINE_TRANSCRIPTION] ?: true,
            allowOnlineSpeechConsent = prefs[Keys.ALLOW_ONLINE_CONSENT] ?: false,
            defaultPlaybackSpeed = prefs[Keys.DEFAULT_PLAYBACK_SPEED] ?: 1.0f,
            defaultSortOrder = prefs[Keys.DEFAULT_SORT_ORDER]?.let { runCatching { NoteSortOrder.valueOf(it) }.getOrNull() } ?: NoteSortOrder.UPDATED_DESC,
            confirmBeforeDelete = prefs[Keys.CONFIRM_BEFORE_DELETE] ?: true,
            showProductivityOverviewOnHome = prefs[Keys.SHOW_PRODUCTIVITY_OVERVIEW] ?: true,
            autoSaveEnabled = prefs[Keys.AUTO_SAVE] ?: true,
        )
    }

    override suspend fun updateAppSettings(transform: (AppSettings) -> AppSettings) {
        store.edit { prefs ->
            val current = AppSettings(
                autoTranscribeAfterRecording = prefs[Keys.AUTO_TRANSCRIBE] ?: true,
                defaultSpeechLanguageCode = prefs[Keys.DEFAULT_SPEECH_LANG] ?: "en",
                preferOfflineTranscription = prefs[Keys.PREFER_OFFLINE_TRANSCRIPTION] ?: true,
                allowOnlineSpeechConsent = prefs[Keys.ALLOW_ONLINE_CONSENT] ?: false,
                defaultPlaybackSpeed = prefs[Keys.DEFAULT_PLAYBACK_SPEED] ?: 1.0f,
                defaultSortOrder = prefs[Keys.DEFAULT_SORT_ORDER]?.let { runCatching { NoteSortOrder.valueOf(it) }.getOrNull() } ?: NoteSortOrder.UPDATED_DESC,
                confirmBeforeDelete = prefs[Keys.CONFIRM_BEFORE_DELETE] ?: true,
                showProductivityOverviewOnHome = prefs[Keys.SHOW_PRODUCTIVITY_OVERVIEW] ?: true,
                autoSaveEnabled = prefs[Keys.AUTO_SAVE] ?: true,
            )
            val updated = transform(current)
            prefs[Keys.AUTO_TRANSCRIBE] = updated.autoTranscribeAfterRecording
            prefs[Keys.DEFAULT_SPEECH_LANG] = updated.defaultSpeechLanguageCode
            prefs[Keys.PREFER_OFFLINE_TRANSCRIPTION] = updated.preferOfflineTranscription
            prefs[Keys.ALLOW_ONLINE_CONSENT] = updated.allowOnlineSpeechConsent
            prefs[Keys.DEFAULT_PLAYBACK_SPEED] = updated.defaultPlaybackSpeed
            prefs[Keys.DEFAULT_SORT_ORDER] = updated.defaultSortOrder.name
            prefs[Keys.CONFIRM_BEFORE_DELETE] = updated.confirmBeforeDelete
            prefs[Keys.SHOW_PRODUCTIVITY_OVERVIEW] = updated.showProductivityOverviewOnHome
            prefs[Keys.AUTO_SAVE] = updated.autoSaveEnabled
        }
    }
}
