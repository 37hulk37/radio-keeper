package com.hulk.radio

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import com.hulk.radio.station.StationLinkActions
import com.hulk.radio.station.StationsScreen
import com.hulk.radio.station.StationsViewModel
import com.hulk.radio.ui.theme.AppleradioTheme

class MainActivity : ComponentActivity() {
    private val stationsViewModel: StationsViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val linkActions = StationLinkActions(this)

        setContent {
            AppleradioTheme {
                StationsScreen(
                    viewModel = stationsViewModel,
                    onOpen = linkActions::open,
                    onCopy = linkActions::copy
                )
            }
        }
    }
}
