package com.example.media

import android.content.Context
import android.os.Bundle
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import com.example.data.VoicePreset
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.io.File
import java.util.Locale
import java.util.UUID

/**
 * Real offline Text-to-Speech engine using Android's installed system TTS.
 * Supports live preview AND real WAV file synthesis for multitrack timeline mixing.
 */
class VoiceEngine(private val context: Context) {
    private var tts: TextToSpeech? = null
    private var isInitialized = false
    private val initDeferred = CompletableDeferred<Boolean>()

    init {
        runCatching {
            tts = TextToSpeech(context.applicationContext) { status ->
                isInitialized = (status == TextToSpeech.SUCCESS)
                if (!initDeferred.isCompleted) {
                    initDeferred.complete(isInitialized)
                }
            }
        }.onFailure {
            if (!initDeferred.isCompleted) initDeferred.complete(false)
        }
    }

    suspend fun awaitReady(): Boolean {
        return withTimeoutOrNull(4_000L) { initDeferred.await() } ?: isInitialized
    }

    fun getAvailableLanguages(): List<String> {
        val engine = tts ?: return emptyList()
        if (!isInitialized) return emptyList()
        return runCatching {
            engine.availableLanguages
                .orEmpty()
                .map { "${it.displayLanguage} (${it.toLanguageTag()})" }
                .distinct()
                .sorted()
        }.getOrDefault(emptyList())
    }

    suspend fun speakPreview(text: String, preset: VoicePreset): Result<String> = withContext(Dispatchers.Main) {
        if (!awaitReady()) {
            return@withContext Result.failure(IllegalStateException("Device TTS engine is not ready or missing."))
        }
        val engine = tts ?: return@withContext Result.failure(IllegalStateException("TTS unavailable."))
        val localeNote = configureVoice(engine, preset)
        engine.speak(text, TextToSpeech.QUEUE_FLUSH, null, "preview_${UUID.randomUUID()}")
        Result.success(localeNote)
    }

    fun stopSpeaking() {
        runCatching { tts?.stop() }
    }

    suspend fun synthesizeToWav(
        text: String,
        preset: VoicePreset,
        fileNamePrefix: String = "voice"
    ): Result<File> = withContext(Dispatchers.IO) {
        if (!awaitReady()) {
            return@withContext Result.failure(IllegalStateException("On-device TextToSpeech engine unavailable. Install Google Speech Services or a TTS voice pack in Android Settings."))
        }
        val engine = tts ?: return@withContext Result.failure(IllegalStateException("TTS engine unavailable."))
        val dir = File(context.filesDir, "audio").apply { mkdirs() }
        val outputFile = File(dir, "${fileNamePrefix}_${UUID.randomUUID().toString().take(8)}.wav")
        val utteranceId = "synth_${UUID.randomUUID()}"
        val done = CompletableDeferred<Boolean>()

        engine.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
            override fun onStart(uid: String?) {}
            override fun onDone(uid: String?) {
                if (uid == utteranceId && !done.isCompleted) done.complete(true)
            }
            @Deprecated("Deprecated in Java")
            override fun onError(uid: String?) {
                if (uid == utteranceId && !done.isCompleted) done.complete(false)
            }
            override fun onError(uid: String?, errorCode: Int) {
                if (uid == utteranceId && !done.isCompleted) done.complete(false)
            }
        })

        withContext(Dispatchers.Main) {
            configureVoice(engine, preset)
            val params = Bundle()
            engine.synthesizeToFile(text, params, outputFile, utteranceId)
        }

        val ok = withTimeoutOrNull(18_000L) { done.await() } ?: false
        if (ok && outputFile.exists() && outputFile.length() > 100L) {
            Result.success(outputFile)
        } else {
            runCatching { outputFile.delete() }
            Result.failure(IllegalStateException("Voice synthesis did not complete on this device. Preview or verify an installed TTS voice pack."))
        }
    }

    private fun configureVoice(engine: TextToSpeech, preset: VoicePreset): String {
        val targetLocale = Locale.forLanguageTag(preset.language.localeTag)
        val result = engine.setLanguage(targetLocale)
        val fallbackNote = when (result) {
            TextToSpeech.LANG_MISSING_DATA, TextToSpeech.LANG_NOT_SUPPORTED -> {
                engine.setLanguage(Locale.ENGLISH)
                "Using English fallback (install ${preset.language.label} pack in system TTS for native accent)."
            }
            else -> "Using ${preset.language.label} voice."
        }
        engine.setPitch(preset.pitch.coerceIn(0.6f, 1.5f))
        engine.setSpeechRate(preset.speechRate.coerceIn(0.6f, 1.5f))
        return fallbackNote
    }

    fun release() {
        runCatching {
            tts?.stop()
            tts?.shutdown()
        }
        tts = null
    }
}
