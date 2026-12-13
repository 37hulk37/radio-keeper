package com.hulk.radio

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import com.hulk.radio.station.StationLinkActions
import com.hulk.radio.station.StationsScreen
import com.hulk.radio.station.StationsViewModel
import com.hulk.radio.ui.theme.AppleradioTheme

class MainActivity : ComponentActivity() {
    private val stationsViewModel: StationsViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        val splashScreen = installSplashScreen()
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val viewModel = stationsViewModel
        splashScreen.setKeepOnScreenCondition { viewModel.stations == null && !viewModel.loadFailed }
        val linkActions = StationLinkActions(this)

        setContent {
            AppleradioTheme {
                StationsScreen(
                    viewModel = viewModel,
                    onOpen = linkActions::open,
                    onCopy = linkActions::copy
                )
            }
        }
    }
}
