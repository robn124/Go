package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.firebase.configureAppCheck
import com.example.ui.StudioScreen
import com.example.ui.TtsViewModel
import com.example.ui.components.WelcomeScreen
import com.example.ui.theme.SawtTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Configure App Check with launch intent before rendering UI or creating ViewModels
        configureAppCheck(this, intent)

        enableEdgeToEdge()
        setContent {
            SawtTheme {
                val viewModel: TtsViewModel = viewModel()
                val prefs by viewModel.userPreferences.collectAsStateWithLifecycle()

                Crossfade(
                    targetState = prefs.hasStarted,
                    animationSpec = tween(durationMillis = 280),
                    label = "screen_transition",
                ) { hasStarted ->
                    if (hasStarted) {
                        StudioScreen(viewModel = viewModel)
                    } else {
                        WelcomeScreen(onStart = viewModel::completeWelcome)
                    }
                }
            }
        }
    }
}
