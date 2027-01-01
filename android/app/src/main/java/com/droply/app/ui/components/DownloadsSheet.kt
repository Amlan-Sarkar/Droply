package com.droply.app.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.droply.app.data.models.DownloadTaskProgress
import com.droply.app.data.models.QueuedDownloadTask
import com.droply.app.data.models.TaskStatus
import com.droply.app.data.models.audioQualityDisplayLabel
import com.droply.app.data.models.isAudioMedia
import com.droply.app.ui.theme.DroplyTheme

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DownloadsSheet(
    activeDownload: DownloadTaskProgress?,
    queuedTasks: List<QueuedDownloadTask> = emptyList(),
    downloadHistory: List<DownloadTaskProgress>,
    onDismiss: () -> Unit,
    onPauseDownload: () -> Unit,
    onResumeDownload: () -> Unit,
    onCancelDownload: () -> Unit,
    onRemoveQueued: (String) -> Unit = {},
    onClearQueue: () -> Unit = {},
    onOpenMedia: (DownloadTaskProgress) -> Unit,
    onRemoveHistoryItem: (String) -> Unit,
    onClearHistory: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = DroplyTheme.colors

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = colors.surfaceDark,
        contentColor = colors.textPrimary,
        modifier = modifier
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.Download, contentDescription = null, tint = colors.accentPrimary)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        "Downloads",
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                        color = colors.textPrimary
                    )
                }
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Default.Close, contentDescription = "Close", tint = colors.textSecondary)
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            activeDownload?.let { task ->
                val isPaused = task.status == TaskStatus.PAUSED
                Card(
                    shape = RoundedCornerShape(12.dp),
                    colors = CardDefaults.cardColors(containerColor = colors.surfaceCard),
                    border = BorderStroke(1.dp, colors.borderSubtle),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (!task.thumbnailUrl.isNullOrBlank()) {
                                AsyncImage(
                                    model = task.thumbnailUrl,
                                    contentDescription = task.currentTitle,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .size(width = 48.dp, height = 34.dp)
                                        .clip(RoundedCornerShape(6.dp))
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                            }
                            Text(
                                task.currentTitle.ifBlank { "Active Download" },
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold,
                                color = colors.textPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Surface(
                                color = if (isPaused) colors.statusWarningContainer else colors.accentSecondaryContainer,
                                shape = RoundedCornerShape(6.dp)
                            ) {
                                Text(
                                    if (isPaused) "PAUSED" else "DOWNLOADING",
                                    color = if (isPaused) colors.statusWarning else colors.accentSecondaryLight,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(10.dp))

                        val progressFraction = (task.progressPercent / 100f).coerceIn(0f, 1f)
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(6.dp)
                                .clip(RoundedCornerShape(3.dp))
                                .background(colors.borderSubtle)
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxHeight()
                                    .fillMaxWidth(progressFraction)
                                    .background(
                                        brush = if (isPaused) {
                                            Brush.horizontalGradient(listOf(colors.statusWarning, colors.statusWarning))
                                        } else {
                                            Brush.horizontalGradient(listOf(colors.accentPrimary, colors.accentSecondary))
                                        }
                                    )
                            )
                        }

                        Spacer(modifier = Modifier.height(8.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            val itemProgress = if (task.totalItems > 1) "Item ${task.completedItems} of ${task.totalItems} • " else ""
                            Text(
                                "$itemProgress${task.progressPercent.toInt().coerceIn(0, 100)}% • ${task.speedFormatted}",
                                fontSize = 11.sp,
                                color = colors.textSecondary
                            )
                            Text(
                                if (task.etaFormatted.isNotBlank()) "ETA: ${task.etaFormatted}" else "",
                                fontSize = 11.sp,
                                color = colors.accentSecondaryLight
                            )
                        }

                        Spacer(modifier = Modifier.height(12.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            if (isPaused) {
                                Button(
                                    onClick = onResumeDownload,
                                    colors = ButtonDefaults.buttonColors(containerColor = colors.accentPrimary),
                                    shape = RoundedCornerShape(8.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(38.dp)
                                ) {
                                    Icon(Icons.Default.PlayArrow, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Resume", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Color.White)
                                }
                            } else {
                                OutlinedButton(
                                    onClick = onPauseDownload,
                                    colors = ButtonDefaults.outlinedButtonColors(contentColor = colors.textPrimary),
                                    border = BorderStroke(1.dp, colors.borderSubtle),
                                    shape = RoundedCornerShape(8.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(38.dp)
                                ) {
                                    Icon(Icons.Default.Pause, contentDescription = null, tint = colors.textPrimary, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Pause", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = colors.textPrimary)
                                }
                            }

                            OutlinedButton(
                                onClick = onCancelDownload,
                                colors = ButtonDefaults.outlinedButtonColors(contentColor = colors.statusError),
                                border = BorderStroke(1.dp, colors.statusError.copy(alpha = 0.5f)),
                                shape = RoundedCornerShape(8.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(38.dp)
                            ) {
                                Icon(Icons.Default.Close, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Cancel", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
                Spacer(modifier = Modifier.height(14.dp))
            }

            if (queuedTasks.isNotEmpty()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            "Queue (${queuedTasks.size})",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = colors.textSecondary
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Surface(
                            color = colors.accentContainer,
                            shape = RoundedCornerShape(4.dp)
                        ) {
                            Text(
                                "AUTO-FIFO",
                                fontSize = 9.sp,
                                fontWeight = FontWeight.Bold,
                                color = colors.accentLight,
                                modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp)
                            )
                        }
                    }
                    TextButton(onClick = onClearQueue) {
                        Text("Clear Queue", fontSize = 11.sp, color = colors.statusError.copy(alpha = 0.85f))
                    }
                }

                Spacer(modifier = Modifier.height(6.dp))

                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    queuedTasks.forEachIndexed { index, queuedItem ->
                        Card(
                            shape = RoundedCornerShape(10.dp),
                            colors = CardDefaults.cardColors(containerColor = colors.surfaceCard),
                            border = BorderStroke(1.dp, colors.borderSubtle),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Surface(
                                        color = colors.surfaceInput,
                                        shape = RoundedCornerShape(6.dp),
                                        border = BorderStroke(1.dp, colors.borderSubtle)
                                    ) {
                                        Text(
                                            "#${index + 1}",
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = colors.accentLight,
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp)
                                        )
                                    }
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            queuedItem.title.ifBlank { queuedItem.url },
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = colors.textPrimary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Spacer(modifier = Modifier.height(2.dp))
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Text(
                                                if (queuedItem.isAudio) audioQualityDisplayLabel(queuedItem.quality) else queuedItem.quality,
                                                fontSize = 11.sp,
                                                color = colors.textSecondary
                                            )
                                            if (queuedItem.isPlaylist) {
                                                Spacer(modifier = Modifier.width(6.dp))
                                                Text(
                                                    "• Playlist",
                                                    fontSize = 11.sp,
                                                    color = colors.accentLight
                                                )
                                            }
                                        }
                                    }
                                }
                                IconButton(
                                    onClick = { onRemoveQueued(queuedItem.id) },
                                    modifier = Modifier.size(32.dp)
                                ) {
                                    Icon(
                                        Icons.Default.Close,
                                        contentDescription = "Remove from Queue",
                                        tint = colors.textSecondary,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                        }
                    }
                }
                Spacer(modifier = Modifier.height(14.dp))
            }

            var searchQuery by remember { mutableStateOf("") }
            var activeFilter by remember { mutableStateOf("all") }
            val filteredHistory = remember(downloadHistory, searchQuery, activeFilter) {
                val q = searchQuery.trim().lowercase()
                downloadHistory.filter { item ->
                    val matchesType = when (activeFilter) {
                        "audio" -> item.isAudioMedia
                        "video" -> !item.isAudioMedia
                        else -> true
                    }
                    val matchesQuery = q.isEmpty() || item.currentTitle.lowercase().contains(q)
                    matchesType && matchesQuery
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    "Recent Downloads (${filteredHistory.size})",
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = colors.textSecondary
                )
                if (downloadHistory.isNotEmpty()) {
                    TextButton(onClick = onClearHistory) {
                        Text("Clear All", fontSize = 11.sp, color = colors.accentLight)
                    }
                }
            }

            if (downloadHistory.isNotEmpty()) {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text("Search downloads...", fontSize = 12.sp, color = colors.textSecondary) },
                    singleLine = true,
                    leadingIcon = {
                        Icon(Icons.Default.Search, contentDescription = null, tint = colors.textSecondary, modifier = Modifier.size(18.dp))
                    },
                    shape = RoundedCornerShape(10.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = colors.accentPrimary,
                        unfocusedBorderColor = colors.borderSubtle,
                        focusedTextColor = colors.textPrimary,
                        unfocusedTextColor = colors.textPrimary
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 4.dp)
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf("all" to "All", "video" to "Video", "audio" to "Audio").forEach { (key, label) ->
                        FilterChip(
                            selected = activeFilter == key,
                            onClick = { activeFilter = key },
                            label = { Text(label, fontSize = 11.sp) }
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            if (activeDownload == null && queuedTasks.isEmpty() && filteredHistory.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 28.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(
                            Icons.Default.DownloadDone,
                            contentDescription = null,
                            tint = colors.textSecondary.copy(alpha = 0.4f),
                            modifier = Modifier.size(44.dp)
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            if (downloadHistory.isEmpty()) "No active or recent downloads" else "No downloads match your filter",
                            color = colors.textSecondary,
                            fontSize = 13.sp
                        )
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 440.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(filteredHistory, key = { it.taskId }) { historyItem ->
                        val isCompleted = historyItem.status == TaskStatus.COMPLETED
                        val isAudio = historyItem.isAudioMedia

                        Card(
                            shape = RoundedCornerShape(10.dp),
                            colors = CardDefaults.cardColors(containerColor = colors.surfaceCard),
                            border = BorderStroke(1.dp, colors.borderSubtle),
                            modifier = Modifier
                                .fillMaxWidth()
                                .then(
                                    if (isCompleted) Modifier.clickable { onOpenMedia(historyItem) } else Modifier
                                )
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = when {
                                        !isCompleted -> colors.statusErrorContainer
                                        isAudio -> colors.accentSecondaryContainer
                                        else -> colors.accentContainer
                                    },
                                    modifier = Modifier.size(width = 48.dp, height = 36.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        if (!historyItem.thumbnailUrl.isNullOrBlank()) {
                                            AsyncImage(
                                                model = historyItem.thumbnailUrl,
                                                contentDescription = historyItem.currentTitle,
                                                contentScale = ContentScale.Crop,
                                                modifier = Modifier
                                                    .fillMaxSize()
                                                    .clip(RoundedCornerShape(8.dp))
                                            )
                                        } else {
                                            Icon(
                                                imageVector = when {
                                                    !isCompleted -> Icons.Default.Warning
                                                    isAudio -> Icons.Default.Audiotrack
                                                    else -> Icons.Default.PlayArrow
                                                },
                                                contentDescription = if (isAudio) "Audio" else "Video",
                                                tint = when {
                                                    !isCompleted -> colors.statusError
                                                    isAudio -> colors.accentSecondaryLight
                                                    else -> colors.accentLight
                                                },
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                    }
                                }

                                Spacer(modifier = Modifier.width(10.dp))

                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        historyItem.currentTitle.ifBlank { "Media Item" },
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = colors.textPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Spacer(modifier = Modifier.height(2.dp))
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        if (isCompleted) {
                                            Surface(
                                                shape = RoundedCornerShape(4.dp),
                                                color = if (isAudio) colors.accentSecondaryContainer else colors.accentContainer
                                            ) {
                                                Text(
                                                    if (isAudio) "AUDIO" else "VIDEO",
                                                    fontSize = 9.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    color = if (isAudio) colors.accentSecondaryLight else colors.accentLight,
                                                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp)
                                                )
                                            }
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text(
                                                if (isAudio) "Music/Droply • Play" else "Movies/Droply • Open",
                                                fontSize = 11.sp,
                                                color = colors.textSecondary,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        } else {
                                            Text(
                                                historyItem.errorMessage ?: "Failed",
                                                fontSize = 11.sp,
                                                color = colors.statusError,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                }

                                Spacer(modifier = Modifier.width(6.dp))

                                if (isCompleted) {
                                    Button(
                                        onClick = { onOpenMedia(historyItem) },
                                        colors = ButtonDefaults.buttonColors(containerColor = colors.accentPrimary),
                                        shape = RoundedCornerShape(8.dp),
                                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                                        modifier = Modifier.height(30.dp)
                                    ) {
                                        Icon(
                                            imageVector = if (isAudio) Icons.Default.PlayArrow else Icons.AutoMirrored.Filled.OpenInNew,
                                            contentDescription = null,
                                            tint = Color.White,
                                            modifier = Modifier.size(13.dp)
                                        )
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text(
                                            if (isAudio) "Play" else "Open",
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = Color.White
                                        )
                                    }
                                    Spacer(modifier = Modifier.width(2.dp))
                                }

                                IconButton(
                                    onClick = { onRemoveHistoryItem(historyItem.taskId) },
                                    modifier = Modifier.size(32.dp)
                                ) {
                                    Icon(
                                        Icons.Default.Delete,
                                        contentDescription = "Delete",
                                        tint = colors.textSecondary.copy(alpha = 0.55f),
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(24.dp))
        }
    }
}
