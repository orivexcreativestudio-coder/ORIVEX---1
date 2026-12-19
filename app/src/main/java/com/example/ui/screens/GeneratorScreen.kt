package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.AttachFile
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.MovieCreation
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.VideoSettings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.AiTaskState
import com.example.ProviderHealthState
import com.example.VideoPipelineState
import com.example.ai.ImagePromptDirection
import com.example.core.HardwareReport
import com.example.data.AspectRatioOption
import com.example.data.ExportQuality
import com.example.data.SceneClip
import com.example.data.SceneGenerationStatus
import com.example.data.SupportedLanguage
import com.example.data.VideoGenerationMode
import com.example.data.VideoProject
import com.example.data.VisualStyle
import com.example.data.formatTimecode
import com.example.media.providers.VideoProviderInfo
import com.example.ui.components.StatusCallout
import com.example.ui.components.StudioBadge
import com.example.ui.components.StudioSectionHeader
import com.example.ui.components.TimecodePill
import com.example.ui.components.VideoGenerationStudioCard
import com.example.ui.theme.AiViolet
import com.example.ui.theme.AiVioletContainer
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

private val DURATION_OPTIONS = listOf(15, 30, 60, 180, 300, 600)

@Composable
fun GeneratorScreen(
    initialTab: Int,
    draftPrompt: String,
    activeProject: VideoProject?,
    aiState: AiTaskState,
    imagePromptResult: ImagePromptDirection?,
    videoProviders: List<VideoProviderInfo>,
    selectedProviderId: String,
    selectedGenerationMode: VideoGenerationMode,
    selfHostedServerUrl: String,
    hardware: HardwareReport,
    pipelineState: VideoPipelineState,
    providerHealth: ProviderHealthState,
    onDraftPromptChange: (String) -> Unit,
    onGenerateStoryboard: (String, Int, AspectRatioOption, VisualStyle, SupportedLanguage) -> Unit,
    onRegenerateScene: (Int, String) -> Unit,
    onEditScene: (Int, String, String, String, Float) -> Unit,
    onMoveScene: (Int, Int) -> Unit,
    onAttachMediaToScene: (Int, android.net.Uri, Boolean) -> Unit,
    onSynthesizeAllVoices: () -> Unit,
    onSelectVideoProvider: (String) -> Unit,
    onSelectGenerationMode: (VideoGenerationMode) -> Unit,
    onServerUrlChange: (String) -> Unit,
    onTestServer: (String, String) -> Unit,
    onGenerateFullVideo: (String, VideoGenerationMode, AspectRatioOption, ExportQuality) -> Unit,
    onGenerateSingleSceneClip: (Int, String, VideoGenerationMode) -> Unit,
    onCancelPipeline: () -> Unit,
    onDismissPipelineState: () -> Unit,
    onGenerateImageDirection: (String, VisualStyle, AspectRatioOption) -> Unit,
    onOpenEditor: () -> Unit,
    onOpenExport: () -> Unit,
    onSaveToGallery: (String, String) -> Unit,
    onShare: (String, String?) -> Unit,
    onClearAiState: () -> Unit,
    onPostToast: (String) -> Unit
) {
    var selectedTab by remember { mutableIntStateOf(initialTab) }
    LaunchedEffect(initialTab) { selectedTab = initialTab }

    var selectedDuration by remember { mutableIntStateOf(60) }
    var selectedAspect by remember { mutableStateOf(AspectRatioOption.PORTRAIT_9_16) }
    var selectedStyle by remember { mutableStateOf(VisualStyle.REALISTIC) }
    var selectedLanguage by remember { mutableStateOf(SupportedLanguage.NIGERIAN_ENGLISH) }

    var framePrompt by remember { mutableStateOf("") }
    var regenTargetIndex by remember { mutableStateOf<Int?>(null) }
    var regenInstruction by remember { mutableStateOf("") }
    var editTargetIndex by remember { mutableStateOf<Int?>(null) }
    var attachSceneTarget by remember { mutableIntStateOf(0) }

    val clipboard = LocalClipboardManager.current

    val mediaPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            onAttachMediaToScene(attachSceneTarget, uri, false)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(StudioObsidian)
    ) {
        TabRow(
            selectedTabIndex = selectedTab,
            containerColor = StudioSurface,
            contentColor = CinemaCyan
        ) {
            Tab(
                selected = selectedTab == 0,
                onClick = { selectedTab = 0 },
                text = { Text("AI Video Planner", maxLines = 1) },
                icon = { Icon(Icons.Default.MovieCreation, contentDescription = null, modifier = Modifier.size(18.dp)) }
            )
            Tab(
                selected = selectedTab == 1,
                onClick = { selectedTab = 1 },
                text = { Text("Keyframe Studio", maxLines = 1) },
                icon = { Icon(Icons.Default.Image, contentDescription = null, modifier = Modifier.size(18.dp)) }
            )
        }

        if (selectedTab == 0) {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                item {
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = StudioSurface,
                        border = BorderStroke(1.dp, StudioOutline)
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Text(
                                text = "Text-to-Video Storyboard Generator",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "Breaks your script into consistent characters, camera angles, timestamped actions, dialogue, and offline WAV music/SFX cues.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )

                            OutlinedTextField(
                                value = draftPrompt,
                                onValueChange = onDraftPromptChange,
                                label = { Text("Video Description") },
                                minLines = 3,
                                maxLines = 6,
                                shape = RoundedCornerShape(14.dp),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedBorderColor = CinemaCyan,
                                    unfocusedBorderColor = StudioOutline,
                                    focusedContainerColor = StudioSurfaceHigh,
                                    unfocusedContainerColor = StudioSurfaceHigh
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("generator_prompt_input")
                            )

                            Text("Duration", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Row(
                                modifier = Modifier.horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                DURATION_OPTIONS.forEach { sec ->
                                    val label = if (sec >= 60) "${sec / 60} min" else "${sec}s"
                                    FilterChip(
                                        selected = selectedDuration == sec,
                                        onClick = { selectedDuration = sec },
                                        label = { Text(label) },
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = CinemaCyanContainer,
                                            selectedLabelColor = CinemaCyan
                                        )
                                    )
                                }
                            }

                            Text("Aspect Ratio", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                AspectRatioOption.entries.forEach { ratio ->
                                    FilterChip(
                                        selected = selectedAspect == ratio,
                                        onClick = { selectedAspect = ratio },
                                        label = { Text(ratio.label) },
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = CinemaCyanContainer,
                                            selectedLabelColor = CinemaCyan
                                        )
                                    )
                                }
                            }

                            Text("Visual Style", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Row(
                                modifier = Modifier.horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                VisualStyle.entries.forEach { style ->
                                    FilterChip(
                                        selected = selectedStyle == style,
                                        onClick = { selectedStyle = style },
                                        label = { Text(style.label) },
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = AiVioletContainer,
                                            selectedLabelColor = AiViolet
                                        )
                                    )
                                }
                            }

                            Text("Language & Voice Accent", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Row(
                                modifier = Modifier.horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                SupportedLanguage.entries.forEach { lang ->
                                    FilterChip(
                                        selected = selectedLanguage == lang,
                                        onClick = { selectedLanguage = lang },
                                        label = { Text(lang.label) },
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = CinemaCyanContainer,
                                            selectedLabelColor = CinemaCyan
                                        )
                                    )
                                }
                            }

                            Button(
                                onClick = {
                                    onGenerateStoryboard(
                                        draftPrompt,
                                        selectedDuration,
                                        selectedAspect,
                                        selectedStyle,
                                        selectedLanguage
                                    )
                                },
                                enabled = aiState !is AiTaskState.Working,
                                shape = RoundedCornerShape(14.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = CinemaCyan,
                                    contentColor = OnCinemaCyan
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(50.dp)
                                    .testTag("generate_storyboard_button")
                            ) {
                                if (aiState is AiTaskState.Working) {
                                    CircularProgressIndicator(
                                        color = OnCinemaCyan,
                                        strokeWidth = 2.dp,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(Modifier.width(10.dp))
                                    Text(aiState.status, maxLines = 1)
                                } else {
                                    Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(8.dp))
                                    Text("Generate Full Storyboard", fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }

                // AI status banner
                when (aiState) {
                    is AiTaskState.Error -> item {
                        StatusCallout(aiState.message, isError = true, onDismiss = onClearAiState)
                    }
                    is AiTaskState.Success -> item {
                        StatusCallout(aiState.message, isError = false, onDismiss = onClearAiState)
                    }
                    else -> {}
                }

                // Honest transparency note on video pixels vs storyboard animatic
                item {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = StudioSurfaceHigh,
                        border = BorderStroke(1.dp, StudioOutline)
                    ) {
                        Text(
                            text = "Honest engine note: OrivexCreative Studio produces real playable H.264/AAC MP4 videos offline using the Local Motion Renderer (animated parallax environments, consistent characters, synced voices, looping music & subtitles) or your attached gallery clips/photos. For photorealistic AI diffusion pixels, connect an optional free Self-Hosted Open-Source GPU Server (Wan 2.1, LTX-Video, CogVideoX, or SVD) — no paid API keys or subscriptions required.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                }

                // Active Project Storyboard Results
                if (activeProject != null && activeProject.scenes.isNotEmpty()) {
                    item {
                        StudioSectionHeader(
                            title = activeProject.title,
                            subtitle = "${activeProject.scenes.size} scenes · ${activeProject.characters.size} characters · ${activeProject.language.label}",
                            trailing = {
                                Button(
                                    onClick = onOpenEditor,
                                    shape = RoundedCornerShape(12.dp),
                                    colors = ButtonDefaults.buttonColors(containerColor = CinemaAmber)
                                ) {
                                    Icon(Icons.Default.VideoSettings, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Edit")
                                }
                            }
                        )
                    }

                    // Character Consistency Sheet
                    if (activeProject.characters.isNotEmpty()) {
                        item {
                            Text("Locked Character Sheet", style = MaterialTheme.typography.titleSmall, color = AiViolet)
                            Spacer(Modifier.height(6.dp))
                            Row(
                                modifier = Modifier.horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                activeProject.characters.forEach { c ->
                                    Surface(
                                        shape = RoundedCornerShape(14.dp),
                                        color = StudioSurface,
                                        border = BorderStroke(1.dp, AiViolet.copy(alpha = 0.35f)),
                                        modifier = Modifier.width(230.dp)
                                    ) {
                                        Column(
                                            modifier = Modifier.padding(12.dp),
                                            verticalArrangement = Arrangement.spacedBy(4.dp)
                                        ) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                                            ) {
                                                Icon(Icons.Default.Person, contentDescription = null, tint = AiViolet, modifier = Modifier.size(16.dp))
                                                Text(c.name, style = MaterialTheme.typography.titleSmall, color = Color.White)
                                            }
                                            Text("${c.role} · ${c.ageGroup}", style = MaterialTheme.typography.labelMedium, color = CinemaCyan)
                                            Text("Outfit: ${c.clothing}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                            Text("Look: ${c.appearance} · ${c.hairstyle}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                            Text("Voice: ${c.voiceStyle}", style = MaterialTheme.typography.bodySmall, color = CinemaAmber)
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Next Stage: Clear "Generate & Render Video" panel + Inline MP4 Video Player
                    item {
                        VideoGenerationStudioCard(
                            project = activeProject,
                            providers = videoProviders,
                            selectedProviderId = selectedProviderId,
                            selectedMode = selectedGenerationMode,
                            serverUrl = selfHostedServerUrl,
                            hardware = hardware,
                            pipelineState = pipelineState,
                            providerHealth = providerHealth,
                            onSelectProvider = onSelectVideoProvider,
                            onSelectMode = onSelectGenerationMode,
                            onServerUrlChange = onServerUrlChange,
                            onTestServer = onTestServer,
                            onGenerateFullVideo = onGenerateFullVideo,
                            onCancelPipeline = onCancelPipeline,
                            onDismissPipelineState = onDismissPipelineState,
                            onOpenEditor = onOpenEditor,
                            onOpenExport = onOpenExport,
                            onSaveToGallery = onSaveToGallery,
                            onShare = onShare
                        )
                    }

                    // Batch synthesize voices button
                    item {
                        OutlinedButton(
                            onClick = onSynthesizeAllVoices,
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, AiViolet.copy(alpha = 0.5f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("batch_synthesize_voices_button")
                        ) {
                            Icon(Icons.Default.GraphicEq, contentDescription = null, tint = AiViolet, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Generate Character-Matched TTS Audio", color = AiViolet)
                        }
                    }

                    val starts = activeProject.sceneStartTimes()
                    itemsIndexed(activeProject.scenes, key = { _, s -> s.id }) { idx, scene ->
                        SceneStoryboardCard(
                            scene = scene,
                            sceneIndex = idx,
                            totalScenes = activeProject.scenes.size,
                            startSec = starts.getOrElse(idx) { 0f },
                            isPipelineBusy = pipelineState.isRunning,
                            onMoveUp = { onMoveScene(idx, -1) },
                            onMoveDown = { onMoveScene(idx, 1) },
                            onGenerateClip = {
                                onGenerateSingleSceneClip(idx, selectedProviderId, selectedGenerationMode)
                            },
                            onRegenerate = {
                                regenTargetIndex = idx
                                regenInstruction = ""
                            },
                            onEdit = { editTargetIndex = idx },
                            onAttachMedia = {
                                attachSceneTarget = idx
                                mediaPicker.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo)
                                )
                            },
                            onCopyPrompt = {
                                val textToCopy = scene.imagePrompt.ifBlank { scene.visualDescription }
                                clipboard.setText(AnnotatedString(textToCopy))
                                onPostToast("Copied scene prompt for external local generator")
                            }
                        )
                    }
                }
                item { Spacer(Modifier.height(16.dp)) }
            }
        } else {
            // Tab 1: AI Keyframe / Image Prompt Studio
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                item {
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = StudioSurface,
                        border = BorderStroke(1.dp, AiViolet.copy(alpha = 0.35f))
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Text("AI Keyframe Prompt Studio", style = MaterialTheme.typography.titleMedium, color = Color.White)
                            Text(
                                text = "Turns simple shot ideas into production-grade, character-locked prompts ready for free local open-source image models (SDXL / Flux Schnell / ComfyUI). Attach rendered photos directly to any timeline scene.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            OutlinedTextField(
                                value = framePrompt,
                                onValueChange = { framePrompt = it },
                                label = { Text("Describe the frame or character shot") },
                                placeholder = { Text("e.g., Young Nigerian teacher smiling at doorway holding leather satchel, morning sunlight...") },
                                minLines = 3,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("keyframe_prompt_input")
                            )
                            Row(
                                modifier = Modifier.horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                VisualStyle.entries.forEach { style ->
                                    FilterChip(
                                        selected = selectedStyle == style,
                                        onClick = { selectedStyle = style },
                                        label = { Text(style.label) }
                                    )
                                }
                            }
                            Button(
                                onClick = { onGenerateImageDirection(framePrompt, selectedStyle, selectedAspect) },
                                enabled = aiState !is AiTaskState.Working,
                                shape = RoundedCornerShape(14.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = AiViolet),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("build_keyframe_prompt_button")
                            ) {
                                Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Text("Craft Production Prompt", fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }

                if (imagePromptResult != null) {
                    item {
                        Surface(
                            shape = RoundedCornerShape(18.dp),
                            color = StudioSurface,
                            border = BorderStroke(1.dp, CinemaCyan.copy(alpha = 0.4f))
                        ) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(imagePromptResult.title, style = MaterialTheme.typography.titleMedium, color = CinemaCyan)
                                    IconButton(
                                        onClick = {
                                            clipboard.setText(AnnotatedString(imagePromptResult.refinedPrompt))
                                            onPostToast("Prompt copied to clipboard")
                                        }
                                    ) {
                                        Icon(Icons.Default.ContentCopy, contentDescription = "Copy prompt", tint = CinemaCyan)
                                    }
                                }
                                Text(imagePromptResult.refinedPrompt, style = MaterialTheme.typography.bodyMedium, color = Color.White)
                                StudioBadge("Lighting: ${imagePromptResult.lighting}", color = CinemaAmber, containerColor = StudioSurfaceHigh)
                                StudioBadge("Framing: ${imagePromptResult.composition}", color = AiViolet, containerColor = StudioSurfaceHigh)
                                Text(
                                    text = "Negative: ${imagePromptResult.negativePrompt}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }

                item {
                    OutlinedButton(
                        onClick = {
                            attachSceneTarget = 0
                            mediaPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                        },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                    ) {
                        Icon(Icons.Default.AttachFile, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Import Rendered Photo into Active Scene")
                    }
                }
            }
        }
    }

    // Regenerate Single Scene Dialog
    val rIdx = regenTargetIndex
    if (rIdx != null && activeProject != null && rIdx in activeProject.scenes.indices) {
        val scene = activeProject.scenes[rIdx]
        AlertDialog(
            onDismissRequest = { regenTargetIndex = null },
            title = { Text("Regenerate Scene ${scene.sceneNumber}") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "Keep characters identical while updating this scene's action, dialogue, or camera movement.",
                        style = MaterialTheme.typography.bodySmall
                    )
                    OutlinedTextField(
                        value = regenInstruction,
                        onValueChange = { regenInstruction = it },
                        placeholder = { Text("e.g., Make the teacher point to the chalkboard before laughing") },
                        minLines = 2
                    )
                }
            },
            confirmButton = {
                Button(onClick = {
                    onRegenerateScene(rIdx, regenInstruction)
                    regenTargetIndex = null
                }) { Text("Regenerate") }
            },
            dismissButton = {
                TextButton(onClick = { regenTargetIndex = null }) { Text("Cancel") }
            }
        )
    }

    // Edit Scene Details Dialog
    val eIdx = editTargetIndex
    if (eIdx != null && activeProject != null && eIdx in activeProject.scenes.indices) {
        val scene = activeProject.scenes[eIdx]
        var title by remember(eIdx) { mutableStateOf(scene.title) }
        var desc by remember(eIdx) { mutableStateOf(scene.visualDescription) }
        var loc by remember(eIdx) { mutableStateOf(scene.location) }
        var dur by remember(eIdx) { mutableStateOf(scene.durationSec.toInt().toString()) }

        AlertDialog(
            onDismissRequest = { editTargetIndex = null },
            title = { Text("Edit Scene ${scene.sceneNumber}") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Title") })
                    OutlinedTextField(value = loc, onValueChange = { loc = it }, label = { Text("Location") })
                    OutlinedTextField(value = desc, onValueChange = { desc = it }, label = { Text("Visual Description") }, minLines = 2)
                    OutlinedTextField(value = dur, onValueChange = { dur = it.filter { ch -> ch.isDigit() } }, label = { Text("Duration (sec)") })
                }
            },
            confirmButton = {
                Button(onClick = {
                    onEditScene(eIdx, title, desc, loc, dur.toFloatOrNull() ?: scene.durationSec)
                    editTargetIndex = null
                }) { Text("Save Scene") }
            },
            dismissButton = {
                TextButton(onClick = { editTargetIndex = null }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun SceneStoryboardCard(
    scene: SceneClip,
    sceneIndex: Int,
    totalScenes: Int,
    startSec: Float,
    isPipelineBusy: Boolean,
    onMoveUp: () -> Unit,
    onMoveDown: () -> Unit,
    onGenerateClip: () -> Unit,
    onRegenerate: () -> Unit,
    onEdit: () -> Unit,
    onAttachMedia: () -> Unit,
    onCopyPrompt: () -> Unit
) {
    val (statusColor, statusBg) = when (scene.generationStatus) {
        SceneGenerationStatus.READY_VIDEO -> StudioEmerald to StudioEmeraldContainer
        SceneGenerationStatus.READY_MOTION -> CinemaCyan to CinemaCyanContainer
        SceneGenerationStatus.GENERATING -> CinemaAmber to StudioSurfaceHigh
        SceneGenerationStatus.FAILED -> StudioRose to StudioSurfaceHigh
        SceneGenerationStatus.PLANNED -> MaterialTheme.colorScheme.onSurfaceVariant to StudioSurfaceHigh
    }
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = StudioSurface,
        border = BorderStroke(
            1.dp,
            when (scene.generationStatus) {
                SceneGenerationStatus.READY_VIDEO -> StudioEmerald.copy(alpha = 0.5f)
                SceneGenerationStatus.FAILED -> StudioRose.copy(alpha = 0.5f)
                else -> StudioOutline
            }
        ),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        modifier = Modifier
                            .size(30.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(Color(scene.accentColorHex)),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "${scene.sceneNumber}",
                            style = MaterialTheme.typography.titleSmall,
                            color = Color.White,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(scene.title, style = MaterialTheme.typography.titleSmall, color = Color.White)
                        Text(scene.location, style = MaterialTheme.typography.bodySmall, color = CinemaAmber)
                    }
                }
                TimecodePill(text = "${formatTimecode(startSec)} · ${scene.effectiveDurationSec.toInt()}s", highlight = true)
            }

            Text(
                text = scene.visualDescription,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface
            )

            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
                StudioBadge(scene.generationStatus.label, color = statusColor, containerColor = statusBg)
                StudioBadge(scene.cameraMotion.label, color = CinemaCyan, containerColor = CinemaCyanContainer)
                StudioBadge(scene.transition.label, color = AiViolet, containerColor = AiVioletContainer)
                if (scene.mediaPath != null) {
                    StudioBadge(
                        if (scene.mediaIsVideo) "Video Clip" else "Image Ref",
                        color = CinemaAmber,
                        containerColor = StudioSurfaceHigh
                    )
                }
            }

            if (!scene.generationError.isNullOrBlank()) {
                Text(
                    text = "Error: ${scene.generationError}",
                    style = MaterialTheme.typography.bodySmall,
                    color = StudioRose
                )
            }

            if (scene.actions.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("Action Beats", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    scene.actions.forEach { a ->
                        Text(
                            text = "• [${formatTimecode(a.startOffsetSec)}–${formatTimecode(a.endOffsetSec)}] ${a.characterName}: ${a.action} — ${a.detail}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }

            if (scene.dialogues.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("Dialogue & Voice Timing", style = MaterialTheme.typography.labelMedium, color = CinemaAmber)
                    scene.dialogues.forEach { d ->
                        Text(
                            text = "• [${formatTimecode(d.startSec)}] ${d.speaker} (${d.emotion}): \"${d.text}\"",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color.White
                        )
                    }
                }
            }

            // Reorder, Edit, Regenerate & Copy row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row {
                    IconButton(onClick = onMoveUp, enabled = sceneIndex > 0) {
                        Icon(
                            Icons.Default.ArrowUpward,
                            contentDescription = "Move scene earlier",
                            tint = if (sceneIndex > 0) Color.White else StudioOutline,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    IconButton(onClick = onMoveDown, enabled = sceneIndex < totalScenes - 1) {
                        Icon(
                            Icons.Default.ArrowDownward,
                            contentDescription = "Move scene later",
                            tint = if (sceneIndex < totalScenes - 1) Color.White else StudioOutline,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    IconButton(onClick = onEdit) {
                        Icon(Icons.Default.Edit, contentDescription = "Edit scene", tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(18.dp))
                    }
                    IconButton(onClick = onRegenerate) {
                        Icon(Icons.Default.Refresh, contentDescription = "Regenerate scene script", tint = CinemaCyan, modifier = Modifier.size(18.dp))
                    }
                    IconButton(onClick = onCopyPrompt) {
                        Icon(Icons.Default.ContentCopy, contentDescription = "Copy prompt", tint = AiViolet, modifier = Modifier.size(18.dp))
                    }
                }
            }

            // Single-scene Generate Clip & Attach Media actions (48dp touch targets)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = onAttachMedia,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.weight(1f).height(48.dp)
                ) {
                    Icon(Icons.Default.AttachFile, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(if (scene.mediaPath != null) "Replace" else "Attach Ref", style = MaterialTheme.typography.labelMedium, maxLines = 1)
                }
                Button(
                    onClick = onGenerateClip,
                    enabled = !isPipelineBusy,
                    shape = RoundedCornerShape(10.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = CinemaCyanContainer, contentColor = CinemaCyan),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("generate_scene_clip_$sceneIndex")
                ) {
                    Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Generate Clip", style = MaterialTheme.typography.labelMedium, maxLines = 1)
                }
            }
        }
    }
}
