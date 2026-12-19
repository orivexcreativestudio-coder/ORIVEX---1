package com.example.media.providers

import android.content.Context

/**
 * Central registry for active video-generation provider adapters plus read-only reference
 * specs for popular free open-source desktop/server video diffusion models.
 */
class ProviderRegistry(context: Context) {
    private val localMotion = LocalMotionVideoProvider()
    private val selfHosted = SelfHostedOpenSourceProvider(context.applicationContext)

    val activeProviders: List<VideoGenerationProvider> = listOf(localMotion, selfHosted)

    fun byId(id: String): VideoGenerationProvider =
        activeProviders.firstOrNull { it.info.id == id } ?: localMotion

    companion object {
        /**
         * Honest reference catalog of free, open-source video diffusion models you can host
         * on your own PC/server and plug into SelfHostedOpenSourceProvider.
         */
        fun openSourceServerCatalog(): List<VideoProviderInfo> = listOf(
            VideoProviderInfo(
                id = "ref_wan21",
                name = "Wan 2.1 (Open-Source T2V / I2V)",
                shortLabel = "Wan 2.1",
                description = "High-realism open-source video model with strong motion coherence and Image-to-Video character consistency.",
                kind = ProviderKind.DESKTOP_REFERENCE,
                supportsTextToVideo = true,
                supportsImageToVideo = true,
                supportsCharacterConsistency = true,
                requiresServer = true,
                hardwareRequirement = "12–24 GB VRAM GPU (1.3B lighter / 14B full)",
                licenseNote = "Apache 2.0 · Free open-source weights",
                honestLimitation = "Cannot run natively on mobile phones; host via ComfyUI or FastAPI bridge on PC."
            ),
            VideoProviderInfo(
                id = "ref_ltx_video",
                name = "LTX-Video (Fast Open-Source)",
                shortLabel = "LTX-Video",
                description = "Fast DiT-based open-source model suited for rapid multi-scene storyboards on consumer GPUs.",
                kind = ProviderKind.DESKTOP_REFERENCE,
                supportsTextToVideo = true,
                supportsImageToVideo = true,
                supportsCharacterConsistency = true,
                requiresServer = true,
                hardwareRequirement = "8–12 GB VRAM GPU",
                licenseNote = "Open weights · Free self-hosting",
                honestLimitation = "Requires desktop GPU server; connect URL in Settings or Generator."
            ),
            VideoProviderInfo(
                id = "ref_cogvideox",
                name = "CogVideoX-2B / 5B",
                shortLabel = "CogVideoX",
                description = "Open-source transformer video generator supporting rich prompt following and cinematic pans.",
                kind = ProviderKind.DESKTOP_REFERENCE,
                supportsTextToVideo = true,
                supportsImageToVideo = true,
                supportsCharacterConsistency = true,
                requiresServer = true,
                hardwareRequirement = "10–18 GB VRAM GPU",
                licenseNote = "Apache 2.0 (2B) · Free local deployment",
                honestLimitation = "Requires PC/server GPU hardware and local Python/ComfyUI bridge."
            ),
            VideoProviderInfo(
                id = "ref_svd",
                name = "Stable Video Diffusion (SVD-XT)",
                shortLabel = "SVD-XT",
                description = "Dedicated Image-to-Video animator — pair with SDXL/Flux keyframes for locked character faces and outfits.",
                kind = ProviderKind.DESKTOP_REFERENCE,
                supportsTextToVideo = false,
                supportsImageToVideo = true,
                supportsCharacterConsistency = true,
                requiresServer = true,
                hardwareRequirement = "8–12 GB VRAM GPU",
                licenseNote = "Free open-source weights (non-commercial / community)",
                honestLimitation = "I2V only — attach a character keyframe first."
            )
        )
    }
}
