package com.bachtiyar.tunertone

import android.graphics.BitmapFactory
import android.net.Uri
import android.app.Activity
import android.content.Context
import android.content.pm.ActivityInfo
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.requiredWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.net.HttpURLConnection
import java.net.URL
import kotlinx.coroutines.withContext
import java.io.IOException

private data class MetadataEdit(
    val track: AudioTrack,
    val title: String,
    val artist: String,
    val album: String,
    val year: Int,
    val artwork: Uri?,
    val genre: String
)

@Composable
fun MusicScreen(
    viewModel: MusicViewModel,
    onRequestLibraryPermission: () -> Unit,
    initiallyHasPermission: Boolean,
    onSaveBluetoothPreset: () -> Unit,
    playerLayout: PlayerLayoutConfig = PlayerLayoutConfig()
) {
    val state by viewModel.state.collectAsState()
    val hasPermission = state.hasLibraryPermission || initiallyHasPermission
    var page by rememberSaveable { mutableStateOf("library") }
    var playerOrigin by rememberSaveable { mutableStateOf("library") }
    var searchQuery by rememberSaveable { mutableStateOf("") }
    var searchFocusRequest by remember { mutableStateOf(0) }
    var searchField by rememberSaveable { mutableStateOf(SearchField.ALL) }
    var searchGenre by rememberSaveable { mutableStateOf<String?>(null) }
    val context = LocalContext.current
    val profilePreferences = remember(context) {
        context.getSharedPreferences("dummy_profile", Context.MODE_PRIVATE)
    }
    var photoUri by remember { mutableStateOf(profilePreferences.getString("photo_uri", null)) }
    val back = {
        page = when (page) {
            "advanced" -> "audio"
            "audio", "theme", "settings" -> "profile"
            "player" -> playerOrigin
            else -> "library"
        }
    }
    var menuTrack by remember { mutableStateOf<AudioTrack?>(null) }
    var menuAction by remember { mutableStateOf<TrackAction?>(null) }
    var pendingEdit by remember { mutableStateOf<MetadataEdit?>(null) }
    var pendingBatchApply by remember { mutableStateOf<List<MetadataFixProposal>>(emptyList()) }
    var pendingBatchRenameFiles by remember { mutableStateOf(false) }
    var savingMetadata by remember { mutableStateOf(false) }
    var savingBatchMetadata by remember { mutableStateOf(false) }
    var showMetadataAutoFixDialog by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    fun showMetadataError(exception: Exception) {
        android.util.Log.e("MusicScreen", "Failed to write metadata", exception)
        val message = when (exception) {
            is MetadataFormatException -> R.string.metadata_format_unsupported
            is MetadataArtworkException -> R.string.metadata_artwork_invalid
            is MetadataRestoreException -> R.string.metadata_restore_failed
            else -> R.string.metadata_failed
        }
        Toast.makeText(context, context.getString(message), Toast.LENGTH_LONG).show()
    }
    suspend fun applyEdit(edit: MetadataEdit) {
        viewModel.updateMetadata(edit.track, edit.title, edit.artist, edit.album, edit.year, edit.artwork, edit.genre)
        Toast.makeText(context, context.getString(R.string.metadata_saved), Toast.LENGTH_SHORT).show()
        if (menuTrack?.id == edit.track.id && menuAction == TrackAction.EDIT_METADATA) {
            menuTrack = null
            menuAction = null
        }
    }
    fun performGrantedEdit(edit: MetadataEdit) {
        scope.launch {
            try {
                applyEdit(edit)
            } catch (exception: kotlinx.coroutines.CancellationException) {
                throw exception
            } catch (exception: Exception) {
                showMetadataError(exception)
            } finally {
                savingMetadata = false
            }
        }
    }
    fun performGrantedBatchApply(proposals: List<MetadataFixProposal>, renameFilesOnApply: Boolean) {
        if (savingBatchMetadata) return
        savingBatchMetadata = true
        scope.launch {
            try {
                val count = viewModel.applyBatchMetadataFixes(
                    proposals = proposals,
                    renameFilesOnApply = renameFilesOnApply
                )
                if (count > 0) {
                    Toast.makeText(context, context.getString(R.string.metadata_autofix_success, count), Toast.LENGTH_SHORT).show()
                    showMetadataAutoFixDialog = false
                } else {
                    Toast.makeText(context, context.getString(R.string.metadata_failed), Toast.LENGTH_SHORT).show()
                }
            } catch (exception: kotlinx.coroutines.CancellationException) {
                throw exception
            } catch (exception: Exception) {
                showMetadataError(exception)
            } finally {
                savingBatchMetadata = false
                pendingBatchApply = emptyList()
                pendingBatchRenameFiles = false
            }
        }
    }
    val writeLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartIntentSenderForResult()
    ) { result ->
        val edit = pendingEdit
        pendingEdit = null
        if (edit != null) {
            if (result.resultCode == Activity.RESULT_OK) {
                performGrantedEdit(edit)
            } else {
                savingMetadata = false
                Toast.makeText(context, context.getString(R.string.metadata_failed), Toast.LENGTH_SHORT).show()
            }
        }
    }
    val batchWriteLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartIntentSenderForResult()
    ) { result ->
        val proposals = pendingBatchApply
        val renameFilesOnApply = pendingBatchRenameFiles
        if (result.resultCode == Activity.RESULT_OK && proposals.isNotEmpty()) {
            performGrantedBatchApply(proposals, renameFilesOnApply)
        } else {
            savingBatchMetadata = false
            pendingBatchApply = emptyList()
            pendingBatchRenameFiles = false
            Toast.makeText(context, context.getString(R.string.metadata_failed), Toast.LENGTH_SHORT).show()
        }
    }
    val legacyWriteLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        val edit = pendingEdit
        pendingEdit = null
        val batch = pendingBatchApply
        val renameFilesOnApply = pendingBatchRenameFiles
        if (granted && edit != null) {
            performGrantedEdit(edit)
        } else if (granted && batch.isNotEmpty()) {
            performGrantedBatchApply(batch, renameFilesOnApply)
        } else {
            savingMetadata = false
            savingBatchMetadata = false
            pendingBatchApply = emptyList()
            pendingBatchRenameFiles = false
            Toast.makeText(context, context.getString(R.string.metadata_failed), Toast.LENGTH_SHORT).show()
        }
    }
    fun saveMetadata(edit: MetadataEdit) {
        if (savingMetadata) return
        savingMetadata = true
        pendingEdit = edit
        if (android.os.Build.VERSION.SDK_INT <= android.os.Build.VERSION_CODES.P &&
            androidx.core.content.ContextCompat.checkSelfPermission(
                context, android.Manifest.permission.WRITE_EXTERNAL_STORAGE
            ) != android.content.pm.PackageManager.PERMISSION_GRANTED
        ) {
            legacyWriteLauncher.launch(android.Manifest.permission.WRITE_EXTERNAL_STORAGE)
            return
        }
        scope.launch {
            try {
                val request = viewModel.createMetadataWriteRequest(edit.track)
                if (request != null) {
                    writeLauncher.launch(IntentSenderRequest.Builder(request).build())
                } else {
                    applyEdit(edit)
                    pendingEdit = null
                    savingMetadata = false
                }
            } catch (exception: kotlinx.coroutines.CancellationException) {
                throw exception
            } catch (exception: Exception) {
                val recoverable = if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.Q) {
                    exception as? android.app.RecoverableSecurityException
                } else null
                if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.Q && recoverable != null) {
                    writeLauncher.launch(
                        IntentSenderRequest.Builder(recoverable.userAction.actionIntent.intentSender).build()
                    )
                } else {
                    pendingEdit = null
                    savingMetadata = false
                    showMetadataError(exception)
                }
            }
        }
    }
    val onTrackAction: (AudioTrack, TrackAction) -> Unit = { track, action ->
        when (action) {
            TrackAction.EXPLORE -> {
                searchQuery = track.artist
                searchField = SearchField.ARTIST
                searchGenre = null
                page = "search"
            }
            TrackAction.OPEN_LOCATION -> openFileLocation(context, track)
            else -> {
                menuTrack = track
                menuAction = action
            }
        }
    }
    val dialogTrack = menuTrack
    if (dialogTrack != null) {
        val dismiss = { menuTrack = null; menuAction = null }
        when (menuAction) {
            TrackAction.ADD_TO_PLAYLIST -> TunerToneTheme(mode = state.themeMode, customization = state.themeCustomization) {
                AddToPlaylistDialog(dialogTrack, state, viewModel, dismiss)
            }
            TrackAction.DETAILS -> TunerToneTheme(mode = state.themeMode, customization = state.themeCustomization) {
                TrackDetailDialog(dialogTrack, dismiss)
            }
            TrackAction.EDIT_METADATA -> TunerToneTheme(mode = state.themeMode, customization = state.themeCustomization) {
                EditMetadataDialog(dialogTrack, saving = savingMetadata, onSave = { title, artist, album, year, artwork, genre ->
                    saveMetadata(MetadataEdit(dialogTrack, title, artist, album, year, artwork, genre))
                }, onDismiss = dismiss)
            }
            else -> dismiss()
        }
    }
    if (showMetadataAutoFixDialog) {
        TunerToneTheme(mode = state.themeMode, customization = state.themeCustomization) {
            MetadataAutoFixDialog(
                state = state,
                onStartScan = { options ->
                    viewModel.startBatchMetadataScan(options)
                },
                onToggleProposal = { index ->
                    viewModel.toggleProposalSelection(index)
                },
                onSelectAll = { selectAll ->
                    viewModel.selectAllProposals(selectAll)
                },
                onApplyFixes = {
                    if (savingBatchMetadata || state.isApplyingMetadataFixes) return@MetadataAutoFixDialog
                    val selected = state.metadataProposals.filter { it.isSelected && it.hasChanges }
                    if (selected.isEmpty()) return@MetadataAutoFixDialog
                    pendingBatchApply = selected
                    pendingBatchRenameFiles = state.metadataRenameFilesOnApply
                    if (android.os.Build.VERSION.SDK_INT <= android.os.Build.VERSION_CODES.P &&
                        androidx.core.content.ContextCompat.checkSelfPermission(
                            context, android.Manifest.permission.WRITE_EXTERNAL_STORAGE
                        ) != android.content.pm.PackageManager.PERMISSION_GRANTED
                    ) {
                        legacyWriteLauncher.launch(android.Manifest.permission.WRITE_EXTERNAL_STORAGE)
                        return@MetadataAutoFixDialog
                    }
                    scope.launch {
                        try {
                            val request = viewModel.createBatchMetadataWriteRequest(selected.map { it.track })
                            if (request != null) {
                                batchWriteLauncher.launch(IntentSenderRequest.Builder(request).build())
                            } else {
                                performGrantedBatchApply(selected, state.metadataRenameFilesOnApply)
                            }
                        } catch (exception: kotlinx.coroutines.CancellationException) {
                            throw exception
                        } catch (exception: Exception) {
                            val recoverable = if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.Q) {
                                exception as? android.app.RecoverableSecurityException
                            } else null
                            if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.Q && recoverable != null) {
                                batchWriteLauncher.launch(
                                    IntentSenderRequest.Builder(recoverable.userAction.actionIntent.intentSender).build()
                                )
                            } else {
                                pendingBatchApply = emptyList()
                                pendingBatchRenameFiles = false
                                savingBatchMetadata = false
                                showMetadataError(exception)
                            }
                        }
                    }
                },
                onDismiss = {
                    viewModel.clearMetadataProposals()
                    pendingBatchApply = emptyList()
                    pendingBatchRenameFiles = false
                    savingBatchMetadata = false
                    showMetadataAutoFixDialog = false
                }
            )
        }
    }
    if (state.showUpdateDialog) {
        TunerToneTheme(mode = state.themeMode, customization = state.themeCustomization) {
            UpdateDialog(
                state = state,
                onDismiss = viewModel::dismissUpdateDialog,
                onCheckAgain = viewModel::checkForUpdates,
                onDownloadAndInstall = viewModel::downloadAndInstallUpdate,
                onInstallApk = { apkFile -> viewModel.installApkFile(apkFile) },
                onOpenSettings = viewModel::openUnknownSourcesSettings
            )
        }
    }
    BackHandler(enabled = page != "library") { back() }
    if (page == "advanced") {
        val activity = context as? Activity
        DisposableEffect(activity) {
            val previousOrientation = activity?.requestedOrientation
            activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE
            onDispose {
                if (previousOrientation != null) activity.requestedOrientation = previousOrientation
            }
        }
    }

    TunerToneTheme(mode = state.themeMode, customization = state.themeCustomization) {
        if (page == "audio") {
            AudioSettingsDialog(
                state = state.audioEffects,
                advancedEnabled = state.advancedEq.enabled,
                viewModel = viewModel,
                onSaveBluetoothPreset = onSaveBluetoothPreset,
                onAdvanced = { page = "advanced" },
                onDismiss = back
            )
        } else if (page == "advanced") {
            AdvancedEqualizerPage(state.advancedEq, state.audioEffects.error, viewModel, back)
        } else if (page == "theme") {
            ThemeCustomizationPage(
                themeMode = state.themeMode,
                onThemeMode = viewModel::setThemeMode,
                customization = state.themeCustomization,
                onCustomizationChange = viewModel::setThemeCustomization,
                onExportTheme = viewModel::exportThemeCustomization,
                onImportTheme = viewModel::importThemeCustomization,
                onBack = back
            )
        } else Scaffold(
            modifier = Modifier.fillMaxSize().background(tunerBackground()),
            containerColor = Color.Transparent,
            contentColor = MaterialTheme.colorScheme.onBackground,
            bottomBar = {
                Column(modifier = Modifier.navigationBarsPadding()) {
                    if (page != "player" && state.currentTrackId != null) {
                        MiniPlayer(state, onTogglePlayback = viewModel::togglePlayback, onOpen = {
                            playerOrigin = page
                            page = "player"
                        })
                    }
                    PlayerNavigation(
                        page = page,
                        photoUri = photoUri,
                        onNavigate = { destination ->
                            if (destination == "player" && page != "player") playerOrigin = page
                            if (destination == "search") searchFocusRequest++
                            page = destination
                        }
                    )
                }
            }
        ) { innerPadding ->
            if (page == "profile" || page == "settings") {
                Box(Modifier.padding(innerPadding)) {
                    ProfileDialog(
                        currentTrack = state.tracks.firstOrNull { it.id == state.currentTrackId },
                        isPlaying = state.isPlaying,
                        onAudio = { page = "audio" },
                        onMetadataAutoFix = { showMetadataAutoFixDialog = true },
                        onTheme = { page = "theme" },
                        playerSwipeEnabled = state.playerSwipeEnabled,
                        onPlayerSwipeEnabled = viewModel::setPlayerSwipeEnabled,
                        playerMode = state.playerMode,
                        onPlayerMode = viewModel::setPlayerMode,
                        themeMode = state.themeMode,
                        onThemeMode = viewModel::setThemeMode,
                        themeCustomization = state.themeCustomization,
                        onThemeCustomization = viewModel::setThemeCustomization,
                        onExportTheme = viewModel::exportThemeCustomization,
                        onImportTheme = viewModel::importThemeCustomization,
                        onCheckUpdate = viewModel::checkForUpdates,
                        photoUri = photoUri,
                        onPhotoChanged = {
                            photoUri = it
                            profilePreferences.edit().putString("photo_uri", it).apply()
                        }
                    )
                }
            } else if (page == "friends") {
                FriendsPage(
                    state = state,
                    viewModel = viewModel,
                    photoUri = photoUri,
                    modifier = Modifier.padding(innerPadding)
                )
            } else if (page == "player") {
                FullPlayer(
                    state = state,
                    viewModel = viewModel,
                    onAddToPlaylist = { onTrackAction(it, TrackAction.ADD_TO_PLAYLIST) },
                    layoutConfig = playerLayout,
                    modifier = Modifier.padding(innerPadding)
                )
            } else if (!hasPermission) {
                PermissionPrompt(
                    modifier = Modifier.padding(innerPadding),
                    onRequestPermission = onRequestLibraryPermission,
                    onSettings = { page = "profile" }
                )
            } else if (page == "playlist") {
                PlaylistPage(state = state, viewModel = viewModel, modifier = Modifier.padding(innerPadding))
            } else if (page == "search") {
                SearchPage(
                    onTrackAction = onTrackAction,
                    focusRequest = searchFocusRequest,
                    state = state,
                    viewModel = viewModel,
                    query = searchQuery,
                    onQueryChange = { searchQuery = it },
                    field = searchField,
                    onFieldChange = { searchField = it },
                    genre = searchGenre,
                    onGenreChange = { searchGenre = it },
                    modifier = Modifier.padding(innerPadding)
                )
            } else {
                val availableGenres = remember(state.tracks) {
                    state.tracks.mapNotNull { it.genre?.trim()?.takeIf(String::isNotEmpty) }
                        .distinct()
                        .sortedBy { it.lowercase() }
                }
                LaunchedEffect(availableGenres, state.selectedGenre) {
                    if (state.selectedGenre != null && state.selectedGenre !in availableGenres) {
                        viewModel.setSelectedGenre(null)
                    }
                }
                val visibleTracks = remember(state.tracks, state.sortMode, state.selectedGenre) {
                    val matching = if (state.selectedGenre == null) {
                        state.tracks
                    } else {
                        state.tracks.filter {
                            it.genre?.trim()?.equals(state.selectedGenre, ignoreCase = true) == true
                        }
                    }
                    when (state.sortMode) {
                        SortMode.TITLE -> matching.sortedBy { it.title.lowercase() }
                        SortMode.ARTIST -> matching.sortedBy { it.artist.lowercase() }
                        SortMode.ALBUM -> matching.sortedBy { it.album.lowercase() }
                        SortMode.GENRE -> matching.sortedWith(
                            compareBy<AudioTrack> { it.genre.isNullOrBlank() }
                                .thenBy { it.genre.orEmpty().lowercase() }
                                .thenBy { it.title.lowercase() }
                        )
                    }
                }

                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                        .padding(horizontal = 20.dp)
                ) {
                    LibraryHeader(
                        viewModel = viewModel,
                        state = state,
                        availableGenres = availableGenres,
                        showLibraryControls = page == "library"
                    )
                    if (page != "playlist") LibraryTabs(state.selectedTab, viewModel::setSelectedTab)
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(top = 8.dp, bottom = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = when {
                                page == "playlist" || state.showLiked -> stringResource(R.string.liked_playlist)
                                state.showQueue -> stringResource(R.string.queue)
                                else -> stringResource(R.string.library_collection)
                            },
                            modifier = Modifier.weight(1f),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            stringResource(R.string.track_count, when {
                                page == "playlist" || state.showLiked -> visibleTracks.count { it.id in state.likedTrackIds }
                                state.showQueue -> state.queueTracks.size
                                else -> visibleTracks.size
                            }),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            style = MaterialTheme.typography.labelMedium
                        )
                    }
                    if (state.isLoading) {
                        Text(
                            text = stringResource(R.string.loading_library),
                            modifier = Modifier.padding(vertical = 18.dp),
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
                    if (state.error != null) {
                        Text(
                            text = state.error.orEmpty(),
                            color = MaterialTheme.colorScheme.error,
                            modifier = Modifier.padding(vertical = 8.dp)
                        )
                    }

                    val contentTracks = when {
                        page == "playlist" -> visibleTracks.filter { it.id in state.likedTrackIds }
                        state.showQueue -> state.queueTracks
                        state.showLiked -> visibleTracks.filter { it.id in state.likedTrackIds }
                        else -> visibleTracks
                    }
                    if (page == "playlist" && contentTracks.isEmpty()) {
                        Text(
                            text = stringResource(R.string.liked_playlist_empty),
                            modifier = Modifier.weight(1f).padding(vertical = 20.dp),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else LibraryContent(
                        modifier = Modifier.weight(1f),
                        tracks = contentTracks,
                        selectedTab = if (page == "playlist" || state.showQueue || state.showLiked) LibraryTab.SONGS else state.selectedTab,
                        likedTrackIds = state.likedTrackIds,
                        customization = state.themeCustomization,
                        onToggleLike = viewModel::toggleLike,
                        onTrackAction = onTrackAction,
                        onPlayTrack = { track ->
                            if (state.showQueue && page != "playlist") {
                                viewModel.playQueueTrack(state.queueTracks.indexOf(track))
                            } else {
                                val trackIndex = contentTracks.indexOf(track)
                                if (trackIndex >= 0) {
                                    val playlistId = if (state.showLiked) LIKED_PLAYLIST_ID else null
                                    viewModel.playTracks(contentTracks, trackIndex, playlistId)
                                }
                            }
                        },
                        onPlayGroup = { groupTracks ->
                            viewModel.playTracks(groupTracks, 0)
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun PermissionPrompt(
    modifier: Modifier = Modifier,
    onRequestPermission: () -> Unit,
    onSettings: () -> Unit
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(28.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = stringResource(R.string.permission_title),
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.SemiBold
        )
        Spacer(Modifier.height(12.dp))
        Text(
            text = stringResource(R.string.permission_description),
            style = MaterialTheme.typography.bodyLarge
        )
        Spacer(Modifier.height(20.dp))
        Button(onClick = onRequestPermission) {
            Text(stringResource(R.string.grant_audio_permission))
        }
        TextButton(onClick = onSettings) { Text(stringResource(R.string.settings)) }
    }
}

@Composable
private fun LibraryHeader(
    viewModel: MusicViewModel,
    state: MusicUiState,
    availableGenres: List<String>,
    showLibraryControls: Boolean
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 12.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Image(
            painter = painterResource(R.drawable.tuner_icon),
            contentDescription = null,
            contentScale = ContentScale.Fit,
            modifier = Modifier.size(44.dp).neumorphic(15.dp)
                .clip(RoundedCornerShape(15.dp))
        )
        Column(modifier = Modifier.weight(1f).padding(start = 12.dp)) {
            Text(
                text = stringResource(R.string.app_name),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = stringResource(R.string.library_subtitle),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
    if (showLibraryControls) Row(
        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        FilterChip(
            selected = state.showQueue,
            onClick = viewModel::toggleQueue,
            enabled = state.queueTracks.isNotEmpty(),
            label = { Text(if (state.showQueue) stringResource(R.string.library_title) else stringResource(R.string.queue)) }
        )
        FilterChip(
            selected = state.showLiked,
            onClick = viewModel::toggleLikedPlaylist,
            label = { Text(stringResource(R.string.liked_playlist)) },
            leadingIcon = { Text("♥") }
        )
        val sortLabel = when (state.sortMode) {
            SortMode.TITLE -> R.string.sort_title
            SortMode.ARTIST -> R.string.sort_artist
            SortMode.ALBUM -> R.string.sort_album
            SortMode.GENRE -> R.string.sort_genre
        }
        FilterChip(
            selected = false,
            onClick = {
                val modes = SortMode.entries
                viewModel.setSortMode(modes[(modes.indexOf(state.sortMode) + 1) % modes.size])
            },
            label = { Text(stringResource(R.string.sort_by) + ": " + stringResource(sortLabel)) }
        )
        var genreMenuExpanded by remember { mutableStateOf(false) }
        Box {
            FilterChip(
                selected = state.selectedGenre != null,
                onClick = { genreMenuExpanded = true },
                label = {
                    Text(
                        if (state.selectedGenre != null) {
                            stringResource(R.string.genre_filter_label, state.selectedGenre)
                        } else {
                            stringResource(R.string.genre)
                        }
                    )
                }
            )
            DropdownMenu(expanded = genreMenuExpanded, onDismissRequest = { genreMenuExpanded = false }) {
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.all_genres)) },
                    onClick = {
                        viewModel.setSelectedGenre(null)
                        genreMenuExpanded = false
                    }
                )
                if (availableGenres.isEmpty()) {
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.genre_unavailable)) },
                        enabled = false,
                        onClick = {}
                    )
                } else {
                    availableGenres.forEach { genreName ->
                        DropdownMenuItem(
                            text = { Text(genreName) },
                            onClick = {
                                viewModel.setSelectedGenre(genreName)
                                genreMenuExpanded = false
                            }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun LibraryTabs(selectedTab: LibraryTab, onSelect: (LibraryTab) -> Unit) {
    val tabs = LibraryTab.entries
    Row(
        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        tabs.forEach { tab ->
            val label = when (tab) {
                LibraryTab.SONGS -> R.string.songs
                LibraryTab.ALBUMS -> R.string.albums
                LibraryTab.ARTISTS -> R.string.artists
                LibraryTab.GENRES -> R.string.genre
            }
            FilterChip(
                selected = tab == selectedTab,
                onClick = { onSelect(tab) },
                label = { Text(stringResource(label)) }
            )
        }
    }
}

@Composable
private fun LibraryContent(
    modifier: Modifier = Modifier,
    tracks: List<AudioTrack>,
    selectedTab: LibraryTab,
    likedTrackIds: Set<Long>,
    customization: ThemeCustomization,
    onToggleLike: (Long) -> Unit,
    onTrackAction: (AudioTrack, TrackAction) -> Unit,
    onPlayTrack: (AudioTrack) -> Unit,
    onPlayGroup: (List<AudioTrack>) -> Unit
) {
    if (tracks.isEmpty()) {
        Text(
            text = stringResource(R.string.no_tracks),
            modifier = modifier.padding(vertical = 20.dp),
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        return
    }
    val unknownGenreLabel = stringResource(R.string.genre_unknown)
    when (selectedTab) {
        LibraryTab.SONGS -> LazyColumn(
            modifier = modifier,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(tracks, key = { it.id }) { track ->
                TrackRow(
                    track = track,
                    liked = track.id in likedTrackIds,
                    customization = customization,
                    onToggleLike = { onToggleLike(track.id) },
                    onAction = { onTrackAction(track, it) },
                    onClick = { onPlayTrack(track) }
                )
            }
        }
        LibraryTab.ALBUMS -> GroupedLibrary(
            modifier = modifier,
            tracks = tracks,
            groupBy = AudioTrack::album,
            onClick = onPlayGroup
        )
        LibraryTab.ARTISTS -> GroupedLibrary(
            modifier = modifier,
            tracks = tracks,
            groupBy = AudioTrack::artist,
            onClick = onPlayGroup
        )
        LibraryTab.GENRES -> GroupedLibrary(
            modifier = modifier,
            tracks = tracks,
            groupBy = { it.genre?.trim()?.takeIf(String::isNotEmpty) ?: unknownGenreLabel },
            onClick = onPlayGroup
        )
    }
}

@Composable
private fun GroupedLibrary(
    modifier: Modifier,
    tracks: List<AudioTrack>,
    groupBy: (AudioTrack) -> String,
    onClick: (List<AudioTrack>) -> Unit
) {
    val groups = tracks.groupBy(groupBy).entries.sortedBy { it.key.lowercase() }
    LazyColumn(modifier = modifier, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        items(groups, key = { it.key }) { (name, groupTracks) ->
            TextButton(
                modifier = Modifier.fillMaxWidth(),
                onClick = { onClick(groupTracks) }
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.Start
                ) {
                    Text(name, fontWeight = FontWeight.SemiBold)
                    Text(
                        text = stringResource(R.string.track_count, groupTracks.size),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
private fun TrackRow(
    track: AudioTrack,
    liked: Boolean,
    customization: ThemeCustomization,
    onToggleLike: () -> Unit,
    onAction: (TrackAction) -> Unit,
    onClick: () -> Unit
) {
    ComponentCard(
        style = customization.trackCard,
        modifier = Modifier.fillMaxWidth().padding(horizontal = 2.dp, vertical = 2.dp),
        onClick = onClick
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(start = 10.dp, end = 4.dp, top = 6.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            ArtworkImage(
                uri = track.artworkUri,
                modifier = Modifier.size(52.dp).clip(RoundedCornerShape(12.dp)),
                fallbackLabel = track.title.take(1).uppercase()
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = track.title,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    fontWeight = FontWeight.SemiBold,
                    color = customization.trackCard.textColorHex.toComposeColorOr(MaterialTheme.colorScheme.onSurface)
                )
                Text(
                    text = track.artist,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    style = MaterialTheme.typography.bodySmall,
                    color = customization.trackCard.subtextColorHex.toComposeColorOr(MaterialTheme.colorScheme.onSurfaceVariant)
                )
            }
            Text(
                text = formatDuration(track.durationMs),
                style = MaterialTheme.typography.labelSmall,
                color = customization.trackCard.subtextColorHex.toComposeColorOr(MaterialTheme.colorScheme.onSurfaceVariant)
            )
            val likeDescription = stringResource(if (liked) R.string.unlike_song else R.string.like_song)
            IconButton(onClick = onToggleLike, modifier = Modifier.semantics {
                contentDescription = likeDescription
            }) {
                Text(if (liked) "♥" else "♡", color = if (liked) customization.trackCard.accentColorHex.toComposeColorOr(MaterialTheme.colorScheme.primary) else customization.trackCard.subtextColorHex.toComposeColorOr(MaterialTheme.colorScheme.onSurfaceVariant))
            }
            val moreDescription = stringResource(R.string.more_options)
            Box(Modifier.semantics { contentDescription = moreDescription }) {
                TrackMenuButton(onAction)
            }
        }
    }
}

@Composable
private fun PlayerModeSelector(mode: PlayerMode, onSelect: (PlayerMode) -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    val label = mode.labelRes()
    Box {
        TextButton(onClick = { expanded = true }) {
            Text(stringResource(R.string.player_mode_selected, stringResource(label)), style = MaterialTheme.typography.labelSmall)
        }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            PlayerMode.entries.forEach { option ->
                val optionLabel = option.labelRes()
                DropdownMenuItem(text = { Text(stringResource(optionLabel)) }, onClick = {
                    onSelect(option)
                    expanded = false
                })
            }
        }
    }
}

@Composable
fun ProfileAvatar(photoUri: String?, modifier: Modifier = Modifier) {
    ArtworkImage(
        uri = photoUri?.let(Uri::parse),
        modifier = modifier.clip(CircleShape),
        fallbackLabel = "◉",
        isTrackArtwork = false
    )
}

private fun PlayerMode.next(): PlayerMode {
    val modes = PlayerMode.entries
    return modes[(modes.indexOf(this) + 1) % modes.size]
}

private fun PlayerMode.previous(): PlayerMode {
    val modes = PlayerMode.entries
    val index = (modes.indexOf(this) - 1).let { if (it < 0) modes.lastIndex else it }
    return modes[index]
}

private fun PlayerMode.labelRes(): Int = when (this) {
    PlayerMode.TURNTABLE -> R.string.player_mode_turntable
    PlayerMode.CARD -> R.string.player_mode_card
    PlayerMode.WAVE -> R.string.player_mode_wave
    PlayerMode.WAVE_STACK -> R.string.player_mode_wave_stack
    PlayerMode.WAVE_MIRROR -> R.string.player_mode_wave_mirror
    PlayerMode.WAVE_RIBBON -> R.string.player_mode_wave_ribbon
    PlayerMode.WAVE_LINE -> R.string.player_mode_wave_line
    PlayerMode.WAVE_DOTTED -> R.string.player_mode_wave_dotted
    PlayerMode.WAVE_PARTICLE -> R.string.player_mode_wave_particle
    PlayerMode.WAVE_FILL -> R.string.player_mode_wave_fill
    PlayerMode.VU -> R.string.player_mode_vu
    PlayerMode.BAR -> R.string.player_mode_bar
}

private fun PlayerMode.toUltraMp3Style(): UltraMp3Style = when (this) {
    PlayerMode.WAVE -> UltraMp3Style.WAVE
    PlayerMode.WAVE_STACK -> UltraMp3Style.WAVE_STACK
    PlayerMode.WAVE_MIRROR -> UltraMp3Style.WAVE_MIRROR
    PlayerMode.WAVE_RIBBON -> UltraMp3Style.WAVE_RIBBON
    PlayerMode.WAVE_LINE -> UltraMp3Style.WAVE_LINE
    PlayerMode.WAVE_DOTTED -> UltraMp3Style.WAVE_DOTTED
    PlayerMode.WAVE_PARTICLE -> UltraMp3Style.WAVE_PARTICLE
    PlayerMode.WAVE_FILL -> UltraMp3Style.WAVE_FILL
    PlayerMode.VU -> UltraMp3Style.VU
    PlayerMode.BAR -> UltraMp3Style.BAR
    PlayerMode.TURNTABLE, PlayerMode.CARD -> UltraMp3Style.BAR
}

private enum class SearchField { ALL, TITLE, ARTIST, ALBUM, GENRE }

@Composable
private fun SearchPage(
    onTrackAction: (AudioTrack, TrackAction) -> Unit,
    focusRequest: Int,
    state: MusicUiState,
    viewModel: MusicViewModel,
    query: String,
    onQueryChange: (String) -> Unit,
    field: SearchField,
    onFieldChange: (SearchField) -> Unit,
    genre: String?,
    onGenreChange: (String?) -> Unit,
    modifier: Modifier = Modifier
) {
    val focusRequester = remember { FocusRequester() }
    val keyboard = LocalSoftwareKeyboardController.current
    var searchValue by remember { mutableStateOf(TextFieldValue(query, TextRange(query.length))) }
    val displayedValue = if (searchValue.text == query) searchValue
        else TextFieldValue(query, TextRange(query.length))
    LaunchedEffect(focusRequest) {
        if (focusRequest > 0) {
            searchValue = TextFieldValue(query, TextRange(0, query.length))
            focusRequester.requestFocus()
            keyboard?.show()
        }
    }
    val genres = remember(state.tracks) {
        state.tracks.mapNotNull { it.genre }.distinct().sortedBy { it.lowercase() }
    }
    LaunchedEffect(genres, genre) {
        if (genre != null && genre !in genres) onGenreChange(null)
    }
    val results = remember(state.tracks, query, field, genre) {
        state.tracks.filter { track ->
            val matchesGenre = genre == null || track.genre == genre
            val matchesText = query.isBlank() || when (field) {
                SearchField.ALL -> listOf(track.title, track.artist, track.album, track.genre.orEmpty())
                    .any { it.contains(query, ignoreCase = true) }
                SearchField.TITLE -> track.title.contains(query, ignoreCase = true)
                SearchField.ARTIST -> track.artist.contains(query, ignoreCase = true)
                SearchField.ALBUM -> track.album.contains(query, ignoreCase = true)
                SearchField.GENRE -> track.genre?.contains(query, ignoreCase = true) == true
            }
            matchesGenre && matchesText
        }.sortedBy { it.title.lowercase() }
    }
    Column(modifier.fillMaxSize().padding(horizontal = 20.dp)) {
        Text(
            stringResource(R.string.search_title),
            modifier = Modifier.padding(top = 16.dp, bottom = 12.dp),
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold
        )
        OutlinedTextField(
            value = displayedValue,
            onValueChange = {
                searchValue = it
                if (it.text != query) onQueryChange(it.text)
            },
            modifier = Modifier.fillMaxWidth().focusRequester(focusRequester),
            singleLine = true,
            label = { Text(stringResource(R.string.search_music_hint)) },
            trailingIcon = {
                if (query.isNotEmpty()) {
                    val clearDescription = stringResource(R.string.clear_search)
                    IconButton(
                        onClick = {
                            searchValue = TextFieldValue("")
                            onQueryChange("")
                            focusRequester.requestFocus()
                            keyboard?.show()
                        },
                        modifier = Modifier.semantics { contentDescription = clearDescription }
                    ) { Text("×", fontSize = 24.sp) }
                }
            },
            shape = MaterialTheme.shapes.large
        )
        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            SearchField.entries.forEach { option ->
                val label = when (option) {
                    SearchField.ALL -> R.string.search_all
                    SearchField.TITLE -> R.string.songs
                    SearchField.ARTIST -> R.string.artists
                    SearchField.ALBUM -> R.string.albums
                    SearchField.GENRE -> R.string.genre
                }
                FilterChip(
                    selected = field == option,
                    onClick = { onFieldChange(option) },
                    label = { Text(stringResource(label)) }
                )
            }
        }
        if (genres.isNotEmpty()) {
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilterChip(
                    selected = genre == null,
                    onClick = { onGenreChange(null) },
                    label = { Text(stringResource(R.string.all_genres)) }
                )
                genres.forEach { item ->
                    FilterChip(
                        selected = genre == item,
                        onClick = { onGenreChange(item) },
                        label = { Text(item) }
                    )
                }
            }
        } else {
            Text(
                stringResource(R.string.genre_unavailable),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Text(
            stringResource(R.string.track_count, results.size),
            modifier = Modifier.padding(vertical = 8.dp),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        state.error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
        LibraryContent(
            modifier = Modifier.weight(1f),
            tracks = results,
            selectedTab = LibraryTab.SONGS,
            likedTrackIds = state.likedTrackIds,
            customization = state.themeCustomization,
            onToggleLike = viewModel::toggleLike,
            onTrackAction = onTrackAction,
            onPlayTrack = { track -> viewModel.playTracks(results, results.indexOf(track)) },
            onPlayGroup = { tracks -> viewModel.playTracks(tracks, 0) }
        )
    }
}

@Composable
private fun MiniPlayer(state: MusicUiState, onOpen: () -> Unit, onTogglePlayback: () -> Unit) {
    val track = state.tracks.firstOrNull { it.id == state.currentTrackId }
    Surface(
        onClick = onOpen,
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 5.dp).neumorphic(LocalThemeRuntimeTokens.current.cardCornerRadius),
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surfaceVariant
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            ArtworkImage(
                uri = track?.artworkUri,
                modifier = Modifier.size(42.dp).clip(MaterialTheme.shapes.small),
                fallbackLabel = track?.title?.take(1)?.uppercase() ?: "♫"
            )
            Column(Modifier.weight(1f)) {
                Text(
                    track?.title ?: stringResource(R.string.nothing_playing),
                    maxLines = 1, overflow = TextOverflow.Ellipsis,
                    style = MaterialTheme.typography.titleSmall
                )
                Text(
                    track?.artist.orEmpty(), maxLines = 1, overflow = TextOverflow.Ellipsis,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodySmall
                )
            }
            val description = stringResource(if (state.isPlaying) R.string.pause else R.string.play)
            IconButton(
                onClick = onTogglePlayback,
                enabled = state.isConnected && state.currentTrackId != null,
                modifier = Modifier.semantics { contentDescription = description }
            ) {
                Text(if (state.isPlaying) "Ⅱ" else "▶", color = MaterialTheme.colorScheme.onSurface, fontSize = 20.sp)
            }
        }
    }
}

@Composable
private fun PlayerNavigation(
    page: String,
    photoUri: String?,
    onNavigate: (String) -> Unit
) {
    Surface(color = Color.Transparent, modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp)
                .neumorphic(24.dp).background(MaterialTheme.colorScheme.surface, RoundedCornerShape(24.dp))
                .padding(horizontal = 4.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceEvenly
        ) {
            NavigationItem(
                modifier = Modifier.weight(1f), selected = page == "player",
                label = stringResource(R.string.nav_now_playing), symbol = "♫",
                onClick = { onNavigate("player") }
            )
            NavigationItem(
                modifier = Modifier.weight(1f), selected = page == "library",
                label = stringResource(R.string.nav_library), symbol = "▤",
                onClick = { onNavigate("library") }
            )
            NavigationItem(
                modifier = Modifier.weight(1f), selected = page == "search",
                label = stringResource(R.string.nav_search), symbol = "⌕",
                onClick = { onNavigate("search") }
            )
            NavigationItem(
                modifier = Modifier.weight(1f), selected = page == "playlist",
                label = stringResource(R.string.nav_playlist), symbol = "♥",
                onClick = { onNavigate("playlist") }
            )
            NavigationItem(
                modifier = Modifier.weight(1f), selected = page == "friends",
                label = stringResource(R.string.nav_friends), symbol = "☻",
                onClick = { onNavigate("friends") }
            )
            NavigationItem(
                modifier = Modifier.weight(1f), selected = page == "profile",
                label = stringResource(R.string.nav_profile), photoUri = photoUri,
                onClick = { onNavigate("profile") }
            )
        }
    }
}

@Composable
private fun NavigationItem(
    modifier: Modifier,
    selected: Boolean,
    label: String,
    symbol: String = "",
    photoUri: String? = null,
    onClick: () -> Unit
) {
    Column(
        modifier = modifier.defaultMinSize(minHeight = 56.dp)
            .clickable(onClick = onClick).padding(vertical = 3.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            Modifier.size(28.dp).background(
                if (selected) MaterialTheme.colorScheme.primaryContainer else Color.Transparent,
                CircleShape
            ),
            contentAlignment = Alignment.Center
        ) {
            if (symbol.isEmpty()) {
                ProfileAvatar(photoUri, Modifier.size(24.dp))
            } else {
                Text(symbol, fontSize = 20.sp, color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        Text(
            label, maxLines = 1, style = MaterialTheme.typography.labelSmall,
            color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun FullPlayer(
    state: MusicUiState,
    viewModel: MusicViewModel,
    onAddToPlaylist: (AudioTrack) -> Unit,
    layoutConfig: PlayerLayoutConfig,
    modifier: Modifier = Modifier
) {
    val currentTrack = state.tracks.firstOrNull { it.id == state.currentTrackId }
    var sliderValue by remember(state.currentTrackId) { mutableFloatStateOf(state.positionMs.toFloat()) }
    var isSeeking by remember { mutableStateOf(false) }
    LaunchedEffect(state.positionMs, state.currentTrackId, isSeeking) {
        if (!isSeeking) sliderValue = state.positionMs.toFloat()
    }

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
    val availableHeight = maxHeight
    val artSize = minOf(maxWidth - 32.dp, maxHeight * 0.48f, 420.dp).coerceAtLeast(140.dp)
    val artworkRadius = LocalThemeRuntimeTokens.current.cardCornerRadius
    val artworkShape = RoundedCornerShape(artworkRadius)
    var swipeDrag by remember { mutableFloatStateOf(0f) }
    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState())
            .defaultMinSize(minHeight = availableHeight)
            .pointerInput(state.playerSwipeEnabled, state.playerMode) {
                if (!state.playerSwipeEnabled) return@pointerInput
                detectHorizontalDragGestures(
                    onHorizontalDrag = { _, dragAmount -> swipeDrag += dragAmount },
                    onDragEnd = {
                        if (swipeDrag > 90f) viewModel.setPlayerMode(state.playerMode.previous())
                        else if (swipeDrag < -90f) viewModel.setPlayerMode(state.playerMode.next())
                        swipeDrag = 0f
                    },
                    onDragCancel = { swipeDrag = 0f }
                )
            }
            .padding(horizontal = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Spacer(Modifier.weight(1f))
        }
        Spacer(Modifier.weight(0.65f, fill = true))
        if (PlayerSlot.ARTWORK in layoutConfig.slots) Box(
            modifier = Modifier.fillMaxWidth(),
            contentAlignment = Alignment.Center
        ) {
            Box(
                Modifier.size(artSize).neumorphic(artworkRadius)
                    .clip(artworkShape)
                    .background(MaterialTheme.colorScheme.surface),
                contentAlignment = Alignment.Center
            ) {
                when (state.playerMode) {
                    PlayerMode.TURNTABLE -> if (currentTrack != null) {
                        TurntableArtwork(currentTrack, state.isPlaying, Modifier.fillMaxSize().padding(10.dp))
                    } else {
                        ArtworkImage(null, Modifier.fillMaxSize().clip(CircleShape), "♫")
                    }
                    PlayerMode.CARD -> ArtworkImage(
                        currentTrack?.artworkUri,
                        Modifier.fillMaxSize(),
                        currentTrack?.title?.take(1)?.uppercase() ?: "♫"
                    )
                    PlayerMode.WAVE,
                    PlayerMode.WAVE_STACK,
                    PlayerMode.WAVE_MIRROR,
                    PlayerMode.WAVE_RIBBON,
                    PlayerMode.WAVE_LINE,
                    PlayerMode.WAVE_DOTTED,
                    PlayerMode.WAVE_PARTICLE,
                    PlayerMode.WAVE_FILL -> SpectrumVisualizer(
                        spectrum = state.audioEffects.spectrum,
                        waveform = state.audioEffects.waveform,
                        available = state.audioEffects.visualizerAvailable,
                        isPlaying = state.isPlaying,
                        audioFormatLabel = state.audioEffects.sourceSampleRateHz?.let { "${it / 1000}kHz" },
                        style = state.playerMode.toUltraMp3Style(),
                        modifier = Modifier.fillMaxSize()
                    )
                    PlayerMode.VU -> SpectrumVisualizer(
                        spectrum = state.audioEffects.spectrum,
                        waveform = state.audioEffects.waveform,
                        available = state.audioEffects.visualizerAvailable,
                        isPlaying = state.isPlaying,
                        audioFormatLabel = state.audioEffects.sourceSampleRateHz?.let { "${it / 1000}kHz" },
                        style = UltraMp3Style.VU,
                        modifier = Modifier.fillMaxSize()
                    )
                    PlayerMode.BAR -> SpectrumVisualizer(
                        spectrum = state.audioEffects.spectrum,
                        waveform = state.audioEffects.waveform,
                        available = state.audioEffects.visualizerAvailable,
                        isPlaying = state.isPlaying,
                        audioFormatLabel = state.audioEffects.sourceSampleRateHz?.let { "${it / 1000}kHz" },
                        style = UltraMp3Style.BAR,
                        modifier = Modifier.fillMaxSize()
                    )
                }
            }
        }
        Spacer(Modifier.weight(0.8f, fill = true))
        if (PlayerSlot.TRACK_INFO in layoutConfig.slots) Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.weight(1f)) { TrackInfo(currentTrack) }
            if (currentTrack != null) {
                val addDescription = stringResource(R.string.add_to_playlist)
                IconButton(
                    onClick = { onAddToPlaylist(currentTrack) },
                    modifier = Modifier.semantics { contentDescription = addDescription }
                ) {
                    Text("＋", fontSize = 25.sp, color = MaterialTheme.colorScheme.primary)
                }
                val liked = currentTrack.id in state.likedTrackIds
                val description = stringResource(if (liked) R.string.unlike_song else R.string.like_song)
                IconButton(
                    onClick = { viewModel.toggleLike(currentTrack.id) },
                    modifier = Modifier.semantics { contentDescription = description }
                ) {
                    Text(if (liked) "♥" else "♡", fontSize = 25.sp, color = MaterialTheme.colorScheme.primary)
                }
            }
        }
        if (PlayerSlot.SEEK_BAR in layoutConfig.slots) PlaybackSeekBar(
            state, viewModel, sliderValue,
            onSliderValueChange = { sliderValue = it },
            onSeekingChange = { isSeeking = it }
        )
        Spacer(Modifier.height(12.dp))
        if (PlayerSlot.PLAYBACK_CONTROLS in layoutConfig.slots) {
            PlaybackControls(state, viewModel, includeOptions = PlayerSlot.PLAYBACK_OPTIONS in layoutConfig.slots)
        } else if (PlayerSlot.PLAYBACK_OPTIONS in layoutConfig.slots) {
            PlaybackOptions(state, viewModel)
        }
        state.error?.let {
            Text(it, color = MaterialTheme.colorScheme.error, modifier = Modifier.padding(top = 12.dp))
        }
        Spacer(Modifier.height(16.dp))
    }
    }
}

@Composable
private fun NowPlayingPanel(
    state: MusicUiState,
    viewModel: MusicViewModel,
    layoutConfig: PlayerLayoutConfig = PlayerLayoutConfig()
) {
    val currentTrack = state.tracks.firstOrNull { it.id == state.currentTrackId }
    var sliderValue by remember(state.currentTrackId) {
        mutableFloatStateOf(state.positionMs.toFloat())
    }
    var isSeeking by remember { mutableStateOf(false) }
    LaunchedEffect(state.positionMs, state.currentTrackId, isSeeking) {
        if (!isSeeking) sliderValue = state.positionMs.toFloat()
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 12.dp),
        shape = MaterialTheme.shapes.extraLarge,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
    ) {
        Column(
            modifier = Modifier
                .background(
                    Brush.linearGradient(
                        listOf(
                            MaterialTheme.colorScheme.surfaceVariant,
                            MaterialTheme.colorScheme.surface
                        )
                    )
                )
                .padding(horizontal = 18.dp, vertical = 14.dp)
        ) {
            when (state.playerMode) {
                PlayerMode.CARD -> if (layoutConfig.slots == PlayerSlot.entries) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        ArtworkImage(
                            uri = currentTrack?.artworkUri,
                            modifier = Modifier.size(68.dp).clip(MaterialTheme.shapes.medium),
                            fallbackLabel = currentTrack?.title?.take(1)?.uppercase() ?: "♫"
                        )
                        Box(Modifier.weight(1f)) { TrackInfo(currentTrack) }
                    }
                    PlaybackSeekBar(
                        state, viewModel, sliderValue,
                        onSliderValueChange = { sliderValue = it },
                        onSeekingChange = { isSeeking = it }
                    )
                    PlaybackControls(state, viewModel, includeOptions = true)
                } else layoutConfig.slots.distinct().forEach { slot ->
                    when (slot) {
                        PlayerSlot.ARTWORK -> currentTrack?.let { track ->
                            ArtworkImage(
                                uri = track.artworkUri,
                                modifier = Modifier
                                    .align(Alignment.CenterHorizontally)
                                    .size(104.dp),
                                fallbackLabel = track.title.take(1).uppercase()
                            )
                        }
                        PlayerSlot.TRACK_INFO -> TrackInfo(currentTrack)
                        PlayerSlot.SEEK_BAR -> PlaybackSeekBar(
                            state = state,
                            viewModel = viewModel,
                            sliderValue = sliderValue,
                            onSliderValueChange = { sliderValue = it },
                            onSeekingChange = { isSeeking = it }
                        )
                        PlayerSlot.PLAYBACK_CONTROLS -> PlaybackControls(state, viewModel)
                        PlayerSlot.PLAYBACK_OPTIONS -> PlaybackOptions(state, viewModel)
                    }
                }
                PlayerMode.TURNTABLE -> {
                    if (currentTrack != null) {
                        TurntableArtwork(
                            track = currentTrack,
                            isPlaying = state.isPlaying,
                            modifier = Modifier
                                .align(Alignment.CenterHorizontally)
                                .padding(vertical = 8.dp)
                                .size(148.dp)
                        )
                    }
                    TrackInfo(currentTrack)
                    PlaybackSeekBar(
                        state = state,
                        viewModel = viewModel,
                        sliderValue = sliderValue,
                        onSliderValueChange = { sliderValue = it },
                        onSeekingChange = { isSeeking = it }
                    )
                    PlaybackControls(state, viewModel)
                    PlaybackOptions(state, viewModel)
                }
                PlayerMode.WAVE,
                PlayerMode.WAVE_STACK,
                PlayerMode.WAVE_MIRROR,
                PlayerMode.WAVE_RIBBON,
                PlayerMode.WAVE_LINE,
                PlayerMode.WAVE_DOTTED,
                PlayerMode.WAVE_PARTICLE,
                PlayerMode.WAVE_FILL -> {
                    SpectrumVisualizer(
                        spectrum = state.audioEffects.spectrum,
                        waveform = state.audioEffects.waveform,
                        available = state.audioEffects.visualizerAvailable,
                        isPlaying = state.isPlaying,
                        audioFormatLabel = state.audioEffects.sourceSampleRateHz?.let { "${it / 1000}kHz" },
                        style = state.playerMode.toUltraMp3Style(),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(130.dp)
                    )
                    TrackInfo(currentTrack)
                    PlaybackSeekBar(
                        state = state,
                        viewModel = viewModel,
                        sliderValue = sliderValue,
                        onSliderValueChange = { sliderValue = it },
                        onSeekingChange = { isSeeking = it }
                    )
                    PlaybackControls(state, viewModel)
                    PlaybackOptions(state, viewModel)
                }
                PlayerMode.VU -> {
                    SpectrumVisualizer(
                        spectrum = state.audioEffects.spectrum,
                        waveform = state.audioEffects.waveform,
                        available = state.audioEffects.visualizerAvailable,
                        isPlaying = state.isPlaying,
                        audioFormatLabel = state.audioEffects.sourceSampleRateHz?.let { "${it / 1000}kHz" },
                        style = UltraMp3Style.VU,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(130.dp)
                    )
                    TrackInfo(currentTrack)
                    PlaybackSeekBar(
                        state = state,
                        viewModel = viewModel,
                        sliderValue = sliderValue,
                        onSliderValueChange = { sliderValue = it },
                        onSeekingChange = { isSeeking = it }
                    )
                    PlaybackControls(state, viewModel)
                    PlaybackOptions(state, viewModel)
                }
                PlayerMode.BAR -> {
                    SpectrumVisualizer(
                        spectrum = state.audioEffects.spectrum,
                        waveform = state.audioEffects.waveform,
                        available = state.audioEffects.visualizerAvailable,
                        isPlaying = state.isPlaying,
                        audioFormatLabel = state.audioEffects.sourceSampleRateHz?.let { "${it / 1000}kHz" },
                        style = UltraMp3Style.BAR,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(130.dp)
                    )
                    TrackInfo(currentTrack)
                    PlaybackSeekBar(
                        state = state,
                        viewModel = viewModel,
                        sliderValue = sliderValue,
                        onSliderValueChange = { sliderValue = it },
                        onSeekingChange = { isSeeking = it }
                    )
                    PlaybackControls(state, viewModel)
                    PlaybackOptions(state, viewModel)
                }
            }
        }
    }
}

@Composable
private fun TrackInfo(track: AudioTrack?) {
    Column {
        Text(
            text = track?.title ?: stringResource(R.string.nothing_playing),
            modifier = Modifier.padding(top = 2.dp),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface
        )
        Text(
            text = track?.artist.orEmpty(),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun PlaybackSeekBar(
    state: MusicUiState,
    viewModel: MusicViewModel,
    sliderValue: Float,
    onSliderValueChange: (Float) -> Unit,
    onSeekingChange: (Boolean) -> Unit
) {
    Slider(
        value = sliderValue.coerceIn(0f, state.durationMs.coerceAtLeast(1L).toFloat()),
        onValueChange = {
            onSliderValueChange(it)
            onSeekingChange(true)
        },
        onValueChangeFinished = {
            viewModel.seekTo(sliderValue.toLong())
            onSeekingChange(false)
        },
        valueRange = 0f..state.durationMs.coerceAtLeast(1L).toFloat(),
        enabled = state.currentTrackId != null
    )
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(formatDuration(state.positionMs), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(formatDuration(state.durationMs), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun PlaybackControls(state: MusicUiState, viewModel: MusicViewModel, includeOptions: Boolean = false) {
    val tokens = LocalThemeRuntimeTokens.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceEvenly,
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (includeOptions) {
            AccessiblePlayerButton(
                description = stringResource(R.string.shuffle),
                selected = state.shuffleEnabled,
                icon = painterResource(R.drawable.ic_shuffle),
                selectedColor = tokens.shuffleButtonColor,
                enabled = state.isConnected,
                onClick = viewModel::toggleShuffle
            )
        }

        // Previous / Back Button
        val prevColor = tokens.prevButtonColor
        val prevRadius = tokens.prevButtonRadius
        Surface(
            modifier = Modifier.neumorphic(prevRadius),
            shape = RoundedCornerShape(prevRadius),
            color = prevColor,
            contentColor = if (prevColor.luminance() > 0.5f) Color.Black else Color.White
        ) {
            AccessiblePlayerButton(
                description = stringResource(R.string.previous),
                label = "⏮",
                enabled = state.isConnected,
                raised = false,
                contentColor = if (prevColor.luminance() > 0.5f) Color.Black else Color.White,
                onClick = viewModel::skipToPrevious
            )
        }

        // Play / Pause Button
        val playColor = tokens.playButtonColor
        val playRadius = tokens.playButtonRadius
        Surface(
            modifier = Modifier.neumorphic(playRadius),
            shape = RoundedCornerShape(playRadius),
            color = playColor,
            contentColor = if (playColor.luminance() > 0.5f) Color.Black else Color.White
        ) {
            AccessiblePlayerButton(
                description = if (state.isPlaying) {
                    stringResource(R.string.pause)
                } else {
                    stringResource(R.string.play)
                },
                label = if (state.isPlaying) "Ⅱ" else "▶",
                enabled = state.isConnected && state.currentTrackId != null,
                raised = false,
                contentColor = if (playColor.luminance() > 0.5f) Color.Black else Color.White,
                onClick = viewModel::togglePlayback
            )
        }

        // Next Button
        val nextColor = tokens.nextButtonColor
        val nextRadius = tokens.nextButtonRadius
        Surface(
            modifier = Modifier.neumorphic(nextRadius),
            shape = RoundedCornerShape(nextRadius),
            color = nextColor,
            contentColor = if (nextColor.luminance() > 0.5f) Color.Black else Color.White
        ) {
            AccessiblePlayerButton(
                description = stringResource(R.string.next),
                label = "⏭",
                enabled = state.isConnected,
                raised = false,
                contentColor = if (nextColor.luminance() > 0.5f) Color.Black else Color.White,
                onClick = viewModel::skipToNext
            )
        }

        if (includeOptions) {
            val isRepeatActive = state.repeatMode != androidx.media3.common.Player.REPEAT_MODE_OFF
            val repeatIcon = if (state.repeatMode == androidx.media3.common.Player.REPEAT_MODE_ONE) {
                painterResource(R.drawable.ic_repeat_one)
            } else {
                painterResource(R.drawable.ic_repeat)
            }
            AccessiblePlayerButton(
                description = repeatDescription(state.repeatMode),
                selected = isRepeatActive,
                icon = repeatIcon,
                selectedColor = tokens.repeatButtonColor,
                enabled = state.isConnected,
                onClick = viewModel::cycleRepeatMode
            )
        }
    }
}

@Composable
private fun PlaybackOptions(state: MusicUiState, viewModel: MusicViewModel) {
    val tokens = LocalThemeRuntimeTokens.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceEvenly,
        verticalAlignment = Alignment.CenterVertically
    ) {
        AccessiblePlayerButton(
            description = stringResource(R.string.shuffle),
            selected = state.shuffleEnabled,
            icon = painterResource(R.drawable.ic_shuffle),
            selectedColor = tokens.shuffleButtonColor,
            enabled = state.isConnected,
            onClick = viewModel::toggleShuffle
        )
        val isRepeatActive = state.repeatMode != androidx.media3.common.Player.REPEAT_MODE_OFF
        val repeatIcon = if (state.repeatMode == androidx.media3.common.Player.REPEAT_MODE_ONE) {
            painterResource(R.drawable.ic_repeat_one)
        } else {
            painterResource(R.drawable.ic_repeat)
        }
        AccessiblePlayerButton(
            description = repeatDescription(state.repeatMode),
            selected = isRepeatActive,
            icon = repeatIcon,
            selectedColor = tokens.repeatButtonColor,
            enabled = state.isConnected,
            onClick = viewModel::cycleRepeatMode
        )
    }
}

@Composable
private fun TurntableArtwork(
    track: AudioTrack,
    isPlaying: Boolean,
    modifier: Modifier = Modifier
) {
    val transition = androidx.compose.animation.core.rememberInfiniteTransition(label = "record")
    val rotation by transition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = androidx.compose.animation.core.infiniteRepeatable(
            animation = tween(durationMillis = 7_000, easing = LinearEasing)
        ),
        label = "recordRotation"
    )
    Surface(
        modifier = modifier,
        shape = CircleShape,
        color = Color(0xFF171914),
        shadowElevation = 8.dp
    ) {
        Box(contentAlignment = Alignment.Center) {
            repeat(3) { ring ->
                Surface(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding((8 + ring * 9).dp)
                        .border(1.dp, Color.White.copy(alpha = 0.1f), CircleShape),
                    shape = CircleShape,
                    color = Color.Transparent
                ) {}
            }
            ArtworkImage(
                uri = track.artworkUri,
                modifier = Modifier
                    .fillMaxSize(0.72f)
                    .clip(CircleShape)
                    .rotate(if (isPlaying) rotation else 0f),
                fallbackLabel = track.title.take(1).uppercase()
            )
            Surface(
                modifier = Modifier.size(13.dp),
                shape = CircleShape,
                color = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary
            ) {}
        }
    }
}

@Composable
private fun SpectrumVisualizer(
    spectrum: List<Float>,
    waveform: List<Float> = emptyList(),
    available: Boolean,
    isPlaying: Boolean = true,
    audioFormatLabel: String? = null,
    style: UltraMp3Style = UltraMp3Style.BAR,
    modifier: Modifier = Modifier
) {
    UltraMp3Visualizer(
        style = style,
        spectrum = spectrum,
        waveform = waveform,
        available = available,
        isPlaying = isPlaying,
        audioFormatLabel = audioFormatLabel,
        modifier = modifier
    )
}

@Composable
private fun AudioSettingsDialog(
    state: AudioEffectsState,
    advancedEnabled: Boolean,
    viewModel: MusicViewModel,
    onSaveBluetoothPreset: () -> Unit,
    onAdvanced: () -> Unit,
    onDismiss: () -> Unit
) {
    var customPresetName by remember { mutableStateOf(state.customPresetName) }
    SettingsPage(title = stringResource(R.string.audio_settings), onBack = onDismiss) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = stringResource(R.string.output_route, state.outputRoute.ifBlank {
                        stringResource(R.string.output_unknown)
                    }),
                    style = MaterialTheme.typography.bodyMedium
                )
                Text(
                    text = stringResource(
                        R.string.audio_source_format,
                        state.sourceMimeType ?: stringResource(R.string.audio_format_unknown)
                    ),
                    style = MaterialTheme.typography.bodySmall
                )
                Text(
                    text = stringResource(
                        R.string.audio_source_details,
                        state.sourceSampleRateHz?.let { "$it Hz" }
                            ?: stringResource(R.string.audio_value_unavailable),
                        state.sourceChannelCount?.toString()
                            ?: stringResource(R.string.audio_value_unavailable),
                        state.sourceBitDepth?.let { "$it bit" }
                            ?: stringResource(R.string.audio_value_unavailable)
                    ),
                    style = MaterialTheme.typography.bodySmall
                )
                Text(
                    text = stringResource(
                        R.string.audio_resampling_status,
                        when (state.resamplingMode) {
                            ResamplingMode.AUTO -> stringResource(R.string.resampling_mode_auto)
                            ResamplingMode.OFF -> stringResource(R.string.resampling_mode_off)
                            ResamplingMode.MANUAL -> stringResource(R.string.resampling_mode_manual)
                        },
                        state.resamplingAppliedRateHz?.let { "$it Hz" }
                            ?: stringResource(R.string.audio_value_unavailable)
                    ),
                    style = MaterialTheme.typography.bodySmall
                )
                Text(
                    text = stringResource(
                        R.string.audio_resampling_source_status,
                        state.sourceSampleRateHz?.let { "$it Hz" }
                            ?: stringResource(R.string.audio_value_unavailable)
                    ),
                    style = MaterialTheme.typography.bodySmall
                )
                if (state.bluetoothConnected) {
                    Text(
                        stringResource(R.string.bluetooth_codec_unavailable),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Text(stringResource(R.string.bluetooth_sample_rate_note), style = MaterialTheme.typography.bodySmall)
                Text(stringResource(R.string.resampling_title), style = MaterialTheme.typography.titleMedium)
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ResamplingMode.entries.forEach { mode ->
                        val label = when (mode) {
                            ResamplingMode.AUTO -> R.string.resampling_mode_auto
                            ResamplingMode.OFF -> R.string.resampling_mode_off
                            ResamplingMode.MANUAL -> R.string.resampling_mode_manual
                        }
                        FilterChip(
                            selected = state.resamplingMode == mode,
                            onClick = { viewModel.setResamplingMode(mode) },
                            label = { Text(stringResource(label)) }
                        )
                    }
                }
                if (state.resamplingMode == ResamplingMode.MANUAL) {
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        listOf(44_100, 48_000, 88_200, 96_000).forEach { rate ->
                            FilterChip(
                                selected = state.resamplingRequestedRateHz == rate,
                                onClick = { viewModel.setResamplingRate(rate) },
                                label = { Text("$rate Hz") }
                            )
                        }
                    }
                }
                state.resamplingError?.let { resamplingError ->
                    Text(
                        text = resamplingError,
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall
                    )
                }
                Text(stringResource(R.string.loudness_title), style = MaterialTheme.typography.titleMedium)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        stringResource(R.string.loudness_enable),
                        modifier = Modifier.weight(1f),
                        style = MaterialTheme.typography.bodySmall
                    )
                    Switch(
                        checked = state.loudnessNormalizationEnabled,
                        onCheckedChange = viewModel::setLoudnessNormalizationEnabled
                    )
                }
                Text(
                    text = when {
                        state.loudnessAnalysisFailed -> stringResource(R.string.loudness_failed)
                        state.loudnessTrackAnalyzed -> {
                            stringResource(
                                R.string.loudness_analyzed_gain,
                                "%.1f".format(state.loudnessCurrentGainDb)
                            )
                        }
                        else -> stringResource(R.string.loudness_pending)
                    },
                    style = MaterialTheme.typography.bodySmall
                )
                Text(
                    text = stringResource(R.string.loudness_analyzed_count, state.loudnessAnalyzedTrackCount),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                state.loudnessStatusMessage?.let { loudnessMessage ->
                    Text(
                        text = loudnessMessage,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            stringResource(R.string.eq_device_bands, state.bands.size),
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            if (state.equalizerAvailable) stringResource(R.string.eq_device_supported) else {
                                stringResource(R.string.eq_device_unavailable)
                            },
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                    Switch(
                        checked = state.equalizerEnabled,
                        enabled = state.equalizerAvailable,
                        onCheckedChange = viewModel::setEqualizerEnabled
                    )
                }

                TextButton(onClick = onAdvanced) { Text(stringResource(R.string.eq_advanced)) }
                if (advancedEnabled) {
                    Text(stringResource(R.string.eq_advanced_active), color = MaterialTheme.colorScheme.primary,
                        style = MaterialTheme.typography.bodySmall)
                }
                if (state.equalizerAvailable) {
                    Text(stringResource(R.string.eq_simple), style = MaterialTheme.typography.titleMedium)
                    Text(
                        stringResource(R.string.eq_presets),
                        style = MaterialTheme.typography.titleSmall
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        EqPreset.entries.forEach { preset ->
                            FilterChip(
                                selected = state.selectedPreset == preset.id,
                                enabled = state.equalizerEnabled && !advancedEnabled,
                                onClick = { viewModel.applyEqualizerPreset(preset) },
                                label = { Text(stringResource(preset.labelResource)) }
                            )
                        }
                    }
                    EqualizerBands(state.bands, viewModel, state.equalizerEnabled && !advancedEnabled)
                    state.customPresets.forEach { presetName ->
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                TextButton(
                                    onClick = { viewModel.applyCustomEqualizerPreset(presetName) },
                                    enabled = state.equalizerEnabled && !advancedEnabled,
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text(
                                        text = stringResource(R.string.eq_custom_preset, presetName),
                                        modifier = Modifier.fillMaxWidth(),
                                        textAlign = TextAlign.Start,
                                        color = if (state.customPresetName == presetName) {
                                            MaterialTheme.colorScheme.primary
                                        } else {
                                            MaterialTheme.colorScheme.onSurface
                                        }
                                    )
                                }
                                TextButton(
                                    onClick = { viewModel.deleteCustomEqualizerPreset(presetName) }
                                ) {
                                    Text(stringResource(R.string.eq_delete_preset))
                            }
                        }
                    }
                    OutlinedTextField(
                        value = customPresetName,
                        onValueChange = { customPresetName = it.take(32) },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        label = { Text(stringResource(R.string.eq_preset_name)) }
                    )
                    TextButton(
                        onClick = { viewModel.saveCustomEqualizerPreset(customPresetName) },
                        enabled = state.equalizerEnabled && !advancedEnabled,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(stringResource(R.string.eq_save_preset))
                    }
                }

                Text(
                    stringResource(R.string.bluetooth_presets),
                    style = MaterialTheme.typography.titleSmall
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        stringResource(R.string.bluetooth_auto_apply),
                        modifier = Modifier.weight(1f),
                        style = MaterialTheme.typography.bodySmall
                    )
                    Switch(
                        checked = state.bluetoothConnected && state.bluetoothAutoApply,
                        enabled = state.bluetoothConnected,
                        onCheckedChange = viewModel::setBluetoothAutoApply
                    )
                }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    if (state.bluetoothConnected) {
                        Image(
                            painterResource(R.drawable.ic_bluetooth_audio),
                            contentDescription = null,
                            colorFilter = ColorFilter.tint(MaterialTheme.colorScheme.primary),
                            modifier = Modifier.size(48.dp)
                                .background(MaterialTheme.colorScheme.surfaceVariant, CircleShape)
                                .padding(9.dp)
                        )
                    }
                    Text(
                        if (state.bluetoothDeviceKey != null) {
                            stringResource(R.string.bluetooth_device_named, state.bluetoothDeviceKey)
                        } else if (state.bluetoothConnected) {
                            stringResource(R.string.bluetooth_device_requires_permission)
                        } else {
                            stringResource(R.string.bluetooth_connect_to_save)
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Button(
                    onClick = onSaveBluetoothPreset,
                    enabled = state.equalizerAvailable && state.bluetoothConnected && !advancedEnabled,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(stringResource(R.string.bluetooth_save_preset))
                }
                TextButton(
                    onClick = viewModel::deleteBluetoothEqualizerProfile,
                    enabled = state.bluetoothConnected && state.bluetoothDeviceKey != null,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(stringResource(R.string.bluetooth_remove_preset))
                }
                Text(
                    stringResource(R.string.bluetooth_preset_note),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                state.error?.let { message ->
                    Text(
                        message,
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }
    }
}

@Composable
private fun AdvancedEqualizerPage(settings: AdvancedEqSettings, error: String?, viewModel: MusicViewModel, onBack: () -> Unit) {
    SettingsPage(title = stringResource(R.string.eq_advanced), onBack = onBack) {
        Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState())) {
            Text(stringResource(R.string.eq_advanced_device_note), style = MaterialTheme.typography.bodySmall)
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(R.string.eq_advanced_enable), modifier = Modifier.weight(1f))
                Switch(checked = settings.enabled, onCheckedChange = viewModel::setAdvancedEqEnabled)
            }
            EqualizerBands(
                ADVANCED_EQ_FREQUENCIES.mapIndexed { index, frequency ->
                    AudioBandState(index, frequency, settings.gainsMb[index], -1200, 1200)
                },
                onBandChange = viewModel::setAdvancedEqBand,
                enabled = settings.enabled
            )
            error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
        }
    }
}

@Composable
private fun EqualizerBands(bands: List<AudioBandState>, viewModel: MusicViewModel, enabled: Boolean) =
    EqualizerBands(bands, onBandChange = viewModel::setEqualizerBand, enabled = enabled)

@Composable
private fun EqualizerBands(bands: List<AudioBandState>, onBandChange: (Int, Int) -> Unit, enabled: Boolean) {
    BoxWithConstraints(
        modifier = Modifier.fillMaxWidth().clip(MaterialTheme.shapes.large)
            .background(MaterialTheme.colorScheme.surfaceVariant)
    ) {
        val bandWidth = (maxWidth / bands.size.coerceAtLeast(1)).coerceAtLeast(56.dp)
        Row(modifier = Modifier.horizontalScroll(rememberScrollState()).padding(vertical = 12.dp)) {
            bands.forEach { band ->
                val range = (band.maxLevelMb - band.minLevelMb).coerceAtLeast(1)
                val description = stringResource(R.string.eq_band_value, formatFrequency(band.centerFrequencyHz), band.levelMb / 100f)
                Column(
                    modifier = Modifier.size(width = bandWidth, height = 200.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text("%.1f".format(band.levelMb / 100f), style = MaterialTheme.typography.labelSmall)
                    Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                        Slider(
                            enabled = enabled,
                            value = ((band.levelMb - band.minLevelMb).toFloat() / range).coerceIn(0f, 1f),
                            onValueChange = { fraction ->
                                onBandChange(band.index, band.minLevelMb + (fraction * range).toInt())
                            },
                            modifier = Modifier.requiredWidth(130.dp).rotate(-90f)
                                .semantics { contentDescription = description }
                        )
                    }
                    Text(formatFrequency(band.centerFrequencyHz), style = MaterialTheme.typography.labelSmall, maxLines = 1)
                }
            }
        }
    }
}

private fun formatFrequency(frequencyHz: Int): String =
    if (frequencyHz >= 1_000) {
        "%.1f kHz".format(frequencyHz / 1_000f)
    } else {
        "$frequencyHz Hz"
    }

@Composable
private fun AccessiblePlayerButton(
    description: String,
    label: String? = null,
    icon: Painter? = null,
    enabled: Boolean,
    selected: Boolean = false,
    contentColor: Color = MaterialTheme.colorScheme.onSurface,
    selectedColor: Color = MaterialTheme.colorScheme.primary,
    raised: Boolean = true,
    onClick: () -> Unit
) {
    val btnRadius = LocalThemeRuntimeTokens.current.buttonCornerRadius
    val btnShape = RoundedCornerShape(btnRadius)
    IconButton(
        onClick = onClick,
        enabled = enabled,
        modifier = (if (raised) Modifier.neumorphic(btnRadius)
            .background(MaterialTheme.colorScheme.surface, btnShape) else Modifier)
            .semantics { contentDescription = description }
    ) {
        val targetColor = if (selected) selectedColor else contentColor
        val color = targetColor.copy(alpha = if (enabled) (if (selected) 1f else 0.65f) else 0.38f)
        if (icon != null) {
            Icon(
                painter = icon,
                contentDescription = null,
                tint = color,
                modifier = Modifier.size(22.dp)
            )
        } else if (label != null) {
            Text(
                text = label,
                color = color
            )
        }
    }
}

@Composable
fun ArtworkImage(
    uri: Uri?,
    modifier: Modifier = Modifier,
    fallbackLabel: String,
    isTrackArtwork: Boolean = true
) {
    val context = LocalContext.current
    val bitmap by produceState<ImageBitmap?>(initialValue = null, uri) {
        value = if (uri == null) null else withContext(Dispatchers.IO) {
            try {
                val scheme = uri.scheme?.lowercase()
                if (scheme == "http" || scheme == "https") {
                    val connection = (URL(uri.toString()).openConnection() as HttpURLConnection).apply {
                        connectTimeout = 10_000
                        readTimeout = 15_000
                    }
                    try {
                        connection.inputStream.use { stream ->
                            BitmapFactory.decodeStream(stream)?.asImageBitmap()
                        }
                    } finally {
                        connection.disconnect()
                    }
                } else {
                    context.contentResolver.openInputStream(uri)?.use { stream ->
                        BitmapFactory.decodeStream(stream)?.asImageBitmap()
                    }
                }
            } catch (_: Throwable) {
                null
            }
        }
    }
    if (bitmap == null && isTrackArtwork) {
        Image(
            painter = painterResource(R.drawable.default_artwork),
            contentDescription = stringResource(R.string.album_art),
            modifier = modifier,
            contentScale = ContentScale.Crop
        )
    } else if (bitmap == null) {
        Surface(
            modifier = modifier,
            shape = MaterialTheme.shapes.medium,
            color = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f),
            contentColor = MaterialTheme.colorScheme.primary
        ) {
            androidx.compose.foundation.layout.Box(contentAlignment = Alignment.Center) {
                Text(fallbackLabel, style = MaterialTheme.typography.titleLarge)
            }
        }
    } else {
        Image(
            bitmap = bitmap!!,
            contentDescription = stringResource(R.string.album_art),
            modifier = modifier,
            contentScale = ContentScale.Crop
        )
    }
}

private fun formatDuration(durationMs: Long): String {
    val totalSeconds = (durationMs.coerceAtLeast(0L) / 1_000L)
    return "%d:%02d".format(totalSeconds / 60L, totalSeconds % 60L)
}

@Composable
private fun repeatDescription(repeatMode: Int): String = when (repeatMode) {
    androidx.media3.common.Player.REPEAT_MODE_ONE -> stringResource(R.string.repeat_one)
    androidx.media3.common.Player.REPEAT_MODE_ALL -> stringResource(R.string.repeat_all)
    else -> stringResource(R.string.repeat_off)
}

private fun repeatLabel(repeatMode: Int): String = when (repeatMode) {
    androidx.media3.common.Player.REPEAT_MODE_ONE -> "1"
    androidx.media3.common.Player.REPEAT_MODE_ALL -> "∞"
    else -> "↻"
}
