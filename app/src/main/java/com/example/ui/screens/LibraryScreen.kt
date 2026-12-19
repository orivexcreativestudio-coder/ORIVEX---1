package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AudioFile
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.MovieCreation
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.PermMedia
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.HardwareDetector
import com.example.data.AudioTrackType
import com.example.data.MediaLibraryItem
import com.example.data.VideoProject
import com.example.data.VoicePreset
import com.example.data.defaultSoundPresets
import com.example.data.defaultVoicePresets
import com.example.data.formatDurationShort
import com.example.ui.components.StudioBadge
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
import com.example.ui.theme.TrackMusic
import com.example.ui.theme.TrackSfx

@Composable
fun LibraryScreen(
    initialTab: Int,
    projects: List<VideoProject>,
    mediaItems: List<MediaLibraryItem>,
    onCreateBlankProject: () -> Unit,
    onOpenProject: (VideoProject) -> Unit,
    onRenameProject: (VideoProject, String) -> Unit,
    onDuplicateProject: (VideoProject) -> Unit,
    onDeleteProject: (VideoProject) -> Unit,
    onImportVisual: (Uri) -> Unit,
    onImportAudio: (Uri) -> Unit,
    onAttachMediaToScene: (MediaLibraryItem) -> Unit,
    onDeleteMediaItem: (MediaLibraryItem) -> Unit,
    onPreviewVoice: (String, VoicePreset) -> Unit,
    onAddVoiceToTimeline: (String, VoicePreset) -> Unit,
    onPreviewSound: (String) -> Unit,
    onAddSoundToTimeline: (String) -> Unit
) {
    var selectedTab by remember { mutableIntStateOf(initialTab) }
    LaunchedEffect(initialTab) { selectedTab = initialTab }

    var renameTarget by remember { mutableStateOf<VideoProject?>(null) }
    var voiceSampleText by remember { mutableStateOf("Good morning class! Today we are going to build something amazing together.") }

    val visualPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri -> if (uri != null) onImportVisual(uri) }

    val audioPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri -> if (uri != null) onImportAudio(uri) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(StudioObsidian)
    ) {
        ScrollableTabRow(
            selectedTabIndex = selectedTab,
            containerColor = StudioSurface,
            contentColor = CinemaCyan,
            edgePadding = 12.dp
        ) {
            Tab(selected = selectedTab == 0, onClick = { selectedTab = 0 }, text = { Text("Projects (${projects.size})") }, icon = { Icon(Icons.Default.FolderOpen, null, Modifier.size(18.dp)) })
            Tab(selected = selectedTab == 1, onClick = { selectedTab = 1 }, text = { Text("Media (${mediaItems.size})") }, icon = { Icon(Icons.Default.PermMedia, null, Modifier.size(18.dp)) })
            Tab(selected = selectedTab == 2, onClick = { selectedTab = 2 }, text = { Text("Voices") }, icon = { Icon(Icons.Default.GraphicEq, null, Modifier.size(18.dp)) })
            Tab(selected = selectedTab == 3, onClick = { selectedTab = 3 }, text = { Text("Music & SFX") }, icon = { Icon(Icons.Default.MusicNote, null, Modifier.size(18.dp)) })
        }

        when (selectedTab) {
            0 -> LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item {
                    Button(
                        onClick = onCreateBlankProject,
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = CinemaCyan, contentColor = OnCinemaCyan),
                        modifier = Modifier.fillMaxWidth().height(48.dp).testTag("library_new_project_button")
                    ) {
                        Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Create New Project")
                    }
                }
                if (projects.isEmpty()) {
                    item {
                        Surface(shape = RoundedCornerShape(16.dp), color = StudioSurface, border = BorderStroke(1.dp, StudioOutline)) {
                            Text(
                                "No saved projects yet. Generate a storyboard or tap Create New Project above.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(18.dp)
                            )
                        }
                    }
                } else {
                    items(projects, key = { it.id }) { p ->
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = StudioSurface,
                            border = BorderStroke(1.dp, StudioOutline),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(16.dp))
                                .clickable { onOpenProject(p) }
                        ) {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(40.dp)
                                                .clip(RoundedCornerShape(10.dp))
                                                .background(Color(p.scenes.firstOrNull()?.accentColorHex ?: 0xFF0E7490)),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(Icons.Default.MovieCreation, contentDescription = null, tint = Color.White, modifier = Modifier.size(20.dp))
                                        }
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(p.title, style = MaterialTheme.typography.titleSmall, color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                            Text("${p.scenes.size} scenes · ${p.language.label} · ${p.aspectRatio.id}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        }
                                    }
                                    TimecodePill(formatDurationShort(p.totalDurationSec), highlight = true)
                                }
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                                    IconButton(onClick = { renameTarget = p }) {
                                        Icon(Icons.Default.Edit, contentDescription = "Rename project", tint = CinemaCyan, modifier = Modifier.size(18.dp))
                                    }
                                    IconButton(onClick = { onDuplicateProject(p) }) {
                                        Icon(Icons.Default.ContentCopy, contentDescription = "Duplicate project", tint = AiViolet, modifier = Modifier.size(18.dp))
                                    }
                                    IconButton(onClick = { onDeleteProject(p) }) {
                                        Icon(Icons.Default.Delete, contentDescription = "Delete project", tint = StudioRose, modifier = Modifier.size(18.dp))
                                    }
                                }
                            }
                        }
                    }
                }
            }

            1 -> LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Button(
                            onClick = { visualPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo)) },
                            colors = ButtonDefaults.buttonColors(containerColor = CinemaCyan, contentColor = OnCinemaCyan),
                            modifier = Modifier.weight(1f).height(48.dp)
                        ) {
                            Icon(Icons.Default.PermMedia, null, Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Video / Photo")
                        }
                        OutlinedButton(
                            onClick = { audioPicker.launch(arrayOf("audio/*")) },
                            modifier = Modifier.weight(1f).height(48.dp)
                        ) {
                            Icon(Icons.Default.AudioFile, null, Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Audio File")
                        }
                    }
                }
                if (mediaItems.isEmpty()) {
                    item {
                        Surface(shape = RoundedCornerShape(16.dp), color = StudioSurface, border = BorderStroke(1.dp, StudioOutline)) {
                            Text(
                                "Your local Media Library is empty. Import videos, images, or audio using the zero-permission pickers above.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(18.dp)
                            )
                        }
                    }
                } else {
                    items(mediaItems, key = { it.id }) { item ->
                        Surface(shape = RoundedCornerShape(14.dp), color = StudioSurface, border = BorderStroke(1.dp, StudioOutline)) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                val icon = when (item.type) {
                                    "video" -> Icons.Default.MovieCreation
                                    "audio" -> Icons.Default.AudioFile
                                    else -> Icons.Default.Image
                                }
                                Icon(icon, contentDescription = item.type, tint = CinemaCyan, modifier = Modifier.size(26.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(item.name, style = MaterialTheme.typography.titleSmall, color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text("${item.type.uppercase()} · ${HardwareDetector.formatBytes(item.sizeBytes)}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                OutlinedButton(onClick = { onAttachMediaToScene(item) }, modifier = Modifier.height(40.dp)) {
                                    Text("Use")
                                }
                                IconButton(onClick = { onDeleteMediaItem(item) }) {
                                    Icon(Icons.Default.Delete, contentDescription = "Remove media", tint = StudioRose, modifier = Modifier.size(18.dp))
                                }
                            }
                        }
                    }
                }
            }

            2 -> LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item {
                    OutlinedTextField(
                        value = voiceSampleText,
                        onValueChange = { voiceSampleText = it },
                        label = { Text("Line to audition or synthesize into WAV") },
                        minLines = 2,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                items(defaultVoicePresets(), key = { it.id }) { preset ->
                    Surface(shape = RoundedCornerShape(16.dp), color = StudioSurface, border = BorderStroke(1.dp, StudioOutline)) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(preset.name, style = MaterialTheme.typography.titleSmall, color = Color.White)
                                    Text(preset.description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                StudioBadge(preset.language.label, color = AiViolet, containerColor = AiVioletContainer)
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                StudioBadge("${preset.gender} · ${preset.ageRange}", color = CinemaAmber, containerColor = StudioObsidian)
                                Spacer(Modifier.weight(1f))
                                OutlinedButton(onClick = { onPreviewVoice(voiceSampleText, preset) }, modifier = Modifier.height(40.dp)) {
                                    Icon(Icons.Default.PlayArrow, null, Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Preview")
                                }
                                Button(
                                    onClick = { onAddVoiceToTimeline(voiceSampleText, preset) },
                                    colors = ButtonDefaults.buttonColors(containerColor = AiViolet),
                                    modifier = Modifier.height(40.dp)
                                ) {
                                    Text("Add WAV")
                                }
                            }
                        }
                    }
                }
            }

            3 -> LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                item {
                    Text(
                        "100% royalty-free offline WAV synthesizer — preview or drop directly onto your multitrack timeline.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                items(defaultSoundPresets(), key = { it.id }) { sound ->
                    val accent = if (sound.category == AudioTrackType.MUSIC) TrackMusic else TrackSfx
                    Surface(shape = RoundedCornerShape(14.dp), color = StudioSurface, border = BorderStroke(1.dp, StudioOutline)) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                if (sound.category == AudioTrackType.MUSIC) Icons.Default.MusicNote else Icons.Default.GraphicEq,
                                contentDescription = sound.title,
                                tint = accent,
                                modifier = Modifier.size(24.dp)
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(sound.title, style = MaterialTheme.typography.titleSmall, color = Color.White)
                                Text("${sound.category.label} · ${sound.durationSec.toInt()}s · ${sound.description}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            IconButton(onClick = { onPreviewSound(sound.id) }) {
                                Icon(Icons.Default.PlayArrow, contentDescription = "Preview sound", tint = CinemaCyan)
                            }
                            Button(
                                onClick = { onAddSoundToTimeline(sound.id) },
                                colors = ButtonDefaults.buttonColors(containerColor = accent.copy(alpha = 0.2f), contentColor = accent),
                                modifier = Modifier.height(40.dp)
                            ) {
                                Text("Add")
                            }
                        }
                    }
                }
            }
        }
    }

    val rTarget = renameTarget
    if (rTarget != null) {
        var newName by remember(rTarget.id) { mutableStateOf(rTarget.title) }
        AlertDialog(
            onDismissRequest = { renameTarget = null },
            title = { Text("Rename Project") },
            text = {
                OutlinedTextField(value = newName, onValueChange = { newName = it }, singleLine = true, label = { Text("Project title") })
            },
            confirmButton = {
                Button(onClick = {
                    onRenameProject(rTarget, newName)
                    renameTarget = null
                }) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = { renameTarget = null }) { Text("Cancel") }
            }
        )
    }
}
