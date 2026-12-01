package com.bachtiyar.tunertone

import android.content.Context
import android.media.AudioDeviceCallback
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.media.audiofx.Equalizer
import android.media.audiofx.Visualizer
import android.os.Handler
import android.os.Looper
import androidx.media3.common.Player
import androidx.media3.common.C
import androidx.media3.common.Format
import androidx.media3.exoplayer.ExoPlayer
import org.json.JSONArray
import org.json.JSONObject
import kotlin.math.hypot
import kotlin.math.ln
import kotlin.math.max
import kotlin.math.min

data class AudioBandState(
    val index: Int,
    val centerFrequencyHz: Int,
    val levelMb: Int,
    val minLevelMb: Int,
    val maxLevelMb: Int
)

data class AudioEffectsState(
    val equalizerAvailable: Boolean = false,
    val equalizerEnabled: Boolean = false,
    val bands: List<AudioBandState> = emptyList(),
    val selectedPreset: String = "flat",
    val customPresetName: String = "",
    val customPresets: List<String> = emptyList(),
    val bluetoothAutoApply: Boolean = true,
    val outputRoute: String = "",
    val bluetoothDeviceKey: String? = null,
    val bluetoothConnected: Boolean = false,
    val sourceMimeType: String? = null,
    val sourceSampleRateHz: Int? = null,
    val resamplingMode: ResamplingMode = ResamplingMode.AUTO,
    val resamplingRequestedRateHz: Int? = null,
    val resamplingAppliedRateHz: Int? = null,
    val resamplingError: String? = null,
    val sourceChannelCount: Int? = null,
    val sourceBitDepth: Int? = null,
    val loudnessNormalizationEnabled: Boolean = false,
    val loudnessTrackAnalyzed: Boolean = false,
    val loudnessAnalysisFailed: Boolean = false,
    val loudnessCurrentGainDb: Float = 0f,
    val loudnessAnalyzedTrackCount: Int = 0,
    val loudnessStatusMessage: String? = null,
    val visualizerAvailable: Boolean = false,
    val spectrum: List<Float> = List(SPECTRUM_BAR_COUNT) { 0f },
    val waveform: List<Float> = emptyList(),
    val error: String? = null
) {
    companion object {
        const val SPECTRUM_BAR_COUNT = 32
    }
}

@androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)
class AudioEffectsController(
    context: Context,
    private val player: ExoPlayer,
    private val onResamplingSettingsChanged: (ResamplingSettings) -> Unit,
    private val onLoudnessSettingsChanged: (LoudnessSettings) -> Unit
) {
    private val appContext = context.applicationContext
    private val audioManager = appContext.getSystemService(AudioManager::class.java)
    private val preferences = appContext.getSharedPreferences(PREFERENCES_NAME, Context.MODE_PRIVATE)
    private val mainHandler = Handler(Looper.getMainLooper())
    private val listeners = mutableSetOf<(AudioEffectsState) -> Unit>()
    private var equalizer: Equalizer? = null
    private var visualizer: Visualizer? = null
    private var audioSessionId: Int = 0
    private var visualizerRequested = false
    private var lastWaveform: List<Float> = emptyList()
    private var released = false
    private var state = AudioEffectsState(
        bluetoothAutoApply = preferences.getBoolean(KEY_BT_AUTO_APPLY, true),
        resamplingMode = ResamplingMode.entries.firstOrNull {
            it.name == preferences.getString(KEY_RESAMPLING_MODE, ResamplingMode.AUTO.name)
        } ?: ResamplingMode.AUTO,
        resamplingRequestedRateHz = preferences.getInt(KEY_RESAMPLING_RATE, 0).takeIf { it > 0 },
        loudnessNormalizationEnabled = preferences.getBoolean(KEY_LOUDNESS_ENABLED, false)
    )

    private val playerListener = object : Player.Listener {
        @androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)
        override fun onAudioSessionIdChanged(audioSessionId: Int) {
            initializeEffects(audioSessionId)
        }
    }

    private val deviceCallback = object : AudioDeviceCallback() {
        override fun onAudioDevicesAdded(addedDevices: Array<out AudioDeviceInfo>) {
            updateOutputRoute()
        }

        override fun onAudioDevicesRemoved(removedDevices: Array<out AudioDeviceInfo>) {
            updateOutputRoute()
        }
    }

    init {
        player.addListener(playerListener)
        audioManager?.registerAudioDeviceCallback(deviceCallback, mainHandler)
        onResamplingSettingsChanged(
            ResamplingSettings(state.resamplingMode, state.resamplingRequestedRateHz)
        )
        onLoudnessSettingsChanged(
            LoudnessSettings(enabled = state.loudnessNormalizationEnabled)
        )
        updateOutputRoute()
        initializeEffects(player.audioSessionId)
    }

    fun state(): AudioEffectsState = state

    fun addListener(listener: (AudioEffectsState) -> Unit) {
        listeners += listener
        listener(state)
    }

    fun removeListener(listener: (AudioEffectsState) -> Unit) {
        listeners -= listener
    }

    fun setEqualizerEnabled(enabled: Boolean) {
        val effect = equalizer ?: return publishError(appContext.getString(R.string.eq_unavailable))
        try {
            effect.enabled = enabled
            state = state.copy(equalizerEnabled = effect.enabled, error = null)
            preferences.edit().putBoolean(KEY_EQ_ENABLED, effect.enabled).apply()
            publish()
        } catch (_: RuntimeException) {
            publishError(appContext.getString(R.string.eq_apply_error))
        }
    }

    fun setBandLevel(index: Int, levelMb: Int) {
        val effect = equalizer ?: return publishError(appContext.getString(R.string.eq_unavailable))
        val band = state.bands.getOrNull(index) ?: return
        val level = levelMb.coerceIn(band.minLevelMb, band.maxLevelMb)
        try {
            effect.setBandLevel(index.toShort(), level.toShort())
            val updated = state.bands.map {
                if (it.index == index) it.copy(levelMb = level) else it
            }
            state = state.copy(
                bands = updated,
                selectedPreset = CUSTOM_PRESET_ID,
                customPresetName = "",
                error = null
            )
            preferences.edit()
                .putString(KEY_EQ_BANDS, levelsToString(updated.map(AudioBandState::levelMb)))
                .putString(KEY_EQ_PRESET, CUSTOM_PRESET_ID)
                .remove(KEY_CUSTOM_PRESET_NAME)
                .apply()
            publish()
        } catch (_: RuntimeException) {
            publishError(appContext.getString(R.string.eq_apply_error))
        }
    }

    fun applyPreset(presetId: String, gainsDb: List<Float>, presetName: String = "") {
        val effect = equalizer ?: return publishError(appContext.getString(R.string.eq_unavailable))
        if (state.bands.isEmpty()) return
        try {
            val anchorsHz = listOf(60f, 230f, 910f, 3_600f, 14_000f)
            val updated = state.bands.map { band ->
                val frequency = band.centerFrequencyHz.toFloat()
                val gainDb = interpolateGain(frequency, anchorsHz, gainsDb)
                val level = (gainDb * 100f).toInt().coerceIn(band.minLevelMb, band.maxLevelMb)
                effect.setBandLevel(band.index.toShort(), level.toShort())
                band.copy(levelMb = level)
            }
            state = state.copy(
                bands = updated,
                selectedPreset = presetId,
                customPresetName = presetName,
                error = null
            )
            preferences.edit()
                .putString(KEY_EQ_BANDS, levelsToString(updated.map(AudioBandState::levelMb)))
                .putString(KEY_EQ_PRESET, presetId)
                .putString(KEY_CUSTOM_PRESET_NAME, presetName)
                .apply()
            publish()
        } catch (_: RuntimeException) {
            publishError(appContext.getString(R.string.eq_apply_error))
        }
    }

    fun saveCustomPreset(name: String) {
        if (state.bands.isEmpty()) return publishError(appContext.getString(R.string.eq_unavailable))
        val normalizedName = name.trim().take(MAX_PRESET_NAME_LENGTH)
        if (normalizedName.isBlank()) return publishError(appContext.getString(R.string.eq_preset_name_required))
        val levels = state.bands.map(AudioBandState::levelMb)
        val profiles = readCustomProfiles()
        profiles.put(normalizedName, JSONArray(levels))
        preferences.edit()
            .putString(KEY_CUSTOM_PROFILES, profiles.toString())
            .putString(KEY_EQ_BANDS, levelsToString(levels))
            .putString(KEY_EQ_PRESET, CUSTOM_PRESET_ID)
            .putString(KEY_CUSTOM_PRESET_NAME, normalizedName)
            .apply()
        state = state.copy(
            selectedPreset = CUSTOM_PRESET_ID,
            customPresetName = normalizedName,
            customPresets = profiles.keys().asSequence().toList().sortedBy(String::lowercase),
            error = null
        )
        publish()
    }

    fun applyCustomPreset(name: String) {
        val values = readCustomProfiles().optJSONArray(name)?.let { array ->
            (0 until array.length()).map(array::optInt)
        }.orEmpty()
        if (values.isEmpty()) return publishError(appContext.getString(R.string.eq_no_saved_preset))
        applyBandLevels(values, CUSTOM_PRESET_ID, name)
    }

    fun deleteCustomPreset(name: String) {
        val profiles = readCustomProfiles()
        profiles.remove(name)
        val editor = preferences.edit().putString(KEY_CUSTOM_PROFILES, profiles.toString())
        if (state.customPresetName == name) {
            editor.remove(KEY_CUSTOM_PRESET_NAME)
        }
        editor.apply()
        state = state.copy(
            customPresets = profiles.keys().asSequence().toList().sortedBy(String::lowercase),
            selectedPreset = if (state.customPresetName == name) CUSTOM_PRESET_ID else state.selectedPreset,
            customPresetName = if (state.customPresetName == name) "" else state.customPresetName,
            error = null
        )
        publish()
    }

    fun setBluetoothAutoApply(enabled: Boolean) {
        preferences.edit().putBoolean(KEY_BT_AUTO_APPLY, enabled).apply()
        state = state.copy(bluetoothAutoApply = enabled, error = null)
        if (enabled) applyBluetoothProfileForCurrentRoute()
        publish()
    }

    fun setResamplingMode(mode: ResamplingMode) {
        state = state.copy(resamplingMode = mode, error = null)
        preferences.edit().putString(KEY_RESAMPLING_MODE, mode.name).apply()
        onResamplingSettingsChanged(ResamplingSettings(mode, state.resamplingRequestedRateHz))
        publish()
    }

    fun setResamplingRate(rateHz: Int?) {
        val validRate = rateHz?.coerceIn(8_000, 192_000)
        state = state.copy(resamplingRequestedRateHz = validRate, error = null)
        preferences.edit().putInt(KEY_RESAMPLING_RATE, validRate ?: 0).apply()
        onResamplingSettingsChanged(ResamplingSettings(state.resamplingMode, validRate))
        publish()
    }

    fun setLoudnessNormalizationEnabled(enabled: Boolean) {
        state = state.copy(loudnessNormalizationEnabled = enabled, error = null)
        preferences.edit().putBoolean(KEY_LOUDNESS_ENABLED, enabled).apply()
        onLoudnessSettingsChanged(LoudnessSettings(enabled = enabled))
        publish()
    }

    fun updateResamplingRuntime(status: ResamplingRuntimeStatus) {
        state = state.copy(
            resamplingMode = status.mode,
            resamplingRequestedRateHz = status.requestedRateHz,
            resamplingAppliedRateHz = status.appliedRateHz,
            resamplingError = status.error
        )
        publish()
    }

    fun updateLoudnessRuntime(status: LoudnessRuntimeStatus) {
        state = state.copy(
            loudnessNormalizationEnabled = status.enabled,
            loudnessTrackAnalyzed = status.analyzed,
            loudnessAnalysisFailed = status.failed,
            loudnessCurrentGainDb = status.currentGainDb,
            loudnessAnalyzedTrackCount = status.analyzedTracks,
            loudnessStatusMessage = status.message
        )
        publish()
    }

    fun saveBluetoothProfile() {
        val deviceKey = state.bluetoothDeviceKey
            ?: return publishError(appContext.getString(R.string.bluetooth_device_unknown))
        if (state.bands.isEmpty()) return publishError(appContext.getString(R.string.eq_unavailable))
        val profiles = readBluetoothProfiles()
        profiles.put(deviceKey, JSONObject().apply {
            put("preset", state.selectedPreset)
            put("name", state.customPresetName)
            put("levels", JSONArray(state.bands.map(AudioBandState::levelMb)))
        })
        preferences.edit().putString(KEY_BT_PROFILES, profiles.toString()).apply()
        state = state.copy(error = null)
        publish()
    }

    fun deleteBluetoothProfile() {
        val deviceKey = state.bluetoothDeviceKey
            ?: return publishError(appContext.getString(R.string.bluetooth_device_unknown))
        val profiles = readBluetoothProfiles()
        profiles.remove(deviceKey)
        preferences.edit().putString(KEY_BT_PROFILES, profiles.toString()).apply()
        state = state.copy(error = null)
        publish()
    }

    fun updatePcmData(spectrum: List<Float>, waveform: List<Float>) {
        if (!visualizerRequested || released) return
        mainHandler.post {
            if (released) return@post
            state = state.copy(
                visualizerAvailable = true,
                spectrum = spectrum,
                waveform = waveform
            )
            listeners.toList().forEach { it(state) }
        }
    }

    fun refreshOutputRoute() {
        updateOutputRoute()
    }

    @androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)
    fun setSourceFormat(format: Format) {
        val bitDepth = when (format.pcmEncoding) {
            C.ENCODING_PCM_8BIT -> 8
            C.ENCODING_PCM_16BIT -> 16
            C.ENCODING_PCM_24BIT -> 24
            C.ENCODING_PCM_32BIT, C.ENCODING_PCM_FLOAT -> 32
            else -> null
        }
        state = state.copy(
            sourceMimeType = format.sampleMimeType,
            sourceSampleRateHz = format.sampleRate.takeIf { it > 0 },
            sourceChannelCount = format.channelCount.takeIf { it > 0 },
            sourceBitDepth = bitDepth
        )
        publish()
    }

    fun setVisualizerActive(active: Boolean) {
        if (visualizerRequested == active) return
        visualizerRequested = active
        if (active) {
            ensureVisualizer()
            state = state.copy(visualizerAvailable = true, error = null)
            publish()
        } else {
            visualizer?.enabled = false
            visualizer?.release()
            visualizer = null
            lastWaveform = emptyList()
            state = state.copy(
                visualizerAvailable = false,
                spectrum = List(AudioEffectsState.SPECTRUM_BAR_COUNT) { 0f },
                waveform = emptyList()
            )
            publish()
        }
    }

    private fun initializeEffects(audioSessionId: Int) {
        releaseEffects()
        this.audioSessionId = audioSessionId
        if (audioSessionId <= 0 || released) {
            state = state.copy(
                equalizerAvailable = false,
                equalizerEnabled = false,
                bands = emptyList(),
                visualizerAvailable = visualizerRequested,
                error = if (audioSessionId <= 0) appContext.getString(R.string.eq_waiting_session) else null
            )
            publish()
            return
        }

        var error: String? = null
        try {
            val effect = Equalizer(0, audioSessionId)
            if (effect.hasControl()) {
                equalizer = effect
                val range = effect.bandLevelRange
                val savedLevels = stringToLevels(preferences.getString(KEY_EQ_BANDS, null))
                val bands = (0 until effect.numberOfBands.toInt()).map { index ->
                    val center = effect.getCenterFreq(index.toShort()).toInt() / 1_000
                    val minLevel = range[0].toInt()
                    val maxLevel = range[1].toInt()
                    val initial = savedLevels.getOrNull(index) ?: 0
                    val level = initial.coerceIn(minLevel, maxLevel)
                    effect.setBandLevel(index.toShort(), level.toShort())
                    AudioBandState(index, center, level, minLevel, maxLevel)
                }
                val advancedEnabled = appContext.getSharedPreferences("playback_state", Context.MODE_PRIVATE)
                    .getBoolean("advanced_eq_enabled", false)
                val enabled = preferences.getBoolean(KEY_EQ_ENABLED, true) && !advancedEnabled
                effect.enabled = enabled
                state = state.copy(
                    equalizerAvailable = true,
                    equalizerEnabled = effect.enabled,
                    bands = bands,
                    selectedPreset = preferences.getString(KEY_EQ_PRESET, "flat").orEmpty(),
                    customPresetName = preferences.getString(KEY_CUSTOM_PRESET_NAME, "").orEmpty(),
                    customPresets = readCustomProfiles().keys().asSequence().toList()
                        .sortedBy(String::lowercase),
                    error = null
                )
            } else {
                runCatching { effect.release() }
                state = state.copy(equalizerAvailable = false, equalizerEnabled = false, bands = emptyList())
            }
        } catch (_: Throwable) {
            runCatching { equalizer?.release() }
            equalizer = null
            state = state.copy(equalizerAvailable = false, equalizerEnabled = false, bands = emptyList())
            error = appContext.getString(R.string.eq_unavailable)
        }

        state = state.copy(
            visualizerAvailable = visualizerRequested,
            spectrum = List(AudioEffectsState.SPECTRUM_BAR_COUNT) { 0f },
            error = error
        )
        publish()
        if (visualizerRequested) ensureVisualizer()
        applyBluetoothProfileForCurrentRoute()
    }

    private fun ensureVisualizer() {
        if (!visualizerRequested || released || visualizer != null) return
        if (audioSessionId <= 0) {
            state = state.copy(visualizerAvailable = true, error = null)
            publish()
            return
        }
        try {
            val captureSize = Visualizer.getCaptureSizeRange().let { range ->
                min(max(256, range[0]), range[1])
            }
            val effect = Visualizer(audioSessionId)
            visualizer = effect
            effect.captureSize = captureSize
            effect.setDataCaptureListener(
                object : Visualizer.OnDataCaptureListener {
                    override fun onWaveFormDataCapture(
                        visualizer: Visualizer?,
                        waveform: ByteArray?,
                        samplingRate: Int
                    ) {
                        if (this@AudioEffectsController.visualizer !== effect) return
                        waveform?.let { lastWaveform = toWaveform(it) }
                    }

                    override fun onFftDataCapture(
                        visualizer: Visualizer?,
                        fft: ByteArray?,
                        samplingRate: Int
                    ) {
                        if (this@AudioEffectsController.visualizer !== effect) return
                        fft?.let { publishVisualizerData(toSpectrum(it), lastWaveform) }
                    }
                },
                min(Visualizer.getMaxCaptureRate(), VISUALIZER_CAPTURE_RATE),
                true,
                true
            )
            effect.enabled = true
            state = state.copy(visualizerAvailable = true, error = null)
            publish()
        } catch (_: Throwable) {
            runCatching { visualizer?.release() }
            visualizer = null
            lastWaveform = emptyList()
            state = state.copy(
                visualizerAvailable = true,
                error = null
            )
            publish()
        }
    }

    private fun updateOutputRoute() {
        val manager = audioManager ?: run {
            state = state.copy(outputRoute = appContext.getString(R.string.output_unknown))
            publish()
            return
        }
        val outputs = try {
            manager.getDevices(AudioManager.GET_DEVICES_OUTPUTS)
        } catch (_: Exception) {
            emptyArray<AudioDeviceInfo>()
        }
        val bluetooth = outputs.firstOrNull { it.type in BLUETOOTH_OUTPUT_TYPES }
        val routeName = when {
            bluetooth != null -> appContext.getString(R.string.output_bluetooth_available)
            outputs.any { it.type == AudioDeviceInfo.TYPE_WIRED_HEADPHONES ||
                it.type == AudioDeviceInfo.TYPE_WIRED_HEADSET } ->
                appContext.getString(R.string.output_wired)
            outputs.any { it.type == AudioDeviceInfo.TYPE_USB_HEADSET } ->
                appContext.getString(R.string.output_usb)
            outputs.any { it.type == AudioDeviceInfo.TYPE_BUILTIN_SPEAKER } ->
                appContext.getString(R.string.output_speaker)
            else -> appContext.getString(R.string.output_unknown)
        }
        val deviceKey = if (bluetooth == null) null else try {
            bluetooth.productName.toString().trim().takeIf(String::isNotBlank)
        } catch (_: SecurityException) {
            null
        }
        val changed = deviceKey != state.bluetoothDeviceKey || routeName != state.outputRoute
        state = state.copy(
            outputRoute = routeName,
            bluetoothDeviceKey = deviceKey,
            bluetoothConnected = bluetooth != null
        )
        publish()
        if (changed) applyBluetoothProfileForCurrentRoute()
    }

    private fun applyBluetoothProfileForCurrentRoute() {
        if (!state.bluetoothAutoApply) return
        val key = state.bluetoothDeviceKey ?: return
        val saved = readBluetoothProfiles().optJSONObject(key) ?: return
        val levels = saved.optJSONArray("levels") ?: return
        val values = (0 until levels.length()).map(levels::optInt)
        applyBandLevels(
            values,
            saved.optString("preset", CUSTOM_PRESET_ID),
            saved.optString("name", "")
        )
    }

    private fun applyBandLevels(values: List<Int>, presetId: String, presetName: String) {
        val effect = equalizer ?: return publishError(appContext.getString(R.string.eq_unavailable))
        if (values.size != state.bands.size) {
            publishError(appContext.getString(R.string.eq_preset_incompatible))
            return
        }
        try {
            val updated = state.bands.mapIndexed { index, band ->
                val level = values[index].coerceIn(band.minLevelMb, band.maxLevelMb)
                effect.setBandLevel(index.toShort(), level.toShort())
                band.copy(levelMb = level)
            }
            state = state.copy(
                bands = updated,
                selectedPreset = presetId,
                customPresetName = presetName,
                error = null
            )
            preferences.edit()
                .putString(KEY_EQ_BANDS, levelsToString(updated.map(AudioBandState::levelMb)))
                .putString(KEY_EQ_PRESET, presetId)
                .putString(KEY_CUSTOM_PRESET_NAME, presetName)
                .apply()
            publish()
        } catch (_: RuntimeException) {
            publishError(appContext.getString(R.string.eq_apply_error))
        }
    }

    private fun toSpectrum(fft: ByteArray): List<Float> {
        val binCount = fft.size / 2
        if (binCount < 2) return List(AudioEffectsState.SPECTRUM_BAR_COUNT) { 0f }
        val maxBin = binCount - 1
        return List(AudioEffectsState.SPECTRUM_BAR_COUNT) { bar ->
            val fraction = (bar + 1f) / AudioEffectsState.SPECTRUM_BAR_COUNT
            val low = (ln(1f + fraction * (maxBin - 1)) / ln(maxBin.toFloat())).toInt()
                .coerceIn(1, maxBin - 1)
            val high = min(maxBin - 1, low + max(1, maxBin / AudioEffectsState.SPECTRUM_BAR_COUNT))
            var magnitude = 0f
            for (bin in low..high) {
                val real = fft[bin * 2].toInt()
                val imaginary = fft[bin * 2 + 1].toInt()
                magnitude = max(magnitude, hypot(real.toFloat(), imaginary.toFloat()))
            }
            (ln(1f + magnitude) / ln(128f)).coerceIn(0f, 1f)
        }
    }

    private fun toWaveform(raw: ByteArray): List<Float> {
        if (raw.isEmpty()) return emptyList()
        val targetPoints = 64
        val step = max(1, raw.size / targetPoints)
        return List(targetPoints) { i ->
            val index = (i * step).coerceIn(0, raw.lastIndex)
            ((raw[index].toInt() and 0xFF) - 128) / 128f
        }
    }

    private fun publishVisualizerData(spectrum: List<Float>, waveform: List<Float>) {
        if (released) return
        mainHandler.post {
            if (released) return@post
            state = state.copy(spectrum = spectrum, waveform = waveform)
            listeners.toList().forEach { it(state) }
        }
    }

    private fun publishError(message: String) {
        state = state.copy(error = message)
        publish()
    }

    private fun publish() {
        if (!released) listeners.toList().forEach { it(state) }
    }

    private fun releaseEffects() {
        runCatching { visualizer?.setEnabled(false) }
        runCatching { visualizer?.release() }
        visualizer = null
        lastWaveform = emptyList()
        runCatching { equalizer?.setEnabled(false) }
        runCatching { equalizer?.release() }
        equalizer = null
    }

    fun release() {
        if (released) return
        released = true
        player.removeListener(playerListener)
        runCatching { audioManager?.unregisterAudioDeviceCallback(deviceCallback) }
        releaseEffects()
        listeners.clear()
    }

    private fun readBluetoothProfiles(): JSONObject =
        try {
            JSONObject(preferences.getString(KEY_BT_PROFILES, "{}").orEmpty())
        } catch (_: Exception) {
            JSONObject()
        }

    private fun readCustomProfiles(): JSONObject =
        try {
            val saved = JSONObject(preferences.getString(KEY_CUSTOM_PROFILES, "{}").orEmpty())
            if (saved.length() == 0) {
                val oldLevels = stringToLevels(preferences.getString(KEY_CUSTOM_LEVELS, null))
                val oldName = preferences.getString(KEY_CUSTOM_PRESET_NAME, "").orEmpty()
                if (oldLevels.isNotEmpty() && oldName.isNotBlank()) {
                    saved.put(oldName, JSONArray(oldLevels))
                }
            }
            saved
        } catch (_: Exception) {
            JSONObject()
        }

    private fun stringToLevels(value: String?): List<Int> =
        value?.split(',')?.mapNotNull(String::toIntOrNull).orEmpty()

    private fun levelsToString(values: List<Int>): String = values.joinToString(",")

    private fun interpolateGain(frequency: Float, anchors: List<Float>, gains: List<Float>): Float {
        if (gains.isEmpty()) return 0f
        if (frequency <= anchors.first()) return gains.first()
        if (frequency >= anchors.last()) return gains.last()
        val upper = anchors.indexOfFirst { it >= frequency }.coerceAtLeast(1)
        val start = anchors[upper - 1]
        val end = anchors[upper]
        val fraction = (frequency - start) / (end - start)
        return gains[upper - 1] + (gains[upper] - gains[upper - 1]) * fraction
    }

    companion object {
        private const val PREFERENCES_NAME = "audio_effects"
        private const val KEY_EQ_ENABLED = "equalizer_enabled"
        private const val KEY_EQ_BANDS = "equalizer_bands"
        private const val KEY_EQ_PRESET = "equalizer_preset"
        private const val KEY_CUSTOM_PRESET_NAME = "custom_preset_name"
        private const val KEY_CUSTOM_LEVELS = "custom_preset_levels"
        private const val KEY_CUSTOM_PROFILES = "custom_preset_profiles"
        private const val KEY_BT_PROFILES = "bluetooth_profiles"
        private const val KEY_BT_AUTO_APPLY = "bluetooth_auto_apply"
        private const val KEY_RESAMPLING_MODE = "resampling_mode"
        private const val KEY_RESAMPLING_RATE = "resampling_rate"
        private const val KEY_LOUDNESS_ENABLED = "loudness_normalization_enabled"
        private const val MAX_PRESET_NAME_LENGTH = 32
        private const val VISUALIZER_CAPTURE_RATE = 12_000
        private const val CUSTOM_PRESET_ID = "custom"
        private val BLUETOOTH_OUTPUT_TYPES = setOf(
            AudioDeviceInfo.TYPE_BLUETOOTH_A2DP,
            AudioDeviceInfo.TYPE_BLUETOOTH_SCO,
            AudioDeviceInfo.TYPE_BLE_HEADSET,
            AudioDeviceInfo.TYPE_BLE_SPEAKER
        )
    }
}

enum class EqPreset(
    val id: String,
    val labelResource: Int,
    val gainsDb: List<Float>
) {
    FLAT("flat", R.string.eq_preset_flat, listOf(0f, 0f, 0f, 0f, 0f)),
    BASS("bass", R.string.eq_preset_bass, listOf(5f, 3f, 0f, 0f, 0f)),
    VOCAL("vocal", R.string.eq_preset_vocal, listOf(-2f, 0f, 3f, 2f, 0f)),
    TREBLE("treble", R.string.eq_preset_treble, listOf(0f, 0f, 0f, 2f, 5f)),
    ROCK("rock", R.string.eq_preset_rock, listOf(4f, 2f, -1f, 3f, 4f));

    companion object {
        fun byId(id: String): EqPreset? = entries.firstOrNull { it.id == id }
    }
}
