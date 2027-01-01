package com.droply.app.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.PlaylistPlay
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Info
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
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
import com.droply.app.data.models.MediaMetadata
import com.droply.app.data.models.estimateFormattedSize
import com.droply.app.ui.theme.DroplyTheme

@Composable
fun MediaPreviewCard(
    meta: MediaMetadata,
    selectedQuality: String,
    selectedPlaylistCount: Int,
    onQualitySelect: (String) -> Unit,
    onDownloadClick: () -> Unit,
    modifier: Modifier = Modifier,
    hasActiveDownload: Boolean = false
) {
    val colors = DroplyTheme.colors
    val effectiveCount = if (meta.isPlaylist && meta.playlistItems.isNotEmpty()) {
        selectedPlaylistCount.coerceAtLeast(1)
    } else if (meta.isPlaylist) {
        10
    } else {
        1
    }

    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = colors.surfaceDark),
        border = BorderStroke(1.dp, colors.borderSubtle),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            if (!meta.thumbnail.isNullOrBlank()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(180.dp)
                        .clip(RoundedCornerShape(12.dp))
                ) {
                    AsyncImage(
                        model = meta.thumbnail,
                        contentDescription = meta.title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                    meta.durationFormatted?.let { dur ->
                        Surface(
                            color = colors.bgDark.copy(alpha = 0.85f),
                            shape = RoundedCornerShape(4.dp),
                            modifier = Modifier
                                .align(Alignment.BottomEnd)
                                .padding(8.dp)
                        ) {
                            Text(
                                dur,
                                fontSize = 11.sp,
                                color = colors.textPrimary,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.height(12.dp))
            }

            Text(
                meta.title,
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold,
                color = colors.textPrimary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                "${meta.channel ?: "Unknown"} • ${meta.platform}",
                fontSize = 13.sp,
                color = colors.accentLight
            )

            Spacer(modifier = Modifier.height(14.dp))
            HorizontalDivider(color = colors.borderSubtle)
            Spacer(modifier = Modifier.height(14.dp))

            Text(
                "Select Download Quality:",
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
                color = colors.textSecondary
            )
            Spacer(modifier = Modifier.height(8.dp))

            LazyRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(horizontal = 2.dp)
            ) {
                items(meta.availableQualities) { quality ->
                    val isSelected = quality.id == selectedQuality
                    val dynamicBadge = estimateFormattedSize(meta.durationSeconds, quality.kbpsEstimate, effectiveCount)
                    FilterChip(
                        selected = isSelected,
                        onClick = { onQualitySelect(quality.id) },
                        label = {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    quality.label,
                                    fontSize = 12.sp,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                                    maxLines = 1
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Surface(
                                    color = if (isSelected) Color.White.copy(alpha = 0.2f) else colors.accentContainer,
                                    shape = RoundedCornerShape(4.dp)
                                ) {
                                    Text(
                                        text = dynamicBadge,
                                        fontSize = 10.sp,
                                        color = if (isSelected) Color.White else colors.accentLight,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp)
                                    )
                                }
                            }
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = colors.accentPrimary,
                            selectedLabelColor = Color.White,
                            containerColor = colors.surfaceCard,
                            labelColor = colors.textPrimary
                        ),
                        border = FilterChipDefaults.filterChipBorder(
                            enabled = true,
                            selected = isSelected,
                            borderColor = colors.borderSubtle,
                            selectedBorderColor = colors.accentPrimary
                        )
                    )
                }
            }

            val currentOption = meta.availableQualities.firstOrNull { it.id == selectedQuality }
            val displaySize = if (currentOption != null) {
                estimateFormattedSize(meta.durationSeconds, currentOption.kbpsEstimate, effectiveCount)
            } else {
                "~45 MB"
            }

            Spacer(modifier = Modifier.height(10.dp))
            Surface(
                color = colors.surfaceCard,
                shape = RoundedCornerShape(8.dp),
                border = BorderStroke(1.dp, colors.borderSubtle),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        Icons.Default.Info,
                        contentDescription = null,
                        tint = colors.accentSecondary,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Estimated Size: ",
                        fontSize = 12.sp,
                        color = colors.textSecondary,
                        fontWeight = FontWeight.Medium
                    )
                    Text(
                        text = displaySize,
                        fontSize = 12.sp,
                        color = colors.accentSecondaryLight,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            if (meta.isPlaylist) {
                Spacer(modifier = Modifier.height(12.dp))
                Surface(
                    color = colors.accentSecondaryContainer,
                    shape = RoundedCornerShape(8.dp),
                    border = BorderStroke(1.dp, colors.accentSecondary.copy(alpha = 0.4f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            Icons.AutoMirrored.Filled.PlaylistPlay,
                            contentDescription = null,
                            tint = colors.accentSecondaryLight,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        val totalCount = meta.playlistItems.size
                        val playlistText = if (totalCount > 0) {
                            "Playlist • $selectedPlaylistCount of $totalCount selected"
                        } else {
                            "Playlist • Full collection ready"
                        }
                        Text(
                            playlistText,
                            color = colors.accentSecondaryLight,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            val isPlaylist = meta.isPlaylist
            val hasItems = meta.playlistItems.isNotEmpty()
            val downloadBtnText = when {
                hasActiveDownload && isPlaylist && hasItems && selectedPlaylistCount == meta.playlistItems.size -> "Queue All ($selectedPlaylistCount Items)"
                hasActiveDownload && isPlaylist && hasItems && selectedPlaylistCount > 0 -> "Queue Selected ($selectedPlaylistCount Items)"
                hasActiveDownload && isPlaylist && hasItems && selectedPlaylistCount == 0 -> "Select at least 1 item"
                hasActiveDownload && isPlaylist -> "Queue Entire Playlist"
                hasActiveDownload -> "Add to Download Queue"
                isPlaylist && hasItems && selectedPlaylistCount == meta.playlistItems.size -> "Download All ($selectedPlaylistCount Items)"
                isPlaylist && hasItems && selectedPlaylistCount > 0 -> "Download Selected ($selectedPlaylistCount Items)"
                isPlaylist && hasItems && selectedPlaylistCount == 0 -> "Select at least 1 item"
                isPlaylist -> "Download Entire Playlist"
                else -> "Download to Device"
            }
            val isDownloadEnabled = !isPlaylist || !hasItems || selectedPlaylistCount > 0

            Button(
                onClick = onDownloadClick,
                enabled = isDownloadEnabled,
                shape = RoundedCornerShape(12.dp),
                contentPadding = PaddingValues(0.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = Color.Transparent,
                    disabledContainerColor = colors.surfaceCard
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            brush = Brush.horizontalGradient(
                                colors = if (isDownloadEnabled) {
                                    listOf(colors.accentPrimary, colors.accentSecondary)
                                } else {
                                    listOf(colors.surfaceCard, colors.surfaceCard)
                                }
                            )
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            if (meta.isPlaylist) Icons.AutoMirrored.Filled.PlaylistPlay else Icons.Default.Download,
                            contentDescription = null,
                            tint = if (isDownloadEnabled) Color.White else colors.textTertiary
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            downloadBtnText,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (isDownloadEnabled) Color.White else colors.textTertiary
                        )
                    }
                }
            }
        }
    }
}
