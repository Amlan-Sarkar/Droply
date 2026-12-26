package com.droply.app.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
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
    onEmbedMetadataToggle: (Boolean) -> Unit,
    onDownloadSubtitlesToggle: (Boolean) -> Unit,
    onSubtitleLangsChange: (String) -> Unit,
    onPickCookiesFile: () -> Unit,
    onClearCookies: () -> Unit,
    onUpdateEngineCore: () -> Unit
) {
    val colors = DroplyTheme.colors
    var subLangDraft by remember(settings.subtitleLangs) { mutableStateOf(settings.subtitleLangs) }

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

            // Subtitles Toggle + Languages
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Embed Subtitles", fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = colors.textPrimary)
                        Text("Embed matching captions into downloaded videos.", fontSize = 11.sp, color = colors.textSecondary)
                    }
                    Switch(
                        checked = settings.downloadSubtitles,
                        onCheckedChange = onDownloadSubtitlesToggle
                    )
                }

                if (settings.downloadSubtitles) {
                    OutlinedTextField(
                        value = subLangDraft,
                        onValueChange = {
                            subLangDraft = it
                            onSubtitleLangsChange(it)
                        },
                        label = { Text("Subtitle languages (comma-separated)", fontSize = 12.sp) },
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
