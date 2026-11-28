package com.jesus.audioclean.player

import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor
import org.junit.Assert.assertTrue
import org.junit.Test
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.abs

class TrackLoudnessNormalizerTest {
    @Test
    fun raisesQuietDecodedAudioWithoutClipping() {
        val normalizer = TrackLoudnessNormalizer()
        normalizer.configure(AudioProcessor.AudioFormat(44_100, 2, C.ENCODING_PCM_16BIT))
        val input = pcm16Buffer(ShortArray(1024) { 3_000 })

        normalizer.queueInput(input)
        val output = normalizer.getOutput()
        val samples = output.asShortBuffer()
        var maxSample = 0
        var totalAbs = 0L
        while (samples.hasRemaining()) {
            val value = samples.get().toInt()
            maxSample = maxOf(maxSample, abs(value))
            totalAbs += abs(value)
        }

        assertTrue("quiet samples should be made louder", totalAbs / 1024 > 3_000)
        assertTrue("output should remain within PCM16 range", maxSample <= Short.MAX_VALUE)
    }

    @Test
    fun silenceStaysSilent() {
        val normalizer = TrackLoudnessNormalizer()
        normalizer.configure(AudioProcessor.AudioFormat(44_100, 2, C.ENCODING_PCM_16BIT))

        normalizer.queueInput(pcm16Buffer(ShortArray(128)))
        val output = normalizer.getOutput().asShortBuffer()

        while (output.hasRemaining()) assertTrue(output.get().toInt() == 0)

        normalizer.queueInput(pcm16Buffer(ShortArray(128) { 3_000 }))
        val afterSilence = normalizer.getOutput().asShortBuffer()
        assertTrue("silence should not lock the song gain", afterSilence.get(0) > 3_000)
    }

    @Test
    fun gainStaysConstantAcrossQuietAndLoudPartsOfOneTrack() {
        val normalizer = TrackLoudnessNormalizer()
        normalizer.configure(AudioProcessor.AudioFormat(44_100, 2, C.ENCODING_PCM_16BIT))

        normalizer.queueInput(pcm16Buffer(ShortArray(1024) { 3_000 }))
        val firstPart = normalizer.getOutput().asShortBuffer().get(0).toInt()
        normalizer.queueInput(pcm16Buffer(ShortArray(1024) { 5_000 }))
        val secondPart = normalizer.getOutput().asShortBuffer().get(0).toInt()

        val firstGain = firstPart / 3_000f
        val secondGain = secondPart / 5_000f
        assertTrue("the fixed gain should not change inside a track", kotlin.math.abs(firstGain - secondGain) < 0.01f)
    }

    @Test
    fun suddenLoudTrackAfterQuietOneStaysBelowPeakCeiling() {
        val normalizer = TrackLoudnessNormalizer()
        normalizer.configure(AudioProcessor.AudioFormat(44_100, 2, C.ENCODING_PCM_16BIT))
        normalizer.queueInput(pcm16Buffer(ShortArray(256) { 2_000 }))
        normalizer.getOutput()

        normalizer.resetTrackGain()
        normalizer.queueInput(pcm16Buffer(ShortArray(256) { Short.MAX_VALUE }))
        val output = normalizer.getOutput().asShortBuffer()
        var maxSample = 0
        while (output.hasRemaining()) maxSample = maxOf(maxSample, kotlin.math.abs(output.get().toInt()))

        assertTrue("limiter should cap sudden peaks", maxSample <= (0.95f * Short.MAX_VALUE).toInt())
    }

    private fun pcm16Buffer(samples: ShortArray): ByteBuffer =
        ByteBuffer.allocateDirect(samples.size * Short.SIZE_BYTES)
            .order(ByteOrder.nativeOrder())
            .apply { asShortBuffer().put(samples) }
}
