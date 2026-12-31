@file:OptIn(androidx.media3.common.util.UnstableApi::class)

package com.bachtiyar.tunertone

import android.content.Intent
import android.content.Context
import android.os.Binder
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.SystemClock
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.Format
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.exoplayer.DecoderReuseEvaluation
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.audio.AudioCapabilities
import androidx.media3.exoplayer.audio.AudioSink
import androidx.media3.exoplayer.audio.DefaultAudioSink
import androidx.media3.exoplayer.analytics.AnalyticsListener
import androidx.media3.session.LibraryResult
import androidx.media3.session.MediaLibraryService
import androidx.media3.session.MediaLibraryService.LibraryParams
import androidx.media3.session.MediaLibraryService.MediaLibrarySession
import androidx.media3.session.MediaSession
import com.google.common.collect.ImmutableList
import com.google.common.util.concurrent.Futures
import com.google.common.util.concurrent.ListenableFuture
import java.util.concurrent.Callable
import java.util.concurrent.Executors

class MusicPlaybackService : MediaLibraryService() {
    private lateinit var player: ExoPlayer
    private lateinit var mediaSession: MediaLibrarySession
    private lateinit var autoLibrary: AndroidAutoLibrary
    private val libraryExecutor = Executors.newSingleThreadExecutor()
    private lateinit var audioEffects: AudioEffectsController
    private val advancedEqualizer = TenBandEqualizer()
    private lateinit var resampler: AppResampler
    private lateinit var loudnessNormalizer: LoudnessNormalizer
    private lateinit var pcmVisualizer: PcmSpectrumProcessor
    private val binder = LocalBinder()
    private val mainHandler = Handler(Looper.getMainLooper())
    private var fadeTask: Runnable? = null
    private val analyticsListener = object : AnalyticsListener {
        @androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)
        override fun onAudioInputFormatChanged(
            eventTime: AnalyticsListener.EventTime,
            format: Format,
            decoderReuseEvaluation: DecoderReuseEvaluation?
        ) {
            audioEffects.setSourceFormat(format)
        }
    }

    inner class LocalBinder : Binder() {
        val service: MusicPlaybackService
            get() = this@MusicPlaybackService
    }

    @androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)
    override fun onCreate() {
        super.onCreate()
        val saved = getSharedPreferences("playback_state", Context.MODE_PRIVATE)
        val gains = saved.getString("advanced_eq_gains", "").orEmpty()
            .split(',').mapNotNull(String::toIntOrNull)
        advancedEqualizer.update(
            AdvancedEqSettings(
                saved.getBoolean("advanced_eq_enabled", false),
                if (gains.size == 10 && gains.all { it in -1200..1200 }) gains else List(10) { 0 }
            )
        )
        pcmVisualizer = PcmSpectrumProcessor { spectrum, waveform ->
            if (::audioEffects.isInitialized) {
                audioEffects.updatePcmData(spectrum, waveform)
            }
        }
        resampler = AppResampler { status ->
            if (::audioEffects.isInitialized) {
                audioEffects.updateResamplingRuntime(status)
            }
        }
        loudnessNormalizer = LoudnessNormalizer(this) { status ->
            if (::audioEffects.isInitialized) {
                audioEffects.updateLoudnessRuntime(status)
            }
        }
        val renderers = object : DefaultRenderersFactory(this) {
            override fun buildAudioSink(
                context: Context, enableFloatOutput: Boolean, enableAudioTrackPlaybackParams: Boolean
            ): AudioSink = DefaultAudioSink.Builder(context)
                .setAudioCapabilities(AudioCapabilities.DEFAULT_AUDIO_CAPABILITIES)
                .setEnableFloatOutput(false)
                .setAudioProcessors(arrayOf(pcmVisualizer, resampler, loudnessNormalizer, advancedEqualizer))
                .build()
        }
        player = ExoPlayer.Builder(this, renderers).build()
        player.setAudioAttributes(
            AudioAttributes.Builder()
                .setUsage(C.USAGE_MEDIA)
                .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
                .build(),
            true
        )
        player.setHandleAudioBecomingNoisy(true)
        audioEffects = AudioEffectsController(
            this,
            player,
            onResamplingSettingsChanged = resampler::updateSettings,
            onLoudnessSettingsChanged = loudnessNormalizer::updateSettings
        )
        player.addAnalyticsListener(analyticsListener)
        player.addListener(object : Player.Listener {
            override fun onPlayWhenReadyChanged(playWhenReady: Boolean, reason: Int) {
                if (playWhenReady && player.volume >= 0.99f) {
                    player.volume = 0f
                    animateVolume(0f, 1f, FADE_DURATION_MS)
                }
            }

            override fun onMediaItemTransition(mediaItem: androidx.media3.common.MediaItem?, reason: Int) {
                loudnessNormalizer.setTrack(mediaItem?.mediaId)
                if (player.playWhenReady && player.volume >= 0.99f) {
                    player.volume = 0f
                    animateVolume(0f, 1f, FADE_DURATION_MS)
                }
            }
        })
        loudnessNormalizer.setTrack(player.currentMediaItem?.mediaId)
        autoLibrary = AndroidAutoLibrary(this)
        mediaSession = MediaLibrarySession.Builder(this, player, libraryCallback).build()
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaLibrarySession =
        mediaSession

    private val libraryCallback = object : MediaLibrarySession.Callback {
        override fun onGetLibraryRoot(
            session: MediaLibrarySession,
            browser: MediaSession.ControllerInfo,
            params: LibraryParams?
        ): ListenableFuture<LibraryResult<MediaItem>> =
            Futures.immediateFuture(LibraryResult.ofItem(autoLibrary.rootItem(), params))

        override fun onGetItem(
            session: MediaLibrarySession,
            browser: MediaSession.ControllerInfo,
            mediaId: String
        ): ListenableFuture<LibraryResult<MediaItem>> =
            Futures.submit(Callable {
                val item = autoLibrary.item(mediaId)
                if (item == null) {
                    LibraryResult.ofError<MediaItem>(LibraryResult.RESULT_ERROR_BAD_VALUE)
                } else {
                    LibraryResult.ofItem(item, null)
                }
            }, libraryExecutor)

        override fun onGetChildren(
            session: MediaLibrarySession,
            browser: MediaSession.ControllerInfo,
            parentId: String,
            page: Int,
            pageSize: Int,
            params: LibraryParams?
        ): ListenableFuture<LibraryResult<ImmutableList<MediaItem>>> =
            Futures.submit(Callable {
                val children = autoLibrary.children(parentId, page, pageSize)
                LibraryResult.ofItemList(ImmutableList.copyOf(children), params)
            }, libraryExecutor)

        override fun onSearch(
            session: MediaLibrarySession,
            browser: MediaSession.ControllerInfo,
            query: String,
            params: LibraryParams?
        ): ListenableFuture<LibraryResult<Void>> =
            Futures.submit(Callable {
                val count = autoLibrary.searchCount(query)
                session.notifySearchResultChanged(browser, query, count, params)
                LibraryResult.ofVoid(params)
            }, libraryExecutor)

        override fun onGetSearchResult(
            session: MediaLibrarySession,
            browser: MediaSession.ControllerInfo,
            query: String,
            page: Int,
            pageSize: Int,
            params: LibraryParams?
        ): ListenableFuture<LibraryResult<ImmutableList<MediaItem>>> =
            Futures.submit(Callable {
                val results = autoLibrary.search(query, page, pageSize)
                LibraryResult.ofItemList(ImmutableList.copyOf(results), params)
            }, libraryExecutor)

        override fun onAddMediaItems(
            mediaSession: MediaSession,
            controller: MediaSession.ControllerInfo,
            mediaItems: List<MediaItem>
        ): ListenableFuture<List<MediaItem>> =
            Futures.submit(Callable {
                autoLibrary.resolve(mediaItems)
            }, libraryExecutor)

        override fun onPlaybackResumption(
            mediaSession: MediaSession,
            controller: MediaSession.ControllerInfo
        ): ListenableFuture<MediaSession.MediaItemsWithStartPosition> =
            Futures.submit(Callable {
                autoLibrary.resumePlaylist()
            }, libraryExecutor)
    }

    override fun onBind(intent: Intent?): IBinder? =
        if (intent?.action == ACTION_LOCAL_BIND) binder else super.onBind(intent)

    fun playWithFadeIn() {
        cancelFade()
        player.volume = 0f
        player.play()
        animateVolume(0f, 1f, FADE_DURATION_MS)
    }

    fun pauseWithFadeOut() {
        cancelFade()
        val startingVolume = player.volume
        animateVolume(startingVolume, 0f, FADE_DURATION_MS) {
            player.pause()
            player.volume = 1f
        }
    }

    fun skipWithFade(next: Boolean) {
        cancelFade()
        val startingVolume = player.volume
        animateVolume(startingVolume, 0f, SKIP_FADE_DURATION_MS) {
            if (next && player.hasNextMediaItem()) player.seekToNextMediaItem()
            else if (!next && player.hasPreviousMediaItem()) player.seekToPreviousMediaItem()
            else if (!next) player.seekTo(0L)

            if (player.playWhenReady) {
                animateVolume(0f, 1f, FADE_DURATION_MS)
            } else {
                player.volume = 1f
            }
        }
    }

    fun audioEffectsState(): AudioEffectsState = audioEffects.state()

    fun addAudioEffectsListener(listener: (AudioEffectsState) -> Unit) =
        audioEffects.addListener(listener)

    fun removeAudioEffectsListener(listener: (AudioEffectsState) -> Unit) =
        audioEffects.removeListener(listener)

    fun setEqualizerEnabled(enabled: Boolean) = audioEffects.setEqualizerEnabled(enabled)

    fun setAdvancedEqualizer(settings: AdvancedEqSettings) = advancedEqualizer.update(settings)

    fun setEqualizerBand(index: Int, levelMb: Int) = audioEffects.setBandLevel(index, levelMb)

    fun applyEqualizerPreset(preset: EqPreset) =
        audioEffects.applyPreset(preset.id, preset.gainsDb)

    fun applyCustomEqualizerPreset(name: String) = audioEffects.applyCustomPreset(name)

    fun saveCustomEqualizerPreset(name: String) = audioEffects.saveCustomPreset(name)

    fun deleteCustomEqualizerPreset(name: String) = audioEffects.deleteCustomPreset(name)

    fun setBluetoothAutoApply(enabled: Boolean) = audioEffects.setBluetoothAutoApply(enabled)

    fun setResamplingMode(mode: ResamplingMode) = audioEffects.setResamplingMode(mode)

    fun setResamplingRate(rateHz: Int?) = audioEffects.setResamplingRate(rateHz)

    fun setLoudnessNormalizationEnabled(enabled: Boolean) =
        audioEffects.setLoudnessNormalizationEnabled(enabled)

    fun saveBluetoothEqualizerProfile() = audioEffects.saveBluetoothProfile()

    fun deleteBluetoothEqualizerProfile() = audioEffects.deleteBluetoothProfile()

    fun refreshAudioRoute() = audioEffects.refreshOutputRoute()

    fun setVisualizerActive(active: Boolean) = audioEffects.setVisualizerActive(active)

    private fun animateVolume(
        from: Float,
        to: Float,
        durationMs: Long,
        onComplete: () -> Unit = {}
    ) {
        val startedAt = SystemClock.uptimeMillis()
        lateinit var task: Runnable
        task = Runnable {
            val progress = ((SystemClock.uptimeMillis() - startedAt).toFloat() / durationMs)
                .coerceIn(0f, 1f)
            player.volume = from + (to - from) * progress
            if (progress < 1f) {
                mainHandler.postDelayed(task, FRAME_INTERVAL_MS)
            } else {
                fadeTask = null
                onComplete()
            }
        }
        fadeTask = task
        mainHandler.post(task)
    }

    private fun cancelFade() {
        fadeTask?.let(mainHandler::removeCallbacks)
        fadeTask = null
    }

    override fun onDestroy() {
        cancelFade()
        libraryExecutor.shutdownNow()
        audioEffects.release()
        player.removeAnalyticsListener(analyticsListener)
        mediaSession.release()
        player.release()
        super.onDestroy()
    }

    companion object {
        const val ACTION_LOCAL_BIND = "com.bachtiyar.tunertone.LOCAL_BIND"
        private const val FADE_DURATION_MS = 260L
        private const val SKIP_FADE_DURATION_MS = 120L
        private const val FRAME_INTERVAL_MS = 16L
    }
}
