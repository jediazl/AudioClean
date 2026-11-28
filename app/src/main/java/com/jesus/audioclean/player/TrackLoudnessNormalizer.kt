package com.jesus.audioclean.player

import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.common.util.UnstableApi
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.abs
import kotlin.math.sign
import kotlin.math.sqrt
import kotlin.math.tanh

/**
 * Normalizador de volumen inteligente y potente para audio en tiempo real.
 *
 * - Aumenta el volumen de canciones silenciosas a un nivel comercial claro y potente (Target RMS ~0.22).
 * - Limitador analógico suave (Soft Clipper / Limiter via tanh) que elimina distorsiones y chasquidos.
 * - Ajuste dinámico inteligente para prevenir sobrecargas cuando hay cambios bruscos de intensidad en la pista.
 */
@UnstableApi
class TrackLoudnessNormalizer : AudioProcessor {
    private var inputFormat = AudioProcessor.AudioFormat.NOT_SET
    private var outputBuffer: ByteBuffer = AudioProcessor.EMPTY_BUFFER
    private var reusableOutputBuffer: ByteBuffer = AudioProcessor.EMPTY_BUFFER
    private var inputEnded = false

    @Volatile
    private var gain = 1f
    @Volatile
    private var trackGainReady = false

    override fun configure(inputAudioFormat: AudioProcessor.AudioFormat): AudioProcessor.AudioFormat {
        inputFormat = if (inputAudioFormat.encoding == C.ENCODING_PCM_16BIT) {
            inputAudioFormat
        } else {
            AudioProcessor.AudioFormat.NOT_SET
        }
        return inputFormat
    }

    override fun isActive(): Boolean = inputFormat != AudioProcessor.AudioFormat.NOT_SET

    override fun queueInput(inputBuffer: ByteBuffer) {
        if (!inputBuffer.hasRemaining()) return

        val byteCount = inputBuffer.remaining() and -2
        if (byteCount == 0) {
            inputBuffer.position(inputBuffer.limit())
            return
        }

        val inputView = inputBuffer.duplicate()
            .order(ByteOrder.nativeOrder())
            .asShortBuffer()
        val sampleCount = byteCount / Short.SIZE_BYTES

        // Determinar o ajustar el gain inicial de la pista
        if (!trackGainReady) {
            var sumSquares = 0.0
            var peak = 0.0
            for (i in 0 until sampleCount) {
                val sample = inputView.get(i).toDouble() / Short.MAX_VALUE
                val magnitude = abs(sample)
                sumSquares += sample * sample
                if (magnitude > peak) peak = magnitude
            }

            val rms = sqrt(sumSquares / sampleCount)
            if (rms >= SILENCE_FLOOR) {
                val targetGain = (TARGET_RMS / rms).toFloat().coerceIn(MIN_GAIN, MAX_GAIN)
                gain = if (peak > 0.0) minOf(targetGain, (PEAK_CEILING / peak).toFloat()) else targetGain
                trackGainReady = true
            }
        } else {
            // Protección contra picos imprevistos que puedan causar distorsión si la canción se vuelve muy fuerte después del intro
            var currentPeak = 0.0
            for (i in 0 until sampleCount) {
                val magnitude = abs(inputView.get(i).toDouble() / Short.MAX_VALUE)
                if (magnitude > currentPeak) currentPeak = magnitude
            }
            if (currentPeak * gain > PEAK_CEILING) {
                gain = (PEAK_CEILING / currentPeak).toFloat().coerceIn(MIN_GAIN, MAX_GAIN)
            }
        }

        val trackGain = gain

        val outputStorage = when {
            outputBuffer.capacity() >= byteCount -> outputBuffer
            reusableOutputBuffer.capacity() >= byteCount -> reusableOutputBuffer
            else -> ByteBuffer.allocateDirect(byteCount).order(ByteOrder.nativeOrder())
        }
        reusableOutputBuffer = AudioProcessor.EMPTY_BUFFER
        outputBuffer = outputStorage
        outputBuffer.clear()
        outputBuffer.order(ByteOrder.nativeOrder())
        outputBuffer.limit(byteCount)
        val outputView = outputBuffer.asShortBuffer()

        val peakCeilingSample = (PEAK_CEILING * Short.MAX_VALUE)
        val softThreshold = peakCeilingSample * 0.82
        val peakCeilingInt = peakCeilingSample.toInt()

        // Procesar muestras con Limitador Suave (Soft Clipping)
        for (i in 0 until sampleCount) {
            val rawScaled = inputView.get(i).toDouble() * trackGain
            val absScaled = abs(rawScaled)

            val finalSample = if (absScaled <= softThreshold) {
                rawScaled
            } else {
                val s = sign(rawScaled)
                val over = (absScaled - softThreshold) / (peakCeilingSample - softThreshold)
                val compressed = softThreshold + (peakCeilingSample - softThreshold) * tanh(over)
                s * compressed
            }

            outputView.put(i, finalSample.toInt().coerceIn(-peakCeilingInt, peakCeilingInt).toShort())
        }

        outputBuffer.position(byteCount)
        inputBuffer.position(inputBuffer.position() + byteCount)
    }

    override fun queueEndOfStream() {
        inputEnded = true
    }

    override fun getOutput(): ByteBuffer {
        val output = outputBuffer
        outputBuffer = AudioProcessor.EMPTY_BUFFER
        output.flip()
        if (output.capacity() > 0) reusableOutputBuffer = output
        return output
    }

    override fun isEnded(): Boolean = inputEnded && !outputBuffer.hasRemaining()

    override fun flush() {
        if (outputBuffer.capacity() > 0) reusableOutputBuffer = outputBuffer
        outputBuffer = AudioProcessor.EMPTY_BUFFER
        inputEnded = false
    }

    override fun reset() {
        outputBuffer = AudioProcessor.EMPTY_BUFFER
        reusableOutputBuffer = AudioProcessor.EMPTY_BUFFER
        inputEnded = false
        gain = 1f
        trackGainReady = false
        inputFormat = AudioProcessor.AudioFormat.NOT_SET
    }

    /** Reinicia la ganancia estimada para procesar la siguiente canción limpiamente. */
    fun resetTrackGain() {
        gain = 1f
        trackGainReady = false
    }

    private companion object {
        const val TARGET_RMS = 0.22
        const val PEAK_CEILING = 0.96
        const val SILENCE_FLOOR = 0.001
        const val MIN_GAIN = 0.35f
        const val MAX_GAIN = 6.0f
    }
}
