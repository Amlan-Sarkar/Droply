package com.droply.app.service

import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import android.util.Log
import androidx.core.app.NotificationCompat
import com.droply.app.DroplyApplication
import com.droply.app.MainActivity
import com.droply.app.data.DownloadTracker
import com.droply.app.data.models.DownloadTaskProgress
import com.droply.app.data.models.QueuedDownloadTask
import com.droply.app.data.models.TaskStatus
import com.droply.app.engine.StorageHelper
import com.droply.app.engine.YoutubeDLEngine
import kotlinx.coroutines.*
import java.io.File

class DownloadForegroundService : Service() {

    private val serviceScope = CoroutineScope(Dispatchers.Main + SupervisorJob())
    private var downloadJob: Job? = null
    private var wakeLock: PowerManager.WakeLock? = null

    private var activeTaskId: String = "dl_task"
    private var activeUrl: String = ""
    private var activeQuality: String = "best"
    private var activeTitle: String = "Media Download"
    private var activeIsAudio: Boolean = false
    private var activeIsPlaylist: Boolean = false
    private var activeThumbnailUrl: String? = null
    private var isPaused: Boolean = false
    private var isCancelled: Boolean = false
    private var lastProgressEmitTime: Long = 0L
    private var lastValidProgress: Float = 0f

    private var playlistCompleted: Int = 0
    private var playlistTotal: Int = 1

    companion object {
        const val NOTIFICATION_ID = 1001
        const val ACTION_START = "ACTION_START_DOWNLOAD"
        const val ACTION_PAUSE = "ACTION_PAUSE_DOWNLOAD"
        const val ACTION_RESUME = "ACTION_RESUME_DOWNLOAD"
        const val ACTION_CANCEL = "ACTION_CANCEL_DOWNLOAD"
        const val ACTION_CANCEL_ALL = "ACTION_CANCEL_ALL_DOWNLOADS"
        const val ACTION_REMOVE_QUEUED = "ACTION_REMOVE_QUEUED_DOWNLOAD"

        const val EXTRA_URL = "EXTRA_URL"
        const val EXTRA_QUALITY = "EXTRA_QUALITY"
        const val EXTRA_TITLE = "EXTRA_TITLE"
        const val EXTRA_IS_AUDIO = "EXTRA_IS_AUDIO"
        const val EXTRA_IS_PLAYLIST = "EXTRA_IS_PLAYLIST"
        const val EXTRA_THUMBNAIL_URL = "EXTRA_THUMBNAIL_URL"
        const val EXTRA_TASK_ID = "EXTRA_TASK_ID"

        private const val TAG = "DownloadService"

        private fun dispatchServiceIntent(context: Context, intent: Intent) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && intent.action == ACTION_START) {
                context.startForegroundService(intent)
            } else {
                context.startService(intent)
            }
        }

        fun startDownload(
            context: Context,
            url: String,
            quality: String,
            title: String,
            isAudio: Boolean,
            isPlaylist: Boolean = false,
            thumbnailUrl: String? = null
        ) {
            val intent = Intent(context, DownloadForegroundService::class.java).apply {
                action = ACTION_START
                putExtra(EXTRA_URL, url)
                putExtra(EXTRA_QUALITY, quality)
                putExtra(EXTRA_TITLE, title)
                putExtra(EXTRA_IS_AUDIO, isAudio)
                putExtra(EXTRA_IS_PLAYLIST, isPlaylist)
                if (!thumbnailUrl.isNullOrBlank()) {
                    putExtra(EXTRA_THUMBNAIL_URL, thumbnailUrl)
                }
            }
            dispatchServiceIntent(context, intent)
        }

        fun pauseDownload(context: Context) {
            dispatchServiceIntent(context, Intent(context, DownloadForegroundService::class.java).apply {
                action = ACTION_PAUSE
            })
        }

        fun resumeDownload(context: Context) {
            dispatchServiceIntent(context, Intent(context, DownloadForegroundService::class.java).apply {
                action = ACTION_RESUME
            })
        }

        fun cancelDownload(context: Context) {
            dispatchServiceIntent(context, Intent(context, DownloadForegroundService::class.java).apply {
                action = ACTION_CANCEL
            })
        }

        fun removeQueuedDownload(context: Context, taskId: String) {
            dispatchServiceIntent(context, Intent(context, DownloadForegroundService::class.java).apply {
                action = ACTION_REMOVE_QUEUED
                putExtra(EXTRA_TASK_ID, taskId)
            })
        }

        fun cancelAllDownloads(context: Context) {
            dispatchServiceIntent(context, Intent(context, DownloadForegroundService::class.java).apply {
                action = ACTION_CANCEL_ALL
            })
        }
    }

    override fun onCreate() {
        super.onCreate()
        val powerManager = getSystemService(Context.POWER_SERVICE) as PowerManager
        wakeLock = powerManager.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "Droply::DownloadWakeLock").apply {
            acquire(60 * 60 * 1000L)
        }
    }

    override fun onTaskRemoved(rootIntent: Intent?) {
        super.onTaskRemoved(rootIntent)
        Log.d(TAG, "onTaskRemoved: Droply foreground download continues in background.")
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_START -> {
                val url = intent.getStringExtra(EXTRA_URL) ?: return START_STICKY
                val quality = intent.getStringExtra(EXTRA_QUALITY) ?: "best"
                val title = intent.getStringExtra(EXTRA_TITLE) ?: "Media Download"
                val isAudio = intent.getBooleanExtra(EXTRA_IS_AUDIO, false)
                val isPlaylist = intent.getBooleanExtra(EXTRA_IS_PLAYLIST, false)
                val thumbnailUrl = intent.getStringExtra(EXTRA_THUMBNAIL_URL)

                val isBusy = (downloadJob?.isActive == true || isPaused) && activeUrl.isNotBlank()
                if (isBusy) {
                    val queuedTask = QueuedDownloadTask(
                        url = url,
                        quality = quality,
                        title = title,
                        isAudio = isAudio,
                        isPlaylist = isPlaylist,
                        thumbnailUrl = thumbnailUrl
                    )
                    DownloadTracker.enqueueTask(queuedTask)
                    return START_STICKY
                }

                startDownloadTask(url, quality, title, isAudio, isPlaylist, thumbnailUrl)
            }

            ACTION_PAUSE -> {
                isPaused = true
                isCancelled = false
                YoutubeDLEngine.cancelProcess(activeTaskId)
                downloadJob?.cancel()
                val current = DownloadTracker.activeTask.value
                DownloadTracker.updateProgress(
                    (current ?: DownloadTaskProgress(
                        taskId = activeTaskId,
                        currentTitle = activeTitle,
                        isAudio = activeIsAudio
                    )).copy(
                        status = TaskStatus.PAUSED,
                        speedFormatted = "--",
                        etaFormatted = ""
                    )
                )
                getSystemService(NotificationManager::class.java)?.notify(
                    NOTIFICATION_ID,
                    buildPausedNotification(activeTitle)
                )
            }

            ACTION_RESUME -> {
                if (isPaused && activeUrl.isNotBlank()) {
                    isPaused = false
                    isCancelled = false
                    val current = DownloadTracker.activeTask.value
                    if (current != null) {
                        DownloadTracker.updateProgress(
                            current.copy(
                                status = TaskStatus.DOWNLOADING,
                                speedFormatted = "Resuming..."
                            )
                        )
                    }
                    getSystemService(NotificationManager::class.java)?.notify(
                        NOTIFICATION_ID,
                        buildProgressNotification(activeTitle, current?.progressPercent ?: 0f, "Resuming download...")
                    )
                    runDownload()
                }
            }

            ACTION_CANCEL -> {
                isCancelled = true
                isPaused = false
                YoutubeDLEngine.cancelProcess(activeTaskId)
                downloadJob?.cancel()

                try {
                    val taskTempDir = File(StorageHelper.getTempDownloadDir(this), activeTaskId)
                    if (taskTempDir.exists()) taskTempDir.deleteRecursively()
                } catch (e: Exception) {
                    Log.w(TAG, "Temp dir cleanup on cancel: ${e.message}")
                }

                DownloadTracker.updateProgress(
                    DownloadTaskProgress(
                        taskId = activeTaskId,
                        status = TaskStatus.CANCELLED,
                        currentTitle = activeTitle,
                        errorMessage = "Cancelled by user",
                        isAudio = activeIsAudio
                    )
                )
                processNextInQueueOrStop()
            }

            ACTION_CANCEL_ALL -> {
                DownloadTracker.clearQueue()
                isCancelled = true
                isPaused = false
                YoutubeDLEngine.cancelProcess(activeTaskId)
                downloadJob?.cancel()

                try {
                    val taskTempDir = File(StorageHelper.getTempDownloadDir(this), activeTaskId)
                    if (taskTempDir.exists()) taskTempDir.deleteRecursively()
                } catch (e: Exception) {
                    Log.w(TAG, "Temp dir cleanup on cancel all: ${e.message}")
                }

                DownloadTracker.updateProgress(
                    DownloadTaskProgress(
                        taskId = activeTaskId,
                        status = TaskStatus.CANCELLED,
                        currentTitle = activeTitle,
                        errorMessage = "Cancelled by user",
                        isAudio = activeIsAudio
                    )
                )
                getSystemService(NotificationManager::class.java)?.cancel(NOTIFICATION_ID)
                stopForeground(STOP_FOREGROUND_REMOVE)
                stopSelf()
            }

            ACTION_REMOVE_QUEUED -> {
                intent.getStringExtra(EXTRA_TASK_ID)?.let { DownloadTracker.removeQueuedTask(it) }
            }
        }
        return START_STICKY
    }

    private fun runDownload() {
        downloadJob = serviceScope.launch {
            val taskTempDir = File(StorageHelper.getTempDownloadDir(this@DownloadForegroundService), activeTaskId).apply { mkdirs() }
            val result = YoutubeDLEngine.executeDownload(
                context = this@DownloadForegroundService,
                url = activeUrl,
                qualityId = activeQuality,
                targetDir = taskTempDir,
                isPlaylist = activeIsPlaylist,
                processId = activeTaskId
            ) { progress, eta, line ->
                if (isPaused || isCancelled || !isActive) return@executeDownload

                if (activeIsPlaylist && !line.contains("frag", ignoreCase = true)) {
                    val playlistMatch = Regex(
                        """(?:Downloading\s+(?:video|item)|\[download\])\s*(\d+)\s+of\s+(\d+)""",
                        RegexOption.IGNORE_CASE
                    ).find(line)
                    if (playlistMatch != null) {
                        val currentItem = playlistMatch.groupValues[1].toIntOrNull()
                        val totalItems = playlistMatch.groupValues[2].toIntOrNull()
                        if (currentItem != null && totalItems != null && totalItems > 1) {
                            playlistCompleted = currentItem
                            playlistTotal = totalItems
                        }
                    }
                }

                val safeProgress = if (progress >= 0f) {
                    progress.coerceIn(0f, 100f).also { lastValidProgress = it }
                } else {
                    lastValidProgress
                }

                val now = System.currentTimeMillis()
                if (now - lastProgressEmitTime >= 250L || safeProgress >= 99.5f) {
                    lastProgressEmitTime = now
                    val etaText = if (eta > 0) "${eta}s remaining" else ""
                    val rawSpeed = extractSpeed(line)
                    val speed = if (rawSpeed != "--") rawSpeed else if (safeProgress <= 0f) "Starting..." else "--"
                    val statusText = if (playlistTotal > 1) {
                        "Item $playlistCompleted of $playlistTotal • ${safeProgress.toInt()}% • $speed"
                    } else {
                        "${safeProgress.toInt()}% • $speed"
                    }

                    updateNotification(activeTitle, safeProgress, statusText)
                    DownloadTracker.updateProgress(
                        DownloadTaskProgress(
                            taskId = activeTaskId,
                            status = TaskStatus.DOWNLOADING,
                            progressPercent = safeProgress,
                            etaFormatted = etaText,
                            speedFormatted = speed,
                            currentTitle = activeTitle,
                            completedItems = playlistCompleted,
                            totalItems = playlistTotal,
                            isAudio = activeIsAudio,
                            thumbnailUrl = activeThumbnailUrl
                        )
                    )
                }
            }

            result.onSuccess { completedFiles ->
                if (isPaused || isCancelled || !isActive) return@onSuccess

                var lastSavedUri: String? = null
                var savedCount = 0
                for (file in completedFiles) {
                    val mediaUri = StorageHelper.saveToPublicMedia(
                        context = this@DownloadForegroundService,
                        sourceFile = file,
                        title = file.nameWithoutExtension,
                        isAudio = activeIsAudio
                    )
                    if (mediaUri != null) {
                        lastSavedUri = mediaUri.toString()
                        savedCount++
                    }
                    file.delete()
                }
                taskTempDir.deleteRecursively()

                DownloadTracker.updateProgress(
                    DownloadTaskProgress(
                        taskId = activeTaskId,
                        status = TaskStatus.COMPLETED,
                        progressPercent = 100f,
                        currentTitle = activeTitle,
                        completedItems = savedCount,
                        totalItems = savedCount.coerceAtLeast(1),
                        savedFilePath = lastSavedUri,
                        isAudio = activeIsAudio,
                        thumbnailUrl = activeThumbnailUrl
                    )
                )
                showCompleteNotification(activeTitle, savedCount, lastSavedUri)
                processNextInQueueOrStop()
            }.onFailure { error ->
                if (isPaused) return@onFailure
                if (isCancelled) {
                    taskTempDir.deleteRecursively()
                    return@onFailure
                }
                taskTempDir.deleteRecursively()
                if (isActive) {
                    Log.e(TAG, "Download failed: ${error.message}", error)
                    DownloadTracker.updateProgress(
                        DownloadTaskProgress(
                            taskId = activeTaskId,
                            status = TaskStatus.FAILED,
                            currentTitle = activeTitle,
                            errorMessage = error.message ?: "Download failed",
                            isAudio = activeIsAudio,
                            thumbnailUrl = activeThumbnailUrl
                        )
                    )
                    showFailedNotification(activeTitle, error.message ?: "Download encountered an error")
                    processNextInQueueOrStop()
                }
            }
        }
    }

    private fun startDownloadTask(
        url: String,
        quality: String,
        title: String,
        isAudio: Boolean,
        isPlaylist: Boolean,
        thumbnailUrl: String? = null
    ) {
        activeUrl = url
        activeQuality = quality
        activeTitle = title
        activeIsAudio = isAudio
        activeIsPlaylist = isPlaylist
        activeThumbnailUrl = thumbnailUrl

        val urlHash = kotlin.math.abs(activeUrl.hashCode()).toString(16)
        activeTaskId = "dl_$urlHash"
        isPaused = false
        isCancelled = false
        lastProgressEmitTime = 0L
        lastValidProgress = 0f
        playlistCompleted = 0
        playlistTotal = 1

        DownloadTracker.updateProgress(
            DownloadTaskProgress(
                taskId = activeTaskId,
                status = TaskStatus.DOWNLOADING,
                progressPercent = 0f,
                speedFormatted = "Connecting...",
                currentTitle = activeTitle,
                totalItems = if (activeIsPlaylist) 0 else 1,
                isAudio = activeIsAudio,
                thumbnailUrl = activeThumbnailUrl
            )
        )

        startForeground(NOTIFICATION_ID, buildProgressNotification(activeTitle, 0f, "Starting download..."))
        downloadJob?.cancel()
        runDownload()
    }

    private fun processNextInQueueOrStop() {
        val nextTask = DownloadTracker.pollNextQueuedTask()
        if (nextTask != null) {
            startDownloadTask(
                url = nextTask.url,
                quality = nextTask.quality,
                title = nextTask.title,
                isAudio = nextTask.isAudio,
                isPlaylist = nextTask.isPlaylist,
                thumbnailUrl = nextTask.thumbnailUrl
            )
        } else {
            getSystemService(NotificationManager::class.java)?.cancel(NOTIFICATION_ID)
            stopForeground(STOP_FOREGROUND_DETACH)
            stopSelf()
        }
    }

    private fun extractSpeed(line: String): String {
        val match = Regex("""at\s+([0-9.]+\s*[kKmMgG]i?B/s)""").find(line)
        return match?.groupValues?.get(1) ?: "--"
    }

    private fun buildProgressNotification(title: String, progress: Float, statusText: String): android.app.Notification {
        val pausePendingIntent = PendingIntent.getService(
            this,
            2,
            Intent(this, DownloadForegroundService::class.java).apply { action = ACTION_PAUSE },
            PendingIntent.FLAG_IMMUTABLE
        )
        val cancelPendingIntent = PendingIntent.getService(
            this,
            1,
            Intent(this, DownloadForegroundService::class.java).apply { action = ACTION_CANCEL },
            PendingIntent.FLAG_IMMUTABLE
        )

        return NotificationCompat.Builder(this, DroplyApplication.CHANNEL_ID)
            .setContentTitle("Downloading: $title")
            .setContentText(statusText)
            .setSmallIcon(android.R.drawable.stat_sys_download)
            .setProgress(100, progress.toInt().coerceIn(0, 100), false)
            .setOngoing(true)
            .setContentIntent(getLaunchIntent())
            .addAction(android.R.drawable.ic_media_pause, "Pause", pausePendingIntent)
            .addAction(android.R.drawable.ic_menu_close_clear_cancel, "Cancel", cancelPendingIntent)
            .build()
    }

    private fun buildPausedNotification(title: String): android.app.Notification {
        val resumePendingIntent = PendingIntent.getService(
            this,
            3,
            Intent(this, DownloadForegroundService::class.java).apply { action = ACTION_RESUME },
            PendingIntent.FLAG_IMMUTABLE
        )
        val cancelPendingIntent = PendingIntent.getService(
            this,
            1,
            Intent(this, DownloadForegroundService::class.java).apply { action = ACTION_CANCEL },
            PendingIntent.FLAG_IMMUTABLE
        )

        return NotificationCompat.Builder(this, DroplyApplication.CHANNEL_ID)
            .setContentTitle("Paused: $title")
            .setContentText("Download paused. Tap Resume to continue.")
            .setSmallIcon(android.R.drawable.ic_media_pause)
            .setOngoing(true)
            .setContentIntent(getLaunchIntent())
            .addAction(android.R.drawable.ic_media_play, "Resume", resumePendingIntent)
            .addAction(android.R.drawable.ic_menu_close_clear_cancel, "Cancel", cancelPendingIntent)
            .build()
    }

    private fun updateNotification(title: String, progress: Float, statusText: String) {
        getSystemService(NotificationManager::class.java)?.notify(
            NOTIFICATION_ID,
            buildProgressNotification(title, progress, statusText)
        )
    }

    private fun showCompleteNotification(title: String, savedCount: Int, savedUri: String? = null) {
        val notificationManager = getSystemService(NotificationManager::class.java)
        val text = if (savedCount > 1) {
            "Playlist downloaded: $savedCount items saved to Droply library."
        } else {
            "$title saved to Droply media library."
        }
        val builder = NotificationCompat.Builder(this, DroplyApplication.CHANNEL_ID)
            .setContentTitle("Download Complete")
            .setContentText(text)
            .setSmallIcon(android.R.drawable.stat_sys_download_done)
            .setAutoCancel(true)
            .setContentIntent(getLaunchIntent())

        val openIntent = StorageHelper.getOpenMediaIntent(this, savedUri, title, activeIsAudio)
        if (openIntent != null) {
            val pendingOpen = PendingIntent.getActivity(
                this,
                activeTaskId.hashCode(),
                openIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            builder.addAction(
                android.R.drawable.ic_media_play,
                if (activeIsAudio) "Play Audio" else "Open Video",
                pendingOpen
            )
        }

        val notifId = NOTIFICATION_ID + 10 + (kotlin.math.abs(activeTaskId.hashCode()) % 1000)
        notificationManager?.notify(notifId, builder.build())
    }

    private fun showFailedNotification(title: String, error: String) {
        val notif = NotificationCompat.Builder(this, DroplyApplication.CHANNEL_ID)
            .setContentTitle("Download Failed")
            .setContentText("$title: $error")
            .setSmallIcon(android.R.drawable.stat_notify_error)
            .setAutoCancel(true)
            .build()
        val notifId = NOTIFICATION_ID + 2000 + (kotlin.math.abs(activeTaskId.hashCode()) % 1000)
        getSystemService(NotificationManager::class.java)?.notify(notifId, notif)
    }

    private fun getLaunchIntent(): PendingIntent {
        val intent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP
        }
        return PendingIntent.getActivity(this, 0, intent, PendingIntent.FLAG_IMMUTABLE)
    }

    override fun onDestroy() {
        super.onDestroy()
        downloadJob?.cancel()
        serviceScope.cancel()
        try {
            if (wakeLock?.isHeld == true) wakeLock?.release()
        } catch (e: Exception) {
            Log.w(TAG, "Error releasing wakeLock: ${e.message}")
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null
}
