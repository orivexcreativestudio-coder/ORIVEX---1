package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Upload
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.ExportUiState
import com.example.core.HardwareDetector
import com.example.core.HardwareReport
import com.example.data.AspectRatioOption
import com.example.data.AudioTrackType
import com.example.data.ExportHistoryItem
import com.example.data.ExportQuality
import com.example.data.VideoProject
import com.example.data.formatDurationShort
import java.io.File
import com.example.ui.components.Mp4PreviewPlayer
import com.example.ui.components.StatusCallout
import com.example.ui.components.StudioBadge
import com.example.ui.components.StudioSectionHeader
import com.example.ui.theme.CinemaAmber
import com.example.ui.theme.CinemaCyan
import com.example.ui.theme.CinemaCyanContainer
import com.example.ui.theme.OnCinemaCyan
import com.example.ui.theme.StudioEmerald
import com.example.ui.theme.StudioEmeraldContainer
import com.example.ui.theme.StudioObsidian
import com.example.ui.theme.StudioOutline
import com.example.ui.theme.StudioRose
import com.example.ui.theme.StudioSurface
import com.example.ui.theme.StudioSurfaceHigh

@Composable
fun ExportScreen(
    activeProject: VideoProject?,
    exportState: ExportUiState,
    exportHistory: List<ExportHistoryItem>,
    hardware: HardwareReport,
    onStartExport: (AspectRatioOption, ExportQuality, Boolean, Boolean) -> Unit,
    onCancelExport: () -> Unit,
    onSaveToGallery: (String, String) -> Unit,
    onShare: (String, String?) -> Unit,
    onDeleteExport: (ExportHistoryItem) -> Unit,
    onSynthesizeAllVoices: () -> Unit
) {
    var selectedAspect by remember(activeProject?.id) {
        mutableStateOf(activeProject?.aspectRatio ?: AspectRatioOption.PORTRAIT_9_16)
    }
    var selectedQuality by remember {
        mutableStateOf(if (hardware.supports1080p) ExportQuality.P720 else ExportQuality.P480)
    }
    var burnSubtitles by remember { mutableStateOf(true) }
    var includeAudio by remember { mutableStateOf(true) }
    var selectedPreviewPath by remember(exportState.lastResult?.file?.absolutePath, activeProject?.lastExportPath) {
        mutableStateOf(exportState.lastResult?.file?.absolutePath ?: activeProject?.lastExportPath)
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(StudioObsidian),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            StudioSectionHeader(
                title = "Export Center",
                subtitle = "Real on-device H.264 / AAC MP4 rendering — zero watermarks, zero fees"
            )
        }

        item {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = StudioSurface,
                border = BorderStroke(1.dp, StudioOutline)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    if (activeProject == null) {
                        Text(
                            "No project selected yet. Create or open a project in Studio or Library before exporting.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(activeProject.title, style = MaterialTheme.typography.titleMedium, color = Color.White)
                                Text(
                                    "${activeProject.scenes.size} scenes · ${formatDurationShort(activeProject.totalDurationSec)} · ${activeProject.audioClips.size} audio clips",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            StudioBadge("MP4", color = StudioEmerald, containerColor = StudioEmeraldContainer)
                        }

                        // Pre-export audio & voice readiness check
                        val totalDialogues = activeProject.scenes.sumOf { it.dialogues.size }
                        val existingDlgIds = activeProject.audioClips.mapNotNull { it.sourceDialogueId }.toSet()
                        val readyVoices = activeProject.scenes.sumOf { sc ->
                            sc.dialogues.count { d ->
                                d.id in existingDlgIds || (d.audioPath != null && File(d.audioPath).exists())
                            }
                        }
                        val missingVoices = (totalDialogues - readyVoices).coerceAtLeast(0)
                        val musicReady = activeProject.audioClips.any {
                            it.trackType == AudioTrackType.MUSIC && it.filePath != null && File(it.filePath).exists()
                        }
                        val sfxCount = activeProject.audioClips.count {
                            it.trackType == AudioTrackType.SFX && it.filePath != null && File(it.filePath).exists()
                        }
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = StudioSurfaceHigh,
                            border = BorderStroke(1.dp, StudioOutline)
                        ) {
                            Column(
                                modifier = Modifier.padding(10.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Row(
                                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    StudioBadge(
                                        text = if (totalDialogues == 0) "No Dialogue" else "Voices: $readyVoices/$totalDialogues",
                                        color = if (missingVoices == 0) StudioEmerald else CinemaAmber,
                                        containerColor = if (missingVoices == 0) StudioEmeraldContainer else StudioSurface
                                    )
                                    StudioBadge(
                                        text = if (musicReady) "Music Ready" else "No Music Track",
                                        color = if (musicReady) StudioEmerald else MaterialTheme.colorScheme.onSurfaceVariant,
                                        containerColor = if (musicReady) StudioEmeraldContainer else StudioSurface
                                    )
                                    StudioBadge(
                                        text = "SFX: $sfxCount",
                                        color = CinemaCyan,
                                        containerColor = StudioSurface
                                    )
                                }
                                if (missingVoices > 0 && includeAudio) {
                                    OutlinedButton(
                                        onClick = onSynthesizeAllVoices,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(48.dp)
                                            .testTag("export_autosync_voices_button")
                                    ) {
                                        Icon(Icons.Default.GraphicEq, contentDescription = null, tint = CinemaAmber, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text("Auto-sync $missingVoices Missing Voice${if (missingVoices == 1) "" else "s"}", color = CinemaAmber)
                                    }
                                }
                            }
                        }

                        Text("Aspect Ratio", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            AspectRatioOption.entries.forEach { ratio ->
                                FilterChip(
                                    selected = selectedAspect == ratio,
                                    onClick = { selectedAspect = ratio },
                                    label = { Text("${ratio.label} (${ratio.platformHint.substringBefore(" ·")})") },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = CinemaCyanContainer,
                                        selectedLabelColor = CinemaCyan
                                    )
                                )
                            }
                        }

                        Text("Export Quality", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            ExportQuality.entries.forEach { q ->
                                val disabled4k = q == ExportQuality.P4K && !hardware.supports4k
                                FilterChip(
                                    selected = selectedQuality == q,
                                    enabled = !disabled4k,
                                    onClick = { selectedQuality = q },
                                    label = { Text(if (disabled4k) "${q.label} (HW N/A)" else q.label) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = CinemaCyanContainer,
                                        selectedLabelColor = CinemaCyan
                                    )
                                )
                            }
                        }
                        Text(
                            text = "Device encoder: ${hardware.encoderName} · Recommended: ${hardware.recommendedMode}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text("Burn-in Subtitles & Text Overlays", style = MaterialTheme.typography.bodyMedium)
                            Switch(checked = burnSubtitles, onCheckedChange = { burnSubtitles = it })
                        }
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text("Mix Audio Tracks (Auto-Ducking)", style = MaterialTheme.typography.bodyMedium)
                            Switch(checked = includeAudio, onCheckedChange = { includeAudio = it })
                        }

                        if (exportState.isExporting) {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                LinearProgressIndicator(
                                    progress = { exportState.progress.fraction },
                                    color = CinemaCyan,
                                    trackColor = StudioSurfaceHigh,
                                    modifier = Modifier.fillMaxWidth().height(8.dp)
                                )
                                Text(
                                    "${(exportState.progress.fraction * 100).toInt()}% · ${exportState.progress.stageLabel}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = CinemaCyan
                                )
                                OutlinedButton(onClick = onCancelExport, modifier = Modifier.fillMaxWidth().height(48.dp)) {
                                    Text("Cancel Render", color = StudioRose)
                                }
                            }
                        } else {
                            Button(
                                onClick = { onStartExport(selectedAspect, selectedQuality, burnSubtitles, includeAudio) },
                                shape = RoundedCornerShape(14.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = CinemaCyan, contentColor = OnCinemaCyan),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(50.dp)
                                    .testTag("start_export_button")
                            ) {
                                Icon(Icons.Default.Upload, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Text("Render & Export MP4", fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }
        }

        if (exportState.error != null) {
            item { StatusCallout(exportState.error, isError = true) }
        }

        val last = exportState.lastResult
        if (last != null) {
            item {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = StudioEmeraldContainer.copy(alpha = 0.65f),
                    border = BorderStroke(1.dp, StudioEmerald.copy(alpha = 0.45f))
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Default.CheckCircle, contentDescription = null, tint = StudioEmerald)
                            Text("Render Complete!", style = MaterialTheme.typography.titleMedium, color = StudioEmerald)
                        }
                        Text(
                            "${last.width}×${last.height} · ${formatDurationShort(last.durationSec)} · ${HardwareDetector.formatBytes(last.sizeBytes)} · Audio: ${if (last.hasAudioTrack) "AAC Mixed" else "Video Only"}",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color.White
                        )
                        Mp4PreviewPlayer(
                            filePath = last.file.absolutePath,
                            title = "Preview Latest Export",
                            aspectRatio = selectedAspect.ratio
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            Button(
                                onClick = { onSaveToGallery(last.file.absolutePath, activeProject?.title ?: "OrivexCreative_Studio") },
                                colors = ButtonDefaults.buttonColors(containerColor = StudioEmerald, contentColor = StudioObsidian),
                                modifier = Modifier.weight(1f).height(48.dp)
                            ) {
                                Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Save to Gallery")
                            }
                            OutlinedButton(
                                onClick = { onShare(last.file.absolutePath, null) },
                                modifier = Modifier.weight(1f).height(48.dp)
                            ) {
                                Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Share")
                            }
                        }
                        Text(
                            "Downloads MP4 directly to Movies/OrivexCreative Studio in your device Gallery.",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text("Quick Share Workflows", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf(
                                "TikTok" to "com.zhiliaoapp.musically",
                                "Instagram" to "com.instagram.android",
                                "YouTube" to "com.google.android.youtube",
                                "WhatsApp" to "com.whatsapp"
                            ).forEach { (label, pkg) ->
                                FilterChip(
                                    selected = false,
                                    onClick = { onShare(last.file.absolutePath, pkg) },
                                    label = { Text(label) }
                                )
                            }
                        }
                    }
                }
            }
        }

        val historyPreview = selectedPreviewPath
        if (historyPreview != null && historyPreview != last?.file?.absolutePath) {
            val matching = exportHistory.firstOrNull { it.filePath == historyPreview }
            item {
                Mp4PreviewPlayer(
                    filePath = historyPreview,
                    title = "Preview · ${matching?.projectTitle ?: activeProject?.title ?: "Saved MP4"}",
                    aspectRatio = AspectRatioOption.fromId(matching?.aspectRatio ?: selectedAspect.id).ratio
                )
            }
        }

        item {
            StudioSectionHeader(title = "Export History", subtitle = "${exportHistory.size} rendered MP4 files saved locally · Tap a row to preview")
        }

        items(exportHistory, key = { it.id }) { item ->
            val isSelected = selectedPreviewPath == item.filePath
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = if (isSelected) CinemaCyanContainer.copy(alpha = 0.35f) else StudioSurface,
                border = BorderStroke(1.dp, if (isSelected) CinemaCyan else StudioOutline),
                modifier = Modifier.clickable { selectedPreviewPath = item.filePath }
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(Icons.Default.Movie, contentDescription = null, tint = CinemaAmber, modifier = Modifier.size(28.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(item.projectTitle, style = MaterialTheme.typography.titleSmall, color = Color.White)
                        Text(
                            "${item.quality} · ${item.aspectRatio} · ${formatDurationShort(item.durationSec)} · ${HardwareDetector.formatBytes(item.sizeBytes)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(onClick = { onSaveToGallery(item.filePath, item.projectTitle) }) {
                        Icon(Icons.Default.Download, contentDescription = "Save to gallery", tint = StudioEmerald, modifier = Modifier.size(18.dp))
                    }
                    IconButton(onClick = { onShare(item.filePath, null) }) {
                        Icon(Icons.Default.Share, contentDescription = "Share video", tint = CinemaCyan, modifier = Modifier.size(18.dp))
                    }
                    IconButton(onClick = { onDeleteExport(item) }) {
                        Icon(Icons.Default.Delete, contentDescription = "Delete export", tint = StudioRose, modifier = Modifier.size(18.dp))
                    }
                }
            }
        }
        item { Spacer(Modifier.height(16.dp)) }
    }
}
