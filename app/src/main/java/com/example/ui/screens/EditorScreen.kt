package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.media.MediaMetadataRetriever
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Redo
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.ArrowForward
import androidx.compose.material.icons.filled.AttachFile
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.ColorLens
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.ContentCut
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MovieCreation
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.RotateRight
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Subtitles
import androidx.compose.material.icons.filled.TextFields
import androidx.compose.material.icons.filled.Upload
import androidx.compose.material.icons.filled.VolumeOff
import androidx.compose.material.icons.filled.VolumeUp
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
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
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
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.AiTaskState
import com.example.data.AspectRatioOption
import com.example.data.AudioClip
import com.example.data.AudioTrackType
import com.example.data.CameraMotion
import com.example.data.FilterPreset
import com.example.data.SceneClip
import com.example.data.TextPosition
import com.example.data.TransitionType
import com.example.data.VideoProject
import com.example.data.defaultSoundPresets
import com.example.data.formatTimecode
import com.example.media.VideoRenderEngine
import com.example.ui.components.StatusCallout
import com.example.ui.components.TimecodePill
import com.example.ui.theme.AiViolet
import com.example.ui.theme.AiVioletContainer
import com.example.ui.theme.CinemaAmber
import com.example.ui.theme.CinemaCyan
import com.example.ui.theme.CinemaCyanContainer
import com.example.ui.theme.OnCinemaCyan
import com.example.ui.theme.StudioEmerald
import com.example.ui.theme.StudioObsidian
import com.example.ui.theme.StudioOutline
import com.example.ui.theme.StudioRose
import com.example.ui.theme.StudioSurface
import com.example.ui.theme.StudioSurfaceHigh
import com.example.ui.theme.TrackDialogue
import com.example.ui.theme.TrackEffect
import com.example.ui.theme.TrackMusic
import com.example.ui.theme.TrackSfx
import com.example.ui.theme.TrackSubtitle
import com.example.ui.theme.TrackVideo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

private val AI_EDIT_CHIPS = listOf(
    "Make it brighter",
    "Remove first 5 seconds",
    "Add upbeat music",
    "Put subtitles on screen",
    "Make it suitable for TikTok",
    "Add fade transition to scene 1",
    "Make character voice louder",
    "Make scene 2 longer"
)

@Composable
fun EditorScreen(
    project: VideoProject?,
    selectedSceneIndex: Int,
    playheadSec: Float,
    isPlaying: Boolean,
    isRecordingVoiceover: Boolean,
    canUndo: Boolean,
    canRedo: Boolean,
    assistantState: AiTaskState,
    onSelectScene: (Int) -> Unit,
    onSeek: (Float) -> Unit,
    onTogglePlay: () -> Unit,
    onUndo: () -> Unit,
    onRedo: () -> Unit,
    onSave: () -> Unit,
    onGoExport: () -> Unit,
    onCreateBlank: () -> Unit,
    onGoGenerate: () -> Unit,
    onSplitScene: () -> Unit,
    onDuplicateScene: () -> Unit,
    onDeleteScene: () -> Unit,
    onMoveScene: (Int) -> Unit,
    onAddBlankScene: () -> Unit,
    onUpdateSelectedScene: ((SceneClip) -> SceneClip) -> Unit,
    onSetAspectRatio: (AspectRatioOption) -> Unit,
    onImportVisual: (Uri) -> Unit,
    onImportAudio: (Uri) -> Unit,
    onAddTextOverlay: (String, Float, Float, TextPosition, Boolean) -> Unit,
    onDeleteTextOverlay: (String) -> Unit,
    onAutoSubtitles: () -> Unit,
    onToggleRecording: () -> Unit,
    onAddSoundPreset: (String) -> Unit,
    onSynthesizeAllVoices: () -> Unit,
    onUpdateAudioClip: (String, (AudioClip) -> AudioClip) -> Unit,
    onDeleteAudioClip: (String) -> Unit,
    onRunAiAssistant: (String) -> Unit,
    onClearAssistantState: () -> Unit,
    onPostToast: (String) -> Unit
) {
    val context = LocalContext.current
    var activeToolTab by remember { mutableIntStateOf(0) } // 0=Edit, 1=Color/FX, 2=Text, 3=Audio, 4=AI
    var showAddTextDialog by remember { mutableStateOf(false) }
    var aiInput by remember { mutableStateOf("") }

    val visualPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri -> if (uri != null) onImportVisual(uri) }

    val audioPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri -> if (uri != null) onImportAudio(uri) }

    val micPermLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) onToggleRecording() else onPostToast("Microphone permission is needed to record voiceovers.")
    }

    if (project == null || project.scenes.isEmpty()) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(StudioObsidian)
                .padding(24.dp),
            contentAlignment = Alignment.Center
        ) {
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = StudioSurface,
                border = BorderStroke(1.dp, StudioOutline)
            ) {
                Column(
                    modifier = Modifier.padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Icon(Icons.Default.MovieCreation, contentDescription = null, tint = CinemaCyan, modifier = Modifier.size(44.dp))
                    Text("No active project open", style = MaterialTheme.typography.titleLarge, color = Color.White)
                    Text(
                        "Plan a multi-scene video with AI or start a blank timeline and import clips from your phone.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Button(onClick = onGoGenerate, colors = ButtonDefaults.buttonColors(containerColor = CinemaCyan, contentColor = OnCinemaCyan)) {
                            Text("AI Generator", fontWeight = FontWeight.Bold)
                        }
                        OutlinedButton(onClick = onCreateBlank) {
                            Text("Blank Timeline")
                        }
                    }
                }
            }
        }
        return
    }

    val safeIndex = selectedSceneIndex.coerceIn(0, project.scenes.lastIndex)
    val selectedScene = project.scenes[safeIndex]
    val starts = remember(project.scenes) { project.sceneStartTimes() }
    val sceneStart = starts.getOrElse(safeIndex) { 0f }
    val localSec = (playheadSec - sceneStart).coerceIn(0f, selectedScene.effectiveDurationSec)
    val localProgress = (localSec / selectedScene.effectiveDurationSec.coerceAtLeast(0.1f)).coerceIn(0f, 1f)

    // Load attached bitmap or video frame cleanly off the main thread
    var loadedMediaBitmap by remember(selectedScene.mediaPath, selectedScene.mediaIsVideo, (localSec * 2).toInt()) {
        mutableStateOf<Bitmap?>(null)
    }
    LaunchedEffect(selectedScene.mediaPath, selectedScene.mediaIsVideo, (localSec * 2).toInt()) {
        val path = selectedScene.mediaPath
        loadedMediaBitmap = if (path.isNullOrBlank()) null else withContext(Dispatchers.IO) {
            runCatching {
                if (selectedScene.mediaIsVideo) {
                    val r = MediaMetadataRetriever()
                    r.setDataSource(path)
                    val targetUs = ((selectedScene.trimStartSec + localSec * selectedScene.speed) * 1_000_000L).toLong()
                    val frame = r.getFrameAtTime(targetUs, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
                    r.release()
                    frame
                } else {
                    val f = File(path)
                    if (f.exists()) BitmapFactory.decodeFile(f.absolutePath) else null
                }
            }.getOrNull()
        }
    }

    // Render live preview frame through the EXACT same Canvas engine used by MP4 export!
    val previewBitmap = remember(
        project.aspectRatio, selectedScene, localSec, loadedMediaBitmap, project.textOverlays
    ) {
        val (pw, ph) = when (project.aspectRatio) {
            AspectRatioOption.PORTRAIT_9_16 -> 360 to 640
            AspectRatioOption.LANDSCAPE_16_9 -> 640 to 360
            AspectRatioOption.SQUARE_1_1 -> 480 to 480
        }
        val bmp = Bitmap.createBitmap(pw, ph, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        VideoRenderEngine.renderSceneFrame(
            canvas = c,
            width = pw,
            height = ph,
            scene = selectedScene,
            mediaBitmap = loadedMediaBitmap,
            localSec = localSec,
            localProgress = localProgress,
            globalSec = playheadSec,
            overlays = project.textOverlays,
            showAnimaticBadge = true,
            characters = project.characters
        )
        bmp
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(StudioObsidian)
    ) {
        // Top Editor Bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(StudioSurface)
                .padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = project.title,
                    style = MaterialTheme.typography.titleSmall,
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${project.scenes.size} scenes · ${project.aspectRatio.id} · Auto-saved",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onUndo, enabled = canUndo, modifier = Modifier.testTag("editor_undo_button")) {
                    Icon(Icons.AutoMirrored.Filled.Undo, contentDescription = "Undo", tint = if (canUndo) Color.White else Color.Gray, modifier = Modifier.size(20.dp))
                }
                IconButton(onClick = onRedo, enabled = canRedo, modifier = Modifier.testTag("editor_redo_button")) {
                    Icon(Icons.AutoMirrored.Filled.Redo, contentDescription = "Redo", tint = if (canRedo) Color.White else Color.Gray, modifier = Modifier.size(20.dp))
                }
                IconButton(onClick = onSave, modifier = Modifier.testTag("editor_save_button")) {
                    Icon(Icons.Default.Save, contentDescription = "Save project", tint = StudioEmerald, modifier = Modifier.size(20.dp))
                }
                Button(
                    onClick = onGoExport,
                    shape = RoundedCornerShape(10.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = CinemaCyan, contentColor = OnCinemaCyan),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                    modifier = Modifier.testTag("editor_export_button")
                ) {
                    Icon(Icons.Default.Upload, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Export", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                }
            }
        }

        // Scrollable body holding preview, transport, multitrack timeline, and inspector tool dock
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = 18.dp)
        ) {
            // Live Preview Viewport
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Color.Black)
                        .padding(vertical = 10.dp),
                    contentAlignment = Alignment.Center
                ) {
                    val previewModifier = when (project.aspectRatio) {
                        AspectRatioOption.PORTRAIT_9_16 -> Modifier
                            .height(210.dp)
                            .aspectRatio(9f / 16f)
                        AspectRatioOption.SQUARE_1_1 -> Modifier
                            .height(200.dp)
                            .aspectRatio(1f)
                        AspectRatioOption.LANDSCAPE_16_9 -> Modifier
                            .fillMaxWidth(0.88f)
                            .aspectRatio(16f / 9f)
                    }
                    Image(
                        bitmap = previewBitmap.asImageBitmap(),
                        contentDescription = "Live video preview frame",
                        contentScale = ContentScale.Crop,
                        modifier = previewModifier
                            .clip(RoundedCornerShape(12.dp))
                            .border(1.dp, StudioOutline, RoundedCornerShape(12.dp))
                    )
                }
            }

            // Playback Transport & Scrubber
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(StudioSurface)
                        .padding(horizontal = 12.dp, vertical = 6.dp)
                ) {
                    Slider(
                        value = playheadSec.coerceIn(0f, project.totalDurationSec.coerceAtLeast(0.1f)),
                        onValueChange = onSeek,
                        valueRange = 0f..project.totalDurationSec.coerceAtLeast(0.1f),
                        colors = SliderDefaults.colors(
                            thumbColor = CinemaCyan,
                            activeTrackColor = CinemaCyan,
                            inactiveTrackColor = StudioOutline
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        TimecodePill(text = "${formatTimecode(playheadSec)} / ${formatTimecode(project.totalDurationSec)}", highlight = true)
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(onClick = { onSelectScene((safeIndex - 1).coerceAtLeast(0)) }) {
                                Icon(Icons.Default.SkipPrevious, contentDescription = "Previous scene", tint = Color.White)
                            }
                            Surface(
                                shape = CircleShape,
                                color = CinemaCyan,
                                modifier = Modifier
                                    .size(44.dp)
                                    .clip(CircleShape)
                                    .clickable(onClick = onTogglePlay)
                                    .testTag("editor_play_button")
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                                        contentDescription = if (isPlaying) "Pause" else "Play preview",
                                        tint = OnCinemaCyan,
                                        modifier = Modifier.size(26.dp)
                                    )
                                }
                            }
                            IconButton(onClick = { onSelectScene((safeIndex + 1).coerceAtMost(project.scenes.lastIndex)) }) {
                                Icon(Icons.Default.SkipNext, contentDescription = "Next scene", tint = Color.White)
                            }
                        }
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = AiVioletContainer,
                            border = BorderStroke(1.dp, AiViolet.copy(alpha = 0.45f)),
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .clickable { activeToolTab = 4 }
                                .padding(horizontal = 8.dp, vertical = 6.dp)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                Icon(Icons.Default.AutoAwesome, contentDescription = null, tint = AiViolet, modifier = Modifier.size(14.dp))
                                Text("AI Edit", style = MaterialTheme.typography.labelMedium, color = AiViolet, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }

            // 5-Track Visual Multitrack Timeline
            item {
                MultitrackTimeline(
                    project = project,
                    selectedSceneIndex = safeIndex,
                    onSelectScene = onSelectScene,
                    onAddScene = onAddBlankScene
                )
            }

            // Inspector Tool Tabs
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(StudioSurface)
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ToolTabPill("Edit", Icons.Default.ContentCut, activeToolTab == 0, CinemaCyan) { activeToolTab = 0 }
                    ToolTabPill("Color/FX", Icons.Default.ColorLens, activeToolTab == 1, TrackEffect) { activeToolTab = 1 }
                    ToolTabPill("Text/Subs", Icons.Default.TextFields, activeToolTab == 2, TrackSubtitle) { activeToolTab = 2 }
                    ToolTabPill("Audio", Icons.Default.GraphicEq, activeToolTab == 3, TrackMusic) { activeToolTab = 3 }
                    ToolTabPill("AI Assist", Icons.Default.AutoAwesome, activeToolTab == 4, AiViolet) { activeToolTab = 4 }
                }
            }

            // Active Inspector Panel
            item {
                Box(modifier = Modifier.padding(14.dp)) {
                    when (activeToolTab) {
                        0 -> EditScenePanel(
                            scene = selectedScene,
                            aspectRatio = project.aspectRatio,
                            onSplit = onSplitScene,
                            onDuplicate = onDuplicateScene,
                            onDelete = onDeleteScene,
                            onMoveLeft = { onMoveScene(-1) },
                            onMoveRight = { onMoveScene(1) },
                            onAttachMedia = {
                                visualPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo))
                            },
                            onUpdateScene = onUpdateSelectedScene,
                            onSetAspect = onSetAspectRatio
                        )
                        1 -> ColorFxPanel(scene = selectedScene, onUpdateScene = onUpdateSelectedScene)
                        2 -> TextSubtitlePanel(
                            overlays = project.textOverlays,
                            onOpenAdd = { showAddTextDialog = true },
                            onAutoSubtitles = onAutoSubtitles,
                            onDeleteOverlay = onDeleteTextOverlay
                        )
                        3 -> AudioTracksPanel(
                            audioClips = project.audioClips,
                            isRecording = isRecordingVoiceover,
                            onToggleRecord = {
                                val granted = ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
                                if (granted) onToggleRecording() else micPermLauncher.launch(Manifest.permission.RECORD_AUDIO)
                            },
                            onImportAudio = { audioPicker.launch(arrayOf("audio/*")) },
                            onAddSoundPreset = onAddSoundPreset,
                            onSynthesizeVoices = onSynthesizeAllVoices,
                            onUpdateClip = onUpdateAudioClip,
                            onDeleteClip = onDeleteAudioClip
                        )
                        4 -> AiAssistantPanel(
                            input = aiInput,
                            onInputChange = { aiInput = it },
                            state = assistantState,
                            onRun = {
                                onRunAiAssistant(aiInput)
                            },
                            onQuickChip = { chip ->
                                aiInput = chip
                                onRunAiAssistant(chip)
                            },
                            onDismissStatus = onClearAssistantState
                        )
                    }
                }
            }
        }
    }

    if (showAddTextDialog) {
        var overlayText by remember { mutableStateOf("") }
        var pos by remember { mutableStateOf(TextPosition.BOTTOM) }
        AlertDialog(
            onDismissRequest = { showAddTextDialog = false },
            title = { Text("Add Text / Subtitle") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = overlayText,
                        onValueChange = { overlayText = it },
                        label = { Text("Text at ${formatTimecode(playheadSec)}") },
                        minLines = 2
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        TextPosition.entries.forEach { p ->
                            FilterChip(
                                selected = pos == p,
                                onClick = { pos = p },
                                label = { Text(p.label) }
                            )
                        }
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    onAddTextOverlay(overlayText, playheadSec, playheadSec + 3f, pos, pos == TextPosition.BOTTOM)
                    showAddTextDialog = false
                }) { Text("Add") }
            },
            dismissButton = {
                TextButton(onClick = { showAddTextDialog = false }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun MultitrackTimeline(
    project: VideoProject,
    selectedSceneIndex: Int,
    onSelectScene: (Int) -> Unit,
    onAddScene: () -> Unit
) {
    val pxPerSec = 26.dp
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(StudioObsidian)
            .padding(vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Row(
            modifier = Modifier
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 12.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                // Video / Scenes Track
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                    TrackLabelBadge("V", TrackVideo)
                    project.scenes.forEachIndexed { idx, scene ->
                        val w = (scene.effectiveDurationSec * pxPerSec.value).coerceIn(72f, 260f).dp
                        val selected = idx == selectedSceneIndex
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = Color(scene.accentColorHex).copy(alpha = if (selected) 0.92f else 0.55f),
                            border = BorderStroke(if (selected) 2.dp else 1.dp, if (selected) CinemaCyan else Color.White.copy(alpha = 0.2f)),
                            modifier = Modifier
                                .width(w)
                                .height(42.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .clickable { onSelectScene(idx) }
                        ) {
                            Column(
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp),
                                verticalArrangement = Arrangement.Center
                            ) {
                                Text(
                                    text = "S${scene.sceneNumber}: ${scene.title}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = Color.White,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "${scene.effectiveDurationSec.toInt()}s · ${scene.cameraMotion.label}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color.White.copy(alpha = 0.8f),
                                    maxLines = 1
                                )
                            }
                        }
                    }
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = StudioSurfaceHigh,
                        border = BorderStroke(1.dp, StudioOutline),
                        modifier = Modifier
                            .size(42.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .clickable(onClick = onAddScene)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(Icons.Default.Add, contentDescription = "Add blank scene", tint = CinemaCyan)
                        }
                    }
                }

                // Dialogue / Voiceover Track
                val voices = project.audioClips.filter { it.trackType == AudioTrackType.DIALOGUE || it.trackType == AudioTrackType.VOICEOVER }
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                    TrackLabelBadge("VO", TrackDialogue)
                    if (voices.isEmpty()) {
                        EmptyTrackSlot("Dialogue / Voiceover track (add TTS or record mic)")
                    } else {
                        voices.forEach { clip ->
                            TrackBlock(clip.title, TrackDialogue, clip.durationSec, clip.muted)
                        }
                    }
                }

                // Music & SFX Track
                val musicSfx = project.audioClips.filter { it.trackType == AudioTrackType.MUSIC || it.trackType == AudioTrackType.SFX }
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                    TrackLabelBadge("FX", TrackMusic)
                    if (musicSfx.isEmpty()) {
                        EmptyTrackSlot("Music & Sound Effects track")
                    } else {
                        musicSfx.forEach { clip ->
                            val c = if (clip.trackType == AudioTrackType.MUSIC) TrackMusic else TrackSfx
                            TrackBlock(clip.title, c, clip.durationSec, clip.muted)
                        }
                    }
                }

                // Text / Subtitles Track
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                    TrackLabelBadge("T", TrackSubtitle)
                    if (project.textOverlays.isEmpty()) {
                        EmptyTrackSlot("Text & Subtitles track")
                    } else {
                        project.textOverlays.forEach { cue ->
                            TrackBlock(cue.text, TrackSubtitle, (cue.endSec - cue.startSec).coerceAtLeast(1.5f), false)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TrackLabelBadge(label: String, color: Color) {
    Box(
        modifier = Modifier
            .size(28.dp)
            .clip(RoundedCornerShape(6.dp))
            .background(color.copy(alpha = 0.22f))
            .border(1.dp, color.copy(alpha = 0.5f), RoundedCornerShape(6.dp)),
        contentAlignment = Alignment.Center
    ) {
        Text(label, style = MaterialTheme.typography.labelSmall, color = color, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun EmptyTrackSlot(text: String) {
    Box(
        modifier = Modifier
            .width(240.dp)
            .height(26.dp)
            .clip(RoundedCornerShape(6.dp))
            .background(StudioSurface)
            .border(1.dp, StudioOutline.copy(alpha = 0.5f), RoundedCornerShape(6.dp))
            .padding(horizontal = 8.dp),
        contentAlignment = Alignment.CenterStart
    ) {
        Text(text, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun TrackBlock(label: String, color: Color, durSec: Float, muted: Boolean) {
    val w = (durSec * 16f).coerceIn(68f, 220f).dp
    Box(
        modifier = Modifier
            .width(w)
            .height(26.dp)
            .clip(RoundedCornerShape(6.dp))
            .background(color.copy(alpha = if (muted) 0.14f else 0.28f))
            .border(1.dp, color.copy(alpha = if (muted) 0.25f else 0.65f), RoundedCornerShape(6.dp))
            .padding(horizontal = 6.dp),
        contentAlignment = Alignment.CenterStart
    ) {
        Text(label, style = MaterialTheme.typography.labelSmall, color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun ToolTabPill(label: String, icon: ImageVector, selected: Boolean, accent: Color, onClick: () -> Unit) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = if (selected) accent.copy(alpha = 0.2f) else StudioSurfaceHigh,
        border = BorderStroke(1.dp, if (selected) accent else StudioOutline),
        modifier = Modifier
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Icon(icon, contentDescription = null, tint = if (selected) accent else Color.White, modifier = Modifier.size(16.dp))
            Text(label, style = MaterialTheme.typography.labelLarge, color = if (selected) accent else Color.White)
        }
    }
}

@Composable
private fun EditScenePanel(
    scene: SceneClip,
    aspectRatio: AspectRatioOption,
    onSplit: () -> Unit,
    onDuplicate: () -> Unit,
    onDelete: () -> Unit,
    onMoveLeft: () -> Unit,
    onMoveRight: () -> Unit,
    onAttachMedia: () -> Unit,
    onUpdateScene: ((SceneClip) -> SceneClip) -> Unit,
    onSetAspect: (AspectRatioOption) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("Scene ${scene.sceneNumber}: ${scene.title}", style = MaterialTheme.typography.titleSmall, color = Color.White)
        Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ActionMiniButton("Split", Icons.Default.ContentCut, onSplit)
            ActionMiniButton("Attach", Icons.Default.AttachFile, onAttachMedia)
            ActionMiniButton("Copy", Icons.Default.ContentCopy, onDuplicate)
            ActionMiniButton("Left", Icons.Default.ArrowBack, onMoveLeft)
            ActionMiniButton("Right", Icons.Default.ArrowForward, onMoveRight)
            ActionMiniButton("Rotate", Icons.Default.RotateRight, onClick = {
                onUpdateScene { it.copy(rotationDeg = (it.rotationDeg + 90) % 360) }
            })
            ActionMiniButton("Delete", Icons.Default.Delete, onDelete, tint = StudioRose)
        }

        Column {
            Text("Duration: ${scene.durationSec.toInt()}s  ·  Trim Start: ${scene.trimStartSec.toInt()}s  ·  Speed: ${scene.speed}x", style = MaterialTheme.typography.labelMedium, color = CinemaCyan)
            Slider(
                value = scene.durationSec,
                onValueChange = { d -> onUpdateScene { it.copy(durationSec = d) } },
                valueRange = 2f..60f
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(0.5f, 1f, 1.5f, 2f).forEach { sp ->
                    FilterChip(
                        selected = scene.speed == sp,
                        onClick = { onUpdateScene { it.copy(speed = sp) } },
                        label = { Text("${sp}x") }
                    )
                }
            }
        }

        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text("Reverse Clip", style = MaterialTheme.typography.bodyMedium)
            Switch(checked = scene.isReversed, onCheckedChange = { rev -> onUpdateScene { it.copy(isReversed = rev) } })
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text("Freeze Frame", style = MaterialTheme.typography.bodyMedium)
            Switch(checked = scene.isFreezeFrame, onCheckedChange = { fr -> onUpdateScene { it.copy(isFreezeFrame = fr) } })
        }

        Text("Camera Motion", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            CameraMotion.entries.forEach { cam ->
                FilterChip(
                    selected = scene.cameraMotion == cam,
                    onClick = { onUpdateScene { it.copy(cameraMotion = cam) } },
                    label = { Text(cam.label) }
                )
            }
        }

        Text("Scene Transition", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            TransitionType.entries.forEach { tr ->
                FilterChip(
                    selected = scene.transition == tr,
                    onClick = { onUpdateScene { it.copy(transition = tr) } },
                    label = { Text(tr.label) }
                )
            }
        }

        Text("Project Canvas Ratio", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            AspectRatioOption.entries.forEach { ar ->
                FilterChip(
                    selected = aspectRatio == ar,
                    onClick = { onSetAspect(ar) },
                    label = { Text(ar.label) }
                )
            }
        }
    }
}

@Composable
private fun ActionMiniButton(label: String, icon: ImageVector, onClick: () -> Unit, tint: Color = Color.White) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = StudioSurface,
        border = BorderStroke(1.dp, StudioOutline),
        modifier = Modifier
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            Icon(icon, contentDescription = label, tint = tint, modifier = Modifier.size(18.dp))
            Text(label, style = MaterialTheme.typography.labelMedium, color = tint)
        }
    }
}

@Composable
private fun ColorFxPanel(scene: SceneClip, onUpdateScene: ((SceneClip) -> SceneClip) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("Filters", style = MaterialTheme.typography.labelLarge, color = TrackEffect)
        Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterPreset.entries.forEach { f ->
                FilterChip(
                    selected = scene.filter == f,
                    onClick = { onUpdateScene { it.copy(filter = f) } },
                    label = { Text(f.label) },
                    colors = FilterChipDefaults.filterChipColors(selectedContainerColor = TrackEffect.copy(alpha = 0.25f))
                )
            }
        }
        Text("Brightness: ${(scene.brightness * 100).toInt()}%", style = MaterialTheme.typography.labelMedium)
        Slider(value = scene.brightness, onValueChange = { b -> onUpdateScene { it.copy(brightness = b) } }, valueRange = -0.5f..0.5f)
        Text("Contrast: ${String.format("%.2f", scene.contrast)}x", style = MaterialTheme.typography.labelMedium)
        Slider(value = scene.contrast, onValueChange = { c -> onUpdateScene { it.copy(contrast = c) } }, valueRange = 0.5f..2.0f)
        Text("Saturation: ${String.format("%.2f", scene.saturation)}x", style = MaterialTheme.typography.labelMedium)
        Slider(value = scene.saturation, onValueChange = { s -> onUpdateScene { it.copy(saturation = s) } }, valueRange = 0f..2.0f)
    }
}

@Composable
private fun TextSubtitlePanel(
    overlays: List<com.example.data.TextOverlayCue>,
    onOpenAdd: () -> Unit,
    onAutoSubtitles: () -> Unit,
    onDeleteOverlay: (String) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Button(onClick = onOpenAdd, colors = ButtonDefaults.buttonColors(containerColor = CinemaAmber), modifier = Modifier.weight(1f).height(46.dp)) {
                Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text("Add Text")
            }
            OutlinedButton(onClick = onAutoSubtitles, modifier = Modifier.weight(1f).height(46.dp)) {
                Icon(Icons.Default.Subtitles, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text("Auto Captions")
            }
        }
        overlays.forEach { cue ->
            Surface(shape = RoundedCornerShape(12.dp), color = StudioSurface, border = BorderStroke(1.dp, StudioOutline)) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(cue.text, style = MaterialTheme.typography.bodyMedium, color = Color.White, maxLines = 2)
                        Text("${formatTimecode(cue.startSec)} – ${formatTimecode(cue.endSec)} · ${cue.position.label}", style = MaterialTheme.typography.labelSmall, color = TrackSubtitle)
                    }
                    IconButton(onClick = { onDeleteOverlay(cue.id) }) {
                        Icon(Icons.Default.Delete, contentDescription = "Delete caption", tint = StudioRose, modifier = Modifier.size(18.dp))
                    }
                }
            }
        }
    }
}

@Composable
private fun AudioTracksPanel(
    audioClips: List<AudioClip>,
    isRecording: Boolean,
    onToggleRecord: () -> Unit,
    onImportAudio: () -> Unit,
    onAddSoundPreset: (String) -> Unit,
    onSynthesizeVoices: () -> Unit,
    onUpdateClip: (String, (AudioClip) -> AudioClip) -> Unit,
    onDeleteClip: (String) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            Button(
                onClick = onToggleRecord,
                colors = ButtonDefaults.buttonColors(containerColor = if (isRecording) StudioRose else CinemaAmber),
                modifier = Modifier.weight(1f).height(48.dp)
            ) {
                Icon(if (isRecording) Icons.Default.Stop else Icons.Default.Mic, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text(if (isRecording) "Stop Rec" else "Record VO")
            }
            OutlinedButton(onClick = onImportAudio, modifier = Modifier.weight(1f).height(48.dp)) {
                Icon(Icons.Default.MusicNote, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("Import Audio")
            }
        }
        OutlinedButton(onClick = onSynthesizeVoices, modifier = Modifier.fillMaxWidth().height(46.dp)) {
            Icon(Icons.Default.GraphicEq, contentDescription = null, tint = AiViolet, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text("Generate TTS Dialogue Voices (Offline)", color = AiViolet)
        }
        Text("Quick Add Offline Music & SFX", style = MaterialTheme.typography.labelLarge, color = TrackMusic)
        Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            defaultSoundPresets().take(8).forEach { preset ->
                FilterChip(
                    selected = false,
                    onClick = { onAddSoundPreset(preset.id) },
                    label = { Text("+ ${preset.title}") }
                )
            }
        }
        audioClips.forEach { clip ->
            Surface(shape = RoundedCornerShape(12.dp), color = StudioSurface, border = BorderStroke(1.dp, StudioOutline)) {
                Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(clip.title, style = MaterialTheme.typography.titleSmall, color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text("${clip.trackType.label} · ${formatTimecode(clip.startSec)} (${clip.durationSec.toInt()}s)", style = MaterialTheme.typography.labelSmall, color = TrackMusic)
                        }
                        Row {
                            IconButton(onClick = { onUpdateClip(clip.id) { it.copy(muted = !it.muted) } }) {
                                Icon(if (clip.muted) Icons.Default.VolumeOff else Icons.Default.VolumeUp, contentDescription = "Toggle mute", tint = if (clip.muted) StudioRose else CinemaCyan, modifier = Modifier.size(18.dp))
                            }
                            IconButton(onClick = { onDeleteClip(clip.id) }) {
                                Icon(Icons.Default.Delete, contentDescription = "Delete audio clip", tint = StudioRose, modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Vol ${(clip.volume * 100).toInt()}%", style = MaterialTheme.typography.labelSmall, modifier = Modifier.width(62.dp))
                        Slider(
                            value = clip.volume,
                            onValueChange = { v -> onUpdateClip(clip.id) { it.copy(volume = v) } },
                            valueRange = 0f..1.5f,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    if (clip.trackType == AudioTrackType.MUSIC) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text("Auto-Duck under Dialogue", style = MaterialTheme.typography.bodySmall)
                            Switch(checked = clip.autoDuck, onCheckedChange = { d -> onUpdateClip(clip.id) { it.copy(autoDuck = d) } })
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AiAssistantPanel(
    input: String,
    onInputChange: (String) -> Unit,
    state: AiTaskState,
    onRun: () -> Unit,
    onQuickChip: (String) -> Unit,
    onDismissStatus: () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text("AI Video Editing Assistant", style = MaterialTheme.typography.titleSmall, color = AiViolet)
        Text("Type any edit instruction and OrivexCreative Studio executes it directly on your timeline with full Undo support.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        OutlinedTextField(
            value = input,
            onValueChange = onInputChange,
            placeholder = { Text("e.g., Remove first 5 seconds and add upbeat music") },
            modifier = Modifier.fillMaxWidth().testTag("ai_assistant_input")
        )
        Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            AI_EDIT_CHIPS.forEach { chip ->
                FilterChip(selected = false, onClick = { onQuickChip(chip) }, label = { Text(chip) })
            }
        }
        Button(
            onClick = onRun,
            enabled = state !is AiTaskState.Working,
            colors = ButtonDefaults.buttonColors(containerColor = AiViolet),
            modifier = Modifier.fillMaxWidth().height(48.dp).testTag("ai_assistant_run_button")
        ) {
            if (state is AiTaskState.Working) {
                CircularProgressIndicator(color = Color.White, strokeWidth = 2.dp, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(state.status)
            } else {
                Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("Apply Edit Command", fontWeight = FontWeight.Bold)
            }
        }
        when (state) {
            is AiTaskState.Success -> StatusCallout(state.message, isError = false, onDismiss = onDismissStatus)
            is AiTaskState.Error -> StatusCallout(state.message, isError = true, onDismiss = onDismissStatus)
            else -> {}
        }
    }
}
