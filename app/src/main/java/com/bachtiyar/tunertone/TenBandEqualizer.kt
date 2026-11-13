package com.bachtiyar.tunertone

import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.common.audio.BaseAudioProcessor
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin

val ADVANCED_EQ_FREQUENCIES = listOf(31, 62, 125, 250, 500, 1000, 2000, 4000, 8000, 16000)

data class AdvancedEqSettings(val enabled: Boolean, val gainsMb: List<Int>) {
    init {
        require(gainsMb.size == ADVANCED_EQ_FREQUENCIES.size)
        require(gainsMb.all { it in -1200..1200 })
    }
}

internal data class BiquadCoefficients(
    val b0: Double, val b1: Double, val b2: Double, val a1: Double, val a2: Double
)

internal fun peakFilter(sampleRate: Int, frequency: Int, gainDb: Double): BiquadCoefficients {
    val a = 10.0.pow(gainDb / 40.0)
    val omega = 2.0 * PI * frequency / sampleRate
    val alpha = sin(omega) / (2.0 * 1.4)
    val a0 = 1.0 + alpha / a
    return BiquadCoefficients(
        (1.0 + alpha * a) / a0,
        (-2.0 * cos(omega)) / a0,
        (1.0 - alpha * a) / a0,
        (-2.0 * cos(omega)) / a0,
        (1.0 - alpha / a) / a0
    )
}

class TenBandEqualizer : BaseAudioProcessor() {
    @Volatile
    private var settings = AdvancedEqSettings(false, List(10) { 0 })
    private var appliedSettings: AdvancedEqSettings? = null
    private var coefficients = emptyList<BiquadCoefficients>()
    private var z1 = Array(0) { DoubleArray(0) }
    private var z2 = Array(0) { DoubleArray(0) }
    private var headroom = 1.0

    fun update(settings: AdvancedEqSettings) {
        this.settings = settings
    }

    override fun onConfigure(inputAudioFormat: AudioProcessor.AudioFormat): AudioProcessor.AudioFormat {
        if (inputAudioFormat.encoding != C.ENCODING_PCM_16BIT) {
            return AudioProcessor.AudioFormat.NOT_SET
        }
        return inputAudioFormat
    }

    override fun onFlush() {
        appliedSettings = null
        z1 = Array(inputAudioFormat.channelCount.coerceAtLeast(0)) { DoubleArray(10) }
        z2 = Array(inputAudioFormat.channelCount.coerceAtLeast(0)) { DoubleArray(10) }
    }

    override fun queueInput(inputBuffer: ByteBuffer) {
        val bytes = inputBuffer.remaining()
        if (bytes == 0) return
        require(bytes % inputAudioFormat.bytesPerFrame == 0) { "Incomplete PCM frame" }

        val current = settings
        val isSelfBuffer = (inputBuffer === output)

        val inputToRead: ByteBuffer = if (isSelfBuffer) {
            val temp = ByteBuffer.allocate(bytes).order(ByteOrder.nativeOrder())
            temp.put(inputBuffer)
            temp.flip()
            temp
        } else {
            inputBuffer
        }

        val destination = replaceOutputBuffer(bytes)
        if (!current.enabled) {
            destination.put(inputToRead)
            destination.flip()
            return
        }

        if (current != appliedSettings) {
            coefficients = ADVANCED_EQ_FREQUENCIES.mapIndexed { index, frequency ->
                if (frequency * 2 >= inputAudioFormat.sampleRate) {
                    BiquadCoefficients(1.0, 0.0, 0.0, 0.0, 0.0)
                } else {
                    peakFilter(inputAudioFormat.sampleRate, frequency, current.gainsMb[index] / 100.0)
                }
            }
            headroom = 10.0.pow(-current.gainsMb.maxOrNull()!!.coerceAtLeast(0) / 2000.0)
            for (channel in z1.indices) {
                z1[channel].fill(0.0)
                z2[channel].fill(0.0)
            }
            appliedSettings = current
        }

        inputToRead.order(ByteOrder.nativeOrder())
        val channels = inputAudioFormat.channelCount
        var sampleIndex = 0
        while (inputToRead.remaining() >= 2) {
            val channel = sampleIndex++ % channels
            var sample = inputToRead.short.toDouble() * headroom
            for (band in coefficients.indices) {
                val c = coefficients[band]
                val result = c.b0 * sample + z1[channel][band]
                z1[channel][band] = c.b1 * sample - c.a1 * result + z2[channel][band]
                z2[channel][band] = c.b2 * sample - c.a2 * result
                sample = result
            }
            destination.putShort(sample.coerceIn(-32768.0, 32767.0).toInt().toShort())
        }
        destination.flip()
    }
}
