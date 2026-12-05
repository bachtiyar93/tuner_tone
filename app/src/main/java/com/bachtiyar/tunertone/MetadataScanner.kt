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
    val fixArtwork: Boolean = false,
    val renameFilesOnApply: Boolean = false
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
    suspend fun fetchMetadataCandidates(query: String, limit: Int = 6): List<OnlineTrackMetadata> = withContext(Dispatchers.IO) {
        try {
            val encodedQuery = URLEncoder.encode(query, "UTF-8")
            val safeLimit = limit.coerceIn(1, 25)
            val urlString = "https://itunes.apple.com/search?term=$encodedQuery&entity=song&limit=$safeLimit"
            val url = URL(urlString)
            val connection = (url.openConnection() as HttpURLConnection).apply {
                connectTimeout = 5000
                readTimeout = 5000
                requestMethod = "GET"
                setRequestProperty("User-Agent", "TunerToneMusicApp/1.0")
            }
            if (connection.responseCode != 200) {
                return@withContext emptyList()
            }
            val responseText = connection.inputStream.bufferedReader().use { it.readText() }
            val json = JSONObject(responseText)
            val resultCount = json.optInt("resultCount", 0)
            if (resultCount <= 0) return@withContext emptyList()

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
            candidates
        } catch (e: Exception) {
            Log.w("OnlineMetadataFetcher", "Failed to fetch metadata for query: $query", e)
            emptyList()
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

    private fun candidateMatchScore(
        candidate: OnlineTrackMetadata,
        targetTitle: String,
        targetArtist: String?
    ): Int {
        val cTitle = FilenameCleaner.cleanMetadataField(candidate.title)
        val cArtist = FilenameCleaner.cleanArtistField(candidate.artist)
        if (FilenameCleaner.isLikelyMetadataNoise(cTitle) || FilenameCleaner.isLikelyMetadataNoise(cArtist)) return -100

        val tTitle = FilenameCleaner.cleanMetadataField(targetTitle)
        val tArtist = targetArtist?.let { FilenameCleaner.cleanArtistField(it) }.orEmpty()
        val cTitleKey = FilenameCleaner.canonicalKey(cTitle)
        val cArtistKey = FilenameCleaner.canonicalKey(cArtist)
        val tTitleKey = FilenameCleaner.canonicalKey(tTitle)
        val tArtistKey = FilenameCleaner.canonicalKey(tArtist)

        var score = 0
        if (tTitleKey.isNotBlank()) {
            score += when {
                cTitleKey == tTitleKey -> 6
                tokenOverlapRatio(cTitle, tTitle) >= 0.7f -> 4
                tokenOverlapRatio(cTitle, tTitle) >= 0.5f -> 2
                else -> -2
            }
        }
        if (tArtistKey.isNotBlank()) {
            score += when {
                cArtistKey == tArtistKey -> 5
                tokenOverlapRatio(cArtist, tArtist) >= 0.7f -> 3
                tokenOverlapRatio(cArtist, tArtist) >= 0.5f -> 1
                else -> -3
            }
        }
        return score
    }

    private fun selectStrongCandidates(
        rankedCandidates: List<Pair<OnlineTrackMetadata, Int>>,
        targetTitle: String,
        hasArtistQuery: Boolean
    ): List<OnlineTrackMetadata> {
        val minScore = if (hasArtistQuery) 6 else 4
        val targetTitleClean = FilenameCleaner.cleanMetadataField(targetTitle)
        val targetTitleKey = FilenameCleaner.canonicalKey(targetTitleClean)
        return rankedCandidates
            .filter { (candidate, score) ->
                if (score >= minScore) return@filter true
                val candidateTitleClean = FilenameCleaner.cleanMetadataField(candidate.title)
                val candidateTitleKey = FilenameCleaner.canonicalKey(candidateTitleClean)
                if (targetTitleKey.isNotBlank() && candidateTitleKey == targetTitleKey && score >= 3) {
                    return@filter true
                }
                val titleOverlap = tokenOverlapRatio(candidateTitleClean, targetTitleClean)
                titleOverlap >= 0.8f && score >= 2
            }
            .map { it.first }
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
                    val results = runCatching { itunesFetcher.fetchMetadataCandidates(query, limit = 6) }.getOrDefault(emptyList())
                    if (results.isNotEmpty()) onlineResults += results
                    // Keep API usage light and avoid throttling.
                    if (onlineResults.size >= 10) break
                }
                val distinctOnlineResults = onlineResults
                    .distinctBy { "${FilenameCleaner.canonicalKey(it.artist)}|${FilenameCleaner.canonicalKey(it.title)}" }
                val rankedCandidates = distinctOnlineResults
                    .map { it to candidateMatchScore(it, queryTitle, queryArtist) }
                    .sortedByDescending { it.second }
                val strongCandidates = selectStrongCandidates(
                    rankedCandidates = rankedCandidates,
                    targetTitle = queryTitle,
                    hasArtistQuery = !queryArtist.isNullOrBlank()
                )

                if (strongCandidates.isNotEmpty()) {
                    onlineMatched = true

                    if (options.fixTitle) {
                        proposedTitle = resolveBestField(
                            existing = track.title,
                            localClean = cleanTitle,
                            candidates = strongCandidates.map { it.title },
                            clean = FilenameCleaner::cleanMetadataField
                        )
                    }
                    if (options.fixArtist) {
                        proposedArtist = resolveBestField(
                            existing = track.artist,
                            localClean = cleanArtist,
                            candidates = strongCandidates.map { it.artist },
                            clean = FilenameCleaner::cleanArtistField,
                            unknownAliases = setOf(context.getString(R.string.unknown_artist), "Unknown Artist", "Unknown")
                        )
                    }
                    if (options.fixAlbum) {
                        val existingAlbumUnknown = isUnknownAlbumValue(track.album)
                        proposedAlbum = resolveBestField(
                            existing = track.album,
                            localClean = FilenameCleaner.cleanMetadataField(track.album),
                            candidates = strongCandidates.map { it.album },
                            clean = FilenameCleaner::cleanMetadataField,
                            allowSingleSource = existingAlbumUnknown,
                            requireSimilarityIfExistingLooksClean = !existingAlbumUnknown,
                            unknownAliases = setOf(context.getString(R.string.unknown_album), "Unknown Album", "Unknown")
                        )
                    }
                    if (options.fixYear) {
                        val validYears = strongCandidates.map { it.year }.filter { it > 0 }
                        if (validYears.isNotEmpty()) {
                            proposedYear = validYears.groupingBy { it }.eachCount().maxByOrNull { it.value }?.key ?: proposedYear
                        }
                        if (proposedYear <= 0 || proposedYear == track.year) {
                            val yearFromName = extractYearFromTrack(track, rawName)
                            if (yearFromName > 0) proposedYear = yearFromName
                        }
                    }
                    if (options.fixGenre) {
                        val validGenres = strongCandidates.mapNotNull { it.genre?.takeIf { g -> !g.isNullBackup() } }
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
                        }
                    }

                    if (options.fixArtwork) {
                        val artworkUrl = strongCandidates.firstNotNullOfOrNull { it.artworkUrl }
                        val artworkCandidate = findBestArtworkMatch(
                            candidates = strongCandidates,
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
