package com.example.ai

import android.util.Log
import com.example.BuildConfig
import com.example.data.ActionCue
import com.example.data.AspectRatioOption
import com.example.data.AudioClip
import com.example.data.AudioTrackType
import com.example.data.CameraMotion
import com.example.data.CharacterProfile
import com.example.data.DialogueLine
import com.example.data.EditorActionCommand
import com.example.data.FilterPreset
import com.example.data.SceneClip
import com.example.data.SupportedLanguage
import com.example.data.TextOverlayCue
import com.example.data.TextPosition
import com.example.data.TransitionType
import com.example.data.VideoProject
import com.example.data.VisualStyle
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.UnknownException
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException

private const val TAG = "AiStudioService"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L

private val TRANSIENT_HTTP_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_PHRASES = listOf(
    "unavailable", "overloaded", "high demand", "resource exhausted",
    "resource_exhausted", "quota", "rate limit", "too many requests", "deadline exceeded"
)

private val SCENE_COLORS = longArrayOf(
    0xFF0E7490, 0xFF7C3AED, 0xFFB45309, 0xFF047857, 0xFFBE185D, 0xFF1D4ED8
)

data class AiEditAssistantResult(
    val explanation: String,
    val commands: List<EditorActionCommand>
)

data class ImagePromptDirection(
    val title: String,
    val refinedPrompt: String,
    val lighting: String,
    val composition: String,
    val negativePrompt: String,
    val colorHex: Long
)

class AiStudioService {

    private val videoPlanSchema = Schema.obj(
        properties = mapOf(
            "title" to Schema.string(description = "Short punchy video title (3-6 words)"),
            "characters" to Schema.array(
                items = Schema.obj(
                    properties = mapOf(
                        "name" to Schema.string(),
                        "role" to Schema.string(),
                        "appearance" to Schema.string(description = "Consistent face, skin tone, build"),
                        "clothing" to Schema.string(description = "Exact outfit maintained across scenes"),
                        "hairstyle" to Schema.string(),
                        "ageGroup" to Schema.string(),
                        "voiceStyle" to Schema.string(description = "e.g., Warm male Nigerian English voice"),
                        "accent" to Schema.string()
                    )
                )
            ),
            "scenes" to Schema.array(
                items = Schema.obj(
                    properties = mapOf(
                        "sceneNumber" to Schema.integer(),
                        "title" to Schema.string(),
                        "location" to Schema.string(),
                        "visualDescription" to Schema.string(description = "Detailed shot description referencing character outfits and setting"),
                        "durationSec" to Schema.double(),
                        "cameraMotion" to Schema.enumeration(
                            listOf("WIDE_SHOT", "CLOSE_UP", "TRACKING_LEFT", "TRACKING_RIGHT", "PUSH_IN", "PULL_OUT", "STATIC")
                        ),
                        "transition" to Schema.enumeration(
                            listOf("CUT", "FADE_BLACK", "CROSS_DISSOLVE", "SLIDE_LEFT")
                        ),
                        "audioCueNote" to Schema.string(description = "Music/SFX cue note with timing"),
                        "imagePrompt" to Schema.string(description = "Ready-to-use image generation prompt locking character identity"),
                        "actions" to Schema.array(
                            items = Schema.obj(
                                properties = mapOf(
                                    "characterName" to Schema.string(),
                                    "action" to Schema.string(description = "e.g., Walking, Smiling, Laughing, Pointing, Picking up bag"),
                                    "startOffsetSec" to Schema.double(),
                                    "endOffsetSec" to Schema.double(),
                                    "detail" to Schema.string()
                                )
                            )
                        ),
                        "dialogues" to Schema.array(
                            items = Schema.obj(
                                properties = mapOf(
                                    "speaker" to Schema.string(),
                                    "text" to Schema.string(),
                                    "emotion" to Schema.string(),
                                    "startSec" to Schema.double(),
                                    "endSec" to Schema.double()
                                )
                            )
                        )
                    )
                )
            ),
            "recommendedMusicPresetId" to Schema.enumeration(
                listOf("music_afrobeat", "music_classroom", "music_cinematic", "music_lofi", "music_piano", "music_upbeat")
            ),
            "recommendedSfxIds" to Schema.array(
                items = Schema.string(
                    description = "SFX preset ID from: sfx_door_open, sfx_door_knock, sfx_laughter, sfx_applause, sfx_classroom, sfx_footsteps, sfx_whoosh, sfx_chime, sfx_bell, sfx_shutter"
                )
            )
        )
    )

    private val editCommandSchema = Schema.obj(
        properties = mapOf(
            "explanation" to Schema.string(description = "Friendly one-sentence confirmation of edits performed"),
            "actions" to Schema.array(
                items = Schema.obj(
                    properties = mapOf(
                        "type" to Schema.enumeration(
                            listOf(
                                "TRIM_START", "BRIGHTNESS", "CONTRAST", "SATURATION",
                                "FILTER", "ADD_MUSIC", "ADD_SFX", "AUTO_SUBTITLES",
                                "RESIZE_SCENE", "DIALOGUE_VOLUME", "TRANSITION",
                                "ASPECT_RATIO", "ADD_TEXT", "SPEED"
                            )
                        ),
                        "value" to Schema.string(description = "String/enum value such as CINEMATIC, 9:16, FADE_BLACK, music_upbeat, or overlay text"),
                        "number" to Schema.double(description = "Numeric delta or value in seconds/ratio"),
                        "sceneIndex" to Schema.integer(description = "0-based scene index when relevant")
                    ),
                    optionalProperties = listOf("value", "number", "sceneIndex")
                )
            )
        )
    )

    private val imagePromptSchema = Schema.obj(
        properties = mapOf(
            "title" to Schema.string(),
            "refinedPrompt" to Schema.string(),
            "lighting" to Schema.string(),
            "composition" to Schema.string(),
            "negativePrompt" to Schema.string()
        )
    )

    private val primaryPlanModel by lazy {
        buildModel("gemini-4-hydrogen", ThinkingLevel.LOW, videoPlanSchema, maxTokens = 8192)
    }

    private val fallbackPlanModel by lazy {
        buildModel("gemini-3.5-flash-lite", ThinkingLevel.MINIMAL, videoPlanSchema, maxTokens = 8192)
    }

    private val primaryEditModel by lazy {
        buildModel("gemini-4-hydrogen", ThinkingLevel.LOW, editCommandSchema, maxTokens = 2048)
    }

    private val fallbackEditModel by lazy {
        buildModel("gemini-3.5-flash-lite", ThinkingLevel.MINIMAL, editCommandSchema, maxTokens = 2048)
    }

    private val primaryPromptModel by lazy {
        buildModel("gemini-4-hydrogen", ThinkingLevel.LOW, imagePromptSchema, maxTokens = 2048)
    }

    private val fallbackPromptModel by lazy {
        buildModel("gemini-3.5-flash-lite", ThinkingLevel.MINIMAL, imagePromptSchema, maxTokens = 2048)
    }

    private fun buildModel(
        name: String,
        level: ThinkingLevel,
        schema: Schema,
        maxTokens: Int
    ): GenerativeModel = Firebase.ai.generativeModel(
        modelName = name,
        generationConfig = generationConfig {
            responseMimeType = "application/json"
            responseSchema = schema
            maxOutputTokens = maxTokens
            thinkingConfig = thinkingConfig {
                thinkingLevel = level
            }
        }
    )

    private fun isNonTransientAuthOrClientError(e: Throwable): Boolean {
        var cur: Throwable? = e
        while (cur != null) {
            val msg = cur.message.orEmpty().lowercase()
            if ("app check" in msg || "appcheck" in msg || NON_TRANSIENT_HTTP_REGEX.containsMatchIn(msg)) {
                return true
            }
            cur = cur.cause
        }
        return false
    }

    private fun isTransientFailure(e: Exception): Boolean {
        if (isNonTransientAuthOrClientError(e)) return false
        if (e is RequestTimeoutException || e is QuotaExceededException || e is IOException) return true
        if (e is UnknownException) {
            // UnknownException wraps Ktor/OkHttp/stream/decoding errors; retry via fallback or unary call.
            return true
        }
        if (e is ServerException) {
            val msg = e.message.orEmpty().lowercase()
            return TRANSIENT_HTTP_REGEX.containsMatchIn(msg) || TRANSIENT_PHRASES.any { it in msg }
        }
        return e.cause is IOException
    }

    private fun formatAiError(e: Exception): String {
        if (isAppCheckError(e)) {
            return if (BuildConfig.DEBUG) {
                "Firebase App Check rejected this debug build. Install the signed Release APK for direct phone use, or register this device's debug token in Firebase Console → App Check."
            } else {
                "Firebase App Check verification failed. Confirm reCAPTCHA Enterprise is enabled for this Android package and your release SHA-1/SHA-256 fingerprints are registered in Firebase Console."
            }
        }
        val cause = e.cause
        return if (e is UnknownException && cause != null) {
            val causeType = cause.javaClass.simpleName
            val causeMsg = cause.message?.takeIf { it.isNotBlank() } ?: e.message.orEmpty()
            "AI request failed ($causeType): $causeMsg"
        } else {
            e.localizedMessage ?: e.message ?: "AI request failed."
        }
    }

    private fun isAppCheckError(e: Throwable): Boolean {
        var cur: Throwable? = e
        while (cur != null) {
            val msg = cur.message.orEmpty().lowercase()
            if ("app check" in msg || "appcheck" in msg) return true
            cur = cur.cause
        }
        return false
    }

    private suspend fun streamWithFallback(
        primary: GenerativeModel,
        fallback: GenerativeModel,
        prompt: String,
        onChunk: (String) -> Unit = {}
    ): String = withContext(Dispatchers.IO) {
        suspend fun runStream(model: GenerativeModel): String {
            val buffer = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    buffer.append(delta)
                    onChunk(buffer.toString())
                }
            }
            return buffer.toString()
        }

        // 1. Primary streaming attempt (gemini-4-hydrogen, ThinkingLevel.LOW)
        try {
            return@withContext withTimeout(PRIMARY_TIMEOUT_MS) { runStream(primary) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary stream timed out; falling back to gemini-3.5-flash-lite", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(
                TAG,
                "Primary stream failed: ${e.javaClass.simpleName}: ${e.message} | cause=${e.cause?.javaClass?.name}: ${e.cause?.message}",
                e
            )
            if (!isTransientFailure(e)) throw e
        }

        // 2. Fallback streaming attempt (gemini-3.5-flash-lite, ThinkingLevel.MINIMAL)
        try {
            return@withContext withTimeout(FALLBACK_TIMEOUT_MS) { runStream(fallback) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Fallback stream timed out; attempting unary request", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(
                TAG,
                "Fallback stream failed: ${e.javaClass.simpleName}: ${e.message} | cause=${e.cause?.javaClass?.name}: ${e.cause?.message}",
                e
            )
            if (!isTransientFailure(e)) throw e
        }

        // 3. Final unary fallback (avoids SSE streaming framing issues inside UnknownException)
        return@withContext withTimeout(FALLBACK_TIMEOUT_MS) {
            val response = fallback.generateContent(prompt)
            response.text.orEmpty()
        }
    }

    suspend fun generateVideoPlan(
        prompt: String,
        durationSec: Int,
        aspectRatio: AspectRatioOption,
        style: VisualStyle,
        language: SupportedLanguage,
        onProgressNote: (String) -> Unit = {}
    ): Result<VideoProject> {
        return try {
            onProgressNote("Analyzing prompt, characters & action beats...")
            val desiredScenes = when {
                durationSec <= 20 -> 3
                durationSec <= 45 -> 4
                durationSec <= 90 -> 5
                else -> 6
            }
            val systemPrompt = """
                You are an expert film director and video production planner.
                Break the user's video description into a precise, consistent, ready-to-edit storyboard plan.
                Requirements:
                - Target total duration: $durationSec seconds across $desiredScenes scenes (durations should sum close to $durationSec).
                - Visual style: ${style.label}
                - Aspect ratio: ${aspectRatio.id} (${aspectRatio.platformHint})
                - Language & accent for dialogue: ${language.label}
                - Maintain EXACT character consistency (face, clothing, hairstyle, age) in EVERY scene description and imagePrompt.
                - Break actions into concrete timestamped cues (Walking, Smiling, Laughing, Picking up bag, Greeting, Pointing, etc.) relative to each scene start.
                - Give natural, expressive dialogue matching ${language.label} (including authentic Nigerian English or Pidgin cadence if requested).
                - Return valid JSON matching the schema.

                User prompt:
                $prompt
            """.trimIndent()

            val jsonText = streamWithFallback(primaryPlanModel, fallbackPlanModel, systemPrompt) { partial ->
                if (partial.length > 150) {
                    onProgressNote("Building scene-by-scene storyboard (${partial.length} chars)...")
                }
            }
            if (jsonText.isBlank()) {
                return Result.failure(IllegalStateException("AI returned an empty storyboard response."))
            }

            val root = JSONObject(jsonText)
            val characters = parseCharacters(root.optJSONArray("characters"), language.label)
            val scenes = parseScenes(root.optJSONArray("scenes"), language.label)
            if (scenes.isEmpty()) {
                return Result.failure(IllegalStateException("No scenes could be parsed from AI output."))
            }

            // Build timed subtitle cues from dialogue automatically
            val overlays = mutableListOf<TextOverlayCue>()
            var cursor = 0f
            scenes.forEach { scene ->
                scene.dialogues.forEach { d ->
                    overlays.add(
                        TextOverlayCue(
                            text = "${d.speaker}: ${d.text}",
                            startSec = cursor + d.startSec.coerceIn(0f, scene.effectiveDurationSec - 0.5f),
                            endSec = cursor + d.endSec.coerceIn(0.6f, scene.effectiveDurationSec),
                            position = TextPosition.BOTTOM,
                            isSubtitle = true
                        )
                    )
                }
                cursor += scene.effectiveDurationSec
            }

            // Attach recommended background music cue (user can synthesize WAV directly!)
            val musicPreset = root.optString("recommendedMusicPresetId", "music_classroom")
            val audioClips = mutableListOf(
                AudioClip(
                    title = "Background Music (${musicPreset.removePrefix("music_").replaceFirstChar { it.uppercase() }})",
                    trackType = AudioTrackType.MUSIC,
                    startSec = 0f,
                    durationSec = cursor.coerceAtLeast(10f),
                    volume = 0.45f,
                    autoDuck = true,
                    presetId = musicPreset
                )
            )
            val sfxArr = root.optJSONArray("recommendedSfxIds")
            if (sfxArr != null && sfxArr.length() > 0) {
                val addedPresets = mutableSetOf<String>()
                var sceneCursor = 0f
                val sceneStarts = scenes.map { s ->
                    val start = sceneCursor
                    sceneCursor += s.effectiveDurationSec
                    start
                }
                for (i in 0 until sfxArr.length().coerceAtMost(4)) {
                    val sfxId = sfxArr.optString(i).trim()
                    if (sfxId.isBlank() || !addedPresets.add(sfxId)) continue
                    val keyword = sfxId.removePrefix("sfx_").substringBefore('_').lowercase()
                    val matchedIdx = scenes.indexOfFirst { s ->
                        "${s.title} ${s.visualDescription} ${s.audioCueNote} ${s.actions.joinToString(" ") { it.action + " " + it.detail }}"
                            .lowercase()
                            .contains(keyword)
                    }.takeIf { it >= 0 } ?: (i % scenes.size)
                    val targetScene = scenes[matchedIdx]
                    val startAt = (sceneStarts[matchedIdx] + (targetScene.effectiveDurationSec * 0.25f)).coerceAtMost((cursor - 0.8f).coerceAtLeast(0f))
                    val sfxDur = when (sfxId) {
                        "sfx_classroom" -> 8.0f
                        "sfx_applause", "sfx_laughter", "sfx_footsteps" -> 3.0f
                        "sfx_bell" -> 2.2f
                        "sfx_door_open", "sfx_door_knock" -> 1.8f
                        "sfx_shutter" -> 0.8f
                        else -> 1.5f
                    }
                    audioClips.add(
                        AudioClip(
                            title = "SFX: ${sfxId.removePrefix("sfx_").replace('_', ' ').replaceFirstChar { it.uppercase() }}",
                            trackType = AudioTrackType.SFX,
                            startSec = startAt,
                            durationSec = sfxDur,
                            volume = 0.8f,
                            presetId = sfxId
                        )
                    )
                }
            }

            val project = VideoProject(
                title = root.optString("title").ifBlank { "Untitled AI Video" },
                prompt = prompt,
                style = style,
                aspectRatio = aspectRatio,
                language = language,
                targetDurationSec = durationSec,
                characters = characters,
                scenes = scenes,
                audioClips = audioClips,
                textOverlays = overlays
            )
            Result.success(project)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(
                TAG,
                "generateVideoPlan failed: ${e.javaClass.simpleName}: ${e.message} | cause=${e.cause?.javaClass?.name}: ${e.cause?.message}",
                e
            )
            Result.failure(IllegalStateException(formatAiError(e), e))
        }
    }

    suspend fun regenerateSingleScene(
        project: VideoProject,
        sceneIndex: Int,
        instruction: String
    ): Result<SceneClip> {
        return try {
            val oldScene = project.scenes.getOrNull(sceneIndex)
                ?: return Result.failure(IllegalArgumentException("Scene not found."))
            val charSummary = project.characters.joinToString("\n") {
                "- ${it.name} (${it.role}): ${it.appearance}, wearing ${it.clothing}, hair: ${it.hairstyle}, voice: ${it.voiceStyle}"
            }
            val prompt = """
                Regenerate ONLY Scene ${oldScene.sceneNumber} for the video "${project.title}".
                Keep these exact characters visually consistent:
                $charSummary
                Previous scene: "${oldScene.title}" at ${oldScene.location} — ${oldScene.visualDescription}
                Style: ${project.style.label} | Language: ${project.language.label} | Duration: ${oldScene.durationSec}s
                User revision request: $instruction

                Return a complete JSON object matching the schema with 1 scene in "scenes" array (keeping sceneNumber ${oldScene.sceneNumber}).
            """.trimIndent()

            val jsonText = streamWithFallback(primaryPlanModel, fallbackPlanModel, prompt)
            val root = JSONObject(jsonText)
            val scenes = parseScenes(root.optJSONArray("scenes"), project.language.label)
            val replacement = scenes.firstOrNull()
                ?: return Result.failure(IllegalStateException("AI did not return a revised scene."))
            Result.success(
                replacement.copy(
                    id = oldScene.id,
                    sceneNumber = oldScene.sceneNumber,
                    mediaPath = oldScene.mediaPath,
                    mediaIsVideo = oldScene.mediaIsVideo,
                    accentColorHex = oldScene.accentColorHex
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(
                TAG,
                "regenerateSingleScene failed: ${e.javaClass.simpleName}: ${e.message} | cause=${e.cause?.javaClass?.name}: ${e.cause?.message}",
                e
            )
            Result.failure(IllegalStateException(formatAiError(e), e))
        }
    }

    suspend fun interpretEditInstruction(
        instruction: String,
        project: VideoProject
    ): Result<AiEditAssistantResult> {
        return try {
            val sceneSummary = project.scenes.mapIndexed { idx, s ->
                "[$idx] Scene ${s.sceneNumber}: '${s.title}' (${s.effectiveDurationSec}s, filter=${s.filter.id}, transition=${s.transition.id})"
            }.joinToString("\n")

            val prompt = """
                You are an AI Video Editing Assistant inside OrivexCreative Studio mobile video editor.
                Translate the user's editing instruction into concrete editor commands.
                Current project: "${project.title}"
                Aspect ratio: ${project.aspectRatio.id}
                Total duration: ${project.totalDurationSec}s
                Scenes:
                $sceneSummary

                Allowed action types:
                - TRIM_START (number = seconds to remove from beginning)
                - BRIGHTNESS (number = delta e.g. 0.12 for brighter, -0.12 for darker)
                - CONTRAST (number = delta e.g. 0.15)
                - SATURATION (number = delta e.g. 0.2)
                - FILTER (value = NONE, CINEMATIC, WARM_GOLD, NOIR, VIBRANT, COOL_BLUE, VINTAGE)
                - ADD_MUSIC (value = music_afrobeat, music_classroom, music_cinematic, music_lofi, music_piano, music_upbeat; number = startSec)
                - ADD_SFX (value = sfx_door_open, sfx_door_knock, sfx_laughter, sfx_applause, sfx_classroom, sfx_footsteps, sfx_whoosh, sfx_chime, sfx_bell, sfx_shutter; number = startSec)
                - AUTO_SUBTITLES (value = "true" or "false")
                - RESIZE_SCENE (sceneIndex = 0-based index, number = deltaSec e.g. 2.0 or -1.5)
                - DIALOGUE_VOLUME (number = 0.0 to 1.5)
                - TRANSITION (sceneIndex = 0-based index, value = CUT, FADE_BLACK, CROSS_DISSOLVE, SLIDE_LEFT)
                - ASPECT_RATIO (value = 9:16, 16:9, or 1:1)
                - ADD_TEXT (value = text string, number = startSec)
                - SPEED (sceneIndex = 0-based index, number = 0.5 to 2.0)

                User instruction: "$instruction"
            """.trimIndent()

            val jsonText = streamWithFallback(primaryEditModel, fallbackEditModel, prompt)
            val root = JSONObject(jsonText)
            val explanation = root.optString("explanation", "Applied requested edit.")
            val arr = root.optJSONArray("actions") ?: JSONArray()
            val commands = mutableListOf<EditorActionCommand>()

            for (i in 0 until arr.length()) {
                val obj = arr.getJSONObject(i)
                val type = obj.optString("type")
                val value = obj.optString("value")
                val num = obj.optDouble("number", 0.0).toFloat()
                val idx = obj.optInt("sceneIndex", 0).coerceIn(0, (project.scenes.size - 1).coerceAtLeast(0))

                when (type) {
                    "TRIM_START" -> commands.add(EditorActionCommand.TrimStart(num.coerceAtLeast(0.5f)))
                    "BRIGHTNESS" -> commands.add(EditorActionCommand.AdjustBrightness(if (num == 0f) 0.12f else num))
                    "CONTRAST" -> commands.add(EditorActionCommand.AdjustContrast(if (num == 0f) 0.15f else num))
                    "SATURATION" -> commands.add(EditorActionCommand.AdjustSaturation(if (num == 0f) 0.2f else num))
                    "FILTER" -> commands.add(EditorActionCommand.ApplyFilter(FilterPreset.fromId(value)))
                    "ADD_MUSIC" -> commands.add(EditorActionCommand.AddMusic(value.ifBlank { "music_upbeat" }, num.coerceAtLeast(0f)))
                    "ADD_SFX" -> commands.add(EditorActionCommand.AddSfx(value.ifBlank { "sfx_chime" }, num.coerceAtLeast(0f)))
                    "AUTO_SUBTITLES" -> commands.add(EditorActionCommand.AutoSubtitles(!value.equals("false", true)))
                    "RESIZE_SCENE" -> commands.add(EditorActionCommand.ResizeScene(idx, if (num == 0f) 2f else num))
                    "DIALOGUE_VOLUME" -> commands.add(EditorActionCommand.AdjustDialogueVolume(if (num <= 0f) 1.0f else num.coerceIn(0.1f, 1.5f)))
                    "TRANSITION" -> commands.add(EditorActionCommand.SetTransition(idx, TransitionType.fromId(value)))
                    "ASPECT_RATIO" -> commands.add(EditorActionCommand.SetAspectRatio(AspectRatioOption.fromId(value)))
                    "ADD_TEXT" -> if (value.isNotBlank()) commands.add(EditorActionCommand.AddTextOverlay(value, num.coerceAtLeast(0f), num.coerceAtLeast(0f) + 3.5f))
                    "SPEED" -> commands.add(EditorActionCommand.SetSpeed(idx, num.coerceIn(0.5f, 2.0f)))
                }
            }
            Result.success(AiEditAssistantResult(explanation, commands))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(
                TAG,
                "interpretEditInstruction failed: ${e.javaClass.simpleName}: ${e.message} | cause=${e.cause?.javaClass?.name}: ${e.cause?.message}",
                e
            )
            Result.failure(IllegalStateException(formatAiError(e), e))
        }
    }

    suspend fun generateImageFrameDirection(
        description: String,
        style: VisualStyle,
        aspectRatio: AspectRatioOption
    ): Result<ImagePromptDirection> {
        return try {
            val prompt = """
                You are a cinematographer crafting an ultra-detailed, character-consistent keyframe image prompt.
                Description: $description
                Visual style: ${style.label}
                Aspect ratio: ${aspectRatio.id}
                Provide a crisp title, refinedPrompt suitable for free local open-source generators (SDXL / Flux Schnell), lighting notes, composition notes, and negativePrompt.
            """.trimIndent()
            val jsonText = streamWithFallback(primaryPromptModel, fallbackPromptModel, prompt)
            val root = JSONObject(jsonText)
            Result.success(
                ImagePromptDirection(
                    title = root.optString("title", "Keyframe Concept"),
                    refinedPrompt = root.optString("refinedPrompt", description),
                    lighting = root.optString("lighting", "Soft cinematic key light"),
                    composition = root.optString("composition", "Rule-of-thirds medium shot"),
                    negativePrompt = root.optString("negativePrompt", "blurry, watermark, distorted hands, low quality"),
                    colorHex = SCENE_COLORS[kotlin.math.abs(description.hashCode()) % SCENE_COLORS.size]
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(
                TAG,
                "generateImageFrameDirection failed: ${e.javaClass.simpleName}: ${e.message} | cause=${e.cause?.javaClass?.name}: ${e.cause?.message}",
                e
            )
            Result.failure(IllegalStateException(formatAiError(e), e))
        }
    }

    private fun parseCharacters(arr: JSONArray?, defaultAccent: String): List<CharacterProfile> {
        if (arr == null) return emptyList()
        val list = mutableListOf<CharacterProfile>()
        for (i in 0 until arr.length()) {
            val c = arr.getJSONObject(i)
            list.add(
                CharacterProfile(
                    name = c.optString("name", "Character ${i + 1}"),
                    role = c.optString("role", "Lead"),
                    appearance = c.optString("appearance"),
                    clothing = c.optString("clothing"),
                    hairstyle = c.optString("hairstyle"),
                    ageGroup = c.optString("ageGroup", "Adult"),
                    voiceStyle = c.optString("voiceStyle", "Natural warm voice"),
                    accent = c.optString("accent", defaultAccent)
                )
            )
        }
        return list
    }

    private fun parseScenes(arr: JSONArray?, defaultLang: String): List<SceneClip> {
        if (arr == null) return emptyList()
        val list = mutableListOf<SceneClip>()
        for (i in 0 until arr.length()) {
            val s = arr.getJSONObject(i)
            val duration = s.optDouble("durationSec", 8.0).toFloat().coerceIn(2f, 60f)
            val actions = mutableListOf<ActionCue>()
            val actArr = s.optJSONArray("actions") ?: JSONArray()
            for (j in 0 until actArr.length()) {
                val a = actArr.getJSONObject(j)
                actions.add(
                    ActionCue(
                        characterName = a.optString("characterName"),
                        action = a.optString("action"),
                        startOffsetSec = a.optDouble("startOffsetSec", 0.0).toFloat().coerceIn(0f, duration),
                        endOffsetSec = a.optDouble("endOffsetSec", 2.0).toFloat().coerceIn(0.5f, duration),
                        detail = a.optString("detail")
                    )
                )
            }
            val dialogues = mutableListOf<DialogueLine>()
            val dlgArr = s.optJSONArray("dialogues") ?: JSONArray()
            for (j in 0 until dlgArr.length()) {
                val d = dlgArr.getJSONObject(j)
                dialogues.add(
                    DialogueLine(
                        speaker = d.optString("speaker"),
                        text = d.optString("text"),
                        emotion = d.optString("emotion", "Natural"),
                        language = defaultLang,
                        startSec = d.optDouble("startSec", 0.0).toFloat().coerceIn(0f, duration),
                        endSec = d.optDouble("endSec", duration.coerceAtMost(3f).toDouble()).toFloat().coerceIn(0.5f, duration)
                    )
                )
            }
            list.add(
                SceneClip(
                    sceneNumber = s.optInt("sceneNumber", i + 1),
                    title = s.optString("title", "Scene ${i + 1}"),
                    visualDescription = s.optString("visualDescription"),
                    location = s.optString("location", "Studio"),
                    durationSec = duration,
                    cameraMotion = CameraMotion.fromId(s.optString("cameraMotion")),
                    transition = TransitionType.fromId(s.optString("transition")),
                    actions = actions,
                    dialogues = dialogues,
                    audioCueNote = s.optString("audioCueNote"),
                    accentColorHex = SCENE_COLORS[i % SCENE_COLORS.size],
                    imagePrompt = s.optString("imagePrompt")
                )
            )
        }
        return list
    }
}
