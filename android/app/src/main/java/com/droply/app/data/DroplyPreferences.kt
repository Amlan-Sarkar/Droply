package com.droply.app.data

import android.content.Context
import android.content.SharedPreferences
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.io.File
import java.io.InputStream
import java.net.URLDecoder

enum class DroplyThemeMode(val key: String, val displayName: String) {
    MIDNIGHT("midnight", "Neon Midnight"),
    OLED("oled", "OLED Pure Black"),
    CYBERPUNK("cyberpunk", "Cyberpunk Cyan");

    companion object {
        fun fromKey(key: String?): DroplyThemeMode =
            entries.firstOrNull { it.key.equals(key, ignoreCase = true) } ?: MIDNIGHT
    }
}

enum class DownloadLocationMode(val key: String, val displayName: String) {
    MEDIA_LIBRARY("media_library", "Media Library"),
    DOWNLOADS("downloads", "Downloads"),
    CUSTOM("custom", "Custom");

    companion object {
        fun fromKey(key: String?): DownloadLocationMode =
            entries.firstOrNull { it.key.equals(key, ignoreCase = true) } ?: MEDIA_LIBRARY
    }
}

data class DroplySettings(
    val themeMode: DroplyThemeMode = DroplyThemeMode.MIDNIGHT,
    val engineChannel: String = "stable", // "stable" or "nightly"
    val embedMetadata: Boolean = true,
    val sponsorblockRemove: Boolean = false,
    val downloadSubtitles: Boolean = false,
    val subtitleLangs: String = "en",
    val cookiesReady: Boolean = false,
    val downloadLocationMode: DownloadLocationMode = DownloadLocationMode.MEDIA_LIBRARY,
    val customTreeUri: String? = null,
    val customFolderLabel: String = ""
) {
    fun activeDestinationSummary(): String = when (downloadLocationMode) {
        DownloadLocationMode.MEDIA_LIBRARY -> "Movies/Droply & Music/Droply"
        DownloadLocationMode.DOWNLOADS -> "Downloads/Droply"
        DownloadLocationMode.CUSTOM -> customFolderLabel.ifBlank { "Custom SAF Folder" }
    }
}

object DroplyPreferences {
    private const val PREFS_NAME = "droply_user_prefs"
    private const val KEY_THEME = "theme_mode"
    private const val KEY_ENGINE_CHANNEL = "engine_channel"
    private const val KEY_EMBED_METADATA = "embed_metadata"
    private const val KEY_SPONSORBLOCK_REMOVE = "sponsorblock_remove"
    private const val KEY_DOWNLOAD_SUBTITLES = "download_subtitles"
    private const val KEY_SUBTITLE_LANGS = "subtitle_langs"
    private const val KEY_LOCATION_MODE = "download_location_mode"
    private const val KEY_CUSTOM_TREE_URI = "custom_tree_uri"
    private const val KEY_CUSTOM_FOLDER_LABEL = "custom_folder_label"
    private const val COOKIES_FILENAME = "droply_cookies.txt"
    private const val MAX_COOKIE_BYTES = 2 * 1024 * 1024 // 2 MB cap

    private var prefs: SharedPreferences? = null
    private val _settings = MutableStateFlow(DroplySettings())
    val settings: StateFlow<DroplySettings> = _settings.asStateFlow()

    fun init(context: Context) {
        val appCtx = context.applicationContext
        if (prefs == null) {
            prefs = appCtx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        }
        reload(appCtx)
    }

    fun reload(context: Context) {
        val p = prefs ?: context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).also { prefs = it }
        val cookieFile = File(context.applicationContext.filesDir, COOKIES_FILENAME)
        val savedTreeUri = p.getString(KEY_CUSTOM_TREE_URI, null)?.takeIf { it.isNotBlank() }
        val savedMode = DownloadLocationMode.fromKey(p.getString(KEY_LOCATION_MODE, DownloadLocationMode.MEDIA_LIBRARY.key))
        val effectiveMode = if (savedMode == DownloadLocationMode.CUSTOM && savedTreeUri == null) {
            DownloadLocationMode.MEDIA_LIBRARY
        } else {
            savedMode
        }
        val savedLabel = p.getString(KEY_CUSTOM_FOLDER_LABEL, null)
            ?.takeIf { it.isNotBlank() }
            ?: savedTreeUri?.let { formatTreeUriDisplayName(it) }
            ?: ""

        _settings.value = DroplySettings(
            themeMode = DroplyThemeMode.fromKey(p.getString(KEY_THEME, DroplyThemeMode.MIDNIGHT.key)),
            engineChannel = p.getString(KEY_ENGINE_CHANNEL, "stable")?.let {
                if (it.equals("nightly", ignoreCase = true)) "nightly" else "stable"
            } ?: "stable",
            embedMetadata = p.getBoolean(KEY_EMBED_METADATA, true),
            sponsorblockRemove = p.getBoolean(KEY_SPONSORBLOCK_REMOVE, false),
            downloadSubtitles = p.getBoolean(KEY_DOWNLOAD_SUBTITLES, false),
            subtitleLangs = p.getString(KEY_SUBTITLE_LANGS, "en")?.takeIf { it.isNotBlank() } ?: "en",
            cookiesReady = cookieFile.exists() && cookieFile.length() > 0L,
            downloadLocationMode = effectiveMode,
            customTreeUri = savedTreeUri,
            customFolderLabel = savedLabel
        )
    }

    fun setThemeMode(context: Context, mode: DroplyThemeMode) {
        ensurePrefs(context).edit().putString(KEY_THEME, mode.key).apply()
        reload(context)
    }

    fun setEngineChannel(context: Context, channel: String) {
        val normalized = if (channel.equals("nightly", ignoreCase = true)) "nightly" else "stable"
        ensurePrefs(context).edit().putString(KEY_ENGINE_CHANNEL, normalized).apply()
        reload(context)
    }

    fun setEmbedMetadata(context: Context, enabled: Boolean) {
        ensurePrefs(context).edit().putBoolean(KEY_EMBED_METADATA, enabled).apply()
        reload(context)
    }

    fun setSponsorblockRemove(context: Context, enabled: Boolean) {
        ensurePrefs(context).edit().putBoolean(KEY_SPONSORBLOCK_REMOVE, enabled).apply()
        reload(context)
    }

    fun setDownloadSubtitles(context: Context, enabled: Boolean) {
        ensurePrefs(context).edit().putBoolean(KEY_DOWNLOAD_SUBTITLES, enabled).apply()
        reload(context)
    }

    fun setSubtitleLangs(context: Context, langs: String) {
        val sanitized = langs.trim().ifBlank { "en" }.take(64)
        ensurePrefs(context).edit().putString(KEY_SUBTITLE_LANGS, sanitized).apply()
        reload(context)
    }

    fun setDownloadLocationMode(context: Context, mode: DownloadLocationMode) {
        ensurePrefs(context).edit().putString(KEY_LOCATION_MODE, mode.key).apply()
        reload(context)
    }

    fun setCustomDownloadFolder(context: Context, treeUri: String, label: String) {
        ensurePrefs(context).edit()
            .putString(KEY_CUSTOM_TREE_URI, treeUri)
            .putString(KEY_CUSTOM_FOLDER_LABEL, label.ifBlank { formatTreeUriDisplayName(treeUri) })
            .putString(KEY_LOCATION_MODE, DownloadLocationMode.CUSTOM.key)
            .apply()
        reload(context)
    }

    internal fun formatTreeUriDisplayName(rawUri: String): String {
        if (rawUri.isBlank()) return "Custom Folder"
        val decoded = try {
            URLDecoder.decode(rawUri, "UTF-8")
        } catch (_: Exception) {
            rawUri
        }
        val treePart = if (decoded.contains("/tree/")) {
            decoded.substringAfterLast("/tree/").substringBefore("/document/")
        } else {
            decoded.substringAfterLast('/')
        }
        val formatted = if (treePart.contains(':')) {
            val volume = treePart.substringBefore(':')
            val path = treePart.substringAfter(':').trim('/')
            when {
                path.startsWith("storage/emulated/0/") -> path.removePrefix("storage/emulated/0/")
                volume.equals("primary", ignoreCase = true) && path.isNotEmpty() -> path
                volume.equals("primary", ignoreCase = true) -> "Internal Storage"
                path.isNotEmpty() -> "$volume/$path"
                else -> volume
            }
        } else {
            treePart.trim('/')
        }
        return formatted.ifBlank { "Custom Folder" }
    }

    fun getActiveCookieFile(context: Context): File? {
        val f = File(context.applicationContext.filesDir, COOKIES_FILENAME)
        return if (f.exists() && f.length() > 0L) f else null
    }

    fun importCookies(context: Context, inputStream: InputStream): Result<File> {
        return try {
            val bytes = inputStream.use { stream ->
                val buffer = stream.readBytes()
                if (buffer.size > MAX_COOKIE_BYTES) {
                    return Result.failure(IllegalArgumentException("Cookie file exceeds 2 MB limit."))
                }
                buffer
            }
            val text = bytes.toString(Charsets.UTF_8)
            if (!isValidNetscapeCookieContent(text)) {
                return Result.failure(IllegalArgumentException("Invalid cookies.txt format. Export using a Netscape HTTP Cookie extension."))
            }
            val dest = File(context.applicationContext.filesDir, COOKIES_FILENAME)
            dest.writeBytes(bytes)
            reload(context)
            Result.success(dest)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun clearCookies(context: Context) {
        val dest = File(context.applicationContext.filesDir, COOKIES_FILENAME)
        if (dest.exists()) {
            dest.delete()
        }
        reload(context)
    }

    internal fun isValidNetscapeCookieContent(content: String): Boolean {
        if (content.isBlank()) return false
        val lines = content.lines()
        val hasHeader = lines.take(5).any {
            it.contains("Netscape HTTP Cookie File", ignoreCase = true) ||
                it.contains("# HTTP Cookie File", ignoreCase = true)
        }
        val hasCookieRow = lines.any { line ->
            val trimmed = line.trim()
            trimmed.isNotEmpty() && !trimmed.startsWith("#") && trimmed.split('\t').size >= 6
        }
        return hasHeader || hasCookieRow
    }

    private fun ensurePrefs(context: Context): SharedPreferences =
        prefs ?: context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).also { prefs = it }
}
