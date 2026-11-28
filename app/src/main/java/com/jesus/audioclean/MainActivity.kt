package com.jesus.audioclean

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import androidx.core.view.WindowCompat
import com.jesus.audioclean.player.PlayerViewModel
import com.jesus.audioclean.ui.navigation.AudioCleanNavHost
import com.jesus.audioclean.ui.theme.AudioCleanTheme

class MainActivity : ComponentActivity() {

    private val playerViewModel: PlayerViewModel by viewModels {
        PlayerViewModel.Factory(application as AudioCleanApplication)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        WindowCompat.getInsetsController(window, window.decorView).apply {
            isAppearanceLightStatusBars = false
            isAppearanceLightNavigationBars = false
        }
        setContent {
            AudioCleanTheme(darkTheme = true, dynamicColor = false) {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    AudioCleanNavHost(
                        application = application as AudioCleanApplication,
                        playerViewModel = playerViewModel
                    )
                }
            }
        }
    }

    override fun onStart() {
        super.onStart()
        playerViewModel.bindService(this)
    }

    override fun onStop() {
        super.onStop()
        playerViewModel.unbindService(this)
    }
}
