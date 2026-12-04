package com.bachtiyar.tunertone

import android.content.ContentUris
import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import android.util.Log
import org.jaudiotagger.audio.AudioFileIO
import org.jaudiotagger.tag.FieldKey
import org.jaudiotagger.tag.images.AndroidArtwork
import java.io.File
import java.io.IOException

class MetadataFormatException : IOException()
class MetadataArtworkException : IOException()
class MetadataRestoreException(cause: Throwable) : IOException(cause)

data class AudioTrack(
    val id: Long,
    val title: String,
    val artist: String,
    val album: String,
    val durationMs: Long,
    val uri: Uri,
    val artworkUri: Uri?,
    val genre: String? = null,
    val path: String? = null,
    val relativePath: String? = null,
    val displayName: String? = null,
    val sizeBytes: Long = 0L,
    val mimeType: String? = null,
    val year: Int = 0
)

class MusicLibrary(private val context: Context) {
    private fun sanitizeFilePart(value: String): String =
        value
            .replace(Regex("""[\\/:*?"<>|]"""), " ")
            .replace(Regex("""[\u0000-\u001F]"""), " ")
            .replace(Regex("""\s+"""), " ")
            .trim()

    private fun resolveExtension(track: AudioTrack): String {
        val fromDisplayName = track.displayName?.substringAfterLast('.', "")
            ?.takeIf { it.isNotBlank() && it != track.displayName }
        val fromPath = track.path?.substringAfterLast('.', "")?.takeIf { it.isNotBlank() }
        val fromMime = when (track.mimeType?.lowercase()) {
            "audio/mpeg" -> "mp3"
            "audio/flac", "audio/x-flac" -> "flac"
            "audio/mp4", "audio/x-m4a" -> "m4a"
            "audio/ogg", "application/ogg" -> "ogg"
            else -> ""
        }
        return (fromDisplayName ?: fromPath ?: fromMime).lowercase()
    }

    fun renameTrackFile(track: AudioTrack, artist: String, title: String): Boolean {
        val safeTitle = sanitizeFilePart(title).take(100)
        if (safeTitle.isBlank()) return false
        val unknownArtistKey = context.getString(R.string.unknown_artist).lowercase()
        val safeArtist = sanitizeFilePart(artist)
            .take(60)
            .takeIf { it.isNotBlank() && it.lowercase() != unknownArtistKey && it.lowercase() != "unknown" }
        val baseName = if (safeArtist != null) "$safeArtist - $safeTitle" else safeTitle
        val extension = resolveExtension(track)
        val targetDisplayName = if (extension.isNotBlank()) "$baseName.$extension" else baseName
        val currentDisplayName = track.displayName
            ?: track.path?.substringAfterLast(File.separatorChar)
            ?: ""
        if (targetDisplayName.equals(currentDisplayName, ignoreCase = true)) return false

        val resolver = context.contentResolver
        val values = ContentValues().apply {
            put(MediaStore.MediaColumns.DISPLAY_NAME, targetDisplayName)
        }
        val updatedRows = runCatching { resolver.update(track.uri, values, null, null) }.getOrNull() ?: 0
        if (updatedRows > 0) {
            track.path?.let { path ->
                runCatching { android.media.MediaScannerConnection.scanFile(context, arrayOf(path), null, null) }
            }
            return true
        }

        val currentPath = track.path ?: return false
        val sourceFile = File(currentPath)
        val parent = sourceFile.parentFile ?: return false
        val destination = File(parent, targetDisplayName)
        if (!sourceFile.exists() || destination.exists()) return false
        val renamed = sourceFile.renameTo(destination)
        if (renamed) {
            runCatching {
                android.media.MediaScannerConnection.scanFile(
                    context,
                    arrayOf(sourceFile.absolutePath, destination.absolutePath),
                    null,
                    null
                )
            }
        }
        return renamed
    }

    fun loadTracks(): List<AudioTrack> {
        val projection = mutableListOf(
            MediaStore.Audio.Media._ID,
            MediaStore.Audio.Media.TITLE,
            MediaStore.Audio.Media.ARTIST,
            MediaStore.Audio.Media.ALBUM,
            MediaStore.Audio.Media.DISPLAY_NAME,
            MediaStore.Audio.Media.DURATION,
            MediaStore.Audio.Media.ALBUM_ID,
            MediaStore.Audio.Media.DATA,
            MediaStore.Audio.Media.SIZE,
            MediaStore.Audio.Media.MIME_TYPE,
            MediaStore.Audio.Media.YEAR
        )
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            projection.add(MediaStore.Audio.Media.RELATIVE_PATH)
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            projection.add(MediaStore.Audio.AudioColumns.GENRE)
        }
        val tracks = mutableListOf<AudioTrack>()

        fun query(columns: List<String>) = context.contentResolver.query(
            MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,
            columns.toTypedArray(),
            "${MediaStore.Audio.Media.IS_MUSIC} != 0",
            null,
            "${MediaStore.Audio.Media.TITLE} COLLATE NOCASE ASC"
        )
        val cursor = try {
            query(projection)
        } catch (exception: IllegalArgumentException) {
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) throw exception
            Log.w("MusicLibrary", "Genre metadata is unsupported; loading without it", exception)
            query(projection - MediaStore.Audio.AudioColumns.GENRE)
        }
        cursor?.use { cursor ->
            val idColumn = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media._ID)
            val titleColumn = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.TITLE)
            val artistColumn = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ARTIST)
            val albumColumn = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM)
            val displayNameColumn = cursor.getColumnIndex(MediaStore.Audio.Media.DISPLAY_NAME)
            val durationColumn = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DURATION)
            val albumIdColumn = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM_ID)
            val genreColumn = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                cursor.getColumnIndex(MediaStore.Audio.AudioColumns.GENRE)
            } else -1

            val dataColumn = cursor.getColumnIndex(MediaStore.Audio.Media.DATA)
            val sizeColumn = cursor.getColumnIndex(MediaStore.Audio.Media.SIZE)
            val mimeColumn = cursor.getColumnIndex(MediaStore.Audio.Media.MIME_TYPE)
            val yearColumn = cursor.getColumnIndex(MediaStore.Audio.Media.YEAR)
            val relativeColumn = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                cursor.getColumnIndex(MediaStore.Audio.Media.RELATIVE_PATH)
            } else -1

            while (cursor.moveToNext()) {
                val id = cursor.getLong(idColumn)
                val albumId = cursor.getLong(albumIdColumn)
                tracks += AudioTrack(
                    id = id,
                    title = cursor.getString(titleColumn)?.takeIf(String::isNotBlank)
                        ?: context.getString(R.string.unknown_title),
                    artist = cursor.getString(artistColumn)?.takeIf(String::isNotBlank)
                        ?: context.getString(R.string.unknown_artist),
                    album = cursor.getString(albumColumn)?.takeIf(String::isNotBlank)
                        ?: context.getString(R.string.unknown_album),
                    durationMs = cursor.getLong(durationColumn),
                    uri = ContentUris.withAppendedId(
                        MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,
                        id
                    ),
                    artworkUri = albumId.takeIf { it > 0 }?.let {
                        ContentUris.withAppendedId(ALBUM_ART_URI, it)
                    },
                    genre = if (genreColumn >= 0) {
                        cursor.getString(genreColumn)?.trim()?.takeIf(String::isNotEmpty)
                    } else null,
                    path = if (dataColumn >= 0) cursor.getString(dataColumn) else null,
                    relativePath = if (relativeColumn >= 0) cursor.getString(relativeColumn) else null,
                    displayName = if (displayNameColumn >= 0) cursor.getString(displayNameColumn) else null,
                    sizeBytes = if (sizeColumn >= 0) cursor.getLong(sizeColumn) else 0L,
                    mimeType = if (mimeColumn >= 0) cursor.getString(mimeColumn) else null,
                    year = if (yearColumn >= 0) cursor.getInt(yearColumn) else 0
                )
            }
        }
        return tracks
    }

    fun updateMetadata(
        track: AudioTrack,
        title: String,
        artist: String,
        album: String,
        year: Int,
        artwork: Uri?,
        genre: String? = null
    ) {
        val extension = track.path?.substringAfterLast('.', "")?.lowercase()?.takeIf { it.isNotBlank() }
            ?: when (track.mimeType) {
                "audio/mpeg" -> "mp3"
                "audio/flac", "audio/x-flac" -> "flac"
                "audio/mp4", "audio/x-m4a" -> "m4a"
                "audio/ogg", "application/ogg" -> "ogg"
                else -> ""
            }
        if (extension !in setOf("mp3", "flac", "m4a", "mp4", "ogg")) throw MetadataFormatException()
        val resolver = context.contentResolver
        resolver.openFileDescriptor(track.uri, "rw")?.use { }
            ?: throw IOException("Could not open audio file for writing")
        val backup = File.createTempFile("metadata-backup-", ".$extension", context.noBackupFilesDir)
        val edited = File.createTempFile("metadata-edit-", ".$extension", context.cacheDir)
        var retainBackup = false
        try {
            val input = resolver.openInputStream(track.uri) ?: throw IOException("Could not read audio file")
            input.use { source -> backup.outputStream().use { source.copyTo(it) } }
            backup.copyTo(edited, overwrite = true)
            val audio = AudioFileIO.read(edited)
            val tag = audio.tagOrCreateAndSetDefault
            tag.setField(FieldKey.TITLE, title)
            tag.setField(FieldKey.ARTIST, artist)
            tag.setField(FieldKey.ALBUM, album)
            if (year > 0) tag.setField(FieldKey.YEAR, year.toString()) else tag.deleteField(FieldKey.YEAR)
            if (genre != null) {
                if (genre.isBlank()) tag.deleteField(FieldKey.GENRE) else tag.setField(FieldKey.GENRE, genre)
            }
            var imageData: ByteArray? = null
            if (artwork != null) {
                val image = resolver.openInputStream(artwork)?.use { stream ->
                    val buffer = ByteArray(8192)
                    val bytes = java.io.ByteArrayOutputStream()
                    while (true) {
                        val count = stream.read(buffer)
                        if (count < 0) break
                        if (bytes.size() + count > 10 * 1024 * 1024) throw MetadataArtworkException()
                        bytes.write(buffer, 0, count)
                    }
                    bytes.toByteArray()
                } ?: throw IOException("Could not read artwork")
                val options = android.graphics.BitmapFactory.Options().apply { inJustDecodeBounds = true }
                android.graphics.BitmapFactory.decodeByteArray(image, 0, image.size, options)
                if (options.outMimeType != "image/jpeg" && options.outMimeType != "image/png") {
                    throw MetadataArtworkException()
                }
                imageData = image
                val cover = object : AndroidArtwork() {
                    override fun setImageFromData(): Boolean = true
                }.apply {
                    binaryData = image
                    mimeType = options.outMimeType
                    pictureType = 3
                    width = options.outWidth
                    height = options.outHeight
                }
                tag.deleteArtworkField()
                tag.setField(cover)
            }
            audio.commit()
            val savedTag = AudioFileIO.read(edited).tag
            if (savedTag.getFirst(FieldKey.TITLE) != title ||
                savedTag.getFirst(FieldKey.ARTIST) != artist ||
                savedTag.getFirst(FieldKey.ALBUM) != album ||
                savedTag.getFirst(FieldKey.YEAR) != (if (year > 0) year.toString() else "") ||
                (genre != null && savedTag.getFirst(FieldKey.GENRE) != genre) ||
                (imageData != null && savedTag.firstArtwork?.binaryData?.contentEquals(imageData) != true)
            ) throw IOException("The audio tags could not be verified")
            retainBackup = true
            try {
                resolver.openOutputStream(track.uri, "rwt")?.use { output ->
                    edited.inputStream().use { it.copyTo(output) }
                } ?: throw IOException("Could not write audio file")
                runCatching {
                    val values = ContentValues().apply {
                        put(MediaStore.Audio.Media.TITLE, title)
                        put(MediaStore.Audio.Media.ARTIST, artist)
                        put(MediaStore.Audio.Media.ALBUM, album)
                        if (year > 0) put(MediaStore.Audio.Media.YEAR, year) else putNull(MediaStore.Audio.Media.YEAR)
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R && genre != null) {
                            if (genre.isBlank()) putNull(MediaStore.Audio.AudioColumns.GENRE) else put(MediaStore.Audio.AudioColumns.GENRE, genre)
                        }
                    }
                    resolver.update(track.uri, values, null, null)
                }.onFailure { syncFailure ->
                    Log.w("MusicLibrary", "Could not sync MediaStore metadata for ${track.uri}", syncFailure)
                }
                retainBackup = false
            } catch (writeFailure: Exception) {
                try {
                    resolver.openOutputStream(track.uri, "rwt")?.use { output ->
                        backup.inputStream().use { it.copyTo(output) }
                    } ?: throw IOException("Could not restore audio file")
                    retainBackup = false
                } catch (restoreFailure: Exception) {
                    Log.e("MusicLibrary", "Original audio retained at ${backup.absolutePath}", restoreFailure)
                    throw MetadataRestoreException(restoreFailure).apply { addSuppressed(writeFailure) }
                }
                throw writeFailure
            }
            track.path?.let { path ->
                try {
                    android.media.MediaScannerConnection.scanFile(context, arrayOf(path), null, null)
                } catch (exception: RuntimeException) {
                    Log.w("MusicLibrary", "Could not request a media rescan", exception)
                }
            }
        } finally {
            edited.delete()
            if (!retainBackup) backup.delete()
        }
    }

    companion object {
        private val ALBUM_ART_URI = Uri.parse("content://media/external/audio/albumart")
    }
}
