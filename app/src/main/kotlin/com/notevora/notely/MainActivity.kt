package com.notevora.notely

import android.os.Bundle
import android.view.WindowManager
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.windowsizeclass.ExperimentalMaterial3WindowSizeClassApi
import androidx.compose.material3.windowsizeclass.WindowWidthSizeClass
import androidx.compose.material3.windowsizeclass.calculateWindowSizeClass
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.fragment.app.FragmentActivity
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.notevora.notely.core.ui.theme.NotevoraTheme
import com.notevora.notely.domain.model.ThemeMode
import com.notevora.notely.feature.security.AppLockGateScreen
import com.notevora.notely.feature.security.InitialRecoverySecretDialog
import com.notevora.notely.feature.security.SecurityViewModel
import com.notevora.notely.feature.settings.SettingsViewModel
import com.notevora.notely.navigation.NotelyNavHost
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint
class MainActivity : FragmentActivity() {

    @OptIn(ExperimentalMaterial3WindowSizeClassApi::class)
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        setContent {
            val windowSizeClass = calculateWindowSizeClass(this)
            val isTabletExpanded = windowSizeClass.widthSizeClass != WindowWidthSizeClass.Compact

            val settingsViewModel: SettingsViewModel = hiltViewModel()
            val securityViewModel: SecurityViewModel = hiltViewModel()

            val settingsState by settingsViewModel.uiState.collectAsStateWithLifecycle()
            val securityState by securityViewModel.uiState.collectAsStateWithLifecycle()

            val systemDark = isSystemInDarkTheme()
            val isDark = when (settingsState.themeConfig.themeMode) {
                ThemeMode.SYSTEM -> systemDark
                ThemeMode.LIGHT -> false
                ThemeMode.DARK, ThemeMode.AMOLED_BLACK -> true
            }

            LaunchedEffect(isDark) {
                enableEdgeToEdge(
                    statusBarStyle = if (isDark) {
                        SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
                    } else {
                        SystemBarStyle.light(android.graphics.Color.TRANSPARENT, android.graphics.Color.TRANSPARENT)
                    },
                    navigationBarStyle = if (isDark) {
                        SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
                    } else {
                        SystemBarStyle.light(android.graphics.Color.TRANSPARENT, android.graphics.Color.TRANSPARENT)
                    },
                )
            }

            // Dynamically enforce FLAG_SECURE to prevent recent-apps & screenshot exposure
            LaunchedEffect(securityState.lockConfig.protectRecentsAndScreenshots) {
                if (securityState.lockConfig.protectRecentsAndScreenshots) {
                    window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
                } else {
                    window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
                }
            }

            NotevoraTheme(themeConfig = settingsState.themeConfig) {
                if (securityState.isLocked) {
                    AppLockGateScreen(viewModel = securityViewModel)
                } else {
                    NotelyNavHost(
                        isTabletExpanded = isTabletExpanded,
                        securityViewModel = securityViewModel,
                        settingsViewModel = settingsViewModel,
                    )
                    securityState.initialRecoverySecret?.let { secret ->
                        InitialRecoverySecretDialog(
                            secret = secret,
                            onConfirmedSaved = securityViewModel::confirmInitialRecoverySaved,
                        )
                    }
                }
            }
        }
    }
}
