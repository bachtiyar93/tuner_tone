package com.bachtiyar.tunertone

import android.content.ContentValues
import android.graphics.Bitmap
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import androidx.test.platform.app.InstrumentationRegistry
import org.jaudiotagger.audio.AudioFileIO
import org.jaudiotagger.tag.FieldKey
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

class MetadataEditTest {
    @Test
    fun writesTagsAndArtworkToAudioFile() {
        listOf("mp3" to "audio/mpeg", "flac" to "audio/flac", "m4a" to "audio/mp4", "ogg" to "audio/ogg")
            .forEach { (extension, mimeType) -> verifyFormat(extension, mimeType) }
    }

    private fun verifyFormat(extension: String, mimeType: String) {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val resolver = context.contentResolver
        val values = ContentValues().apply {
            put(MediaStore.Audio.Media.DISPLAY_NAME, "tunertone-metadata-test.$extension")
            put(MediaStore.Audio.Media.MIME_TYPE, mimeType)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                put(MediaStore.Audio.Media.RELATIVE_PATH, "Music/TunerToneTest")
            }
        }
        val uri = requireNotNull(resolver.insert(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, values))
        val cover = java.io.File.createTempFile("cover-", ".png", context.cacheDir)
        val copy = java.io.File.createTempFile("result-", ".$extension", context.cacheDir)
        try {
            InstrumentationRegistry.getInstrumentation().context.assets.open("metadata-test.$extension").use { input ->
                resolver.openOutputStream(uri)!!.use { input.copyTo(it) }
            }
            val bitmap = Bitmap.createBitmap(2, 2, Bitmap.Config.ARGB_8888)
            cover.outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
            bitmap.recycle()
            val path = resolver.query(uri, arrayOf(MediaStore.Audio.Media.DATA), null, null, null)!!.use { cursor ->
                check(cursor.moveToFirst())
                cursor.getString(0)
            }
            val track = AudioTrack(
                id = 0, title = "Before", artist = "", album = "", durationMs = 1000,
                uri = uri, artworkUri = null, path = path, mimeType = mimeType
            )
            MusicLibrary(context).updateMetadata(track, "After", "Artist", "Album", 2024, Uri.fromFile(cover), "Rock")
            resolver.openInputStream(uri)!!.use { input -> copy.outputStream().use { input.copyTo(it) } }
            val tag = AudioFileIO.read(copy).tag
            assertEquals("After", tag.getFirst(FieldKey.TITLE))
            assertEquals("Artist", tag.getFirst(FieldKey.ARTIST))
            assertEquals("Album", tag.getFirst(FieldKey.ALBUM))
            assertEquals("2024", tag.getFirst(FieldKey.YEAR))
            assertEquals("Rock", tag.getFirst(FieldKey.GENRE))
            assertNotNull(tag.firstArtwork)
            assertArrayEquals(cover.readBytes(), tag.firstArtwork.binaryData)
            val retriever = android.media.MediaMetadataRetriever()
            try {
                retriever.setDataSource(context, uri)
                assertEquals("$extension Android title", "After",
                    retriever.extractMetadata(android.media.MediaMetadataRetriever.METADATA_KEY_TITLE))
                assertTrue(retriever.extractMetadata(android.media.MediaMetadataRetriever.METADATA_KEY_DURATION)!!.toLong() > 0)
            } finally {
                retriever.release()
            }
            var indexedTitle: String? = null
            repeat(50) {
                if (indexedTitle != "After") {
                    Thread.sleep(100)
                    resolver.query(uri, arrayOf(MediaStore.Audio.Media.TITLE), null, null, null)?.use { cursor ->
                        if (cursor.moveToFirst()) indexedTitle = cursor.getString(0)
                    }
                }
            }
            assertEquals("$extension MediaStore title", "After", indexedTitle)
            cover.writeText("not an image")
            val before = copy.readBytes()
            try {
                MusicLibrary(context).updateMetadata(track, "Not saved", "Artist", "Album", 2024, Uri.fromFile(cover))
                fail("Invalid artwork must be rejected")
            } catch (_: MetadataArtworkException) {
                val after = resolver.openInputStream(uri)!!.use { it.readBytes() }
                assertArrayEquals(before, after)
            }
            MusicLibrary(context).updateMetadata(track, "Cleared", "", "", 0, null, "")
            resolver.openInputStream(uri)!!.use { input -> copy.outputStream().use { input.copyTo(it) } }
            val cleared = AudioFileIO.read(copy).tag
            assertEquals("Cleared", cleared.getFirst(FieldKey.TITLE))
            assertEquals("", cleared.getFirst(FieldKey.ARTIST))
            assertEquals("", cleared.getFirst(FieldKey.ALBUM))
            assertEquals("", cleared.getFirst(FieldKey.YEAR))
            assertEquals("", cleared.getFirst(FieldKey.GENRE))
            assertNotNull(cleared.firstArtwork)
        } finally {
            resolver.delete(uri, null, null)
            cover.delete()
            copy.delete()
        }
    }
}
