package com.droply.app.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.droply.app.R
import com.droply.app.ui.theme.DroplyTheme

data class PlatformItem(
    val id: String,
    val name: String,
    val iconResId: Int?,
    val domains: List<String>
)

val SupportedPlatformsList = listOf(
    PlatformItem("youtube", "YouTube", R.drawable.ic_platform_youtube, listOf("youtube.com", "youtu.be")),
    PlatformItem("instagram", "Instagram", R.drawable.ic_platform_instagram, listOf("instagram.com")),
    PlatformItem("tiktok", "TikTok", R.drawable.ic_platform_tiktok, listOf("tiktok.com")),
    PlatformItem("x", "X / Twitter", R.drawable.ic_platform_x, listOf("twitter.com", "x.com")),
    PlatformItem("facebook", "Facebook", R.drawable.ic_platform_facebook, listOf("facebook.com", "fb.watch")),
    PlatformItem("reddit", "Reddit", R.drawable.ic_platform_reddit, listOf("reddit.com")),
    PlatformItem("bilibili", "Bilibili", R.drawable.ic_platform_bilibili, listOf("bilibili.com", "b23.tv")),
    PlatformItem("more", "+1,000 More", null, emptyList())
)

@Composable
fun SupportedPlatformsCard(
    currentUrl: String,
    modifier: Modifier = Modifier,
    onPlatformClick: (PlatformItem) -> Unit = {}
) {
    val colors = DroplyTheme.colors
    val lowerUrl = currentUrl.trim().lowercase()
    val detectedPlatform = SupportedPlatformsList.firstOrNull { item ->
        item.domains.isNotEmpty() && item.domains.any { lowerUrl.contains(it) }
    }

    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = colors.surfaceDark),
        border = BorderStroke(1.dp, colors.borderSubtle),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(18.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(28.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(colors.accentContainer),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.CheckCircle,
                            contentDescription = null,
                            tint = colors.accentLight,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    Column {
                        Text(
                            text = "SUPPORTED SOURCES",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 0.6.sp,
                            color = colors.accentLight
                        )
                        Text(
                            text = "Verified Platforms",
                            fontSize = 15.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = colors.textPrimary
                        )
                    }
                }

                AnimatedVisibility(
                    visible = detectedPlatform != null,
                    enter = fadeIn(),
                    exit = fadeOut()
                ) {
                    Surface(
                        color = colors.statusSuccessContainer,
                        shape = RoundedCornerShape(6.dp),
                        border = BorderStroke(1.dp, colors.statusSuccess.copy(alpha = 0.5f))
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(6.dp)
                                    .clip(CircleShape)
                                    .background(colors.statusSuccess)
                            )
                            Spacer(modifier = Modifier.width(5.dp))
                            Text(
                                text = "${detectedPlatform?.name} detected",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Medium,
                                color = colors.statusSuccess
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            val rows = SupportedPlatformsList.chunked(4)
            rows.forEachIndexed { rowIndex, rowItems ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    rowItems.forEach { platform ->
                        PlatformChip(
                            platform = platform,
                            isDetected = detectedPlatform?.id == platform.id,
                            modifier = Modifier.weight(1f),
                            onClick = { onPlatformClick(platform) }
                        )
                    }
                }
                if (rowIndex < rows.size - 1) {
                    Spacer(modifier = Modifier.height(8.dp))
                }
            }

            Spacer(modifier = Modifier.height(18.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(1.dp)
                    .background(colors.borderSubtle)
            )
            Spacer(modifier = Modifier.height(16.dp))

            Text(
                text = "DROPLY ENGINE",
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 0.6.sp,
                color = colors.accentSecondaryLight
            )
            Spacer(modifier = Modifier.height(10.dp))

            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    CapabilityTile(
                        icon = Icons.Default.Bolt,
                        title = "Embedded yt-dlp",
                        subtitle = "Native NDK + FFmpeg",
                        useSecondaryAccent = false,
                        modifier = Modifier.weight(1f)
                    )
                    CapabilityTile(
                        icon = Icons.Default.Audiotrack,
                        title = "4 Audio Codecs",
                        subtitle = "MP3, M4A, OPUS & WAV",
                        useSecondaryAccent = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    CapabilityTile(
                        icon = Icons.Default.Lock,
                        title = "SAF Cookies Auth",
                        subtitle = "Import cookies.txt safely",
                        useSecondaryAccent = false,
                        modifier = Modifier.weight(1f)
                    )
                    CapabilityTile(
                        icon = Icons.Default.Shield,
                        title = "100% On-Device",
                        subtitle = "Private • Zero cloud proxy",
                        useSecondaryAccent = true,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }
}

@Composable
private fun PlatformChip(
    platform: PlatformItem,
    isDetected: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val colors = DroplyTheme.colors
    val bgColor by animateColorAsState(
        targetValue = if (isDetected) colors.accentContainer else colors.surfaceCard,
        animationSpec = tween(durationMillis = 200),
        label = "chipBg"
    )
    val borderColor by animateColorAsState(
        targetValue = if (isDetected) colors.accentPrimary else colors.borderSubtle,
        animationSpec = tween(durationMillis = 200),
        label = "chipBorder"
    )

    Surface(
        modifier = modifier
            .height(68.dp)
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(10.dp),
        color = bgColor,
        border = BorderStroke(if (isDetected) 1.5.dp else 1.dp, borderColor)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(vertical = 8.dp, horizontal = 4.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            if (platform.iconResId != null) {
                Icon(
                    painter = painterResource(id = platform.iconResId),
                    contentDescription = platform.name,
                    tint = Color.Unspecified,
                    modifier = Modifier.size(22.dp)
                )
            } else {
                Box(
                    modifier = Modifier
                        .size(22.dp)
                        .clip(CircleShape)
                        .background(colors.accentSecondary.copy(alpha = 0.2f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Public,
                        contentDescription = platform.name,
                        tint = colors.accentSecondaryLight,
                        modifier = Modifier.size(14.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            Text(
                text = platform.name,
                fontSize = 11.sp,
                fontWeight = if (isDetected) FontWeight.Bold else FontWeight.Medium,
                color = if (isDetected) Color.White else colors.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center
            )
        }
    }
}

@Composable
private fun CapabilityTile(
    icon: ImageVector,
    title: String,
    subtitle: String,
    useSecondaryAccent: Boolean = false,
    modifier: Modifier = Modifier
) {
    val colors = DroplyTheme.colors
    val badgeBg = if (useSecondaryAccent) colors.accentSecondaryContainer else colors.accentContainer
    val iconTint = if (useSecondaryAccent) colors.accentSecondaryLight else colors.accentLight
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(10.dp),
        color = colors.surfaceCard,
        border = BorderStroke(1.dp, colors.borderSubtle)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(28.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .background(badgeBg),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = iconTint,
                    modifier = Modifier.size(16.dp)
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            Column {
                Text(
                    text = title,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = colors.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = subtitle,
                    fontSize = 10.sp,
                    color = colors.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}
