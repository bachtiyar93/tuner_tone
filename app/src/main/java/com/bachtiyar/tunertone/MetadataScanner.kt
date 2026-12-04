package com.bachtiyar.tunertone

import android.content.Context
import android.net.Uri
import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.util.Calendar
import java.util.Locale

data class OnlineTrackMetadata(
    val title: String,
    val artist: String,
    val album: String,
    val year: Int,
    val genre: String?,
    val artworkUrl: String?
)

data class MetadataFixProposal(
    val track: AudioTrack,
    val proposedTitle: String,
    val proposedArtist: String,
    val proposedAlbum: String,
    val proposedYear: Int,
    val proposedGenre: String?,
    val proposedArtworkUri: Uri? = null,
    val proposedArtworkLabel: String? = null,
    val hasChanges: Boolean = false,
    var isSelected: Boolean = true
)

data class MetadataScanOptions(
    val includeOnline: Boolean = true,
    val fixTitle: Boolean = true,
    val fixArtist: Boolean = true,
    val fixAlbum: Boolean = true,
    val fixYear: Boolean = true,
    val fixGenre: Boolean = true,
    val fixArtwork: Boolean = false
) {
    fun hasAnyFixEnabled(): Boolean = fixTitle || fixArtist || fixAlbum || fixYear || fixGenre || fixArtwork
    fun needsOnlineLookup(): Boolean = includeOnline && hasAnyFixEnabled()
}

object FilenameCleaner {
    private val CLUTTER_PATTERNS = listOf(
        Regex("""(?i)\b(yt1s\.com|y2mate\.is|y2mate\.com|snapsave\.app)\s*-\s*"""),
        Regex("""(?i)\[(official\s+music\s+video|official\s+video|official\s+audio|lyrics?|320kbps|128kbps|hd|4k|mv|full\s+audio)]"""),
        Regex("""(?i)\((official\s+music\s+video|official\s+video|official\s+audio|lyrics?|320kbps|128kbps|hd|4k|mv|audio)\)"""),
        Regex("""(?i)\b(official\s+music\s+video|official\s+video|official\s+audio|lyric\s+video|official\s+lyric\s+video)\b"""),
        Regex("""(?i)\b(320kbps|128kbps|full\s+hd|hd|4k)\b"""),
        Regex("""(?i)\.(mp3|flac|m4a|wav|ogg|aac)$"""),
        Regex("""\s*\[\s*]"""),
        Regex("""\s*\(\s*\)""")
    )
    private val ONLINE_NOISE_PATTERNS = listOf(
        Regex("""(?i)\b(?:www\.)?[a-z0-9-]+\.(?:com|net|org|id|co|io|me|tv|xyz|info)\b"""),
        Regex("""(?i)\b(?:id|no|number)\s*[:#-]?\s*\d{3,}\b"""),
        Regex("""(?i)\b(?:hq|hd|4k|8k|lyrics?|lyric\s+video|official|audio|video|full\s+song|download|ringtone)\b"""),
        Regex("""(?<!\d)\d{5,}(?!\d)"""),
        Regex("""\s*\[\s*]"""),
        Regex("""\s*\(\s*\)""")
    )

    fun cleanString(text: String): String {
        var result = text
        for (pattern in CLUTTER_PATTERNS) {
            result = pattern.replace(result, "")
        }
        result = result.replace('_', ' ')
        result = result.replace(Regex("""\s+"""), " ").trim()
        return result
    }

    fun cleanMetadataField(text: String): String {
        var result = cleanString(text)
        for (pattern in ONLINE_NOISE_PATTERNS) {
            result = pattern.replace(result, " ")
        }
        result = result
            .replace(Regex("""\s+[-–—|:]\s+"""), " - ")
            .replace(Regex("""^\s*[-–—|:]+\s*"""), "")
            .replace(Regex("""\s*[-–—|:]+\s*$"""), "")
            .replace(Regex("""\s+"""), " ")
            .trim()
        return result
    }

    fun cleanArtistField(text: String): String {
        var result = cleanMetadataField(text)
        // remove index prefixes like "06 Justin Bieber" or "1 - Artist"
        result = result
            .replace(Regex("""^\s*0\d+\s+"""), "")
            .replace(Regex("""^\s*\d{1,2}\s*[-._):]\s*"""), "")
            .replace(Regex("""\s+"""), " ")
            .trim()
        return result
    }

    fun canonicalKey(text: String): String =
        text.lowercase(Locale.ROOT).replace(Regex("""[^\p{L}\p{N}]"""), "")

    fun isLikelyMetadataNoise(text: String): Boolean {
        val trimmed = text.trim()
        if (trimmed.isBlank()) return true
        val lower = trimmed.lowercase(Locale.ROOT)
        if (Regex("""\b(?:www\.)?[a-z0-9-]+\.(?:com|net|org|id|co|io|me|tv|xyz|info)\b""").containsMatchIn(lower)) return true
        if (Regex("""\b(?:hq|hd|4k|8k|download|ringtone)\b""").containsMatchIn(lower)) return true
        val letterCount = trimmed.count { it.isLetter() }
        if (letterCount == 0) return true
        val digitCount = trimmed.count { it.isDigit() }
        if (digitCount >= (trimmed.length / 2) && trimmed.length >= 6) return true
        return false
    }

    fun parseArtistAndTitle(rawName: String): Pair<String?, String> {
        val cleaned = cleanString(rawName)
        val separators = listOf(" - ", " – ", " — ")
        for (sep in separators) {
            if (cleaned.contains(sep)) {
                val parts = cleaned.split(sep, limit = 2)
                val artist = parts[0].trim().takeIf { it.isNotBlank() }
                val title = parts[1].trim().takeIf { it.isNotBlank() } ?: cleaned
                return Pair(artist, title)
            }
        }
        return Pair(null, cleaned)
    }
}

class OnlineMetadataFetcher {
    suspend fun fetchMetadata(query: String): OnlineTrackMetadata? = withContext(Dispatchers.IO) {
        try {
            val encodedQuery = URLEncoder.encode(query, "UTF-8")
            val urlString = "https://itunes.apple.com/search?term=$encodedQuery&entity=song&limit=5"
            val url = URL(urlString)
            val connection = (url.openConnection() as HttpURLConnection).apply {
                connectTimeout = 5000
                readTimeout = 5000
                requestMethod = "GET"
                setRequestProperty("User-Agent", "TunerToneMusicApp/1.0")
            }
            if (connection.responseCode != 200) {
                return@withContext null
            }
            val responseText = connection.inputStream.bufferedReader().use { it.readText() }
            val json = JSONObject(responseText)
            val resultCount = json.optInt("resultCount", 0)
            if (resultCount <= 0) return@withContext null

            val candidates = mutableListOf<OnlineTrackMetadata>()
            val results = json.optJSONArray("results")
            for (i in 0 until (results?.length() ?: 0)) {
                val result = results?.optJSONObject(i) ?: continue
                val title = result.optString("trackName", "").takeIf { it.isNotBlank() } ?: continue
                val artist = result.optString("artistName", "").takeIf { it.isNotBlank() } ?: ""
                val album = result.optString("collectionName", "").takeIf { it.isNotBlank() } ?: ""
                val genre = result.optString("primaryGenreName", "").takeIf { it.isNotBlank() }
                val releaseDate = result.optString("releaseDate", "")
                val year = if (releaseDate.length >= 4) {
                    releaseDate.substring(0, 4).toIntOrNull() ?: 0
                } else 0
                val rawArtworkUrl = result.optString("artworkUrl100", "")
                val artworkUrl = if (rawArtworkUrl.isNotBlank()) {
                    rawArtworkUrl.replace("100x100bb.jpg", "600x600bb.jpg")
                } else null
                candidates += OnlineTrackMetadata(
                    title = title,
                    artist = artist,
                    album = album,
                    year = year,
                    genre = genre,
                    artworkUrl = artworkUrl
                )
            }
            if (candidates.isEmpty()) return@withContext null
            candidates.maxByOrNull {
                (if (it.year > 0) 3 else 0) +
                    (if (it.album.isNotBlank()) 2 else 0) +
                    (if (!it.genre.isNullOrBlank()) 1 else 0)
            }
        } catch (e: Exception) {
            Log.w("OnlineMetadataFetcher", "Failed to fetch metadata for query: $query", e)
            null
        }
    }

    suspend fun downloadArtworkToCache(context: Context, artworkUrl: String): Uri? = withContext(Dispatchers.IO) {
        try {
            val url = URL(artworkUrl)
            val connection = (url.openConnection() as HttpURLConnection).apply {
                connectTimeout = 5000
                readTimeout = 5000
            }
            if (connection.responseCode != 200) return@withContext null
            val cacheFile = File(context.cacheDir, "downloaded_art_${System.currentTimeMillis()}.jpg")
            connection.inputStream.use { input ->
                FileOutputStream(cacheFile).use { output ->
                    input.copyTo(output)
                }
            }
            Uri.fromFile(cacheFile)
        } catch (e: Exception) {
            Log.w("OnlineMetadataFetcher", "Failed to download artwork from $artworkUrl", e)
            null
        }
    }
}

class MetadataScanner(private val context: Context) {
    private val itunesFetcher = OnlineMetadataFetcher()
    private val knownGenreKeywords = mapOf(
        "pop" to "Pop",
        "rock" to "Rock",
        "jazz" to "Jazz",
        "classical" to "Classical",
        "dangdut" to "Dangdut",
        "metal" to "Metal",
        "hiphop" to "Hip-Hop",
        "hip hop" to "Hip-Hop",
        "rap" to "Rap",
        "rnb" to "R&B",
        "edm" to "EDM",
        "electronic" to "Electronic",
        "acoustic" to "Acoustic",
        "indie" to "Indie",
        "kpop" to "K-Pop",
        "jpop" to "J-Pop",
        "reggae" to "Reggae",
        "blues" to "Blues",
        "country" to "Country",
        "folk" to "Folk"
    )

    private fun extractYearFromText(text: String): Int {
        val match = Regex("""\b(19\d{2}|20\d{2})\b""").find(text)?.value ?: return 0
        val parsed = match.toIntOrNull() ?: return 0
        val currentYear = Calendar.getInstance().get(Calendar.YEAR) + 1
        return if (parsed in 1900..currentYear) parsed else 0
    }

    private fun extractYearFromTrack(track: AudioTrack, rawName: String): Int {
        val source = listOfNotNull(
            rawName,
            track.title,
            track.album,
            track.relativePath,
            track.path
        ).joinToString(" ")
        return extractYearFromText(source)
    }

    private fun isUnknownAlbumValue(value: String?): Boolean {
        val unknownAlbum = context.getString(R.string.unknown_album)
        val cleaned = FilenameCleaner.cleanMetadataField(value.orEmpty())
        val key = FilenameCleaner.canonicalKey(cleaned)
        return key.isBlank() || key == FilenameCleaner.canonicalKey(unknownAlbum) || key == "unknownalbum"
    }

    private fun isUnknownGenreValue(value: String?): Boolean {
        val cleaned = FilenameCleaner.cleanMetadataField(value.orEmpty())
        val key = FilenameCleaner.canonicalKey(cleaned)
        return key.isBlank() || key == "unknown" || key == "unknowngenre" || key == "genre"
    }

    private fun extractAlbumFromTrack(track: AudioTrack, cleanArtist: String, cleanTitle: String): String {
        val unknownAlbum = context.getString(R.string.unknown_album)
        if (!isUnknownAlbumValue(track.album)) return ""
        val relativeSegments = track.relativePath
            ?.trim('/', '\\')
            ?.split('/', '\\')
            ?.map { it.trim() }
            ?.filter { it.isNotBlank() }
            .orEmpty()
        val pathSegments = track.path
            ?.replace('\\', '/')
            ?.split('/')
            ?.map { it.trim() }
            ?.filter { it.isNotBlank() }
            .orEmpty()
        val candidate = when {
            relativeSegments.isNotEmpty() -> relativeSegments.last()
            pathSegments.size >= 2 -> pathSegments[pathSegments.size - 2]
            else -> ""
        }
        val cleaned = FilenameCleaner.cleanMetadataField(candidate)
        if (cleaned.isBlank()) return ""
        if (FilenameCleaner.isLikelyMetadataNoise(cleaned)) return ""
        if (FilenameCleaner.canonicalKey(cleaned) == FilenameCleaner.canonicalKey(unknownAlbum)) return ""
        val candidateKey = FilenameCleaner.canonicalKey(cleaned)
        val artistKey = FilenameCleaner.canonicalKey(cleanArtist)
        val titleKey = FilenameCleaner.canonicalKey(cleanTitle)
        if (candidateKey == artistKey || candidateKey == titleKey) return ""
        if (Regex("""(?i)\b(music|audio|downloads?|lagu|songs?|mp3|recordings?|storage|emulated)\b""").containsMatchIn(cleaned)) return ""
        if (cleaned.length < 3 || cleaned.length > 40) return ""
        return cleaned
    }

    private fun extractGenreFromTrack(track: AudioTrack): String? {
        if (!isUnknownGenreValue(track.genre)) return null
        val segments = buildList {
            addAll(
                track.relativePath
                    ?.trim('/', '\\')
                    ?.split('/', '\\')
                    ?.map { it.trim() }
                    ?.filter { it.isNotBlank() }
                    .orEmpty()
            )
            addAll(
                track.path
                    ?.replace('\\', '/')
                    ?.split('/')
                    ?.map { it.trim() }
                    ?.filter { it.isNotBlank() }
                    .orEmpty()
            )
        }
        val normalized = segments
            .flatMap { it.lowercase(Locale.ROOT).split(Regex("""[^a-z0-9+&-]+""")) }
            .map { it.trim() }
            .filter { it.length >= 3 }
            .toSet()
        return knownGenreKeywords.entries.firstOrNull { (key, _) ->
            key in normalized
        }?.value
    }

    private fun tokenSet(text: String): Set<String> =
        text.lowercase(Locale.ROOT)
            .split(Regex("""\s+"""))
            .map { it.trim() }
            .filter { it.length >= 2 && it.any(Char::isLetterOrDigit) }
            .toSet()

    private fun tokenOverlapRatio(left: String, right: String): Float {
        val leftTokens = tokenSet(left)
        val rightTokens = tokenSet(right)
        if (leftTokens.isEmpty() || rightTokens.isEmpty()) return 0f
        val overlap = leftTokens.intersect(rightTokens).size.toFloat()
        return overlap / minOf(leftTokens.size, rightTokens.size).toFloat()
    }

    private fun looksCleanAndSpecific(text: String): Boolean {
        if (text.isBlank()) return false
        if (FilenameCleaner.isLikelyMetadataNoise(text)) return false
        val letters = text.count { it.isLetter() }
        return letters >= 3
    }

    private fun resolveBestField(
        existing: String,
        localClean: String,
        candidates: List<String>,
        clean: (String) -> String,
        allowSingleSource: Boolean = false,
        requireSimilarityIfExistingLooksClean: Boolean = true,
        unknownAliases: Set<String> = emptySet()
    ): String {
        val existingClean = clean(existing)
        val existingKey = FilenameCleaner.canonicalKey(existingClean)
        val localKey = FilenameCleaner.canonicalKey(localClean)
        val normalized = candidates
            .map(clean)
            .filter { it.isNotBlank() && !FilenameCleaner.isLikelyMetadataNoise(it) }
        if (normalized.isEmpty()) return existing

        val grouped = normalized.groupBy { FilenameCleaner.canonicalKey(it) }
            .filterKeys { it.isNotBlank() }
        if (grouped.isEmpty()) return existing

        val best = grouped.maxByOrNull { it.value.size } ?: return existing
        val bestKey = best.key
        val bestValue = best.value.first()
        val agreedByMultipleSources = best.value.size >= 2
        val agreesWithLocal = localKey.isNotBlank() && localKey == bestKey
        val unknownAliasKeys = unknownAliases.map { FilenameCleaner.canonicalKey(clean(it)) }.toSet()
        val existingIsUnknown = existingClean.isBlank() ||
            existingClean == context.getString(R.string.unknown_artist) ||
            (existingKey.isNotBlank() && existingKey in unknownAliasKeys)
        val trusted = agreedByMultipleSources || agreesWithLocal || existingIsUnknown || allowSingleSource
        if (!trusted) return existing

        // Preserve user-correct formatting (apostrophe/case/punctuation) when canonical form already matches.
        if (existingKey.isNotBlank() && existingKey == bestKey) return existing

        if (requireSimilarityIfExistingLooksClean && !existingIsUnknown && looksCleanAndSpecific(existingClean)) {
            val overlapWithExisting = tokenOverlapRatio(existingClean, bestValue)
            val overlapWithLocal = tokenOverlapRatio(localClean, bestValue)
            val conservativeMatch = overlapWithExisting >= 0.6f || overlapWithLocal >= 0.7f
            if (!conservativeMatch) return existing
        }

        return bestValue
    }

    private fun findBestArtworkMatch(
        candidates: List<OnlineTrackMetadata>,
        targetTitle: String,
        targetArtist: String
    ): Pair<OnlineTrackMetadata, Int>? {
        val titleKey = FilenameCleaner.canonicalKey(FilenameCleaner.cleanMetadataField(targetTitle))
        val artistKey = FilenameCleaner.canonicalKey(FilenameCleaner.cleanArtistField(targetArtist))
        val ranked = candidates
            .filter { !it.artworkUrl.isNullOrBlank() }
            .map { candidate ->
                val candidateTitleKey = FilenameCleaner.canonicalKey(FilenameCleaner.cleanMetadataField(candidate.title))
                val candidateArtistKey = FilenameCleaner.canonicalKey(FilenameCleaner.cleanArtistField(candidate.artist))
                val score = when {
                    candidateTitleKey == titleKey && candidateArtistKey == artistKey -> 3
                    candidateTitleKey == titleKey -> 2
                    artistKey.isNotBlank() && candidateArtistKey == artistKey -> 1
                    else -> 0
                }
                candidate to score
            }
            .filter { it.second > 0 }
            .sortedByDescending { it.second }
        return ranked.firstOrNull()
    }

    private fun buildArtworkLabel(candidate: OnlineTrackMetadata): String {
        val artist = FilenameCleaner.cleanArtistField(candidate.artist)
        val title = FilenameCleaner.cleanMetadataField(candidate.title)
        return if (artist.isNotBlank() && title.isNotBlank()) "$artist - $title" else title.ifBlank { artist }
    }

    private fun buildOnlineQueryCandidates(
        track: AudioTrack,
        queryTitle: String,
        queryArtist: String?
    ): List<String> {
        val unknownArtist = context.getString(R.string.unknown_artist)
        val rawTitle = FilenameCleaner.cleanString(track.title)
        val rawArtist = FilenameCleaner.cleanArtistField(track.artist)
            .takeIf { it.isNotBlank() && it != unknownArtist && !FilenameCleaner.isLikelyMetadataNoise(it) }
        val candidates = mutableListOf<String>()
        if (!queryArtist.isNullOrBlank() && queryTitle.isNotBlank()) candidates += "$queryArtist $queryTitle"
        if (queryTitle.isNotBlank()) candidates += queryTitle
        if (rawTitle.isNotBlank()) candidates += rawTitle
        if (!rawArtist.isNullOrBlank() && rawTitle.isNotBlank()) candidates += "$rawArtist $rawTitle"
        if (!rawArtist.isNullOrBlank()) candidates += rawArtist
        return candidates
            .map { it.trim() }
            .filter { it.isNotBlank() }
            .distinctBy { FilenameCleaner.canonicalKey(it) }
    }

    suspend fun scanTracks(
        tracks: List<AudioTrack>,
        options: MetadataScanOptions = MetadataScanOptions(),
        onProgress: (scanned: Int, total: Int, currentTrackName: String) -> Unit
    ): List<MetadataFixProposal> = withContext(Dispatchers.Default) {
        if (!options.hasAnyFixEnabled()) return@withContext emptyList()
        val proposals = mutableListOf<MetadataFixProposal>()
        val total = tracks.size

        tracks.forEachIndexed { index, track ->
            val rawName = when {
                !track.displayName.isNullOrBlank() -> track.displayName.substringBeforeLast('.', track.displayName)
                !track.path.isNullOrBlank() -> track.path.substringAfterLast(File.separatorChar)
                else -> track.title
            }
            val (parsedArtist, parsedTitle) = FilenameCleaner.parseArtistAndTitle(rawName)
            val cleanTitle = FilenameCleaner.cleanMetadataField(
                parsedTitle.ifEmpty { FilenameCleaner.cleanString(track.title) }
            )
            val cleanArtist = FilenameCleaner.cleanArtistField(
                parsedArtist ?: FilenameCleaner.cleanArtistField(track.artist)
            )

            onProgress(index + 1, total, track.title)

            var proposedTitle = track.title
            var proposedArtist = track.artist
            var proposedAlbum = track.album
            var proposedYear = track.year
            var proposedGenre = track.genre
            var proposedArtworkUri: Uri? = null
            var proposedArtworkLabel: String? = null
            var onlineMatched = !options.needsOnlineLookup()

            if (!options.includeOnline) {
                if (options.fixTitle && cleanTitle.isNotBlank()) {
                    proposedTitle = cleanTitle
                }
                if (options.fixArtist && cleanArtist.isNotBlank() && cleanArtist != context.getString(R.string.unknown_artist)) {
                    proposedArtist = cleanArtist
                }
            }

            val queryTitle = cleanTitle.ifBlank { FilenameCleaner.cleanMetadataField(track.title) }
            val queryArtist = cleanArtist.takeIf { it.isNotBlank() && it != context.getString(R.string.unknown_artist) }
            if (options.needsOnlineLookup() && (queryTitle.isNotBlank() || !queryArtist.isNullOrBlank())) {
                val searchQueries = buildOnlineQueryCandidates(track, queryTitle, queryArtist)
                val onlineResults = mutableListOf<OnlineTrackMetadata>()
                for (query in searchQueries) {
                    val result = runCatching { itunesFetcher.fetchMetadata(query) }.getOrNull()
                    if (result != null) {
                        onlineResults += result
                    }
                    // Keep API usage light and avoid throttling: 2 good candidates are enough.
                    if (onlineResults.size >= 2) break
                }
                val distinctOnlineResults = onlineResults
                    .distinctBy { "${FilenameCleaner.canonicalKey(it.artist)}|${FilenameCleaner.canonicalKey(it.title)}" }
                if (distinctOnlineResults.isNotEmpty()) {
                    onlineMatched = true

                    if (options.fixTitle) {
                        proposedTitle = resolveBestField(
                            existing = track.title,
                            localClean = cleanTitle,
                            candidates = distinctOnlineResults.map { it.title },
                            clean = FilenameCleaner::cleanMetadataField
                        )
                    }
                    if (options.fixArtist) {
                        proposedArtist = resolveBestField(
                            existing = track.artist,
                            localClean = cleanArtist,
                            candidates = distinctOnlineResults.map { it.artist },
                            clean = FilenameCleaner::cleanArtistField,
                            unknownAliases = setOf(context.getString(R.string.unknown_artist), "Unknown Artist", "Unknown")
                        )
                    }
                    if (options.fixAlbum) {
                        val existingAlbumUnknown = isUnknownAlbumValue(track.album)
                        proposedAlbum = resolveBestField(
                            existing = track.album,
                            localClean = FilenameCleaner.cleanMetadataField(track.album),
                            candidates = distinctOnlineResults.map { it.album },
                            clean = FilenameCleaner::cleanMetadataField,
                            allowSingleSource = existingAlbumUnknown,
                            requireSimilarityIfExistingLooksClean = !existingAlbumUnknown,
                            unknownAliases = setOf(context.getString(R.string.unknown_album), "Unknown Album", "Unknown")
                        )
                        if (existingAlbumUnknown &&
                            FilenameCleaner.canonicalKey(proposedAlbum) == FilenameCleaner.canonicalKey(track.album)
                        ) {
                            val albumFromPath = extractAlbumFromTrack(track, cleanArtist, cleanTitle)
                            if (albumFromPath.isNotBlank()) proposedAlbum = albumFromPath
                        }
                    }
                    if (options.fixYear) {
                        val validYears = distinctOnlineResults.map { it.year }.filter { it > 0 }
                        if (validYears.isNotEmpty()) {
                            proposedYear = validYears.groupingBy { it }.eachCount().maxByOrNull { it.value }?.key ?: proposedYear
                        }
                        if (proposedYear <= 0 || proposedYear == track.year) {
                            val yearFromName = extractYearFromTrack(track, rawName)
                            if (yearFromName > 0) proposedYear = yearFromName
                        }
                    }
                    if (options.fixGenre) {
                        val validGenres = distinctOnlineResults.mapNotNull { it.genre?.takeIf { g -> !g.isNullBackup() } }
                        if (validGenres.isNotEmpty()) {
                            val existingGenreUnknown = isUnknownGenreValue(track.genre)
                            val resolvedGenre = resolveBestField(
                                existing = track.genre.orEmpty(),
                                localClean = FilenameCleaner.cleanMetadataField(track.genre.orEmpty()),
                                candidates = validGenres,
                                clean = FilenameCleaner::cleanMetadataField,
                                allowSingleSource = existingGenreUnknown,
                                requireSimilarityIfExistingLooksClean = !existingGenreUnknown,
                                unknownAliases = setOf("Unknown", "Unknown Genre", "Genre")
                            )
                            if (resolvedGenre.isNotBlank()) proposedGenre = resolvedGenre
                        } else if (isUnknownGenreValue(proposedGenre)) {
                            proposedGenre = extractGenreFromTrack(track)
                        }
                    }

                    if (options.fixArtwork) {
                        val artworkUrl = distinctOnlineResults.firstNotNullOfOrNull { it.artworkUrl }
                        val artworkCandidate = findBestArtworkMatch(
                            candidates = distinctOnlineResults,
                            targetTitle = proposedTitle,
                            targetArtist = proposedArtist
                        )
                        val artworkScore = artworkCandidate?.second ?: 0
                        val matchedArtworkUrl = when {
                            artworkCandidate != null -> artworkCandidate.first.artworkUrl
                            track.artworkUri == null -> artworkUrl
                            else -> null
                        }
                        val allowArtworkReplace = track.artworkUri == null || artworkScore >= 2
                        if (allowArtworkReplace && matchedArtworkUrl != null) {
                            proposedArtworkUri = itunesFetcher.downloadArtworkToCache(context, matchedArtworkUrl)
                            if (proposedArtworkUri != null && artworkCandidate != null) {
                                proposedArtworkLabel = buildArtworkLabel(artworkCandidate.first)
                            }
                        }
                    }
                }
            }
            if (options.needsOnlineLookup() && !onlineMatched) {
                // Fallback: if online source misses/fails, keep scan running and only apply safe local cleanup fields.
                if (options.fixTitle && cleanTitle.isNotBlank()) {
                    proposedTitle = cleanTitle
                }
                if (options.fixArtist && cleanArtist.isNotBlank() && cleanArtist != context.getString(R.string.unknown_artist)) {
                    proposedArtist = cleanArtist
                }
                if (options.fixYear) {
                    val yearFromName = extractYearFromTrack(track, rawName)
                    if (yearFromName > 0) proposedYear = yearFromName
                }
                if (options.fixAlbum) {
                    val albumFromPath = extractAlbumFromTrack(track, cleanArtist, cleanTitle)
                    if (albumFromPath.isNotBlank()) proposedAlbum = albumFromPath
                }
                if (options.fixGenre && isUnknownGenreValue(proposedGenre)) {
                    proposedGenre = extractGenreFromTrack(track)
                }
            }

            val hasTitleChange = options.fixTitle && proposedTitle.isNotBlank() && proposedTitle != track.title
            val hasArtistChange = options.fixArtist && proposedArtist.isNotBlank() && proposedArtist != track.artist
            val hasAlbumChange = options.fixAlbum && proposedAlbum.isNotBlank() && proposedAlbum != track.album
            val hasYearChange = options.fixYear && proposedYear > 0 && proposedYear != track.year
            val hasGenreChange = options.fixGenre && proposedGenre != null && proposedGenre != track.genre
            val hasArtChange = options.fixArtwork && proposedArtworkUri != null

            val hasChanges = hasTitleChange || hasArtistChange || hasAlbumChange || hasYearChange || hasGenreChange || hasArtChange

            proposals.add(
                MetadataFixProposal(
                    track = track,
                    proposedTitle = if (proposedTitle.isBlank()) track.title else proposedTitle,
                    proposedArtist = if (proposedArtist.isBlank()) track.artist else proposedArtist,
                    proposedAlbum = if (proposedAlbum.isBlank()) track.album else proposedAlbum,
                    proposedYear = proposedYear,
                    proposedGenre = proposedGenre,
                    proposedArtworkUri = proposedArtworkUri,
                    proposedArtworkLabel = proposedArtworkLabel,
                    hasChanges = hasChanges,
                    isSelected = hasChanges
                )
            )
        }

        proposals
    }

    private fun String?.isNullBackup(): Boolean = this.isNullOrBlank() || this == "Unknown"
}
