package com.example.media

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import com.example.data.CameraMotion
import com.example.data.CharacterProfile
import com.example.data.SceneClip
import com.example.data.formatTimecode
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

/**
 * Dynamic, scene-aware on-device animated motion renderer.
 * Draws layered parallax environments, consistent stylized character blocking driven by
 * timestamped ActionCues, speaking mouth/waveform animations synced to DialogueLine timestamps,
 * camera pan/zoom motion, and subtle ambient light particles — 100% offline & free.
 */
object LocalMotionSceneRenderer {

    private enum class EnvTheme {
        CLASSROOM, MARKET_STREET, OUTDOOR_NATURE, NIGHT_CITY, OFFICE_STUDIO, CINEMA_STAGE
    }

    fun drawScene(
        canvas: Canvas,
        w: Int,
        h: Int,
        scene: SceneClip,
        characters: List<CharacterProfile>,
        localSec: Float,
        progress: Float,
        showBadge: Boolean
    ) {
        val minDim = min(w, h).toFloat()
        val theme = detectEnvironment(scene)
        val camScale = when (scene.cameraMotion) {
            CameraMotion.PUSH_IN -> 1.0f + 0.12f * progress
            CameraMotion.PULL_OUT -> 1.14f - 0.12f * progress
            CameraMotion.CLOSE_UP -> 1.18f
            CameraMotion.WIDE_SHOT -> 0.98f
            CameraMotion.TRACKING_LEFT, CameraMotion.TRACKING_RIGHT -> 1.08f
            CameraMotion.STATIC -> 1.0f
        }
        val camPanX = when (scene.cameraMotion) {
            CameraMotion.TRACKING_LEFT -> (0.5f - progress) * w * 0.12f
            CameraMotion.TRACKING_RIGHT -> (progress - 0.5f) * w * 0.12f
            CameraMotion.PUSH_IN -> sin(localSec * 0.6f) * w * 0.01f
            else -> 0f
        }

        // 1. Background & animated parallax environment
        canvas.save()
        canvas.translate(w / 2f + camPanX, h / 2f)
        canvas.scale(camScale, camScale)
        canvas.translate(-w / 2f, -h / 2f)

        drawEnvironmentBackdrop(canvas, w.toFloat(), h.toFloat(), theme, localSec, progress, scene.accentColorHex.toInt())

        // 2. Ambient drifting light motes / dust particles for alive depth
        drawAmbientParticles(canvas, w.toFloat(), h.toFloat(), localSec, theme)

        // 3. Consistent animated character actors performing timestamped action cues
        drawCharacters(canvas, w.toFloat(), h.toFloat(), scene, characters, localSec, progress)

        canvas.restore()

        // 4. Clean non-intrusive HUD: honest badge, scene title/location, active dialogue indicator
        drawSceneHud(canvas, w, h, minDim, scene, localSec, progress, showBadge)
    }

    private fun detectEnvironment(scene: SceneClip): EnvTheme {
        val text = "${scene.location} ${scene.title} ${scene.visualDescription}".lowercase()
        return when {
            listOf("classroom", "school", "chalkboard", "board", "student", "desk", "teacher", "lecture")
                .any { text.contains(it) } -> EnvTheme.CLASSROOM
            listOf("market", "street", "road", "shop", "bus", "lagos", "traffic", "town", "vendor")
                .any { text.contains(it) } -> EnvTheme.MARKET_STREET
            listOf("night", "city", "neon", "bar", "club", "midnight", "evening", "skyline")
                .any { text.contains(it) } -> EnvTheme.NIGHT_CITY
            listOf("forest", "beach", "park", "outdoor", "garden", "farm", "village", "field", "nature", "sun")
                .any { text.contains(it) } -> EnvTheme.OUTDOOR_NATURE
            listOf("office", "studio", "desk", "laptop", "meeting", "podcast", "kitchen", "room", "home")
                .any { text.contains(it) } -> EnvTheme.OFFICE_STUDIO
            else -> EnvTheme.CINEMA_STAGE
        }
    }

    private fun drawEnvironmentBackdrop(
        canvas: Canvas,
        w: Float,
        h: Float,
        theme: EnvTheme,
        t: Float,
        progress: Float,
        accentColor: Int
    ) {
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        val floorY = h * 0.72f

        when (theme) {
            EnvTheme.CLASSROOM -> {
                // Warm sunlit classroom wall
                paint.shader = LinearGradient(
                    0f, 0f, 0f, floorY,
                    intArrayOf(Color.parseColor("#2A3342"), Color.parseColor("#1E293B")),
                    null, Shader.TileMode.CLAMP
                )
                canvas.drawRect(-w * 0.2f, -h * 0.2f, w * 1.2f, floorY, paint)
                paint.shader = null

                // Wooden floor with perspective lines
                paint.shader = LinearGradient(
                    0f, floorY, 0f, h * 1.2f,
                    intArrayOf(Color.parseColor("#4A3525"), Color.parseColor("#241911")),
                    null, Shader.TileMode.CLAMP
                )
                canvas.drawRect(-w * 0.2f, floorY, w * 1.2f, h * 1.2f, paint)
                paint.shader = null

                // Green chalkboard
                val boardRect = RectF(w * 0.20f, h * 0.25f, w * 0.80f, h * 0.50f)
                paint.color = Color.parseColor("#5C3D28")
                canvas.drawRoundRect(
                    RectF(boardRect.left - 10f, boardRect.top - 10f, boardRect.right + 10f, boardRect.bottom + 10f),
                    12f, 12f, paint
                )
                paint.color = Color.parseColor("#1A3F32")
                canvas.drawRect(boardRect, paint)
                // Chalk scribble lines
                paint.color = Color.argb(110, 240, 248, 255)
                paint.strokeWidth = max(2f, h * 0.003f)
                for (i in 0..3) {
                    val ly = boardRect.top + boardRect.height() * (0.24f + i * 0.18f)
                    canvas.drawLine(
                        boardRect.left + boardRect.width() * 0.08f,
                        ly,
                        boardRect.left + boardRect.width() * (0.45f + (i % 2) * 0.3f),
                        ly,
                        paint
                    )
                }

                // Bright sunlit window on the left with animated light beam
                val winRect = RectF(w * 0.03f, h * 0.24f, w * 0.15f, h * 0.50f)
                paint.color = Color.parseColor("#67C5E8")
                canvas.drawRoundRect(winRect, 8f, 8f, paint)
                val beamPath = Path().apply {
                    moveTo(winRect.left, winRect.top)
                    lineTo(winRect.right, winRect.top)
                    lineTo(w * (0.58f + 0.05f * sin(t * 0.4f)), floorY + h * 0.1f)
                    lineTo(w * 0.08f, floorY + h * 0.1f)
                    close()
                }
                paint.color = Color.argb(30, 255, 238, 175)
                canvas.drawPath(beamPath, paint)

                // Doorway on the right
                paint.color = Color.parseColor("#543A28")
                canvas.drawRect(w * 0.85f, h * 0.30f, w * 0.96f, floorY, paint)
                paint.color = Color.parseColor("#D4AF37")
                canvas.drawCircle(w * 0.875f, h * 0.52f, max(4f, w * 0.008f), paint)

                // Teacher's table
                paint.color = Color.parseColor("#6B442A")
                canvas.drawRect(w * 0.26f, h * 0.62f, w * 0.52f, h * 0.655f, paint)
                paint.color = Color.parseColor("#472C1A")
                canvas.drawRect(w * 0.28f, h * 0.655f, w * 0.30f, floorY, paint)
                canvas.drawRect(w * 0.48f, h * 0.655f, w * 0.50f, floorY, paint)

                // Student desks silhouettes in foreground corners
                paint.color = Color.argb(200, 35, 24, 18)
                canvas.drawRoundRect(RectF(w * 0.02f, h * 0.77f, w * 0.28f, h * 0.82f), 8f, 8f, paint)
                canvas.drawRoundRect(RectF(w * 0.72f, h * 0.77f, w * 0.98f, h * 0.82f), 8f, 8f, paint)
            }

            EnvTheme.OUTDOOR_NATURE -> {
                paint.shader = LinearGradient(
                    0f, 0f, 0f, floorY,
                    intArrayOf(Color.parseColor("#1D4E89"), Color.parseColor("#67C5E8"), Color.parseColor("#FDE68A")),
                    floatArrayOf(0f, 0.6f, 1f), Shader.TileMode.CLAMP
                )
                canvas.drawRect(-w * 0.2f, -h * 0.2f, w * 1.2f, floorY, paint)
                paint.shader = null

                // Rising/drifting warm sun
                paint.color = Color.argb(180, 255, 232, 130)
                canvas.drawCircle(w * (0.72f - 0.1f * progress), h * 0.24f, min(w, h) * 0.09f, paint)

                // Drifting clouds
                paint.color = Color.argb(135, 255, 255, 255)
                val cloudX1 = ((progress * 0.45f + 0.15f) % 1.2f) * w
                canvas.drawOval(RectF(cloudX1, h * 0.18f, cloudX1 + w * 0.22f, h * 0.24f), paint)
                val cloudX2 = ((progress * 0.30f + 0.62f) % 1.2f) * w
                canvas.drawOval(RectF(cloudX2, h * 0.27f, cloudX2 + w * 0.18f, h * 0.32f), paint)

                // Rolling hills
                val hillPath = Path().apply {
                    moveTo(-w * 0.2f, floorY)
                    quadTo(w * 0.25f, h * 0.48f, w * 0.6f, h * 0.64f)
                    quadTo(w * 0.85f, h * 0.50f, w * 1.2f, floorY)
                    lineTo(w * 1.2f, h * 1.2f)
                    lineTo(-w * 0.2f, h * 1.2f)
                    close()
                }
                paint.color = Color.parseColor("#14532D")
                canvas.drawPath(hillPath, paint)

                paint.color = Color.parseColor("#166534")
                canvas.drawRect(-w * 0.2f, floorY, w * 1.2f, h * 1.2f, paint)
            }

            EnvTheme.MARKET_STREET -> {
                paint.shader = LinearGradient(
                    0f, 0f, 0f, floorY,
                    intArrayOf(Color.parseColor("#0F172A"), Color.parseColor("#7C2D12"), Color.parseColor("#EA580C")),
                    floatArrayOf(0f, 0.58f, 1f), Shader.TileMode.CLAMP
                )
                canvas.drawRect(-w * 0.2f, -h * 0.2f, w * 1.2f, floorY, paint)
                paint.shader = null

                // Warm distant skyline
                paint.color = Color.parseColor("#1E1B2E")
                for (i in 0..7) {
                    val bx = i * w * 0.14f - w * 0.05f
                    val bh = h * (0.20f + ((i * 37) % 10) * 0.025f)
                    canvas.drawRect(bx, floorY - bh, bx + w * 0.12f, floorY, paint)
                }

                // Market stall awnings
                val awningColors = intArrayOf(
                    Color.parseColor("#D97706"),
                    Color.parseColor("#0891B2"),
                    Color.parseColor("#DC2626"),
                    Color.parseColor("#059669")
                )
                for (i in 0..3) {
                    val ax = w * (0.04f + i * 0.24f)
                    paint.color = awningColors[i]
                    canvas.drawRect(ax, h * 0.53f, ax + w * 0.20f, h * 0.58f, paint)
                    paint.color = Color.parseColor("#292524")
                    canvas.drawRect(ax + w * 0.02f, h * 0.58f, ax + w * 0.18f, floorY, paint)
                }

                // Road surface with animated lane dashes
                paint.color = Color.parseColor("#1F2937")
                canvas.drawRect(-w * 0.2f, floorY, w * 1.2f, h * 1.2f, paint)
                paint.color = Color.parseColor("#F59E0B")
                for (i in 0..6) {
                    val dashX = ((i * 0.2f - progress * 0.25f) % 1.2f) * w
                    canvas.drawRect(dashX, floorY + h * 0.09f, dashX + w * 0.09f, floorY + h * 0.105f, paint)
                }
            }

            EnvTheme.NIGHT_CITY -> {
                paint.shader = LinearGradient(
                    0f, 0f, 0f, floorY,
                    intArrayOf(Color.parseColor("#020617"), Color.parseColor("#0F172A"), Color.parseColor("#312E81")),
                    null, Shader.TileMode.CLAMP
                )
                canvas.drawRect(-w * 0.2f, -h * 0.2f, w * 1.2f, floorY, paint)
                paint.shader = null

                // Twinkling stars
                for (i in 0..18) {
                    val sx = ((i * 73) % 100) / 100f * w
                    val sy = ((i * 41) % 38) / 100f * h
                    val alpha = (110 + 110 * sin(t * 2f + i)).toInt().coerceIn(40, 220)
                    paint.color = Color.argb(alpha, 255, 255, 255)
                    canvas.drawCircle(sx, sy, max(1.5f, min(w, h) * 0.004f), paint)
                }

                // City towers + glowing windows
                for (i in 0..8) {
                    val bx = i * w * 0.125f - w * 0.04f
                    val bh = h * (0.24f + ((i * 53) % 10) * 0.032f)
                    paint.color = Color.parseColor("#0B1120")
                    canvas.drawRect(bx, floorY - bh, bx + w * 0.11f, floorY, paint)
                    paint.color = if (i % 2 == 0) Color.argb(150, 34, 211, 238) else Color.argb(150, 251, 191, 36)
                    for (r in 0..3) {
                        for (c in 0..1) {
                            if ((i + r + c) % 3 != 0) {
                                canvas.drawRect(
                                    bx + w * (0.02f + c * 0.045f),
                                    floorY - bh + h * (0.04f + r * 0.055f),
                                    bx + w * (0.045f + c * 0.045f),
                                    floorY - bh + h * (0.06f + r * 0.055f),
                                    paint
                                )
                            }
                        }
                    }
                }
                paint.color = Color.parseColor("#090D16")
                canvas.drawRect(-w * 0.2f, floorY, w * 1.2f, h * 1.2f, paint)
            }

            EnvTheme.OFFICE_STUDIO, EnvTheme.CINEMA_STAGE -> {
                paint.shader = LinearGradient(
                    0f, 0f, w, h,
                    intArrayOf(Color.parseColor("#0B0E14"), darken(accentColor, 0.45f), Color.parseColor("#0F172A")),
                    floatArrayOf(0f, 0.45f, 1f), Shader.TileMode.CLAMP
                )
                canvas.drawRect(-w * 0.2f, -h * 0.2f, w * 1.2f, h * 1.2f, paint)
                paint.shader = null

                // Animated volumetric studio spotlight cones
                val spotX = w * (0.35f + 0.30f * progress)
                val beam = Path().apply {
                    moveTo(spotX - w * 0.04f, 0f)
                    lineTo(spotX + w * 0.04f, 0f)
                    lineTo(spotX + w * 0.28f, floorY + h * 0.08f)
                    lineTo(spotX - w * 0.28f, floorY + h * 0.08f)
                    close()
                }
                paint.color = Color.argb(38, 34, 211, 238)
                canvas.drawPath(beam, paint)

                // Stage floor with subtle perspective sheen
                paint.shader = LinearGradient(
                    0f, floorY, 0f, h * 1.2f,
                    intArrayOf(Color.parseColor("#1E293B"), Color.parseColor("#07090F")),
                    null, Shader.TileMode.CLAMP
                )
                canvas.drawRect(-w * 0.2f, floorY, w * 1.2f, h * 1.2f, paint)
                paint.shader = null
            }
        }
    }

    private fun drawAmbientParticles(canvas: Canvas, w: Float, h: Float, t: Float, theme: EnvTheme) {
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        val isWarm = theme == EnvTheme.CLASSROOM || theme == EnvTheme.OUTDOOR_NATURE || theme == EnvTheme.MARKET_STREET
        for (i in 0..14) {
            val px = ((i * 67f + t * (8f + (i % 5) * 3f)) % 100f) / 100f * w
            val py = ((i * 39f + sin(t * 0.8f + i) * 6f) % 72f) / 100f * h
            val r = max(2f, min(w, h) * (0.004f + (i % 3) * 0.002f))
            paint.color = if (isWarm) Color.argb(70, 255, 243, 199) else Color.argb(65, 103, 232, 249)
            canvas.drawCircle(px, py, r, paint)
        }
    }

    private fun drawCharacters(
        canvas: Canvas,
        w: Float,
        h: Float,
        scene: SceneClip,
        characters: List<CharacterProfile>,
        localSec: Float,
        progress: Float
    ) {
        val cast = if (characters.isNotEmpty()) {
            characters.take(4)
        } else {
            // Infer actors from action cues or dialogues when no character sheet is attached
            val inferred = (scene.actions.map { it.characterName } + scene.dialogues.map { it.speaker })
                .filter { it.isNotBlank() }
                .distinct()
                .take(3)
            if (inferred.isNotEmpty()) {
                inferred.map { name ->
                    CharacterProfile(
                        name = name,
                        role = "Speaker",
                        appearance = "",
                        clothing = "",
                        hairstyle = "",
                        ageGroup = "",
                        voiceStyle = ""
                    )
                }
            } else {
                listOf(
                    CharacterProfile(
                        name = "Lead",
                        role = "Lead",
                        appearance = "",
                        clothing = "",
                        hairstyle = "",
                        ageGroup = "",
                        voiceStyle = ""
                    )
                )
            }
        }

        val floorY = h * 0.75f
        val baseHeight = min(w, h) * 0.34f
        val slotCount = cast.size
        val activeDialogue = scene.dialogues.firstOrNull { localSec in it.startSec..it.endSec }

        cast.forEachIndexed { idx, character ->
            val seedHash = abs((character.name.lowercase() + scene.characterSeed.toString()).hashCode())
            val slotFraction = if (slotCount == 1) 0.5f else (0.26f + idx * (0.48f / (slotCount - 1)))
            val baseAnchorX = w * slotFraction

            // Check active action for this character
            val activeAction = scene.actions.firstOrNull {
                localSec in it.startOffsetSec..it.endOffsetSec &&
                    (it.characterName.equals(character.name, true) ||
                        character.name.contains(it.characterName, true) ||
                        it.characterName.contains(character.name, true))
            } ?: scene.actions.firstOrNull {
                it.characterName.equals(character.name, true)
            }

            val actionLower = activeAction?.action.orEmpty().lowercase()
            val isWalking = actionLower.contains("walk") || actionLower.contains("enter") || actionLower.contains("move")
            val isLaughing = actionLower.contains("laugh") || actionLower.contains("smile") || actionLower.contains("cheer")
            val isPointing = actionLower.contains("point") || actionLower.contains("wave") || actionLower.contains("greet") || actionLower.contains("address")
            val isSpeaking = activeDialogue != null && (
                activeDialogue.speaker.equals(character.name, true) ||
                    character.name.contains(activeDialogue.speaker, true) ||
                    activeDialogue.speaker.contains(character.name, true) ||
                    (slotCount == 1)
                )

            val walkOffsetX = if (isWalking) (progress - 0.5f) * w * 0.16f else 0f
            val bounceY = when {
                isLaughing -> -abs(sin(localSec * 12f + idx)) * baseHeight * 0.06f
                isWalking -> -abs(sin(localSec * 7f + idx)) * baseHeight * 0.035f
                else -> sin(localSec * 2.2f + idx) * baseHeight * 0.012f
            }

            val charX = baseAnchorX + walkOffsetX
            val charFootY = floorY + bounceY

            val isYoung = "${character.ageGroup} ${character.role}".lowercase().let {
                it.contains("student") || it.contains("kid") || it.contains("child") || it.contains("young")
            }
            val charScale = if (isYoung) 0.88f else 1.0f
            val figH = baseHeight * charScale
            val headR = figH * 0.16f
            val torsoW = figH * 0.30f
            val torsoH = figH * 0.36f

            // Ground shadow
            val shadowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(90, 0, 0, 0) }
            canvas.drawOval(
                RectF(charX - torsoW * 0.7f, floorY - figH * 0.03f, charX + torsoW * 0.7f, floorY + figH * 0.04f),
                shadowPaint
            )

            val outfitColor = pickOutfitColor(character.clothing, seedHash)
            val skinColor = pickSkinColor(character.appearance, seedHash)
            val pantsColor = darken(outfitColor, 0.45f)

            val bodyPaint = Paint(Paint.ANTI_ALIAS_FLAG)

            // Legs with stride animation if walking
            val stride = if (isWalking) sin(localSec * 7f + idx) * torsoW * 0.32f else 0f
            bodyPaint.color = pantsColor
            bodyPaint.strokeWidth = torsoW * 0.28f
            bodyPaint.strokeCap = Paint.Cap.ROUND
            val hipY = charFootY - figH * 0.32f
            canvas.drawLine(charX - torsoW * 0.22f, hipY, charX - torsoW * 0.22f + stride, charFootY, bodyPaint)
            canvas.drawLine(charX + torsoW * 0.22f, hipY, charX + torsoW * 0.22f - stride, charFootY, bodyPaint)

            // Torso (consistent outfit)
            val torsoTop = hipY - torsoH
            bodyPaint.color = outfitColor
            canvas.drawRoundRect(
                RectF(charX - torsoW / 2f, torsoTop, charX + torsoW / 2f, hipY + figH * 0.04f),
                torsoW * 0.28f, torsoW * 0.28f, bodyPaint
            )

            // Arms with expressive gestures
            val shoulderY = torsoTop + torsoH * 0.16f
            val leftSwing = if (isPointing || isSpeaking) -sin(localSec * 4.5f) * figH * 0.06f else -stride * 0.7f
            val rightWaveY = when {
                isPointing -> shoulderY - torsoH * 0.42f + sin(localSec * 5.5f) * figH * 0.05f
                isSpeaking -> shoulderY + torsoH * 0.25f + sin(localSec * 6f) * figH * 0.06f
                else -> shoulderY + torsoH * 0.65f + stride * 0.4f
            }
            bodyPaint.color = outfitColor
            bodyPaint.strokeWidth = torsoW * 0.22f
            canvas.drawLine(charX - torsoW * 0.48f, shoulderY, charX - torsoW * 0.72f, shoulderY + torsoH * 0.58f + leftSwing, bodyPaint)
            canvas.drawLine(charX + torsoW * 0.48f, shoulderY, charX + torsoW * 0.85f, rightWaveY, bodyPaint)

            // Hands
            bodyPaint.color = skinColor
            canvas.drawCircle(charX - torsoW * 0.72f, shoulderY + torsoH * 0.58f + leftSwing, torsoW * 0.13f, bodyPaint)
            canvas.drawCircle(charX + torsoW * 0.85f, rightWaveY, torsoW * 0.13f, bodyPaint)

            // Head & hair silhouette
            val headCy = torsoTop - headR * 1.15f
            if (isSpeaking) {
                // Soft glowing speaking ring synced to dialogue timestamp
                val ringPulse = 1.18f + 0.15f * sin(localSec * 14f)
                bodyPaint.color = Color.argb(90, 34, 211, 238)
                bodyPaint.style = Paint.Style.STROKE
                bodyPaint.strokeWidth = max(3f, headR * 0.12f)
                canvas.drawCircle(charX, headCy, headR * ringPulse, bodyPaint)
                bodyPaint.style = Paint.Style.FILL
            }
            bodyPaint.color = skinColor
            canvas.drawCircle(charX, headCy, headR, bodyPaint)

            // Hair cap
            bodyPaint.color = Color.parseColor("#1C1917")
            canvas.drawArc(
                RectF(charX - headR * 1.04f, headCy - headR * 1.08f, charX + headR * 1.04f, headCy + headR * 0.45f),
                180f, 180f, true, bodyPaint
            )

            // Simple expressive eyes
            bodyPaint.color = Color.parseColor("#111827")
            canvas.drawCircle(charX - headR * 0.34f, headCy - headR * 0.05f, headR * 0.11f, bodyPaint)
            canvas.drawCircle(charX + headR * 0.34f, headCy - headR * 0.05f, headR * 0.11f, bodyPaint)

            // Mouth synced to dialogue / laughter
            if (isSpeaking) {
                val mouthOpen = headR * (0.14f + 0.16f * abs(sin(localSec * 16f)))
                bodyPaint.color = Color.parseColor("#7F1D1D")
                canvas.drawOval(
                    RectF(charX - headR * 0.28f, headCy + headR * 0.24f - mouthOpen / 2f, charX + headR * 0.28f, headCy + headR * 0.24f + mouthOpen),
                    bodyPaint
                )
            } else if (isLaughing) {
                bodyPaint.color = Color.WHITE
                canvas.drawArc(
                    RectF(charX - headR * 0.34f, headCy + headR * 0.12f, charX + headR * 0.34f, headCy + headR * 0.56f),
                    0f, 180f, true, bodyPaint
                )
            } else {
                bodyPaint.color = Color.parseColor("#374151")
                bodyPaint.strokeWidth = max(2f, headR * 0.08f)
                canvas.drawLine(charX - headR * 0.22f, headCy + headR * 0.34f, charX + headR * 0.22f, headCy + headR * 0.34f, bodyPaint)
            }

            // Laughing joy sparks
            if (isLaughing) {
                val sparkPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#FBBF24") }
                for (s in 0..2) {
                    val ang = (-60 + s * 60) * PI / 180.0
                    val dist = headR * (1.4f + 0.25f * sin(localSec * 8f + s))
                    canvas.drawCircle(
                        (charX + sin(ang) * dist).toFloat(),
                        (headCy - cos(ang) * dist * 0.85).toFloat(),
                        headR * 0.11f,
                        sparkPaint
                    )
                }
            }

            // Small character nameplate beneath feet
            val namePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = if (isSpeaking) Color.parseColor("#22D3EE") else Color.argb(215, 241, 245, 249)
                textSize = (min(w, h) * 0.025f).coerceIn(11f, 30f)
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
                textAlign = Paint.Align.CENTER
            }
            val labelText = character.name.substringBefore(" ").take(14)
            canvas.drawText(labelText, charX, floorY + figH * 0.14f, namePaint)
        }
    }

    private fun drawSceneHud(
        canvas: Canvas,
        w: Int,
        h: Int,
        minDim: Float,
        scene: SceneClip,
        localSec: Float,
        progress: Float,
        showBadge: Boolean
    ) {
        val pad = minDim * 0.048f

        // Compact honest top-left pill badge
        val badgeText = if (showBadge) {
            "SCENE ${scene.sceneNumber}  ·  ${scene.cameraMotion.label.uppercase()}  ·  LOCAL MOTION"
        } else {
            "SCENE ${scene.sceneNumber}  ·  ${scene.cameraMotion.label.uppercase()}"
        }
        val tagPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#22D3EE")
            textSize = (minDim * 0.026f).coerceIn(11f, 30f)
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
        }
        val tagW = (tagPaint.measureText(badgeText) + pad * 0.9f).coerceAtMost(w - pad * 2)
        val tagRect = RectF(pad, pad, pad + tagW, pad + tagPaint.textSize * 2.0f)
        canvas.drawRoundRect(tagRect, minDim * 0.02f, minDim * 0.02f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(185, 11, 14, 20)
        })
        canvas.drawText(badgeText, tagRect.left + pad * 0.45f, tagRect.centerY() + tagPaint.textSize * 0.35f, tagPaint)

        // Compact scene title & location card near top
        val titlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = (minDim * 0.044f).coerceIn(16f, 52f)
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            setShadowLayer(6f, 0f, 2f, Color.argb(190, 0, 0, 0))
        }
        val titleLayout = StaticLayout.Builder.obtain(
            scene.title, 0, scene.title.length, titlePaint, (w - pad * 2).toInt().coerceAtLeast(80)
        ).setMaxLines(1).build()
        val titleY = tagRect.bottom + pad * 0.45f
        canvas.save()
        canvas.translate(pad, titleY)
        titleLayout.draw(canvas)
        canvas.restore()

        val locPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#FF8A4C")
            textSize = (minDim * 0.027f).coerceIn(12f, 32f)
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            setShadowLayer(4f, 0f, 1f, Color.argb(200, 0, 0, 0))
        }
        canvas.drawText(scene.location.ifBlank { "Studio Set" }, pad, titleY + titleLayout.height + locPaint.textSize * 1.15f, locPaint)

        // Active dialogue speaker waveform indicator (when speaking)
        val activeDlg = scene.dialogues.firstOrNull { localSec in it.startSec..it.endSec }
        if (activeDlg != null) {
            val pillW = minDim * 0.46f
            val pillH = tagPaint.textSize * 2.1f
            val px = w - pad - pillW
            val py = tagRect.top
            if (px > tagRect.right + 8f) {
                canvas.drawRoundRect(
                    RectF(px, py, px + pillW, py + pillH),
                    minDim * 0.02f, minDim * 0.02f,
                    Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(190, 15, 23, 42) }
                )
                val wavePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.parseColor("#A78BFA")
                    strokeWidth = max(2.5f, minDim * 0.006f)
                    strokeCap = Paint.Cap.ROUND
                }
                for (b in 0..4) {
                    val bx = px + pad * 0.35f + b * minDim * 0.018f
                    val bh = pillH * (0.22f + 0.32f * abs(sin(localSec * 14f + b * 0.9f)))
                    canvas.drawLine(bx, py + pillH / 2f - bh / 2f, bx, py + pillH / 2f + bh / 2f, wavePaint)
                }
                val spkPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.WHITE
                    textSize = tagPaint.textSize * 0.95f
                    typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
                }
                canvas.drawText(
                    activeDlg.speaker.take(14),
                    px + pad * 0.35f + minDim * 0.11f,
                    py + pillH / 2f + spkPaint.textSize * 0.35f,
                    spkPaint
                )
            }
        }

        // Bottom thin progress strip & timecode
        val barH = max(3f, minDim * 0.008f)
        val barY = h - pad * 0.55f
        canvas.drawRect(pad, barY, w - pad, barY + barH, Paint().apply { color = Color.argb(80, 255, 255, 255) })
        canvas.drawRect(pad, barY, pad + (w - pad * 2) * progress, barY + barH, Paint().apply { color = Color.parseColor("#22D3EE") })

        val tcPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(185, 226, 232, 240)
            textSize = (minDim * 0.022f).coerceIn(10f, 26f)
            typeface = Typeface.MONOSPACE
        }
        canvas.drawText(
            "${formatTimecode(localSec)} / ${formatTimecode(scene.effectiveDurationSec)}",
            pad,
            barY - barH * 1.8f,
            tcPaint
        )
    }

    private fun pickOutfitColor(clothing: String, seed: Int): Int {
        val c = clothing.lowercase()
        return when {
            c.contains("red") || c.contains("crimson") || c.contains("burgundy") -> Color.parseColor("#B91C1C")
            c.contains("blue") || c.contains("navy") || c.contains("denim") -> Color.parseColor("#1D4ED8")
            c.contains("green") || c.contains("emerald") || c.contains("olive") -> Color.parseColor("#047857")
            c.contains("white") || c.contains("cream") -> Color.parseColor("#CBD5E1")
            c.contains("yellow") || c.contains("gold") || c.contains("amber") -> Color.parseColor("#D97706")
            c.contains("purple") || c.contains("violet") -> Color.parseColor("#7C3AED")
            c.contains("pink") -> Color.parseColor("#BE185D")
            c.contains("black") || c.contains("charcoal") -> Color.parseColor("#334155")
            else -> listOf(
                Color.parseColor("#0E7490"),
                Color.parseColor("#B45309"),
                Color.parseColor("#6D28D9"),
                Color.parseColor("#047857"),
                Color.parseColor("#BE123C")
            )[seed % 5]
        }
    }

    private fun pickSkinColor(appearance: String, seed: Int): Int {
        val a = appearance.lowercase()
        return when {
            a.contains("dark") || a.contains("deep") || a.contains("african") || a.contains("nigerian") || a.contains("black") ->
                listOf(Color.parseColor("#6B4226"), Color.parseColor("#7C4D30"), Color.parseColor("#5C3720"))[seed % 3]
            a.contains("light") || a.contains("fair") || a.contains("pale") ->
                Color.parseColor("#E8BEAC")
            else -> listOf(Color.parseColor("#8D5524"), Color.parseColor("#C68642"), Color.parseColor("#7C4D30"))[seed % 3]
        }
    }

    private fun darken(color: Int, factor: Float): Int {
        return Color.rgb(
            (Color.red(color) * factor).toInt().coerceIn(0, 255),
            (Color.green(color) * factor).toInt().coerceIn(0, 255),
            (Color.blue(color) * factor).toInt().coerceIn(0, 255)
        )
    }
}
