package com.example.media

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin
import kotlin.random.Random

/**
 * Generates real, royalty-free, offline 16-bit PCM WAV music beds and sound effects.
 * Zero paid APIs, zero copyright issues, works 100% locally on device.
 */
object ProceduralAudioEngine {
    const val SAMPLE_RATE = 22050

    suspend fun generatePresetWav(
        context: Context,
        presetId: String,
        durationSec: Float = 6f
    ): File = withContext(Dispatchers.Default) {
        val dir = File(context.filesDir, "audio").apply { mkdirs() }
        val file = File(dir, "synth_${presetId}_${durationSec.toInt()}s.wav")
        if (file.exists() && file.length() > 1000L) {
            return@withContext file
        }
        val numSamples = (SAMPLE_RATE * durationSec.coerceIn(0.5f, 30f)).toInt()
        val samples = ShortArray(numSamples)
        val rng = Random(presetId.hashCode())

        when (presetId) {
            "music_afrobeat" -> renderAfrobeat(samples)
            "music_classroom" -> renderWarmStudy(samples)
            "music_cinematic" -> renderCinematicPulse(samples)
            "music_lofi" -> renderLoFiKeys(samples)
            "music_piano" -> renderSoftPiano(samples)
            "music_upbeat" -> renderUpbeatIntro(samples)
            "sfx_door_open" -> renderDoorOpen(samples, rng)
            "sfx_door_knock" -> renderDoorKnock(samples, rng)
            "sfx_laughter" -> renderLaughter(samples, rng)
            "sfx_applause" -> renderApplause(samples, rng)
            "sfx_classroom" -> renderClassroomAmbience(samples, rng)
            "sfx_footsteps" -> renderFootsteps(samples, rng)
            "sfx_whoosh" -> renderWhoosh(samples, rng)
            "sfx_chime" -> renderChime(samples)
            "sfx_bell" -> renderSchoolBell(samples)
            "sfx_shutter" -> renderShutter(samples, rng)
            else -> renderWarmStudy(samples)
        }

        writeWav(file, samples, SAMPLE_RATE)
        file
    }

    private fun renderAfrobeat(out: ShortArray) {
        val bpm = 104f
        val beatLen = SAMPLE_RATE * 60f / bpm
        val chords = arrayOf(
            floatArrayOf(220f, 261.63f, 329.63f), // Am
            floatArrayOf(174.61f, 220f, 261.63f), // F
            floatArrayOf(196f, 246.94f, 293.66f), // G
            floatArrayOf(164.81f, 196f, 246.94f)  // Em
        )
        val pattern = booleanArrayOf(true, false, false, true, false, false, true, false)
        for (i in out.indices) {
            val t = i.toFloat() / SAMPLE_RATE
            val beatPos = (i / beatLen).toInt()
            val barIdx = (beatPos / 4) % chords.size
            val chord = chords[barIdx]
            val subBeat = (i / (beatLen / 2f)).toInt()
            val subLocal = ((i % (beatLen / 2f)) / SAMPLE_RATE)

            var mix = 0f
            // Warm bass kick on beats
            val beatLocal = (i % beatLen) / SAMPLE_RATE
            mix += 0.36f * sin(2 * PI * (58f + 90f * exp(-beatLocal * 22f)) * beatLocal).toFloat() * exp(-beatLocal * 8f)
            // Syncopated marimba hit
            if (pattern[subBeat % pattern.size]) {
                val note = chord[subBeat % chord.size] * 2f
                mix += 0.24f * sin(2 * PI * note * t).toFloat() * exp(-subLocal * 10f)
            }
            // Soft pad chord
            val pad = chord.sumOf { sin(2 * PI * it * t) }.toFloat() / chord.size
            mix += 0.14f * pad
            // Gentle fade edges
            val env = fadeEnvelope(i, out.size)
            out[i] = clampToShort(mix * env * 0.65f)
        }
    }

    private fun renderWarmStudy(out: ShortArray) {
        val chords = arrayOf(
            floatArrayOf(261.63f, 329.63f, 392.00f),
            floatArrayOf(220.00f, 261.63f, 329.63f),
            floatArrayOf(174.61f, 220.00f, 261.63f),
            floatArrayOf(196.00f, 246.94f, 293.66f)
        )
        val seg = SAMPLE_RATE * 2
        for (i in out.indices) {
            val t = i.toFloat() / SAMPLE_RATE
            val chord = chords[(i / seg) % chords.size]
            val local = (i % seg).toFloat() / SAMPLE_RATE
            val pluck = chord[(i / (SAMPLE_RATE / 2)) % chord.size]
            val arpEnv = exp(-((i % (SAMPLE_RATE / 2)).toFloat() / SAMPLE_RATE) * 4.5f)
            val pad = chord.sumOf { sin(2 * PI * it * t) }.toFloat() / chord.size
            val mix = 0.24f * pad * (0.7f + 0.3f * sin(2 * PI * 0.5f * local).toFloat()) +
                0.20f * sin(2 * PI * pluck * 2f * t).toFloat() * arpEnv
            out[i] = clampToShort(mix * fadeEnvelope(i, out.size) * 0.6f)
        }
    }

    private fun renderCinematicPulse(out: ShortArray) {
        for (i in out.indices) {
            val t = i.toFloat() / SAMPLE_RATE
            val pulse = 0.5f + 0.5f * sin(2 * PI * 1.1f * t).toFloat()
            val sub = sin(2 * PI * 55f * t).toFloat() * 0.35f
            val fifth = sin(2 * PI * 165f * t).toFloat() * 0.16f * pulse
            val shimmer = sin(2 * PI * 330f * t).toFloat() * 0.08f * (0.5f + 0.5f * sin(2 * PI * 0.25f * t).toFloat())
            out[i] = clampToShort((sub + fifth + shimmer) * fadeEnvelope(i, out.size) * 0.72f)
        }
    }

    private fun renderLoFiKeys(out: ShortArray) {
        val chords = arrayOf(
            floatArrayOf(293.66f, 349.23f, 440f),
            floatArrayOf(246.94f, 329.63f, 392f),
            floatArrayOf(261.63f, 329.63f, 392f),
            floatArrayOf(220f, 261.63f, 329.63f)
        )
        val seg = (SAMPLE_RATE * 2.5f).toInt()
        val rng = Random(42)
        for (i in out.indices) {
            val t = i.toFloat() / SAMPLE_RATE
            val chord = chords[(i / seg) % chords.size]
            val local = (i % seg).toFloat() / SAMPLE_RATE
            val wobble = 1f + 0.004f * sin(2 * PI * 2.2f * t).toFloat()
            val keys = chord.sumOf { sin(2 * PI * it * wobble * t) }.toFloat() / chord.size
            val crackle = if (rng.nextInt(1400) == 0) (rng.nextFloat() - 0.5f) * 0.12f else 0f
            val env = exp(-local * 0.65f)
            out[i] = clampToShort((keys * 0.4f * env + crackle) * fadeEnvelope(i, out.size) * 0.65f)
        }
    }

    private fun renderSoftPiano(out: ShortArray) {
        val notes = floatArrayOf(261.63f, 329.63f, 392f, 523.25f, 440f, 392f, 329.63f, 293.66f)
        val step = (SAMPLE_RATE * 0.75f).toInt()
        for (i in out.indices) {
            val t = i.toFloat() / SAMPLE_RATE
            val note = notes[(i / step) % notes.size]
            val local = (i % step).toFloat() / SAMPLE_RATE
            val env = exp(-local * 3.0f) * (1f - exp(-local * 90f))
            val tone = sin(2 * PI * note * t).toFloat() + 0.3f * sin(2 * PI * note * 2f * t).toFloat()
            out[i] = clampToShort(tone * env * 0.34f * fadeEnvelope(i, out.size))
        }
    }

    private fun renderUpbeatIntro(out: ShortArray) {
        val melody = floatArrayOf(392f, 493.88f, 587.33f, 783.99f, 659.25f, 587.33f, 493.88f, 587.33f)
        val step = (SAMPLE_RATE * 0.25f).toInt()
        for (i in out.indices) {
            val t = i.toFloat() / SAMPLE_RATE
            val note = melody[(i / step) % melody.size]
            val local = (i % step).toFloat() / SAMPLE_RATE
            val env = exp(-local * 7f)
            val kickLocal = (i % (step * 2)).toFloat() / SAMPLE_RATE
            val kick = 0.28f * sin(2 * PI * (60f + 80f * exp(-kickLocal * 20f)) * kickLocal).toFloat() * exp(-kickLocal * 9f)
            val lead = 0.25f * sin(2 * PI * note * t).toFloat() * env
            out[i] = clampToShort((lead + kick) * fadeEnvelope(i, out.size) * 0.7f)
        }
    }

    private fun renderDoorOpen(out: ShortArray, rng: Random) {
        for (i in out.indices) {
            val t = i.toFloat() / SAMPLE_RATE
            // Latch click at 0.08s
            val latch = if (t in 0.05f..0.16f) {
                (rng.nextFloat() * 2f - 1f) * exp(-(t - 0.05f) * 45f) * 0.5f +
                    0.35f * sin(2 * PI * 320f * t).toFloat() * exp(-(t - 0.05f) * 35f)
            } else 0f
            // Subtle creak glide 0.25..1.25s
            val creak = if (t in 0.25f..1.25f) {
                val freq = 260f + 120f * sin(2 * PI * 2.5f * t).toFloat()
                sin(2 * PI * freq * t).toFloat() * 0.14f * exp(-(t - 0.25f) * 1.4f)
            } else 0f
            out[i] = clampToShort((latch + creak) * fadeEnvelope(i, out.size))
        }
    }

    private fun renderDoorKnock(out: ShortArray, rng: Random) {
        val knocks = floatArrayOf(0.1f, 0.48f, 0.86f)
        for (i in out.indices) {
            val t = i.toFloat() / SAMPLE_RATE
            var mix = 0f
            for (k in knocks) {
                if (t >= k && t < k + 0.2f) {
                    val d = t - k
                    mix += (0.55f * sin(2 * PI * 140f * d).toFloat() + 0.25f * (rng.nextFloat() * 2f - 1f)) * exp(-d * 28f)
                }
            }
            out[i] = clampToShort(mix * 0.8f)
        }
    }

    private fun renderLaughter(out: ShortArray, rng: Random) {
        for (i in out.indices) {
            val t = i.toFloat() / SAMPLE_RATE
            val burst = (0.5f + 0.5f * sin(2 * PI * 5.2f * t).toFloat())
            val envelope = sin(PI * (i.toFloat() / out.size)).toFloat().coerceAtLeast(0f)
            val noise = (rng.nextFloat() * 2f - 1f) * 0.18f
            val voiceA = sin(2 * PI * (380f + 90f * burst) * t).toFloat() * 0.16f
            val voiceB = sin(2 * PI * (510f + 60f * sin(2 * PI * 4.4f * t).toFloat()) * t).toFloat() * 0.12f
            out[i] = clampToShort((noise + voiceA + voiceB) * burst * envelope * 0.8f)
        }
    }

    private fun renderApplause(out: ShortArray, rng: Random) {
        val envPoints = FloatArray(24) { rng.nextFloat() * (out.size.toFloat() / SAMPLE_RATE) }
        for (i in out.indices) {
            val t = i.toFloat() / SAMPLE_RATE
            val overall = sin(PI * (i.toFloat() / out.size)).toFloat().coerceAtLeast(0f)
            var claps = (rng.nextFloat() * 2f - 1f) * 0.18f
            for (p in envPoints) {
                if (t >= p && t < p + 0.08f) {
                    claps += (rng.nextFloat() * 2f - 1f) * exp(-(t - p) * 55f) * 0.2f
                }
            }
            out[i] = clampToShort(claps * overall * 0.7f)
        }
    }

    private fun renderClassroomAmbience(out: ShortArray, rng: Random) {
        var smooth = 0f
        for (i in out.indices) {
            val t = i.toFloat() / SAMPLE_RATE
            val white = rng.nextFloat() * 2f - 1f
            smooth = smooth * 0.94f + white * 0.06f
            val swell = 0.65f + 0.35f * sin(2 * PI * 0.35f * t).toFloat()
            out[i] = clampToShort(smooth * swell * 0.35f * fadeEnvelope(i, out.size))
        }
    }

    private fun renderFootsteps(out: ShortArray, rng: Random) {
        val period = 0.52f
        for (i in out.indices) {
            val t = i.toFloat() / SAMPLE_RATE
            val local = t % period
            val step = if (local < 0.15f) {
                (0.42f * sin(2 * PI * 95f * local).toFloat() + 0.28f * (rng.nextFloat() * 2f - 1f)) * exp(-local * 32f)
            } else 0f
            out[i] = clampToShort(step * fadeEnvelope(i, out.size))
        }
    }

    private fun renderWhoosh(out: ShortArray, rng: Random) {
        var smooth = 0f
        for (i in out.indices) {
            val ratio = i.toFloat() / out.size
            val env = sin(PI * ratio).toFloat().coerceAtLeast(0f)
            val white = rng.nextFloat() * 2f - 1f
            val alpha = 0.05f + 0.35f * env
            smooth = smooth * (1f - alpha) + white * alpha
            out[i] = clampToShort(smooth * env * 0.75f)
        }
    }

    private fun renderChime(out: ShortArray) {
        val freqs = floatArrayOf(523.25f, 659.25f, 783.99f, 1046.50f)
        for (i in out.indices) {
            val t = i.toFloat() / SAMPLE_RATE
            var mix = 0f
            freqs.forEachIndexed { idx, f ->
                val start = idx * 0.08f
                if (t >= start) {
                    val d = t - start
                    mix += 0.22f * sin(2 * PI * f * d).toFloat() * exp(-d * 3.2f)
                }
            }
            out[i] = clampToShort(mix * 0.8f)
        }
    }

    private fun renderSchoolBell(out: ShortArray) {
        for (i in out.indices) {
            val t = i.toFloat() / SAMPLE_RATE
            val ringPulse = (0.5f + 0.5f * sin(2 * PI * 18f * t).toFloat())
            val metallic = sin(2 * PI * 980f * t).toFloat() * 0.25f +
                sin(2 * PI * 1470f * t).toFloat() * 0.16f +
                sin(2 * PI * 2120f * t).toFloat() * 0.09f
            out[i] = clampToShort(metallic * ringPulse * fadeEnvelope(i, out.size) * 0.75f)
        }
    }

    private fun renderShutter(out: ShortArray, rng: Random) {
        for (i in out.indices) {
            val t = i.toFloat() / SAMPLE_RATE
            val click1 = if (t < 0.08f) (rng.nextFloat() * 2f - 1f) * exp(-t * 60f) * 0.7f else 0f
            val click2 = if (t in 0.1f..0.2f) (rng.nextFloat() * 2f - 1f) * exp(-(t - 0.1f) * 55f) * 0.55f else 0f
            out[i] = clampToShort(click1 + click2)
        }
    }

    private fun fadeEnvelope(i: Int, total: Int): Float {
        val fade = (SAMPLE_RATE * 0.15f).toInt().coerceAtMost(total / 4).coerceAtLeast(1)
        return when {
            i < fade -> i.toFloat() / fade
            i > total - fade -> (total - i).toFloat() / fade
            else -> 1f
        }.coerceIn(0f, 1f)
    }

    private fun clampToShort(value: Float): Short {
        return (value.coerceIn(-1f, 1f) * Short.MAX_VALUE).toInt().toShort()
    }

    fun writeWav(file: File, samples: ShortArray, sampleRate: Int) {
        val pcmBytes = ByteArray(samples.size * 2)
        ByteBuffer.wrap(pcmBytes).order(ByteOrder.LITTLE_ENDIAN).asShortBuffer().put(samples)
        val header = ByteArrayOutputStream(44)
        val totalDataLen = pcmBytes.size + 36
        val byteRate = sampleRate * 2

        header.write("RIFF".toByteArray())
        header.write(intLE(totalDataLen))
        header.write("WAVE".toByteArray())
        header.write("fmt ".toByteArray())
        header.write(intLE(16)) // PCM chunk size
        header.write(shortLE(1)) // PCM format
        header.write(shortLE(1)) // Mono
        header.write(intLE(sampleRate))
        header.write(intLE(byteRate))
        header.write(shortLE(2)) // Block align
        header.write(shortLE(16)) // Bits per sample
        header.write("data".toByteArray())
        header.write(intLE(pcmBytes.size))

        FileOutputStream(file).use { fos ->
            fos.write(header.toByteArray())
            fos.write(pcmBytes)
        }
    }

    private fun intLE(value: Int): ByteArray =
        ByteBuffer.allocate(4).order(ByteOrder.LITTLE_ENDIAN).putInt(value).array()

    private fun shortLE(value: Short): ByteArray =
        ByteBuffer.allocate(2).order(ByteOrder.LITTLE_ENDIAN).putShort(value).array()
}
