package com.example.media.providers

import android.content.Context
import android.util.Base64
import com.example.data.CharacterProfile
import com.example.data.SceneClip
import com.example.data.SceneGenerationStatus
import com.example.data.VideoGenerationMode
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.net.URI
import java.util.concurrent.TimeUnit
import kotlin.math.abs

/**
 * Adapter for connecting ReelCraft to YOUR OWN free, open-source self-hosted video server
 * running on a PC, home lab, or personal GPU box (e.g., Wan 2.1, LTX-Video, CogVideoX, SVD).
 *
 * Supported backend contracts (zero paid API keys required):
 * 1. Generic Open-Source Video Bridge (`GET /health`, `POST /generate`, optional `GET /jobs/{id}`):
 *    - Accepts JSON with `prompt`, `negative_prompt`, `mode` ("text_to_video" / "image_to_video"),
 *      `width`, `height`, `duration_sec`, `seed`, `character_sheet`, and optional `image_base64`.
 *    - Responds with either raw `video/mp4` bytes OR JSON `{ video_url | video_base64 | job_id }`.
 * 2. ComfyUI Health Detection (`GET /system_stats`):
 *    - Detects ComfyUI instances and guides the user to run the lightweight bridge endpoint for
 *      direct one-tap scene rendering (documented in README.md).
 */
class SelfHostedOpenSourceProvider(
    private val context: Context
) : VideoGenerationProvider {

    private val client = OkHttpClient.Builder()
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(180, TimeUnit.SECONDS)
        .writeTimeout(60, TimeUnit.SECONDS)
        .build()

    override val info = VideoProviderInfo(
        id = PROVIDER_ID,
        name = "Self-Hosted Open-Source Server",
        shortLabel = "Open-Source GPU (T2V/I2V)",
        description = "Connects to your own free open-source server (Wan 2.1, LTX-Video, CogVideoX, SVD, or ComfyUI bridge) over HTTPS or localhost. Sends character-locked prompts and downloads generated MP4 clips directly to your phone.",
        kind = ProviderKind.SELF_HOSTED_OPEN_SOURCE,
        supportsTextToVideo = true,
        supportsImageToVideo = true,
        supportsCharacterConsistency = true,
        requiresServer = true,
        hardwareRequirement = "PC/Server with 12–24 GB VRAM GPU (free open-source weights)",
        licenseNote = "Free BYO server · No subscriptions, tokens, or third-party billing",
        honestLimitation = "Requires you to run an open-source video server on your own hardware (or HTTPS tunnel). External HTTP URLs require HTTPS for security; localhost/127.0.0.1/10.0.2.2 allow HTTP."
    )

    override suspend fun checkAvailability(serverUrl: String): ProviderAvailability = withContext(Dispatchers.IO) {
        val normalized = normalizeAndValidateUrl(serverUrl)
            ?: return@withContext ProviderAvailability(
                isAvailable = false,
                statusLabel = "Server URL Needed",
                detail = "Enter your self-hosted HTTPS server URL (or http://127.0.0.1:8000) to connect."
            )

        val uri = runCatching { URI(normalized) }.getOrNull()
        val host = uri?.host?.lowercase().orEmpty()
        val isLoopback = host == "localhost" || host == "127.0.0.1" || host == "10.0.2.2"
        if (uri?.scheme?.lowercase() == "http" && !isLoopback) {
            return@withContext ProviderAvailability(
                isAvailable = false,
                statusLabel = "HTTPS Required",
                detail = "Android blocks unencrypted http:// traffic to external hosts ($host). Use https:// (e.g., Cloudflare Tunnel or Tailscale HTTPS) or local http://127.0.0.1 / 10.0.2.2."
            )
        }

        // 1. Try generic ReelCraft Open-Source Bridge `/health`
        val healthResult = runCatching {
            val req = Request.Builder().url("$normalized/health").get().build()
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) {
                    return@use null
                }
                val body = resp.body?.string().orEmpty()
                val json = runCatching { JSONObject(body) }.getOrNull()
                val models = mutableListOf<String>()
                json?.optJSONArray("models")?.let { arr ->
                    for (i in 0 until arr.length()) {
                        models.add(arr.optString(i))
                    }
                }
                val status = json?.optString("model").orEmpty()
                if (status.isNotBlank() && !models.contains(status)) models.add(0, status)
                ProviderAvailability(
                    isAvailable = true,
                    statusLabel = "Connected",
                    detail = "Bridge online at $normalized" + if (models.isNotEmpty()) " · ${models.joinToString(", ")}" else "",
                    detectedModels = models
                )
            }
        }.getOrNull()

        if (healthResult != null) return@withContext healthResult

        // 2. Fallback: detect ComfyUI `/system_stats`
        val comfyResult = runCatching {
            val req = Request.Builder().url("$normalized/system_stats").get().build()
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@use null
                val body = resp.body?.string().orEmpty()
                val json = runCatching { JSONObject(body) }.getOrNull()
                val deviceName = json?.optJSONArray("devices")
                    ?.optJSONObject(0)
                    ?.optString("name")
                    ?.ifBlank { "GPU detected" }
                    ?: "ComfyUI detected"
                ProviderAvailability(
                    isAvailable = true,
                    statusLabel = "ComfyUI Found",
                    detail = "Detected ComfyUI ($deviceName). Enable the ReelCraft /generate bridge route (see README) for one-tap MP4 downloads.",
                    detectedModels = listOf("ComfyUI ($deviceName)")
                )
            }
        }

        val comfy = comfyResult.getOrNull()
        if (comfy != null) return@withContext comfy

        val err = comfyResult.exceptionOrNull()?.localizedMessage ?: "No /health or /system_stats response."
        ProviderAvailability(
            isAvailable = false,
            statusLabel = "Unreachable",
            detail = "Could not reach $normalized ($err). Verify your server is running and uses HTTPS (or localhost)."
        )
    }

    override suspend fun generateSceneClip(
        request: SceneGenerationRequest,
        onProgress: (Float, String) -> Unit
    ): Result<GeneratedSceneAsset> = withContext(Dispatchers.IO) {
        val baseUrl = normalizeAndValidateUrl(request.serverUrl)
            ?: return@withContext Result.failure(
                IllegalArgumentException("Enter a valid self-hosted HTTPS server URL (or http://127.0.0.1:8000) before generating AI video clips.")
            )

        val scene = request.scene
        val seed = if (request.seed != 0L) request.seed else abs(request.project.id.hashCode().toLong() * 31L + 7919L)
        val (width, height) = request.aspectRatio.dimensionsForQuality(request.quality)

        // Build character-consistent prompt
        val fullPrompt = buildCharacterConsistentPrompt(scene, request.characters, request.project.style.label)

        // Prepare optional base64 reference image for Image-to-Video (I2V)
        var imageBase64: String? = null
        if (request.mode == VideoGenerationMode.IMAGE_TO_VIDEO) {
            val refPath = request.referenceImagePath ?: scene.mediaPath?.takeIf { !scene.mediaIsVideo }
            if (refPath.isNullOrBlank()) {
                return@withContext Result.failure(
                    IllegalStateException("Image-to-Video requires a reference image attached to Scene ${scene.sceneNumber}. Attach a photo or switch to Text-to-Video.")
                )
            }
            onProgress(0.15f, "Encoding reference frame for I2V Scene ${scene.sceneNumber}...")
            imageBase64 = encodeFileToBase64(refPath)
                ?: return@withContext Result.failure(
                    IllegalStateException("Could not read reference image for Scene ${scene.sceneNumber}.")
                )
        }

        val payload = JSONObject().apply {
            put("prompt", fullPrompt)
            put("negative_prompt", "blurry, flickering face, distorted anatomy, inconsistent clothing, watermark, low quality, text artifact")
            put("mode", if (request.mode == VideoGenerationMode.IMAGE_TO_VIDEO) "image_to_video" else "text_to_video")
            put("width", width)
            put("height", height)
            put("duration_sec", scene.effectiveDurationSec.coerceIn(1f, 15f).toDouble())
            put("fps", 16)
            put("seed", seed)
            put("scene_number", scene.sceneNumber)
            put("camera_motion", scene.cameraMotion.label)
            put("character_sheet", JSONArray().apply {
                request.characters.forEach { c ->
                    put(JSONObject().apply {
                        put("name", c.name)
                        put("appearance", c.appearance)
                        put("clothing", c.clothing)
                        put("hairstyle", c.hairstyle)
                        put("age_group", c.ageGroup)
                    })
                }
            })
            if (imageBase64 != null) {
                put("image_base64", imageBase64)
            }
        }

        onProgress(0.28f, "Sending Scene ${scene.sceneNumber} (${request.mode.label}) to open-source server...")

        val mediaDir = File(context.filesDir, "media").apply { mkdirs() }
        val outputFile = File(mediaDir, "gen_scene_${scene.sceneNumber}_${System.currentTimeMillis()}.mp4")

        runCatching {
            val httpReq = Request.Builder()
                .url("$baseUrl/generate")
                .post(payload.toString().toRequestBody("application/json; charset=utf-8".toMediaType()))
                .build()

            client.newCall(httpReq).execute().use { resp ->
                if (!resp.isSuccessful) {
                    val errText = resp.body?.string()?.take(240).orEmpty()
                    throw IllegalStateException("Server returned HTTP ${resp.code}: ${errText.ifBlank { resp.message }}")
                }

                val contentType = resp.header("Content-Type").orEmpty().lowercase()
                if (contentType.contains("video/") || contentType.contains("octet-stream")) {
                    onProgress(0.8f, "Downloading MP4 clip for Scene ${scene.sceneNumber}...")
                    resp.body?.byteStream()?.use { input ->
                        FileOutputStream(outputFile).use { out -> input.copyTo(out) }
                    } ?: throw IllegalStateException("Empty video response from server.")
                } else {
                    val bodyStr = resp.body?.string().orEmpty()
                    val json = JSONObject(bodyStr)
                    when {
                        json.has("video_base64") && !json.isNull("video_base64") -> {
                            onProgress(0.8f, "Decoding generated MP4 for Scene ${scene.sceneNumber}...")
                            val b64 = json.getString("video_base64").substringAfter("base64,")
                            val bytes = Base64.decode(b64, Base64.DEFAULT)
                            outputFile.writeBytes(bytes)
                        }
                        json.has("video_url") && !json.isNull("video_url") -> {
                            val rawUrl = json.getString("video_url")
                            val downloadUrl = if (rawUrl.startsWith("http://") || rawUrl.startsWith("https://")) {
                                normalizeAndValidateUrl(rawUrl)
                                    ?: throw IllegalStateException("Server returned an unsafe download URL.")
                            } else {
                                "$baseUrl/${rawUrl.trimStart('/')}"
                            }
                            onProgress(0.8f, "Downloading MP4 from server for Scene ${scene.sceneNumber}...")
                            downloadFile(downloadUrl, outputFile)
                        }
                        json.has("job_id") && !json.isNull("job_id") -> {
                            val jobId = json.getString("job_id")
                            pollJobUntilReady(baseUrl, jobId, outputFile, scene.sceneNumber, onProgress)
                        }
                        else -> throw IllegalStateException("Server JSON response missing video_url, video_base64, or job_id.")
                    }
                }
            }

            if (!outputFile.exists() || outputFile.length() < 1024L) {
                throw IllegalStateException("Downloaded video file is empty or incomplete.")
            }

            onProgress(1f, "AI video clip ready for Scene ${scene.sceneNumber}")
            GeneratedSceneAsset(
                mediaPath = outputFile.absolutePath,
                isVideo = true,
                status = SceneGenerationStatus.READY_VIDEO,
                providerId = PROVIDER_ID,
                characterSeed = seed,
                summaryNote = "Downloaded generated MP4 clip via ${request.mode.label} (${outputFile.length() / 1024} KB)."
            )
        }.onFailure {
            runCatching { outputFile.delete() }
        }
    }

    private suspend fun pollJobUntilReady(
        baseUrl: String,
        jobId: String,
        outputFile: File,
        sceneNumber: Int,
        onProgress: (Float, String) -> Unit
    ) {
        val safeJobId = jobId.replace(Regex("[^a-zA-Z0-9_-]"), "")
        if (safeJobId.isBlank()) throw IllegalStateException("Invalid server job ID.")

        repeat(90) { attempt ->
            kotlinx.coroutines.currentCoroutineContext().ensureActive()
            delay(2_000L)
            kotlinx.coroutines.currentCoroutineContext().ensureActive()
            val req = Request.Builder().url("$baseUrl/jobs/$safeJobId").get().build()
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) {
                    throw IllegalStateException("Job poll failed with HTTP ${resp.code}")
                }
                val json = JSONObject(resp.body?.string().orEmpty())
                val status = json.optString("status").lowercase()
                val pct = json.optDouble("progress", (attempt / 90.0)).toFloat().coerceIn(0.3f, 0.92f)
                onProgress(pct, "Generating AI clip for Scene $sceneNumber ($status)...")

                when (status) {
                    "completed", "done", "succeeded", "ready" -> {
                        val videoUrl = json.optString("video_url").takeIf { it.isNotBlank() }
                        val videoB64 = json.optString("video_base64").takeIf { it.isNotBlank() }
                        when {
                            videoB64 != null -> {
                                outputFile.writeBytes(Base64.decode(videoB64.substringAfter("base64,"), Base64.DEFAULT))
                                return
                            }
                            videoUrl != null -> {
                                val resolved = if (videoUrl.startsWith("http")) {
                                    normalizeAndValidateUrl(videoUrl)
                                        ?: throw IllegalStateException("Unsafe job video URL.")
                                } else {
                                    "$baseUrl/${videoUrl.trimStart('/')}"
                                }
                                downloadFile(resolved, outputFile)
                                return
                            }
                            else -> throw IllegalStateException("Completed job did not include video_url or video_base64.")
                        }
                    }
                    "failed", "error" -> {
                        throw IllegalStateException(json.optString("error", "Remote server failed to generate scene."))
                    }
                }
            }
        }
        throw IllegalStateException("Timed out waiting for Scene $sceneNumber generation job.")
    }

    private fun downloadFile(url: String, outputFile: File) {
        val req = Request.Builder().url(url).get().build()
        client.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) throw IllegalStateException("Failed to download clip (HTTP ${resp.code})")
            resp.body?.byteStream()?.use { input ->
                FileOutputStream(outputFile).use { out -> input.copyTo(out) }
            } ?: throw IllegalStateException("Downloaded clip body was empty.")
        }
    }

    private fun encodeFileToBase64(path: String): String? = runCatching {
        val bytes = when {
            path.startsWith("content://") || path.startsWith("file://") -> {
                context.contentResolver.openInputStream(android.net.Uri.parse(path))?.use { it.readBytes() }
            }
            else -> File(path).takeIf { it.exists() }?.readBytes()
        } ?: return@runCatching null
        Base64.encodeToString(bytes, Base64.NO_WRAP)
    }.getOrNull()

    private fun buildCharacterConsistentPrompt(
        scene: SceneClip,
        characters: List<CharacterProfile>,
        styleLabel: String
    ): String {
        val base = scene.imagePrompt.ifBlank { scene.visualDescription }
        val charDetails = if (characters.isEmpty()) "" else {
            " Characters (keep identical across scenes): " + characters.joinToString("; ") { c ->
                "${c.name}, ${c.ageGroup}, ${c.appearance}, wearing ${c.clothing}, ${c.hairstyle} hair"
            }
        }
        val actionText = if (scene.actions.isEmpty()) "" else {
            " Motion: " + scene.actions.joinToString(", ") { "${it.characterName} ${it.action} (${it.detail})" }
        }
        return "$styleLabel video shot. Setting: ${scene.location}. Camera: ${scene.cameraMotion.label}. $base$charDetails$actionText"
    }

    companion object {
        const val PROVIDER_ID = "self_hosted_open_source"

        fun normalizeAndValidateUrl(raw: String): String? {
            val trimmed = raw.trim().trimEnd('/')
            if (trimmed.isBlank()) return null
            return runCatching {
                val uri = URI(trimmed)
                val scheme = uri.scheme?.lowercase() ?: return null
                val host = uri.host?.lowercase() ?: return null
                if (scheme != "https" && scheme != "http") return null
                if (host.isBlank()) return null
                trimmed
            }.getOrNull()
        }
    }
}
