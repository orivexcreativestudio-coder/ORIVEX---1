package com.example.data

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import org.json.JSONArray
import org.json.JSONObject

class ProjectRepository(
    private val projectDao: ProjectDao,
    private val mediaDao: MediaDao,
    private val exportDao: ExportDao
) {
    val allProjects: Flow<List<VideoProject>> = projectDao.observeAll().map { rows ->
        rows.mapNotNull { row -> decodeProject(row.payloadJson) }
    }

    val allMedia: Flow<List<MediaLibraryItem>> = mediaDao.observeAll().map { rows ->
        rows.map {
            MediaLibraryItem(
                id = it.id,
                name = it.name,
                uriOrPath = it.uriOrPath,
                type = it.type,
                durationMs = it.durationMs,
                sizeBytes = it.sizeBytes,
                createdAt = it.createdAt
            )
        }
    }

    val allExports: Flow<List<ExportHistoryItem>> = exportDao.observeAll().map { rows ->
        rows.map {
            ExportHistoryItem(
                id = it.id,
                projectId = it.projectId,
                projectTitle = it.projectTitle,
                filePath = it.filePath,
                aspectRatio = it.aspectRatio,
                quality = it.quality,
                durationSec = it.durationSec,
                sizeBytes = it.sizeBytes,
                hasAudio = it.hasAudio,
                createdAt = it.createdAt
            )
        }
    }

    suspend fun saveProject(project: VideoProject) {
        val updated = project.copy(updatedAt = System.currentTimeMillis())
        projectDao.upsert(
            ProjectEntity(
                id = updated.id,
                title = updated.title,
                payloadJson = encodeProject(updated),
                updatedAt = updated.updatedAt
            )
        )
    }

    suspend fun deleteProject(id: String) {
        projectDao.deleteById(id)
    }

    suspend fun addMediaItem(item: MediaLibraryItem) {
        mediaDao.upsert(
            MediaEntity(
                id = item.id,
                name = item.name,
                uriOrPath = item.uriOrPath,
                type = item.type,
                durationMs = item.durationMs,
                sizeBytes = item.sizeBytes,
                createdAt = item.createdAt
            )
        )
    }

    suspend fun deleteMediaItem(id: String) {
        mediaDao.deleteById(id)
    }

    suspend fun addExportRecord(item: ExportHistoryItem) {
        exportDao.upsert(
            ExportEntity(
                id = item.id,
                projectId = item.projectId,
                projectTitle = item.projectTitle,
                filePath = item.filePath,
                aspectRatio = item.aspectRatio,
                quality = item.quality,
                durationSec = item.durationSec,
                sizeBytes = item.sizeBytes,
                hasAudio = item.hasAudio,
                createdAt = item.createdAt
            )
        )
    }

    suspend fun deleteExportRecord(id: String) {
        exportDao.deleteById(id)
    }

    suspend fun clearExportHistory() {
        exportDao.clearAll()
    }

    private fun encodeProject(p: VideoProject): String {
        val root = JSONObject()
        root.put("id", p.id)
        root.put("title", p.title)
        root.put("prompt", p.prompt)
        root.put("style", p.style.label)
        root.put("aspectRatio", p.aspectRatio.id)
        root.put("language", p.language.label)
        root.put("targetDurationSec", p.targetDurationSec)
        root.put("createdAt", p.createdAt)
        root.put("updatedAt", p.updatedAt)
        root.put("lastExportPath", p.lastExportPath ?: JSONObject.NULL)

        val chars = JSONArray()
        p.characters.forEach { c ->
            chars.put(JSONObject().apply {
                put("id", c.id)
                put("name", c.name)
                put("role", c.role)
                put("appearance", c.appearance)
                put("clothing", c.clothing)
                put("hairstyle", c.hairstyle)
                put("ageGroup", c.ageGroup)
                put("voiceStyle", c.voiceStyle)
                put("accent", c.accent)
            })
        }
        root.put("characters", chars)

        val scenes = JSONArray()
        p.scenes.forEach { s ->
            scenes.put(JSONObject().apply {
                put("id", s.id)
                put("sceneNumber", s.sceneNumber)
                put("title", s.title)
                put("visualDescription", s.visualDescription)
                put("location", s.location)
                put("durationSec", s.durationSec.toDouble())
                put("cameraMotion", s.cameraMotion.id)
                put("transition", s.transition.id)
                put("audioCueNote", s.audioCueNote)
                put("mediaPath", s.mediaPath ?: JSONObject.NULL)
                put("mediaIsVideo", s.mediaIsVideo)
                put("speed", s.speed.toDouble())
                put("rotationDeg", s.rotationDeg)
                put("isReversed", s.isReversed)
                put("isFreezeFrame", s.isFreezeFrame)
                put("trimStartSec", s.trimStartSec.toDouble())
                put("filter", s.filter.id)
                put("brightness", s.brightness.toDouble())
                put("contrast", s.contrast.toDouble())
                put("saturation", s.saturation.toDouble())
                put("accentColorHex", s.accentColorHex)
                put("imagePrompt", s.imagePrompt)
                put("generationStatus", s.generationStatus.id)
                put("generationProviderId", s.generationProviderId)
                put("generationError", s.generationError ?: JSONObject.NULL)
                put("referenceImagePath", s.referenceImagePath ?: JSONObject.NULL)
                put("characterSeed", s.characterSeed)

                val actions = JSONArray()
                s.actions.forEach { a ->
                    actions.put(JSONObject().apply {
                        put("id", a.id)
                        put("characterName", a.characterName)
                        put("action", a.action)
                        put("startOffsetSec", a.startOffsetSec.toDouble())
                        put("endOffsetSec", a.endOffsetSec.toDouble())
                        put("detail", a.detail)
                    })
                }
                put("actions", actions)

                val dialogues = JSONArray()
                s.dialogues.forEach { d ->
                    dialogues.put(JSONObject().apply {
                        put("id", d.id)
                        put("speaker", d.speaker)
                        put("text", d.text)
                        put("emotion", d.emotion)
                        put("language", d.language)
                        put("startSec", d.startSec.toDouble())
                        put("endSec", d.endSec.toDouble())
                        put("audioPath", d.audioPath ?: JSONObject.NULL)
                    })
                }
                put("dialogues", dialogues)
            })
        }
        root.put("scenes", scenes)

        val audio = JSONArray()
        p.audioClips.forEach { a ->
            audio.put(JSONObject().apply {
                put("id", a.id)
                put("title", a.title)
                put("trackType", a.trackType.name)
                put("startSec", a.startSec.toDouble())
                put("durationSec", a.durationSec.toDouble())
                put("filePath", a.filePath ?: JSONObject.NULL)
                put("volume", a.volume.toDouble())
                put("fadeInSec", a.fadeInSec.toDouble())
                put("fadeOutSec", a.fadeOutSec.toDouble())
                put("muted", a.muted)
                put("autoDuck", a.autoDuck)
                put("presetId", a.presetId ?: JSONObject.NULL)
                put("sourceDialogueId", a.sourceDialogueId ?: JSONObject.NULL)
            })
        }
        root.put("audioClips", audio)

        val overlays = JSONArray()
        p.textOverlays.forEach { t ->
            overlays.put(JSONObject().apply {
                put("id", t.id)
                put("text", t.text)
                put("startSec", t.startSec.toDouble())
                put("endSec", t.endSec.toDouble())
                put("position", t.position.name)
                put("isSubtitle", t.isSubtitle)
                put("textColorHex", t.textColorHex)
                put("bgColorHex", t.bgColorHex)
                put("fontSizeSp", t.fontSizeSp.toDouble())
                put("animation", t.animation)
            })
        }
        root.put("textOverlays", overlays)
        return root.toString()
    }

    private fun decodeProject(jsonStr: String): VideoProject? = runCatching {
        val root = JSONObject(jsonStr)
        val characters = mutableListOf<CharacterProfile>()
        val charArr = root.optJSONArray("characters") ?: JSONArray()
        for (i in 0 until charArr.length()) {
            val c = charArr.getJSONObject(i)
            characters.add(
                CharacterProfile(
                    id = c.optString("id"),
                    name = c.optString("name"),
                    role = c.optString("role"),
                    appearance = c.optString("appearance"),
                    clothing = c.optString("clothing"),
                    hairstyle = c.optString("hairstyle"),
                    ageGroup = c.optString("ageGroup"),
                    voiceStyle = c.optString("voiceStyle"),
                    accent = c.optString("accent", "Nigerian English")
                )
            )
        }

        val scenes = mutableListOf<SceneClip>()
        val sceneArr = root.optJSONArray("scenes") ?: JSONArray()
        for (i in 0 until sceneArr.length()) {
            val s = sceneArr.getJSONObject(i)
            val actions = mutableListOf<ActionCue>()
            val actArr = s.optJSONArray("actions") ?: JSONArray()
            for (j in 0 until actArr.length()) {
                val a = actArr.getJSONObject(j)
                actions.add(
                    ActionCue(
                        id = a.optString("id"),
                        characterName = a.optString("characterName"),
                        action = a.optString("action"),
                        startOffsetSec = a.optDouble("startOffsetSec", 0.0).toFloat(),
                        endOffsetSec = a.optDouble("endOffsetSec", 2.0).toFloat(),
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
                        id = d.optString("id"),
                        speaker = d.optString("speaker"),
                        text = d.optString("text"),
                        emotion = d.optString("emotion", "Natural"),
                        language = d.optString("language", "Nigerian English"),
                        startSec = d.optDouble("startSec", 0.0).toFloat(),
                        endSec = d.optDouble("endSec", 2.0).toFloat(),
                        audioPath = d.optStringOrNull("audioPath")
                    )
                )
            }
            scenes.add(
                SceneClip(
                    id = s.optString("id"),
                    sceneNumber = s.optInt("sceneNumber", i + 1),
                    title = s.optString("title"),
                    visualDescription = s.optString("visualDescription"),
                    location = s.optString("location"),
                    durationSec = s.optDouble("durationSec", 6.0).toFloat(),
                    cameraMotion = CameraMotion.fromId(s.optString("cameraMotion")),
                    transition = TransitionType.fromId(s.optString("transition")),
                    actions = actions,
                    dialogues = dialogues,
                    audioCueNote = s.optString("audioCueNote"),
                    mediaPath = s.optStringOrNull("mediaPath"),
                    mediaIsVideo = s.optBoolean("mediaIsVideo", false),
                    speed = s.optDouble("speed", 1.0).toFloat(),
                    rotationDeg = s.optInt("rotationDeg", 0),
                    isReversed = s.optBoolean("isReversed", false),
                    isFreezeFrame = s.optBoolean("isFreezeFrame", false),
                    trimStartSec = s.optDouble("trimStartSec", 0.0).toFloat(),
                    filter = FilterPreset.fromId(s.optString("filter")),
                    brightness = s.optDouble("brightness", 0.0).toFloat(),
                    contrast = s.optDouble("contrast", 1.0).toFloat(),
                    saturation = s.optDouble("saturation", 1.0).toFloat(),
                    accentColorHex = s.optLong("accentColorHex", 0xFF0E7490),
                    imagePrompt = s.optString("imagePrompt"),
                    generationStatus = SceneGenerationStatus.fromId(s.optString("generationStatus")),
                    generationProviderId = s.optString("generationProviderId"),
                    generationError = s.optStringOrNull("generationError"),
                    referenceImagePath = s.optStringOrNull("referenceImagePath"),
                    characterSeed = s.optLong("characterSeed", 0L)
                )
            )
        }

        val audioClips = mutableListOf<AudioClip>()
        val audioArr = root.optJSONArray("audioClips") ?: JSONArray()
        for (i in 0 until audioArr.length()) {
            val a = audioArr.getJSONObject(i)
            val trackType = runCatching { AudioTrackType.valueOf(a.optString("trackType")) }
                .getOrDefault(AudioTrackType.MUSIC)
            audioClips.add(
                AudioClip(
                    id = a.optString("id"),
                    title = a.optString("title"),
                    trackType = trackType,
                    startSec = a.optDouble("startSec", 0.0).toFloat(),
                    durationSec = a.optDouble("durationSec", 5.0).toFloat(),
                    filePath = a.optStringOrNull("filePath"),
                    volume = a.optDouble("volume", 0.85).toFloat(),
                    fadeInSec = a.optDouble("fadeInSec", 0.2).toFloat(),
                    fadeOutSec = a.optDouble("fadeOutSec", 0.4).toFloat(),
                    muted = a.optBoolean("muted", false),
                    autoDuck = a.optBoolean("autoDuck", true),
                    presetId = a.optStringOrNull("presetId"),
                    sourceDialogueId = a.optStringOrNull("sourceDialogueId")
                )
            )
        }

        val overlays = mutableListOf<TextOverlayCue>()
        val ovArr = root.optJSONArray("textOverlays") ?: JSONArray()
        for (i in 0 until ovArr.length()) {
            val t = ovArr.getJSONObject(i)
            val pos = runCatching { TextPosition.valueOf(t.optString("position")) }
                .getOrDefault(TextPosition.BOTTOM)
            overlays.add(
                TextOverlayCue(
                    id = t.optString("id"),
                    text = t.optString("text"),
                    startSec = t.optDouble("startSec", 0.0).toFloat(),
                    endSec = t.optDouble("endSec", 3.0).toFloat(),
                    position = pos,
                    isSubtitle = t.optBoolean("isSubtitle", true),
                    textColorHex = t.optLong("textColorHex", 0xFFFFFFFF),
                    bgColorHex = t.optLong("bgColorHex", 0xAA000000),
                    fontSizeSp = t.optDouble("fontSizeSp", 20.0).toFloat(),
                    animation = t.optString("animation", "Fade")
                )
            )
        }

        VideoProject(
            id = root.optString("id"),
            title = root.optString("title"),
            prompt = root.optString("prompt"),
            style = VisualStyle.fromLabel(root.optString("style")),
            aspectRatio = AspectRatioOption.fromId(root.optString("aspectRatio")),
            language = SupportedLanguage.fromLabel(root.optString("language")),
            targetDurationSec = root.optInt("targetDurationSec", 60),
            characters = characters,
            scenes = scenes,
            audioClips = audioClips,
            textOverlays = overlays,
            createdAt = root.optLong("createdAt", System.currentTimeMillis()),
            updatedAt = root.optLong("updatedAt", System.currentTimeMillis()),
            lastExportPath = root.optStringOrNull("lastExportPath")
        )
    }.getOrNull()

    private fun JSONObject.optStringOrNull(key: String): String? {
        if (!has(key) || isNull(key)) return null
        val v = optString(key)
        return v.takeIf { it.isNotBlank() && it != "null" }
    }
}
