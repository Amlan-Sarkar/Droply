package com.droply.app.data.repository

import android.content.Context
import com.droply.app.data.models.MediaMetadata
import com.droply.app.engine.AppUpdateInfo
import com.droply.app.engine.UpdateManager
import com.droply.app.engine.YoutubeDLEngine
import com.droply.app.service.DownloadForegroundService
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

interface MediaRepository {
    suspend fun fetchMetadata(context: Context, url: String): Result<MediaMetadata>
    suspend fun updateEngineCore(context: Context): Result<String>
    suspend fun checkForUpdates(): Result<AppUpdateInfo>
    fun startDownload(
        context: Context,
        url: String,
        quality: String,
        title: String,
        isAudio: Boolean,
        isPlaylist: Boolean,
        thumbnailUrl: String? = null
    )
    fun pauseDownload(context: Context)
    fun resumeDownload(context: Context)
    fun cancelDownload(context: Context)
    fun cancelAllDownloads(context: Context)
    fun removeQueuedDownload(context: Context, taskId: String)
}

class DefaultMediaRepository : MediaRepository {

    override suspend fun fetchMetadata(context: Context, url: String): Result<MediaMetadata> =
        withContext(Dispatchers.IO) {
            YoutubeDLEngine.fetchMetadata(context, url)
        }

    override suspend fun updateEngineCore(context: Context): Result<String> =
        withContext(Dispatchers.IO) {
            YoutubeDLEngine.updateYtDlpCore(context)
        }

    override suspend fun checkForUpdates(): Result<AppUpdateInfo> =
        withContext(Dispatchers.IO) {
            UpdateManager.checkForUpdates()
        }

    override fun startDownload(
        context: Context,
        url: String,
        quality: String,
        title: String,
        isAudio: Boolean,
        isPlaylist: Boolean,
        thumbnailUrl: String?
    ) {
        DownloadForegroundService.startDownload(
            context = context,
            url = url,
            quality = quality,
            title = title,
            isAudio = isAudio,
            isPlaylist = isPlaylist,
            thumbnailUrl = thumbnailUrl
        )
    }

    override fun pauseDownload(context: Context) = DownloadForegroundService.pauseDownload(context)
    override fun resumeDownload(context: Context) = DownloadForegroundService.resumeDownload(context)
    override fun cancelDownload(context: Context) = DownloadForegroundService.cancelDownload(context)
    override fun cancelAllDownloads(context: Context) = DownloadForegroundService.cancelAllDownloads(context)
    override fun removeQueuedDownload(context: Context, taskId: String) =
        DownloadForegroundService.removeQueuedDownload(context, taskId)
}
