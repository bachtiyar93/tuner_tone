@file:OptIn(androidx.media3.common.util.UnstableApi::class)

package com.bachtiyar.tunertone

import android.content.Context
import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.common.audio.BaseAudioProcessor
import org.json.JSONObject
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.log10
import kotlin.math.pow
import kotlin.math.sqrt

enum class ResamplingMode { AUTO, OFF, MANUAL }

data class ResamplingSettings(
    val mode: ResamplingMode = ResamplingMode.AUTO,
    val targetSampleRateHz: Int? = null
)

data class LoudnessSettings(
    val enabled: Boolean = false,
    val targetDb: Float = -18f,
    val maxGainDb: Float = 8f
)

data class ResamplingRuntimeStatus(
    val mode: ResamplingMode,
    val requestedRateHz: Int?,
    val appliedRateHz: Int?,
    val error: String?
)

data class LoudnessRuntimeStatus(
    val enabled: Boolean,
    val analyzed: Boolean,
    val failed: Boolean,
    val currentGainDb: Float,
    val analyzedTracks: Int,
    val message: String?
)

@androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)
class AppResampler(
    private val onRuntimeStatus: (ResamplingRuntimeStatus) -> Unit
) : BaseAudioProcessor() {
    @Volatile
    private var settings = ResamplingSettings()
    private var configuredOutputRate = 0
    private var lastError: String? = null

    fun updateSettings(settings: ResamplingSettings) {
        this.settings = settings
        configuredOutputRate = 0
        lastError = null
    }

    override fun onConfigure(inputAudioFormat: AudioProcessor.AudioFormat): AudioProcessor.AudioFormat {
        if (inputAudioFormat.encoding != C.ENCODING_PCM_16BIT) {
            configuredOutputRate = inputAudioFormat.sampleRate
            lastError = if (settings.mode == ResamplingMode.MANUAL) {
                "Resampling hanya mendukung PCM 16-bit."
            } else {
                null
            }
            onRuntimeStatus(
                ResamplingRuntimeStatus(
                    mode = settings.mode,
                    requestedRateHz = settings.targetSampleRateHz,
                    appliedRateHz = configuredOutputRate,
                    error = lastError
                )
            )
            return AudioProcessor.AudioFormat.NOT_SET
        }
        val desiredRate = when (settings.mode) {
            ResamplingMode.AUTO, ResamplingMode.OFF -> inputAudioFormat.sampleRate
            ResamplingMode.MANUAL -> settings.targetSampleRateHz ?: inputAudioFormat.sampleRate
        }
        val validatedRate = desiredRate.coerceIn(8_000, 192_000)
        configuredOutputRate = validatedRate
        lastError = if (settings.mode == ResamplingMode.MANUAL && settings.targetSampleRateHz == null) {
            "Sample rate manual belum dipilih."
        } else {
            null
        }
        onRuntimeStatus(
            ResamplingRuntimeStatus(
                mode = settings.mode,
                requestedRateHz = settings.targetSampleRateHz,
                appliedRateHz = configuredOutputRate,
                error = lastError
            )
        )
        return if (validatedRate == inputAudioFormat.sampleRate) {
            inputAudioFormat
        } else {
            AudioProcessor.AudioFormat(validatedRate, inputAudioFormat.channelCount, C.ENCODING_PCM_16BIT)
        }
    }

    override fun queueInput(inputBuffer: ByteBuffer) {
        val bytes = inputBuffer.remaining()
        if (bytes == 0) return
        if (outputAudioFormat == inputAudioFormat || inputAudioFormat.encoding != C.ENCODING_PCM_16BIT) {
            val destination = replaceOutputBuffer(bytes)
            destination.put(inputBuffer)
            destination.flip()
            return
        }
        inputBuffer.order(ByteOrder.nativeOrder())
        val channels = inputAudioFormat.channelCount.coerceAtLeast(1)
        val inputFrames = bytes / inputAudioFormat.bytesPerFrame
        if (inputFrames <= 1) {
            val destination = replaceOutputBuffer(bytes)
            destination.put(inputBuffer)
            destination.flip()
            return
        }
        val outputFrames = ((inputFrames.toLong() * outputAudioFormat.sampleRate)
            / inputAudioFormat.sampleRate).toInt().coerceAtLeast(1)
        val inputSamples = ShortArray(inputFrames * channels)
        for (i in inputSamples.indices) {
            inputSamples[i] = inputBuffer.short
        }

        val destination = replaceOutputBuffer(outputFrames * channels * 2)
        destination.order(ByteOrder.nativeOrder())
        for (frame in 0 until outputFrames) {
            val sourceFrame = if (outputFrames == 1) {
                0.0
            } else {
                frame.toDouble() * (inputFrames - 1).toDouble() / (outputFrames - 1).toDouble()
            }
            val first = floor(sourceFrame).toInt().coerceIn(0, inputFrames - 1)
            val second = (first + 1).coerceAtMost(inputFrames - 1)
            val fraction = (sourceFrame - first).toFloat()
            for (channel in 0 until channels) {
                val a = inputSamples[first * channels + channel].toInt()
                val b = inputSamples[second * channels + channel].toInt()
                val mixed = a + ((b - a) * fraction)
                destination.putShort(mixed.toInt().coerceIn(-32768, 32767).toShort())
            }
        }
        destination.flip()
    }
}

private data class LoudnessProfile(
    val rmsDb: Float,
    val gainDb: Float
)

@androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)
class LoudnessNormalizer(
    context: Context,
    private val onRuntimeStatus: (LoudnessRuntimeStatus) -> Unit
) : BaseAudioProcessor() {
    private val prefs = context.applicationContext
        .getSharedPreferences("loudness_profiles", Context.MODE_PRIVATE)
    @Volatile
    private var settings = LoudnessSettings()
    @Volatile
    private var trackId: String? = null
    private var profiles = readProfiles()
    private var analyzed = false
    private var failed = false
    private var targetGainDb = 0f
    private var currentGainDb = 0f
    private var sumSquares = 0.0
    private var sampleCount = 0L
    private var lastReportedGain = Float.NaN

    fun updateSettings(settings: LoudnessSettings) {
        this.settings = settings
        if (settings.enabled.not()) {
            targetGainDb = 0f
        } else if (analyzed) {
            targetGainDb = targetGainDb.coerceIn(-12f, settings.maxGainDb)
        }
        publishStatus(null)
    }

    fun setTrack(mediaId: String?) {
        trackId = mediaId
        analyzed = false
        failed = false
        sumSquares = 0.0
        sampleCount = 0L
        val profile = mediaId?.let(profiles::get)
        targetGainDb = if (profile != null) {
            analyzed = true
            profile.gainDb.coerceIn(-12f, settings.maxGainDb)
        } else {
            0f
        }
        currentGainDb = targetGainDb
        publishStatus(if (profile == null) "Lagu belum dianalisis loudness." else null)
    }

    override fun onConfigure(inputAudioFormat: AudioProcessor.AudioFormat): AudioProcessor.AudioFormat {
        return if (inputAudioFormat.encoding == C.ENCODING_PCM_16BIT) {
            inputAudioFormat
        } else {
            publishStatus("Normalisasi loudness hanya aktif di PCM 16-bit.")
            AudioProcessor.AudioFormat.NOT_SET
        }
    }

    override fun queueInput(inputBuffer: ByteBuffer) {
        val bytes = inputBuffer.remaining()
        if (bytes == 0) return
        val destination = replaceOutputBuffer(bytes)
        inputBuffer.order(ByteOrder.nativeOrder())
        destination.order(ByteOrder.nativeOrder())
        while (inputBuffer.remaining() >= 2) {
            val input = inputBuffer.short.toInt()
            collectAnalysis(input)
            val desiredGainDb = if (settings.enabled) targetGainDb else 0f
            currentGainDb += (desiredGainDb - currentGainDb) * 0.0025f
            val gain = 10.0.pow(currentGainDb / 20.0).toFloat()
            val output = (input * gain).toInt().coerceIn(-32768, 32767)
            destination.putShort(output.toShort())
        }
        destination.flip()
        if (abs(currentGainDb - lastReportedGain) >= 0.2f) {
            lastReportedGain = currentGainDb
            publishStatus(null)
        }
    }

    private fun collectAnalysis(sample: Int) {
        if (trackId == null || analyzed || failed) return
        val normalized = sample / 32768.0
        sumSquares += normalized * normalized
        sampleCount++
        val minSamples = (inputAudioFormat.sampleRate.coerceAtLeast(8_000) * inputAudioFormat.channelCount * 6L)
        if (sampleCount < minSamples) return
        val rms = sqrt(sumSquares / sampleCount.coerceAtLeast(1))
        if (rms <= 1e-9 || rms.isNaN() || rms.isInfinite()) {
            failed = true
            publishStatus("Analisis loudness gagal untuk lagu ini.")
            return
        }
        val rmsDb = (20.0 * log10(rms)).toFloat()
        val computedGain = (settings.targetDb - rmsDb).coerceIn(-12f, settings.maxGainDb)
        analyzed = true
        targetGainDb = computedGain
        val key = trackId ?: return
        profiles = profiles + (key to LoudnessProfile(rmsDb = rmsDb, gainDb = computedGain))
        persistProfiles(profiles)
        publishStatus("Loudness dianalisis dan disimpan.")
    }

    private fun publishStatus(message: String?) {
        onRuntimeStatus(
            LoudnessRuntimeStatus(
                enabled = settings.enabled,
                analyzed = analyzed,
                failed = failed,
                currentGainDb = currentGainDb,
                analyzedTracks = profiles.size,
                message = message
            )
        )
    }

    private fun readProfiles(): Map<String, LoudnessProfile> {
        val saved = prefs.getString("profiles", null).orEmpty()
        if (saved.isBlank()) return emptyMap()
        return runCatching {
            val root = JSONObject(saved)
            root.keys().asSequence().associateWith { key ->
                val item = root.getJSONObject(key)
                LoudnessProfile(
                    rmsDb = item.optDouble("rmsDb", -18.0).toFloat(),
                    gainDb = item.optDouble("gainDb", 0.0).toFloat()
                )
            }
        }.getOrElse { emptyMap() }
    }

    private fun persistProfiles(values: Map<String, LoudnessProfile>) {
        val root = JSONObject()
        values.forEach { (key, value) ->
            root.put(
                key,
                JSONObject().apply {
                    put("rmsDb", value.rmsDb.toDouble())
                    put("gainDb", value.gainDb.toDouble())
                }
            )
        }
        prefs.edit().putString("profiles", root.toString()).apply()
    }
}

@androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)
class PcmSpectrumProcessor(
    private val onPcmData: (spectrum: List<Float>, waveform: List<Float>) -> Unit
) : BaseAudioProcessor() {

    private var sampleRate = 44100
    private var channels = 2
    private var coeffs = DoubleArray(32)
    private var lastProcessTimeMs = 0L

    override fun onConfigure(inputAudioFormat: AudioProcessor.AudioFormat): AudioProcessor.AudioFormat {
        if (inputAudioFormat.encoding != C.ENCODING_PCM_16BIT) {
            return AudioProcessor.AudioFormat.NOT_SET
        }
        sampleRate = inputAudioFormat.sampleRate.coerceAtLeast(8000)
        channels = inputAudioFormat.channelCount.coerceAtLeast(1)
        recomputeCoeffs()
        return inputAudioFormat
    }

    private fun recomputeCoeffs() {
        val minFreq = 35.0
        val maxFreq = 16000.0
        coeffs = DoubleArray(32) { i ->
            val freq = minFreq * (maxFreq / minFreq).pow(i / 31.0)
            val omega = 2.0 * PI * freq / sampleRate
            2.0 * cos(omega)
        }
    }

    override fun queueInput(inputBuffer: ByteBuffer) {
        val bytes = inputBuffer.remaining()
        if (bytes == 0) return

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
        val initialPosition = inputToRead.position()
        destination.put(inputToRead)
        destination.flip()

        val now = android.os.SystemClock.uptimeMillis()
        if (now - lastProcessTimeMs < 12L) return
        lastProcessTimeMs = now

        inputToRead.position(initialPosition)
        inputToRead.order(ByteOrder.nativeOrder())

        val totalSamples = bytes / 2
        if (totalSamples < 64) return

        val pcmSamples = DoubleArray(totalSamples / channels)
        val waveformPoints = FloatArray(64)
        val waveStep = (pcmSamples.size / 64).coerceAtLeast(1)

        var sampleCount = 0
        while (inputToRead.remaining() >= 2 * channels && sampleCount < pcmSamples.size) {
            var monoSample = 0.0
            for (ch in 0 until channels) {
                monoSample += inputToRead.short.toDouble() / 32768.0
            }
            monoSample /= channels
            pcmSamples[sampleCount] = monoSample
            sampleCount++
        }

        if (sampleCount == 0) return

        for (i in 0 until 64) {
            val idx = (i * waveStep).coerceIn(0, sampleCount - 1)
            waveformPoints[i] = pcmSamples[idx].toFloat().coerceIn(-1f, 1f)
        }

        val spectrumBars = FloatArray(32)
        val numSamples = sampleCount.coerceAtMost(256)

        for (b in 0 until 32) {
            var q0 = 0.0
            var q1 = 0.0
            var q2 = 0.0
            val coeff = coeffs[b]
            for (n in 0 until numSamples) {
                val s = pcmSamples[n]
                q0 = coeff * q1 - q2 + s
                q2 = q1
                q1 = q0
            }
            val mag = sqrt((q1 * q1 + q2 * q2 - q1 * q2 * coeff).coerceAtLeast(0.0)) / (numSamples / 2.0)
            val normalized = (sqrt(mag * 3.5) * 1.25).toFloat().coerceIn(0f, 1f)
            spectrumBars[b] = normalized
        }

        onPcmData(spectrumBars.toList(), waveformPoints.toList())
    }
}
