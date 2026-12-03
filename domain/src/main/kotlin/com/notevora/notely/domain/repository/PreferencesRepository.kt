package com.notevora.notely.domain.repository

import com.notevora.notely.domain.model.AppSettings
import com.notevora.notely.domain.model.ThemeConfig
import kotlinx.coroutines.flow.Flow

interface PreferencesRepository {
    fun observeThemeConfig(): Flow<ThemeConfig>
    suspend fun updateThemeConfig(transform: (ThemeConfig) -> ThemeConfig)

    fun observeAppSettings(): Flow<AppSettings>
    suspend fun updateAppSettings(transform: (AppSettings) -> AppSettings)
}
