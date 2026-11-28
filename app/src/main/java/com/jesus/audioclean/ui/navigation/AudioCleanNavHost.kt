package com.jesus.audioclean.ui.navigation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.jesus.audioclean.AudioCleanApplication
import com.jesus.audioclean.ui.songs.SongsScreen
import com.jesus.audioclean.ui.songs.SongsViewModel
import com.jesus.audioclean.ui.splash.SplashScreen
import com.jesus.audioclean.ui.splash.SplashViewModel
import com.jesus.audioclean.player.PlayerViewModel

object Routes {
    const val SPLASH = "splash"
    const val SONGS = "songs"
}

@Composable
fun AudioCleanNavHost(
    navController: NavHostController = rememberNavController(),
    application: AudioCleanApplication,
    playerViewModel: PlayerViewModel
) {
    val songsViewModel = remember { SongsViewModel(application) }
    val splashViewModel = remember { SplashViewModel(application) }

    NavHost(
        navController = navController,
        startDestination = Routes.SPLASH
    ) {
        composable(Routes.SPLASH) {
            SplashScreen(
                viewModel = splashViewModel,
                onNavigateToMain = {
                    navController.navigate(Routes.SONGS) {
                        popUpTo(Routes.SPLASH) { inclusive = true }
                    }
                }
            )
        }
        composable(Routes.SONGS) {
            SongsScreen(
                songsViewModel = songsViewModel,
                playerViewModel = playerViewModel
            )
        }
    }
}
