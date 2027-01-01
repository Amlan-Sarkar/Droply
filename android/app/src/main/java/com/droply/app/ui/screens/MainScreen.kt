package com.droply.app.ui.screens

import android.content.ClipDescription
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.droply.app.R
import com.droply.app.data.DownloadLocationMode
import com.droply.app.data.models.TaskStatus
import com.droply.app.engine.UpdateManager
import com.droply.app.ui.components.*
import com.droply.app.ui.theme.DroplyTheme
import com.droply.app.ui.viewmodel.MainViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MainScreen(
    sharedUrl: String? = null,
    onSharedUrlConsumed: () -> Unit = {},
    viewModel: MainViewModel = viewModel()
) {
    val context = LocalContext.current
    val colors = DroplyTheme.colors
    val uiState by viewModel.uiState.collectAsState()
    val activeDownload by viewModel.activeDownload.collectAsState()
    val queuedTasks by viewModel.queuedTasks.collectAsState()
    val downloadHistory by viewModel.downloadHistory.collectAsState()
    val settings by viewModel.settings.collectAsState()

    val cookiesPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            viewModel.importCookiesUri(context, uri) { ok, message ->
                Toast.makeText(context, message, if (ok) Toast.LENGTH_SHORT else Toast.LENGTH_LONG).show()
            }
        }
    }

    val folderPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree()
    ) { uri ->
        if (uri != null) {
            viewModel.setCustomDownloadFolder(context, uri) { ok, message ->
                Toast.makeText(context, message, if (ok) Toast.LENGTH_SHORT else Toast.LENGTH_LONG).show()
            }
        }
    }

    LaunchedEffect(sharedUrl) {
        if (!sharedUrl.isNullOrBlank()) {
            viewModel.fetchMedia(context, sharedUrl) {
                onSharedUrlConsumed()
            }
        }
    }

    Scaffold(
        containerColor = colors.bgDark,
        topBar = {
            Column {
                TopAppBar(
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = colors.surfaceDark,
                        titleContentColor = colors.textPrimary
                    ),
                    title = {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Image(
                                painter = painterResource(id = R.drawable.droply_logo),
                                contentDescription = "Droply",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(RoundedCornerShape(10.dp))
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Column {
                                Text(
                                    "Droply",
                                    fontSize = 18.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = colors.textPrimary
                                )
                                Text(
                                    "Local Media Downloader",
                                    fontSize = 11.sp,
                                    color = colors.textSecondary
                                )
                            }
                        }
                    },
                    actions = {
                        IconButton(onClick = { viewModel.setSettingsSheetVisible(true) }) {
                            Icon(
                                Icons.Default.Settings,
                                contentDescription = "Settings & Themes",
                                tint = colors.textSecondary
                            )
                        }

                        IconButton(onClick = {
                            viewModel.checkForUpdates { errorMsg ->
                                Toast.makeText(context, errorMsg, Toast.LENGTH_SHORT).show()
                            }
                        }) {
                            if (uiState.isCheckingUpdate) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(16.dp),
                                    color = colors.accentPrimary,
                                    strokeWidth = 2.dp
                                )
                            } else {
                                Icon(
                                    Icons.Default.Refresh,
                                    contentDescription = "Check Updates",
                                    tint = colors.textSecondary
                                )
                            }
                        }

                        val hasActive = activeDownload != null &&
                            (activeDownload?.status == TaskStatus.DOWNLOADING || activeDownload?.status == TaskStatus.PAUSED)
                        val hasPendingDownloads = hasActive || queuedTasks.isNotEmpty()
                        Box(contentAlignment = Alignment.Center) {
                            IconButton(onClick = { viewModel.setDownloadsSheetVisible(true) }) {
                                Icon(
                                    Icons.Default.Download,
                                    contentDescription = "Downloads",
                                    tint = if (hasPendingDownloads) colors.accentPrimary else colors.textPrimary
                                )
                            }
                            if (hasPendingDownloads) {
                                Box(
                                    modifier = Modifier
                                        .size(8.dp)
                                        .align(Alignment.TopEnd)
                                        .offset(x = (-6).dp, y = 6.dp)
                                        .clip(CircleShape)
                                        .background(colors.accentSecondary)
                                )
                            }
                        }
                    }
                )
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(2.dp)
                        .background(
                            Brush.horizontalGradient(
                                listOf(colors.accentPrimary, colors.accentSecondary)
                            )
                        )
                )
            }
        },
        bottomBar = {
            activeDownload?.let { task ->
                if (task.status == TaskStatus.DOWNLOADING || task.status == TaskStatus.PAUSED) {
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { viewModel.setDownloadsSheetVisible(true) },
                        color = colors.surfaceDark,
                        border = BorderStroke(1.dp, colors.borderSubtle),
                        shadowElevation = 8.dp
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 10.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(32.dp)
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(colors.accentContainer),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = if (task.status == TaskStatus.DOWNLOADING) Icons.Default.Download else Icons.Default.Pause,
                                            contentDescription = null,
                                            tint = colors.accentLight,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Column {
                                        Text(
                                            text = task.currentTitle.ifBlank { "Downloading media..." },
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = colors.textPrimary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = "${task.progressPercent.toInt().coerceIn(0, 100)}% • ${task.speedFormatted.ifBlank { "Calculating..." }} • Tap for details",
                                            fontSize = 11.sp,
                                            color = colors.textSecondary
                                        )
                                    }
                                }

                                IconButton(
                                    onClick = {
                                        if (task.status == TaskStatus.DOWNLOADING) {
                                            viewModel.pauseDownload(context)
                                        } else {
                                            viewModel.resumeDownload(context)
                                        }
                                    }
                                ) {
                                    Icon(
                                        imageVector = if (task.status == TaskStatus.DOWNLOADING) Icons.Default.Pause else Icons.Default.PlayArrow,
                                        contentDescription = if (task.status == TaskStatus.DOWNLOADING) "Pause" else "Resume",
                                        tint = colors.accentSecondaryLight
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.height(8.dp))
                            val fraction = (task.progressPercent / 100f).coerceIn(0f, 1f)
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(4.dp)
                                    .clip(RoundedCornerShape(2.dp))
                                    .background(colors.borderSubtle)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxHeight()
                                        .fillMaxWidth(fraction)
                                        .background(
                                            Brush.horizontalGradient(
                                                listOf(colors.accentPrimary, colors.accentSecondary)
                                            )
                                        )
                                )
                            }
                        }
                    }
                }
            }
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item { Spacer(modifier = Modifier.height(8.dp)) }

            item {
                UrlInputCard(
                    urlInput = uiState.urlInput,
                    isFetching = uiState.isFetching,
                    cookiesReady = settings.cookiesReady,
                    engineChannel = settings.engineChannel,
                    onUrlChange = { viewModel.onUrlChanged(it) },
                    onClearUrl = { viewModel.onClearUrl() },
                    onPasteUrl = { viewModel.onPasteUrl(it) },
                    onFetchClick = { viewModel.fetchMedia(context) },
                    onOpenSettings = { viewModel.setSettingsSheetVisible(true) }
                )
            }

            uiState.classifiedError?.let { classifiedError ->
                item {
                    ErrorBanner(
                        error = classifiedError,
                        onDismiss = { viewModel.dismissError() },
                        onUpdateEngine = {
                            Toast.makeText(context, "Updating yt-dlp core engine...", Toast.LENGTH_SHORT).show()
                            viewModel.updateEngineCore(context) { _, msg ->
                                Toast.makeText(context, msg, Toast.LENGTH_LONG).show()
                            }
                        },
                        onImportCookies = {
                            cookiesPickerLauncher.launch(arrayOf("text/plain", "text/*", "*/*"))
                        }
                    )
                }
            }

            if (uiState.mediaMetadata == null && uiState.classifiedError == null) {
                item {
                    SupportedPlatformsCard(
                        currentUrl = uiState.urlInput,
                        onPlatformClick = { platform ->
                            val clip = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                            val clipText = if (clip.hasPrimaryClip() && clip.primaryClipDescription?.hasMimeType(ClipDescription.MIMETYPE_TEXT_PLAIN) == true) {
                                clip.primaryClip?.getItemAt(0)?.text?.toString()?.trim() ?: ""
                            } else ""

                            if (clipText.isNotBlank() && platform.domains.any { clipText.lowercase().contains(it) }) {
                                viewModel.onPasteUrl(clipText)
                                Toast.makeText(context, "Pasted ${platform.name} link", Toast.LENGTH_SHORT).show()
                            } else if (platform.domains.isNotEmpty()) {
                                Toast.makeText(context, "Paste any ${platform.name} link to download", Toast.LENGTH_SHORT).show()
                            }
                        }
                    )
                }
            }

            uiState.mediaMetadata?.let { meta ->
                item {
                    val isCurrentlyDownloading = activeDownload != null &&
                        (activeDownload?.status == TaskStatus.DOWNLOADING || activeDownload?.status == TaskStatus.PAUSED)
                    MediaPreviewCard(
                        meta = meta,
                        selectedQuality = uiState.selectedQuality,
                        selectedPlaylistCount = uiState.selectedPlaylistIds.size,
                        hasActiveDownload = isCurrentlyDownloading,
                        onQualitySelect = { viewModel.onQualitySelected(it) },
                        onDownloadClick = {
                            viewModel.startDownload(context) { toastMsg ->
                                Toast.makeText(context, toastMsg, Toast.LENGTH_SHORT).show()
                            }
                        }
                    )
                }

                if (meta.isPlaylist && meta.playlistItems.isNotEmpty()) {
                    item {
                        PlaylistVideosCard(
                            items = meta.playlistItems,
                            selectedIds = uiState.selectedPlaylistIds,
                            onToggleItem = { viewModel.onTogglePlaylistItem(it) },
                            onSelectAll = { viewModel.onSelectAllPlaylistItems() },
                            onDeselectAll = { viewModel.onDeselectAllPlaylistItems() }
                        )
                    }
                }
            }

            item { Spacer(modifier = Modifier.height(24.dp)) }
        }
    }

    if (uiState.showDownloadsSheet) {
        DownloadsSheet(
            activeDownload = activeDownload,
            queuedTasks = queuedTasks,
            downloadHistory = downloadHistory,
            onDismiss = { viewModel.setDownloadsSheetVisible(false) },
            onPauseDownload = { viewModel.pauseDownload(context) },
            onResumeDownload = { viewModel.resumeDownload(context) },
            onCancelDownload = { viewModel.cancelDownload(context) },
            onRemoveQueued = { viewModel.removeQueuedTask(it) },
            onClearQueue = { viewModel.clearQueue() },
            onOpenMedia = { viewModel.openMedia(context, it) },
            onRemoveHistoryItem = { viewModel.removeHistoryItem(it) },
            onClearHistory = { viewModel.clearHistory() }
        )
    }

    if (uiState.showSettingsSheet) {
        SettingsSheet(
            settings = settings,
            onDismiss = { viewModel.setSettingsSheetVisible(false) },
            onThemeSelect = { viewModel.setThemeMode(context, it) },
            onEngineChannelSelect = { viewModel.setEngineChannel(context, it) },
            onDownloadLocationModeSelect = { viewModel.setDownloadLocationMode(context, it) },
            onPickCustomFolder = {
                try {
                    folderPickerLauncher.launch(null)
                } catch (_: Exception) {
                    Toast.makeText(context, "Unable to open folder picker on this device.", Toast.LENGTH_SHORT).show()
                }
            },
            onEmbedMetadataToggle = { viewModel.setEmbedMetadata(context, it) },
            onSponsorblockToggle = { viewModel.setSponsorblockRemove(context, it) },
            onPickCookiesFile = {
                cookiesPickerLauncher.launch(arrayOf("text/plain", "text/*", "*/*"))
            },
            onClearCookies = {
                viewModel.clearCookies(context) {
                    Toast.makeText(context, "Cleared cookies.txt", Toast.LENGTH_SHORT).show()
                }
            },
            onUpdateEngineCore = {
                Toast.makeText(context, "Syncing yt-dlp core (${settings.engineChannel})...", Toast.LENGTH_SHORT).show()
                viewModel.updateEngineCore(context) { _, msg ->
                    Toast.makeText(context, msg, Toast.LENGTH_LONG).show()
                }
            }
        )
    }

    if (uiState.showUpdateDialog && uiState.updateInfo != null) {
        AppUpdateDialog(
            updateInfo = uiState.updateInfo!!,
            isDownloadingApk = uiState.isDownloadingApk,
            apkDownloadPercent = uiState.apkDownloadPercent,
            apkDownloadError = uiState.apkDownloadError,
            onDismiss = { viewModel.setUpdateDialogVisible(false) },
            onInstallApk = { apkUrl ->
                viewModel.downloadAndInstallApk(context, apkUrl) { errMsg ->
                    Toast.makeText(context, errMsg, Toast.LENGTH_LONG).show()
                }
            },
            onOpenDownloadLink = { url -> UpdateManager.openDownloadUrl(context, url) },
            onUpdateCoreEngine = {
                Toast.makeText(context, "Syncing yt-dlp core...", Toast.LENGTH_SHORT).show()
                viewModel.updateEngineCore(context) { _, msg ->
                    Toast.makeText(context, msg, Toast.LENGTH_LONG).show()
                }
                viewModel.setUpdateDialogVisible(false)
            }
        )
    }
}
