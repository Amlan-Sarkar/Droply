package com.droply.app.engine

import android.content.Context
import android.util.Log
import com.droply.app.data.DroplyPreferences
import com.droply.app.data.models.MediaMetadata
import com.droply.app.data.models.PlaylistItem
import com.droply.app.data.models.defaultQualityOptions
import com.yausername.ffmpeg.FFmpeg
import com.yausername.youtubedl_android.YoutubeDL
import com.yausername.youtubedl_android.YoutubeDLRequest
import com.yausername.youtubedl_android.mapper.VideoInfo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.util.Locale

object YoutubeDLEngine {
    private const val TAG = "YoutubeDLEngine"
    private const val BROWSER_USER_AGENT =
        "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/123.0.0.0 Safari/537.36"

    private fun ensureInitialized(context: Context) {
        try {
            val tmpDir = File(context.cacheDir, "tmp").apply { mkdirs() }
            try {
                android.system.Os.setenv("TMPDIR", tmpDir.absolutePath, true)
                android.system.Os.setenv("TEMP", tmpDir.absolutePath, true)
                android.system.Os.setenv("TMP", tmpDir.absolutePath, true)
            } catch (envErr: Exception) {
                Log.w(TAG, "Env init check: ${envErr.message}")
            }
            YoutubeDL.getInstance().init(context.applicationContext)
            FFmpeg.getInstance().init(context.applicationContext)
        } catch (e: Exception) {
            Log.w(TAG, "Engine init check: ${e.message}")
        }
    }

    internal fun sanitizeTrackingParams(rawUrl: String): String {
        var url = rawUrl.trim()
        if (url.contains("instagram.com", ignoreCase = true)) {
            val qIdx = url.indexOf('?')
            if (qIdx != -1) url = url.substring(0, qIdx)
        }
        if (url.contains("reddit.com", ignoreCase = true) && !url.contains("/s/")) {
            val qIdx = url.indexOf('?')
            if (qIdx != -1) url = url.substring(0, qIdx)
        }
        return url
    }

    private suspend fun preprocessUrl(rawUrl: String): String = withContext(Dispatchers.IO) {
        var url = sanitizeTrackingParams(rawUrl)

        val needsResolution = url.contains("b23.tv", ignoreCase = true) ||
            (url.contains("reddit.com", ignoreCase = true) && url.contains("/s/")) ||
            url.contains("t.co/", ignoreCase = true) ||
            url.contains("vt.tiktok.com", ignoreCase = true) ||
            url.contains("vm.tiktok.com", ignoreCase = true)

        if (needsResolution) {
            try {
                var current = url
                var redirects = 0
                while (redirects < 5) {
                    val conn = (URL(current).openConnection() as HttpURLConnection).apply {
                        instanceFollowRedirects = false
                        connectTimeout = 6000
                        readTimeout = 6000
                        setRequestProperty("User-Agent", BROWSER_USER_AGENT)
                        setRequestProperty("Accept-Language", "en-US,en;q=0.9")
                    }
                    val code = conn.responseCode
                    if (code in 300..399) {
                        val loc = conn.getHeaderField("Location")
                        conn.disconnect()
                        if (loc != null) {
                            current = if (loc.startsWith("/")) {
                                val base = URL(current)
                                "${base.protocol}://${base.host}$loc"
                            } else {
                                loc
                            }
                            redirects++
                            continue
                        }
                    }
                    conn.disconnect()
                    break
                }
                url = sanitizeTrackingParams(current)
            } catch (e: Exception) {
                Log.w(TAG, "Shortlink redirect resolution notice: ${e.message}")
            }
        }

        url
    }

    suspend fun updateYtDlpCore(context: Context, useNightly: Boolean? = null): Result<String> = withContext(Dispatchers.IO) {
        try {
            ensureInitialized(context)
            DroplyPreferences.init(context)
            val nightly = useNightly ?: (DroplyPreferences.settings.value.engineChannel == "nightly")
            val channel = if (nightly) YoutubeDL.UpdateChannel._NIGHTLY else YoutubeDL.UpdateChannel._STABLE
            val status = YoutubeDL.getInstance().updateYoutubeDL(context.applicationContext, channel)
            Result.success("Engine updated (${if (nightly) "Nightly" else "Stable"}: $status)")
        } catch (e: Exception) {
            Log.e(TAG, "yt-dlp update error: ${e.message}", e)
            Result.failure(e)
        }
    }

    private fun isYouTubeUrl(url: String): Boolean =
        url.contains("youtube.com", ignoreCase = true) || url.contains("youtu.be", ignoreCase = true)

    private fun isOutdatedOr403Error(err: Throwable?): Boolean {
        val msg = (err?.message ?: "").lowercase(Locale.US)
        return msg.contains("http error 403") ||
            msg.contains("unable to extract") ||
            msg.contains("signature extraction failed") ||
            msg.contains("n challenge solving failed")
    }

    private fun formatDuration(totalSeconds: Int): String? {
        if (totalSeconds <= 0) return null
        val hours = totalSeconds / 3600
        val mins = (totalSeconds % 3600) / 60
        val secs = totalSeconds % 60
        return if (hours > 0) {
            String.format(Locale.US, "%d:%02d:%02d", hours, mins, secs)
        } else {
            String.format(Locale.US, "%02d:%02d", mins, secs)
        }
    }

    private fun applySiteHeadersAndCookies(context: Context, req: YoutubeDLRequest, url: String) {
        DroplyPreferences.getActiveCookieFile(context)?.let { cookieFile ->
            req.addOption("--cookies", cookieFile.absolutePath)
        }
        if (url.contains("bilibili.com", ignoreCase = true) || url.contains("b23.tv", ignoreCase = true)) {
            req.addOption("--add-header", "Referer:https://www.bilibili.com")
            req.addOption("--add-header", "Origin:https://www.bilibili.com")
        }
        if (url.contains("instagram.com", ignoreCase = true)) {
            req.addOption("--add-header", "Referer:https://www.instagram.com/")
        }
        if (url.contains("reddit.com", ignoreCase = true)) {
            req.addOption("--add-header", "Referer:https://www.reddit.com/")
        }
    }

    suspend fun fetchMetadata(context: Context, input: String): Result<MediaMetadata> = withContext(Dispatchers.IO) {
        try {
            ensureInitialized(context)
            DroplyPreferences.init(context)

            val rawUrls = input.lines()
                .map { it.trim() }
                .filter { it.startsWith("http://") || it.startsWith("https://") }

            val rawTarget = rawUrls.firstOrNull() ?: input.trim()
            val targetUrl = preprocessUrl(rawTarget)
            val isMultiBatch = rawUrls.size > 1
            val isUrlPlaylist = targetUrl.contains("playlist", ignoreCase = true) || targetUrl.contains("list=", ignoreCase = true)
            val isPlaylistUrl = isUrlPlaylist || isMultiBatch

            val applyCommonFetchOpts: (YoutubeDLRequest, String) -> Unit = { req, url ->
                req.addOption("--ignore-config")
                req.addOption("--skip-download")
                req.addOption("--no-warnings")
                req.addOption("--no-update")
                req.addOption("--no-check-certificates")
                req.addOption("--socket-timeout", "30")
                req.addOption("--retries", "10")
                if (isYouTubeUrl(url)) {
                    req.addOption("--sleep-requests", "0.75")
                }
                val cacheDir = File(context.cacheDir, "ytdlp_cache").apply { mkdirs() }
                req.addOption("--cache-dir", cacheDir.absolutePath)
                applySiteHeadersAndCookies(context, req, url)
                if (isUrlPlaylist) {
                    req.addOption("--flat-playlist")
                }
            }

            val request = YoutubeDLRequest(targetUrl).apply {
                applyCommonFetchOpts(this, targetUrl)
            }

            var videoInfo: VideoInfo? = null
            try {
                videoInfo = YoutubeDL.getInstance().getInfo(request)
            } catch (e: Exception) {
                if (isYouTubeUrl(targetUrl) && !isPlaylistUrl) {
                    try {
                        val fbRequest = YoutubeDLRequest(targetUrl).apply {
                            applyCommonFetchOpts(this, targetUrl)
                            addOption("--extractor-args", "youtube:player_client=android,web")
                        }
                        videoInfo = YoutubeDL.getInstance().getInfo(fbRequest)
                    } catch (fbErr: Exception) {
                        Log.w(TAG, "Android fallback client failed: ${fbErr.message}")
                        throw e
                    }
                } else if (!isPlaylistUrl) {
                    throw e
                }
            }

            val rawTitle = videoInfo?.title ?: if (isMultiBatch) "Batch (${rawUrls.size} links)" else "Media Playlist"
            val channel = videoInfo?.uploader ?: if (isMultiBatch) "Batch Queue" else "Collection"
            val durationSecs = videoInfo?.duration ?: 0
            val durationFormatted = formatDuration(durationSecs)

            val playlistItems = if (isMultiBatch) {
                rawUrls.mapIndexed { idx, u ->
                    PlaylistItem(
                        id = "$idx",
                        title = "Link ${idx + 1}: ${u.substringAfter("://").take(42)}",
                        url = u,
                        isSelected = true
                    )
                }
            } else if (isUrlPlaylist) {
                try {
                    val plRequest = YoutubeDLRequest(targetUrl).apply {
                        addOption("--flat-playlist")
                        addOption("--skip-download")
                        addOption("--no-warnings")
                        addOption("--no-check-certificates")
                        addOption("--user-agent", BROWSER_USER_AGENT)
                        val cacheDir = File(context.cacheDir, "ytdlp_cache").apply { mkdirs() }
                        addOption("--cache-dir", cacheDir.absolutePath)
                        applySiteHeadersAndCookies(context, this, targetUrl)
                        addOption("--print", "%(id)s\t%(title)s\t%(duration)s")
                    }
                    val plResponse = YoutubeDL.getInstance().execute(plRequest)
                    val rawLines = plResponse.out.lines().map { it.trim() }.filter { it.isNotEmpty() }
                    rawLines.mapIndexed { idx, line ->
                        val parts = line.split('\t')
                        val id = parts.getOrElse(0) { line }.trim()
                        val title = parts.getOrElse(1) { "Video ${idx + 1}" }.trim()
                        val itemDur = parts.getOrElse(2) { "0" }.trim().toDoubleOrNull()?.toInt() ?: 0
                        val videoUrl = if (isYouTubeUrl(targetUrl) && !id.startsWith("http")) {
                            "https://www.youtube.com/watch?v=$id"
                        } else {
                            id
                        }
                        PlaylistItem(
                            id = id,
                            title = title.ifBlank { "Video ${idx + 1}" },
                            url = videoUrl,
                            durationFormatted = formatDuration(itemDur),
                            durationSeconds = itemDur,
                            isSelected = true
                        )
                    }
                } catch (plErr: Exception) {
                    Log.w(TAG, "Fast playlist extraction notice: ${plErr.message}")
                    emptyList()
                }
            } else {
                emptyList()
            }

            val totalItemCount = if (playlistItems.isNotEmpty()) playlistItems.size else if (isPlaylistUrl) 10 else 1
            val effectiveDurSecs = if (durationSecs > 0) {
                durationSecs
            } else if (playlistItems.isNotEmpty()) {
                val known = playlistItems.mapNotNull { it.durationSeconds.takeIf { d -> d > 0 } }
                if (known.isNotEmpty()) known.sum() / known.size else 0
            } else {
                0
            }

            val platform = detectPlatform(targetUrl)
            val qualities = defaultQualityOptions(effectiveDurSecs, totalItemCount)

            Result.success(
                MediaMetadata(
                    url = targetUrl,
                    title = rawTitle,
                    channel = channel,
                    durationFormatted = durationFormatted,
                    durationSeconds = effectiveDurSecs,
                    thumbnail = videoInfo?.thumbnail,
                    platform = platform,
                    isPlaylist = isPlaylistUrl,
                    playlistItems = playlistItems,
                    availableQualities = qualities
                )
            )
        } catch (e: Exception) {
            Log.e(TAG, "Extraction error: ${e.message}", e)
            Result.failure(e)
        }
    }

    internal fun detectPlatform(url: String): String = when {
        url.contains("youtube.com", true) || url.contains("youtu.be", true) -> "YouTube"
        url.contains("instagram.com", true) -> "Instagram"
        url.contains("tiktok.com", true) -> "TikTok"
        url.contains("twitter.com", true) || url.contains("x.com", true) -> "X (Twitter)"
        url.contains("bilibili.com", true) || url.contains("b23.tv", true) -> "Bilibili"
        url.contains("facebook.com", true) || url.contains("fb.watch", true) -> "Facebook"
        url.contains("reddit.com", true) -> "Reddit"
        else -> "Universal"
    }

    fun cancelProcess(processId: String): Boolean {
        return try {
            YoutubeDL.getInstance().destroyProcessById(processId)
        } catch (e: Exception) {
            Log.w(TAG, "Error terminating process $processId: ${e.message}")
            false
        }
    }

    suspend fun executeDownload(
        context: Context,
        url: String,
        qualityId: String,
        targetDir: File,
        isPlaylist: Boolean = false,
        processId: String? = null,
        onProgress: (progress: Float, etaInSeconds: Long, line: String) -> Unit
    ): Result<List<File>> = withContext(Dispatchers.IO) {
        try {
            ensureInitialized(context)
            DroplyPreferences.init(context)
            val userSettings = DroplyPreferences.settings.value

            val urls = url.lines()
                .map { it.trim() }
                .filter { it.startsWith("http://") || it.startsWith("https://") }
                .ifEmpty { listOf(url.trim()) }

            targetDir.mkdirs()
            val tmpDir = File(context.cacheDir, "tmp").apply { mkdirs() }
            try {
                android.system.Os.setenv("TMPDIR", tmpDir.absolutePath, true)
                android.system.Os.setenv("TEMP", tmpDir.absolutePath, true)
                android.system.Os.setenv("TMP", tmpDir.absolutePath, true)
            } catch (envErr: Exception) {
                Log.w(TAG, "Env download check: ${envErr.message}")
            }

            val configureRequest: (YoutubeDLRequest, String, Boolean, Int) -> Unit = { req, targetUrl, isPl, itemIndex ->
                req.addOption("-c") // Real pause/resume of partial downloads
                req.addOption("--ignore-config")
                req.addOption("--no-mtime")
                req.addOption("--windows-filenames")
                req.addOption("--no-warnings")
                req.addOption("--no-update")
                req.addOption("--no-check-certificates")
                req.addOption("--socket-timeout", "30")
                req.addOption("--retries", "10")
                req.addOption("--fragment-retries", "10")
                req.addOption("--concurrent-fragments", "4")
                req.addOption("--buffer-size", "16K")

                if (isYouTubeUrl(targetUrl)) {
                    req.addOption("--sleep-requests", "0.75")
                    req.addOption("--sleep-interval", "2")
                    req.addOption("--max-sleep-interval", "5")
                }

                val cacheDir = File(context.cacheDir, "ytdlp_cache").apply { mkdirs() }
                req.addOption("--cache-dir", cacheDir.absolutePath)
                req.addOption("-P", targetDir.absolutePath)
                req.addOption("-P", "temp:${targetDir.absolutePath}")
                applySiteHeadersAndCookies(context, req, targetUrl)

                if (userSettings.embedMetadata) {
                    req.addOption("--embed-metadata")
                    if (qualityId != "audio_wav") {
                        req.addOption("--embed-thumbnail")
                    }
                }

                if (userSettings.sponsorblockRemove && isYouTubeUrl(targetUrl)) {
                    req.addOption("--sponsorblock-remove", "sponsor,selfpromo")
                }

                if (userSettings.downloadSubtitles && !qualityId.startsWith("audio_")) {
                    req.addOption("--write-subs")
                    req.addOption("--write-auto-subs")
                    req.addOption("--embed-subs")
                    req.addOption("--sub-langs", userSettings.subtitleLangs.ifBlank { "en" })
                }

                if (isPl) {
                    req.addOption("--yes-playlist")
                    req.addOption("-i")
                    req.addOption("--no-abort-on-error")
                    req.addOption("-o", "${targetDir.absolutePath}/%(autonumber)03d - %(title).100B [%(id)s].%(ext)s")
                } else if (urls.size > 1) {
                    val prefix = String.format(Locale.US, "%03d", itemIndex + 1)
                    req.addOption("--no-playlist")
                    req.addOption("-o", "${targetDir.absolutePath}/$prefix - %(title).100B [%(id)s].%(ext)s")
                } else {
                    req.addOption("--no-playlist")
                    req.addOption("-o", "${targetDir.absolutePath}/%(title).100B [%(id)s].%(ext)s")
                }

                val audioSel = if (isYouTubeUrl(targetUrl)) "(ba[acodec!=opus]/ba)" else "ba"
                when (qualityId) {
                    "audio_mp3" -> {
                        req.addOption("-x")
                        req.addOption("--audio-format", "mp3")
                        req.addOption("--audio-quality", "320K")
                    }
                    "audio_m4a" -> {
                        req.addOption("-x")
                        req.addOption("--audio-format", "m4a")
                        req.addOption("--audio-quality", "192K")
                    }
                    "audio_opus" -> {
                        req.addOption("-x")
                        req.addOption("--audio-format", "opus")
                        req.addOption("--audio-quality", "160K")
                    }
                    "audio_wav" -> {
                        req.addOption("-x")
                        req.addOption("--audio-format", "wav")
                        req.addOption("--audio-quality", "0")
                    }
                    "2160p" -> {
                        req.addOption("-f", "bv*[height<=?2160]+$audioSel/b[height<=?2160]/bv*+ba/best")
                        req.addOption("--format-sort", "res:2160,fps,vcodec:h264:vp9:av01,ext:mp4:m4a")
                        req.addOption("--merge-output-format", "mp4")
                    }
                    "1440p" -> {
                        req.addOption("-f", "bv*[height<=?1440]+$audioSel/b[height<=?1440]/bv*+ba/best")
                        req.addOption("--format-sort", "res:1440,fps,vcodec:h264:vp9:av01,ext:mp4:m4a")
                        req.addOption("--merge-output-format", "mp4")
                    }
                    "1080p" -> {
                        req.addOption("-f", "bv*[height<=?1080]+$audioSel/b[height<=?1080]/bv*+ba/best")
                        req.addOption("--format-sort", "res:1080,fps,vcodec:h264:vp9:av01,ext:mp4:m4a")
                        req.addOption("--merge-output-format", "mp4")
                    }
                    "720p" -> {
                        req.addOption("-f", "bv*[height<=?720]+$audioSel/b[height<=?720]/bv*+ba/best")
                        req.addOption("--format-sort", "res:720,fps,vcodec:h264:vp9:av01,ext:mp4:m4a")
                        req.addOption("--merge-output-format", "mp4")
                    }
                    "480p" -> {
                        req.addOption("-f", "bv*[height<=?480]+$audioSel/b[height<=?480]/bv*+ba/best")
                        req.addOption("--format-sort", "res:480,fps,vcodec:h264:vp9:av01,ext:mp4:m4a")
                        req.addOption("--merge-output-format", "mp4")
                    }
                    else -> {
                        req.addOption("-f", "bv*+$audioSel/bv*+ba/b/best")
                        req.addOption("--format-sort", "res,fps,vcodec:h264:vp9:av01,ext:mp4:m4a")
                        req.addOption("--merge-output-format", "mp4")
                    }
                }
            }

            var downloadError: Exception? = null

            if (urls.size > 1) {
                for ((idx, rawSingleUrl) in urls.withIndex()) {
                    try {
                        val singleUrl = preprocessUrl(rawSingleUrl)
                        val req = YoutubeDLRequest(singleUrl)
                        configureRequest(req, singleUrl, false, idx)
                        val cb: (Float, Long, String?) -> Unit = { progress, eta, line ->
                            val overallProgress = ((idx.toFloat() + (progress / 100f)) / urls.size.toFloat()) * 100f
                            val batchLine = "Downloading item ${idx + 1} of ${urls.size} • ${line ?: ""}"
                            onProgress(overallProgress, eta, batchLine)
                        }
                        if (processId != null) {
                            YoutubeDL.getInstance().execute(req, processId) { p, eta, line -> cb(p, eta, line) }
                        } else {
                            YoutubeDL.getInstance().execute(req) { p, eta, line -> cb(p, eta, line) }
                        }
                    } catch (itemErr: Exception) {
                        Log.w(TAG, "Batch item ${idx + 1} failed: ${itemErr.message}", itemErr)
                        downloadError = itemErr
                    }
                }
            } else {
                val singleUrl = preprocessUrl(urls.first())
                val isTargetPlaylist = isPlaylist ||
                    singleUrl.contains("playlist", ignoreCase = true) ||
                    singleUrl.contains("list=", ignoreCase = true)
                val execSingle: () -> Unit = {
                    val req = YoutubeDLRequest(singleUrl)
                    configureRequest(req, singleUrl, isTargetPlaylist, 0)
                    if (processId != null) {
                        YoutubeDL.getInstance().execute(req, processId) { progress, eta, line ->
                            onProgress(progress, eta, line)
                        }
                    } else {
                        YoutubeDL.getInstance().execute(req) { progress, eta, line ->
                            onProgress(progress, eta, line)
                        }
                    }
                }
                try {
                    execSingle()
                } catch (execErr: Exception) {
                    if (isOutdatedOr403Error(execErr)) {
                        Log.w(TAG, "Hit 403/outdated extractor; updating yt-dlp core and retrying once...")
                        onProgress(0f, -1L, "Platform changed — updating engine core and retrying...")
                        val upd = updateYtDlpCore(context)
                        if (upd.isSuccess) {
                            try {
                                execSingle()
                            } catch (retryErr: Exception) {
                                downloadError = retryErr
                            }
                        } else {
                            downloadError = execErr
                        }
                    } else {
                        downloadError = execErr
                    }
                }
            }

            val mediaExtensions = setOf("mp4", "mp3", "mkv", "m4a", "webm", "opus", "flac", "wav", "aac")
            val downloadedFiles = targetDir.walkTopDown()
                .filter { it.isFile && it.extension.lowercase() in mediaExtensions && !it.name.endsWith(".part") }
                .sortedBy { it.name }
                .toList()

            if (downloadedFiles.isEmpty()) {
                if (downloadError != null) {
                    throw downloadError
                } else {
                    throw IllegalStateException("Download finished but no media file was written to disk.")
                }
            }

            Result.success(downloadedFiles)
        } catch (e: Exception) {
            val rawMsg = e.message ?: "Unknown error"
            val cleanMsg = rawMsg.lines()
                .filterNot {
                    it.contains("WARNING: Your yt-dlp version") ||
                        it.contains("Run \"yt-dlp --update\"") ||
                        it.contains("To suppress this warning")
                }
                .joinToString("\n")
                .trim()
            Log.e(TAG, "Download execution failed: $cleanMsg", e)
            Result.failure(Exception(if (cleanMsg.isNotBlank()) cleanMsg else rawMsg, e))
        }
    }
}
