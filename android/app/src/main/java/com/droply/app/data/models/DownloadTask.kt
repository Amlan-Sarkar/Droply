package com.droply.app.data.models

enum class TaskStatus {
    IDLE,
    FETCHING,
    QUEUED,
    DOWNLOADING,
    PAUSED,
    MERGING,
    COMPLETED,
    FAILED,
    CANCELLED
}

data class QueuedDownloadTask(
    val id: String = java.util.UUID.randomUUID().toString(),
    val url: String,
    val quality: String,
    val title: String,
    val isAudio: Boolean = false,
    val isPlaylist: Boolean = false,
    val thumbnailUrl: String? = null,
    val addedAt: Long = System.currentTimeMillis()
)

data class DownloadTaskProgress(
    val taskId: String,
    val status: TaskStatus = TaskStatus.IDLE,
    val progressPercent: Float = 0f,
    val downloadedBytes: Long = 0L,
    val totalBytes: Long = 0L,
    val speedFormatted: String = "--",
    val etaFormatted: String = "--",
    val currentTitle: String = "",
    val completedItems: Int = 0,
    val totalItems: Int = 1,
    val savedFilePath: String? = null,
    val errorMessage: String? = null,
    val isAudio: Boolean = false,
    val mimeType: String? = null,
    val thumbnailUrl: String? = null
)

fun isAudioQualityId(qualityId: String): Boolean =
    qualityId.startsWith("audio_", ignoreCase = true)

fun audioQualityDisplayLabel(qualityId: String): String = when (qualityId.lowercase()) {
    "audio_mp3" -> "Audio (MP3)"
    "audio_m4a" -> "Audio (M4A)"
    "audio_opus" -> "Audio (OPUS)"
    "audio_wav" -> "Audio (WAV)"
    else -> qualityId
}

val DownloadTaskProgress.isAudioMedia: Boolean
    get() = isAudio ||
        savedFilePath?.contains("/Music/", ignoreCase = true) == true ||
        savedFilePath?.contains("/audio", ignoreCase = true) == true ||
        savedFilePath?.endsWith(".mp3", ignoreCase = true) == true ||
        savedFilePath?.endsWith(".m4a", ignoreCase = true) == true ||
        savedFilePath?.endsWith(".opus", ignoreCase = true) == true ||
        savedFilePath?.endsWith(".flac", ignoreCase = true) == true ||
        savedFilePath?.endsWith(".wav", ignoreCase = true) == true ||
        mimeType?.startsWith("audio/") == true
