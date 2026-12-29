package com.droply.app.ui.viewmodel

import com.droply.app.data.models.MediaMetadata
import com.droply.app.engine.AppUpdateInfo
import com.droply.app.engine.ClassifiedEngineError

data class MainUiState(
    val urlInput: String = "",
    val isFetching: Boolean = false,
    val mediaMetadata: MediaMetadata? = null,
    val selectedQuality: String = "best",
    val selectedPlaylistIds: Set<String> = emptySet(),
    val classifiedError: ClassifiedEngineError? = null,
    val showDownloadsSheet: Boolean = false,
    val showSettingsSheet: Boolean = false,
    val showUpdateDialog: Boolean = false,
    val updateInfo: AppUpdateInfo? = null,
    val isCheckingUpdate: Boolean = false,
    val isDownloadingApk: Boolean = false,
    val apkDownloadPercent: Int = 0,
    val apkDownloadError: String? = null
)
