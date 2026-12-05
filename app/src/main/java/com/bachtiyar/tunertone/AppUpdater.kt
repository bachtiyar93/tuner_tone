package com.bachtiyar.tunertone

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL

data class ReleaseInfo(
    val tagName: String,
    val versionName: String,
    val downloadUrl: String,
    val releaseNotes: String,
    val htmlUrl: String,
    val fileSize: Long,
    val publishedAt: String
)

sealed interface UpdateStatus {
    object Idle : UpdateStatus
    object Checking : UpdateStatus
    data class UpdateAvailable(val releaseInfo: ReleaseInfo, val currentVersion: String) : UpdateStatus
    data class NoUpdateAvailable(val currentVersion: String) : UpdateStatus
    data class Downloading(
        val releaseInfo: ReleaseInfo,
        val progressPercent: Int,
        val downloadedBytes: Long,
        val totalBytes: Long
    ) : UpdateStatus
    data class ReadyToInstall(val releaseInfo: ReleaseInfo, val apkFile: File) : UpdateStatus
    data class PermissionRequired(val apkFile: File) : UpdateStatus
    data class Error(val message: String) : UpdateStatus
}

sealed interface InstallResult {
    object Success : InstallResult
    object PermissionRequired : InstallResult
    data class Error(val message: String) : InstallResult
}

class AppUpdater(private val context: Context) {

    fun getCurrentVersionName(): String {
        return try {
            val packageInfo = context.packageManager.getPackageInfo(context.packageName, 0)
            packageInfo.versionName ?: "1.0"
        } catch (_: Exception) {
            "1.0"
        }
    }

    suspend fun checkForUpdate(repoOwner: String, repoName: String): UpdateStatus = withContext(Dispatchers.IO) {
        val currentVersion = getCurrentVersionName()
        try {
            val cleanOwner = repoOwner.trim().removePrefix("/").removeSuffix("/")
            val cleanRepo = repoName.trim().removePrefix("/").removeSuffix("/")
            if (cleanOwner.isBlank() || cleanRepo.isBlank()) {
                return@withContext UpdateStatus.Error("Repository GitHub tidak valid.")
            }

            val apiUrl = "https://api.github.com/repos/$cleanOwner/$cleanRepo/releases/latest"
            val url = URL(apiUrl)
            val connection = url.openConnection() as HttpURLConnection
            connection.requestMethod = "GET"
            connection.setRequestProperty("Accept", "application/vnd.github.v3+json")
            connection.setRequestProperty("User-Agent", "TunerTone-App")
            connection.connectTimeout = 10000
            connection.readTimeout = 10000

            val responseCode = connection.responseCode
            if (responseCode != HttpURLConnection.HTTP_OK) {
                if (responseCode == HttpURLConnection.HTTP_FORBIDDEN) {
                    val remaining = connection.getHeaderField("X-RateLimit-Remaining") ?: "?"
                    return@withContext UpdateStatus.Error(
                        "Akses GitHub ditolak (HTTP 403). Sisa kuota API: $remaining. Coba lagi beberapa saat atau gunakan repository publik."
                    )
                }
                if (responseCode == HttpURLConnection.HTTP_NOT_FOUND) {
                    return@withContext UpdateStatus.Error(
                        "Release tidak ditemukan pada repository $cleanOwner/$cleanRepo. Pastikan owner/repo benar dan repository dapat diakses publik."
                    )
                }
                return@withContext UpdateStatus.Error("Gagal terhubung ke GitHub (HTTP $responseCode).")
            }

            val responseText = connection.inputStream.bufferedReader().use { it.readText() }
            val json = JSONObject(responseText)

            val tagName = json.optString("tag_name", "").trim()
            val htmlUrl = json.optString("html_url", "")
            val body = json.optString("body", "Tidak ada catatan rilis.")
            val publishedAt = json.optString("published_at", "")

            val assetsArray = json.optJSONArray("assets")
            var downloadUrl = ""
            var fileSize = 0L

            if (assetsArray != null) {
                for (i in 0 until assetsArray.length()) {
                    val asset = assetsArray.getJSONObject(i)
                    val name = asset.optString("name", "")
                    if (name.endsWith(".apk", ignoreCase = true)) {
                        downloadUrl = asset.optString("browser_download_url", "")
                        fileSize = asset.optLong("size", 0L)
                        break
                    }
                }
            }

            if (downloadUrl.isBlank()) {
                return@withContext UpdateStatus.Error("Release $tagName ditemukan, tetapi file APK tidak tersedia.")
            }

            val cleanTagVersion = tagName.removePrefix("v").removePrefix("V").trim()
            val releaseInfo = ReleaseInfo(
                tagName = tagName,
                versionName = cleanTagVersion,
                downloadUrl = downloadUrl,
                releaseNotes = body,
                htmlUrl = htmlUrl,
                fileSize = fileSize,
                publishedAt = publishedAt
            )

            if (isNewerVersion(cleanTagVersion, currentVersion)) {
                UpdateStatus.UpdateAvailable(releaseInfo, currentVersion)
            } else {
                UpdateStatus.NoUpdateAvailable(currentVersion)
            }
        } catch (e: Exception) {
            UpdateStatus.Error("Gagal memeriksa pembaruan: ${e.localizedMessage ?: e.message}")
        }
    }

    suspend fun downloadUpdate(
        releaseInfo: ReleaseInfo,
        onProgress: (Int, Long, Long) -> Unit
    ): Result<File> = withContext(Dispatchers.IO) {
        try {
            val updatesDir = File(context.cacheDir, "updates")
            if (!updatesDir.exists()) {
                updatesDir.mkdirs()
            }
            val apkFile = File(updatesDir, "tuner_tone_${releaseInfo.versionName}.apk")
            if (apkFile.exists()) {
                apkFile.delete()
            }

            var currentUrl = releaseInfo.downloadUrl
            var connection: HttpURLConnection
            var redirects = 0
            val maxRedirects = 5

            while (true) {
                val url = URL(currentUrl)
                connection = url.openConnection() as HttpURLConnection
                connection.setRequestProperty("User-Agent", "TunerTone-App")
                connection.instanceFollowRedirects = false
                connection.connectTimeout = 15000
                connection.readTimeout = 15000

                val responseCode = connection.responseCode
                if (responseCode == HttpURLConnection.HTTP_MOVED_PERM ||
                    responseCode == HttpURLConnection.HTTP_MOVED_TEMP ||
                    responseCode == HttpURLConnection.HTTP_SEE_OTHER ||
                    responseCode == 307 || responseCode == 308
                ) {
                    val loc = connection.getHeaderField("Location")
                    if (loc.isNullOrBlank() || redirects >= maxRedirects) {
                        return@withContext Result.failure(Exception("Terlalu banyak pengalihan URL."))
                    }
                    currentUrl = loc
                    redirects++
                } else if (responseCode == HttpURLConnection.HTTP_OK) {
                    break
                } else {
                    return@withContext Result.failure(Exception("Gagal mengunduh APK (HTTP $responseCode)."))
                }
            }

            val totalBytes = if (connection.contentLengthLong > 0) connection.contentLengthLong else releaseInfo.fileSize
            var downloadedBytes = 0L

            connection.inputStream.use { input ->
                FileOutputStream(apkFile).use { output ->
                    val buffer = ByteArray(8192)
                    var bytesRead: Int
                    while (input.read(buffer).also { bytesRead = it } != -1) {
                        output.write(buffer, 0, bytesRead)
                        downloadedBytes += bytesRead
                        val progress = if (totalBytes > 0) {
                            ((downloadedBytes * 100) / totalBytes).toInt().coerceIn(0, 100)
                        } else {
                            0
                        }
                        onProgress(progress, downloadedBytes, totalBytes)
                    }
                }
            }

            Result.success(apkFile)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun installApk(apkFile: File): InstallResult {
        if (!apkFile.exists() || apkFile.length() == 0L) {
            return InstallResult.Error("File APK pembaruan tidak ditemukan.")
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            if (!context.packageManager.canRequestPackageInstalls()) {
                return InstallResult.PermissionRequired
            }
        }

        return try {
            val apkUri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                apkFile
            )
            val intent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(apkUri, "application/vnd.android.package-archive")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            InstallResult.Success
        } catch (e: Exception) {
            InstallResult.Error("Gagal memulai instalasi: ${e.localizedMessage ?: e.message}")
        }
    }

    fun openUnknownSourcesSettings() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            try {
                val intent = Intent(
                    Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                    Uri.parse("package:${context.packageName}")
                ).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(intent)
            } catch (_: Exception) {
                val intent = Intent(Settings.ACTION_SECURITY_SETTINGS).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(intent)
            }
        }
    }

    companion object {
        fun isNewerVersion(targetVersion: String, currentVersion: String): Boolean {
            val targetParts = parseVersionParts(targetVersion)
            val currentParts = parseVersionParts(currentVersion)

            val maxLength = maxOf(targetParts.size, currentParts.size)
            for (i in 0 until maxLength) {
                val t = targetParts.getOrElse(i) { 0 }
                val c = currentParts.getOrElse(i) { 0 }
                if (t > c) return true
                if (t < c) return false
            }
            return false
        }

        private fun parseVersionParts(version: String): List<Int> {
            val clean = version.trim().removePrefix("v").removePrefix("V")
            return clean.split(Regex("[^0-9]+"))
                .filter { it.isNotBlank() }
                .mapNotNull { it.toIntOrNull() }
        }
    }
}
