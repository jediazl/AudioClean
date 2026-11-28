package com.jesus.audioclean.player

import android.content.Context
import android.content.SharedPreferences
import android.media.audiofx.BassBoost
import android.media.audiofx.Equalizer
import android.media.audiofx.LoudnessEnhancer
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Gestor de efectos de audio del sistema (Loudness Enhancer, Bass Boost, Ecualizador).
 * Permite que la música se escuche más fuerte, clara y con graves potenciados.
 */
class AudioFxManager(context: Context) {

    private val prefs: SharedPreferences = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private var loudnessEnhancer: LoudnessEnhancer? = null
    private var bassBoost: BassBoost? = null
    private var equalizer: Equalizer? = null
    private var currentSessionId: Int = -1

    private val _fxState = MutableStateFlow(
        AudioFxState(
            loudnessBoostEnabled = prefs.getBoolean(KEY_LOUDNESS_ENABLED, true),
            loudnessGainMb = prefs.getInt(KEY_LOUDNESS_GAIN_MB, 350), // +3.5 dB boost por defecto
            bassBoostEnabled = prefs.getBoolean(KEY_BASS_ENABLED, true),
            bassBoostStrength = prefs.getInt(KEY_BASS_STRENGTH, 450), // 45% de potencia de graves
            preset = AudioPreset.fromName(prefs.getString(KEY_PRESET, AudioPreset.LOUD_AND_CLEAR.name) ?: AudioPreset.LOUD_AND_CLEAR.name)
        )
    )
    val fxState: StateFlow<AudioFxState> = _fxState.asStateFlow()

    fun attachAudioSession(sessionId: Int) {
        if (sessionId <= 0 || sessionId == currentSessionId) return
        release()
        currentSessionId = sessionId

        try {
            loudnessEnhancer = LoudnessEnhancer(sessionId).apply {
                enabled = _fxState.value.loudnessBoostEnabled
                setTargetGain(_fxState.value.loudnessGainMb)
            }
        } catch (_: Exception) { loudnessEnhancer = null }

        try {
            bassBoost = BassBoost(0, sessionId).apply {
                enabled = _fxState.value.bassBoostEnabled
                setStrength(_fxState.value.bassBoostStrength.toShort())
            }
        } catch (_: Exception) { bassBoost = null }

        try {
            equalizer = Equalizer(0, sessionId).apply {
                enabled = true
                applyPreset(_fxState.value.preset)
            }
        } catch (_: Exception) { equalizer = null }
    }

    fun setLoudnessEnabled(enabled: Boolean) {
        _fxState.value = _fxState.value.copy(loudnessBoostEnabled = enabled)
        prefs.edit().putBoolean(KEY_LOUDNESS_ENABLED, enabled).apply()
        try {
            loudnessEnhancer?.enabled = enabled
        } catch (_: Exception) {}
    }

    fun setLoudnessGain(gainMb: Int) {
        val clampedGain = gainMb.coerceIn(0, 800) // Máximo +8 dB boost
        _fxState.value = _fxState.value.copy(loudnessGainMb = clampedGain)
        prefs.edit().putInt(KEY_LOUDNESS_GAIN_MB, clampedGain).apply()
        try {
            loudnessEnhancer?.setTargetGain(clampedGain)
        } catch (_: Exception) {}
    }

    fun setBassBoostEnabled(enabled: Boolean) {
        _fxState.value = _fxState.value.copy(bassBoostEnabled = enabled)
        prefs.edit().putBoolean(KEY_BASS_ENABLED, enabled).apply()
        try {
            bassBoost?.enabled = enabled
        } catch (_: Exception) {}
    }

    fun setBassBoostStrength(strength: Int) {
        val clampedStrength = strength.coerceIn(0, 1000)
        _fxState.value = _fxState.value.copy(bassBoostStrength = clampedStrength)
        prefs.edit().putInt(KEY_BASS_STRENGTH, clampedStrength).apply()
        try {
            bassBoost?.setStrength(clampedStrength.toShort())
        } catch (_: Exception) {}
    }

    fun setPreset(preset: AudioPreset) {
        _fxState.value = _fxState.value.copy(preset = preset)
        prefs.edit().putString(KEY_PRESET, preset.name).apply()

        // Aplicar ajustes automáticos según el preset
        when (preset) {
            AudioPreset.LOUD_AND_CLEAR -> {
                setLoudnessGain(400) // +4.0 dB
                setBassBoostStrength(400)
            }
            AudioPreset.MAX_POWER -> {
                setLoudnessGain(650) // +6.5 dB (Máxima potencia)
                setBassBoostStrength(700)
            }
            AudioPreset.BASS_BOOST -> {
                setLoudnessGain(350)
                setBassBoostStrength(850)
            }
            AudioPreset.VOCAL_CLARITY -> {
                setLoudnessGain(300)
                setBassBoostStrength(200)
            }
            AudioPreset.BALANCED -> {
                setLoudnessGain(250)
                setBassBoostStrength(300)
            }
        }

        try {
            equalizer?.applyPreset(preset)
        } catch (_: Exception) {}
    }

    private fun Equalizer.applyPreset(preset: AudioPreset) {
        try {
            val numBands = numberOfBands
            val minEqLevel = bandLevelRange[0]
            val maxEqLevel = bandLevelRange[1]

            val targetLevels = when (preset) {
                AudioPreset.LOUD_AND_CLEAR -> intArrayOf(300, 200, 100, 250, 400)
                AudioPreset.MAX_POWER -> intArrayOf(500, 400, 200, 450, 600)
                AudioPreset.BASS_BOOST -> intArrayOf(700, 500, 200, 100, 100)
                AudioPreset.VOCAL_CLARITY -> intArrayOf(-100, 100, 500, 400, 200)
                AudioPreset.BALANCED -> intArrayOf(0, 0, 0, 0, 0)
            }

            for (i in 0 until minOf(numBands.toInt(), targetLevels.size)) {
                val level = targetLevels[i].coerceIn(minEqLevel.toInt(), maxEqLevel.toInt())
                setBandLevel(i.toShort(), level.toShort())
            }
        } catch (_: Exception) {}
    }

    fun release() {
        try {
            loudnessEnhancer?.release()
        } catch (_: Exception) {}
        try {
            bassBoost?.release()
        } catch (_: Exception) {}
        try {
            equalizer?.release()
        } catch (_: Exception) {}

        loudnessEnhancer = null
        bassBoost = null
        equalizer = null
        currentSessionId = -1
    }

    companion object {
        private const val PREFS_NAME = "audio_fx_settings"
        private const val KEY_LOUDNESS_ENABLED = "loudness_enabled"
        private const val KEY_LOUDNESS_GAIN_MB = "loudness_gain_mb"
        private const val KEY_BASS_ENABLED = "bass_enabled"
        private const val KEY_BASS_STRENGTH = "bass_strength"
        private const val KEY_PRESET = "audio_preset"
    }
}

data class AudioFxState(
    val loudnessBoostEnabled: Boolean = true,
    val loudnessGainMb: Int = 350,
    val bassBoostEnabled: Boolean = true,
    val bassBoostStrength: Int = 450,
    val preset: AudioPreset = AudioPreset.LOUD_AND_CLEAR
) {
    val loudnessGainDb: Float get() = loudnessGainMb / 100f
}

enum class AudioPreset(val displayName: String, val description: String) {
    LOUD_AND_CLEAR("Fuerte y Claro", "Aumenta la potencia y nitidez equilibrada"),
    MAX_POWER("Máxima Potencia", "Sonido al máximo volumen y presencia sin distorsión"),
    BASS_BOOST("Bajos Potentes", "Graves profundos y contundentes para altavoces y auriculares"),
    VOCAL_CLARITY("Voz / Nitidez", "Resalta las voces e instrumentos agudos con claridad"),
    BALANCED("Plano / Estándar", "Sonido natural sin modificaciones adicionales");

    companion object {
        fun fromName(name: String): AudioPreset = try {
            valueOf(name)
        } catch (_: Exception) { LOUD_AND_CLEAR }
    }
}
