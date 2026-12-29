package com.droply.app.ui.components

import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.droply.app.engine.AppUpdateInfo
import com.droply.app.ui.theme.DroplyTheme

@Composable
fun AppUpdateDialog(
    updateInfo: AppUpdateInfo,
    isDownloadingApk: Boolean = false,
    apkDownloadPercent: Int = 0,
    apkDownloadError: String? = null,
    onDismiss: () -> Unit,
    onInstallApk: (String) -> Unit,
    onOpenDownloadLink: (String) -> Unit,
    onUpdateCoreEngine: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val clipboardManager = LocalClipboardManager.current
    val colors = DroplyTheme.colors
    val targetDownloadUrl = updateInfo.apkDownloadUrl ?: updateInfo.releasePageUrl

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = colors.surfaceDark,
        modifier = modifier,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    if (updateInfo.isUpdateAvailable) Icons.Default.SystemUpdate else Icons.Default.CheckCircle,
                    contentDescription = null,
                    tint = if (updateInfo.isUpdateAvailable) colors.accentPrimary else colors.statusSuccess
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    if (updateInfo.isUpdateAvailable) "Droply Update Available" else "Droply is Up to Date",
                    fontSize = 17.sp,
                    fontWeight = FontWeight.Bold,
                    color = colors.textPrimary
                )
            }
        },
        text = {
            Column {
                Text(
                    "Installed: v${updateInfo.currentVersion} • Latest: v${updateInfo.latestVersion}",
                    fontSize = 12.sp,
                    color = colors.accentLight,
                    fontWeight = FontWeight.SemiBold
                )
                Spacer(modifier = Modifier.height(10.dp))

                if (updateInfo.isUpdateAvailable) {
                    Text(
                        "What's New:",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = colors.textSecondary
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Card(
                        colors = CardDefaults.cardColors(containerColor = colors.surfaceCard),
                        border = BorderStroke(1.dp, colors.borderSubtle),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 140.dp)
                    ) {
                        LazyColumn(modifier = Modifier.padding(10.dp)) {
                            item {
                                Text(updateInfo.releaseNotes, fontSize = 11.sp, color = colors.textPrimary)
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    Card(
                        colors = CardDefaults.cardColors(containerColor = colors.surfaceCard),
                        border = BorderStroke(1.dp, colors.borderSubtle),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("APK Release URL:", fontSize = 10.sp, color = colors.textSecondary, fontWeight = FontWeight.SemiBold)
                                Text(targetDownloadUrl, fontSize = 11.sp, color = colors.accentLight, maxLines = 1)
                            }
                            IconButton(
                                onClick = {
                                    clipboardManager.setText(AnnotatedString(targetDownloadUrl))
                                    Toast.makeText(context, "Release link copied", Toast.LENGTH_SHORT).show()
                                },
                                modifier = Modifier.size(32.dp)
                            ) {
                                Icon(Icons.Default.ContentCopy, contentDescription = "Copy Link", tint = colors.accentPrimary, modifier = Modifier.size(16.dp))
                            }
                        }
                    }
                    if (isDownloadingApk) {
                        Spacer(modifier = Modifier.height(10.dp))
                        LinearProgressIndicator(
                            progress = { (apkDownloadPercent / 100f).coerceIn(0f, 1f) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(6.dp)
                                .clip(RoundedCornerShape(3.dp)),
                            color = colors.accentPrimary,
                            trackColor = colors.borderSubtle
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            "Downloading APK update... $apkDownloadPercent%",
                            fontSize = 11.sp,
                            color = colors.accentLight,
                            fontWeight = FontWeight.Medium
                        )
                    } else if (!apkDownloadError.isNullOrBlank()) {
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            "Download error: $apkDownloadError",
                            fontSize = 11.sp,
                            color = colors.statusError
                        )
                    }
                } else {
                    Text(
                        "You are running the newest release of Droply. You can also sync the embedded yt-dlp engine core for the latest platform fixes.",
                        fontSize = 12.sp,
                        color = colors.textSecondary
                    )
                }
            }
        },
        confirmButton = {
            if (updateInfo.isUpdateAvailable) {
                val apkDirect = updateInfo.apkDownloadUrl
                if (!apkDirect.isNullOrBlank()) {
                    Button(
                        onClick = { onInstallApk(apkDirect) },
                        enabled = !isDownloadingApk,
                        colors = ButtonDefaults.buttonColors(containerColor = colors.accentPrimary)
                    ) {
                        Icon(Icons.Default.Download, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            if (isDownloadingApk) "Downloading $apkDownloadPercent%" else "Install Update",
                            color = Color.White,
                            fontWeight = FontWeight.Bold
                        )
                    }
                } else {
                    Button(
                        onClick = { onOpenDownloadLink(targetDownloadUrl) },
                        colors = ButtonDefaults.buttonColors(containerColor = colors.accentPrimary)
                    ) {
                        Icon(Icons.AutoMirrored.Filled.OpenInNew, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Download APK", color = Color.White, fontWeight = FontWeight.Bold)
                    }
                }
            } else {
                Button(
                    onClick = onUpdateCoreEngine,
                    colors = ButtonDefaults.buttonColors(containerColor = colors.accentPrimary)
                ) {
                    Text("Sync Engine Core", color = Color.White, fontWeight = FontWeight.Bold)
                }
            }
        },
        dismissButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                if (updateInfo.isUpdateAvailable && !updateInfo.apkDownloadUrl.isNullOrBlank()) {
                    TextButton(onClick = { onOpenDownloadLink(targetDownloadUrl) }) {
                        Text("Browser", color = colors.accentLight, fontSize = 12.sp)
                    }
                }
                TextButton(onClick = onDismiss) {
                    Text("Close", color = colors.textSecondary)
                }
            }
        }
    )
}
