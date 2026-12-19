package com.example.media.providers

import com.example.data.AspectRatioOption
import com.example.data.CharacterProfile
import com.example.data.ExportQuality
import com.example.data.SceneClip
import com.example.data.SceneGenerationStatus
import com.example.data.VideoGenerationMode
import com.example.data.VideoProject

enum class ProviderKind(val label: String) {
    LOCAL_OFFLINE("On-Device · Free & Offline"),
    SELF_HOSTED_OPEN_SOURCE("Self-Hosted Open-Source (BYO GPU)"),
    DESKTOP_REFERENCE("Desktop Open-Source Guide")
}

data class VideoProviderInfo(
    val id: String,
    val name: String,
    val shortLabel: String,
    val description: String,
    val kind: ProviderKind,
    val supportsTextToVideo: Boolean,
    val supportsImageToVideo: Boolean,
    val supportsCharacterConsistency: Boolean,
    val requiresServer: Boolean,
    val hardwareRequirement: String,
    val licenseNote: String,
    val honestLimitation: String
)

data class ProviderAvailability(
    val isAvailable: Boolean,
    val statusLabel: String,
    val detail: String,
    val detectedModels: List<String> = emptyList()
)

data class SceneGenerationRequest(
    val project: VideoProject,
    val scene: SceneClip,
    val characters: List<CharacterProfile>,
    val mode: VideoGenerationMode,
    val aspectRatio: AspectRatioOption,
    val quality: ExportQuality,
    val serverUrl: String = "",
    val seed: Long = 0L,
    val referenceImagePath: String? = null
)

data class GeneratedSceneAsset(
    val mediaPath: String?,
    val isVideo: Boolean,
    val status: SceneGenerationStatus,
    val providerId: String,
    val characterSeed: Long,
    val summaryNote: String
)

/**
 * Modular adapter interface for video generation engines.
 * Implement this interface to plug in any free, open-source, or self-hosted video generator
 * without modifying the storyboard planner, editor timeline, or MP4 muxer.
 */
interface VideoGenerationProvider {
    val info: VideoProviderInfo

    suspend fun checkAvailability(serverUrl: String = ""): ProviderAvailability

    suspend fun generateSceneClip(
        request: SceneGenerationRequest,
        onProgress: (Float, String) -> Unit
    ): Result<GeneratedSceneAsset>
}
