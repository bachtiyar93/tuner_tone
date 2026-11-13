package com.bachtiyar.tunertone

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.log10
import kotlin.math.sin

class TenBandEqualizerTest {
    private fun responseDb(c: BiquadCoefficients, sampleRate: Int, frequency: Int): Double {
        val w = 2.0 * PI * frequency / sampleRate
        val numerator = hypot(c.b0 + c.b1 * cos(w) + c.b2 * cos(2 * w), -c.b1 * sin(w) - c.b2 * sin(2 * w))
        val denominator = hypot(1.0 + c.a1 * cos(w) + c.a2 * cos(2 * w), -c.a1 * sin(w) - c.a2 * sin(2 * w))
        return 20.0 * log10(numerator / denominator)
    }

    @Test
    fun allTenBandsHaveRequestedCenterGain() {
        assertEquals(10, ADVANCED_EQ_FREQUENCIES.size)
        ADVANCED_EQ_FREQUENCIES.forEach { frequency ->
            assertEquals(6.0, responseDb(peakFilter(48000, frequency, 6.0), 48000, frequency), 0.0001)
            assertEquals(-9.0, responseDb(peakFilter(48000, frequency, -9.0), 48000, frequency), 0.0001)
        }
    }

    @Test
    fun flatFilterIsUnityAcrossSpectrum() {
        val filter = peakFilter(44100, 1000, 0.0)
        listOf(31, 1000, 16000).forEach {
            assertTrue(kotlin.math.abs(responseDb(filter, 44100, it)) < 0.0001)
        }
    }

    @Test(expected = IllegalArgumentException::class)
    fun rejectsInvalidNumberOfBands() {
        AdvancedEqSettings(true, listOf(0))
    }

    @Test
    fun bypassPreservesPcmBytes() {
        val processor = TenBandEqualizer()
        processor.configure(AudioProcessor.AudioFormat(48000, 2, C.ENCODING_PCM_16BIT))
        processor.flush()
        val input = ByteBuffer.allocateDirect(8).order(ByteOrder.nativeOrder())
        input.putShort(2500).putShort((-1500).toShort()).putShort(100).putShort(0).flip()
        processor.queueInput(input)
        val output = processor.output.order(ByteOrder.nativeOrder())
        assertEquals(2500, output.short.toInt())
        assertEquals(-1500, output.short.toInt())
        assertEquals(100, output.short.toInt())
        assertEquals(0, output.short.toInt())
    }

    @Test
    fun boostedBandAffectsLeftChannelWithoutLeakingToRight() {
        val processor = TenBandEqualizer()
        processor.configure(AudioProcessor.AudioFormat(48000, 2, C.ENCODING_PCM_16BIT))
        processor.flush()
        processor.update(AdvancedEqSettings(true, List(10) { if (it == 5) 600 else 0 }))
        val frames = 4800
        val input = ByteBuffer.allocateDirect(frames * 4).order(ByteOrder.nativeOrder())
        repeat(frames) { i ->
            input.putShort((1000.0 * sin(2 * PI * 1000 * i / 48000)).toInt().toShort())
            input.putShort(0)
        }
        input.flip()
        processor.queueInput(input)
        val output = processor.output.order(ByteOrder.nativeOrder())
        var maximum = 0
        repeat(frames) {
            maximum = maxOf(maximum, kotlin.math.abs(output.short.toInt()))
            assertEquals(0, output.short.toInt())
        }
        assertTrue("Boosted signal should remain audible after headroom", maximum > 900)
    }
}
