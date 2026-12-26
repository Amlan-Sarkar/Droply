package com.droply.app.data.models

import java.util.Locale

data class QualityOption(
    val id: String,
    val label: String,
    val resolutionLabel: String,
    val isAudioOnly: Boolean = false,
    val kbpsEstimate: Int = 2500,
    val estimatedSizeFormatted: String? = null
)

data class PlaylistItem(
    val id: String,
    val title: String,
    val url: String,
    val durationFormatted: String? = null,
    val durationSeconds: Int = 0,
    val thumbnail: String? = null,
    val isSelected: Boolean = true
)

data class MediaMetadata(
    val url: String,
    val title: String,
    val channel: String? = null,
    val durationFormatted: String? = null,
    val durationSeconds: Int = 0,
    val thumbnail: String? = null,
    val platform: String = "Universal",
    val isPlaylist: Boolean = false,
    val playlistItems: List<PlaylistItem> = emptyList(),
    val availableQualities: List<QualityOption> = defaultQualityOptions(durationSecs = 0, itemCount = 1)
)

fun formatSizeBytes(bytes: Long): String {
    if (bytes <= 0L) return ""
    val b = bytes.toDouble()
    return when {
        b >= 1024.0 * 1024.0 * 1024.0 -> String.format(Locale.US, "%.1f GB", b / (1024.0 * 1024.0 * 1024.0))
        b >= 1024.0 * 1024.0 -> String.format(Locale.US, "%.1f MB", b / (1024.0 * 1024.0))
        b >= 1024.0 -> String.format(Locale.US, "%.0f KB", b / 1024.0)
        else -> String.format(Locale.US, "%.0f B", b)
    }
}

fun estimateFormattedSize(durationSecs: Int, kbps: Int, count: Int = 1): String {
    val effectiveDur = if (durationSecs > 0) durationSecs.toLong() else 210L
    val singleBytes = (kbps.toLong() * 1000L / 8L) * effectiveDur
    val totalBytes = singleBytes * count.toLong().coerceAtLeast(1L)
    val formatted = formatSizeBytes(totalBytes)
    return if (count > 1) "~$formatted ($count items)" else "~$formatted"
}

fun defaultQualityOptions(durationSecs: Int, itemCount: Int = 1): List<QualityOption> = listOf(
    QualityOption("best", "Best Auto", "Max Available", false, 5500, estimateFormattedSize(durationSecs, 5500, itemCount)),
    QualityOption("2160p", "4K UHD", "2160p", false, 8000, estimateFormattedSize(durationSecs, 8000, itemCount)),
    QualityOption("1440p", "2K QHD", "1440p", false, 5500, estimateFormattedSize(durationSecs, 5500, itemCount)),
    QualityOption("1080p", "Full HD", "1080p", false, 3500, estimateFormattedSize(durationSecs, 3500, itemCount)),
    QualityOption("720p", "HD 720p", "720p", false, 1900, estimateFormattedSize(durationSecs, 1900, itemCount)),
    QualityOption("480p", "SD 480p", "480p", false, 900, estimateFormattedSize(durationSecs, 900, itemCount)),
    QualityOption("audio_mp3", "MP3 Audio", "320 kbps", true, 320, estimateFormattedSize(durationSecs, 320, itemCount)),
    QualityOption("audio_m4a", "M4A AAC", "192 kbps", true, 192, estimateFormattedSize(durationSecs, 192, itemCount)),
    QualityOption("audio_opus", "OPUS Audio", "160 kbps", true, 160, estimateFormattedSize(durationSecs, 160, itemCount)),
    QualityOption("audio_wav", "WAV Lossless", "PCM Audio", true, 1411, estimateFormattedSize(durationSecs, 1411, itemCount))
)
