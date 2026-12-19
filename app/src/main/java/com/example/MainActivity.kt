package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Upload
import androidx.compose.material.icons.filled.VideoSettings
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.core.configureAppCheck
import com.example.data.AppDestination
import com.example.data.VideoGenerationMode
import com.example.ui.screens.EditorScreen
import com.example.ui.screens.ExportScreen
import com.example.ui.screens.GeneratorScreen
import com.example.ui.screens.LibraryScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.StudioDashboardScreen
import com.example.ui.theme.CinemaCyan
import com.example.ui.theme.CinemaCyanContainer
import com.example.ui.theme.ReelCraftTheme
import com.example.ui.theme.StudioObsidian
import com.example.ui.theme.StudioSurface

private data class NavItem(
    val destination: AppDestination,
    val label: String,
    val icon: ImageVector
)

private val PRIMARY_NAV_ITEMS = listOf(
    NavItem(AppDestination.STUDIO, "Studio", Icons.Default.Home),
    NavItem(AppDestination.GENERATE, "Generate", Icons.Default.AutoAwesome),
    NavItem(AppDestination.EDITOR, "Editor", Icons.Default.VideoSettings),
    NavItem(AppDestination.LIBRARY, "Library", Icons.Default.FolderOpen),
    NavItem(AppDestination.EXPORT, "Export", Icons.Default.Upload)
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // STEP 1: Configure Firebase App Check with launch intent BEFORE any UI, ViewModel, or Firebase call.
        configureAppCheck(this, intent)

        // STEP 2: Enable edge-to-edge display and mount ReelCraft Compose studio.
        enableEdgeToEdge()
        setContent {
            ReelCraftTheme {
                ReelCraftApp()
            }
        }
    }
}

@Composable
private fun ReelCraftApp(vm: StudioViewModel = viewModel()) {
    val destination by vm.currentDestination.collectAsStateWithLifecycle()
    val libraryInitialTab by vm.libraryInitialTab.collectAsStateWithLifecycle()
    val generatorInitialTab by vm.generatorInitialTab.collectAsStateWithLifecycle()
    val projects by vm.projects.collectAsStateWithLifecycle()
    val mediaItems by vm.mediaLibrary.collectAsStateWithLifecycle()
    val exportHistory by vm.exportHistory.collectAsStateWithLifecycle()
    val activeProject by vm.activeProject.collectAsStateWithLifecycle()
    val selectedSceneIndex by vm.selectedSceneIndex.collectAsStateWithLifecycle()
    val playheadSec by vm.playheadSec.collectAsStateWithLifecycle()
    val isPlaying by vm.isPlaying.collectAsStateWithLifecycle()
    val isRecording by vm.isRecordingVoiceover.collectAsStateWithLifecycle()
    val canUndo by vm.canUndo.collectAsStateWithLifecycle()
    val canRedo by vm.canRedo.collectAsStateWithLifecycle()
    val aiState by vm.aiState.collectAsStateWithLifecycle()
    val assistantState by vm.assistantState.collectAsStateWithLifecycle()
    val imagePromptResult by vm.imagePromptResult.collectAsStateWithLifecycle()
    val exportState by vm.exportState.collectAsStateWithLifecycle()
    val videoPipelineState by vm.videoPipelineState.collectAsStateWithLifecycle()
    val providerHealthState by vm.providerHealthState.collectAsStateWithLifecycle()
    val preferences by vm.preferences.collectAsStateWithLifecycle()
    val hardware by vm.hardwareReport.collectAsStateWithLifecycle()
    val installedTts by vm.installedTtsLanguages.collectAsStateWithLifecycle()
    val storageBytes by vm.storageUsageBytes.collectAsStateWithLifecycle()
    val draftPrompt by vm.draftPrompt.collectAsStateWithLifecycle()
    val toastMessage by vm.toastMessage.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(toastMessage) {
        val msg = toastMessage ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(msg)
        vm.clearToast()
    }

    // Back navigation handler for secondary screens
    BackHandler(enabled = destination != AppDestination.STUDIO) {
        vm.navigateBack()
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useNavRail = maxWidth >= 600.dp

        Scaffold(
            containerColor = StudioObsidian,
            snackbarHost = { SnackbarHost(snackbarHostState) },
            contentWindowInsets = WindowInsets.safeDrawing,
            bottomBar = {
                if (!useNavRail && destination != AppDestination.SETTINGS) {
                    NavigationBar(
                        containerColor = StudioSurface,
                        windowInsets = WindowInsets.navigationBars
                    ) {
                        PRIMARY_NAV_ITEMS.forEach { item ->
                            val selected = destination == item.destination
                            NavigationBarItem(
                                selected = selected,
                                onClick = { vm.navigateTo(item.destination) },
                                icon = { Icon(item.icon, contentDescription = item.label) },
                                label = { Text(item.label, maxLines = 1) },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = CinemaCyan,
                                    selectedTextColor = CinemaCyan,
                                    indicatorColor = CinemaCyanContainer
                                )
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (useNavRail && destination != AppDestination.SETTINGS) {
                    NavigationRail(containerColor = StudioSurface) {
                        PRIMARY_NAV_ITEMS.forEach { item ->
                            val selected = destination == item.destination
                            NavigationRailItem(
                                selected = selected,
                                onClick = { vm.navigateTo(item.destination) },
                                icon = { Icon(item.icon, contentDescription = item.label) },
                                label = { Text(item.label) },
                                colors = NavigationRailItemDefaults.colors(
                                    selectedIconColor = CinemaCyan,
                                    selectedTextColor = CinemaCyan,
                                    indicatorColor = CinemaCyanContainer
                                )
                            )
                        }
                    }
                }

                Box(modifier = Modifier.weight(1f).fillMaxSize()) {
                    when (destination) {
                        AppDestination.STUDIO -> StudioDashboardScreen(
                            draftPrompt = draftPrompt,
                            projects = projects,
                            onDraftPromptChange = vm::updateDraftPrompt,
                            onLaunchGenerate = { vm.navigateTo(AppDestination.GENERATE, generatorTab = 0) },
                            onCreateBlank = { vm.createBlankProject() },
                            onOpenProject = { vm.openProject(it) },
                            onNavigate = { d, libTab, genTab -> vm.navigateTo(d, libTab, genTab) },
                            onSpeechResultError = vm::postToast
                        )

                        AppDestination.GENERATE -> GeneratorScreen(
                            initialTab = generatorInitialTab,
                            draftPrompt = draftPrompt,
                            activeProject = activeProject,
                            aiState = aiState,
                            imagePromptResult = imagePromptResult,
                            videoProviders = vm.availableVideoProviders,
                            selectedProviderId = preferences.selectedVideoProviderId,
                            selectedGenerationMode = VideoGenerationMode.fromId(preferences.preferredGenerationMode),
                            selfHostedServerUrl = preferences.selfHostedServerUrl,
                            hardware = hardware,
                            pipelineState = videoPipelineState,
                            providerHealth = providerHealthState,
                            onDraftPromptChange = vm::updateDraftPrompt,
                            onGenerateStoryboard = vm::generateStoryboardFromPrompt,
                            onRegenerateScene = vm::regenerateScene,
                            onEditScene = vm::updateSceneText,
                            onMoveScene = vm::moveSceneAt,
                            onAttachMediaToScene = { idx, uri, _ ->
                                vm.selectScene(idx)
                                vm.importMediaUri(uri, attachToSelectedScene = true)
                            },
                            onSynthesizeAllVoices = vm::synthesizeAllDialogueLines,
                            onSelectVideoProvider = vm::selectVideoProvider,
                            onSelectGenerationMode = vm::setGenerationMode,
                            onServerUrlChange = vm::setSelfHostedServerUrl,
                            onTestServer = vm::testVideoProviderConnection,
                            onGenerateFullVideo = vm::generateFullVideo,
                            onGenerateSingleSceneClip = vm::generateSingleSceneClip,
                            onCancelPipeline = vm::cancelVideoPipeline,
                            onDismissPipelineState = vm::clearPipelineState,
                            onGenerateImageDirection = vm::generateImagePromptDirection,
                            onOpenEditor = { vm.navigateTo(AppDestination.EDITOR) },
                            onOpenExport = { vm.navigateTo(AppDestination.EXPORT) },
                            onSaveToGallery = vm::saveExportToGallery,
                            onShare = vm::shareExport,
                            onClearAiState = vm::clearAiState,
                            onPostToast = vm::postToast
                        )

                        AppDestination.EDITOR -> EditorScreen(
                            project = activeProject,
                            selectedSceneIndex = selectedSceneIndex,
                            playheadSec = playheadSec,
                            isPlaying = isPlaying,
                            isRecordingVoiceover = isRecording,
                            canUndo = canUndo,
                            canRedo = canRedo,
                            assistantState = assistantState,
                            onSelectScene = vm::selectScene,
                            onSeek = vm::seekTo,
                            onTogglePlay = vm::togglePlayback,
                            onUndo = vm::undo,
                            onRedo = vm::redo,
                            onSave = vm::saveCurrentProjectManually,
                            onGoExport = { vm.navigateTo(AppDestination.EXPORT) },
                            onCreateBlank = { vm.createBlankProject() },
                            onGoGenerate = { vm.navigateTo(AppDestination.GENERATE, generatorTab = 0) },
                            onSplitScene = vm::splitSelectedSceneAtPlayhead,
                            onDuplicateScene = vm::duplicateSelectedScene,
                            onDeleteScene = vm::deleteSelectedScene,
                            onMoveScene = vm::moveSelectedScene,
                            onAddBlankScene = vm::addBlankScene,
                            onUpdateSelectedScene = vm::updateSelectedScene,
                            onSetAspectRatio = vm::setProjectAspectRatio,
                            onImportVisual = { uri -> vm.importMediaUri(uri, attachToSelectedScene = true) },
                            onImportAudio = { uri -> vm.importMediaUri(uri, typeHint = "audio", attachToSelectedScene = true) },
                            onAddTextOverlay = vm::addTextOverlay,
                            onDeleteTextOverlay = vm::deleteTextOverlay,
                            onAutoSubtitles = vm::autoGenerateSubtitles,
                            onToggleRecording = vm::toggleVoiceoverRecording,
                            onAddSoundPreset = { presetId -> vm.addSoundPresetToTimeline(presetId) },
                            onSynthesizeAllVoices = vm::synthesizeAllDialogueLines,
                            onUpdateAudioClip = vm::updateAudioClip,
                            onDeleteAudioClip = vm::deleteAudioClip,
                            onRunAiAssistant = vm::runAiEditAssistant,
                            onClearAssistantState = vm::clearAssistantState,
                            onPostToast = vm::postToast
                        )

                        AppDestination.LIBRARY -> LibraryScreen(
                            initialTab = libraryInitialTab,
                            projects = projects,
                            mediaItems = mediaItems,
                            onCreateBlankProject = { vm.createBlankProject() },
                            onOpenProject = { vm.openProject(it) },
                            onRenameProject = vm::renameProject,
                            onDuplicateProject = vm::duplicateProject,
                            onDeleteProject = vm::deleteProject,
                            onImportVisual = { uri -> vm.importMediaUri(uri) },
                            onImportAudio = { uri -> vm.importMediaUri(uri, typeHint = "audio") },
                            onAttachMediaToScene = vm::attachLibraryItemToScene,
                            onDeleteMediaItem = vm::deleteMediaItem,
                            onPreviewVoice = vm::previewVoicePreset,
                            onAddVoiceToTimeline = { text, preset -> vm.synthesizeVoiceToTimeline(text, preset) },
                            onPreviewSound = vm::previewSoundPreset,
                            onAddSoundToTimeline = { presetId -> vm.addSoundPresetToTimeline(presetId) }
                        )

                        AppDestination.EXPORT -> ExportScreen(
                            activeProject = activeProject,
                            exportState = exportState,
                            exportHistory = exportHistory,
                            hardware = hardware,
                            onStartExport = vm::startExport,
                            onCancelExport = vm::cancelExport,
                            onSaveToGallery = vm::saveExportToGallery,
                            onShare = vm::shareExport,
                            onDeleteExport = vm::deleteExport,
                            onSynthesizeAllVoices = vm::synthesizeAllDialogueLines
                        )

                        AppDestination.SETTINGS -> SettingsScreen(
                            preferences = preferences,
                            hardware = hardware,
                            installedTtsLanguages = installedTts,
                            storageUsageBytes = storageBytes,
                            providerHealth = providerHealthState,
                            onBack = { vm.navigateBack() },
                            onToggleLowResource = vm::setLowResourceMode,
                            onToggleAutoSave = vm::setAutoSaveEnabled,
                            onToggleDucking = vm::setDefaultDucking,
                            onServerUrlChange = vm::setSelfHostedServerUrl,
                            onTestServer = vm::testVideoProviderConnection,
                            onClearExports = vm::clearGeneratedCache
                        )
                    }
                }
            }
        }
    }
}
