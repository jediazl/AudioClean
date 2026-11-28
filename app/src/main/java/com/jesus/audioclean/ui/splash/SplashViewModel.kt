package com.jesus.audioclean.ui.splash

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.jesus.audioclean.AudioCleanApplication
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/**
 * ViewModel para la pantalla de splash.
 * Controla la duración y transición a la pantalla principal.
 */
class SplashViewModel(
    private val application: AudioCleanApplication
) : ViewModel() {

    private val _uiState = MutableStateFlow(SplashUiState())
    val uiState: StateFlow<SplashUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            delay(SPLASH_DURATION_MS)
            _uiState.value = SplashUiState(navigateToMain = true)
        }
    }

    fun onNavigationHandled() {
        _uiState.value = SplashUiState(navigateToMain = false)
    }

    companion object {
        private const val SPLASH_DURATION_MS = 2500L
    }
}

data class SplashUiState(
    val navigateToMain: Boolean = false
)
