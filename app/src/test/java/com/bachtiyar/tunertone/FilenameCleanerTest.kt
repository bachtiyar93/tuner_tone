package com.bachtiyar.tunertone

import org.junit.Assert.assertEquals
import org.junit.Test

class FilenameCleanerTest {

    @Test
    fun testCleanStringRemovesClutterTags() {
        val raw1 = "yt1s.com - Cold Play - Yellow [Official Video].mp3"
        val cleaned1 = FilenameCleaner.cleanString(raw1)
        assertEquals("Cold Play - Yellow", cleaned1)

        val raw2 = "Adele - Hello (Official Audio) [320kbps].flac"
        val cleaned2 = FilenameCleaner.cleanString(raw2)
        assertEquals("Adele - Hello", cleaned2)
    }

    @Test
    fun testParseArtistAndTitle() {
        val raw = "yt1s.com - Queen - Bohemian Rhapsody [Official Music Video].mp3"
        val (artist, title) = FilenameCleaner.parseArtistAndTitle(raw)
        assertEquals("Queen", artist)
        assertEquals("Bohemian Rhapsody", title)
    }

    @Test
    fun testCleanMetadataFieldRemovesOnlineNoise() {
        val raw = "Coldplay Number 839201 hq www.music-share.id"
        val cleaned = FilenameCleaner.cleanMetadataField(raw)
        assertEquals("Coldplay", cleaned)
    }

    @Test
    fun testCleanMetadataFieldRemovesLeadingTrackNumberFromArtist() {
        val raw = "06 Justin Bieber"
        val cleaned = FilenameCleaner.cleanArtistField(raw)
        assertEquals("Justin Bieber", cleaned)
    }

    @Test
    fun testCleanTitleDoesNotRemoveLegitNumericPrefix() {
        val raw = "21 Guns"
        val cleaned = FilenameCleaner.cleanMetadataField(raw)
        assertEquals("21 Guns", cleaned)
    }

    @Test
    fun testCanonicalKeyTreatsApostropheAndSpaceAsSameBaseName() {
        val withApostrophe = FilenameCleaner.canonicalKey("D'bagindas")
        val withSpace = FilenameCleaner.canonicalKey("D Bagindas")
        assertEquals(withApostrophe, withSpace)
    }

    @Test
    fun testIsLikelyMetadataNoiseDetectsDomainAndPromoTokens() {
        val noisy = "download lagu hq music123.com"
        val clean = "Bohemian Rhapsody"
        assertEquals(true, FilenameCleaner.isLikelyMetadataNoise(noisy))
        assertEquals(false, FilenameCleaner.isLikelyMetadataNoise(clean))
    }
}
