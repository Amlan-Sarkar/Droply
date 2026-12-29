package com.droply.app.engine

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.util.Log
import androidx.core.content.FileProvider
import com.droply.app.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.BufferedReader
import java.io.File
import java.io.FileOutputStream
import java.io.InputStreamReader
import java.net.HttpURLConnection
import java.net.URL

data class AppUpdateInfo(
    val isUpdateAvailable: Boolean,
    val currentVersion: String,
    val latestVersion: String,
    val releaseTitle: String,
    val releaseNotes: String,
    val releasePageUrl: String,
    val apkDownloadUrl: String?
)

object UpdateManager {
    private const val TAG = "UpdateManager"
    val CURRENT_APP_VERSION: String
        get() = BuildConfig.VERSION_NAME
    private const val GITHUB_API_URL = "https://api.github.com/repos/Amlan-Sarkar/Droply/releases/latest"
    const val FALLBACK_RELEASE_URL = "https://github.com/Amlan-Sarkar/Droply/releases/latest"

    suspend fun checkForUpdates(): Result<AppUpdateInfo> = withContext(Dispatchers.IO) {
        try {
            val url = URL(GITHUB_API_URL)
            val connection = (url.openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 8000
                readTimeout = 8000
                setRequestProperty("Accept", "application/vnd.github.v3+json")
                setRequestProperty("User-Agent", "Droply-Android-Client")
            }

            if (connection.responseCode != HttpURLConnection.HTTP_OK) {
                return@withContext Result.failure(Exception("GitHub API returned HTTP ${connection.responseCode}"))
            }

            val response = BufferedReader(InputStreamReader(connection.inputStream)).use { it.readText() }
            val json = JSONObject(response)
            val tagName = json.optString("tag_name", "").removePrefix("v").removePrefix("android-v").trim()
            val releaseTitle = json.optString("name", "New Droply Release")
            val releaseNotes = json.optString("body", "Bug fixes and performance improvements.")
            val releasePageUrl = json.optString("html_url", FALLBACK_RELEASE_URL)

            var apkUrl: String? = null
            val assets = json.optJSONArray("assets")
            if (assets != null) {
                for (i in 0 until assets.length()) {
                    val asset = assets.getJSONObject(i)
                    val name = asset.optString("name", "")
                    if (name.endsWith(".apk", ignoreCase = true)) {
                        apkUrl = asset.optString("browser_download_url")
                        break
                    }
                }
            }

            val isAvailable = isVersionNewer(tagName, CURRENT_APP_VERSION)
            Result.success(
                AppUpdateInfo(
                    isUpdateAvailable = isAvailable,
                    currentVersion = CURRENT_APP_VERSION,
                    latestVersion = tagName.ifBlank { CURRENT_APP_VERSION },
                    releaseTitle = releaseTitle,
                    releaseNotes = releaseNotes,
                    releasePageUrl = releasePageUrl,
                    apkDownloadUrl = apkUrl
                )
            )
        } catch (e: Exception) {
            Log.e(TAG, "Update check failed: ${e.message}", e)
            Result.failure(e)
        }
    }

    fun openDownloadUrl(context: Context, downloadUrl: String) {
        try {
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(downloadUrl)).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK
            }
            context.startActivity(intent)
        } catch (e: Exception) {
            Log.e(TAG, "Failed to launch browser download: ${e.message}")
        }
    }

    internal fun isTrustedUpdateUrl(rawUrl: String): Boolean {
        return try {
            val parsed = URL(rawUrl.trim())
            if (!parsed.protocol.equals("https", ignoreCase = true)) return false
            val host = parsed.host.lowercase()
            host == "github.com" ||
                host == "objects.githubusercontent.com" ||
                host == "release-assets.githubusercontent.com" ||
                host.endsWith(".githubusercontent.com")
        } catch (_: Exception) {
            false
        }
    }

    suspend fun downloadAndInstallApk(
        context: Context,
        apkUrl: String,
        onProgress: (Int) -> Unit
    ): Result<Unit> = withContext(Dispatchers.IO) {
        if (!isTrustedUpdateUrl(apkUrl)) {
            return@withContext Result.failure(IllegalArgumentException("Untrusted update download URL."))
        }
        try {
            val updatesDir = File(context.cacheDir, "updates").apply { mkdirs() }
            val apkFile = File(updatesDir, "Droply-Update.apk")
            if (apkFile.exists()) apkFile.delete()

            var currentUrl = apkUrl
            var connection: HttpURLConnection? = null
            var redirects = 0
            while (redirects < 6) {
                if (!isTrustedUpdateUrl(currentUrl)) {
                    return@withContext Result.failure(IllegalArgumentException("Redirected to untrusted host."))
                }
                val conn = (URL(currentUrl).openConnection() as HttpURLConnection).apply {
                    instanceFollowRedirects = false
                    connectTimeout = 15000
                    readTimeout = 30000
                    setRequestProperty("User-Agent", "Droply-Android-Client")
                }
                val code = conn.responseCode
                if (code in 300..399) {
                    val loc = conn.getHeaderField("Location")
                    conn.disconnect()
                    if (loc.isNullOrBlank()) break
                    currentUrl = loc
                    redirects++
                    continue
                }
                connection = conn
                break
            }

            val conn = connection ?: return@withContext Result.failure(Exception("Failed to reach update server."))
            try {
                if (conn.responseCode != HttpURLConnection.HTTP_OK) {
                    return@withContext Result.failure(Exception("Download failed (HTTP ${conn.responseCode})"))
                }
                val totalBytes = conn.contentLengthLong
                var downloaded = 0L
                var lastPct = -1
                conn.inputStream.use { input ->
                    FileOutputStream(apkFile).use { output ->
                        val buffer = ByteArray(16 * 1024)
                        while (true) {
                            val read = input.read(buffer)
                            if (read <= 0) break
                            output.write(buffer, 0, read)
                            downloaded += read
                            if (totalBytes > 0) {
                                val pct = ((downloaded * 100L) / totalBytes).toInt().coerceIn(0, 100)
                                if (pct != lastPct) {
                                    lastPct = pct
                                    onProgress(pct)
                                }
                            }
                        }
                    }
                }
                onProgress(100)
            } finally {
                conn.disconnect()
            }

            val contentUri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.provider",
                apkFile
            )
            val installIntent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(contentUri, "application/vnd.android.package-archive")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            withContext(Dispatchers.Main) {
                context.startActivity(installIntent)
            }
            Result.success(Unit)
        } catch (e: Exception) {
            Log.e(TAG, "In-app APK update failed: ${e.message}", e)
            Result.failure(e)
        }
    }

    internal fun isVersionNewer(latest: String, current: String): Boolean {
        if (latest.isBlank()) return false
        return try {
            val latestParts = latest.split(".").mapNotNull { it.filter { ch -> ch.isDigit() }.toIntOrNull() }
            val currentParts = current.split(".").mapNotNull { it.filter { ch -> ch.isDigit() }.toIntOrNull() }
            val maxLen = maxOf(latestParts.size, currentParts.size)
            for (i in 0 until maxLen) {
                val l = latestParts.getOrElse(i) { 0 }
                val c = currentParts.getOrElse(i) { 0 }
                if (l > c) return true
                if (l < c) return false
            }
            false
        } catch (e: Exception) {
            latest != current
        }
    }
}
