package com.droply.app.engine

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.BufferedReader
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
    const val CURRENT_APP_VERSION = "1.4.5"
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
