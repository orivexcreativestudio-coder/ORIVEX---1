package com.example.ui.screens

import android.app.Activity
import android.content.Intent
import android.speech.RecognizerIntent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MovieCreation
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.PermMedia
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Upload
import androidx.compose.material.icons.filled.VideoSettings
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.AppDestination
import com.example.data.VideoProject
import com.example.data.formatDurationShort
import com.example.ui.components.FreeLocalBanner
import com.example.ui.components.StudioBadge
import com.example.ui.components.StudioQuickTile
import com.example.ui.components.StudioSectionHeader
import com.example.ui.components.TimecodePill
import com.example.ui.theme.AiViolet
import com.example.ui.theme.CinemaAmber
import com.example.ui.theme.CinemaCyan
import com.example.ui.theme.CinemaCyanContainer
import com.example.ui.theme.OnCinemaCyan
import com.example.ui.theme.StudioEmerald
import com.example.ui.theme.StudioObsidian
import com.example.ui.theme.StudioOutline
import com.example.ui.theme.StudioSurface
import com.example.ui.theme.StudioSurfaceHigh
import com.example.ui.theme.TrackEffect
import com.example.ui.theme.TrackMusic

private val EXAMPLE_PROMPTS = listOf(
    "Nigerian Classroom" to "Create a realistic 60-second video of a young African man walking into a classroom, greeting the students, putting his bag on the table and addressing the class. Let the students respond with laughter. Use natural Nigerian English voices, realistic movements, classroom background sounds and cinematic camera angles.",
    "Tech Product Reel" to "Make a punchy 30-second vertical 9:16 video introducing a solar-powered study lamp for students. Warm hopeful tone, crisp close-up shots, upbeat Afrobeat groove, and bold captions.",
    "Street Food Documentary" to "Create a 45-second cinematic documentary of a chef preparing smoky jollof rice at a bustling evening market. Sizzling audio cues, warm golden lighting, tracking camera moves, and calm British English narration.",
    "Short Comedy Skit" to "Write a 30-second Pidgin English comedy skit between two friends arguing over who ate the last meat pie. Expressive reactions, door knock SFX, comedic pause, and laughter."
)

@Composable
fun StudioDashboardScreen(
    draftPrompt: String,
    projects: List<VideoProject>,
    onDraftPromptChange: (String) -> Unit,
    onLaunchGenerate: () -> Unit,
    onCreateBlank: () -> Unit,
    onOpenProject: (VideoProject) -> Unit,
    onNavigate: (AppDestination, Int?, Int?) -> Unit,
    onSpeechResultError: (String) -> Unit
) {
    val speechLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val matches = result.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
            val spoken = matches?.firstOrNull()
            if (!spoken.isNullOrBlank()) {
                onDraftPromptChange(spoken)
            }
        }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(StudioObsidian),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        // Branded Cinema Hero Header
        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(174.dp)
                    .clip(RoundedCornerShape(22.dp))
                    .background(StudioSurface)
            ) {
                Image(
                    painter = painterResource(id = R.drawable.img_studio_hero_1797687405350),
                    contentDescription = "OrivexCreative Studio atmosphere",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(
                                    StudioObsidian.copy(alpha = 0.25f),
                                    StudioObsidian.copy(alpha = 0.92f)
                                )
                            )
                        )
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    StudioBadge(
                        text = "FREE · LOCAL-FIRST",
                        color = StudioEmerald,
                        containerColor = StudioObsidian.copy(alpha = 0.72f),
                        icon = Icons.Default.AutoAwesome
                    )
                    Surface(
                        color = StudioObsidian.copy(alpha = 0.72f),
                        shape = CircleShape,
                        border = BorderStroke(1.dp, StudioOutline)
                    ) {
                        IconButton(
                            onClick = { onNavigate(AppDestination.SETTINGS, null, null) },
                            modifier = Modifier.testTag("dashboard_settings_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Settings,
                                contentDescription = "Settings and hardware status",
                                tint = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
                Column(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(16.dp)
                ) {
                    Text(
                        text = "OrivexCreative Studio",
                        style = MaterialTheme.typography.headlineMedium,
                        color = Color.White,
                        maxLines = 2
                    )
                    Text(
                        text = "Direct scenes, voices, sound & timelines with zero limits.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = Color.White.copy(alpha = 0.85f)
                    )
                }
            }
        }

        // Prominent Prompt Composer
        item {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = StudioSurface,
                border = BorderStroke(1.dp, CinemaCyan.copy(alpha = 0.35f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.AutoAwesome,
                                contentDescription = null,
                                tint = CinemaCyan,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = "Describe your video",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        Row {
                            if (draftPrompt.isNotBlank()) {
                                IconButton(
                                    onClick = { onDraftPromptChange("") },
                                    modifier = Modifier.testTag("clear_prompt_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Close,
                                        contentDescription = "Clear prompt",
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                            IconButton(
                                onClick = {
                                    val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                                        putExtra(
                                            RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                                            RecognizerIntent.LANGUAGE_MODEL_FREE_FORM
                                        )
                                        putExtra(RecognizerIntent.EXTRA_PROMPT, "Describe your video idea")
                                    }
                                    runCatching { speechLauncher.launch(intent) }
                                        .onFailure {
                                            onSpeechResultError("Speech recognition service not available on this device.")
                                        }
                                },
                                modifier = Modifier.testTag("dictate_prompt_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Mic,
                                    contentDescription = "Dictate prompt by voice",
                                    tint = CinemaAmber,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    }

                    OutlinedTextField(
                        value = draftPrompt,
                        onValueChange = onDraftPromptChange,
                        placeholder = {
                            Text("e.g., A young African man walks into a classroom, greets the students...")
                        },
                        minLines = 3,
                        maxLines = 5,
                        shape = RoundedCornerShape(14.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = CinemaCyan,
                            unfocusedBorderColor = StudioOutline,
                            focusedContainerColor = StudioSurfaceHigh,
                            unfocusedContainerColor = StudioSurfaceHigh
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("dashboard_prompt_input")
                    )

                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        EXAMPLE_PROMPTS.forEach { (label, fullText) ->
                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = StudioSurfaceHigh,
                                border = BorderStroke(1.dp, StudioOutline),
                                modifier = Modifier
                                    .clip(RoundedCornerShape(999.dp))
                                    .clickable { onDraftPromptChange(fullText) }
                            ) {
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                                )
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Button(
                            onClick = onLaunchGenerate,
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = CinemaCyan,
                                contentColor = OnCinemaCyan
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("dashboard_generate_button")
                        ) {
                            Icon(Icons.Default.MovieCreation, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Plan Video", fontWeight = FontWeight.Bold)
                        }
                        OutlinedButton(
                            onClick = onCreateBlank,
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(1.dp, StudioOutline),
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("dashboard_blank_project_button")
                        ) {
                            Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Blank")
                        }
                    }
                }
            }
        }

        item {
            FreeLocalBanner()
        }

        // Complete 10-Section Studio Workspace Grid
        item {
            StudioSectionHeader(
                title = "Studio Tools",
                subtitle = "Every generator, editor, and library runs with zero paywalls"
            )
            Spacer(Modifier.height(10.dp))
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    StudioQuickTile(
                        title = "AI Video Plan",
                        subtitle = "Scenes & actions",
                        icon = Icons.Default.MovieCreation,
                        accent = CinemaCyan,
                        onClick = { onNavigate(AppDestination.GENERATE, null, 0) },
                        modifier = Modifier.weight(1f)
                    )
                    StudioQuickTile(
                        title = "Keyframe Studio",
                        subtitle = "Character prompts",
                        icon = Icons.Default.Image,
                        accent = AiViolet,
                        onClick = { onNavigate(AppDestination.GENERATE, null, 1) },
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    StudioQuickTile(
                        title = "Video Editor",
                        subtitle = "Multitrack & AI",
                        icon = Icons.Default.VideoSettings,
                        accent = CinemaAmber,
                        onClick = { onNavigate(AppDestination.EDITOR, null, null) },
                        modifier = Modifier.weight(1f)
                    )
                    StudioQuickTile(
                        title = "My Projects",
                        subtitle = "${projects.size} saved locally",
                        icon = Icons.Default.FolderOpen,
                        accent = StudioEmerald,
                        onClick = { onNavigate(AppDestination.LIBRARY, 0, null) },
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    StudioQuickTile(
                        title = "Media Library",
                        subtitle = "Videos & photos",
                        icon = Icons.Default.PermMedia,
                        accent = CinemaCyan,
                        onClick = { onNavigate(AppDestination.LIBRARY, 1, null) },
                        modifier = Modifier.weight(1f)
                    )
                    StudioQuickTile(
                        title = "Voice Library",
                        subtitle = "Multilingual TTS",
                        icon = Icons.Default.GraphicEq,
                        accent = AiViolet,
                        onClick = { onNavigate(AppDestination.LIBRARY, 2, null) },
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    StudioQuickTile(
                        title = "Music & SFX",
                        subtitle = "Offline WAV synth",
                        icon = Icons.Default.MusicNote,
                        accent = TrackMusic,
                        onClick = { onNavigate(AppDestination.LIBRARY, 3, null) },
                        modifier = Modifier.weight(1f)
                    )
                    StudioQuickTile(
                        title = "Export Center",
                        subtitle = "Real H.264 MP4",
                        icon = Icons.Default.Upload,
                        accent = TrackEffect,
                        onClick = { onNavigate(AppDestination.EXPORT, null, null) },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        // Recent Local Projects
        item {
            StudioSectionHeader(
                title = "Recent Projects",
                subtitle = "Stored privately on this device",
                trailing = if (projects.isNotEmpty()) {
                    {
                        Text(
                            text = "View All",
                            style = MaterialTheme.typography.labelLarge,
                            color = CinemaCyan,
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .clickable { onNavigate(AppDestination.LIBRARY, 0, null) }
                                .padding(horizontal = 8.dp, vertical = 6.dp)
                        )
                    }
                } else null
            )
        }

        if (projects.isEmpty()) {
            item {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = StudioSurface,
                    border = BorderStroke(1.dp, StudioOutline.copy(alpha = 0.7f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Image(
                            painter = painterResource(id = R.drawable.img_storyboard_empty_1797687405117),
                            contentDescription = "Filmmaker storyboard desk",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(132.dp)
                        )
                        Column(
                            modifier = Modifier.padding(16.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = "Ready for your first cut",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "Tap \"Plan Video\" above to break a prompt into scenes, characters, dialogue, and audio cues.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        } else {
            items(projects.take(4), key = { it.id }) { project ->
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = StudioSurface,
                    border = BorderStroke(1.dp, StudioOutline.copy(alpha = 0.65f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .clickable { onOpenProject(project) }
                        .testTag("recent_project_${project.id}")
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(50.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(
                                    Color(project.scenes.firstOrNull()?.accentColorHex ?: 0xFF0E7490)
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.MovieCreation,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Text(
                                text = project.title,
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                TimecodePill(text = formatDurationShort(project.totalDurationSec), highlight = true)
                                Text(
                                    text = "${project.scenes.size} scenes · ${project.aspectRatio.id} · ${project.language.label}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                            contentDescription = "Open project in editor",
                            tint = CinemaCyan,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }
        }

        item { Spacer(Modifier.height(16.dp)) }
    }
}
