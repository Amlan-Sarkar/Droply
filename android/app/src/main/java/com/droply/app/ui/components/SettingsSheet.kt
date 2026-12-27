package com.droply.app.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.droply.app.data.DownloadLocationMode
import com.droply.app.data.DroplySettings
import com.droply.app.data.DroplyThemeMode
import com.droply.app.ui.theme.DroplyTheme

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsSheet(
    settings: DroplySettings,
    onDismiss: () -> Unit,
    onThemeSelect: (DroplyThemeMode) -> Unit,
    onEngineChannelSelect: (String) -> Unit,
    onDownloadLocationModeSelect: (DownloadLocationMode) -> Unit,
    onPickCustomFolder: () -> Unit,
    onEmbedMetadataToggle: (Boolean) -> Unit,
    onSponsorblockToggle: (Boolean) -> Unit,
    onDownloadSubtitlesToggle: (Boolean) -> Unit,
    onSubtitleLangsChange: (String) -> Unit,
    onPickCookiesFile: () -> Unit,
    onClearCookies: () -> Unit,
    onUpdateEngineCore: () -> Unit
) {
    val colors = DroplyTheme.colors

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = colors.surfaceDark,
        contentColor = colors.textPrimary
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.Tune, contentDescription = null, tint = colors.accentPrimary)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        "Droply Settings",
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                        color = colors.textPrimary
                    )
                }
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Default.Close, contentDescription = "Close", tint = colors.textSecondary)
                }
            }

            // Theme Picker
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Appearance Theme", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = colors.textSecondary)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    DroplyThemeMode.entries.forEach { mode ->
                        val selected = settings.themeMode == mode
                        FilterChip(
                            selected = selected,
                            onClick = { onThemeSelect(mode) },
                            label = { Text(mode.displayName, fontSize = 11.sp, maxLines = 1) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = colors.accentPrimary,
                                selectedLabelColor = Color.White,
                                containerColor = colors.surfaceCard,
                                labelColor = colors.textPrimary
                            ),
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            HorizontalDivider(color = colors.borderSubtle)

            // Engine Update Channel
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Engine Channel", fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = colors.textPrimary)
                        Text("Switch between Stable and Nightly extractor updates.", fontSize = 11.sp, color = colors.textSecondary)
                    }
                    TextButton(onClick = onUpdateEngineCore) {
                        Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(15.dp), tint = colors.accentLight)
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Sync Now", fontSize = 12.sp, color = colors.accentLight)
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("stable" to "Stable", "nightly" to "Nightly (Fastest Fixes)").forEach { (chan, label) ->
                        val selected = settings.engineChannel == chan
                        FilterChip(
                            selected = selected,
                            onClick = { onEngineChannelSelect(chan) },
                            label = { Text(label, fontSize = 12.sp) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = colors.accentPrimary,
                                selectedLabelColor = Color.White,
                                containerColor = colors.surfaceCard,
                                labelColor = colors.textPrimary
                            )
                        )
                    }
                }
            }

            HorizontalDivider(color = colors.borderSubtle)

            // Download Location
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Download Location", fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = colors.textPrimary)
                Text("Choose where saved videos and audio files are stored.", fontSize = 11.sp, color = colors.textSecondary)

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(
                        DownloadLocationMode.MEDIA_LIBRARY to "Media Library",
                        DownloadLocationMode.DOWNLOADS to "Downloads",
                        DownloadLocationMode.CUSTOM to "Custom"
                    ).forEach { (mode, label) ->
                        val selected = settings.downloadLocationMode == mode
                        FilterChip(
                            selected = selected,
                            onClick = {
                                if (mode == DownloadLocationMode.CUSTOM && settings.customTreeUri.isNullOrBlank()) {
                                    onPickCustomFolder()
                                } else {
                                    onDownloadLocationModeSelect(mode)
                                }
                            },
                            label = { Text(label, fontSize = 12.sp) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = colors.accentPrimary,
                                selectedLabelColor = Color.White,
                                containerColor = colors.surfaceCard,
                                labelColor = colors.textPrimary
                            )
                        )
                    }
                }

                Card(
                    shape = RoundedCornerShape(10.dp),
                    colors = CardDefaults.cardColors(containerColor = colors.surfaceCard),
                    border = BorderStroke(1.dp, colors.borderSubtle)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.FolderOpen,
                            contentDescription = null,
                            tint = colors.accentLight,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = settings.activeDestinationSummary(),
                            fontSize = 12.sp,
                            color = colors.textPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        TextButton(
                            onClick = onPickCustomFolder,
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                        ) {
                            Text(
                                text = if (settings.customTreeUri.isNullOrBlank()) "Browse..." else "Change...",
                                fontSize = 12.sp,
                                color = colors.accentLight
                            )
                        }
                    }
                }
            }

            HorizontalDivider(color = colors.borderSubtle)

            // Embed Metadata & Cover Art
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Embed Metadata & Cover Art", fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = colors.textPrimary)
                    Text("Write title, artist tags, and thumbnail into saved files.", fontSize = 11.sp, color = colors.textSecondary)
                }
                Switch(
                    checked = settings.embedMetadata,
                    onCheckedChange = onEmbedMetadataToggle
                )
            }

            // Skip Sponsor Segments (SponsorBlock)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Skip Sponsor Segments", fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = colors.textPrimary)
                    Text("Remove SponsorBlock sponsor reads on YouTube videos.", fontSize = 11.sp, color = colors.textSecondary)
                }
                Switch(
                    checked = settings.sponsorblockRemove,
                    onCheckedChange = onSponsorblockToggle
                )
            }

            // Subtitles Toggle + Multi-Select Languages
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Embed Subtitles", fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = colors.textPrimary)
                        Text("Pick subtitle languages to embed into downloaded videos.", fontSize = 11.sp, color = colors.textSecondary)
                    }
                    Switch(
                        checked = settings.downloadSubtitles,
                        onCheckedChange = onDownloadSubtitlesToggle
                    )
                }

                if (settings.downloadSubtitles) {
                    val presets = listOf(
                        "en" to "English",
                        "en-US" to "English US",
                        "hi" to "Hindi",
                        "es" to "Spanish",
                        "fr" to "French",
                        "de" to "German",
                        "ja" to "Japanese",
                        "ko" to "Korean",
                        "zh-Hans" to "Chinese",
                        "pt" to "Portuguese",
                        "ar" to "Arabic",
                        "ru" to "Russian",
                        "all" to "All"
                    )
                    val presetCodes = remember { presets.map { it.first }.toSet() }
                    val selectedCodes = remember(settings.subtitleLangs) {
                        settings.subtitleLangs.split(',').map { it.trim() }.filter { it.isNotEmpty() }.toSet()
                    }
                    var customLangInput by remember(settings.subtitleLangs) {
                        mutableStateOf(
                            settings.subtitleLangs.split(',').map { it.trim() }
                                .filter { it.isNotEmpty() && !presetCodes.contains(it) }
                                .joinToString(", ")
                        )
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        presets.forEach { (code, label) ->
                            val isSelected = selectedCodes.contains(code)
                            FilterChip(
                                selected = isSelected,
                                onClick = {
                                    val nextCodes = when {
                                        code == "all" && isSelected -> setOf("en")
                                        code == "all" -> setOf("all")
                                        else -> {
                                            val base = (selectedCodes - "all").toMutableSet()
                                            if (isSelected) base.remove(code) else base.add(code)
                                            base
                                        }
                                    }
                                    val extras = customLangInput.split(',').map { it.trim() }.filter { it.isNotEmpty() }
                                    val merged = (nextCodes + extras).distinct()
                                    val resultStr = if (merged.isEmpty()) "en" else merged.joinToString(",")
                                    onSubtitleLangsChange(resultStr)
                                },
                                label = { Text("$label ($code)", fontSize = 11.sp) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = colors.accentPrimary,
                                    selectedLabelColor = Color.White,
                                    containerColor = colors.surfaceCard,
                                    labelColor = colors.textPrimary
                                )
                            )
                        }
                    }

                    OutlinedTextField(
                        value = customLangInput,
                        onValueChange = { raw ->
                            customLangInput = raw
                            val keptPresets = selectedCodes.filter { presetCodes.contains(it) }
                            val extras = raw.split(',').map { it.trim() }.filter { it.isNotEmpty() }
                            val merged = (keptPresets + extras).distinct()
                            val resultStr = if (merged.isEmpty()) "en" else merged.joinToString(",")
                            onSubtitleLangsChange(resultStr)
                        },
                        label = { Text("Extra ISO codes (optional, comma-separated)", fontSize = 11.sp) },
                        singleLine = true,
                        shape = RoundedCornerShape(10.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = colors.accentPrimary,
                            unfocusedBorderColor = colors.borderSubtle,
                            focusedTextColor = colors.textPrimary,
                            unfocusedTextColor = colors.textPrimary
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }

            HorizontalDivider(color = colors.borderSubtle)

            // Auth / SAF cookies.txt
            Card(
                shape = RoundedCornerShape(12.dp),
                colors = CardDefaults.cardColors(containerColor = colors.surfaceCard),
                border = BorderStroke(1.dp, colors.borderSubtle),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            Icons.Default.Lock,
                            contentDescription = null,
                            tint = if (settings.cookiesReady) colors.statusSuccess else colors.accentLight,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            if (settings.cookiesReady) "cookies.txt Active" else "Account Auth (Optional cookies.txt)",
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = colors.textPrimary
                        )
                    }
                    Text(
                        "Import a Netscape-format cookies.txt file to unlock age-restricted, private, or bot-gated videos on device.",
                        fontSize = 11.5.sp,
                        color = colors.textSecondary
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = onPickCookiesFile,
                            colors = ButtonDefaults.buttonColors(containerColor = colors.accentPrimary),
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Default.UploadFile, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(if (settings.cookiesReady) "Replace cookies.txt" else "Import cookies.txt", fontSize = 12.sp, color = Color.White)
                        }
                        if (settings.cookiesReady) {
                            OutlinedButton(
                                onClick = onClearCookies,
                                border = BorderStroke(1.dp, colors.statusError.copy(alpha = 0.5f)),
                                colors = ButtonDefaults.outlinedButtonColors(contentColor = colors.statusError),
                                shape = RoundedCornerShape(8.dp)
                            ) {
                                Icon(Icons.Default.Delete, contentDescription = "Clear cookies", modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Clear", fontSize = 12.sp)
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(20.dp))
        }
    }
}
