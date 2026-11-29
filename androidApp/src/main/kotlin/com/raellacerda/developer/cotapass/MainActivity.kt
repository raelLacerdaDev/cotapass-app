package com.raellacerda.developer.cotapass

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.core.view.WindowCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.cotapass.feature.settings.ui.SettingsViewModels
import com.raellacerda.developer.cotapass.trips.NightSkyTheme
import com.raellacerda.developer.cotapass.trips.TripsNavigation
import com.raellacerda.developer.cotapass.trips.isNightSkyDark

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        setContent {
            val settings = viewModel { SettingsViewModels.settings() }
            val state by settings.state.collectAsStateWithLifecycle()
            val darkMode = isNightSkyDark(state.preferences.theme)
            SideEffect {
                WindowCompat.getInsetsController(window, window.decorView).apply {
                    isAppearanceLightStatusBars = !darkMode
                    isAppearanceLightNavigationBars = !darkMode
                }
            }
            NightSkyTheme(darkMode) {
                TripsNavigation(settings)
            }
        }
    }
}
