package com.example

import android.app.Application
import android.media.MediaMetadataRetriever
import android.media.MediaPlayer
import android.net.Uri
import android.provider.OpenableColumns
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.ai.AiStudioService
import com.example.ai.ImagePromptDirection
import com.example.core.HardwareDetector
import com.example.core.HardwareReport
import com.example.core.PreferencesManager
import com.example.core.StudioPreferences
import com.example.data.AppDestination
import com.example.data.AspectRatioOption
import com.example.data.AudioClip
import com.example.data.AudioTrackType
import com.example.data.CameraMotion
import com.example.data.EditorActionCommand
import com.example.data.ExportHistoryItem
import com.example.data.ExportQuality
import com.example.data.FilterPreset
import com.example.data.MediaLibraryItem
import com.example.data.ProjectRepository
import com.example.data.ReelCraftDatabase
import com.example.data.SceneClip
import com.example.data.SceneGenerationStatus
import com.example.data.SupportedLanguage
import com.example.data.TextOverlayCue
import com.example.data.TextPosition
import com.example.data.TransitionType
import com.example.data.VideoGenerationMode
import com.example.data.VideoProject
import com.example.data.VisualStyle
import com.example.data.VoicePreset
import com.example.data.defaultSoundPresets
import com.example.data.defaultVoicePresets
import com.example.data.matchVoicePresetForCharacter
import com.example.data.suggestMusicPresetForProject
import com.example.media.AudioDecoder
import com.example.media.ProceduralAudioEngine
import com.example.media.RenderConfig
import com.example.media.RenderProgress
import com.example.media.RenderResult
import com.example.media.VideoRenderEngine
import com.example.media.VoiceEngine
import com.example.media.VoiceRecorder
import com.example.media.providers.ProviderAvailability
import com.example.media.providers.ProviderRegistry
import com.example.media.providers.SceneGenerationRequest
import com.example.media.providers.VideoProviderInfo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.util.UUID

sealed interface AiTaskState {
    data object Idle : AiTaskState
    data class Working(val status: String) : AiTaskState
    data class Success(val message: String) : AiTaskState
    data class Error(val message: String) : AiTaskState
}

data class ExportUiState(
    val isExporting: Boolean = false,
    val progress: RenderProgress = RenderProgress(0f, "", 0, 0),
    val lastResult: RenderResult? = null,
    val error: String? = null
)

data class VideoPipelineState(
    val isRunning: Boolean = false,
    val stageLabel: String = "",
    val overallProgress: Float = 0f,
    val activeSceneIndex: Int = -1,
    val renderedResult: RenderResult? = null,
    val lastSummary: String? = null,
    val error: String? = null
)

data class ProviderHealthState(
    val isChecking: Boolean = false,
    val providerId: String = "",
    val availability: ProviderAvailability? = null
)

class StudioViewModel(application: Application) : AndroidViewModel(application) {
    private val appContext = application.applicationContext
    private val db = ReelCraftDatabase.getInstance(appContext)
    private val repository = ProjectRepository(db.projectDao(), db.mediaDao(), db.exportDao())
    private val preferencesManager = PreferencesManager(appContext)
    private val aiService = AiStudioService()
    private val voiceEngine = VoiceEngine(appContext)
    private val voiceRecorder = VoiceRecorder(appContext)
    private val providerRegistry = ProviderRegistry(appContext)
    val availableVideoProviders: List<VideoProviderInfo> = providerRegistry.activeProviders.map { it.info }

    val projects: StateFlow<List<VideoProject>> = repository.allProjects
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val mediaLibrary: StateFlow<List<MediaLibraryItem>> = repository.allMedia
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val exportHistory: StateFlow<List<ExportHistoryItem>> = repository.allExports
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val preferences: StateFlow<StudioPreferences> = preferencesManager.preferences
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), StudioPreferences())

    private val _currentDestination = MutableStateFlow(AppDestination.STUDIO)
    val currentDestination: StateFlow<AppDestination> = _currentDestination.asStateFlow()

    private val _libraryInitialTab = MutableStateFlow(0)
    val libraryInitialTab: StateFlow<Int> = _libraryInitialTab.asStateFlow()

    private val _generatorInitialTab = MutableStateFlow(0)
    val generatorInitialTab: StateFlow<Int> = _generatorInitialTab.asStateFlow()

    private val _activeProject = MutableStateFlow<VideoProject?>(null)
    val activeProject: StateFlow<VideoProject?> = _activeProject.asStateFlow()

    private val _selectedSceneIndex = MutableStateFlow(0)
    val selectedSceneIndex: StateFlow<Int> = _selectedSceneIndex.asStateFlow()

    private val _playheadSec = MutableStateFlow(0f)
    val playheadSec: StateFlow<Float> = _playheadSec.asStateFlow()

    private val _isPlaying = MutableStateFlow(false)
    val isPlaying: StateFlow<Boolean> = _isPlaying.asStateFlow()

    private val _isRecordingVoiceover = MutableStateFlow(false)
    val isRecordingVoiceover: StateFlow<Boolean> = _isRecordingVoiceover.asStateFlow()

    private val _undoStack = MutableStateFlow<List<VideoProject>>(emptyList())
    val canUndo: StateFlow<Boolean> = MutableStateFlow(false)
    private val _redoStack = MutableStateFlow<List<VideoProject>>(emptyList())
    val canRedo: StateFlow<Boolean> = MutableStateFlow(false)

    private val _aiState = MutableStateFlow<AiTaskState>(AiTaskState.Idle)
    val aiState: StateFlow<AiTaskState> = _aiState.asStateFlow()

    private val _assistantState = MutableStateFlow<AiTaskState>(AiTaskState.Idle)
    val assistantState: StateFlow<AiTaskState> = _assistantState.asStateFlow()

    private val _imagePromptResult = MutableStateFlow<ImagePromptDirection?>(null)
    val imagePromptResult: StateFlow<ImagePromptDirection?> = _imagePromptResult.asStateFlow()

    private val _exportState = MutableStateFlow(ExportUiState())
    val exportState: StateFlow<ExportUiState> = _exportState.asStateFlow()

    private val _videoPipelineState = MutableStateFlow(VideoPipelineState())
    val videoPipelineState: StateFlow<VideoPipelineState> = _videoPipelineState.asStateFlow()

    private val _providerHealthState = MutableStateFlow(ProviderHealthState())
    val providerHealthState: StateFlow<ProviderHealthState> = _providerHealthState.asStateFlow()

    private val _hardwareReport = MutableStateFlow(HardwareDetector.inspect(appContext))
    val hardwareReport: StateFlow<HardwareReport> = _hardwareReport.asStateFlow()

    private val _installedTtsLanguages = MutableStateFlow<List<String>>(emptyList())
    val installedTtsLanguages: StateFlow<List<String>> = _installedTtsLanguages.asStateFlow()

    private val _storageUsageBytes = MutableStateFlow(0L)
    val storageUsageBytes: StateFlow<Long> = _storageUsageBytes.asStateFlow()

    private val _toastMessage = MutableStateFlow<String?>(null)
    val toastMessage: StateFlow<String?> = _toastMessage.asStateFlow()

    private val _draftPrompt = MutableStateFlow(
        "Create a realistic 60-second video of a young African man walking into a classroom, greeting the students, putting his bag on the table and addressing the class. Let the students respond with laughter. Use natural Nigerian English voices, realistic movements, classroom background sounds and cinematic camera angles."
    )
    val draftPrompt: StateFlow<String> = _draftPrompt.asStateFlow()

    private var playbackJob: Job? = null
    private var exportJob: Job? = null
    private var pipelineJob: Job? = null
    private val activePreviewPlayers = mutableMapOf<String, MediaPlayer>()
    private var standalonePreviewPlayer: MediaPlayer? = null
    private val backStack = mutableListOf<AppDestination>()

    init {
        viewModelScope.launch {
            voiceEngine.awaitReady()
            _installedTtsLanguages.value = voiceEngine.getAvailableLanguages()
        }
        refreshStorageUsage()
        // If user has projects later, keep active project synced on first load
        viewModelScope.launch {
            projects.collect { list ->
                if (_activeProject.value == null && list.isNotEmpty()) {
                    _activeProject.value = list.first()
                }
            }
        }
    }

    fun navigateTo(dest: AppDestination, libraryTab: Int? = null, generatorTab: Int? = null) {
        if (libraryTab != null) _libraryInitialTab.value = libraryTab
        if (generatorTab != null) _generatorInitialTab.value = generatorTab
        if (_currentDestination.value != dest) {
            backStack.add(_currentDestination.value)
            _currentDestination.value = dest
        }
        if (dest == AppDestination.SETTINGS) {
            _hardwareReport.value = HardwareDetector.inspect(appContext)
            refreshStorageUsage()
        }
    }

    fun navigateBack(): Boolean {
        return if (backStack.isNotEmpty()) {
            _currentDestination.value = backStack.removeAt(backStack.lastIndex)
            true
        } else if (_currentDestination.value != AppDestination.STUDIO) {
            _currentDestination.value = AppDestination.STUDIO
            true
        } else {
            false
        }
    }

    fun updateDraftPrompt(text: String) {
        _draftPrompt.value = text
    }

    fun clearToast() {
        _toastMessage.value = null
    }

    fun clearAiState() {
        _aiState.value = AiTaskState.Idle
    }

    fun clearAssistantState() {
        _assistantState.value = AiTaskState.Idle
    }

    fun postToast(msg: String) {
        _toastMessage.value = msg
    }

    // --- Project Management ---

    fun createBlankProject(title: String = "New Studio Project", aspectRatio: AspectRatioOption = AspectRatioOption.PORTRAIT_9_16) {
        val project = VideoProject(
            title = title,
            prompt = "",
            aspectRatio = aspectRatio,
            scenes = listOf(
                SceneClip(
                    sceneNumber = 1,
                    title = "Opening Shot",
                    visualDescription = "Attach a video clip or photo from your gallery, or use the AI Generator to plan multiple scenes.",
                    location = "Studio Set",
                    durationSec = 6f,
                    cameraMotion = CameraMotion.PUSH_IN,
                    transition = TransitionType.FADE_BLACK,
                    accentColorHex = 0xFF0E7490
                )
            )
        )
        setActiveProject(project, resetHistory = true)
        persistProject(project)
        navigateTo(AppDestination.EDITOR)
    }

    fun openProject(project: VideoProject, openEditor: Boolean = true) {
        setActiveProject(project, resetHistory = true)
        _selectedSceneIndex.value = 0
        _playheadSec.value = 0f
        stopPlayback()
        if (openEditor) navigateTo(AppDestination.EDITOR)
    }

    fun renameProject(project: VideoProject, newTitle: String) {
        if (newTitle.isBlank()) return
        val renamed = project.copy(title = newTitle.trim())
        if (_activeProject.value?.id == project.id) {
            _activeProject.value = renamed
        }
        persistProject(renamed)
        postToast("Renamed to \"${renamed.title}\"")
    }

    fun duplicateProject(project: VideoProject) {
        val copy = project.copy(
            id = UUID.randomUUID().toString(),
            title = "${project.title} (Copy)",
            createdAt = System.currentTimeMillis(),
            updatedAt = System.currentTimeMillis(),
            lastExportPath = null
        )
        persistProject(copy)
        postToast("Project duplicated locally")
    }

    fun deleteProject(project: VideoProject) {
        viewModelScope.launch {
            repository.deleteProject(project.id)
            if (_activeProject.value?.id == project.id) {
                _activeProject.value = null
            }
            postToast("Deleted \"${project.title}\"")
        }
    }

    private fun setActiveProject(project: VideoProject, resetHistory: Boolean = false) {
        _activeProject.value = project
        if (resetHistory) {
            _undoStack.value = emptyList()
            _redoStack.value = emptyList()
            updateUndoRedoFlags()
        }
    }

    private fun mutateActiveProject(transform: (VideoProject) -> VideoProject) {
        val current = _activeProject.value ?: return
        val updated = transform(current).copy(updatedAt = System.currentTimeMillis())
        _undoStack.update { (it + current).takeLast(25) }
        _redoStack.value = emptyList()
        updateUndoRedoFlags()
        _activeProject.value = updated
        if (preferences.value.autoSaveEnabled) {
            persistProject(updated)
        }
    }

    private fun updateUndoRedoFlags() {
        (canUndo as MutableStateFlow).value = _undoStack.value.isNotEmpty()
        (canRedo as MutableStateFlow).value = _redoStack.value.isNotEmpty()
    }

    fun undo() {
        val stack = _undoStack.value
        val current = _activeProject.value ?: return
        if (stack.isEmpty()) return
        val prev = stack.last()
        _undoStack.value = stack.dropLast(1)
        _redoStack.update { it + current }
        updateUndoRedoFlags()
        _activeProject.value = prev
        persistProject(prev)
    }

    fun redo() {
        val stack = _redoStack.value
        val current = _activeProject.value ?: return
        if (stack.isEmpty()) return
        val next = stack.last()
        _redoStack.value = stack.dropLast(1)
        _undoStack.update { it + current }
        updateUndoRedoFlags()
        _activeProject.value = next
        persistProject(next)
    }

    fun saveCurrentProjectManually() {
        val current = _activeProject.value ?: return
        persistProject(current)
        postToast("Project saved locally")
    }

    private fun persistProject(project: VideoProject) {
        viewModelScope.launch {
            repository.saveProject(project)
        }
    }

    // --- AI Storyboard Generator (Firebase AI Logic) ---

    fun generateStoryboardFromPrompt(
        prompt: String,
        durationSec: Int,
        aspectRatio: AspectRatioOption,
        style: VisualStyle,
        language: SupportedLanguage
    ) {
        if (prompt.isBlank()) {
            _aiState.value = AiTaskState.Error("Please describe the video you want to create.")
            return
        }
        viewModelScope.launch {
            _aiState.value = AiTaskState.Working("Planning characters, scenes & timing with AI...")
            val result = aiService.generateVideoPlan(
                prompt = prompt.trim(),
                durationSec = durationSec,
                aspectRatio = aspectRatio,
                style = style,
                language = language,
                onProgressNote = { note -> _aiState.value = AiTaskState.Working(note) }
            )
            result.onSuccess { project ->
                // Auto-synthesize the recommended music & SFX WAV files offline so playback works immediately!
                _aiState.value = AiTaskState.Working("Synthesizing offline music & SFX WAV tracks...")
                val hydratedClips = project.audioClips.map { clip ->
                    val presetId = clip.presetId
                    if (presetId != null) {
                        val wavDuration = if (clip.trackType == AudioTrackType.MUSIC) {
                            project.totalDurationSec.coerceIn(8f, 20f)
                        } else {
                            clip.durationSec.coerceIn(0.6f, 20f)
                        }
                        val file = ProceduralAudioEngine.generatePresetWav(appContext, presetId, wavDuration)
                        val timelineDuration = if (clip.trackType == AudioTrackType.MUSIC) {
                            project.totalDurationSec.coerceAtLeast(clip.durationSec)
                        } else {
                            clip.durationSec
                        }
                        clip.copy(filePath = file.absolutePath, durationSec = timelineDuration)
                    } else clip
                }
                val hydrated = resyncAudioAndSubtitles(project.copy(audioClips = hydratedClips), ensureSubtitles = false)
                setActiveProject(hydrated, resetHistory = true)
                _selectedSceneIndex.value = 0
                _playheadSec.value = 0f
                persistProject(hydrated)
                _aiState.value = AiTaskState.Success("Generated ${hydrated.scenes.size} scenes with ${hydrated.characters.size} consistent characters!")
            }.onFailure { err ->
                _aiState.value = AiTaskState.Error(err.localizedMessage ?: "AI storyboard generation failed.")
            }
        }
    }

    fun regenerateScene(sceneIndex: Int, revisionInstruction: String) {
        val project = _activeProject.value ?: return
        viewModelScope.launch {
            _aiState.value = AiTaskState.Working("Regenerating Scene ${sceneIndex + 1} with locked characters...")
            aiService.regenerateSingleScene(
                project = project,
                sceneIndex = sceneIndex,
                instruction = revisionInstruction.ifBlank { "Improve pacing, camera angle, and natural character actions" }
            ).onSuccess { newScene ->
                mutateActiveProject { p ->
                    val updatedScenes = p.scenes.toMutableList().apply {
                        if (sceneIndex in indices) set(sceneIndex, newScene)
                    }
                    resyncAudioAndSubtitles(p.copy(scenes = updatedScenes), ensureSubtitles = false)
                }
                _aiState.value = AiTaskState.Success("Scene ${sceneIndex + 1} updated while keeping character identity locked.")
            }.onFailure { err ->
                _aiState.value = AiTaskState.Error(err.localizedMessage ?: "Could not regenerate scene.")
            }
        }
    }

    fun updateSceneText(sceneIndex: Int, title: String, description: String, location: String, durationSec: Float) {
        mutateActiveProject { p ->
            val updated = p.scenes.toMutableList()
            if (sceneIndex in updated.indices) {
                val s = updated[sceneIndex]
                updated[sceneIndex] = s.copy(
                    title = title,
                    visualDescription = description,
                    location = location,
                    durationSec = durationSec.coerceIn(1f, 120f)
                )
            }
            resyncAudioAndSubtitles(p.copy(scenes = updated), ensureSubtitles = false)
        }
    }

    fun generateImagePromptDirection(description: String, style: VisualStyle, aspectRatio: AspectRatioOption) {
        if (description.isBlank()) {
            _aiState.value = AiTaskState.Error("Enter a frame description first.")
            return
        }
        viewModelScope.launch {
            _aiState.value = AiTaskState.Working("Crafting character-consistent keyframe direction...")
            aiService.generateImageFrameDirection(description, style, aspectRatio)
                .onSuccess { direction ->
                    _imagePromptResult.value = direction
                    _aiState.value = AiTaskState.Success("Keyframe direction ready! Copy for local SDXL/Flux or attach a photo to your scene.")
                }
                .onFailure { err ->
                    _aiState.value = AiTaskState.Error(err.localizedMessage ?: "Prompt direction failed.")
                }
        }
    }

    // --- Real AI Editing Assistant ---

    fun runAiEditAssistant(instruction: String) {
        val project = _activeProject.value ?: run {
            _assistantState.value = AiTaskState.Error("Create or open a project first.")
            return
        }
        if (instruction.isBlank()) return
        viewModelScope.launch {
            _assistantState.value = AiTaskState.Working("Understanding edit instruction...")
            aiService.interpretEditInstruction(instruction, project)
                .onSuccess { result ->
                    if (result.commands.isEmpty()) {
                        _assistantState.value = AiTaskState.Error("I couldn't map that instruction to a timeline edit. Try: 'make it brighter', 'add upbeat music', 'add subtitles', or 'make it 9:16'.")
                    } else {
                        applyEditorCommands(result.commands)
                        _assistantState.value = AiTaskState.Success(result.explanation)
                    }
                }
                .onFailure { err ->
                    _assistantState.value = AiTaskState.Error(err.localizedMessage ?: "AI assistant request failed.")
                }
        }
    }

    private fun applyEditorCommands(commands: List<EditorActionCommand>) {
        viewModelScope.launch {
            commands.forEach { cmd ->
                when (cmd) {
                    is EditorActionCommand.TrimStart -> {
                        mutateActiveProject { p ->
                            if (p.scenes.isEmpty()) return@mutateActiveProject p
                            val scenes = p.scenes.toMutableList()
                            val first = scenes[0]
                            val newTrim = (first.trimStartSec + cmd.seconds).coerceIn(0f, (first.durationSec - 1f).coerceAtLeast(0f))
                            scenes[0] = first.copy(trimStartSec = newTrim)
                            p.copy(scenes = scenes)
                        }
                    }
                    is EditorActionCommand.AdjustBrightness -> {
                        mutateActiveProject { p ->
                            p.copy(scenes = p.scenes.map { it.copy(brightness = (it.brightness + cmd.delta).coerceIn(-0.5f, 0.5f)) })
                        }
                    }
                    is EditorActionCommand.AdjustContrast -> {
                        mutateActiveProject { p ->
                            p.copy(scenes = p.scenes.map { it.copy(contrast = (it.contrast + cmd.delta).coerceIn(0.5f, 2f)) })
                        }
                    }
                    is EditorActionCommand.AdjustSaturation -> {
                        mutateActiveProject { p ->
                            p.copy(scenes = p.scenes.map { it.copy(saturation = (it.saturation + cmd.delta).coerceIn(0f, 2f)) })
                        }
                    }
                    is EditorActionCommand.ApplyFilter -> {
                        mutateActiveProject { p ->
                            p.copy(scenes = p.scenes.map { it.copy(filter = cmd.filter) })
                        }
                    }
                    is EditorActionCommand.AddMusic -> {
                        addSoundPresetToTimeline(cmd.presetId, startSec = cmd.startSec)
                    }
                    is EditorActionCommand.AddSfx -> {
                        addSoundPresetToTimeline(cmd.presetId, startSec = cmd.startSec)
                    }
                    is EditorActionCommand.AutoSubtitles -> {
                        if (cmd.enable) autoGenerateSubtitles() else mutateActiveProject { it.copy(textOverlays = it.textOverlays.filterNot { c -> c.isSubtitle }) }
                    }
                    is EditorActionCommand.ResizeScene -> {
                        mutateActiveProject { p ->
                            val scenes = p.scenes.toMutableList()
                            if (cmd.sceneIndex in scenes.indices) {
                                val s = scenes[cmd.sceneIndex]
                                scenes[cmd.sceneIndex] = s.copy(durationSec = (s.durationSec + cmd.deltaSec).coerceIn(1.5f, 120f))
                            }
                            p.copy(scenes = scenes)
                        }
                    }
                    is EditorActionCommand.AdjustDialogueVolume -> {
                        mutateActiveProject { p ->
                            p.copy(audioClips = p.audioClips.map {
                                if (it.trackType == AudioTrackType.DIALOGUE || it.trackType == AudioTrackType.VOICEOVER) {
                                    it.copy(volume = cmd.volume)
                                } else it
                            })
                        }
                    }
                    is EditorActionCommand.SetTransition -> {
                        mutateActiveProject { p ->
                            val scenes = p.scenes.toMutableList()
                            if (cmd.sceneIndex in scenes.indices) {
                                scenes[cmd.sceneIndex] = scenes[cmd.sceneIndex].copy(transition = cmd.transition)
                            }
                            p.copy(scenes = scenes)
                        }
                    }
                    is EditorActionCommand.SetAspectRatio -> {
                        mutateActiveProject { it.copy(aspectRatio = cmd.aspectRatio) }
                    }
                    is EditorActionCommand.AddTextOverlay -> {
                        addTextOverlay(cmd.text, cmd.startSec, cmd.endSec, TextPosition.CENTER, isSubtitle = false)
                    }
                    is EditorActionCommand.SetSpeed -> {
                        mutateActiveProject { p ->
                            val scenes = p.scenes.toMutableList()
                            if (cmd.sceneIndex in scenes.indices) {
                                scenes[cmd.sceneIndex] = scenes[cmd.sceneIndex].copy(speed = cmd.speed.coerceIn(0.5f, 2f))
                            }
                            p.copy(scenes = scenes)
                        }
                    }
                }
            }
        }
    }

    // --- Multitrack Video Editing Operations ---

    fun selectScene(index: Int) {
        val project = _activeProject.value ?: return
        if (index in project.scenes.indices) {
            _selectedSceneIndex.value = index
            val starts = project.sceneStartTimes()
            _playheadSec.value = starts[index]
        }
    }

    fun seekTo(sec: Float) {
        val maxDur = _activeProject.value?.totalDurationSec ?: 0f
        _playheadSec.value = sec.coerceIn(0f, maxDur)
        val project = _activeProject.value ?: return
        val starts = project.sceneStartTimes()
        val found = project.scenes.indices.lastOrNull { _playheadSec.value >= starts[it] } ?: 0
        _selectedSceneIndex.value = found
    }

    fun togglePlayback() {
        if (_isPlaying.value) stopPlayback() else startPlayback()
    }

    private fun startPlayback() {
        val project = _activeProject.value ?: return
        if (project.totalDurationSec <= 0f) return
        stopStandalonePreview()
        _isPlaying.value = true
        if (_playheadSec.value >= project.totalDurationSec - 0.1f) {
            _playheadSec.value = 0f
        }
        syncPreviewAudioForPosition(project, _playheadSec.value)
        playbackJob?.cancel()
        playbackJob = viewModelScope.launch {
            val tickMs = 50L
            while (_isPlaying.value) {
                delay(tickMs)
                val next = _playheadSec.value + (tickMs / 1000f)
                val total = _activeProject.value?.totalDurationSec ?: 0f
                if (next >= total) {
                    _playheadSec.value = total
                    stopPlayback()
                    break
                } else {
                    _playheadSec.value = next
                    val p = _activeProject.value
                    if (p != null) {
                        val starts = p.sceneStartTimes()
                        val idx = p.scenes.indices.lastOrNull { next >= starts[it] } ?: 0
                        if (_selectedSceneIndex.value != idx) _selectedSceneIndex.value = idx
                        syncPreviewAudioForPosition(p, next)
                    }
                }
            }
        }
    }

    fun stopPlayback() {
        _isPlaying.value = false
        playbackJob?.cancel()
        releaseAllPreviewPlayers()
        stopStandalonePreview()
    }

    private fun releaseAllPreviewPlayers() {
        activePreviewPlayers.values.forEach { mp ->
            runCatching {
                if (mp.isPlaying) mp.stop()
                mp.release()
            }
        }
        activePreviewPlayers.clear()
    }

    private fun stopStandalonePreview() {
        runCatching {
            standalonePreviewPlayer?.let {
                if (it.isPlaying) it.stop()
                it.release()
            }
        }
        standalonePreviewPlayer = null
    }

    private fun syncPreviewAudioForPosition(project: VideoProject, posSec: Float) {
        val eligible = project.audioClips.filter { clip ->
            !clip.muted &&
                clip.filePath != null &&
                posSec >= clip.startSec &&
                posSec < (clip.startSec + clip.durationSec) &&
                File(clip.filePath).exists()
        }
        val activeIds = eligible.map { it.id }.toSet()

        // Stop clips that ended or were muted/deleted
        val toRemove = activePreviewPlayers.keys.filter { it !in activeIds }
        toRemove.forEach { id ->
            activePreviewPlayers.remove(id)?.let { mp ->
                runCatching {
                    if (mp.isPlaying) mp.stop()
                    mp.release()
                }
            }
        }

        // Duck music smoothly when dialogue or voiceover is active
        val hasActiveSpeech = eligible.any {
            it.trackType == AudioTrackType.DIALOGUE || it.trackType == AudioTrackType.VOICEOVER
        }

        eligible.forEach { clip ->
            val targetVol = if (hasActiveSpeech && clip.trackType == AudioTrackType.MUSIC && clip.autoDuck) {
                (clip.volume * 0.28f).coerceIn(0f, 1f)
            } else {
                clip.volume.coerceIn(0f, 1f)
            }

            val existing = activePreviewPlayers[clip.id]
            if (existing != null) {
                runCatching { existing.setVolume(targetVol, targetVol) }
                return@forEach
            }

            val file = File(clip.filePath ?: return@forEach)
            runCatching {
                val mp = MediaPlayer().apply {
                    setDataSource(file.absolutePath)
                    isLooping = clip.trackType == AudioTrackType.MUSIC
                    setVolume(targetVol, targetVol)
                    prepare()
                    val safeDur = duration.coerceAtLeast(1)
                    val rawOffsetMs = ((posSec - clip.startSec) * 1000f).toInt().coerceAtLeast(0)
                    val seekMs = if (isLooping) rawOffsetMs % safeDur else rawOffsetMs.coerceAtMost(safeDur - 1)
                    if (isLooping || rawOffsetMs < safeDur - 80) {
                        seekTo(seekMs)
                        start()
                    } else {
                        release()
                        return@runCatching
                    }
                }
                activePreviewPlayers[clip.id] = mp
            }
        }
    }

    fun splitSelectedSceneAtPlayhead() {
        val project = _activeProject.value ?: return
        val idx = _selectedSceneIndex.value.coerceIn(0, (project.scenes.size - 1).coerceAtLeast(0))
        if (project.scenes.isEmpty()) return
        val starts = project.sceneStartTimes()
        val scene = project.scenes[idx]
        val local = _playheadSec.value - starts[idx]
        val splitPoint = if (local > 1f && local < scene.effectiveDurationSec - 1f) {
            local * scene.speed
        } else {
            scene.durationSec / 2f
        }
        if (scene.durationSec < 2.5f) {
            postToast("Scene is too short to split.")
            return
        }
        val partA = scene.copy(durationSec = splitPoint)
        val partB = scene.copy(
            id = UUID.randomUUID().toString(),
            title = "${scene.title} (B)",
            trimStartSec = scene.trimStartSec + splitPoint,
            durationSec = (scene.durationSec - splitPoint).coerceAtLeast(1.2f)
        )
        mutateActiveProject { p ->
            val list = p.scenes.toMutableList()
            list.removeAt(idx)
            list.add(idx, partA)
            list.add(idx + 1, partB)
            val renumbered = list.mapIndexed { i, sc -> sc.copy(sceneNumber = i + 1) }
            resyncAudioAndSubtitles(p.copy(scenes = renumbered), ensureSubtitles = false)
        }
        postToast("Clip split into two scenes")
    }

    fun duplicateSelectedScene() {
        val project = _activeProject.value ?: return
        val idx = _selectedSceneIndex.value
        if (idx !in project.scenes.indices) return
        val copy = project.scenes[idx].copy(id = UUID.randomUUID().toString(), title = "${project.scenes[idx].title} (Copy)")
        mutateActiveProject { p ->
            val list = p.scenes.toMutableList()
            list.add(idx + 1, copy)
            resyncAudioAndSubtitles(
                p.copy(scenes = list.mapIndexed { i, sc -> sc.copy(sceneNumber = i + 1) }),
                ensureSubtitles = false
            )
        }
        _selectedSceneIndex.value = idx + 1
    }

    fun deleteSelectedScene() {
        val project = _activeProject.value ?: return
        if (project.scenes.size <= 1) {
            postToast("Project needs at least one scene.")
            return
        }
        val idx = _selectedSceneIndex.value
        if (idx !in project.scenes.indices) return
        mutateActiveProject { p ->
            val list = p.scenes.toMutableList().apply { removeAt(idx) }
            resyncAudioAndSubtitles(
                p.copy(scenes = list.mapIndexed { i, sc -> sc.copy(sceneNumber = i + 1) }),
                ensureSubtitles = false
            )
        }
        _selectedSceneIndex.value = (idx - 1).coerceAtLeast(0)
    }

    fun moveSelectedScene(delta: Int) {
        moveSceneAt(_selectedSceneIndex.value, delta)
    }

    fun moveSceneAt(fromIndex: Int, delta: Int) {
        val project = _activeProject.value ?: return
        val to = fromIndex + delta
        if (fromIndex !in project.scenes.indices || to !in project.scenes.indices) return
        mutateActiveProject { p ->
            val list = p.scenes.toMutableList()
            val item = list.removeAt(fromIndex)
            list.add(to, item)
            resyncAudioAndSubtitles(
                p.copy(scenes = list.mapIndexed { i, sc -> sc.copy(sceneNumber = i + 1) }),
                ensureSubtitles = false
            )
        }
        _selectedSceneIndex.value = to
    }

    fun addBlankScene() {
        mutateActiveProject { p ->
            val nextNum = p.scenes.size + 1
            val newScene = SceneClip(
                sceneNumber = nextNum,
                title = "Scene $nextNum",
                visualDescription = "Describe this shot or attach media from your gallery.",
                location = "New Location",
                durationSec = 5f,
                accentColorHex = listOf(0xFF0E7490, 0xFF7C3AED, 0xFFB45309, 0xFF047857)[nextNum % 4]
            )
            p.copy(scenes = p.scenes + newScene)
        }
        _selectedSceneIndex.value = (_activeProject.value?.scenes?.size ?: 1) - 1
    }

    fun updateSelectedScene(transform: (SceneClip) -> SceneClip) {
        val idx = _selectedSceneIndex.value
        mutateActiveProject { p ->
            if (idx !in p.scenes.indices) return@mutateActiveProject p
            val list = p.scenes.toMutableList()
            list[idx] = transform(list[idx])
            p.copy(scenes = list)
        }
    }

    fun setProjectAspectRatio(ratio: AspectRatioOption) {
        mutateActiveProject { it.copy(aspectRatio = ratio) }
    }

    fun addTextOverlay(
        text: String,
        startSec: Float = _playheadSec.value,
        endSec: Float = _playheadSec.value + 3f,
        position: TextPosition = TextPosition.BOTTOM,
        isSubtitle: Boolean = false
    ) {
        if (text.isBlank()) return
        mutateActiveProject { p ->
            p.copy(
                textOverlays = p.textOverlays + TextOverlayCue(
                    text = text.trim(),
                    startSec = startSec.coerceAtLeast(0f),
                    endSec = endSec.coerceAtLeast(startSec + 0.8f),
                    position = position,
                    isSubtitle = isSubtitle
                )
            )
        }
        postToast(if (isSubtitle) "Subtitle added" else "Text overlay added")
    }

    fun deleteTextOverlay(id: String) {
        mutateActiveProject { p ->
            p.copy(textOverlays = p.textOverlays.filterNot { it.id == id })
        }
    }

    fun autoGenerateSubtitles() {
        val project = _activeProject.value ?: return
        val newSubs = mutableListOf<TextOverlayCue>()
        var cursor = 0f
        project.scenes.forEach { scene ->
            if (scene.dialogues.isNotEmpty()) {
                scene.dialogues.forEach { d ->
                    newSubs.add(
                        TextOverlayCue(
                            text = "${d.speaker}: ${d.text}",
                            startSec = cursor + d.startSec,
                            endSec = cursor + d.endSec.coerceAtMost(scene.effectiveDurationSec),
                            position = TextPosition.BOTTOM,
                            isSubtitle = true
                        )
                    )
                }
            } else {
                newSubs.add(
                    TextOverlayCue(
                        text = scene.title,
                        startSec = cursor + 0.2f,
                        endSec = cursor + scene.effectiveDurationSec - 0.2f,
                        position = TextPosition.BOTTOM,
                        isSubtitle = true
                    )
                )
            }
            cursor += scene.effectiveDurationSec
        }
        mutateActiveProject { p ->
            p.copy(textOverlays = p.textOverlays.filterNot { it.isSubtitle } + newSubs)
        }
        postToast("Auto-generated ${newSubs.size} timed subtitles")
    }

    // --- Audio, Voice TTS, Recording & Media Import ---

    fun addSoundPresetToTimeline(presetId: String, startSec: Float = _playheadSec.value) {
        val preset = defaultSoundPresets().firstOrNull { it.id == presetId } ?: return
        viewModelScope.launch {
            val file = ProceduralAudioEngine.generatePresetWav(appContext, preset.id, preset.durationSec)
            if (_activeProject.value == null) {
                createBlankProject("Audio Studio Project")
            }
            mutateActiveProject { p ->
                p.copy(
                    audioClips = p.audioClips + AudioClip(
                        title = preset.title,
                        trackType = preset.category,
                        startSec = startSec.coerceAtLeast(0f),
                        durationSec = preset.durationSec,
                        filePath = file.absolutePath,
                        volume = if (preset.category == AudioTrackType.MUSIC) 0.5f else 0.85f,
                        autoDuck = preset.category == AudioTrackType.MUSIC,
                        presetId = preset.id
                    )
                )
            }
            postToast("Added \"${preset.title}\" WAV to timeline")
        }
    }

    fun previewSoundPreset(presetId: String) {
        val preset = defaultSoundPresets().firstOrNull { it.id == presetId } ?: return
        viewModelScope.launch {
            val file = ProceduralAudioEngine.generatePresetWav(appContext, preset.id, preset.durationSec.coerceAtMost(8f))
            playAudioFile(file.absolutePath)
            postToast("Playing ${preset.title}")
        }
    }

    fun playAudioFile(path: String) {
        runCatching {
            stopPlayback()
            standalonePreviewPlayer = MediaPlayer().apply {
                setDataSource(path)
                setOnCompletionListener { stopStandalonePreview() }
                prepare()
                start()
            }
        }.onFailure {
            postToast("Could not play audio file.")
        }
    }

    fun previewVoicePreset(text: String, preset: VoicePreset) {
        viewModelScope.launch {
            voiceEngine.speakPreview(text.ifBlank { "Good morning class! Welcome to OrivexCreative Studio." }, preset)
                .onSuccess { note -> postToast(note) }
                .onFailure { err -> postToast(err.localizedMessage ?: "TTS unavailable") }
        }
    }

    fun synthesizeVoiceToTimeline(text: String, preset: VoicePreset, startSec: Float = _playheadSec.value) {
        if (text.isBlank()) {
            postToast("Enter dialogue text to synthesize.")
            return
        }
        viewModelScope.launch {
            postToast("Synthesizing WAV voiceover...")
            voiceEngine.synthesizeToWav(text, preset, "tts_${preset.id}")
                .onSuccess { file ->
                    val actualDuration = AudioDecoder.getAudioDurationSec(file)
                        ?: (text.split(" ").size * 0.48f).coerceIn(1.5f, 45f)
                    if (_activeProject.value == null) createBlankProject("Voiceover Project")
                    mutateActiveProject { p ->
                        p.copy(
                            audioClips = p.audioClips + AudioClip(
                                title = "${preset.name.substringBefore(" ")}: ${text.take(20)}",
                                trackType = AudioTrackType.DIALOGUE,
                                startSec = startSec.coerceAtLeast(0f),
                                durationSec = actualDuration.coerceIn(0.6f, 60f),
                                filePath = file.absolutePath,
                                volume = 1.0f,
                                autoDuck = false
                            )
                        )
                    }
                    // Also add to media library for reuse
                    repository.addMediaItem(
                        MediaLibraryItem(
                            name = "TTS · ${text.take(24)}",
                            uriOrPath = file.absolutePath,
                            type = "audio",
                            sizeBytes = file.length()
                        )
                    )
                    postToast("Voiceover WAV added to Dialogue track")
                }
                .onFailure { err ->
                    postToast(err.localizedMessage ?: "TTS synthesis failed")
                }
        }
    }

    fun synthesizeAllDialogueLines() {
        val project = _activeProject.value ?: return
        viewModelScope.launch {
            val (updatedProject, count) = synthesizeMissingDialogueInternal(project)
            if (count > 0) {
                mutateActiveProject { updatedProject }
                postToast("Generated $count character-matched voice WAV clips!")
            } else {
                val hasExisting = project.audioClips.any { it.sourceDialogueId != null }
                if (hasExisting) {
                    postToast("All dialogue lines already have synthesized voice clips.")
                } else {
                    postToast("No dialogue lines synthesized. Check device TTS voice packs in Settings.")
                }
            }
        }
    }

    private suspend fun synthesizeMissingDialogueInternal(
        project: VideoProject,
        onLineProgress: ((String) -> Unit)? = null
    ): Pair<VideoProject, Int> {
        val existingIds = project.audioClips.mapNotNull { it.sourceDialogueId }.toSet()
        val existingFiles = project.audioClips.mapNotNull { it.filePath }.toSet()
        val starts = project.sceneStartTimes()
        val addedClips = mutableListOf<AudioClip>()
        val updatedScenes = project.scenes.toMutableList()
        var count = 0

        project.scenes.forEachIndexed { idx, scene ->
            val sceneStart = starts[idx]
            val updatedDialogues = scene.dialogues.toMutableList()
            scene.dialogues.forEachIndexed { dIdx, d ->
                val alreadyExists = d.id in existingIds || (d.audioPath != null && d.audioPath in existingFiles && File(d.audioPath).exists())
                if (alreadyExists || d.text.isBlank()) return@forEachIndexed
                onLineProgress?.invoke("Synthesizing voice for ${d.speaker} (Scene ${scene.sceneNumber})...")
                val matchedPreset = matchVoicePresetForCharacter(
                    speakerName = d.speaker,
                    characters = project.characters,
                    fallbackLanguage = project.language,
                    emotion = d.emotion
                )
                val res = voiceEngine.synthesizeToWav(d.text, matchedPreset, "dlg_s${scene.sceneNumber}")
                res.getOrNull()?.let { file ->
                    val measuredDur = AudioDecoder.getAudioDurationSec(file)
                        ?: (d.endSec - d.startSec).coerceAtLeast(1.5f)
                    updatedDialogues[dIdx] = d.copy(audioPath = file.absolutePath)
                    addedClips.add(
                        AudioClip(
                            title = "${d.speaker}: ${d.text.take(18)}",
                            trackType = AudioTrackType.DIALOGUE,
                            startSec = sceneStart + d.startSec,
                            durationSec = measuredDur.coerceAtLeast(0.6f),
                            filePath = file.absolutePath,
                            volume = 1.0f,
                            autoDuck = false,
                            sourceDialogueId = d.id
                        )
                    )
                    count++
                }
            }
            updatedScenes[idx] = scene.copy(dialogues = updatedDialogues)
        }

        val updated = project.copy(
            scenes = updatedScenes,
            audioClips = project.audioClips + addedClips
        )
        return updated to count
    }

    fun toggleVoiceoverRecording() {
        if (_isRecordingVoiceover.value) {
            val recorded = voiceRecorder.stopRecording()
            _isRecordingVoiceover.value = false
            if (recorded != null) {
                val (file, durationSec) = recorded
                if (_activeProject.value == null) createBlankProject("Voiceover Project")
                mutateActiveProject { p ->
                    p.copy(
                        audioClips = p.audioClips + AudioClip(
                            title = "Mic Voiceover (${durationSec.toInt()}s)",
                            trackType = AudioTrackType.VOICEOVER,
                            startSec = _playheadSec.value,
                            durationSec = durationSec,
                            filePath = file.absolutePath,
                            volume = 1.0f
                        )
                    )
                }
                viewModelScope.launch {
                    repository.addMediaItem(
                        MediaLibraryItem(
                            name = "Voiceover ${file.name}",
                            uriOrPath = file.absolutePath,
                            type = "audio",
                            durationMs = (durationSec * 1000).toLong(),
                            sizeBytes = file.length()
                        )
                    )
                }
                postToast("Recorded ${durationSec.toInt()}s voiceover!")
            } else {
                postToast("Recording discarded (too short).")
            }
        } else {
            voiceRecorder.startRecording()
                .onSuccess {
                    _isRecordingVoiceover.value = true
                    postToast("Recording voiceover... tap stop when done.")
                }
                .onFailure { err ->
                    postToast(err.localizedMessage ?: "Microphone recording failed.")
                }
        }
    }

    fun updateAudioClip(id: String, transform: (AudioClip) -> AudioClip) {
        mutateActiveProject { p ->
            p.copy(audioClips = p.audioClips.map { if (it.id == id) transform(it) else it })
        }
    }

    fun deleteAudioClip(id: String) {
        mutateActiveProject { p ->
            p.copy(audioClips = p.audioClips.filterNot { it.id == id })
        }
    }

    fun importMediaUri(uri: Uri, typeHint: String? = null, attachToSelectedScene: Boolean = false) {
        viewModelScope.launch(Dispatchers.IO) {
            runCatching {
                val resolver = appContext.contentResolver
                val mime = resolver.getType(uri) ?: ""
                val isVideo = typeHint == "video" || mime.startsWith("video/")
                val isAudio = typeHint == "audio" || mime.startsWith("audio/")
                val ext = when {
                    isVideo -> "mp4"
                    isAudio -> "m4a"
                    else -> "jpg"
                }
                val folder = File(appContext.filesDir, if (isAudio) "audio" else "media").apply { mkdirs() }
                val dest = File(folder, "imp_${UUID.randomUUID().toString().take(8)}.$ext")
                resolver.openInputStream(uri)?.use { input ->
                    FileOutputStream(dest).use { output -> input.copyTo(output) }
                }
                val displayName = queryDisplayName(uri) ?: dest.name
                val durationMs = if (isVideo || isAudio) {
                    runCatching {
                        val r = MediaMetadataRetriever()
                        r.setDataSource(dest.absolutePath)
                        val d = r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
                        r.release()
                        d
                    }.getOrDefault(0L)
                } else 0L

                val itemType = when {
                    isVideo -> "video"
                    isAudio -> "audio"
                    else -> "image"
                }
                repository.addMediaItem(
                    MediaLibraryItem(
                        name = displayName,
                        uriOrPath = dest.absolutePath,
                        type = itemType,
                        durationMs = durationMs,
                        sizeBytes = dest.length()
                    )
                )

                withContext(Dispatchers.Main) {
                    if (attachToSelectedScene && !isAudio) {
                        if (_activeProject.value == null) createBlankProject("Imported Media Edit")
                        updateSelectedScene { scene ->
                            scene.copy(
                                mediaPath = dest.absolutePath,
                                mediaIsVideo = isVideo,
                                durationSec = if (isVideo && durationMs > 1000L) (durationMs / 1000f).coerceIn(1f, 120f) else scene.durationSec
                            )
                        }
                        postToast("Attached \"$displayName\" to Scene ${_selectedSceneIndex.value + 1}")
                    } else if (isAudio && attachToSelectedScene) {
                        if (_activeProject.value == null) createBlankProject("Imported Audio Edit")
                        mutateActiveProject { p ->
                            p.copy(
                                audioClips = p.audioClips + AudioClip(
                                    title = displayName.take(26),
                                    trackType = AudioTrackType.MUSIC,
                                    startSec = _playheadSec.value,
                                    durationSec = if (durationMs > 500L) durationMs / 1000f else 10f,
                                    filePath = dest.absolutePath,
                                    volume = 0.7f
                                )
                            )
                        }
                        postToast("Imported audio \"$displayName\" to timeline")
                    } else {
                        postToast("Imported \"$displayName\" to Media Library")
                    }
                    refreshStorageUsage()
                }
            }.onFailure { err ->
                withContext(Dispatchers.Main) {
                    postToast("Import failed: ${err.localizedMessage}")
                }
            }
        }
    }

    fun attachLibraryItemToScene(item: MediaLibraryItem) {
        if (_activeProject.value == null) createBlankProject("Media Edit")
        if (item.type == "audio") {
            mutateActiveProject { p ->
                p.copy(
                    audioClips = p.audioClips + AudioClip(
                        title = item.name.take(24),
                        trackType = AudioTrackType.MUSIC,
                        startSec = _playheadSec.value,
                        durationSec = if (item.durationMs > 500L) item.durationMs / 1000f else 8f,
                        filePath = item.uriOrPath,
                        volume = 0.7f
                    )
                )
            }
            postToast("Added audio to timeline")
        } else {
            updateSelectedScene { scene ->
                scene.copy(
                    mediaPath = item.uriOrPath,
                    mediaIsVideo = item.type == "video"
                )
            }
            postToast("Attached to Scene ${_selectedSceneIndex.value + 1}")
        }
        navigateTo(AppDestination.EDITOR)
    }

    fun deleteMediaItem(item: MediaLibraryItem) {
        viewModelScope.launch {
            runCatching { File(item.uriOrPath).delete() }
            repository.deleteMediaItem(item.id)
            refreshStorageUsage()
            postToast("Removed \"${item.name}\"")
        }
    }

    // --- Real On-Device MP4 Export Engine ---

    fun startExport(
        aspectRatio: AspectRatioOption,
        quality: ExportQuality,
        burnSubtitles: Boolean,
        includeAudio: Boolean
    ) {
        val project = _activeProject.value ?: run {
            _exportState.value = ExportUiState(error = "Open or generate a project before exporting.")
            return
        }
        if (project.scenes.isEmpty()) {
            _exportState.value = ExportUiState(error = "Project has no scenes to export.")
            return
        }
        stopPlayback()
        exportJob?.cancel()
        exportJob = viewModelScope.launch {
            _exportState.value = ExportUiState(
                isExporting = true,
                progress = RenderProgress(0.02f, "Preparing H.264 encoder...", 0, 1)
            )
            try {
                val syncedProject = resyncAudioAndSubtitles(project, ensureSubtitles = burnSubtitles)
                val fps = if (preferences.value.lowResourceMode) 12 else 16
                val result = VideoRenderEngine.exportProjectToMp4(
                    context = appContext,
                    project = syncedProject,
                    config = RenderConfig(
                        aspectRatio = aspectRatio,
                        quality = quality,
                        fps = fps,
                        burnSubtitles = burnSubtitles,
                        includeAudio = includeAudio
                    ),
                    onProgress = { progress ->
                        _exportState.update { it.copy(progress = progress) }
                    }
                )
                repository.addExportRecord(
                    ExportHistoryItem(
                        projectId = project.id,
                        projectTitle = project.title,
                        filePath = result.file.absolutePath,
                        aspectRatio = aspectRatio.id,
                        quality = quality.id,
                        durationSec = result.durationSec,
                        sizeBytes = result.sizeBytes,
                        hasAudio = result.hasAudioTrack
                    )
                )
                _activeProject.value = project.copy(lastExportPath = result.file.absolutePath)
                persistProject(_activeProject.value!!)
                refreshStorageUsage()
                _exportState.value = ExportUiState(
                    isExporting = false,
                    progress = RenderProgress(1f, "Export complete!", 1, 1),
                    lastResult = result
                )
                postToast("MP4 rendered (${HardwareDetector.formatBytes(result.sizeBytes)})!")
            } catch (e: kotlinx.coroutines.CancellationException) {
                _exportState.value = ExportUiState(error = "Export cancelled.")
            } catch (e: Exception) {
                _exportState.value = ExportUiState(error = e.localizedMessage ?: "Export failed on this device codec.")
            }
        }
    }

    fun cancelExport() {
        exportJob?.cancel()
    }

    fun saveExportToGallery(filePath: String, title: String) {
        viewModelScope.launch {
            val file = File(filePath)
            if (!file.exists()) {
                postToast("Export file not found on disk.")
                return@launch
            }
            VideoRenderEngine.saveToGallery(appContext, file, title)
                .onSuccess { postToast("Saved to Movies/OrivexCreative Studio in your Gallery!") }
                .onFailure { err -> postToast("Gallery save failed: ${err.localizedMessage}") }
        }
    }

    fun shareExport(filePath: String, targetPackage: String? = null) {
        val file = File(filePath)
        if (!file.exists()) {
            postToast("Export file missing.")
            return
        }
        VideoRenderEngine.shareExportedVideo(appContext, file, targetPackage)
    }

    fun deleteExport(item: ExportHistoryItem) {
        viewModelScope.launch {
            runCatching { File(item.filePath).delete() }
            repository.deleteExportRecord(item.id)
            refreshStorageUsage()
            postToast("Deleted exported file")
        }
    }

    // --- End-to-End Video Generation Pipeline & Provider Adapters ---

    fun selectVideoProvider(providerId: String) {
        viewModelScope.launch { preferencesManager.setVideoProviderId(providerId) }
    }

    fun setGenerationMode(mode: VideoGenerationMode) {
        viewModelScope.launch { preferencesManager.setGenerationMode(mode.id) }
    }

    fun setSelfHostedServerUrl(url: String) {
        viewModelScope.launch { preferencesManager.setSelfHostedServerUrl(url) }
    }

    fun testVideoProviderConnection(providerId: String, serverUrlOverride: String? = null) {
        val url = (serverUrlOverride ?: preferences.value.selfHostedServerUrl).trim()
        val provider = providerRegistry.byId(providerId)
        viewModelScope.launch {
            if (provider.info.requiresServer && url.isNotBlank()) {
                preferencesManager.setSelfHostedServerUrl(url)
            }
            _providerHealthState.value = ProviderHealthState(isChecking = true, providerId = providerId)
            val result = provider.checkAvailability(url)
            _providerHealthState.value = ProviderHealthState(
                isChecking = false,
                providerId = providerId,
                availability = result
            )
            postToast("${provider.info.shortLabel}: ${result.statusLabel}")
        }
    }

    fun clearPipelineState() {
        _videoPipelineState.update { it.copy(error = null, lastSummary = null) }
    }

    fun cancelVideoPipeline() {
        pipelineJob?.cancel()
    }

    fun generateSingleSceneClip(
        sceneIndex: Int,
        providerId: String,
        mode: VideoGenerationMode
    ) {
        val project = _activeProject.value ?: return
        if (sceneIndex !in project.scenes.indices) return
        val provider = providerRegistry.byId(providerId)
        val serverUrl = preferences.value.selfHostedServerUrl
        val scene = project.scenes[sceneIndex]

        pipelineJob?.cancel()
        pipelineJob = viewModelScope.launch {
            // Mark generating
            updateSceneAt(sceneIndex) {
                it.copy(
                    generationStatus = SceneGenerationStatus.GENERATING,
                    generationProviderId = providerId,
                    generationError = null
                )
            }
            _videoPipelineState.value = VideoPipelineState(
                isRunning = true,
                activeSceneIndex = sceneIndex,
                stageLabel = "Preparing Scene ${scene.sceneNumber} (${provider.info.shortLabel})...",
                overallProgress = 0.1f
            )

            val request = SceneGenerationRequest(
                project = _activeProject.value ?: project,
                scene = scene,
                characters = project.characters,
                mode = mode,
                aspectRatio = project.aspectRatio,
                quality = ExportQuality.fromId(preferences.value.defaultQuality),
                serverUrl = serverUrl,
                seed = scene.characterSeed,
                referenceImagePath = scene.referenceImagePath ?: scene.mediaPath?.takeIf { !scene.mediaIsVideo }
            )

            val res = provider.generateSceneClip(request) { frac, note ->
                _videoPipelineState.update {
                    it.copy(overallProgress = frac.coerceIn(0f, 1f), stageLabel = note)
                }
            }

            res.onSuccess { asset ->
                updateSceneAt(sceneIndex) {
                    it.copy(
                        mediaPath = asset.mediaPath ?: it.mediaPath,
                        mediaIsVideo = if (asset.mediaPath != null) asset.isVideo else it.mediaIsVideo,
                        generationStatus = asset.status,
                        generationProviderId = asset.providerId,
                        generationError = null,
                        characterSeed = asset.characterSeed
                    )
                }
                _videoPipelineState.value = VideoPipelineState(
                    isRunning = false,
                    overallProgress = 1f,
                    lastSummary = "Scene ${scene.sceneNumber}: ${asset.summaryNote}"
                )
                postToast("Scene ${scene.sceneNumber} ready (${asset.status.label})")
            }.onFailure { err ->
                val msg = err.localizedMessage ?: "Scene generation failed."
                updateSceneAt(sceneIndex) {
                    it.copy(
                        generationStatus = SceneGenerationStatus.FAILED,
                        generationProviderId = providerId,
                        generationError = msg
                    )
                }
                _videoPipelineState.value = VideoPipelineState(
                    isRunning = false,
                    error = "Scene ${scene.sceneNumber}: $msg"
                )
                postToast("Scene ${scene.sceneNumber} failed")
            }
        }
    }

    /**
     * Full end-to-end playable video pipeline:
     * 1) Synthesizes missing character-matched dialogue TTS WAVs
     * 2) Ensures background music & SFX WAV beds exist (auto-ducked under speech)
     * 3) Ensures timed subtitles exist for dialogue lines
     * 4) Generates/prepares every scene through the chosen modular VideoGenerationProvider
     * 5) Encodes & muxes one continuous playable H.264/AAC MP4 ready for preview, gallery save & sharing
     */
    fun generateFullVideo(
        providerId: String,
        mode: VideoGenerationMode,
        aspectRatio: AspectRatioOption,
        quality: ExportQuality,
        forceRegenerateScenes: Boolean = false
    ) {
        val initialProject = _activeProject.value ?: run {
            _videoPipelineState.value = VideoPipelineState(error = "Generate or open a storyboard project first.")
            return
        }
        if (initialProject.scenes.isEmpty()) {
            _videoPipelineState.value = VideoPipelineState(error = "Add at least one scene before generating video.")
            return
        }

        val provider = providerRegistry.byId(providerId)
        val serverUrl = preferences.value.selfHostedServerUrl

        stopPlayback()
        pipelineJob?.cancel()
        pipelineJob = viewModelScope.launch {
            try {
                // Step 0: Honest reachability check before running remote self-hosted provider
                if (provider.info.requiresServer) {
                    _videoPipelineState.value = VideoPipelineState(
                        isRunning = true,
                        stageLabel = "Checking open-source server connection...",
                        overallProgress = 0.03f
                    )
                    val health = provider.checkAvailability(serverUrl)
                    _providerHealthState.value = ProviderHealthState(false, providerId, health)
                    if (!health.isAvailable) {
                        _videoPipelineState.value = VideoPipelineState(
                            isRunning = false,
                            error = "${health.statusLabel}: ${health.detail} Switch to Local Motion (Offline, Free) to render immediately on-device."
                        )
                        return@launch
                    }
                }

                // Step 1: Synthesize missing dialogue voices matched per character
                _videoPipelineState.value = VideoPipelineState(
                    isRunning = true,
                    stageLabel = "Preparing character-matched dialogue voices...",
                    overallProgress = 0.06f
                )
                val (voiceHydrated, newVoiceCount) = synthesizeMissingDialogueInternal(initialProject) { note ->
                    _videoPipelineState.update { it.copy(stageLabel = note) }
                }

                // Step 2: Ensure background music bed & any missing preset SFX WAVs exist offline
                var working = voiceHydrated
                val hydratedExistingClips = working.audioClips.map { clip ->
                    val presetId = clip.presetId
                    val path = clip.filePath
                    val needsSynth = presetId != null && (path.isNullOrBlank() || !File(path).exists())
                    if (needsSynth) {
                        val wavDur = if (clip.trackType == AudioTrackType.MUSIC) {
                            working.totalDurationSec.coerceIn(6f, 20f)
                        } else {
                            clip.durationSec.coerceIn(0.6f, 20f)
                        }
                        val file = ProceduralAudioEngine.generatePresetWav(appContext, presetId, wavDur)
                        val timelineDur = if (clip.trackType == AudioTrackType.MUSIC) {
                            working.totalDurationSec.coerceAtLeast(clip.durationSec)
                        } else {
                            clip.durationSec
                        }
                        clip.copy(filePath = file.absolutePath, durationSec = timelineDur)
                    } else if (clip.trackType == AudioTrackType.MUSIC && clip.presetId != null) {
                        clip.copy(durationSec = maxOf(clip.durationSec, working.totalDurationSec))
                    } else {
                        clip
                    }
                }
                working = working.copy(audioClips = hydratedExistingClips)

                val hasMusic = working.audioClips.any {
                    it.trackType == AudioTrackType.MUSIC && it.filePath != null && File(it.filePath).exists()
                }
                if (!hasMusic) {
                    _videoPipelineState.update {
                        it.copy(stageLabel = "Synthesizing royalty-free background music bed...", overallProgress = 0.16f)
                    }
                    val musicPresetId = suggestMusicPresetForProject(working)
                    val musicWavDur = working.totalDurationSec.coerceIn(6f, 20f)
                    val musicFile = ProceduralAudioEngine.generatePresetWav(appContext, musicPresetId, musicWavDur)
                    val musicTitle = defaultSoundPresets().firstOrNull { it.id == musicPresetId }?.title ?: "Background Music"
                    working = working.copy(
                        audioClips = working.audioClips + AudioClip(
                            title = musicTitle,
                            trackType = AudioTrackType.MUSIC,
                            startSec = 0f,
                            durationSec = working.totalDurationSec.coerceAtLeast(6f),
                            filePath = musicFile.absolutePath,
                            volume = 0.42f,
                            autoDuck = true,
                            presetId = musicPresetId
                        )
                    )
                }

                // Step 3: Resync dialogue audio timestamps and ensure timed subtitles exist
                working = resyncAudioAndSubtitles(working, ensureSubtitles = true)

                // Save hydrated audio & subtitles immediately
                working = working.copy(aspectRatio = aspectRatio)
                setActiveProject(working, resetHistory = false)
                persistProject(working)

                // Step 4: Generate each scene via the selected modular provider adapter
                val sceneCount = working.scenes.size
                val updatedScenes = working.scenes.toMutableList()
                val projectSeed = kotlin.math.abs(working.id.hashCode().toLong() * 31L + 7919L)

                for (i in 0 until sceneCount) {
                    val scene = updatedScenes[i]
                    val baseProgress = 0.20f + 0.35f * (i.toFloat() / sceneCount)
                    val slice = 0.35f / sceneCount

                    val alreadyReadyForProvider = !forceRegenerateScenes &&
                        scene.generationStatus == SceneGenerationStatus.READY_VIDEO &&
                        scene.generationProviderId == providerId &&
                        !scene.mediaPath.isNullOrBlank() &&
                        File(scene.mediaPath).exists()
                    if (alreadyReadyForProvider) {
                        _videoPipelineState.update {
                            it.copy(
                                activeSceneIndex = i,
                                stageLabel = "Reusing ready Scene ${scene.sceneNumber} clip...",
                                overallProgress = (baseProgress + slice).coerceIn(0.20f, 0.56f)
                            )
                        }
                        continue
                    }

                    updatedScenes[i] = scene.copy(
                        generationStatus = SceneGenerationStatus.GENERATING,
                        generationProviderId = providerId,
                        generationError = null
                    )
                    working = working.copy(scenes = updatedScenes.toList())
                    _activeProject.value = working

                    val req = SceneGenerationRequest(
                        project = working,
                        scene = scene,
                        characters = working.characters,
                        mode = mode,
                        aspectRatio = aspectRatio,
                        quality = quality,
                        serverUrl = serverUrl,
                        seed = if (scene.characterSeed != 0L) scene.characterSeed else projectSeed,
                        referenceImagePath = scene.referenceImagePath ?: scene.mediaPath?.takeIf { !scene.mediaIsVideo }
                    )

                    val assetRes = provider.generateSceneClip(req) { frac, note ->
                        _videoPipelineState.update {
                            it.copy(
                                activeSceneIndex = i,
                                stageLabel = note,
                                overallProgress = (baseProgress + slice * frac).coerceIn(0.20f, 0.56f)
                            )
                        }
                    }

                    assetRes.onSuccess { asset ->
                        updatedScenes[i] = scene.copy(
                            mediaPath = asset.mediaPath ?: scene.mediaPath,
                            mediaIsVideo = if (asset.mediaPath != null) asset.isVideo else scene.mediaIsVideo,
                            generationStatus = asset.status,
                            generationProviderId = asset.providerId,
                            generationError = null,
                            characterSeed = asset.characterSeed
                        )
                    }.onFailure { err ->
                        val msg = err.localizedMessage ?: "Scene ${scene.sceneNumber} failed."
                        updatedScenes[i] = scene.copy(
                            generationStatus = SceneGenerationStatus.FAILED,
                            generationProviderId = providerId,
                            generationError = msg
                        )
                        working = working.copy(scenes = updatedScenes.toList())
                        _activeProject.value = working
                        persistProject(working)
                        _videoPipelineState.value = VideoPipelineState(
                            isRunning = false,
                            error = "Stopped at Scene ${scene.sceneNumber}: $msg"
                        )
                        return@launch
                    }

                    working = working.copy(scenes = updatedScenes.toList())
                    _activeProject.value = working
                }

                working = resyncAudioAndSubtitles(working, ensureSubtitles = true)
                persistProject(working)

                // Step 5: Assemble & encode ALL scenes + mixed multi-format audio + subtitles into one continuous MP4
                val fps = if (preferences.value.lowResourceMode) 12 else 15
                val renderResult = VideoRenderEngine.exportProjectToMp4(
                    context = appContext,
                    project = working,
                    config = RenderConfig(
                        aspectRatio = aspectRatio,
                        quality = quality,
                        fps = fps,
                        burnSubtitles = true,
                        includeAudio = true,
                        showAnimaticBadge = true
                    ),
                    onProgress = { progress ->
                        val mapped = 0.56f + 0.44f * progress.fraction
                        _videoPipelineState.update {
                            it.copy(
                                activeSceneIndex = -1,
                                overallProgress = mapped.coerceIn(0.56f, 0.99f),
                                stageLabel = progress.stageLabel
                            )
                        }
                    }
                )

                repository.addExportRecord(
                    ExportHistoryItem(
                        projectId = working.id,
                        projectTitle = working.title,
                        filePath = renderResult.file.absolutePath,
                        aspectRatio = aspectRatio.id,
                        quality = quality.id,
                        durationSec = renderResult.durationSec,
                        sizeBytes = renderResult.sizeBytes,
                        hasAudio = renderResult.hasAudioTrack
                    )
                )
                val finalProject = working.copy(lastExportPath = renderResult.file.absolutePath)
                _activeProject.value = finalProject
                persistProject(finalProject)
                refreshStorageUsage()

                _exportState.value = ExportUiState(
                    isExporting = false,
                    progress = RenderProgress(1f, "Render complete!", 1, 1),
                    lastResult = renderResult
                )

                val summary = buildString {
                    append("Rendered ${renderResult.width}×${renderResult.height} MP4 (${HardwareDetector.formatBytes(renderResult.sizeBytes)}) ")
                    append("via ${provider.info.shortLabel}")
                    if (newVoiceCount > 0) append(" · +$newVoiceCount voices")
                    append(if (renderResult.hasAudioTrack) " · AAC audio mixed" else " · silent")
                }
                _videoPipelineState.value = VideoPipelineState(
                    isRunning = false,
                    overallProgress = 1f,
                    renderedResult = renderResult,
                    lastSummary = summary
                )
                postToast("Video ready to play!")
            } catch (_: kotlinx.coroutines.CancellationException) {
                _videoPipelineState.value = VideoPipelineState(isRunning = false, error = "Video generation cancelled.")
            } catch (e: Exception) {
                _videoPipelineState.value = VideoPipelineState(
                    isRunning = false,
                    error = e.localizedMessage ?: "Could not render MP4 video on this device."
                )
            }
        }
    }

    private fun updateSceneAt(index: Int, transform: (SceneClip) -> SceneClip) {
        val current = _activeProject.value ?: return
        if (index !in current.scenes.indices) return
        val updatedList = current.scenes.toMutableList()
        updatedList[index] = transform(updatedList[index])
        val updated = current.copy(scenes = updatedList, updatedAt = System.currentTimeMillis())
        _activeProject.value = updated
        persistProject(updated)
    }

    private fun resyncAudioAndSubtitles(project: VideoProject, ensureSubtitles: Boolean): VideoProject {
        val starts = project.sceneStartTimes()
        val dialogueStartById = mutableMapOf<String, Float>()
        project.scenes.forEachIndexed { idx, scene ->
            val sceneStart = starts.getOrElse(idx) { 0f }
            scene.dialogues.forEach { d ->
                dialogueStartById[d.id] = sceneStart + d.startSec.coerceAtLeast(0f)
            }
        }

        val totalDur = project.totalDurationSec.coerceAtLeast(1f)
        val syncedAudio = project.audioClips.mapNotNull { clip ->
            val dlgId = clip.sourceDialogueId
            when {
                dlgId != null -> {
                    val alignedStart = dialogueStartById[dlgId] ?: return@mapNotNull null
                    clip.copy(startSec = alignedStart)
                }
                clip.trackType == AudioTrackType.MUSIC && clip.presetId != null && clip.startSec <= 0.1f -> {
                    clip.copy(durationSec = maxOf(clip.durationSec, totalDur))
                }
                else -> clip
            }
        }

        val hasExistingSubs = project.textOverlays.any { it.isSubtitle }
        val updatedOverlays = if (hasExistingSubs || ensureSubtitles) {
            val manualOverlays = project.textOverlays.filterNot { it.isSubtitle }
            manualOverlays + buildAutoSubtitles(project)
        } else {
            project.textOverlays
        }

        return project.copy(audioClips = syncedAudio, textOverlays = updatedOverlays)
    }

    private fun buildAutoSubtitles(project: VideoProject): List<TextOverlayCue> {
        val newSubs = mutableListOf<TextOverlayCue>()
        var cursor = 0f
        project.scenes.forEach { scene ->
            if (scene.dialogues.isNotEmpty()) {
                scene.dialogues.forEach { d ->
                    newSubs.add(
                        TextOverlayCue(
                            text = "${d.speaker}: ${d.text}",
                            startSec = cursor + d.startSec,
                            endSec = cursor + d.endSec.coerceAtMost(scene.effectiveDurationSec),
                            position = TextPosition.BOTTOM,
                            isSubtitle = true
                        )
                    )
                }
            }
            cursor += scene.effectiveDurationSec
        }
        return newSubs
    }

    // --- Preferences & Storage Management ---

    fun setLowResourceMode(enabled: Boolean) = viewModelScope.launch { preferencesManager.setLowResourceMode(enabled) }
    fun setAutoSaveEnabled(enabled: Boolean) = viewModelScope.launch { preferencesManager.setAutoSaveEnabled(enabled) }
    fun setDefaultDucking(enabled: Boolean) = viewModelScope.launch { preferencesManager.setDefaultDucking(enabled) }
    fun setDefaultLanguage(lang: String) = viewModelScope.launch { preferencesManager.setDefaultLanguage(lang) }
    fun setDefaultAspectRatio(ratio: String) = viewModelScope.launch { preferencesManager.setDefaultAspectRatio(ratio) }
    fun setDefaultQuality(q: String) = viewModelScope.launch { preferencesManager.setDefaultQuality(q) }

    fun refreshStorageUsage() {
        viewModelScope.launch(Dispatchers.IO) {
            val bytes = folderSize(File(appContext.filesDir, "exports")) +
                folderSize(File(appContext.filesDir, "media")) +
                folderSize(File(appContext.filesDir, "audio"))
            _storageUsageBytes.value = bytes
        }
    }

    fun clearGeneratedCache() {
        viewModelScope.launch(Dispatchers.IO) {
            File(appContext.filesDir, "exports").listFiles()?.forEach { it.delete() }
            repository.clearExportHistory()
            refreshStorageUsage()
            withContext(Dispatchers.Main) { postToast("Cleared rendered export files") }
        }
    }

    private fun folderSize(dir: File): Long {
        if (!dir.exists()) return 0L
        return dir.walkTopDown().filter { it.isFile }.sumOf { it.length() }
    }

    private fun queryDisplayName(uri: Uri): String? = runCatching {
        appContext.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
            if (c.moveToFirst()) c.getString(0) else null
        }
    }.getOrNull()

    override fun onCleared() {
        super.onCleared()
        stopPlayback()
        voiceRecorder.cancel()
        voiceEngine.release()
    }
}
