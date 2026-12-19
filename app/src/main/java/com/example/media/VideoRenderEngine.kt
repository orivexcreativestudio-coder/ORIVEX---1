package com.example.media

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.LinearGradient
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.media.MediaCodec
import android.media.MediaCodecInfo
import android.media.MediaCodecList
import android.media.MediaFormat
import android.media.MediaMetadataRetriever
import android.media.MediaMuxer
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import androidx.core.content.FileProvider
import com.example.data.AspectRatioOption
import com.example.data.AudioClip
import com.example.data.AudioTrackType
import com.example.data.CameraMotion
import com.example.data.CharacterProfile
import com.example.data.ExportQuality
import com.example.data.FilterPreset
import com.example.data.SceneClip
import com.example.data.TextOverlayCue
import com.example.data.TextPosition
import com.example.data.TransitionType
import com.example.data.VideoProject
import com.example.data.formatTimecode
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileInputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.coroutines.coroutineContext
import kotlin.math.PI
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

data class RenderConfig(
    val aspectRatio: AspectRatioOption,
    val quality: ExportQuality,
    val fps: Int = 15,
    val burnSubtitles: Boolean = true,
    val includeAudio: Boolean = true,
    val showAnimaticBadge: Boolean = true
)

data class RenderProgress(
    val fraction: Float,
    val stageLabel: String,
    val framesDone: Int,
    val totalFrames: Int
)

data class RenderResult(
    val file: File,
    val durationSec: Float,
    val width: Int,
    val height: Int,
    val hasAudioTrack: Boolean,
    val sizeBytes: Long
)

object VideoRenderEngine {
    private const val AUDIO_SAMPLE_RATE = 22050
    private const val AUDIO_BITRATE = 64_000

    suspend fun exportProjectToMp4(
        context: Context,
        project: VideoProject,
        config: RenderConfig,
        onProgress: (RenderProgress) -> Unit
    ): RenderResult = withContext(Dispatchers.Default) {
        if (project.scenes.isEmpty()) {
            throw IllegalArgumentException("Add at least one scene before exporting.")
        }

        val (rawW, rawH) = config.aspectRatio.dimensionsForQuality(config.quality)
        // Align to 16px macroblock boundaries for broadest H.264 encoder compatibility
        val width = (rawW / 16) * 16
        val height = (rawH / 16) * 16
        val fps = config.fps.coerceIn(10, 30)
        val totalDurationSec = project.totalDurationSec.coerceAtLeast(1f)
        val totalFrames = (totalDurationSec * fps).toInt().coerceAtLeast(fps)

        val exportDir = File(context.filesDir, "exports").apply { mkdirs() }
        val safeTitle = project.title.lowercase().replace(Regex("[^a-z0-9]+"), "_").trim('_').ifBlank { "orivexcreative_studio_video" }
        val outputFile = File(exportDir, "${safeTitle}_${System.currentTimeMillis()}.mp4")

        val audioPcm: ShortArray? = if (config.includeAudio && project.audioClips.any { !it.muted && it.filePath != null }) {
            onProgress(RenderProgress(0.03f, "Mixing audio tracks (voice, music & SFX)...", 0, totalFrames))
            mixTimelineAudio(project, totalDurationSec)
        } else null

        val hasAudio = audioPcm != null && audioPcm.isNotEmpty()
        var videoEncoder: MediaCodec? = null
        var audioEncoder: MediaCodec? = null
        var muxer: MediaMuxer? = null
        var muxerStarted = false
        var muxerStopAttempted = false
        var videoTrackIndex = -1
        var audioTrackIndex = -1
        var videoSamplesWritten = 0
        var audioSamplesWritten = 0

        val loadedBitmaps = mutableMapOf<String, Bitmap?>()
        val videoRetrievers = mutableMapOf<String, MediaMetadataRetriever?>()

        try {
            // Prepare image bitmaps and video retrievers up front
            project.scenes.forEach { scene ->
                val path = scene.mediaPath ?: return@forEach
                if (scene.mediaIsVideo) {
                    if (!videoRetrievers.containsKey(path)) {
                        videoRetrievers[path] = runCatching {
                            MediaMetadataRetriever().apply {
                                val uri = Uri.parse(path)
                                if (uri.scheme == "content" || uri.scheme == "file") {
                                    setDataSource(context, uri)
                                } else {
                                    setDataSource(path)
                                }
                            }
                        }.getOrNull()
                    }
                } else {
                    if (!loadedBitmaps.containsKey(path)) {
                        loadedBitmaps[path] = decodeSampledBitmap(context, path, width, height)
                    }
                }
            }

            // Pick compatible YUV420 color format for H.264 encoder
            val (codecName, colorFormat) = findAvcEncoderAndFormat()
            val vFormat = MediaFormat.createVideoFormat(MediaFormat.MIMETYPE_VIDEO_AVC, width, height).apply {
                setInteger(MediaFormat.KEY_COLOR_FORMAT, colorFormat)
                setInteger(MediaFormat.KEY_BIT_RATE, config.quality.bitrateBps)
                setInteger(MediaFormat.KEY_FRAME_RATE, fps)
                setInteger(MediaFormat.KEY_I_FRAME_INTERVAL, 2)
            }
            videoEncoder = if (codecName != null) {
                MediaCodec.createByCodecName(codecName)
            } else {
                MediaCodec.createEncoderByType(MediaFormat.MIMETYPE_VIDEO_AVC)
            }
            videoEncoder.configure(vFormat, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
            videoEncoder.start()

            var audioTrackConfigured = false
            if (hasAudio) {
                runCatching {
                    val aFormat = MediaFormat.createAudioFormat(
                        MediaFormat.MIMETYPE_AUDIO_AAC,
                        AUDIO_SAMPLE_RATE,
                        1
                    ).apply {
                        setInteger(MediaFormat.KEY_AAC_PROFILE, MediaCodecInfo.CodecProfileLevel.AACObjectLC)
                        setInteger(MediaFormat.KEY_BIT_RATE, AUDIO_BITRATE)
                        setInteger(MediaFormat.KEY_MAX_INPUT_SIZE, 16384)
                    }
                    audioEncoder = MediaCodec.createEncoderByType(MediaFormat.MIMETYPE_AUDIO_AAC).apply {
                        configure(aFormat, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
                        start()
                    }
                    audioTrackConfigured = true
                }.onFailure {
                    runCatching { audioEncoder?.release() }
                    audioEncoder = null
                }
            }

            muxer = null
            var videoOutputFormat: MediaFormat? = null
            var audioOutputFormat: MediaFormat? = null
            var lastVideoPtsUs = -1L
            var lastAudioPtsUs = -1L
            val vBufferInfo = MediaCodec.BufferInfo()
            val aBufferInfo = MediaCodec.BufferInfo()

            data class QueuedSample(val data: ByteArray, val size: Int, val presentationTimeUs: Long, val flags: Int)
            val pendingVideoSamples = ArrayDeque<QueuedSample>()
            val pendingAudioSamples = ArrayDeque<QueuedSample>()

            val frameBitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(frameBitmap)
            val argbBuffer = IntArray(width * height)
            val semiPlanar = (colorFormat == MediaCodecInfo.CodecCapabilities.COLOR_FormatYUV420SemiPlanar)
            var stride = width
            var sliceHeight = height
            var yuvBuffer = ByteArray(stride * sliceHeight * 3 / 2)

            runCatching {
                val inputFmt = videoEncoder.inputFormat
                if (inputFmt.containsKey(MediaFormat.KEY_STRIDE)) {
                    stride = inputFmt.getInteger(MediaFormat.KEY_STRIDE).coerceAtLeast(width)
                }
                if (inputFmt.containsKey(MediaFormat.KEY_SLICE_HEIGHT)) {
                    sliceHeight = inputFmt.getInteger(MediaFormat.KEY_SLICE_HEIGHT).coerceAtLeast(height)
                }
                if (stride * sliceHeight * 3 / 2 > yuvBuffer.size) {
                    yuvBuffer = ByteArray(stride * sliceHeight * 3 / 2)
                }
            }

            fun writeSampleSafe(isVideo: Boolean, buffer: ByteBuffer, size: Int, rawPtsUs: Long, rawFlags: Int) {
                val activeMuxer = muxer ?: return
                if (!muxerStarted || size <= 0) return
                val trackIndex = if (isVideo) videoTrackIndex else audioTrackIndex
                if (trackIndex < 0) return

                // Strip EOS flag so MPEG4Writer does not mark the track done prematurely before muxer.stop()
                val cleanFlags = rawFlags and MediaCodec.BUFFER_FLAG_END_OF_STREAM.inv()
                val lastPts = if (isVideo) lastVideoPtsUs else lastAudioPtsUs
                val safePts = if (lastPts >= 0L && rawPtsUs <= lastPts) lastPts + 1L else rawPtsUs.coerceAtLeast(0L)
                val info = MediaCodec.BufferInfo().apply {
                    set(buffer.position(), size, safePts, cleanFlags)
                }
                activeMuxer.writeSampleData(trackIndex, buffer, info)
                if (isVideo) {
                    lastVideoPtsUs = safePts
                    videoSamplesWritten++
                } else {
                    lastAudioPtsUs = safePts
                    audioSamplesWritten++
                }
            }

            fun flushPendingSamples() {
                if (!muxerStarted) return
                while (pendingAudioSamples.isNotEmpty() && audioTrackIndex >= 0) {
                    val s = pendingAudioSamples.removeFirst()
                    writeSampleSafe(
                        isVideo = false,
                        buffer = ByteBuffer.wrap(s.data, 0, s.size),
                        size = s.size,
                        rawPtsUs = s.presentationTimeUs,
                        rawFlags = s.flags
                    )
                }
                while (pendingVideoSamples.isNotEmpty() && videoTrackIndex >= 0) {
                    val s = pendingVideoSamples.removeFirst()
                    writeSampleSafe(
                        isVideo = true,
                        buffer = ByteBuffer.wrap(s.data, 0, s.size),
                        size = s.size,
                        rawPtsUs = s.presentationTimeUs,
                        rawFlags = s.flags
                    )
                }
            }

            fun tryStartMuxer(allowDropEmptyAudio: Boolean = false) {
                if (muxerStarted) return
                val vFmt = videoOutputFormat ?: return
                if (pendingVideoSamples.isEmpty()) return

                val audioReady = audioTrackConfigured && audioEncoder != null &&
                    audioOutputFormat != null && pendingAudioSamples.isNotEmpty()
                if (audioTrackConfigured && audioEncoder != null && !audioReady && !allowDropEmptyAudio) {
                    return
                }
                if (allowDropEmptyAudio && !audioReady) {
                    audioTrackConfigured = false
                    pendingAudioSamples.clear()
                }

                val newMuxer = MediaMuxer(outputFile.absolutePath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
                muxer = newMuxer
                videoTrackIndex = newMuxer.addTrack(vFmt)
                if (audioReady) {
                    audioTrackIndex = newMuxer.addTrack(audioOutputFormat!!)
                }
                newMuxer.start()
                muxerStarted = true
                flushPendingSamples()
            }

            fun drainVideo(endOfStream: Boolean) {
                val enc = videoEncoder ?: return
                var eosWaitLoops = 0
                while (true) {
                    val outIdx = enc.dequeueOutputBuffer(vBufferInfo, if (endOfStream) 10_000L else 0L)
                    when {
                        outIdx == MediaCodec.INFO_TRY_AGAIN_LATER -> {
                            if (!endOfStream || ++eosWaitLoops > 200) break
                        }
                        outIdx == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {
                            if (videoOutputFormat == null) {
                                videoOutputFormat = enc.outputFormat
                                tryStartMuxer(false)
                            }
                        }
                        outIdx >= 0 -> {
                            eosWaitLoops = 0
                            val outBuf = enc.getOutputBuffer(outIdx)
                            val isConfig = (vBufferInfo.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG) != 0
                            if (outBuf != null && vBufferInfo.size > 0 && !isConfig) {
                                outBuf.position(vBufferInfo.offset)
                                outBuf.limit(vBufferInfo.offset + vBufferInfo.size)
                                if (muxerStarted && videoTrackIndex >= 0) {
                                    writeSampleSafe(
                                        isVideo = true,
                                        buffer = outBuf,
                                        size = vBufferInfo.size,
                                        rawPtsUs = vBufferInfo.presentationTimeUs,
                                        rawFlags = vBufferInfo.flags
                                    )
                                } else {
                                    val copy = ByteArray(vBufferInfo.size)
                                    outBuf.get(copy)
                                    pendingVideoSamples.addLast(
                                        QueuedSample(copy, vBufferInfo.size, vBufferInfo.presentationTimeUs, vBufferInfo.flags)
                                    )
                                    tryStartMuxer(allowDropEmptyAudio = pendingVideoSamples.size > 60)
                                }
                            }
                            val eos = (vBufferInfo.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0
                            enc.releaseOutputBuffer(outIdx, false)
                            if (eos) break
                        }
                    }
                }
            }

            fun drainAudio(endOfStream: Boolean) {
                val enc = audioEncoder ?: return
                var eosWaitLoops = 0
                while (true) {
                    val outIdx = enc.dequeueOutputBuffer(aBufferInfo, if (endOfStream) 10_000L else 0L)
                    when {
                        outIdx == MediaCodec.INFO_TRY_AGAIN_LATER -> {
                            if (!endOfStream || ++eosWaitLoops > 200) break
                        }
                        outIdx == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {
                            if (audioOutputFormat == null) {
                                audioOutputFormat = enc.outputFormat
                                tryStartMuxer(false)
                            }
                        }
                        outIdx >= 0 -> {
                            eosWaitLoops = 0
                            val outBuf = enc.getOutputBuffer(outIdx)
                            val isConfig = (aBufferInfo.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG) != 0
                            if (outBuf != null && aBufferInfo.size > 0 && !isConfig) {
                                outBuf.position(aBufferInfo.offset)
                                outBuf.limit(aBufferInfo.offset + aBufferInfo.size)
                                if (muxerStarted && audioTrackIndex >= 0) {
                                    writeSampleSafe(
                                        isVideo = false,
                                        buffer = outBuf,
                                        size = aBufferInfo.size,
                                        rawPtsUs = aBufferInfo.presentationTimeUs,
                                        rawFlags = aBufferInfo.flags
                                    )
                                } else {
                                    val copy = ByteArray(aBufferInfo.size)
                                    outBuf.get(copy)
                                    pendingAudioSamples.addLast(
                                        QueuedSample(copy, aBufferInfo.size, aBufferInfo.presentationTimeUs, aBufferInfo.flags)
                                    )
                                    tryStartMuxer(false)
                                }
                            }
                            val eos = (aBufferInfo.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0
                            enc.releaseOutputBuffer(outIdx, false)
                            if (eos) break
                        }
                    }
                }
            }

            // Encode audio incrementally alongside video so muxer receives every AAC packet intact
            val audioSamplesPerChunk = 1024
            var audioOffset = 0
            var audioEosQueued = false
            val targetSamplesPerVideoFrame = (AUDIO_SAMPLE_RATE / fps).coerceAtLeast(audioSamplesPerChunk)

            fun feedAudioUpTo(sampleTarget: Int) {
                val enc = audioEncoder ?: return
                val pcm = audioPcm ?: return
                if (!audioTrackConfigured || audioEosQueued) return
                val clampedTarget = min(sampleTarget, pcm.size)
                while (audioOffset < clampedTarget) {
                    val inIdx = enc.dequeueInputBuffer(5_000L)
                    if (inIdx < 0) {
                        drainAudio(false)
                        break
                    }
                    val inBuf = enc.getInputBuffer(inIdx) ?: break
                    inBuf.clear()
                    val count = min(audioSamplesPerChunk, pcm.size - audioOffset)
                    val byteCount = count * 2
                    val maxBytes = min(inBuf.remaining(), byteCount)
                    val samplesToWrite = maxBytes / 2
                    val bb = ByteBuffer.allocate(samplesToWrite * 2).order(ByteOrder.LITTLE_ENDIAN)
                    for (k in 0 until samplesToWrite) {
                        bb.putShort(pcm[audioOffset + k])
                    }
                    inBuf.put(bb.array())
                    val ptsUs = audioOffset * 1_000_000L / AUDIO_SAMPLE_RATE
                    enc.queueInputBuffer(inIdx, 0, samplesToWrite * 2, ptsUs, 0)
                    audioOffset += samplesToWrite
                    drainAudio(false)
                }
            }

            val sceneStarts = project.sceneStartTimes()
            var frameIndex = 0
            val usPerFrame = 1_000_000L / fps

            // Cache last decoded frame for each video scene to avoid redundant decoding on fast ticks
            var cachedVideoSceneId: String? = null
            var cachedVideoBucket: Long = -1L
            var cachedVideoBitmap: Bitmap? = null

            // Prime AAC encoder so its output format & initial packets arrive alongside frame 0
            if (audioTrackConfigured && audioPcm != null) {
                feedAudioUpTo(targetSamplesPerVideoFrame)
            }

            // Render & encode video frames interleaved with AAC audio
            while (frameIndex < totalFrames) {
                coroutineContext.ensureActive()
                val currentSec = frameIndex.toFloat() / fps
                val sceneIdx = findSceneIndex(project.scenes, sceneStarts, currentSec)
                val scene = project.scenes[sceneIdx]
                val sceneStart = sceneStarts[sceneIdx]
                val localSec = (currentSec - sceneStart).coerceAtLeast(0f)
                val localProgress = (localSec / scene.effectiveDurationSec).coerceIn(0f, 1f)

                val sourceBitmap: Bitmap? = if (scene.mediaIsVideo && scene.mediaPath != null) {
                    val retriever = videoRetrievers[scene.mediaPath]
                    val targetSec = if (scene.isFreezeFrame) {
                        scene.trimStartSec
                    } else if (scene.isReversed) {
                        (scene.durationSec - localSec * scene.speed).coerceAtLeast(0f)
                    } else {
                        scene.trimStartSec + localSec * scene.speed
                    }
                    val targetUs = (targetSec * 1_000_000L).toLong().coerceAtLeast(0L)
                    // Bucket to ~12fps minimum for smooth moving video playback without excessive stalls
                    val bucket = targetUs / 80_000L
                    if (cachedVideoSceneId == scene.id && cachedVideoBucket == bucket && cachedVideoBitmap != null && !cachedVideoBitmap.isRecycled) {
                        cachedVideoBitmap
                    } else {
                        val decoded = runCatching {
                            retriever?.getFrameAtTime(targetUs, MediaMetadataRetriever.OPTION_CLOSEST)
                                ?: retriever?.getFrameAtTime(targetUs, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
                        }.getOrNull()
                        if (decoded != null) {
                            if (cachedVideoBitmap != null && cachedVideoBitmap !== decoded) {
                                runCatching { cachedVideoBitmap?.recycle() }
                            }
                            cachedVideoSceneId = scene.id
                            cachedVideoBucket = bucket
                            cachedVideoBitmap = decoded
                            decoded
                        } else {
                            cachedVideoBitmap?.takeIf { cachedVideoSceneId == scene.id && !it.isRecycled }
                        }
                    }
                } else {
                    scene.mediaPath?.let { loadedBitmaps[it] }
                }

                renderSceneFrame(
                    canvas = canvas,
                    width = width,
                    height = height,
                    scene = scene,
                    mediaBitmap = sourceBitmap,
                    localSec = localSec,
                    localProgress = localProgress,
                    globalSec = currentSec,
                    overlays = if (config.burnSubtitles) project.textOverlays else emptyList(),
                    showAnimaticBadge = config.showAnimaticBadge && sourceBitmap == null,
                    characters = project.characters
                )

                frameBitmap.getPixels(argbBuffer, 0, width, 0, 0, width, height)
                encodeArgbToYuv420(argbBuffer, yuvBuffer, width, height, stride, sliceHeight, semiPlanar)

                // Retry input buffer dequeue after draining so frames are never dropped
                var queued = false
                var attempts = 0
                while (!queued && attempts < 120) {
                    coroutineContext.ensureActive()
                    val inIdx = videoEncoder.dequeueInputBuffer(10_000L)
                    if (inIdx >= 0) {
                        val inBuf = videoEncoder.getInputBuffer(inIdx)!!
                        inBuf.clear()
                        val copyLen = min(inBuf.remaining(), yuvBuffer.size)
                        inBuf.put(yuvBuffer, 0, copyLen)
                        videoEncoder.queueInputBuffer(inIdx, 0, copyLen, frameIndex * usPerFrame, 0)
                        queued = true
                    } else {
                        drainVideo(false)
                        attempts++
                    }
                }
                drainVideo(false)

                // Keep AAC audio interleaved ahead of current video frame
                if (audioTrackConfigured && audioPcm != null) {
                    feedAudioUpTo((frameIndex + 2) * targetSamplesPerVideoFrame)
                }

                frameIndex++
                if (frameIndex % 3 == 0 || frameIndex == totalFrames) {
                    val fraction = 0.08f + 0.88f * (frameIndex.toFloat() / totalFrames)
                    onProgress(
                        RenderProgress(
                            fraction = fraction.coerceIn(0f, 0.99f),
                            stageLabel = "Encoding Scene ${scene.sceneNumber}: ${scene.title} ($frameIndex/$totalFrames)",
                            framesDone = frameIndex,
                            totalFrames = totalFrames
                        )
                    )
                }
            }

            // Flush any remaining audio samples and signal EOS on both encoders
            if (audioTrackConfigured && audioPcm != null && audioEncoder != null) {
                feedAudioUpTo(audioPcm.size)
                var eosAudioQueued = false
                var tries = 0
                while (!eosAudioQueued && tries < 60) {
                    val eosA = audioEncoder.dequeueInputBuffer(10_000L)
                    if (eosA >= 0) {
                        audioEncoder.queueInputBuffer(
                            eosA,
                            0,
                            0,
                            audioPcm.size * 1_000_000L / AUDIO_SAMPLE_RATE,
                            MediaCodec.BUFFER_FLAG_END_OF_STREAM
                        )
                        eosAudioQueued = true
                        audioEosQueued = true
                    } else {
                        drainAudio(false)
                        tries++
                    }
                }
                drainAudio(true)
            }

            var eosVideoQueued = false
            var vTries = 0
            while (!eosVideoQueued && vTries < 60) {
                val eosIdx = videoEncoder.dequeueInputBuffer(10_000L)
                if (eosIdx >= 0) {
                    videoEncoder.queueInputBuffer(eosIdx, 0, 0, frameIndex * usPerFrame, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                    eosVideoQueued = true
                } else {
                    drainVideo(false)
                    vTries++
                }
            }
            drainVideo(true)
            if (!muxerStarted) {
                tryStartMuxer(allowDropEmptyAudio = true)
            }
            flushPendingSamples()

            runCatching { cachedVideoBitmap?.recycle() }
            frameBitmap.recycle()

            if (!muxerStarted || videoTrackIndex < 0 || videoSamplesWritten <= 0) {
                throw IllegalStateException("Could not initialize MP4 video track on this device codec.")
            }

            onProgress(RenderProgress(1f, "Finalizing MP4 container...", totalFrames, totalFrames))
            // Stop muxer exactly once before reading final file length so sizeBytes is accurate
            val activeMuxer = muxer ?: throw IllegalStateException("MP4 muxer was not initialized.")
            muxerStopAttempted = true
            muxerStarted = false
            val stopError = runCatching { activeMuxer.stop() }.exceptionOrNull()
            if (stopError != null) {
                throw IllegalStateException(
                    "Could not finalize MP4 container: ${stopError.localizedMessage ?: "muxer error"}",
                    stopError
                )
            }

            val finalBytes = outputFile.length()
            if (!outputFile.exists() || finalBytes < 1024L) {
                throw IllegalStateException("Rendered MP4 file was empty or incomplete.")
            }

            RenderResult(
                file = outputFile,
                durationSec = totalDurationSec,
                width = width,
                height = height,
                hasAudioTrack = audioTrackConfigured && audioTrackIndex >= 0 && audioSamplesWritten > 0,
                sizeBytes = finalBytes
            )
        } catch (e: CancellationException) {
            runCatching { outputFile.delete() }
            throw e
        } catch (e: Exception) {
            runCatching { outputFile.delete() }
            throw e
        } finally {
            loadedBitmaps.values.forEach { runCatching { it?.recycle() } }
            videoRetrievers.values.forEach { runCatching { it?.release() } }
            runCatching { videoEncoder?.stop() }
            runCatching { videoEncoder?.release() }
            runCatching { audioEncoder?.stop() }
            runCatching { audioEncoder?.release() }
            if (muxerStarted && !muxerStopAttempted) {
                muxerStopAttempted = true
                if (videoSamplesWritten > 0 && (audioTrackIndex < 0 || audioSamplesWritten > 0)) {
                    runCatching { muxer?.stop() }
                }
            }
            muxerStarted = false
            runCatching { muxer?.release() }
        }
    }

    /**
     * Renders a single preview frame to a Canvas — shared by the live Editor Preview AND MP4 exporter
     * so what you see matches what you export!
     */
    fun renderSceneFrame(
        canvas: Canvas,
        width: Int,
        height: Int,
        scene: SceneClip,
        mediaBitmap: Bitmap?,
        localSec: Float,
        localProgress: Float,
        globalSec: Float,
        overlays: List<TextOverlayCue>,
        showAnimaticBadge: Boolean,
        characters: List<CharacterProfile> = emptyList()
    ) {
        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG)
        val baseColor = scene.accentColorHex.toInt()
        val darker = darkenColor(baseColor, 0.25f)
        val darkest = Color.parseColor("#0B0E14")

        // Background gradient for storyboard animatic frames
        bgPaint.shader = LinearGradient(
            0f, 0f, width.toFloat(), height.toFloat(),
            intArrayOf(darker, baseColor, darkest),
            floatArrayOf(0f, 0.45f, 1f),
            Shader.TileMode.CLAMP
        )
        canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), bgPaint)
        bgPaint.shader = null

        val colorFilter = buildColorFilter(scene.filter, scene.brightness, scene.contrast, scene.saturation)

        if (mediaBitmap != null && !mediaBitmap.isRecycled) {
            canvas.save()
            val scaleMotion = when (scene.cameraMotion) {
                CameraMotion.PUSH_IN -> 1.0f + 0.14f * localProgress
                CameraMotion.PULL_OUT -> 1.16f - 0.14f * localProgress
                CameraMotion.CLOSE_UP -> 1.24f
                CameraMotion.WIDE_SHOT -> 1.0f
                CameraMotion.TRACKING_LEFT, CameraMotion.TRACKING_RIGHT -> 1.12f
                CameraMotion.STATIC -> 1.0f
            }
            val panX = when (scene.cameraMotion) {
                CameraMotion.TRACKING_LEFT -> (0.5f - localProgress) * width * 0.08f
                CameraMotion.TRACKING_RIGHT -> (localProgress - 0.5f) * width * 0.08f
                else -> 0f
            }
            val bmpRatio = mediaBitmap.width.toFloat() / mediaBitmap.height.coerceAtLeast(1)
            val viewRatio = width.toFloat() / height.coerceAtLeast(1)
            val baseScale = if (bmpRatio > viewRatio) {
                height.toFloat() / mediaBitmap.height
            } else {
                width.toFloat() / mediaBitmap.width
            }
            val matrix = Matrix().apply {
                postTranslate(-mediaBitmap.width / 2f, -mediaBitmap.height / 2f)
                postRotate(scene.rotationDeg.toFloat())
                postScale(baseScale * scaleMotion, baseScale * scaleMotion)
                postTranslate(width / 2f + panX, height / 2f)
            }
            val bmpPaint = Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG).apply {
                this.colorFilter = colorFilter
            }
            canvas.drawBitmap(mediaBitmap, matrix, bmpPaint)
            canvas.restore()
        } else {
            // Dynamic scene-aware animated motion renderer (100% offline & honest)
            LocalMotionSceneRenderer.drawScene(
                canvas = canvas,
                w = width,
                h = height,
                scene = scene,
                characters = characters,
                localSec = localSec,
                progress = localProgress,
                showBadge = showAnimaticBadge
            )
        }

        // Subtle vignette for cinema polish
        val vigPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                0f, height * 0.65f, 0f, height.toFloat(),
                Color.TRANSPARENT, Color.argb(180, 0, 0, 0),
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRect(0f, height * 0.65f, width.toFloat(), height.toFloat(), vigPaint)

        // Draw active text overlays and subtitles (deduplicate overlapping bottom subtitles)
        val activeOverlays = overlays.filter { it.text.isNotBlank() && globalSec in it.startSec..it.endSec }
        val drawnPositions = mutableSetOf<TextPosition>()
        activeOverlays.asReversed().forEach { cue ->
            if (!cue.isSubtitle || drawnPositions.add(cue.position)) {
                drawTextOverlay(canvas, width, height, cue, globalSec)
            }
        }

        // Apply smooth scene transition at start and gentle fade-out at end
        val transitionLen = 0.42f.coerceAtMost(scene.effectiveDurationSec * 0.22f)
        val remainingSec = (scene.effectiveDurationSec - localSec).coerceAtLeast(0f)
        if (scene.transition == TransitionType.FADE_BLACK || scene.transition == TransitionType.CROSS_DISSOLVE) {
            val edgeIn = if (localSec < transitionLen) (1f - localSec / transitionLen) else 0f
            val edgeOut = if (remainingSec < transitionLen) (1f - remainingSec / transitionLen) * 0.65f else 0f
            val alpha = (max(edgeIn, edgeOut) * 230).toInt().coerceIn(0, 255)
            if (alpha > 0) {
                canvas.drawColor(Color.argb(alpha, 0, 0, 0))
            }
        } else if (scene.transition == TransitionType.SLIDE_LEFT && localSec < transitionLen) {
            val cover = ((1f - localSec / transitionLen) * width)
            val coverPaint = Paint().apply { color = Color.parseColor("#0B0E14") }
            canvas.drawRect(0f, 0f, cover, height.toFloat(), coverPaint)
        }
    }

    private fun drawStoryboardAnimatic(
        canvas: Canvas,
        w: Int,
        h: Int,
        scene: SceneClip,
        localSec: Float,
        progress: Float,
        showBadge: Boolean
    ) {
        val minDim = min(w, h).toFloat()
        // Subtle animated cinematic grid / aperture rings
        val gridPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(26, 255, 255, 255)
            strokeWidth = max(1f, minDim * 0.002f)
            style = Paint.Style.STROKE
        }
        // Rule-of-thirds guides
        canvas.drawLine(w / 3f, 0f, w / 3f, h.toFloat(), gridPaint)
        canvas.drawLine(w * 2f / 3f, 0f, w * 2f / 3f, h.toFloat(), gridPaint)
        canvas.drawLine(0f, h / 3f, w.toFloat(), h / 3f, gridPaint)
        canvas.drawLine(0f, h * 2f / 3f, w.toFloat(), h * 2f / 3f, gridPaint)

        // Subtle moving light glow
        val cx = w * (0.35f + 0.3f * progress)
        val cy = h * 0.36f
        val orbPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(42, 34, 211, 238)
        }
        canvas.drawCircle(cx, cy, minDim * 0.32f, orbPaint)

        // Top bar badge: Scene number & camera motion
        val pad = minDim * 0.06f
        val badgePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(180, 11, 14, 20)
        }
        val tagText = if (showBadge) {
            "SCENE ${scene.sceneNumber}  ·  ${scene.cameraMotion.label.uppercase()}  ·  STORYBOARD"
        } else {
            "SCENE ${scene.sceneNumber}  ·  ${scene.cameraMotion.label.uppercase()}"
        }
        val tagTextPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#22D3EE")
            textSize = (minDim * 0.032f).coerceIn(14f, 44f)
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
        }
        val tagW = tagTextPaint.measureText(tagText)
        val tagRect = RectF(pad, pad, (pad + tagW + pad * 0.8f).coerceAtMost(w - pad), pad + tagTextPaint.textSize * 2.1f)
        canvas.drawRoundRect(tagRect, minDim * 0.02f, minDim * 0.02f, badgePaint)
        canvas.drawText(
            tagText,
            tagRect.left + pad * 0.4f,
            tagRect.centerY() + tagTextPaint.textSize * 0.35f,
            tagTextPaint
        )

        // Title & location
        val titlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = (minDim * 0.068f).coerceIn(22f, 96f)
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val titleLayout = StaticLayout.Builder.obtain(
            scene.title, 0, scene.title.length, titlePaint, (w - pad * 2).toInt().coerceAtLeast(100)
        ).setMaxLines(2).build()
        val titleY = h * 0.28f
        canvas.save()
        canvas.translate(pad, titleY)
        titleLayout.draw(canvas)
        canvas.restore()

        val locPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#FF8A4C")
            textSize = (minDim * 0.036f).coerceIn(14f, 48f)
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val locY = titleY + titleLayout.height + pad * 0.5f
        canvas.drawText("📍 ${scene.location.ifBlank { "Studio Set" }}", pad, locY, locPaint)

        // Visual direction text
        val descPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(235, 226, 232, 240)
            textSize = (minDim * 0.042f).coerceIn(14f, 52f)
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
        }
        val descLayout = StaticLayout.Builder.obtain(
            scene.visualDescription, 0, scene.visualDescription.length, descPaint, (w - pad * 2).toInt().coerceAtLeast(100)
        ).setMaxLines(5).setLineSpacing(4f, 1.15f).build()
        canvas.save()
        canvas.translate(pad, locY + pad * 0.65f)
        descLayout.draw(canvas)
        canvas.restore()

        // Active action cue highlight
        val activeAction = scene.actions.firstOrNull { localSec in it.startOffsetSec..it.endOffsetSec }
            ?: scene.actions.firstOrNull()
        if (activeAction != null) {
            val actionY = locY + pad * 0.65f + descLayout.height + pad * 0.8f
            val aText = "ACTION  ·  ${activeAction.characterName}: ${activeAction.action}"
            val aPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#A78BFA")
                textSize = (minDim * 0.035f).coerceIn(13f, 44f)
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            }
            val aW = (aPaint.measureText(aText) + pad * 0.8f).coerceAtMost(w - pad * 2)
            val aRect = RectF(pad, actionY, pad + aW, actionY + aPaint.textSize * 2.2f)
            canvas.drawRoundRect(aRect, minDim * 0.02f, minDim * 0.02f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.argb(180, 36, 26, 66)
            })
            canvas.drawText(aText, aRect.left + pad * 0.35f, aRect.centerY() + aPaint.textSize * 0.35f, aPaint)
        }

        // Bottom timecode & progress bar
        val barH = max(4f, minDim * 0.01f)
        val barY = h - pad * 0.7f
        val barBg = Paint().apply { color = Color.argb(90, 255, 255, 255) }
        val barFg = Paint().apply { color = Color.parseColor("#22D3EE") }
        canvas.drawRect(pad, barY, w - pad, barY + barH, barBg)
        canvas.drawRect(pad, barY, pad + (w - pad * 2) * progress, barY + barH, barFg)

        val tcPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(190, 203, 213, 225)
            textSize = (minDim * 0.028f).coerceIn(12f, 36f)
            typeface = Typeface.MONOSPACE
        }
        canvas.drawText("${formatTimecode(localSec)} / ${formatTimecode(scene.effectiveDurationSec)}", pad, barY - barH * 2f, tcPaint)
    }

    private fun drawTextOverlay(
        canvas: Canvas,
        w: Int,
        h: Int,
        cue: TextOverlayCue,
        globalSec: Float
    ) {
        if (cue.text.isBlank()) return
        val minDim = min(w, h).toFloat()
        val pad = minDim * 0.055f
        val textPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = cue.textColorHex.toInt()
            textSize = (cue.fontSizeSp / 360f * minDim * 1.15f).coerceIn(16f, 68f)
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val maxTextW = (w - pad * 2.6f).toInt().coerceAtLeast(80)
        val layout = StaticLayout.Builder.obtain(cue.text, 0, cue.text.length, textPaint, maxTextW)
            .setAlignment(Layout.Alignment.ALIGN_CENTER)
            .setMaxLines(3)
            .build()

        val boxW = maxTextW + pad * 0.8f
        val boxH = layout.height + pad * 0.55f
        val left = (w - boxW) / 2f
        val top = when (cue.position) {
            TextPosition.TOP -> pad * 2.1f
            TextPosition.CENTER -> (h - boxH) / 2f
            TextPosition.BOTTOM -> h - boxH - pad * 1.8f
        }

        // Subtle fade-in/out for animated text
        val localIn = (globalSec - cue.startSec).coerceIn(0f, 0.25f) / 0.25f
        val localOut = (cue.endSec - globalSec).coerceIn(0f, 0.25f) / 0.25f
        val alphaFactor = if (cue.animation == "Fade" || cue.animation == "Pop") {
            min(localIn, localOut).coerceIn(0.25f, 1f)
        } else 1f

        val bgAlpha = (Color.alpha(cue.bgColorHex.toInt()) * alphaFactor).toInt().coerceIn(0, 255)
        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(
                bgAlpha,
                Color.red(cue.bgColorHex.toInt()),
                Color.green(cue.bgColorHex.toInt()),
                Color.blue(cue.bgColorHex.toInt())
            )
        }
        canvas.drawRoundRect(RectF(left, top, left + boxW, top + boxH), minDim * 0.025f, minDim * 0.025f, bgPaint)

        canvas.save()
        canvas.translate(left + pad * 0.4f, top + pad * 0.27f)
        layout.draw(canvas)
        canvas.restore()
    }

    private fun buildColorFilter(
        preset: FilterPreset,
        brightness: Float,
        contrast: Float,
        saturation: Float
    ): ColorMatrixColorFilter {
        val totalSat = (preset.saturation * saturation).coerceIn(0f, 2.5f)
        val totalContrast = (preset.contrast * contrast).coerceIn(0.3f, 2.5f)
        val totalBright = ((preset.brightness + brightness) * 255f).coerceIn(-160f, 160f)

        val satMatrix = ColorMatrix().apply { setSaturation(totalSat) }
        val c = totalContrast
        val t = (1f - c) / 2f * 255f + totalBright
        val cbMatrix = ColorMatrix(
            floatArrayOf(
                c, 0f, 0f, 0f, t,
                0f, c, 0f, 0f, t,
                0f, 0f, c, 0f, t,
                0f, 0f, 0f, 1f, 0f
            )
        )
        satMatrix.postConcat(cbMatrix)
        return ColorMatrixColorFilter(satMatrix)
    }

    /**
     * Mixes WAV audio clips with per-clip volume, fade-in/out, and automatic ducking
     * whenever dialogue/voiceover overlaps with background music!
     */
    private fun mixTimelineAudio(project: VideoProject, totalDurationSec: Float): ShortArray {
        val totalSamples = (totalDurationSec * AUDIO_SAMPLE_RATE).toInt().coerceAtLeast(AUDIO_SAMPLE_RATE)
        val mix = FloatArray(totalSamples)

        val voiceRanges = project.audioClips
            .filter { !it.muted && (it.trackType == AudioTrackType.DIALOGUE || it.trackType == AudioTrackType.VOICEOVER) }
            .map { it.startSec..(it.startSec + it.durationSec) }

        for (clip in project.audioClips) {
            if (clip.muted || clip.filePath.isNullOrBlank()) continue
            val file = File(clip.filePath)
            if (!file.exists()) continue
            val pcm = AudioDecoder.decodeToMonoPcm(file, AUDIO_SAMPLE_RATE, clip.durationSec.coerceAtLeast(1f) + 2f) ?: continue
            if (pcm.isEmpty()) continue
            val startIdx = (clip.startSec * AUDIO_SAMPLE_RATE).toInt().coerceAtLeast(0)
            val targetLen = (clip.durationSec * AUDIO_SAMPLE_RATE).toInt().coerceAtLeast(1)
            val isLoopingMusic = clip.trackType == AudioTrackType.MUSIC
            val clipLen = if (isLoopingMusic) targetLen else min(pcm.size, max(targetLen, pcm.size))
            val fadeIn = (clip.fadeInSec * AUDIO_SAMPLE_RATE).toInt().coerceAtLeast(1)
            val fadeOut = (clip.fadeOutSec * AUDIO_SAMPLE_RATE).toInt().coerceAtLeast(1)

            for (i in 0 until clipLen) {
                val targetIdx = startIdx + i
                if (targetIdx >= totalSamples) break
                val tSec = targetIdx.toFloat() / AUDIO_SAMPLE_RATE
                val inGain = if (i < fadeIn) i.toFloat() / fadeIn else 1f
                val outGain = if (i > clipLen - fadeOut) (clipLen - i).toFloat() / fadeOut else 1f
                val duckFactor = if (clip.trackType == AudioTrackType.MUSIC && clip.autoDuck &&
                    voiceRanges.any { tSec in it }
                ) 0.25f else 1f

                val srcSample = if (isLoopingMusic) pcm[i % pcm.size] else pcm[i]
                val sample = srcSample.toFloat() / Short.MAX_VALUE
                mix[targetIdx] += sample * clip.volume * inGain * outGain * duckFactor
            }
        }

        val out = ShortArray(totalSamples)
        for (i in out.indices) {
            out[i] = (mix[i].coerceIn(-1f, 1f) * Short.MAX_VALUE).toInt().toShort()
        }
        return out
    }

    private fun readWavMono(file: File): ShortArray? = runCatching {
        FileInputStream(file).use { fis ->
            val bytes = fis.readBytes()
            if (bytes.size <= 44) return@use null
            val header = ByteBuffer.wrap(bytes, 0, 44).order(ByteOrder.LITTLE_ENDIAN)
            val channels = header.getShort(22).toInt().coerceAtLeast(1)
            val sampleRate = header.getInt(24).coerceAtLeast(8000)
            val dataOffset = 44
            val sampleCount = (bytes.size - dataOffset) / (2 * channels)
            val buf = ByteBuffer.wrap(bytes, dataOffset, bytes.size - dataOffset).order(ByteOrder.LITTLE_ENDIAN)
            val raw = ShortArray(sampleCount)
            for (i in 0 until sampleCount) {
                raw[i] = buf.getShort(i * 2 * channels)
            }
            if (sampleRate == AUDIO_SAMPLE_RATE) {
                raw
            } else {
                val targetLen = (raw.size.toLong() * AUDIO_SAMPLE_RATE / sampleRate).toInt().coerceAtLeast(1)
                ShortArray(targetLen) { idx ->
                    val srcPos = (idx.toFloat() * sampleRate / AUDIO_SAMPLE_RATE).toInt().coerceIn(0, raw.lastIndex)
                    raw[srcPos]
                }
            }
        }
    }.getOrNull()

    private fun findSceneIndex(scenes: List<SceneClip>, starts: List<Float>, sec: Float): Int {
        for (i in scenes.indices.reversed()) {
            if (sec >= starts[i]) return i
        }
        return 0
    }

    private fun decodeSampledBitmap(context: Context, uriOrPath: String, reqW: Int, reqH: Int): Bitmap? = runCatching {
        val uri = Uri.parse(uriOrPath)
        val openStream = {
            if (uri.scheme == "content" || uri.scheme == "file") {
                context.contentResolver.openInputStream(uri)
            } else {
                FileInputStream(File(uriOrPath))
            }
        }
        val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        openStream()?.use { BitmapFactory.decodeStream(it, null, opts) }
        var sampleSize = 1
        while (opts.outWidth / sampleSize > reqW * 2 && opts.outHeight / sampleSize > reqH * 2) {
            sampleSize *= 2
        }
        val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
        openStream()?.use { BitmapFactory.decodeStream(it, null, decodeOpts) }
    }.getOrNull()

    private fun findAvcEncoderAndFormat(): Pair<String?, Int> {
        runCatching {
            val list = MediaCodecList(MediaCodecList.REGULAR_CODECS)
            for (info in list.codecInfos) {
                if (!info.isEncoder) continue
                if (info.supportedTypes.none { it.equals(MediaFormat.MIMETYPE_VIDEO_AVC, ignoreCase = true) }) continue
                val caps = info.getCapabilitiesForType(MediaFormat.MIMETYPE_VIDEO_AVC)
                val formats = caps.colorFormats
                if (formats.contains(MediaCodecInfo.CodecCapabilities.COLOR_FormatYUV420SemiPlanar)) {
                    return info.name to MediaCodecInfo.CodecCapabilities.COLOR_FormatYUV420SemiPlanar
                }
                if (formats.contains(MediaCodecInfo.CodecCapabilities.COLOR_FormatYUV420Planar)) {
                    return info.name to MediaCodecInfo.CodecCapabilities.COLOR_FormatYUV420Planar
                }
            }
        }
        return null to MediaCodecInfo.CodecCapabilities.COLOR_FormatYUV420SemiPlanar
    }

    private fun encodeArgbToYuv420(
        argb: IntArray,
        yuv: ByteArray,
        w: Int,
        h: Int,
        stride: Int,
        sliceHeight: Int,
        semiPlanar: Boolean
    ) {
        val frameSize = stride * sliceHeight
        val chromaHeight = sliceHeight / 2
        val uPlaneOffset = frameSize
        val vPlaneOffset = frameSize + (stride / 2) * chromaHeight

        for (j in 0 until h) {
            val yRowOffset = j * stride
            val uvRowOffset = (j / 2) * stride
            val chromaRowOffset = (j / 2) * (stride / 2)
            for (i in 0 until w) {
                val pixel = argb[j * w + i]
                val r = (pixel shr 16) and 0xFF
                val g = (pixel shr 8) and 0xFF
                val b = pixel and 0xFF

                val y = ((66 * r + 129 * g + 25 * b + 128) shr 8) + 16
                yuv[yRowOffset + i] = y.coerceIn(0, 255).toByte()

                if (j % 2 == 0 && i % 2 == 0) {
                    val u = ((-38 * r - 74 * g + 112 * b + 128) shr 8) + 128
                    val v = ((112 * r - 94 * g - 18 * b + 128) shr 8) + 128
                    if (semiPlanar) {
                        val pos = frameSize + uvRowOffset + i
                        if (pos + 1 < yuv.size) {
                            yuv[pos] = u.coerceIn(0, 255).toByte()
                            yuv[pos + 1] = v.coerceIn(0, 255).toByte()
                        }
                    } else {
                        val uPos = uPlaneOffset + chromaRowOffset + (i / 2)
                        val vPos = vPlaneOffset + chromaRowOffset + (i / 2)
                        if (uPos < yuv.size && vPos < yuv.size) {
                            yuv[uPos] = u.coerceIn(0, 255).toByte()
                            yuv[vPos] = v.coerceIn(0, 255).toByte()
                        }
                    }
                }
            }
        }
    }

    private fun darkenColor(color: Int, factor: Float): Int {
        val r = (Color.red(color) * factor).toInt().coerceIn(0, 255)
        val g = (Color.green(color) * factor).toInt().coerceIn(0, 255)
        val b = (Color.blue(color) * factor).toInt().coerceIn(0, 255)
        return Color.rgb(r, g, b)
    }

    /**
     * Saves an exported MP4 to the device Gallery/Movies folder using MediaStore (zero storage permission on API 29+).
     */
    suspend fun saveToGallery(context: Context, sourceFile: File, title: String): Result<Uri> = withContext(Dispatchers.IO) {
        runCatching {
            val values = ContentValues().apply {
                put(MediaStore.Video.Media.DISPLAY_NAME, "${title.replace(Regex("[^a-zA-Z0-9_-]+"), "_")}.mp4")
                put(MediaStore.Video.Media.MIME_TYPE, "video/mp4")
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    put(MediaStore.Video.Media.RELATIVE_PATH, "${Environment.DIRECTORY_MOVIES}/OrivexCreative Studio")
                    put(MediaStore.Video.Media.IS_PENDING, 1)
                }
            }
            val resolver = context.contentResolver
            val uri = resolver.insert(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, values)
                ?: throw IllegalStateException("Could not create MediaStore entry.")
            resolver.openOutputStream(uri)?.use { out ->
                FileInputStream(sourceFile).use { input -> input.copyTo(out) }
            } ?: throw IllegalStateException("Could not open output stream.")
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                values.clear()
                values.put(MediaStore.Video.Media.IS_PENDING, 0)
                resolver.update(uri, values, null, null)
            }
            uri
        }
    }

    fun shareExportedVideo(context: Context, file: File, targetPackage: String? = null) {
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            type = "video/mp4"
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            if (targetPackage != null) {
                setPackage(targetPackage)
            }
        }
        val launched = runCatching {
            if (targetPackage != null) {
                context.startActivity(shareIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            } else {
                context.startActivity(Intent.createChooser(shareIntent, "Share Video").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            }
        }
        if (launched.isFailure && targetPackage != null) {
            val fallback = Intent(Intent.ACTION_SEND).apply {
                type = "video/mp4"
                putExtra(Intent.EXTRA_STREAM, uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            context.startActivity(Intent.createChooser(fallback, "Share Video").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }
    }
}
