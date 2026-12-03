package com.notevora.notely

import android.os.Bundle
import android.view.WindowManager
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.material3.windowsizeclass.ExperimentalMaterial3WindowSizeClassApi
import androidx.compose.material3.windowsizeclass.WindowWidthSizeClass
import androidx.compose.material3.windowsizeclass.calculateWindowSizeClass
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.fragment.app.FragmentActivity
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.notevora.notely.core.ui.theme.NotevoraTheme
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
