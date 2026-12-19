package com.example.media

import android.content.Context
import android.media.MediaRecorder
import android.os.Build
import java.io.File
import java.util.UUID

/**
 * Records real microphone voiceovers directly to app-local .m4a files.
 */
class VoiceRecorder(private val context: Context) {
    private var recorder: MediaRecorder? = null
    private var currentFile: File? = null
    private var startTimeMs: Long = 0L

    fun startRecording(): Result<File> {
        return runCatching {
            val dir = File(context.filesDir, "audio").apply { mkdirs() }
            val outFile = File(dir, "vo_${UUID.randomUUID().toString().take(8)}.m4a")
            val r = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                MediaRecorder(context)
            } else {
                @Suppress("DEPRECATION")
                MediaRecorder()
            }
            r.setAudioSource(MediaRecorder.AudioSource.MIC)
            r.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
            r.setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
            r.setAudioEncodingBitRate(96_000)
            r.setAudioSamplingRate(44_100)
            r.setOutputFile(outFile.absolutePath)
            r.prepare()
            r.start()
            recorder = r
            currentFile = outFile
            startTimeMs = System.currentTimeMillis()
            outFile
        }
    }

    fun stopRecording(): Pair<File, Float>? {
        val file = currentFile ?: return null
        val durationSec = ((System.currentTimeMillis() - startTimeMs) / 1000f).coerceAtLeast(0.5f)
        runCatching {
            recorder?.stop()
        }
        runCatching {
            recorder?.release()
        }
        recorder = null
        currentFile = null
        return if (file.exists() && file.length() > 0L) file to durationSec else null
    }

    fun cancel() {
        runCatching { recorder?.stop() }
        runCatching { recorder?.release() }
        runCatching { currentFile?.delete() }
        recorder = null
        currentFile = null
    }
}
