package com.example.core

import android.app.ActivityManager
import android.content.Context
import android.media.MediaCodecList
import android.media.MediaFormat
import android.os.Environment
import android.os.StatFs
import java.util.Locale

data class HardwareReport(
    val cpuCores: Int,
    val totalRamMb: Long,
    val availableRamMb: Long,
    val freeStorageMb: Long,
    val hasAvcEncoder: Boolean,
    val hasHevcEncoder: Boolean,
    val hasAacEncoder: Boolean,
    val supports1080p: Boolean,
    val supports4k: Boolean,
    val recommendedMode: String,
    val encoderName: String
)

data class ModelCapabilityItem(
    val capability: String,
    val activeEngine: String,
    val status: String, // "Active (Local)", "Active (Free Cloud)", "Desktop Upgrade Path"
    val runsOffline: Boolean,
    val note: String,
    val hardwareNote: String
)

object HardwareDetector {

    fun inspect(context: Context): HardwareReport {
        val cores = Runtime.getRuntime().availableProcessors()
        val activityManager = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
        val memInfo = ActivityManager.MemoryInfo()
        activityManager?.getMemoryInfo(memInfo)

        val totalRamMb = memInfo.totalMem / (1024L * 1024L)
        val availRamMb = memInfo.availMem / (1024L * 1024L)

        val statPath = context.filesDir ?: Environment.getDataDirectory()
        val statFs = StatFs(statPath.absolutePath)
        val freeStorageMb = (statFs.availableBlocksLong * statFs.blockSizeLong) / (1024L * 1024L)

        var hasAvc = false
        var hasHevc = false
        var hasAac = false
        var maxW = 0
        var maxH = 0
        var avcName = "Unavailable"

        try {
            val codecList = MediaCodecList(MediaCodecList.REGULAR_CODECS)
            for (info in codecList.codecInfos) {
                if (!info.isEncoder) continue
                for (type in info.supportedTypes) {
                    if (type.equals(MediaFormat.MIMETYPE_VIDEO_AVC, ignoreCase = true)) {
                        if (!hasAvc || info.name.contains("c2.", true) || info.name.contains("OMX.", true)) {
                            avcName = info.name
                        }
                        hasAvc = true
                        val caps = runCatching { info.getCapabilitiesForType(type) }.getOrNull()
                        val videoCaps = caps?.videoCapabilities
                        if (videoCaps != null) {
                            maxW = maxOf(maxW, videoCaps.supportedWidths.upper)
                            maxH = maxOf(maxH, videoCaps.supportedHeights.upper)
                        }
                    }
                    if (type.equals(MediaFormat.MIMETYPE_VIDEO_HEVC, ignoreCase = true)) {
                        hasHevc = true
                    }
                    if (type.equals(MediaFormat.MIMETYPE_AUDIO_AAC, ignoreCase = true)) {
                        hasAac = true
                    }
                }
            }
        } catch (_: Exception) {
            // Leave defaults when codecs cannot be queried
        }

        val supports1080p = hasAvc && maxW >= 1920 && maxH >= 1080 && totalRamMb >= 2500
        val supports4k = hasAvc && maxW >= 3840 && maxH >= 2160 && totalRamMb >= 5500

        val recommendedMode = when {
            totalRamMb < 3000 || freeStorageMb < 1000 -> "Lightweight (480p–720p, Storyboard Animatic)"
            totalRamMb < 6000 -> "Balanced (720p–1080p Hardware Encode)"
            else -> "Studio Pro (1080p–4K Ready)"
        }

        return HardwareReport(
            cpuCores = cores,
            totalRamMb = totalRamMb,
            availableRamMb = availRamMb,
            freeStorageMb = freeStorageMb,
            hasAvcEncoder = hasAvc,
            hasHevcEncoder = hasHevc,
            hasAacEncoder = hasAac,
            supports1080p = supports1080p,
            supports4k = supports4k,
            recommendedMode = recommendedMode,
            encoderName = avcName
        )
    }

    fun formatBytes(bytes: Long): String {
        return when {
            bytes < 1024L -> "$bytes B"
            bytes < 1024L * 1024L -> String.format(Locale.US, "%.1f KB", bytes / 1024.0)
            bytes < 1024L * 1024L * 1024L -> String.format(Locale.US, "%.1f MB", bytes / (1024.0 * 1024.0))
            else -> String.format(Locale.US, "%.2f GB", bytes / (1024.0 * 1024.0 * 1024.0))
        }
    }

    fun getCapabilityMatrix(): List<ModelCapabilityItem> = listOf(
        ModelCapabilityItem(
            capability = "Scene & Character Storyboard Planner",
            activeEngine = "Gemini 4 Hydrogen (via Firebase AI Logic)",
            status = "Active (Free Cloud)",
            runsOffline = false,
            note = "Breaks written prompts into locked character sheets, timed actions, camera angles, dialogue, and SFX cues. No API key or credits needed.",
            hardwareNote = "Automatic failover to Gemini 3.5 Flash-Lite"
        ),
        ModelCapabilityItem(
            capability = "In-Editor AI Editing Assistant",
            activeEngine = "Gemini 4 Hydrogen Structured Commands",
            status = "Active (Free Cloud)",
            runsOffline = false,
            note = "Translates plain instructions like 'remove first 5 seconds' or 'make it brighter' into real timeline edits with Undo support.",
            hardwareNote = "Zero client-side GPU required"
        ),
        ModelCapabilityItem(
            capability = "Voiceover Synthesis (TTS)",
            activeEngine = "Android On-Device TextToSpeech",
            status = "Active (Local)",
            runsOffline = true,
            note = "Generates real WAV dialogue files offline with pitch/speed control across installed system voices (Nigerian, British, American, French, Spanish, Arabic, Chinese, etc.).",
            hardwareNote = "Upgrade path: Kokoro-82M or Piper TTS on desktop"
        ),
        ModelCapabilityItem(
            capability = "Voiceover Recording & Dictation",
            activeEngine = "MediaRecorder + SpeechRecognizer",
            status = "Active (Local)",
            runsOffline = true,
            note = "Records microphone voiceovers directly to project tracks and transcribes spoken prompts/captions.",
            hardwareNote = "Upgrade path: Whisper.cpp / Faster-Whisper for studio accuracy"
        ),
        ModelCapabilityItem(
            capability = "Music & Sound Effects Synthesizer",
            activeEngine = "OrivexCreative Procedural PCM Audio Engine",
            status = "Active (Local)",
            runsOffline = true,
            note = "Generates royalty-free ambient music beds and SFX (door open, laughter, applause, footsteps, chime, whoosh) as real WAV tracks.",
            hardwareNote = "Upgrade path: MusicGen / AudioLDM 2 locally on desktop GPU"
        ),
        ModelCapabilityItem(
            capability = "Video Editing, Filters & MP4 Rendering",
            activeEngine = "Android MediaCodec H.264 + MediaMuxer + Canvas",
            status = "Active (Local)",
            runsOffline = true,
            note = "Trims, splits, color-grades, burns in subtitles, applies Ken Burns motion & transitions, and exports real playable MP4 files.",
            hardwareNote = "Hardware-accelerated encoding when device supports AVC/AAC"
        ),
        ModelCapabilityItem(
            capability = "Photorealistic Text-to-Video Diffusion",
            activeEngine = "Open-Source Bridge (Not on phone GPU)",
            status = "Desktop Upgrade Path",
            runsOffline = false,
            note = "Mobile phones cannot run 10B+ parameter diffusion video models locally. This app exports complete character-locked scene prompts & animatic previews ready for free local desktop generators.",
            hardwareNote = "Recommended: Wan 2.1 / LTX-Video / CogVideoX (12–24 GB VRAM)"
        ),
        ModelCapabilityItem(
            capability = "AI Lip-Sync & Background Removal",
            activeEngine = "Planned Open-Source Adapter",
            status = "Desktop Upgrade Path",
            runsOffline = false,
            note = "Full neural lip-sync and hair-accurate matting require dedicated GPU pipelines; import processed clips directly via Photo Picker.",
            hardwareNote = "Recommended: SadTalker / LivePortrait / RVM (8+ GB VRAM)"
        )
    )
}
