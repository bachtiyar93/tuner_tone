package com.bachtiyar.tunertone

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.DocumentsContract
import android.text.format.Formatter
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.background
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.width
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.text.KeyboardOptions

enum class TrackAction { ADD_TO_PLAYLIST, EXPLORE, DETAILS, EDIT_METADATA, OPEN_LOCATION }

@Composable
fun TrackMenuButton(onAction: (TrackAction) -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    Column {
        IconButton(onClick = { expanded = true }) {
            Text("⋮", fontSize = 20.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            listOf(
                TrackAction.ADD_TO_PLAYLIST to R.string.add_to_playlist,
                TrackAction.EXPLORE to R.string.explore_song,
                TrackAction.DETAILS to R.string.song_details,
                TrackAction.EDIT_METADATA to R.string.edit_metadata,
                TrackAction.OPEN_LOCATION to R.string.open_file_location
            ).forEach { (action, label) ->
                DropdownMenuItem(text = { Text(stringResource(label)) }, onClick = {
                    expanded = false
                    onAction(action)
                })
            }
        }
    }
}

@Composable
fun NameDialog(
    title: String,
    initial: String = "",
    confirmLabel: String,
    onConfirm: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var name by rememberSaveable { mutableStateOf(initial) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                singleLine = true,
                label = { Text(stringResource(R.string.playlist_name)) }
            )
        },
        confirmButton = {
            TextButton(enabled = name.isNotBlank(), onClick = { onConfirm(name) }) { Text(confirmLabel) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } }
    )
}

@Composable
fun AddToPlaylistDialog(track: AudioTrack, state: MusicUiState, viewModel: MusicViewModel, onDismiss: () -> Unit) {
    val context = LocalContext.current
    var creating by rememberSaveable { mutableStateOf(false) }
    val likedName = stringResource(R.string.liked_playlist)
    val entries = remember(state.playlists, likedName) {
        listOf(Playlist(LIKED_PLAYLIST_ID, likedName, emptyList())) + state.playlists
    }
    if (creating) {
        NameDialog(
            title = stringResource(R.string.create_playlist_new),
            confirmLabel = stringResource(R.string.create),
            onConfirm = { name ->
                val id = viewModel.createPlaylist(name, track.id)
                if (id != null) {
                    Toast.makeText(
                        context, context.getString(R.string.added_to_playlist, name.trim()), Toast.LENGTH_SHORT
                    ).show()
                }
                onDismiss()
            },
            onDismiss = { creating = false }
        )
        return
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.add_to_playlist)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                Text(
                    track.title, maxLines = 1, overflow = TextOverflow.Ellipsis,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                TextButton(onClick = { creating = true }, modifier = Modifier.fillMaxWidth()) {
                    Text("＋ " + stringResource(R.string.create_playlist), modifier = Modifier.fillMaxWidth())
                }
                entries.forEach { playlist ->
                    val contains = if (playlist.id == LIKED_PLAYLIST_ID) {
                        track.id in state.likedTrackIds
                    } else track.id in (state.playlists.firstOrNull { it.id == playlist.id }?.trackIds ?: emptyList())
                    TextButton(
                        modifier = Modifier.fillMaxWidth(),
                        onClick = {
                            if (contains) viewModel.removeFromPlaylist(playlist.id, track.id)
                            else viewModel.addToPlaylist(playlist.id, track.id)
                        }
                    ) {
                        Text(
                            playlist.name, modifier = Modifier.weight(1f), maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(if (contains) "✓" else "")
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.close)) } }
    )
}

@Composable
fun TrackDetailDialog(track: AudioTrack, onDismiss: () -> Unit) {
    val context = LocalContext.current
    val rows = listOf(
        stringResource(R.string.songs) to track.title,
        stringResource(R.string.artists) to track.artist,
        stringResource(R.string.albums) to track.album,
        stringResource(R.string.genre) to track.genre.orEmpty(),
        stringResource(R.string.detail_year) to track.year.takeIf { it > 0 }?.toString().orEmpty(),
        stringResource(R.string.detail_duration) to formatTrackDuration(track.durationMs),
        stringResource(R.string.detail_size) to Formatter.formatFileSize(context, track.sizeBytes),
        stringResource(R.string.detail_format) to track.mimeType.orEmpty(),
        stringResource(R.string.detail_path) to (track.path ?: track.relativePath).orEmpty()
    ).filter { it.second.isNotBlank() }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.song_details)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                rows.forEach { (label, value) ->
                    Column {
                        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                        Text(value, style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.close)) } }
    )
}

@Composable
fun EditMetadataDialog(
    track: AudioTrack,
    saving: Boolean,
    onSave: (title: String, artist: String, album: String, year: Int, artwork: Uri?, genre: String) -> Unit,
    onDismiss: () -> Unit
) {
    var title by rememberSaveable(track.id) { mutableStateOf(track.title) }
    var artist by rememberSaveable(track.id) { mutableStateOf(track.artist) }
    var album by rememberSaveable(track.id) { mutableStateOf(track.album) }
    var year by rememberSaveable(track.id) { mutableStateOf(track.year.takeIf { it > 0 }?.toString().orEmpty()) }
    var genre by rememberSaveable(track.id) { mutableStateOf(track.genre.orEmpty()) }
    var artwork by rememberSaveable(track.id) { mutableStateOf<Uri?>(null) }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) artwork = uri
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.edit_metadata)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                ArtworkImage(
                    uri = artwork ?: track.artworkUri,
                    fallbackLabel = track.title,
                    modifier = Modifier.size(112.dp).align(Alignment.CenterHorizontally)
                        .clip(MaterialTheme.shapes.large)
                )
                TextButton(onClick = { picker.launch("image/*") }, modifier = Modifier.align(Alignment.CenterHorizontally)) {
                    Text(stringResource(R.string.metadata_choose_artwork))
                }
                OutlinedTextField(title, { title = it }, modifier = Modifier.fillMaxWidth(), singleLine = true, label = { Text(stringResource(R.string.songs)) })
                OutlinedTextField(artist, { artist = it }, modifier = Modifier.fillMaxWidth(), singleLine = true, label = { Text(stringResource(R.string.artists)) })
                OutlinedTextField(album, { album = it }, modifier = Modifier.fillMaxWidth(), singleLine = true, label = { Text(stringResource(R.string.albums)) })
                OutlinedTextField(
                    year, { year = it.filter(Char::isDigit).take(4) }, modifier = Modifier.fillMaxWidth(), singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    label = { Text(stringResource(R.string.detail_year)) }
                )
                OutlinedTextField(genre, { genre = it }, modifier = Modifier.fillMaxWidth(), singleLine = true, label = { Text(stringResource(R.string.genre)) })
            }
        },
        confirmButton = {
            TextButton(enabled = title.isNotBlank() && !saving, onClick = {
                onSave(title.trim(), artist.trim(), album.trim(), year.toIntOrNull() ?: 0, artwork, genre.trim())
            }) { Text(stringResource(R.string.save)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } }
    )
}

fun openFileLocation(context: Context, track: AudioTrack) {
    val relative = track.relativePath?.takeIf { it.isNotBlank() }
        ?: track.path?.substringBeforeLast('/', "")
            ?.removePrefix("/storage/emulated/0")?.removePrefix("/sdcard")?.trim('/')
    if (relative.isNullOrBlank()) {
        Toast.makeText(
            context, context.getString(R.string.location_unavailable, track.title), Toast.LENGTH_SHORT
        ).show()
        return
    }
    val folder = DocumentsContract.buildDocumentUri(
        "com.android.externalstorage.documents", "primary:" + relative.trim('/')
    )
    val intent = Intent(Intent.ACTION_VIEW)
        .setDataAndType(folder, DocumentsContract.Document.MIME_TYPE_DIR)
        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    try {
        context.startActivity(intent)
    } catch (exception: Exception) {
        Toast.makeText(
            context, context.getString(R.string.location_unavailable, track.path ?: relative),
            Toast.LENGTH_LONG
        ).show()
    }
}

fun formatTrackDuration(durationMs: Long): String {
    val totalSeconds = (durationMs / 1000).coerceAtLeast(0)
    return "%d:%02d".format(totalSeconds / 60, totalSeconds % 60)
}

@Composable
fun PlaylistPage(
    state: MusicUiState,
    viewModel: MusicViewModel,
    modifier: Modifier = Modifier
) {
    var openId by rememberSaveable { mutableStateOf<String?>(null) }
    var showCreate by rememberSaveable { mutableStateOf(false) }
    var showRename by rememberSaveable { mutableStateOf(false) }
    var confirmDelete by rememberSaveable { mutableStateOf(false) }
    val likedName = stringResource(R.string.liked_playlist)
    val tracksById = remember(state.tracks) { state.tracks.associateBy { it.id } }
    val all = remember(state.playlists, state.likedTrackIds, state.tracks, likedName) {
        val likedTracks = state.tracks.filter { it.id in state.likedTrackIds }.map { it.id }
        listOf(Playlist(LIKED_PLAYLIST_ID, likedName, likedTracks)) + state.playlists
    }
    val opened = all.firstOrNull { it.id == openId }
    BackHandler(enabled = opened != null) { openId = null }
    if (openId != null && opened == null) openId = null

    if (showCreate) {
        NameDialog(
            title = stringResource(R.string.create_playlist_new),
            confirmLabel = stringResource(R.string.create),
            onConfirm = { name ->
                viewModel.createPlaylist(name)
                showCreate = false
            },
            onDismiss = { showCreate = false }
        )
    }

    if (opened == null) {
        Column(modifier.fillMaxSize().padding(horizontal = 20.dp)) {
            Row(Modifier.fillMaxWidth().padding(top = 16.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    stringResource(R.string.playlists_title), modifier = Modifier.weight(1f),
                    style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold
                )
                Button(onClick = { showCreate = true }) { Text("＋ " + stringResource(R.string.create_playlist)) }
            }
            LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                itemsIndexed(all, key = { _, item -> item.id }) { _, playlist ->
                    val active = state.activePlaylistId == playlist.id
                    val count = playlist.trackIds.count { it in tracksById }
                    val cardStyle = if (active) {
                        state.themeCustomization.trackCard.copy(
                            borderColorHex = state.themeCustomization.trackCard.accentColorHex,
                            borderWidthDp = 2f
                        )
                    } else {
                        state.themeCustomization.trackCard
                    }
                    ComponentCard(
                        style = cardStyle,
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 2.dp, vertical = 2.dp),
                        onClick = { openId = playlist.id }
                    ) {
                        Row(
                            Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Text(if (playlist.id == LIKED_PLAYLIST_ID) "♥" else "≡", fontSize = 22.sp, color = cardStyle.accentColorHex.toComposeColorOr(MaterialTheme.colorScheme.primary))
                            Column(Modifier.weight(1f)) {
                                Text(playlist.name, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis, color = cardStyle.textColorHex.toComposeColorOr(MaterialTheme.colorScheme.onSurface))
                                Text(
                                    stringResource(R.string.track_count, count),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = cardStyle.subtextColorHex.toComposeColorOr(MaterialTheme.colorScheme.onSurfaceVariant)
                                )
                            }
                            if (active) Surface(shape = RoundedCornerShape(50), color = cardStyle.accentColorHex.toComposeColorOr(MaterialTheme.colorScheme.primary)) {
                                Text(
                                    (if (state.isPlaying) "▶ " else "") + stringResource(R.string.playlist_in_use),
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onPrimary
                                )
                            }
                        }
                    }
                }
                if (state.playlists.isEmpty()) item {
                    Text(
                        stringResource(R.string.no_playlists), modifier = Modifier.padding(vertical = 12.dp),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
        return
    }

    val playlist = opened
    val isLiked = playlist.id == LIKED_PLAYLIST_ID
    val entries = playlist.trackIds.mapNotNull { tracksById[it] }
    val playableTracks = entries
    var pendingRemoveTrackId by rememberSaveable(playlist.id) { mutableStateOf<Long?>(null) }
    var draggingTrackId by rememberSaveable(playlist.id) { mutableStateOf<Long?>(null) }
    var dragOffsetY by rememberSaveable(playlist.id) { mutableStateOf(0f) }
    val haptics = LocalHapticFeedback.current
    val context = LocalContext.current
    if (showRename) {
        NameDialog(
            title = stringResource(R.string.rename_playlist), initial = playlist.name,
            confirmLabel = stringResource(R.string.save),
            onConfirm = { viewModel.renamePlaylist(playlist.id, it); showRename = false },
            onDismiss = { showRename = false }
        )
    }
    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text(stringResource(R.string.delete_playlist)) },
            text = { Text(playlist.name) },
            confirmButton = {
                TextButton(onClick = {
                    confirmDelete = false
                    openId = null
                    viewModel.deletePlaylist(playlist.id)
                }) { Text(stringResource(R.string.delete)) }
            },
            dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text(stringResource(R.string.cancel)) } }
        )
    }
    pendingRemoveTrackId?.let { trackId ->
        val track = entries.firstOrNull { it.id == trackId }
        if (track != null) {
            AlertDialog(
                onDismissRequest = { pendingRemoveTrackId = null },
                title = { Text(stringResource(R.string.remove_from_playlist)) },
                text = { Text(stringResource(R.string.playlist_remove_confirm, track.title)) },
                confirmButton = {
                    TextButton(onClick = {
                        pendingRemoveTrackId = null
                        viewModel.removeFromPlaylist(playlist.id, track.id)
                    }) { Text(stringResource(R.string.delete)) }
                },
                dismissButton = {
                    TextButton(onClick = { pendingRemoveTrackId = null }) {
                        Text(stringResource(R.string.cancel))
                    }
                }
            )
        } else {
            pendingRemoveTrackId = null
        }
    }
    Column(modifier.fillMaxSize().padding(horizontal = 20.dp)) {
        Row(Modifier.fillMaxWidth().padding(top = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = { openId = null }) { Text("‹", fontSize = 28.sp) }
            Column(Modifier.weight(1f)) {
                Text(
                    playlist.name, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold,
                    maxLines = 1, overflow = TextOverflow.Ellipsis
                )
                Text(
                    stringResource(R.string.track_count, entries.size),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (!isLiked) {
                var menu by remember { mutableStateOf(false) }
                Column {
                    IconButton(onClick = { menu = true }) { Text("⋮", fontSize = 20.sp) }
                    DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                        DropdownMenuItem(text = { Text(stringResource(R.string.rename_playlist)) }, onClick = {
                            menu = false; showRename = true
                        })
                        DropdownMenuItem(text = { Text(stringResource(R.string.delete_playlist)) }, onClick = {
                            menu = false; confirmDelete = true
                        })
                    }
                }
            }
        }
        if (state.activePlaylistId == playlist.id) {
            Text(
                stringResource(R.string.playlist_in_use), color = MaterialTheme.colorScheme.primary,
                style = MaterialTheme.typography.labelMedium
            )
        }
        Row(
            modifier = Modifier.padding(vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Button(
                enabled = playableTracks.isNotEmpty(),
                onClick = {
                    viewModel.playTracks(playableTracks, 0, playlist.id)
                    Toast.makeText(
                        context,
                        context.getString(R.string.toast_playing_playlist, playlist.name),
                        Toast.LENGTH_SHORT
                    ).show()
                }
            ) { Text("▶ " + stringResource(R.string.play_playlist)) }

            OutlinedButton(
                enabled = playableTracks.isNotEmpty(),
                onClick = {
                    val shuffled = playableTracks.shuffled()
                    viewModel.playTracks(shuffled, 0, playlist.id)
                    Toast.makeText(
                        context,
                        context.getString(R.string.toast_playing_playlist, playlist.name),
                        Toast.LENGTH_SHORT
                    ).show()
                }
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_shuffle),
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(Modifier.width(6.dp))
                Text(stringResource(R.string.shuffle))
            }
        }
        if (entries.isEmpty()) {
            Text(stringResource(R.string.playlist_empty), color = MaterialTheme.colorScheme.onSurfaceVariant)
        } else LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            itemsIndexed(entries, key = { _, track -> track.id }) { index, track ->
                val current = state.activePlaylistId == playlist.id && state.currentTrackId == track.id
                val dismissState = rememberSwipeToDismissBoxState(
                    confirmValueChange = { value ->
                        if (value != SwipeToDismissBoxValue.Settled) {
                            pendingRemoveTrackId = track.id
                        }
                        false
                    }
                )
                SwipeToDismissBox(
                    state = dismissState,
                    enableDismissFromStartToEnd = true,
                    enableDismissFromEndToStart = true,
                    backgroundContent = {
                        val swipeOffset = runCatching { dismissState.requireOffset() }.getOrDefault(0f)
                        val progress = (kotlin.math.abs(swipeOffset) / 220f).coerceIn(0f, 1f)
                        val revealFraction = (0.16f + (0.84f * progress)).coerceIn(0.16f, 1f)
                        val startToEnd = swipeOffset >= 0f
                        val color = lerp(
                            MaterialTheme.colorScheme.surfaceVariant,
                            MaterialTheme.colorScheme.error,
                            progress
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 4.dp, vertical = 3.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth(revealFraction)
                                    .align(if (startToEnd) Alignment.CenterStart else Alignment.CenterEnd)
                                    .clip(MaterialTheme.shapes.medium)
                                    .background(color)
                                    .padding(horizontal = 16.dp, vertical = 16.dp),
                                contentAlignment = if (startToEnd) Alignment.CenterStart else Alignment.CenterEnd
                            ) {
                                Text(
                                    text = stringResource(R.string.delete),
                                    color = MaterialTheme.colorScheme.onError,
                                    style = MaterialTheme.typography.labelLarge,
                                    modifier = Modifier
                                        .background(
                                            MaterialTheme.colorScheme.error.copy(alpha = 0.12f + (0.28f * progress)),
                                            MaterialTheme.shapes.small
                                        )
                                        .padding(horizontal = 8.dp, vertical = 2.dp)
                                )
                            }
                        }
                    }
                ) {
                    val trackStyle = if (current) {
                        state.themeCustomization.trackCard.copy(
                            borderColorHex = state.themeCustomization.trackCard.accentColorHex,
                            borderWidthDp = 2f
                        )
                    } else {
                        state.themeCustomization.trackCard
                    }
                    ComponentCard(
                        style = trackStyle,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 2.dp, vertical = 2.dp)
                            .offset {
                                IntOffset(
                                    0,
                                    if (draggingTrackId == track.id) dragOffsetY.toInt() else 0
                                )
                            }
                            .pointerInput(track.id, isLiked, playlist.id) {
                                if (isLiked) return@pointerInput
                                detectDragGesturesAfterLongPress(
                                    onDragStart = {
                                        draggingTrackId = track.id
                                        dragOffsetY = 0f
                                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                    },
                                    onDragEnd = {
                                        draggingTrackId = null
                                        dragOffsetY = 0f
                                    },
                                    onDragCancel = {
                                        draggingTrackId = null
                                        dragOffsetY = 0f
                                    },
                                    onDrag = { change, dragAmount ->
                                        change.consume()
                                        if (draggingTrackId != track.id) return@detectDragGesturesAfterLongPress
                                        dragOffsetY += dragAmount.y
                                        val currentPosition = playlist.trackIds.indexOf(track.id)
                                        if (dragOffsetY > 44f && currentPosition < playlist.trackIds.lastIndex) {
                                            viewModel.moveInPlaylist(playlist.id, currentPosition, currentPosition + 1)
                                            dragOffsetY = 0f
                                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        } else if (dragOffsetY < -44f && currentPosition > 0) {
                                            viewModel.moveInPlaylist(playlist.id, currentPosition, currentPosition - 1)
                                            dragOffsetY = 0f
                                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        }
                                    }
                                )
                            },
                        onClick = {
                            viewModel.playTracks(playableTracks, index, playlist.id)
                            Toast.makeText(
                                context,
                                context.getString(R.string.toast_playing_playlist, playlist.name),
                                Toast.LENGTH_SHORT
                            ).show()
                        }
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = 10.dp, end = 4.dp, top = 6.dp, bottom = 6.dp),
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
                                    text = (if (current) "▶ " else "") + track.title,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    fontWeight = FontWeight.SemiBold,
                                    color = trackStyle.textColorHex.toComposeColorOr(MaterialTheme.colorScheme.onSurface)
                                )
                                Text(
                                    text = track.artist,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = trackStyle.subtextColorHex.toComposeColorOr(MaterialTheme.colorScheme.onSurfaceVariant)
                                )
                            }
                            Text(
                                text = formatTrackDuration(track.durationMs),
                                style = MaterialTheme.typography.labelSmall,
                                color = trackStyle.subtextColorHex.toComposeColorOr(MaterialTheme.colorScheme.onSurfaceVariant)
                            )
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(8.dp))
    }
}
