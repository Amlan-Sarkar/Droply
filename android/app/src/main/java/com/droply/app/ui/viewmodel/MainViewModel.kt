package com.droply.app.ui.viewmodel

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.droply.app.DroplyApplication
import com.droply.app.data.DownloadLocationMode
import com.droply.app.data.DownloadTracker
import com.droply.app.data.DroplyPreferences
import com.droply.app.data.DroplySettings
import com.droply.app.data.DroplyThemeMode
import com.droply.app.data.models.DownloadTaskProgress
import com.droply.app.data.models.QueuedDownloadTask
import com.droply.app.data.models.TaskStatus
import com.droply.app.data.models.isAudioQualityId
import com.droply.app.data.repository.DefaultMediaRepository
import com.droply.app.data.repository.MediaRepository
import com.droply.app.engine.ClassifiedEngineError
import com.droply.app.engine.EngineErrorClassifier
import com.droply.app.engine.StorageHelper
import com.droply.app.engine.UpdateManager
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class MainViewModel(
    private val repository: MediaRepository
) : ViewModel() {

    constructor() : this(DefaultMediaRepository())

    private val _uiState = MutableStateFlow(MainUiState())
    val uiState: StateFlow<MainUiState> = _uiState.asStateFlow()

    val activeDownload: StateFlow<DownloadTaskProgress?> = DownloadTracker.activeTask
    val queuedTasks: StateFlow<List<QueuedDownloadTask>> = DownloadTracker.queue
    val downloadHistory: StateFlow<List<DownloadTaskProgress>> = DownloadTracker.history
    val settings: StateFlow<DroplySettings> = DroplyPreferences.settings

    fun onUrlChanged(url: String) {
        _uiState.update { it.copy(urlInput = url) }
    }

    fun onClearUrl() {
        _uiState.update { it.copy(urlInput = "", mediaMetadata = null, classifiedError = null) }
    }

    fun onPasteUrl(text: String) {
        val trimmed = text.trim()
        if (trimmed.isNotBlank()) {
            _uiState.update { it.copy(urlInput = trimmed) }
        }
    }

    fun fetchMedia(
        context: Context,
        urlOverride: String? = null,
        onComplete: (() -> Unit)? = null
    ) {
        val targetUrl = (urlOverride ?: _uiState.value.urlInput).trim()
        if (targetUrl.isBlank()) return

        _uiState.update {
            it.copy(
                isFetching = true,
                classifiedError = null,
                urlInput = targetUrl
            )
        }

        viewModelScope.launch {
            val result = repository.fetchMetadata(context, targetUrl)
            result.onSuccess { metadata ->
                _uiState.update {
                    it.copy(
                        isFetching = false,
                        mediaMetadata = metadata,
                        selectedQuality = "best",
                        selectedPlaylistIds = metadata.playlistItems.map { item -> item.id }.toSet()
                    )
                }
                onComplete?.invoke()
            }.onFailure { error ->
                val classified = if (error.message?.contains("instance not initialized") == true && DroplyApplication.initError != null) {
                    ClassifiedEngineError(
                        source = "Runtime",
                        code = "ENGINE_INIT_ERROR",
                        friendly = "Embedded engine failed to initialize.",
                        suggestion = "Restart Droply or reinstall the APK if storage permission was denied.",
                        technical = DroplyApplication.initError ?: error.message.orEmpty()
                    )
                } else {
                    EngineErrorClassifier.classify(error.message)
                }
                _uiState.update {
                    it.copy(
                        isFetching = false,
                        classifiedError = classified
                    )
                }
                onComplete?.invoke()
            }
        }
    }

    fun onQualitySelected(qualityId: String) {
        _uiState.update { it.copy(selectedQuality = qualityId) }
    }

    fun onTogglePlaylistItem(id: String) {
        _uiState.update { current ->
            val updated = if (current.selectedPlaylistIds.contains(id)) {
                current.selectedPlaylistIds - id
            } else {
                current.selectedPlaylistIds + id
            }
            current.copy(selectedPlaylistIds = updated)
        }
    }

    fun onSelectAllPlaylistItems() {
        _uiState.update { current ->
            val allIds = current.mediaMetadata?.playlistItems?.map { it.id }?.toSet() ?: emptySet()
            current.copy(selectedPlaylistIds = allIds)
        }
    }

    fun onDeselectAllPlaylistItems() {
        _uiState.update { it.copy(selectedPlaylistIds = emptySet()) }
    }

    fun startDownload(context: Context, onToast: (String) -> Unit) {
        val meta = _uiState.value.mediaMetadata ?: return
        val selectedQuality = _uiState.value.selectedQuality
        val selectedPlaylistIds = _uiState.value.selectedPlaylistIds

        val isPlaylist = meta.isPlaylist
        val hasItems = meta.playlistItems.isNotEmpty()
        val selectedCount = if (hasItems) selectedPlaylistIds.size else 0

        val isAudio = isAudioQualityId(selectedQuality)
        val isSubset = isPlaylist && hasItems && selectedCount < meta.playlistItems.size

        val downloadUrl = if (isSubset) {
            meta.playlistItems.filter { selectedPlaylistIds.contains(it.id) }.joinToString("\n") { it.url }
        } else {
            meta.url
        }

        val isBusy = DownloadTracker.activeTask.value != null &&
            (DownloadTracker.activeTask.value?.status == TaskStatus.DOWNLOADING ||
                DownloadTracker.activeTask.value?.status == TaskStatus.PAUSED)

        repository.startDownload(
            context = context,
            url = downloadUrl,
            quality = selectedQuality,
            title = if (isSubset) "${meta.title} ($selectedCount items)" else meta.title,
            isAudio = isAudio,
            isPlaylist = if (isSubset) false else meta.isPlaylist,
            thumbnailUrl = meta.thumbnail
        )

        val toastMsg = if (isBusy) {
            val queuePos = DownloadTracker.queue.value.size + 1
            "Added to queue (#$queuePos) • Auto-starts next"
        } else if (isPlaylist) {
            "Starting download for $selectedCount items!"
        } else {
            "Download started! Tap Downloads to view progress."
        }
        onToast(toastMsg)
    }

    fun pauseDownload(context: Context) = repository.pauseDownload(context)
    fun resumeDownload(context: Context) = repository.resumeDownload(context)
    fun cancelDownload(context: Context) = repository.cancelDownload(context)
    fun cancelAllDownloads(context: Context) = repository.cancelAllDownloads(context)
    fun removeQueuedTask(id: String) = DownloadTracker.removeQueuedTask(id)
    fun clearQueue() = DownloadTracker.clearQueue()
    fun openMedia(context: Context, item: DownloadTaskProgress) = StorageHelper.openMedia(context, item)
    fun removeHistoryItem(taskId: String) = DownloadTracker.removeHistoryItem(taskId)
    fun clearHistory() = DownloadTracker.clearAllHistory()

    fun setThemeMode(context: Context, mode: DroplyThemeMode) = DroplyPreferences.setThemeMode(context, mode)
    fun setEngineChannel(context: Context, channel: String) = DroplyPreferences.setEngineChannel(context, channel)
    fun setEmbedMetadata(context: Context, enabled: Boolean) = DroplyPreferences.setEmbedMetadata(context, enabled)
    fun setSponsorblockRemove(context: Context, enabled: Boolean) = DroplyPreferences.setSponsorblockRemove(context, enabled)
    fun setDownloadLocationMode(context: Context, mode: DownloadLocationMode) =
        DroplyPreferences.setDownloadLocationMode(context, mode)

    fun setCustomDownloadFolder(context: Context, uri: Uri, onResult: (Boolean, String) -> Unit) {
        try {
            val flags = Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
            try {
                context.contentResolver.takePersistableUriPermission(uri, flags)
            } catch (_: SecurityException) {
                context.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_WRITE_URI_PERMISSION)
            }
            val label = DroplyPreferences.formatTreeUriDisplayName(uri.toString())
            DroplyPreferences.setCustomDownloadFolder(context, uri.toString(), label)
            onResult(true, "Downloads will save to $label")
        } catch (e: Exception) {
            onResult(false, "Unable to persist folder access: ${e.message ?: "Permission denied"}")
        }
    }

    fun importCookiesUri(context: Context, uri: Uri, onResult: (Boolean, String) -> Unit) {
        try {
            val stream = context.contentResolver.openInputStream(uri)
                ?: return onResult(false, "Unable to read selected file.")
            val res = DroplyPreferences.importCookies(context, stream)
            res.onSuccess {
                onResult(true, "cookies.txt imported and activated!")
            }.onFailure { err ->
                onResult(false, err.message ?: "Invalid cookies.txt file.")
            }
        } catch (e: Exception) {
            onResult(false, e.message ?: "Failed importing cookies.txt.")
        }
    }

    fun clearCookies(context: Context, onDone: () -> Unit) {
        DroplyPreferences.clearCookies(context)
        onDone()
    }

    fun checkForUpdates(onErrorToast: (String) -> Unit) {
        _uiState.update { it.copy(isCheckingUpdate = true) }
        viewModelScope.launch {
            val result = repository.checkForUpdates()
            result.onSuccess { info ->
                _uiState.update {
                    it.copy(
                        isCheckingUpdate = false,
                        updateInfo = info,
                        showUpdateDialog = true
                    )
                }
            }.onFailure { err ->
                _uiState.update { it.copy(isCheckingUpdate = false) }
                onErrorToast("Update check: ${err.message}")
            }
        }
    }

    fun updateEngineCore(context: Context, onResult: (isSuccess: Boolean, message: String) -> Unit) {
        viewModelScope.launch {
            val result = repository.updateEngineCore(context)
            result.onSuccess { msg ->
                onResult(true, "$msg Please retry analyzing.")
            }.onFailure { err ->
                onResult(false, "Engine update failed: ${err.message}")
            }
        }
    }

    fun dismissError() {
        _uiState.update { it.copy(classifiedError = null) }
    }

    fun setDownloadsSheetVisible(visible: Boolean) {
        _uiState.update { it.copy(showDownloadsSheet = visible) }
    }

    fun setSettingsSheetVisible(visible: Boolean) {
        _uiState.update { it.copy(showSettingsSheet = visible) }
    }

    fun setUpdateDialogVisible(visible: Boolean) {
        _uiState.update {
            it.copy(
                showUpdateDialog = visible,
                apkDownloadError = if (!visible) null else it.apkDownloadError
            )
        }
    }

    fun downloadAndInstallApk(context: Context, apkUrl: String, onErrorToast: (String) -> Unit) {
        if (_uiState.value.isDownloadingApk) return
        _uiState.update {
            it.copy(isDownloadingApk = true, apkDownloadPercent = 0, apkDownloadError = null)
        }
        viewModelScope.launch {
            val result = UpdateManager.downloadAndInstallApk(context, apkUrl) { pct ->
                _uiState.update { it.copy(apkDownloadPercent = pct) }
            }
            result.onSuccess {
                _uiState.update {
                    it.copy(isDownloadingApk = false, apkDownloadPercent = 100)
                }
            }.onFailure { err ->
                val msg = err.message ?: "Failed to download APK update."
                _uiState.update {
                    it.copy(isDownloadingApk = false, apkDownloadError = msg)
                }
                onErrorToast(msg)
            }
        }
    }
}
