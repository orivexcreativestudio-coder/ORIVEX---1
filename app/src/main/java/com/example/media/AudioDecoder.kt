package com.example.media

import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import java.io.File
import java.io.FileInputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.min

/**
 * Multi-format audio decoder converting WAV, M4A, AAC, and MP3 files into
 * 16-bit mono PCM at the target sample rate for MP4 timeline mixing.
 */
object AudioDecoder {

    fun decodeToMonoPcm(file: File, targetSampleRate: Int, maxDurationSec: Float = 180f): ShortArray? {
        if (!file.exists() || file.length() == 0L) return null
        if (file.name.endsWith(".wav", ignoreCase = true)) {
            return readWavMono(file, targetSampleRate) ?: decodeWithMediaCodec(file, targetSampleRate, maxDurationSec)
        }
        return decodeWithMediaCodec(file, targetSampleRate, maxDurationSec)
    }

    /**
     * Reads exact audio duration in seconds without decoding full PCM samples.
     */
    fun getAudioDurationSec(file: File): Float? {
        if (!file.exists() || file.length() == 0L) return null
        if (file.name.endsWith(".wav", ignoreCase = true)) {
            val wavDur = readWavDurationSec(file)
            if (wavDur != null && wavDur > 0.05f) return wavDur
        }
        return runCatching {
            val retriever = android.media.MediaMetadataRetriever()
            try {
                retriever.setDataSource(file.absolutePath)
                val ms = retriever.extractMetadata(android.media.MediaMetadataRetriever.METADATA_KEY_DURATION)
                    ?.toLongOrNull() ?: return@runCatching null
                if (ms > 0L) ms / 1000f else null
            } finally {
                runCatching { retriever.release() }
            }
        }.getOrNull()
    }

    private fun readWavDurationSec(file: File): Float? = runCatching {
        java.io.RandomAccessFile(file, "r").use { raf ->
            if (raf.length() <= 44L) return@use null
            val header = ByteArray(12)
            raf.readFully(header)
            if (String(header, 0, 4, Charsets.US_ASCII) != "RIFF" ||
                String(header, 8, 4, Charsets.US_ASCII) != "WAVE"
            ) return@use null

            var byteRate = 0
            var dataSize = 0L
            var pos = 12L
            val chunkHead = ByteArray(8)
            while (pos + 8L <= raf.length()) {
                raf.seek(pos)
                raf.readFully(chunkHead)
                val id = String(chunkHead, 0, 4, Charsets.US_ASCII)
                val size = ByteBuffer.wrap(chunkHead, 4, 4).order(ByteOrder.LITTLE_ENDIAN).int.toLong() and 0xFFFFFFFFL
                if (id == "fmt " && size >= 16L) {
                    val fmt = ByteArray(16)
                    raf.readFully(fmt)
                    byteRate = ByteBuffer.wrap(fmt, 8, 4).order(ByteOrder.LITTLE_ENDIAN).int
                } else if (id == "data") {
                    dataSize = min(size, raf.length() - (pos + 8L)).coerceAtLeast(0L)
                    break
                }
                pos += 8L + size + (size and 1L)
            }
            if (byteRate > 0 && dataSize > 0L) dataSize.toFloat() / byteRate else null
        }
    }.getOrNull()

    private fun readWavMono(file: File, targetSampleRate: Int): ShortArray? = runCatching {
        FileInputStream(file).use { fis ->
            val bytes = fis.readBytes()
            if (bytes.size <= 44) return@use null
            // Verify RIFF header
            if (bytes[0] != 'R'.code.toByte() || bytes[1] != 'I'.code.toByte() ||
                bytes[2] != 'F'.code.toByte() || bytes[3] != 'F'.code.toByte()
            ) {
                return@use null
            }

            // Walk chunks to find fmt and data safely (handles WAVs with extra metadata chunks)
            var channels = 1
            var sampleRate = 22050
            var bitsPerSample = 16
            var dataOffset = 44
            var dataSize = bytes.size - 44

            var pos = 12
            val bb = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN)
            while (pos + 8 <= bytes.size) {
                val chunkId = String(bytes, pos, 4, Charsets.US_ASCII)
                val chunkSize = bb.getInt(pos + 4).coerceAtLeast(0)
                if (chunkId == "fmt " && pos + 24 <= bytes.size) {
                    channels = bb.getShort(pos + 10).toInt().coerceAtLeast(1)
                    sampleRate = bb.getInt(pos + 12).coerceAtLeast(8000)
                    bitsPerSample = bb.getShort(pos + 22).toInt().coerceAtLeast(8)
                } else if (chunkId == "data") {
                    dataOffset = pos + 8
                    dataSize = min(chunkSize, bytes.size - dataOffset).coerceAtLeast(0)
                    break
                }
                pos += 8 + chunkSize + (chunkSize and 1)
            }

            if (bitsPerSample != 16 || dataSize < 2) return@use null
            val bytesPerFrame = 2 * channels
            val sampleCount = dataSize / bytesPerFrame
            val raw = ShortArray(sampleCount)
            for (i in 0 until sampleCount) {
                val base = dataOffset + i * bytesPerFrame
                var sum = 0
                for (ch in 0 until channels) {
                    sum += bb.getShort(base + ch * 2).toInt()
                }
                raw[i] = (sum / channels).coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
            }
            resampleMono(raw, sampleRate, targetSampleRate)
        }
    }.getOrNull()

    private fun decodeWithMediaCodec(
        file: File,
        targetSampleRate: Int,
        maxDurationSec: Float
    ): ShortArray? {
        var extractor: MediaExtractor? = null
        var codec: MediaCodec? = null
        return try {
            extractor = MediaExtractor().apply {
                setDataSource(file.absolutePath)
            }
            var audioTrackIdx = -1
            var format: MediaFormat? = null
            for (i in 0 until extractor.trackCount) {
                val f = extractor.getTrackFormat(i)
                val mime = f.getString(MediaFormat.KEY_MIME).orEmpty()
                if (mime.startsWith("audio/")) {
                    audioTrackIdx = i
                    format = f
                    break
                }
            }
            if (audioTrackIdx < 0 || format == null) return null

            val mime = format.getString(MediaFormat.KEY_MIME) ?: return null
            var srcSampleRate = format.getInteger(MediaFormat.KEY_SAMPLE_RATE).coerceAtLeast(8000)
            var srcChannels = format.getInteger(MediaFormat.KEY_CHANNEL_COUNT).coerceAtLeast(1)

            extractor.selectTrack(audioTrackIdx)
            codec = MediaCodec.createDecoderByType(mime).apply {
                configure(format, null, null, 0)
                start()
            }

            val maxSamples = (srcSampleRate * maxDurationSec).toInt().coerceAtLeast(srcSampleRate)
            val collected = ShortBufferList()
            val info = MediaCodec.BufferInfo()
            var inputDone = false
            var outputDone = false
            var safetyTicks = 0

            while (!outputDone && collected.size < maxSamples && safetyTicks < 60_000) {
                safetyTicks++
                if (!inputDone) {
                    val inIdx = codec.dequeueInputBuffer(10_000L)
                    if (inIdx >= 0) {
                        val inBuf = codec.getInputBuffer(inIdx)!!
                        val sampleSize = extractor.readSampleData(inBuf, 0)
                        if (sampleSize < 0) {
                            codec.queueInputBuffer(inIdx, 0, 0, 0L, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                            inputDone = true
                        } else {
                            val ptsUs = extractor.sampleTime.coerceAtLeast(0L)
                            codec.queueInputBuffer(inIdx, 0, sampleSize, ptsUs, 0)
                            extractor.advance()
                        }
                    }
                }

                val outIdx = codec.dequeueOutputBuffer(info, 10_000L)
                when {
                    outIdx == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {
                        val outFmt = codec.outputFormat
                        if (outFmt.containsKey(MediaFormat.KEY_SAMPLE_RATE)) {
                            srcSampleRate = outFmt.getInteger(MediaFormat.KEY_SAMPLE_RATE).coerceAtLeast(8000)
                        }
                        if (outFmt.containsKey(MediaFormat.KEY_CHANNEL_COUNT)) {
                            srcChannels = outFmt.getInteger(MediaFormat.KEY_CHANNEL_COUNT).coerceAtLeast(1)
                        }
                    }
                    outIdx >= 0 -> {
                        val outBuf = codec.getOutputBuffer(outIdx)
                        if (outBuf != null && info.size > 0) {
                            outBuf.position(info.offset)
                            outBuf.limit(info.offset + info.size)
                            val pcmBytes = ByteArray(info.size)
                            outBuf.get(pcmBytes)
                            val shorts = ByteBuffer.wrap(pcmBytes).order(ByteOrder.LITTLE_ENDIAN)
                            val frames = info.size / (2 * srcChannels)
                            for (i in 0 until frames) {
                                var sum = 0
                                for (ch in 0 until srcChannels) {
                                    sum += shorts.getShort((i * srcChannels + ch) * 2).toInt()
                                }
                                collected.add((sum / srcChannels).toShort())
                            }
                        }
                        codec.releaseOutputBuffer(outIdx, false)
                        if ((info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) {
                            outputDone = true
                        }
                    }
                }
            }

            if (collected.size == 0) return null
            resampleMono(collected.toShortArray(), srcSampleRate, targetSampleRate)
        } catch (_: Exception) {
            null
        } finally {
            runCatching { codec?.stop() }
            runCatching { codec?.release() }
            runCatching { extractor?.release() }
        }
    }

    private fun resampleMono(input: ShortArray, srcRate: Int, dstRate: Int): ShortArray {
        if (input.isEmpty() || srcRate == dstRate) return input
        val outLen = ((input.size.toLong() * dstRate) / srcRate).toInt().coerceAtLeast(1)
        return ShortArray(outLen) { i ->
            val srcPos = i.toDouble() * srcRate / dstRate
            val idx0 = srcPos.toInt().coerceIn(0, input.lastIndex)
            val idx1 = (idx0 + 1).coerceIn(0, input.lastIndex)
            val frac = (srcPos - idx0).toFloat()
            val sample = input[idx0] * (1f - frac) + input[idx1] * frac
            sample.toInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
        }
    }

    private class ShortBufferList {
        private var chunks = mutableListOf<ShortArray>()
        private var current = ShortArray(8192)
        private var pos = 0
        var size = 0
            private set

        fun add(v: Short) {
            if (pos >= current.size) {
                chunks.add(current)
                current = ShortArray(16384)
                pos = 0
            }
            current[pos++] = v
            size++
        }

        fun toShortArray(): ShortArray {
            val out = ShortArray(size)
            var cursor = 0
            for (c in chunks) {
                System.arraycopy(c, 0, out, cursor, c.size)
                cursor += c.size
            }
            if (pos > 0) {
                System.arraycopy(current, 0, out, cursor, pos)
            }
            return out
        }
    }
}
