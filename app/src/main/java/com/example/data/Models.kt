package com.example.data

import java.util.UUID

enum class AppDestination(val route: String, val label: String) {
    STUDIO("studio", "Studio"),
    GENERATE("generate", "Generate"),
    EDITOR("editor", "Editor"),
    LIBRARY("library", "Library"),
    EXPORT("export", "Export"),
    SETTINGS("settings", "Settings")
}

enum class AspectRatioOption(val id: String, val label: String, val ratio: Float, val platformHint: String) {
    PORTRAIT_9_16("9:16", "9:16", 9f / 16f, "TikTok · Reels · Shorts"),
    LANDSCAPE_16_9("16:9", "16:9", 16f / 9f, "YouTube · Widescreen"),
    SQUARE_1_1("1:1", "1:1", 1f, "Instagram · Feed");

    fun dimensionsForQuality(quality: ExportQuality): Pair<Int, Int> {
        val (shortEdge, longEdge) = when (quality) {
            ExportQuality.P480 -> 480 to 854
            ExportQuality.P720 -> 720 to 1280
            ExportQuality.P1080 -> 1080 to 1920
            ExportQuality.P4K -> 2160 to 3840
        }
        return when (this) {
            PORTRAIT_9_16 -> makeEven(shortEdge) to makeEven(longEdge)
            LANDSCAPE_16_9 -> makeEven(longEdge) to makeEven(shortEdge)
            SQUARE_1_1 -> makeEven(shortEdge) to makeEven(shortEdge)
        }
    }

    private fun makeEven(v: Int): Int = if (v % 2 == 0) v else v - 1

    companion object {
        fun fromId(id: String): AspectRatioOption =
            entries.firstOrNull { it.id == id } ?: PORTRAIT_9_16
    }
}

enum class ExportQuality(val id: String, val label: String, val bitrateBps: Int, val requiresHighRam: Boolean = false) {
    P480("480p", "480p SD", 2_000_000),
    P720("720p", "720p HD", 4_500_000),
    P1080("1080p", "1080p FHD", 8_000_000, requiresHighRam = true),
    P4K("4K", "4K UHD", 18_000_000, requiresHighRam = true);

    companion object {
        fun fromId(id: String): ExportQuality =
            entries.firstOrNull { it.id == id } ?: P720
    }
}

enum class VisualStyle(val label: String) {
    REALISTIC("Realistic"),
    CINEMATIC("Cinematic"),
    ANIMATED_3D("3D Animated"),
    ANIME("Anime"),
    CARTOON("Cartoon"),
    DOCUMENTARY("Documentary");

    companion object {
        fun fromLabel(label: String): VisualStyle =
            entries.firstOrNull { it.label.equals(label, ignoreCase = true) } ?: CINEMATIC
    }
}

enum class CameraMotion(val id: String, val label: String) {
    WIDE_SHOT("WIDE_SHOT", "Wide Shot"),
    CLOSE_UP("CLOSE_UP", "Close-Up"),
    TRACKING_LEFT("TRACKING_LEFT", "Tracking Left"),
    TRACKING_RIGHT("TRACKING_RIGHT", "Tracking Right"),
    PUSH_IN("PUSH_IN", "Slow Push-In"),
    PULL_OUT("PULL_OUT", "Pull-Out"),
    STATIC("STATIC", "Locked Frame");

    companion object {
        fun fromId(id: String): CameraMotion =
            entries.firstOrNull { it.id.equals(id, ignoreCase = true) } ?: PUSH_IN
    }
}

enum class TransitionType(val id: String, val label: String) {
    CUT("CUT", "Cut"),
    FADE_BLACK("FADE_BLACK", "Fade Black"),
    CROSS_DISSOLVE("CROSS_DISSOLVE", "Dissolve"),
    SLIDE_LEFT("SLIDE_LEFT", "Slide");

    companion object {
        fun fromId(id: String): TransitionType =
            entries.firstOrNull { it.id.equals(id, ignoreCase = true) } ?: CROSS_DISSOLVE
    }
}

enum class FilterPreset(val id: String, val label: String, val brightness: Float, val contrast: Float, val saturation: Float) {
    NONE("NONE", "Original", 0f, 1f, 1f),
    CINEMATIC("CINEMATIC", "Cinema", -0.02f, 1.18f, 0.92f),
    WARM_GOLD("WARM_GOLD", "Golden", 0.05f, 1.08f, 1.22f),
    NOIR("NOIR", "Noir B&W", 0.02f, 1.32f, 0f),
    VIBRANT("VIBRANT", "Vibrant", 0.04f, 1.14f, 1.38f),
    COOL_BLUE("COOL_BLUE", "Cool Teal", -0.03f, 1.1f, 0.85f),
    VINTAGE("VINTAGE", "Vintage", 0.04f, 0.95f, 0.72f);

    companion object {
        fun fromId(id: String): FilterPreset =
            entries.firstOrNull { it.id.equals(id, ignoreCase = true) } ?: NONE
    }
}

enum class AudioTrackType(val label: String) {
    DIALOGUE("Dialogue"),
    VOICEOVER("Voiceover"),
    MUSIC("Music"),
    SFX("SFX")
}

enum class TextPosition(val label: String) {
    TOP("Top"),
    CENTER("Center"),
    BOTTOM("Bottom")
}

enum class VideoGenerationMode(val id: String, val label: String) {
    TEXT_TO_VIDEO("TEXT_TO_VIDEO", "Text-to-Video"),
    IMAGE_TO_VIDEO("IMAGE_TO_VIDEO", "Image-to-Video");

    companion object {
        fun fromId(id: String): VideoGenerationMode =
            entries.firstOrNull { it.id.equals(id, ignoreCase = true) } ?: TEXT_TO_VIDEO
    }
}

enum class SceneGenerationStatus(val id: String, val label: String) {
    PLANNED("PLANNED", "Planned"),
    GENERATING("GENERATING", "Generating"),
    READY_MOTION("READY_MOTION", "Local Motion"),
    READY_VIDEO("READY_VIDEO", "Video Ready"),
    FAILED("FAILED", "Failed");

    companion object {
        fun fromId(id: String): SceneGenerationStatus =
            entries.firstOrNull { it.id.equals(id, ignoreCase = true) } ?: PLANNED
    }
}

enum class SupportedLanguage(val label: String, val localeTag: String) {
    NIGERIAN_ENGLISH("Nigerian English", "en-NG"),
    PIDGIN_ENGLISH("Pidgin English", "en-NG"),
    BRITISH_ENGLISH("British English", "en-GB"),
    AMERICAN_ENGLISH("American English", "en-US"),
    FRENCH("French", "fr-FR"),
    SPANISH("Spanish", "es-ES"),
    PORTUGUESE("Portuguese", "pt-BR"),
    ARABIC("Arabic", "ar-SA"),
    CHINESE("Chinese", "zh-CN");

    companion object {
        fun fromLabel(label: String): SupportedLanguage =
            entries.firstOrNull { it.label.equals(label, ignoreCase = true) } ?: NIGERIAN_ENGLISH
    }
}

data class CharacterProfile(
    val id: String = UUID.randomUUID().toString(),
    val name: String,
    val role: String,
    val appearance: String,
    val clothing: String,
    val hairstyle: String,
    val ageGroup: String,
    val voiceStyle: String,
    val accent: String = "Nigerian English"
)

data class ActionCue(
    val id: String = UUID.randomUUID().toString(),
    val characterName: String,
    val action: String, // Walking, Smiling, Laughing, Pointing, Picking up objects, etc.
    val startOffsetSec: Float,
    val endOffsetSec: Float,
    val detail: String
)

data class DialogueLine(
    val id: String = UUID.randomUUID().toString(),
    val speaker: String,
    val text: String,
    val emotion: String, // Neutral, Happy, Laughing, Shouting, Whispering, Warm
    val language: String,
    val startSec: Float,
    val endSec: Float,
    val audioPath: String? = null
)

data class SceneClip(
    val id: String = UUID.randomUUID().toString(),
    val sceneNumber: Int,
    val title: String,
    val visualDescription: String,
    val location: String,
    val durationSec: Float,
    val cameraMotion: CameraMotion = CameraMotion.PUSH_IN,
    val transition: TransitionType = TransitionType.CROSS_DISSOLVE,
    val actions: List<ActionCue> = emptyList(),
    val dialogues: List<DialogueLine> = emptyList(),
    val audioCueNote: String = "",
    val mediaPath: String? = null, // Local photo/video path or content URI string
    val mediaIsVideo: Boolean = false,
    val speed: Float = 1f,
    val rotationDeg: Int = 0,
    val isReversed: Boolean = false,
    val isFreezeFrame: Boolean = false,
    val trimStartSec: Float = 0f,
    val filter: FilterPreset = FilterPreset.NONE,
    val brightness: Float = 0f, // -0.5..0.5
    val contrast: Float = 1f, // 0.5..2.0
    val saturation: Float = 1f, // 0..2.0
    val accentColorHex: Long = 0xFF0E7490,
    val imagePrompt: String = "",
    val generationStatus: SceneGenerationStatus = SceneGenerationStatus.PLANNED,
    val generationProviderId: String = "",
    val generationError: String? = null,
    val referenceImagePath: String? = null,
    val characterSeed: Long = 0L
) {
    val effectiveDurationSec: Float
        get() = ((durationSec - trimStartSec).coerceAtLeast(1f) / speed.coerceAtLeast(0.25f)).coerceAtLeast(0.8f)
}

data class AudioClip(
    val id: String = UUID.randomUUID().toString(),
    val title: String,
    val trackType: AudioTrackType,
    val startSec: Float,
    val durationSec: Float,
    val filePath: String? = null,
    val volume: Float = 0.85f,
    val fadeInSec: Float = 0.2f,
    val fadeOutSec: Float = 0.4f,
    val muted: Boolean = false,
    val autoDuck: Boolean = true,
    val presetId: String? = null,
    val sourceDialogueId: String? = null
)

data class TextOverlayCue(
    val id: String = UUID.randomUUID().toString(),
    val text: String,
    val startSec: Float,
    val endSec: Float,
    val position: TextPosition = TextPosition.BOTTOM,
    val isSubtitle: Boolean = true,
    val textColorHex: Long = 0xFFFFFFFF,
    val bgColorHex: Long = 0xAA000000,
    val fontSizeSp: Float = 20f,
    val animation: String = "Fade" // None, Fade, Pop, Slide
)

data class VideoProject(
    val id: String = UUID.randomUUID().toString(),
    val title: String,
    val prompt: String,
    val style: VisualStyle = VisualStyle.CINEMATIC,
    val aspectRatio: AspectRatioOption = AspectRatioOption.PORTRAIT_9_16,
    val language: SupportedLanguage = SupportedLanguage.NIGERIAN_ENGLISH,
    val targetDurationSec: Int = 60,
    val characters: List<CharacterProfile> = emptyList(),
    val scenes: List<SceneClip> = emptyList(),
    val audioClips: List<AudioClip> = emptyList(),
    val textOverlays: List<TextOverlayCue> = emptyList(),
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
    val lastExportPath: String? = null
) {
    val totalDurationSec: Float
        get() = scenes.sumOf { it.effectiveDurationSec.toDouble() }.toFloat().coerceAtLeast(0f)

    fun sceneStartTimes(): List<Float> {
        val result = mutableListOf<Float>()
        var cursor = 0f
        for (scene in scenes) {
            result.add(cursor)
            cursor += scene.effectiveDurationSec
        }
        return result
    }
}

data class MediaLibraryItem(
    val id: String = UUID.randomUUID().toString(),
    val name: String,
    val uriOrPath: String,
    val type: String, // "video", "image", "audio"
    val durationMs: Long = 0L,
    val sizeBytes: Long = 0L,
    val createdAt: Long = System.currentTimeMillis()
)

data class ExportHistoryItem(
    val id: String = UUID.randomUUID().toString(),
    val projectId: String,
    val projectTitle: String,
    val filePath: String,
    val aspectRatio: String,
    val quality: String,
    val durationSec: Float,
    val sizeBytes: Long,
    val hasAudio: Boolean,
    val createdAt: Long = System.currentTimeMillis()
)

data class VoicePreset(
    val id: String,
    val name: String,
    val language: SupportedLanguage,
    val gender: String,
    val ageRange: String,
    val pitch: Float,
    val speechRate: Float,
    val description: String
)

data class SoundPreset(
    val id: String,
    val title: String,
    val category: AudioTrackType,
    val durationSec: Float,
    val description: String
)

sealed class EditorActionCommand {
    data class TrimStart(val seconds: Float) : EditorActionCommand()
    data class AdjustBrightness(val delta: Float) : EditorActionCommand()
    data class AdjustContrast(val delta: Float) : EditorActionCommand()
    data class AdjustSaturation(val delta: Float) : EditorActionCommand()
    data class ApplyFilter(val filter: FilterPreset) : EditorActionCommand()
    data class AddMusic(val presetId: String, val startSec: Float) : EditorActionCommand()
    data class AddSfx(val presetId: String, val startSec: Float) : EditorActionCommand()
    data class AutoSubtitles(val enable: Boolean) : EditorActionCommand()
    data class ResizeScene(val sceneIndex: Int, val deltaSec: Float) : EditorActionCommand()
    data class AdjustDialogueVolume(val volume: Float) : EditorActionCommand()
    data class SetTransition(val sceneIndex: Int, val transition: TransitionType) : EditorActionCommand()
    data class SetAspectRatio(val aspectRatio: AspectRatioOption) : EditorActionCommand()
    data class AddTextOverlay(val text: String, val startSec: Float, val endSec: Float) : EditorActionCommand()
    data class SetSpeed(val sceneIndex: Int, val speed: Float) : EditorActionCommand()
}

fun defaultVoicePresets(): List<VoicePreset> = listOf(
    VoicePreset("ng_male_warm", "Chidi (Warm Narrator)", SupportedLanguage.NIGERIAN_ENGLISH, "Male", "Young Adult", 0.94f, 0.98f, "Warm storytelling tone for Nigerian English drama & education"),
    VoicePreset("ng_female_bright", "Amaka (Expressive)", SupportedLanguage.NIGERIAN_ENGLISH, "Female", "Young Adult", 1.08f, 1.0f, "Natural upbeat delivery for dialogue & lifestyle"),
    VoicePreset("pidgin_energetic", "Tunde (Pidgin Host)", SupportedLanguage.PIDGIN_ENGLISH, "Male", "Adult", 0.9f, 1.04f, "Lively comedic timing and punchy cadence"),
    VoicePreset("gb_female_studio", "Claire (Documentary)", SupportedLanguage.BRITISH_ENGLISH, "Female", "Adult", 1.02f, 0.94f, "Clear calm BBC-style narration"),
    VoicePreset("gb_male_deep", "Arthur (Cinema Trailer)", SupportedLanguage.BRITISH_ENGLISH, "Male", "Mature", 0.80f, 0.88f, "Deep authoritative voiceover"),
    VoicePreset("us_female_creator", "Maya (Social Reels)", SupportedLanguage.AMERICAN_ENGLISH, "Female", "Young Adult", 1.05f, 1.06f, "Fast engaging voice for TikTok & Shorts"),
    VoicePreset("us_male_teacher", "Marcus (Explainer)", SupportedLanguage.AMERICAN_ENGLISH, "Male", "Adult", 0.95f, 0.96f, "Steady instructional tone"),
    VoicePreset("fr_female", "Camille (Français)", SupportedLanguage.FRENCH, "Female", "Adult", 1.03f, 0.97f, "Natural French narration"),
    VoicePreset("es_male", "Diego (Español)", SupportedLanguage.SPANISH, "Male", "Adult", 0.96f, 1.0f, "Warm conversational Spanish"),
    VoicePreset("pt_female", "Sofia (Português)", SupportedLanguage.PORTUGUESE, "Female", "Young Adult", 1.04f, 0.98f, "Expressive Brazilian Portuguese"),
    VoicePreset("ar_male", "Tariq (العربية)", SupportedLanguage.ARABIC, "Male", "Adult", 0.92f, 0.95f, "Clear Modern Standard Arabic"),
    VoicePreset("zh_female", "Lin (中文)", SupportedLanguage.CHINESE, "Female", "Young Adult", 1.06f, 0.96f, "Crisp Mandarin voiceover")
)

fun defaultSoundPresets(): List<SoundPreset> = listOf(
    SoundPreset("music_afrobeat", "Afrobeat Groove Bed", AudioTrackType.MUSIC, 18f, "Warm syncopated marimba & shaker rhythm"),
    SoundPreset("music_classroom", "Warm Acoustic Study", AudioTrackType.MUSIC, 20f, "Gentle plucked chords for classroom & storytelling"),
    SoundPreset("music_cinematic", "Cinematic Pulse", AudioTrackType.MUSIC, 18f, "Deep atmospheric pad with subtle heartbeat pulse"),
    SoundPreset("music_lofi", "Lo-Fi Chill Keys", AudioTrackType.MUSIC, 20f, "Relaxed Rhodes-like chord progression"),
    SoundPreset("music_piano", "Emotional Soft Piano", AudioTrackType.MUSIC, 16f, "Reflective slow harmonic arpeggio"),
    SoundPreset("music_upbeat", "Upbeat Reel Intro", AudioTrackType.MUSIC, 14f, "Energetic bright synth hook for TikTok/Shorts"),
    SoundPreset("sfx_door_open", "Door Open & Creak", AudioTrackType.SFX, 1.8f, "Wood latch click + gentle door swing"),
    SoundPreset("sfx_door_knock", "Door Knock (3x)", AudioTrackType.SFX, 1.6f, "Three crisp wooden knocks"),
    SoundPreset("sfx_laughter", "Classroom Laughter", AudioTrackType.SFX, 3.0f, "Warm rhythmic group chuckle burst"),
    SoundPreset("sfx_applause", "Soft Applause", AudioTrackType.SFX, 3.2f, "Layered clapping ambience"),
    SoundPreset("sfx_classroom", "Classroom Ambience", AudioTrackType.SFX, 8.0f, "Subtle warm room tone & distant murmur"),
    SoundPreset("sfx_footsteps", "Walking Footsteps", AudioTrackType.SFX, 3.0f, "Steady hallway shoe steps"),
    SoundPreset("sfx_whoosh", "Cinematic Whoosh", AudioTrackType.SFX, 1.0f, "Smooth transition sweep"),
    SoundPreset("sfx_chime", "Reveal Chime", AudioTrackType.SFX, 1.5f, "Bright crystalline notification chord"),
    SoundPreset("sfx_bell", "School Bell", AudioTrackType.SFX, 2.2f, "Classic metallic classroom bell ring"),
    SoundPreset("sfx_shutter", "Camera Shutter", AudioTrackType.SFX, 0.6f, "Crisp freeze-frame shutter click")
)

fun formatTimecode(seconds: Float): String {
    val clamped = seconds.coerceAtLeast(0f)
    val mins = (clamped / 60f).toInt()
    val secs = (clamped % 60f).toInt()
    val tenths = ((clamped - clamped.toInt()) * 10f).toInt()
    return String.format(java.util.Locale.US, "%02d:%02d.%d", mins, secs, tenths)
}

fun formatDurationShort(seconds: Float): String {
    val total = seconds.toInt().coerceAtLeast(0)
    val mins = total / 60
    val secs = total % 60
    return if (mins > 0) "${mins}m ${secs}s" else "${secs}s"
}

/**
 * Matches a character profile to the closest offline TTS voice preset based on gender,
 * age, voiceStyle hints, and project language, falling back to distinct pitch tweaks so
 * multiple characters in the same scene do not sound identical.
 */
fun matchVoicePresetForCharacter(
    speakerName: String,
    characters: List<CharacterProfile>,
    fallbackLanguage: SupportedLanguage,
    emotion: String = "Neutral"
): VoicePreset {
    val presets = defaultVoicePresets()
    val character = characters.firstOrNull {
        it.name.equals(speakerName, ignoreCase = true) ||
            it.name.contains(speakerName, ignoreCase = true) ||
            speakerName.contains(it.name, ignoreCase = true)
    }

    val hint = "${character?.voiceStyle.orEmpty()} ${character?.role.orEmpty()} ${character?.appearance.orEmpty()} $speakerName".lowercase()
    val wantsFemale = listOf("female", "woman", "girl", "lady", "mother", "sister", "aunt", "she", "mrs", "miss", "ms", "amaka", "ada", "chioma", "claire", "maya", "camille", "sofia", "lin")
        .any { hint.contains(it) }
    val wantsMale = listOf("male", "man", "boy", "father", "brother", "uncle", "teacher", "mr ", "mr.", "chidi", "tunde", "emeka", "arthur", "marcus", "diego", "tariq")
        .any { hint.contains(it) }
    val isYoung = listOf("student", "child", "kid", "teen", "young", "youth", "class", "pupil").any {
        "${character?.ageGroup.orEmpty()} $hint".lowercase().contains(it)
    }
    val isMature = listOf("elder", "old", "senior", "mature", "deep", "professor", "principal").any {
        "${character?.ageGroup.orEmpty()} $hint".lowercase().contains(it)
    }

    val sameLang = presets.filter { it.language == fallbackLanguage }
    val pool = if (sameLang.isNotEmpty()) sameLang else presets
    val base = when {
        wantsFemale -> pool.firstOrNull { it.gender.equals("Female", true) }
            ?: presets.firstOrNull { it.gender.equals("Female", true) }
            ?: pool.first()
        wantsMale -> pool.firstOrNull { it.gender.equals("Male", true) }
            ?: presets.firstOrNull { it.gender.equals("Male", true) }
            ?: pool.first()
        else -> {
            // Deterministic spread across available voices for unknown speakers
            val hash = kotlin.math.abs(speakerName.lowercase().hashCode())
            pool[hash % pool.size]
        }
    }

    // Subtle pitch & rate variations for character age and emotion
    val speakerOffset = ((kotlin.math.abs(speakerName.hashCode()) % 7) - 3) * 0.02f
    val agePitch = when {
        isYoung -> 0.09f
        isMature -> -0.09f
        else -> 0f
    }
    val emotionLower = emotion.lowercase()
    val emoPitch = when {
        emotionLower.contains("laugh") || emotionLower.contains("happy") || emotionLower.contains("excited") -> 0.06f
        emotionLower.contains("shout") || emotionLower.contains("angry") -> 0.04f
        emotionLower.contains("sad") || emotionLower.contains("whisper") -> -0.05f
        else -> 0f
    }
    val emoRate = when {
        emotionLower.contains("excited") || emotionLower.contains("laugh") -> 0.07f
        emotionLower.contains("calm") || emotionLower.contains("warm") || emotionLower.contains("sad") -> -0.05f
        else -> 0f
    }

    return base.copy(
        pitch = (base.pitch + agePitch + emoPitch + speakerOffset).coerceIn(0.68f, 1.42f),
        speechRate = (base.speechRate + emoRate).coerceIn(0.75f, 1.30f)
    )
}

fun suggestMusicPresetForProject(project: VideoProject): String {
    val text = "${project.title} ${project.prompt} ${project.scenes.joinToString(" ") { it.location + " " + it.audioCueNote }}".lowercase()
    return when {
        text.contains("classroom") || text.contains("school") || text.contains("teacher") -> "music_classroom"
        text.contains("lagos") || text.contains("nigeria") || text.contains("afro") || text.contains("party") || text.contains("market") -> "music_afrobeat"
        text.contains("sad") || text.contains("emotional") || text.contains("piano") -> "music_piano"
        text.contains("chill") || text.contains("study") || text.contains("lofi") -> "music_lofi"
        text.contains("reel") || text.contains("tiktok") || text.contains("upbeat") || text.contains("fun") -> "music_upbeat"
        else -> "music_cinematic"
    }
}

