package com.bachtiyar.tunertone

import android.app.Application
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.database.ContentObserver
import android.os.Handler
import android.os.Looper
import android.widget.Toast
import androidx.core.content.ContextCompat
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.google.common.util.concurrent.ListenableFuture
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

enum class LibraryTab { SONGS, ALBUMS, ARTISTS, GENRES }
enum class SortMode { TITLE, ARTIST, ALBUM, GENRE }
enum class PlayerMode {
    TURNTABLE, CARD,
    WAVE, WAVE_STACK, WAVE_MIRROR, WAVE_RIBBON,
    WAVE_LINE, WAVE_DOTTED, WAVE_PARTICLE, WAVE_FILL,
    VU, BAR;

    val isVisualizer: Boolean
        get() = this in setOf(
            WAVE, WAVE_STACK, WAVE_MIRROR, WAVE_RIBBON,
            WAVE_LINE, WAVE_DOTTED, WAVE_PARTICLE, WAVE_FILL,
            VU, BAR
        )
}

data class MusicUiState(
    val tracks: List<AudioTrack> = emptyList(),
    val queueTracks: List<AudioTrack> = emptyList(),
    val isLoading: Boolean = false,
    val hasLibraryPermission: Boolean = false,
    val error: String? = null,
    val isConnected: Boolean = false,
    val isPlaying: Boolean = false,
    val currentTrackId: Long? = null,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val shuffleEnabled: Boolean = false,
    val repeatMode: Int = Player.REPEAT_MODE_OFF,
    val selectedTab: LibraryTab = LibraryTab.SONGS,
    val sortMode: SortMode = SortMode.TITLE,
    val selectedGenre: String? = null,
    val searchQuery: String = "",
    val showQueue: Boolean = false,
    val showLiked: Boolean = false,
    val likedTrackIds: Set<Long> = emptySet(),
    val playlists: List<Playlist> = emptyList(),
    val activePlaylistId: String? = null,
    val playerMode: PlayerMode = PlayerMode.CARD,
    val playerSwipeEnabled: Boolean = true,
    val themeMode: ThemeMode = ThemeMode.DARK,
    val themeCustomization: ThemeCustomization = ThemeCustomization(),
    val advancedEq: AdvancedEqSettings = AdvancedEqSettings(false, List(10) { 0 }),
    val audioEffects: AudioEffectsState = AudioEffectsState(),
    val isScanningMetadata: Boolean = false,
    val metadataScanProgress: Int = 0,
    val metadataScanTotal: Int = 0,
    val metadataScanCurrentTrack: String = "",
    val metadataProposals: List<MetadataFixProposal> = emptyList(),
    val metadataRenameFilesOnApply: Boolean = false,
    val isApplyingMetadataFixes: Boolean = false,
    val metadataApplyProgress: Int = 0,
    val metadataApplyTotal: Int = 0,
    val updateStatus: UpdateStatus = UpdateStatus.Idle,
    val showUpdateDialog: Boolean = false,
    val sharedSession: SharedSessionState = SharedSessionState()
)

class MusicViewModel(application: Application) : AndroidViewModel(application) {
    private val library = MusicLibrary(application)
    private val metadataScanner = MetadataScanner(application)
    private val appUpdater = AppUpdater(application)
    private val sharedListening = SharedListeningManager(
        application,
        onStateChanged = { session ->
            mutableState.value = mutableState.value.copy(sharedSession = session)
        },
        onControlReceived = ::handleSharedControl
    )
    private val preferences =
        application.getSharedPreferences(PREFERENCES_NAME, Context.MODE_PRIVATE)
    private val mutableState = kotlinx.coroutines.flow.MutableStateFlow(MusicUiState())
    val state: kotlinx.coroutines.flow.StateFlow<MusicUiState> = mutableState

    private var controller: MediaController? = null
    private var controllerFuture: ListenableFuture<MediaController>? = null
    private var playbackService: MusicPlaybackService? = null
    private var serviceBound = false
    private var observedEffectsService: MusicPlaybackService? = null
    private var pendingExternalUri: android.net.Uri? = null
    private var progressJob: Job? = null
    private var lastPersistedAt = 0L
    private var restored = false
    private val audioEffectsListener: (AudioEffectsState) -> Unit = { effects ->
        mutableState.value = mutableState.value.copy(audioEffects = effects)
    }

    private val controllerListener = object : Player.Listener {
        override fun onEvents(player: Player, events: Player.Events) {
            updateFromPlayer(player)
        }

        override fun onIsPlayingChanged(isPlaying: Boolean) {
            if (!isPlaying) persistPlayback()
        }

        override fun onPlayerError(error: androidx.media3.common.PlaybackException) {
            mutableState.value = mutableState.value.copy(
                error = getApplication<Application>().getString(R.string.playback_error)
            )
        }
    }

    private val serviceConnection = object : android.content.ServiceConnection {
        override fun onServiceConnected(name: ComponentName?, service: android.os.IBinder?) {
            playbackService = (service as? MusicPlaybackService.LocalBinder)?.service
            observedEffectsService = playbackService
            observedEffectsService?.addAudioEffectsListener(audioEffectsListener)
            applyAdvancedEqualizer(mutableState.value.advancedEq)
            playbackService?.setVisualizerActive(
                mutableState.value.playerMode.isVisualizer
            )
        }

        override fun onServiceDisconnected(name: ComponentName?) {
            observedEffectsService?.removeAudioEffectsListener(audioEffectsListener)
            observedEffectsService = null
            playbackService = null
        }
    }

    private val libraryObserver = object : ContentObserver(Handler(Looper.getMainLooper())) {
        override fun onChange(selfChange: Boolean) {
            loadLibrary()
        }
    }

    init {
        val rawMode = preferences.getString(KEY_PLAYER_MODE, PlayerMode.CARD.name)
        val savedMode = when (rawMode) {
            "TURNTABLE" -> PlayerMode.TURNTABLE
            "CARD", "SWIPE" -> PlayerMode.CARD
            "WAVE" -> PlayerMode.WAVE
            "WAVE_STACK" -> PlayerMode.WAVE_STACK
            "WAVE_MIRROR" -> PlayerMode.WAVE_MIRROR
            "WAVE_RIBBON" -> PlayerMode.WAVE_RIBBON
            "WAVE_LINE" -> PlayerMode.WAVE_LINE
            "WAVE_DOTTED" -> PlayerMode.WAVE_DOTTED
            "WAVE_PARTICLE" -> PlayerMode.WAVE_PARTICLE
            "WAVE_FILL" -> PlayerMode.WAVE_FILL
            "VU" -> PlayerMode.VU
            "BAR", "SPECTRUM" -> PlayerMode.BAR
            else -> PlayerMode.CARD
        }
        val swipeEnabled = preferences.getBoolean(KEY_PLAYER_SWIPE_ENABLED, true)
        val savedTheme = ThemeMode.entries.firstOrNull {
            it.name == this.preferences.getString("theme_mode", ThemeMode.DARK.name)
        } ?: ThemeMode.DARK
        val savedCustomization = preferences.getString(KEY_THEME_CUSTOMIZATION, null)
        val themeCustomization = if (savedCustomization.isNullOrBlank()) {
            ThemeCustomization()
        } else {
            runCatching { ThemeCustomizationCodec.decode(savedCustomization).customization }
                .getOrElse { ThemeCustomization() }
        }
        val likedIds = preferences.getStringSet("liked_tracks", emptySet()).orEmpty()
            .mapNotNull { it.toLongOrNull() }.toSet()
        val savedGains = preferences.getString("advanced_eq_gains", "").orEmpty()
            .split(',').mapNotNull(String::toIntOrNull)
        val advanced = AdvancedEqSettings(
            preferences.getBoolean("advanced_eq_enabled", false),
            if (savedGains.size == 10 && savedGains.all { it in -1200..1200 }) savedGains else List(10) { 0 }
        )
        mutableState.value = mutableState.value.copy(
            playerMode = savedMode, playerSwipeEnabled = swipeEnabled, themeMode = savedTheme, likedTrackIds = likedIds,
            themeCustomization = themeCustomization,
            advancedEq = advanced,
            playlists = parsePlaylists(preferences.getString(KEY_PLAYLISTS, null)),
            activePlaylistId = preferences.getString(KEY_ACTIVE_PLAYLIST, null)
        )
        val context = getApplication<Application>()
        context.contentResolver.registerContentObserver(
            android.provider.MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,
            true,
            libraryObserver
        )
        val token = SessionToken(context, ComponentName(context, MusicPlaybackService::class.java))
        val future = MediaController.Builder(context, token).buildAsync()
        controllerFuture = future
        future.addListener({
            if (future.isCancelled || future.isDone.not()) return@addListener
            try {
                val connectedController = future.get()
                controller = connectedController
                connectedController.addListener(controllerListener)
                mutableState.value = mutableState.value.copy(isConnected = true)
                updateFromPlayer(connectedController)
                restorePlaybackIfReady()
                startProgressUpdates()
                pendingExternalUri?.let { pending ->
                    pendingExternalUri = null
                    playExternalAudio(pending)
                }
            } catch (exception: Exception) {
                mutableState.value = mutableState.value.copy(
                    error = getApplication<Application>().getString(R.string.playback_connection_error)
                )
            }
        }, ContextCompat.getMainExecutor(context))

        val bindIntent = Intent(context, MusicPlaybackService::class.java)
            .setAction(MusicPlaybackService.ACTION_LOCAL_BIND)
        serviceBound = context.bindService(bindIntent, serviceConnection, Context.BIND_AUTO_CREATE)
    }

    fun loadLibrary() {
        mutableState.value = mutableState.value.copy(isLoading = true, error = null)
        viewModelScope.launch {
            try {
                val tracks = withContext(Dispatchers.IO) { library.loadTracks() }
                mutableState.value = mutableState.value.copy(
                    tracks = tracks,
                    isLoading = false,
                    hasLibraryPermission = true
                )
                restorePlaybackIfReady()
            } catch (exception: SecurityException) {
                mutableState.value = mutableState.value.copy(
                    isLoading = false,
                    hasLibraryPermission = false,
                    error = getApplication<Application>().getString(R.string.library_permission_error)
                )
            } catch (exception: Exception) {
                mutableState.value = mutableState.value.copy(
                    isLoading = false,
                    error = getApplication<Application>().getString(R.string.library_load_error)
                )
            }
        }
    }

    fun onLibraryPermissionDenied() {
        mutableState.value = mutableState.value.copy(
            hasLibraryPermission = false,
            isLoading = false
        )
    }

    fun setSearchQuery(query: String) {
        mutableState.value = mutableState.value.copy(searchQuery = query)
    }

    fun setSelectedTab(tab: LibraryTab) {
        mutableState.value = mutableState.value.copy(selectedTab = tab, showLiked = false, showQueue = false)
    }

    fun setSortMode(mode: SortMode) {
        mutableState.value = mutableState.value.copy(sortMode = mode)
    }

    fun setSelectedGenre(genre: String?) {
        mutableState.value = mutableState.value.copy(selectedGenre = genre)
    }

    fun toggleQueue() {
        mutableState.value = mutableState.value.copy(
            showQueue = !mutableState.value.showQueue, showLiked = false
        )
    }

    fun toggleLikedPlaylist() {
        mutableState.value = mutableState.value.copy(
            showLiked = !mutableState.value.showLiked, showQueue = false
        )
    }

    fun toggleLike(id: Long) {
        val current = mutableState.value.likedTrackIds
        val isLiked = id in current
        val updated = if (isLiked) current - id else current + id
        mutableState.value = mutableState.value.copy(likedTrackIds = updated)
        preferences.edit().putStringSet("liked_tracks", updated.map(Long::toString).toSet()).apply()
        val msg = if (!isLiked) R.string.toast_liked_added else R.string.toast_liked_removed
        Toast.makeText(getApplication(), msg, Toast.LENGTH_SHORT).show()
    }

    fun setPlayerMode(mode: PlayerMode) {
        mutableState.value = mutableState.value.copy(playerMode = mode)
        preferences.edit().putString(KEY_PLAYER_MODE, mode.name).apply()
        playbackService?.setVisualizerActive(mode.isVisualizer)
    }

    fun setPlayerSwipeEnabled(enabled: Boolean) {
        mutableState.value = mutableState.value.copy(playerSwipeEnabled = enabled)
        preferences.edit().putBoolean(KEY_PLAYER_SWIPE_ENABLED, enabled).apply()
    }

    fun setThemeMode(mode: ThemeMode) {
        mutableState.value = mutableState.value.copy(themeMode = mode)
        preferences.edit().putString("theme_mode", mode.name).apply()
    }

    fun setThemeCustomization(customization: ThemeCustomization) {
        mutableState.value = mutableState.value.copy(themeCustomization = customization)
        preferences.edit().putString(KEY_THEME_CUSTOMIZATION, ThemeCustomizationCodec.encode(customization)).apply()
    }

    fun exportThemeCustomization(): String =
        ThemeCustomizationCodec.encode(mutableState.value.themeCustomization)

    fun importThemeCustomization(payload: String): ThemeImportResult {
        val result = ThemeCustomizationCodec.decode(payload)
        setThemeCustomization(result.customization)
        return result
    }

    fun setEqualizerEnabled(enabled: Boolean) {
        if (enabled && mutableState.value.advancedEq.enabled) {
            setAdvancedEqEnabled(false)
        }
        playbackService?.setEqualizerEnabled(enabled)
    }

    fun setAdvancedEqEnabled(enabled: Boolean) {
        applyAdvancedEqualizer(mutableState.value.advancedEq.copy(enabled = enabled))
    }

    fun setAdvancedEqBand(index: Int, levelMb: Int) {
        if (index !in ADVANCED_EQ_FREQUENCIES.indices) return
        val gains = mutableState.value.advancedEq.gainsMb.toMutableList()
        gains[index] = levelMb.coerceIn(-1200, 1200)
        applyAdvancedEqualizer(mutableState.value.advancedEq.copy(gainsMb = gains))
    }

    private fun applyAdvancedEqualizer(settings: AdvancedEqSettings) {
        val service = playbackService
        if (settings.enabled && service != null && service.audioEffectsState().equalizerEnabled) {
            service.setEqualizerEnabled(false)
            if (service.audioEffectsState().equalizerEnabled) {
                mutableState.value = mutableState.value.copy(advancedEq = settings.copy(enabled = false))
                service.setAdvancedEqualizer(settings.copy(enabled = false))
                preferences.edit().putBoolean("advanced_eq_enabled", false).apply()
                return
            }
        }
        service?.setAdvancedEqualizer(settings)
        mutableState.value = mutableState.value.copy(advancedEq = settings)
        preferences.edit().putBoolean("advanced_eq_enabled", settings.enabled)
            .putString("advanced_eq_gains", settings.gainsMb.joinToString(",")).apply()
    }

    fun setEqualizerBand(index: Int, levelMb: Int) =
        playbackService?.setEqualizerBand(index, levelMb)

    fun applyEqualizerPreset(preset: EqPreset) = playbackService?.applyEqualizerPreset(preset)

    fun applyCustomEqualizerPreset(name: String) =
        playbackService?.applyCustomEqualizerPreset(name)

    fun saveCustomEqualizerPreset(name: String) =
        playbackService?.saveCustomEqualizerPreset(name)

    fun deleteCustomEqualizerPreset(name: String) =
        playbackService?.deleteCustomEqualizerPreset(name)

    fun setBluetoothAutoApply(enabled: Boolean) =
        playbackService?.setBluetoothAutoApply(enabled)

    fun saveBluetoothEqualizerProfile() =
        playbackService?.saveBluetoothEqualizerProfile()

    fun deleteBluetoothEqualizerProfile() =
        playbackService?.deleteBluetoothEqualizerProfile()

    fun refreshAudioRoute() = playbackService?.refreshAudioRoute()

    fun setResamplingMode(mode: ResamplingMode) =
        playbackService?.setResamplingMode(mode)

    fun setResamplingRate(rateHz: Int?) =
        playbackService?.setResamplingRate(rateHz)

    fun setLoudnessNormalizationEnabled(enabled: Boolean) =
        playbackService?.setLoudnessNormalizationEnabled(enabled)

    fun onBluetoothPermissionDenied() {
        mutableState.value = mutableState.value.copy(
            audioEffects = mutableState.value.audioEffects.copy(
                error = getApplication<Application>().getString(R.string.bluetooth_permission_denied)
            )
        )
    }

    fun toggleShuffle() {
        controller?.let { player ->
            player.shuffleModeEnabled = !player.shuffleModeEnabled
            persistPlayback()
            val msg = if (player.shuffleModeEnabled) {
                R.string.toast_shuffle_on
            } else {
                R.string.toast_shuffle_off
            }
            Toast.makeText(getApplication(), msg, Toast.LENGTH_SHORT).show()
        }
    }

    fun cycleRepeatMode() {
        controller?.let { player ->
            val nextMode = when (player.repeatMode) {
                Player.REPEAT_MODE_OFF -> Player.REPEAT_MODE_ALL
                Player.REPEAT_MODE_ALL -> Player.REPEAT_MODE_ONE
                else -> Player.REPEAT_MODE_OFF
            }
            player.repeatMode = nextMode
            persistPlayback()
            val msg = when (nextMode) {
                Player.REPEAT_MODE_ALL -> R.string.toast_repeat_all
                Player.REPEAT_MODE_ONE -> R.string.toast_repeat_one
                else -> R.string.toast_repeat_off
            }
            Toast.makeText(getApplication(), msg, Toast.LENGTH_SHORT).show()
        }
    }

    private fun updatePlaylists(transform: (List<Playlist>) -> List<Playlist>) {
        val updated = transform(mutableState.value.playlists)
        mutableState.value = mutableState.value.copy(playlists = updated)
        preferences.edit().putString(KEY_PLAYLISTS, updated.toJson()).apply()
    }

    fun createPlaylist(name: String, initialTrackId: Long? = null): String? {
        val trimmed = name.trim()
        if (trimmed.isEmpty()) return null
        val id = java.util.UUID.randomUUID().toString()
        updatePlaylists { it + Playlist(id, trimmed, listOfNotNull(initialTrackId)) }
        return id
    }

    fun renamePlaylist(id: String, name: String) {
        val trimmed = name.trim()
        if (trimmed.isEmpty()) return
        updatePlaylists { list -> list.map { if (it.id == id) it.copy(name = trimmed) else it } }
    }

    fun deletePlaylist(id: String) {
        updatePlaylists { list -> list.filterNot { it.id == id } }
        if (mutableState.value.activePlaylistId == id) setActivePlaylist(null)
    }

    fun addToPlaylist(playlistId: String, trackId: Long) {
        if (playlistId == LIKED_PLAYLIST_ID) {
            if (trackId !in mutableState.value.likedTrackIds) toggleLike(trackId)
            return
        }
        updatePlaylists { list ->
            list.map {
                if (it.id == playlistId && trackId !in it.trackIds) it.copy(trackIds = it.trackIds + trackId) else it
            }
        }
    }

    fun removeFromPlaylist(playlistId: String, trackId: Long) {
        if (playlistId == LIKED_PLAYLIST_ID) {
            if (trackId in mutableState.value.likedTrackIds) toggleLike(trackId)
            return
        }
        updatePlaylists { list ->
            list.map { if (it.id == playlistId) it.copy(trackIds = it.trackIds - trackId) else it }
        }
    }

    fun moveInPlaylist(playlistId: String, from: Int, to: Int) {
        updatePlaylists { list ->
            list.map { playlist ->
                if (playlist.id != playlistId || from !in playlist.trackIds.indices ||
                    to !in playlist.trackIds.indices
                ) playlist else {
                    val ids = playlist.trackIds.toMutableList()
                    ids.add(to, ids.removeAt(from))
                    playlist.copy(trackIds = ids)
                }
            }
        }
    }

    private fun setActivePlaylist(id: String?) {
        mutableState.value = mutableState.value.copy(activePlaylistId = id)
        if (id != null) {
            preferences.edit().putString(KEY_ACTIVE_PLAYLIST, id).apply()
        } else {
            preferences.edit().remove(KEY_ACTIVE_PLAYLIST).apply()
        }
    }

    suspend fun updateMetadata(
        track: AudioTrack,
        title: String,
        artist: String,
        album: String,
        year: Int,
        artwork: android.net.Uri?,
        genre: String? = null
    ) {
        withContext(Dispatchers.IO) {
            library.updateMetadata(track, title, artist, album, year, artwork, genre)
        }
        loadLibrary()
    }

    fun createMetadataWriteRequest(track: AudioTrack): android.content.IntentSender? =
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.R) {
            android.provider.MediaStore.createWriteRequest(
                getApplication<Application>().contentResolver, listOf(track.uri)
            ).intentSender
        } else null

    fun createBatchMetadataWriteRequest(tracks: List<AudioTrack>): android.content.IntentSender? =
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.R && tracks.isNotEmpty()) {
            android.provider.MediaStore.createWriteRequest(
                getApplication<Application>().contentResolver, tracks.map { it.uri }
            ).intentSender
        } else null

    fun startBatchMetadataScan(options: MetadataScanOptions = MetadataScanOptions()) {
        val tracks = mutableState.value.tracks
        if (tracks.isEmpty() || mutableState.value.isScanningMetadata) return
        viewModelScope.launch {
            mutableState.value = mutableState.value.copy(
                isScanningMetadata = true,
                metadataScanProgress = 0,
                metadataScanTotal = tracks.size,
                metadataScanCurrentTrack = "",
                metadataProposals = emptyList(),
                metadataRenameFilesOnApply = options.renameFilesOnApply
            )
            val results = metadataScanner.scanTracks(
                tracks = tracks,
                options = options
            ) { scanned, total, name ->
                mutableState.value = mutableState.value.copy(
                    metadataScanProgress = scanned,
                    metadataScanTotal = total,
                    metadataScanCurrentTrack = name
                )
            }
            mutableState.value = mutableState.value.copy(
                isScanningMetadata = false,
                metadataProposals = results
            )
        }
    }

    fun toggleProposalSelection(index: Int) {
        val proposals = mutableState.value.metadataProposals.toMutableList()
        if (index in proposals.indices) {
            val item = proposals[index]
            proposals[index] = item.copy(isSelected = !item.isSelected)
            mutableState.value = mutableState.value.copy(metadataProposals = proposals)
        }
    }

    fun selectAllProposals(selectAll: Boolean) {
        val updated = mutableState.value.metadataProposals.map { it.copy(isSelected = selectAll) }
        mutableState.value = mutableState.value.copy(metadataProposals = updated)
    }

    fun clearMetadataProposals() {
        mutableState.value = mutableState.value.copy(
            metadataProposals = emptyList(),
            metadataRenameFilesOnApply = false,
            isScanningMetadata = false,
            isApplyingMetadataFixes = false
        )
    }

    suspend fun applyBatchMetadataFixes(
        proposals: List<MetadataFixProposal>,
        renameFilesOnApply: Boolean = false
    ): Int {
        val toApply = proposals.filter { it.isSelected && it.hasChanges }
        if (toApply.isEmpty()) return 0
        var successCount = 0
        withContext(Dispatchers.IO) {
            mutableState.value = mutableState.value.copy(
                isApplyingMetadataFixes = true,
                metadataApplyProgress = 0,
                metadataApplyTotal = toApply.size
            )
            toApply.forEachIndexed { index, item ->
                mutableState.value = mutableState.value.copy(metadataApplyProgress = index + 1)
                try {
                    library.updateMetadata(
                        track = item.track,
                        title = item.proposedTitle,
                        artist = item.proposedArtist,
                        album = item.proposedAlbum,
                        year = item.proposedYear,
                        artwork = item.proposedArtworkUri,
                        genre = item.proposedGenre
                    )
                    if (renameFilesOnApply) {
                        runCatching {
                            library.renameTrackFile(item.track, item.proposedArtist, item.proposedTitle)
                        }.onFailure { renameError ->
                            android.util.Log.w(
                                "MusicViewModel",
                                "Failed to rename file for ${item.track.title}",
                                renameError
                            )
                        }
                    }
                    successCount++
                } catch (e: Exception) {
                    android.util.Log.e("MusicViewModel", "Failed to batch update metadata for ${item.track.title}", e)
                }
            }
        }
        loadLibrary()
        mutableState.value = mutableState.value.copy(
            isApplyingMetadataFixes = false,
            metadataProposals = emptyList(),
            metadataRenameFilesOnApply = false
        )
        return successCount
    }

    fun startSharedSession() {
        val tracks = mutableState.value.tracks
        sharedListening.registerTracks(tracks)
        val session = sharedListening.startHost(tracks)
        if (session.role == SharedSessionRole.HOST) {
            broadcastSharedControl()
        }
    }

    fun joinSharedSession(qrPayload: String) {
        sharedListening.join(qrPayload)
    }

    fun stopSharedSession() = sharedListening.stop()

    private fun broadcastSharedControl() {
        if (mutableState.value.sharedSession.role != SharedSessionRole.HOST) return
        val player = controller ?: return
        val trackId = player.currentMediaItem?.mediaId?.toLongOrNull() ?: 0L
        sharedListening.broadcast(
            SharedControl(trackId, player.currentPosition.coerceAtLeast(0L), player.isPlaying, System.currentTimeMillis())
        )
    }

    private fun handleSharedControl(control: SharedControl) {
        if (mutableState.value.sharedSession.role != SharedSessionRole.GUEST) return
        viewModelScope.launch {
            val session = mutableState.value.sharedSession
            val track = withContext(Dispatchers.IO) {
                fetchSharedTrack(session.hostAddress, session.httpPort, control.trackId)
            }
            if (track == null) {
                mutableState.value = mutableState.value.copy(error = "Daftar lagu room tidak dapat dimuat")
                return@launch
            }
            val player = controller ?: return@launch
            val remote = sharedListening.remoteTrack(track)
            if (player.currentMediaItem?.mediaId != remote.id.toString()) {
                player.setMediaItem(remote.toMediaItem())
                player.prepare()
            }
            val elapsed = (System.currentTimeMillis() - control.sentAtMs).coerceAtLeast(0L)
            val target = control.positionMs + if (control.isPlaying) elapsed else 0L
            if (kotlin.math.abs(player.currentPosition - target) > 1200L) {
                player.seekTo(target)
            }
            if (control.isPlaying) playbackService?.playWithFadeIn() ?: player.play()
            else playbackService?.pauseWithFadeOut() ?: player.pause()
            mutableState.value = mutableState.value.copy(queueTracks = listOf(remote), currentTrackId = remote.id)
        }
    }

    private fun fetchSharedTrack(address: String, httpPort: Int, trackId: Long): SharedTrack? {
        return try {
            val url = java.net.URL("http://$address:$httpPort/session")
            val text = url.openConnection().apply { connectTimeout = 5000; readTimeout = 5000 }.getInputStream().bufferedReader().use { it.readText() }
            val array = org.json.JSONArray(text)
            for (index in 0 until array.length()) {
                val item = array.getJSONObject(index)
                if (item.optLong("id") == trackId) {
                    return SharedTrack(
                        id = item.optLong("id"),
                        title = item.optString("title", ""),
                        artist = item.optString("artist", ""),
                        album = item.optString("album", ""),
                        durationMs = item.optLong("durationMs", 0L),
                        streamUrl = item.optString("streamUrl", "")
                    )
                }
            }
            null
        } catch (_: Exception) {
            null
        }
    }

    fun playExternalAudio(uri: android.net.Uri) {
        if (controller == null) {
            pendingExternalUri = uri
            return
        }
        viewModelScope.launch {
            val track = withContext(Dispatchers.IO) { readExternalTrack(uri) }
            playExternalTrack(track)
        }
    }

    private fun playExternalTrack(track: AudioTrack) {
        val player = controller ?: return
        setActivePlaylist(null)
        mutableState.value = mutableState.value.copy(
            queueTracks = listOf(track),
            activePlaylistId = null,
            error = null
        )
        player.setMediaItem(track.toMediaItem())
        player.prepare()
        playbackService?.playWithFadeIn() ?: player.play()
    }

    private fun readExternalTrack(uri: android.net.Uri): AudioTrack {
        val context = getApplication<Application>()
        var title = ""
        var artist = ""
        var album = ""
        var durationMs = 0L
        runCatching {
            val retriever = android.media.MediaMetadataRetriever()
            try {
                retriever.setDataSource(context, uri)
                title = retriever.extractMetadata(
                    android.media.MediaMetadataRetriever.METADATA_KEY_TITLE
                ).orEmpty()
                artist = retriever.extractMetadata(
                    android.media.MediaMetadataRetriever.METADATA_KEY_ARTIST
                ).orEmpty()
                album = retriever.extractMetadata(
                    android.media.MediaMetadataRetriever.METADATA_KEY_ALBUM
                ).orEmpty()
                durationMs = retriever.extractMetadata(
                    android.media.MediaMetadataRetriever.METADATA_KEY_DURATION
                )?.toLongOrNull() ?: 0L
            } finally {
                retriever.release()
            }
        }
        if (title.isBlank()) {
            title = queryDisplayName(uri)?.substringBeforeLast('.')?.takeIf { it.isNotBlank() }
                ?: context.getString(R.string.unknown_title)
        }
        if (artist.isBlank()) artist = context.getString(R.string.unknown_artist)
        if (album.isBlank()) album = context.getString(R.string.unknown_album)
        return AudioTrack(
            id = EXTERNAL_TRACK_ID,
            title = title,
            artist = artist,
            album = album,
            durationMs = durationMs,
            uri = uri,
            artworkUri = null
        )
    }

    private fun queryDisplayName(uri: android.net.Uri): String? = runCatching {
        getApplication<Application>().contentResolver.query(
            uri,
            arrayOf(android.provider.OpenableColumns.DISPLAY_NAME),
            null,
            null,
            null
        )?.use { cursor ->
            if (cursor.moveToFirst()) cursor.getString(0) else null
        }
    }.getOrNull()

    fun playTracks(queue: List<AudioTrack>, selectedIndex: Int, playlistId: String? = null) {
        val player = controller ?: return
        if (queue.isEmpty() || selectedIndex !in queue.indices) return
        setActivePlaylist(playlistId)
        mutableState.value = mutableState.value.copy(queueTracks = queue)
        player.setMediaItems(queue.map { it.toMediaItem() }, selectedIndex, 0L)
        player.prepare()
        playbackService?.playWithFadeIn() ?: player.play()
        val queueIds = queue.joinToString(",") { it.id.toString() }
        preferences.edit().putString(KEY_QUEUE_IDS, queueIds).apply()
        persistPlayback()
        broadcastSharedControl()
    }

    fun playQueueTrack(index: Int) {
        val queue = mutableState.value.queueTracks
        if (index in queue.indices) playTracks(queue, index, mutableState.value.activePlaylistId)
    }

    fun togglePlayback() {
        val player = controller ?: return
        if (player.isPlaying || player.playWhenReady) {
            playbackService?.pauseWithFadeOut() ?: player.pause()
        } else if (player.mediaItemCount > 0) {
            playbackService?.playWithFadeIn() ?: player.play()
        }
        broadcastSharedControl()
    }

    fun skipToNext() {
        controller?.let { player ->
            if (player.hasNextMediaItem()) {
                playbackService?.skipWithFade(next = true) ?: player.seekToNextMediaItem()
                persistPlayback()
                broadcastSharedControl()
            }
        }
    }

    fun skipToPrevious() {
        controller?.let { player ->
            playbackService?.skipWithFade(next = false) ?: run {
                if (player.hasPreviousMediaItem()) player.seekToPreviousMediaItem()
                else player.seekTo(0L)
            }
            persistPlayback()
            broadcastSharedControl()
        }
    }

    fun seekTo(positionMs: Long) {
        controller?.seekTo(positionMs.coerceAtLeast(0L))
        persistPlayback()
        broadcastSharedControl()
    }

    fun refreshLibrary() = loadLibrary()

    private fun restorePlaybackIfReady() {
        if (restored || controller == null || mutableState.value.tracks.isEmpty()) return
        if (mutableState.value.queueTracks.any { it.id == EXTERNAL_TRACK_ID }) {
            restored = true
            updateFromPlayer(controller ?: return)
            return
        }
        restored = true
        val tracks = mutableState.value.tracks
        val player = controller ?: return
        val savedActivePlaylistId = preferences.getString(KEY_ACTIVE_PLAYLIST, null)

        if (player.mediaItemCount > 0) {
            val activeQueue = (0 until player.mediaItemCount).mapNotNull { index ->
                val id = player.getMediaItemAt(index).mediaId.toLongOrNull()
                tracks.firstOrNull { it.id == id }
            }
            mutableState.value = mutableState.value.copy(
                queueTracks = activeQueue,
                activePlaylistId = savedActivePlaylistId
            )
            updateFromPlayer(player)
            return
        }

        val savedId = preferences.getLong(KEY_TRACK_ID, INVALID_TRACK_ID)
        val savedQueueIds = preferences.getString(KEY_QUEUE_IDS, null)
            ?.split(",")
            ?.mapNotNull { it.trim().toLongOrNull() }
            .orEmpty()

        val playlistQueue: List<AudioTrack>? = when {
            savedActivePlaylistId == LIKED_PLAYLIST_ID -> {
                val likedTracks = mutableState.value.likedTrackIds.mapNotNull { id -> tracks.firstOrNull { it.id == id } }
                if (likedTracks.isNotEmpty() && (savedId == INVALID_TRACK_ID || likedTracks.any { it.id == savedId })) {
                    likedTracks
                } else null
            }
            savedActivePlaylistId != null -> {
                val playlist = mutableState.value.playlists.firstOrNull { it.id == savedActivePlaylistId }
                val plTracks = playlist?.trackIds?.mapNotNull { id -> tracks.firstOrNull { it.id == id } }
                if (!plTracks.isNullOrEmpty() && (savedId == INVALID_TRACK_ID || plTracks.any { it.id == savedId })) {
                    plTracks
                } else null
            }
            else -> null
        }

        val restoredQueue = playlistQueue ?: run {
            if (savedQueueIds.isNotEmpty()) {
                val mapped = savedQueueIds.mapNotNull { id -> tracks.firstOrNull { it.id == id } }
                if (mapped.isNotEmpty() && (savedId == INVALID_TRACK_ID || mapped.any { it.id == savedId })) {
                    mapped
                } else null
            } else null
        } ?: tracks

        val targetIndex = if (savedId != INVALID_TRACK_ID) {
            restoredQueue.indexOfFirst { it.id == savedId }.takeIf { it >= 0 }
                ?: tracks.indexOfFirst { it.id == savedId }.takeIf { it >= 0 }
                ?: 0
        } else {
            0
        }

        val effectiveQueue = if (targetIndex in restoredQueue.indices) {
            restoredQueue
        } else {
            tracks
        }
        val finalIndex = if (targetIndex in effectiveQueue.indices) targetIndex else 0

        player.repeatMode = preferences.getInt(KEY_REPEAT_MODE, Player.REPEAT_MODE_OFF)
            .coerceIn(Player.REPEAT_MODE_OFF, Player.REPEAT_MODE_ALL)
        player.shuffleModeEnabled = preferences.getBoolean(KEY_SHUFFLE, false)
        player.setMediaItems(
            effectiveQueue.map { it.toMediaItem() },
            finalIndex,
            preferences.getLong(KEY_POSITION, 0L).coerceAtLeast(0L)
        )
        val finalActivePlaylistId = if (effectiveQueue === playlistQueue) savedActivePlaylistId else null
        mutableState.value = mutableState.value.copy(
            queueTracks = effectiveQueue,
            activePlaylistId = finalActivePlaylistId
        )
        player.prepare()
        updateFromPlayer(player)
    }

    private fun startProgressUpdates() {
        progressJob?.cancel()
        progressJob = viewModelScope.launch {
            while (isActive) {
                controller?.let { player ->
                    updateFromPlayer(player)
                    if (System.currentTimeMillis() - lastPersistedAt >= PERSIST_INTERVAL_MS) {
                        persistPlayback()
                    }
                }
                delay(PROGRESS_INTERVAL_MS)
            }
        }
    }

    private fun updateFromPlayer(player: Player) {
        val itemId = player.currentMediaItem?.mediaId?.toLongOrNull()
        val duration = player.duration.takeIf { it >= 0L } ?: 0L
        mutableState.value = mutableState.value.copy(
            isConnected = true,
            isPlaying = player.isPlaying,
            error = if (player.isPlaying) null else mutableState.value.error,
            currentTrackId = itemId,
            positionMs = player.currentPosition.coerceAtLeast(0L),
            durationMs = duration,
            shuffleEnabled = player.shuffleModeEnabled,
            repeatMode = player.repeatMode
        )
    }

    private fun persistPlayback() {
        val player = controller ?: return
        val id = player.currentMediaItem?.mediaId?.toLongOrNull() ?: return
        if (id == EXTERNAL_TRACK_ID) return
        val currentQueue = mutableState.value.queueTracks
        val queueIds = if (currentQueue.isNotEmpty()) {
            currentQueue.joinToString(",") { it.id.toString() }
        } else {
            (0 until player.mediaItemCount).mapNotNull {
                player.getMediaItemAt(it).mediaId.toLongOrNull()?.toString()
            }.joinToString(",")
        }
        val editor = preferences.edit()
            .putLong(KEY_TRACK_ID, id)
            .putLong(KEY_POSITION, player.currentPosition.coerceAtLeast(0L))
            .putInt(KEY_REPEAT_MODE, player.repeatMode)
            .putBoolean(KEY_SHUFFLE, player.shuffleModeEnabled)
        if (queueIds.isNotEmpty()) {
            editor.putString(KEY_QUEUE_IDS, queueIds)
        }
        val activePlaylistId = mutableState.value.activePlaylistId
        if (activePlaylistId != null) {
            editor.putString(KEY_ACTIVE_PLAYLIST, activePlaylistId)
        } else {
            editor.remove(KEY_ACTIVE_PLAYLIST)
        }
        editor.apply()
        lastPersistedAt = System.currentTimeMillis()
    }

    fun checkForUpdates() {
        viewModelScope.launch {
            mutableState.value = mutableState.value.copy(
                updateStatus = UpdateStatus.Checking,
                showUpdateDialog = true
            )
            val result = appUpdater.checkForUpdate()
            mutableState.value = mutableState.value.copy(updateStatus = result)
        }
    }

    fun downloadAndInstallUpdate() {
        val currentStatus = mutableState.value.updateStatus
        val releaseInfo = when (currentStatus) {
            is UpdateStatus.UpdateAvailable -> currentStatus.releaseInfo
            is UpdateStatus.Error -> return
            else -> return
        }

        viewModelScope.launch {
            mutableState.value = mutableState.value.copy(
                updateStatus = UpdateStatus.Downloading(releaseInfo, 0, 0, releaseInfo.fileSize)
            )
            val downloadResult = appUpdater.downloadUpdate(releaseInfo) { progress, downloaded, total ->
                mutableState.value = mutableState.value.copy(
                    updateStatus = UpdateStatus.Downloading(releaseInfo, progress, downloaded, total)
                )
            }

            downloadResult.fold(
                onSuccess = { apkFile ->
                    installApkFile(apkFile, releaseInfo)
                },
                onFailure = { error ->
                    mutableState.value = mutableState.value.copy(
                        updateStatus = UpdateStatus.Error(
                            error.localizedMessage ?: "Gagal mengunduh APK pembaruan."
                        )
                    )
                }
            )
        }
    }

    fun installApkFile(apkFile: java.io.File, releaseInfo: ReleaseInfo? = null) {
        val info = releaseInfo
            ?: (mutableState.value.updateStatus as? UpdateStatus.ReadyToInstall)?.releaseInfo
            ?: (mutableState.value.updateStatus as? UpdateStatus.Downloading)?.releaseInfo
            ?: (mutableState.value.updateStatus as? UpdateStatus.UpdateAvailable)?.releaseInfo
            ?: ReleaseInfo("", "", "", 0L, "")

        when (val installResult = appUpdater.installApk(apkFile)) {
            is InstallResult.Success -> {
                mutableState.value = mutableState.value.copy(
                    updateStatus = UpdateStatus.ReadyToInstall(info, apkFile)
                )
            }
            is InstallResult.PermissionRequired -> {
                mutableState.value = mutableState.value.copy(
                    updateStatus = UpdateStatus.PermissionRequired(apkFile)
                )
            }
            is InstallResult.Error -> {
                mutableState.value = mutableState.value.copy(
                    updateStatus = UpdateStatus.Error(installResult.message)
                )
            }
        }
    }

    fun openUnknownSourcesSettings() {
        appUpdater.openUnknownSourcesSettings()
    }

    fun dismissUpdateDialog() {
        mutableState.value = mutableState.value.copy(showUpdateDialog = false)
    }

    override fun onCleared() {
        persistPlayback()
        sharedListening.stop()
        super.onCleared()
        progressJob?.cancel()
        getApplication<Application>().contentResolver.unregisterContentObserver(libraryObserver)
        if (serviceBound) getApplication<Application>().unbindService(serviceConnection)
        observedEffectsService?.removeAudioEffectsListener(audioEffectsListener)
        observedEffectsService = null
        controller?.removeListener(controllerListener)
        controllerFuture?.let { MediaController.releaseFuture(it) }
        controller = null
    }

    private fun AudioTrack.toMediaItem(): MediaItem =
        MediaItem.Builder()
            .setMediaId(id.toString())
            .setUri(uri)
            .setMediaMetadata(
                MediaMetadata.Builder()
                    .setTitle(title)
                    .setArtist(artist)
                    .setAlbumTitle(album)
                    .setArtworkUri(artworkUri)
                    .build()
            )
            .build()

    companion object {
        private const val PREFERENCES_NAME = "playback_state"
        private const val KEY_TRACK_ID = "track_id"
        private const val KEY_POSITION = "position"
        private const val KEY_REPEAT_MODE = "repeat_mode"
        private const val KEY_SHUFFLE = "shuffle"
        private const val KEY_PLAYER_MODE = "player_mode"
        private const val KEY_PLAYER_SWIPE_ENABLED = "player_swipe_enabled"
        private const val KEY_THEME_CUSTOMIZATION = "theme_customization"
        private const val KEY_PLAYLISTS = "playlists"
        private const val KEY_ACTIVE_PLAYLIST = "active_playlist"
        private const val KEY_QUEUE_IDS = "queue_ids"
        private const val INVALID_TRACK_ID = -1L
        private const val EXTERNAL_TRACK_ID = -2L
        private const val PROGRESS_INTERVAL_MS = 500L
        private const val PERSIST_INTERVAL_MS = 5_000L
    }
}
