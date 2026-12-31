@file:OptIn(androidx.media3.common.util.UnstableApi::class)

package com.bachtiyar.tunertone

import android.content.Context
import android.net.Uri
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.session.MediaSession

/**
 * Builds the browse tree that Android Auto reads through the MediaLibrarySession.
 * The Android Auto UI only sees these media items, not the Compose screens.
 */
class AndroidAutoLibrary(private val context: Context) {
    private val library = MusicLibrary(context)

    fun rootItem(): MediaItem = folder(
        id = ID_ROOT,
        title = context.getString(R.string.app_name),
        mediaType = MediaMetadata.MEDIA_TYPE_FOLDER_MIXED
    )

    fun rootChildren(): List<MediaItem> = listOf(
        folder(ID_SONGS, context.getString(R.string.songs), MediaMetadata.MEDIA_TYPE_FOLDER_MIXED),
        folder(ID_ALBUMS, context.getString(R.string.albums), MediaMetadata.MEDIA_TYPE_FOLDER_ALBUMS),
        folder(ID_ARTISTS, context.getString(R.string.artists), MediaMetadata.MEDIA_TYPE_FOLDER_ARTISTS),
        folder(ID_GENRES, context.getString(R.string.genre), MediaMetadata.MEDIA_TYPE_FOLDER_GENRES)
    )

    fun children(parentId: String, page: Int, pageSize: Int): List<MediaItem> =
        paginate(childrenOf(parentId), page, pageSize)

    fun item(mediaId: String): MediaItem? {
        if (mediaId == ID_ROOT) return rootItem()
        rootChildren().firstOrNull { it.mediaId == mediaId }?.let { return it }
        val tracks = loadTracks()
        return when {
            mediaId.startsWith(ALBUM_PREFIX) -> albumFolder(
                mediaId.removePrefix(ALBUM_PREFIX),
                tracks.firstOrNull { it.album == mediaId.removePrefix(ALBUM_PREFIX) }?.artworkUri
            )
            mediaId.startsWith(ARTIST_PREFIX) -> artistFolder(mediaId.removePrefix(ARTIST_PREFIX))
            mediaId.startsWith(GENRE_PREFIX) -> genreFolder(mediaId.removePrefix(GENRE_PREFIX))
            else -> trackFromId(mediaId, tracks)?.toAutoItem()
        }
    }

    fun search(query: String, page: Int, pageSize: Int): List<MediaItem> =
        paginate(searchMatches(query).map { it.toAutoItem() }, page, pageSize)

    fun searchCount(query: String): Int = searchMatches(query).size

    /**
     * Resolves items that Android Auto sends back for playback.
     * Browsable ids are expanded to their tracks, track ids become playable items.
     */
    fun resolve(mediaItems: List<MediaItem>): List<MediaItem> {
        val tracks = loadTracks()
        return mediaItems.flatMap { requested ->
            if (requested.localConfiguration != null) {
                listOf(requested)
            } else {
                resolveMediaId(requested.mediaId, tracks)
            }
        }
    }

    fun resumePlaylist(): MediaSession.MediaItemsWithStartPosition {
        val tracks = loadTracks()
        if (tracks.isEmpty()) {
            return MediaSession.MediaItemsWithStartPosition(emptyList(), 0, 0L)
        }
        val preferences = context.getSharedPreferences(PREFERENCES_NAME, Context.MODE_PRIVATE)
        val savedQueueIds = preferences.getString(KEY_QUEUE_IDS, null).orEmpty()
            .split(',')
            .mapNotNull { it.trim().toLongOrNull() }
        val queue = savedQueueIds.mapNotNull { id -> tracks.firstOrNull { it.id == id } }
            .ifEmpty { tracks }
        val savedId = preferences.getLong(KEY_TRACK_ID, INVALID_TRACK_ID)
        val startIndex = queue.indexOfFirst { it.id == savedId }.takeIf { it >= 0 } ?: 0
        val startPositionMs = preferences.getLong(KEY_POSITION, 0L).coerceAtLeast(0L)
        return MediaSession.MediaItemsWithStartPosition(
            queue.map { it.toAutoItem() },
            startIndex,
            startPositionMs
        )
    }

    private fun loadTracks(): List<AudioTrack> =
        runCatching { library.loadTracks() }.getOrDefault(emptyList())

    private fun searchMatches(query: String): List<AudioTrack> {
        val normalized = query.trim()
        if (normalized.isEmpty()) return emptyList()
        return loadTracks().filter { track ->
            track.title.contains(normalized, ignoreCase = true) ||
                track.artist.contains(normalized, ignoreCase = true) ||
                track.album.contains(normalized, ignoreCase = true)
        }
    }

    private fun childrenOf(parentId: String): List<MediaItem> {
        val tracks = loadTracks()
        return when {
            parentId == ID_SONGS -> tracks.map { it.toAutoItem() }
            parentId == ID_ALBUMS -> tracks.groupBy { it.album }
                .entries.sortedBy { it.key.lowercase() }
                .mapNotNull { (album, albumTracks) ->
                    albumFolder(album, albumTracks.firstNotNullOfOrNull { it.artworkUri })
                }
            parentId == ID_ARTISTS -> tracks.groupBy { it.artist }
                .entries.sortedBy { it.key.lowercase() }
                .mapNotNull { (artist, _) -> artistFolder(artist) }
            parentId == ID_GENRES -> tracks.mapNotNull { it.genre?.trim()?.takeIf(String::isNotEmpty) }
                .distinct()
                .sortedBy { it.lowercase() }
                .mapNotNull { genreFolder(it) }
            parentId.startsWith(ALBUM_PREFIX) ->
                tracks.filter { it.album == parentId.removePrefix(ALBUM_PREFIX) }.map { it.toAutoItem() }
            parentId.startsWith(ARTIST_PREFIX) ->
                tracks.filter { it.artist == parentId.removePrefix(ARTIST_PREFIX) }.map { it.toAutoItem() }
            parentId.startsWith(GENRE_PREFIX) ->
                tracks.filter { it.genre?.trim() == parentId.removePrefix(GENRE_PREFIX) }
                    .map { it.toAutoItem() }
            else -> emptyList()
        }
    }

    private fun resolveMediaId(mediaId: String, tracks: List<AudioTrack>): List<MediaItem> = when {
        mediaId == ID_SONGS -> tracks.map { it.toAutoItem() }
        mediaId == ID_ROOT || mediaId == ID_ALBUMS || mediaId == ID_ARTISTS || mediaId == ID_GENRES ->
            tracks.map { it.toAutoItem() }
        mediaId.startsWith(ALBUM_PREFIX) ->
            tracks.filter { it.album == mediaId.removePrefix(ALBUM_PREFIX) }.map { it.toAutoItem() }
        mediaId.startsWith(ARTIST_PREFIX) ->
            tracks.filter { it.artist == mediaId.removePrefix(ARTIST_PREFIX) }.map { it.toAutoItem() }
        mediaId.startsWith(GENRE_PREFIX) ->
            tracks.filter { it.genre?.trim() == mediaId.removePrefix(GENRE_PREFIX) }
                .map { it.toAutoItem() }
        else -> listOfNotNull(trackFromId(mediaId, tracks)?.toAutoItem())
    }

    private fun trackFromId(mediaId: String, tracks: List<AudioTrack>): AudioTrack? {
        val rawId = mediaId.removePrefix(TRACK_PREFIX)
        val trackId = rawId.toLongOrNull() ?: return null
        return tracks.firstOrNull { it.id == trackId }
    }

    private fun albumFolder(album: String, artworkUri: Uri?): MediaItem? =
        if (album.isBlank()) null else folder(
            ALBUM_PREFIX + album,
            album,
            MediaMetadata.MEDIA_TYPE_ALBUM,
            artworkUri = artworkUri
        )

    private fun artistFolder(artist: String): MediaItem? =
        if (artist.isBlank()) null else folder(
            ARTIST_PREFIX + artist,
            artist,
            MediaMetadata.MEDIA_TYPE_ARTIST
        )

    private fun genreFolder(genre: String): MediaItem? =
        if (genre.isBlank()) null else folder(
            GENRE_PREFIX + genre,
            genre,
            MediaMetadata.MEDIA_TYPE_GENRE
        )

    private fun folder(
        id: String,
        title: String,
        mediaType: Int,
        artworkUri: Uri? = null
    ): MediaItem = MediaItem.Builder()
        .setMediaId(id)
        .setMediaMetadata(
            MediaMetadata.Builder()
                .setTitle(title)
                .setIsBrowsable(true)
                .setIsPlayable(false)
                .setMediaType(mediaType)
                .setArtworkUri(artworkUri)
                .build()
        )
        .build()

    private fun AudioTrack.toAutoItem(): MediaItem = MediaItem.Builder()
        .setMediaId(id.toString())
        .setUri(uri)
        .setMediaMetadata(
            MediaMetadata.Builder()
                .setTitle(title)
                .setArtist(artist)
                .setAlbumTitle(album)
                .setArtworkUri(artworkUri)
                .setIsBrowsable(false)
                .setIsPlayable(true)
                .setMediaType(MediaMetadata.MEDIA_TYPE_MUSIC)
                .build()
        )
        .build()

    private fun paginate(items: List<MediaItem>, page: Int, pageSize: Int): List<MediaItem> {
        val safePage = page.coerceAtLeast(0)
        val safePageSize = pageSize.coerceAtLeast(1)
        val start = safePage * safePageSize
        if (start >= items.size) return emptyList()
        return items.drop(start).take(safePageSize)
    }

    companion object {
        private const val ID_ROOT = "root"
        private const val ID_SONGS = "songs"
        private const val ID_ALBUMS = "albums"
        private const val ID_ARTISTS = "artists"
        private const val ID_GENRES = "genres"
        private const val TRACK_PREFIX = "track:"
        private const val ALBUM_PREFIX = "album:"
        private const val ARTIST_PREFIX = "artist:"
        private const val GENRE_PREFIX = "genre:"
        private const val PREFERENCES_NAME = "playback_state"
        private const val KEY_TRACK_ID = "track_id"
        private const val KEY_POSITION = "position"
        private const val KEY_QUEUE_IDS = "queue_ids"
        private const val INVALID_TRACK_ID = -1L
    }
}
