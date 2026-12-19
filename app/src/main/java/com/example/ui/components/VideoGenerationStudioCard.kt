package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Dns
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.PlayCircle
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.StopCircle
import androidx.compose.material.icons.filled.Upload
import androidx.compose.material.icons.filled.VideoSettings
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import com.example.ProviderHealthState
import com.example.VideoPipelineState
import com.example.core.HardwareDetector
import com.example.core.HardwareReport
import com.example.data.AspectRatioOption
import com.example.data.AudioTrackType
import com.example.data.ExportQuality
import com.example.data.SceneGenerationStatus
import com.example.data.VideoGenerationMode
import com.example.data.VideoProject
import com.example.media.providers.VideoProviderInfo
import com.example.ui.theme.AiViolet
import com.example.ui.theme.AiVioletContainer
import com.example.ui.theme.CinemaAmber
import com.example.ui.theme.CinemaCyan
import com.example.ui.theme.CinemaCyanContainer
import com.example.ui.theme.OnCinemaCyan
import com.example.ui.theme.StudioEmerald
import com.example.ui.theme.StudioEmeraldContainer
import com.example.ui.theme.StudioOutline
import com.example.ui.theme.StudioRose
import com.example.ui.theme.StudioSurface
import com.example.ui.theme.StudioSurfaceHigh
import java.io.File

/**
 * Prominent next-stage panel after storyboard creation:
 * lets creators choose a modular video generation adapter (Local Motion offline OR Self-Hosted Open-Source GPU),
 * pick Text-to-Video or Image-to-Video mode, run a single end-to-end "Generate & Render Video" build,
 * and watch the resulting continuous MP4 right inside the app.
 */
@Composable
fun VideoGenerationStudioCard(
    project: VideoProject,
    providers: List<VideoProviderInfo>,
    selectedProviderId: String,
    selectedMode: VideoGenerationMode,
    serverUrl: String,
    hardware: HardwareReport,
    pipelineState: VideoPipelineState,
    providerHealth: ProviderHealthState,
    onSelectProvider: (String) -> Unit,
    onSelectMode: (VideoGenerationMode) -> Unit,
    onServerUrlChange: (String) -> Unit,
    onTestServer: (String, String) -> Unit,
    onGenerateFullVideo: (String, VideoGenerationMode, AspectRatioOption, ExportQuality) -> Unit,
    onCancelPipeline: () -> Unit,
    onDismissPipelineState: () -> Unit,
    onOpenEditor: () -> Unit,
    onOpenExport: () -> Unit,
    onSaveToGallery: (String, String) -> Unit,
    onShare: (String, String?) -> Unit
) {
    val activeProvider = providers.firstOrNull { it.id == selectedProviderId } ?: providers.first()
    var urlDraft by remember(serverUrl) { mutableStateOf(serverUrl) }
    var renderQuality by remember {
        mutableStateOf(if (hardware.supports1080p) ExportQuality.P720 else ExportQuality.P480)
    }
    var renderAspect by remember(project.id, project.aspectRatio) {
        mutableStateOf(project.aspectRatio)
    }
    LaunchedEffect(project.aspectRatio) { renderAspect = project.aspectRatio }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Surface(
            shape = RoundedCornerShape(18.dp),
            color = StudioSurface,
            border = BorderStroke(1.dp, StudioEmerald.copy(alpha = 0.45f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Generate & Render Video",
                            style = MaterialTheme.typography.titleMedium,
                            color = Color.White
                        )
                        Text(
                            text = "Combines scenes, synced voices, music & subtitles into one playable MP4",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    StudioBadge("FREE · MP4", color = StudioEmerald, containerColor = StudioEmeraldContainer)
                }

                // Compact readiness summary (scenes, voices, music/SFX, I2V references)
                val readyScenes = project.scenes.count {
                    it.generationStatus == SceneGenerationStatus.READY_VIDEO ||
                        it.generationStatus == SceneGenerationStatus.READY_MOTION
                }
                val totalDialogues = project.scenes.sumOf { it.dialogues.size }
                val existingDlgIds = project.audioClips.mapNotNull { it.sourceDialogueId }.toSet()
                val syncedVoices = project.scenes.sumOf { sc ->
                    sc.dialogues.count { d ->
                        d.id in existingDlgIds || (d.audioPath != null && File(d.audioPath).exists())
                    }
                }
                val hasMusicTrack = project.audioClips.any {
                    it.trackType == AudioTrackType.MUSIC && it.filePath != null && File(it.filePath).exists()
                }
                val sfxCount = project.audioClips.count {
                    it.trackType == AudioTrackType.SFX && it.filePath != null && File(it.filePath).exists()
                }
                val refImageCount = project.scenes.count {
                    it.referenceImagePath != null || (it.mediaPath != null && !it.mediaIsVideo)
                }
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    StudioBadge(
                        text = "Scenes: $readyScenes/${project.scenes.size}",
                        color = if (readyScenes == project.scenes.size && readyScenes > 0) StudioEmerald else CinemaCyan,
                        containerColor = if (readyScenes == project.scenes.size && readyScenes > 0) StudioEmeraldContainer else CinemaCyanContainer
                    )
                    if (totalDialogues > 0) {
                        StudioBadge(
                            text = "Voices: $syncedVoices/$totalDialogues",
                            color = if (syncedVoices >= totalDialogues) StudioEmerald else CinemaAmber,
                            containerColor = if (syncedVoices >= totalDialogues) StudioEmeraldContainer else StudioSurfaceHigh
                        )
                    }
                    StudioBadge(
                        text = if (hasMusicTrack) "Music Ready" else "Auto Music",
                        color = if (hasMusicTrack) StudioEmerald else CinemaCyan,
                        containerColor = if (hasMusicTrack) StudioEmeraldContainer else StudioSurfaceHigh
                    )
                    if (sfxCount > 0) {
                        StudioBadge(
                            text = "SFX: $sfxCount",
                            color = AiViolet,
                            containerColor = AiVioletContainer
                        )
                    }
                    if (selectedMode == VideoGenerationMode.IMAGE_TO_VIDEO) {
                        StudioBadge(
                            text = "Refs: $refImageCount/${project.scenes.size}",
                            color = if (refImageCount > 0) CinemaAmber else StudioRose,
                            containerColor = StudioSurfaceHigh
                        )
                    }
                }

                // Modular provider adapter selector
                Text("Video Engine Adapter", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    providers.forEach { info ->
                        FilterChip(
                            selected = info.id == activeProvider.id,
                            onClick = { onSelectProvider(info.id) },
                            label = { Text(info.shortLabel, maxLines = 1) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = CinemaCyanContainer,
                                selectedLabelColor = CinemaCyan
                            ),
                            modifier = Modifier.testTag("provider_chip_${info.id}")
                        )
                    }
                }

                // Mode selector (Text-to-Video / Image-to-Video)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (activeProvider.supportsTextToVideo) {
                        FilterChip(
                            selected = selectedMode == VideoGenerationMode.TEXT_TO_VIDEO,
                            onClick = { onSelectMode(VideoGenerationMode.TEXT_TO_VIDEO) },
                            label = { Text("Text-to-Video") },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = AiVioletContainer,
                                selectedLabelColor = AiViolet
                            )
                        )
                    }
                    if (activeProvider.supportsImageToVideo) {
                        FilterChip(
                            selected = selectedMode == VideoGenerationMode.IMAGE_TO_VIDEO,
                            onClick = { onSelectMode(VideoGenerationMode.IMAGE_TO_VIDEO) },
                            label = { Text("Image-to-Video") },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = AiVioletContainer,
                                selectedLabelColor = AiViolet
                            )
                        )
                    }
                }

                // Honest provider hardware & limitation summary
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = StudioSurfaceHigh,
                    border = BorderStroke(1.dp, StudioOutline)
                ) {
                    Column(
                        modifier = Modifier.padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(activeProvider.licenseNote, style = MaterialTheme.typography.labelMedium, color = StudioEmerald)
                        Text(activeProvider.honestLimitation, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text("Hardware: ${activeProvider.hardwareRequirement}", style = MaterialTheme.typography.labelSmall, color = CinemaAmber)
                    }
                }

                // Optional self-hosted open-source server URL & live health probe
                if (activeProvider.requiresServer) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = urlDraft,
                            onValueChange = {
                                urlDraft = it
                                onServerUrlChange(it)
                            },
                            label = { Text("Self-Hosted Server URL (Wan 2.1 / LTX / ComfyUI)") },
                            placeholder = { Text("https://your-gpu-server.example or http://127.0.0.1:8000") },
                            singleLine = true,
                            leadingIcon = { Icon(Icons.Default.Dns, contentDescription = null, tint = CinemaCyan) },
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = CinemaCyan,
                                unfocusedBorderColor = StudioOutline,
                                focusedContainerColor = StudioSurfaceHigh,
                                unfocusedContainerColor = StudioSurfaceHigh
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("self_hosted_url_input")
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedButton(
                                onClick = { onTestServer(activeProvider.id, urlDraft) },
                                enabled = !providerHealth.isChecking,
                                modifier = Modifier
                                    .height(48.dp)
                                    .testTag("test_server_button")
                            ) {
                                if (providerHealth.isChecking && providerHealth.providerId == activeProvider.id) {
                                    CircularProgressIndicator(strokeWidth = 2.dp, modifier = Modifier.size(16.dp), color = CinemaCyan)
                                    Spacer(Modifier.width(6.dp))
                                    Text("Checking...")
                                } else {
                                    Text("Test Server")
                                }
                            }
                            val avail = providerHealth.availability.takeIf { providerHealth.providerId == activeProvider.id }
                            if (avail != null) {
                                StudioBadge(
                                    text = avail.statusLabel,
                                    color = if (avail.isAvailable) StudioEmerald else StudioRose,
                                    containerColor = if (avail.isAvailable) StudioEmeraldContainer else StudioSurfaceHigh
                                )
                            }
                        }
                        val avail = providerHealth.availability.takeIf { providerHealth.providerId == activeProvider.id }
                        if (avail != null) {
                            Text(
                                text = avail.detail,
                                style = MaterialTheme.typography.bodySmall,
                                color = if (avail.isAvailable) StudioEmerald else StudioRose
                            )
                        }
                    }
                }

                // Output aspect ratio & quality quick chips
                Text("Output Format", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    AspectRatioOption.entries.forEach { ratio ->
                        FilterChip(
                            selected = renderAspect == ratio,
                            onClick = { renderAspect = ratio },
                            label = { Text(ratio.label) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = AiVioletContainer,
                                selectedLabelColor = AiViolet
                            ),
                            modifier = Modifier.testTag("render_aspect_${ratio.id}")
                        )
                    }
                }

                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf(ExportQuality.P480, ExportQuality.P720, ExportQuality.P1080).forEach { q ->
                        val disabled = q == ExportQuality.P1080 && !hardware.supports1080p
                        FilterChip(
                            selected = renderQuality == q,
                            enabled = !disabled,
                            onClick = { renderQuality = q },
                            label = { Text(if (disabled) "${q.label} (N/A)" else q.label) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = CinemaCyanContainer,
                                selectedLabelColor = CinemaCyan
                            ),
                            modifier = Modifier.testTag("render_quality_${q.id}")
                        )
                    }
                }

                // Running progress OR primary Generate Video CTA
                if (pipelineState.isRunning) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        LinearProgressIndicator(
                            progress = { pipelineState.overallProgress.coerceIn(0f, 1f) },
                            color = StudioEmerald,
                            trackColor = StudioSurfaceHigh,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(8.dp)
                        )
                        Text(
                            text = "${(pipelineState.overallProgress * 100).toInt()}% · ${pipelineState.stageLabel}",
                            style = MaterialTheme.typography.bodySmall,
                            color = CinemaCyan
                        )
                        OutlinedButton(
                            onClick = onCancelPipeline,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("cancel_video_generation_button")
                        ) {
                            Icon(Icons.Default.StopCircle, contentDescription = null, tint = StudioRose, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Cancel Generation", color = StudioRose)
                        }
                    }
                } else {
                    Button(
                        onClick = {
                            onGenerateFullVideo(activeProvider.id, selectedMode, renderAspect, renderQuality)
                        },
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = StudioEmerald,
                            contentColor = OnCinemaCyan
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp)
                            .testTag("generate_full_video_button")
                    ) {
                        Icon(Icons.Default.PlayCircle, contentDescription = null, modifier = Modifier.size(20.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Generate & Render Video (MP4)", fontWeight = FontWeight.Bold)
                    }
                }

                if (pipelineState.error != null) {
                    StatusCallout(pipelineState.error, isError = true, onDismiss = onDismissPipelineState)
                }
                if (pipelineState.lastSummary != null && !pipelineState.isRunning) {
                    StatusCallout(pipelineState.lastSummary, isError = false, onDismiss = onDismissPipelineState)
                }
            }
        }

        // Inline Real Playable MP4 Preview right after rendering (or when project already has a rendered MP4)
        val previewPath = pipelineState.renderedResult?.file?.absolutePath
            ?: project.lastExportPath?.takeIf { File(it).exists() }
        if (previewPath != null && !pipelineState.isRunning) {
            val fileBytes = remember(previewPath) { File(previewPath).length() }
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Mp4PreviewPlayer(
                    filePath = previewPath,
                    title = "Playable Video · ${project.title} (${HardwareDetector.formatBytes(fileBytes)})",
                    aspectRatio = project.aspectRatio.ratio
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = { onSaveToGallery(previewPath, project.title) },
                        colors = ButtonDefaults.buttonColors(containerColor = StudioEmerald, contentColor = OnCinemaCyan),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("inline_save_gallery_button")
                    ) {
                        Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Save Gallery")
                    }
                    OutlinedButton(
                        onClick = { onShare(previewPath, null) },
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("inline_share_video_button")
                    ) {
                        Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Share MP4")
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = onOpenEditor,
                        modifier = Modifier.weight(1f).height(48.dp)
                    ) {
                        Icon(Icons.Default.VideoSettings, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Edit Timeline")
                    }
                    Button(
                        onClick = onOpenExport,
                        colors = ButtonDefaults.buttonColors(containerColor = CinemaCyan, contentColor = OnCinemaCyan),
                        modifier = Modifier.weight(1f).height(48.dp)
                    ) {
                        Icon(Icons.Default.Upload, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Export Center")
                    }
                }
            }
        }
    }
}
