package app.shilex.android.ui

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import app.shilex.android.assistant.Emotion
import app.shilex.android.assistant.Phase
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin

/**
 * Animated RIN AI Character Avatar with GIF-style smooth frame expressions:
 * - Reacts to all 9 [Emotion] states (Happy, Friendly, Excited, Calm, Professional, Serious, Caring, Curious, Encouraging)
 * - Reacts to conversation states ([Phase.Off], [Phase.Connecting], [Phase.Listening], [Phase.Speaking])
 * - Lip-syncs smoothly with voice loudness [level]
 * - Honors [animationsEnabled] setting cleanly
 */
@Composable
fun RinCharacter(
    phase: Phase,
    emotion: Emotion,
    modifier: Modifier = Modifier,
    level: Float = 0f,
    animationsEnabled: Boolean = true,
) {
    val glass = RinGlass
    val emotionColor = Color(emotion.glowColorHex)
    val voice by animateFloatAsState(
        targetValue = level.coerceIn(0f, 1f),
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "char_voice",
    )

    val transition = rememberInfiniteTransition(label = "rin_char")
    val pulse by if (animationsEnabled) {
        transition.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(tween(4200, easing = LinearEasing), RepeatMode.Restart),
            label = "pulse",
        )
    } else {
        remember { androidx.compose.runtime.mutableFloatStateOf(0.2f) }
    }

    val bob by if (animationsEnabled) {
        transition.animateFloat(
            initialValue = -1f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(tween(2400, easing = FastOutSlowInEasing), RepeatMode.Reverse),
            label = "bob",
        )
    } else {
        remember { androidx.compose.runtime.mutableFloatStateOf(0f) }
    }

    val blinkPhase by if (animationsEnabled) {
        transition.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(tween(3800, easing = LinearEasing), RepeatMode.Restart),
            label = "blink",
        )
    } else {
        remember { androidx.compose.runtime.mutableFloatStateOf(0f) }
    }

    val mouthPath = remember { Path() }
    val browPath = remember { Path() }

    Canvas(modifier) {
        val w = size.width
        val h = size.height
        val floatOffset = if (animationsEnabled) bob * (size.minDimension * 0.022f) else 0f
        val c = Offset(w / 2f, h / 2f + floatOffset)
        val radius = size.minDimension * 0.34f * (1f + 0.045f * voice)

        // Outer aurora aura
        val auraAlpha = when (phase) {
            Phase.Off -> 0.20f
            Phase.Connecting -> 0.32f
            Phase.Listening -> 0.38f + 0.20f * voice
            Phase.Speaking -> 0.44f + 0.25f * voice
        }
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(emotionColor.copy(alpha = auraAlpha), glass.secondaryAccent.copy(alpha = auraAlpha * 0.45f), Color.Transparent),
                center = c,
                radius = radius * 1.95f,
            ),
            radius = radius * 1.95f,
            center = c,
        )

        // Orbiting glass ring when active or connecting
        if (phase != Phase.Off) {
            val ringRadius = radius * 1.24f
            rotate(pulse * 360f, pivot = c) {
                drawArc(
                    brush = Brush.sweepGradient(listOf(Color.Transparent, glass.accent, emotionColor, Color.Transparent), c),
                    startAngle = 0f,
                    sweepAngle = if (phase == Phase.Connecting) 190f else 130f,
                    useCenter = false,
                    topLeft = Offset(c.x - ringRadius, c.y - ringRadius),
                    size = Size(ringRadius * 2f, ringRadius * 2f),
                    style = Stroke(width = 3.2f * density, cap = StrokeCap.Round),
                )
            }
        }

        // Character glass visor head
        val headGradient = Brush.linearGradient(
            colors = listOf(
                Color(0xFF0F172A),
                Color(0xFF1E293B),
                emotionColor.copy(alpha = 0.28f),
            ),
            start = Offset(c.x - radius, c.y - radius),
            end = Offset(c.x + radius, c.y + radius),
        )
        drawCircle(brush = headGradient, radius = radius, center = c)

        // Rim glass highlight
        drawCircle(
            brush = Brush.linearGradient(
                listOf(Color.White.copy(alpha = 0.55f), emotionColor.copy(alpha = 0.55f), Color.Transparent),
            ),
            radius = radius,
            center = c,
            style = Stroke(width = 2.4f * density),
        )

        // Top-left gloss reflection
        drawCircle(
            brush = Brush.radialGradient(
                listOf(Color.White.copy(alpha = 0.22f), Color.Transparent),
                center = Offset(c.x - radius * 0.36f, c.y - radius * 0.42f),
                radius = radius * 0.65f,
            ),
            radius = radius * 0.8f,
            center = c,
        )

        // Visor inner screen
        val visorWidth = radius * 1.46f
        val visorHeight = radius * 0.96f
        val visorTopLeft = Offset(c.x - visorWidth / 2f, c.y - visorHeight / 2f + radius * 0.04f)
        drawRoundRect(
            color = Color(0xFF060B16).copy(alpha = 0.88f),
            topLeft = visorTopLeft,
            size = Size(visorWidth, visorHeight),
            cornerRadius = CornerRadius(visorHeight * 0.48f, visorHeight * 0.48f),
        )
        drawRoundRect(
            color = emotionColor.copy(alpha = 0.45f),
            topLeft = visorTopLeft,
            size = Size(visorWidth, visorHeight),
            cornerRadius = CornerRadius(visorHeight * 0.48f, visorHeight * 0.48f),
            style = Stroke(width = 1.4f * density),
        )

        // Blink logic (quick blink near end of 3.8s cycle)
        val blinking = animationsEnabled && blinkPhase > 0.94f
        val eyeY = c.y - radius * 0.08f
        val eyeOffsetX = radius * 0.33f
        val eyeRadius = radius * 0.115f

        val eyeColor = when (emotion) {
            Emotion.SERIOUS -> Color(0xFFFBBF24)
            Emotion.CARING -> Color(0xFFF472B6)
            Emotion.CALM -> Color(0xFF34D399)
            else -> glass.accent
        }

        if (blinking) {
            val lineW = eyeRadius * 1.8f
            drawLine(eyeColor, Offset(c.x - eyeOffsetX - lineW / 2, eyeY), Offset(c.x - eyeOffsetX + lineW / 2, eyeY), strokeWidth = 3f * density, cap = StrokeCap.Round)
            drawLine(eyeColor, Offset(c.x + eyeOffsetX - lineW / 2, eyeY), Offset(c.x + eyeOffsetX + lineW / 2, eyeY), strokeWidth = 3f * density, cap = StrokeCap.Round)
        } else if (emotion == Emotion.HAPPY || emotion == Emotion.EXCITED) {
            // Cheerful curved smiling eyes
            listOf(-1f, 1f).forEach { dir ->
                val ex = c.x + dir * eyeOffsetX
                drawArc(
                    color = eyeColor,
                    startAngle = 195f,
                    sweepAngle = 150f,
                    useCenter = false,
                    topLeft = Offset(ex - eyeRadius * 1.15f, eyeY - eyeRadius * 0.7f),
                    size = Size(eyeRadius * 2.3f, eyeRadius * 1.9f),
                    style = Stroke(width = 3.2f * density, cap = StrokeCap.Round),
                )
            }
        } else {
            val scaleY = when (emotion) {
                Emotion.CALM -> 0.68f
                Emotion.SERIOUS, Emotion.ANGRY -> 0.78f
                Emotion.SAD -> 0.72f
                Emotion.CURIOUS -> 1.18f
                else -> 1.0f
            }
            listOf(-1f, 1f).forEach { dir ->
                val ex = c.x + dir * eyeOffsetX
                val lookShift = if (phase == Phase.Connecting && animationsEnabled) sin(pulse * 2 * PI.toFloat()) * radius * 0.04f else 0f
                drawOval(
                    color = eyeColor,
                    topLeft = Offset(ex - eyeRadius + lookShift, eyeY - eyeRadius * scaleY),
                    size = Size(eyeRadius * 2f, eyeRadius * 2f * scaleY),
                )
                drawCircle(
                    color = Color.White.copy(alpha = 0.85f),
                    radius = eyeRadius * 0.30f,
                    center = Offset(ex + eyeRadius * 0.28f + lookShift, eyeY - eyeRadius * 0.28f * scaleY),
                )
            }
        }

        // Expressive eyebrows for Serious / Curious / Caring / Encouraging / Angry / Sad
        if (emotion in setOf(Emotion.SERIOUS, Emotion.CURIOUS, Emotion.CARING, Emotion.ENCOURAGING, Emotion.ANGRY, Emotion.SAD)) {
            val browY = eyeY - eyeRadius * 1.55f
            listOf(-1f, 1f).forEach { dir ->
                val bx = c.x + dir * eyeOffsetX
                val tilt = when (emotion) {
                    Emotion.SERIOUS -> dir * 4f * density
                    Emotion.ANGRY -> dir * 6f * density
                    Emotion.SAD, Emotion.CARING -> -dir * 3.5f * density
                    Emotion.CURIOUS -> if (dir > 0) -4f * density else 1f * density
                    Emotion.ENCOURAGING -> -2.5f * density
                    else -> 0f
                }
                browPath.reset()
                browPath.moveTo(bx - eyeRadius * 1.0f, browY - tilt * 0.5f)
                browPath.lineTo(bx + eyeRadius * 1.0f, browY + tilt * 0.5f)
                drawPath(browPath, eyeColor.copy(alpha = 0.85f), style = Stroke(width = 2.2f * density, cap = StrokeCap.Round))
            }
        }

        // Cheek blush on Friendly / Caring / Happy
        if (emotion in setOf(Emotion.FRIENDLY, Emotion.CARING, Emotion.HAPPY, Emotion.EXCITED)) {
            listOf(-1f, 1f).forEach { dir ->
                drawOval(
                    color = Color(0xFFF472B6).copy(alpha = 0.24f),
                    topLeft = Offset(c.x + dir * (eyeOffsetX + eyeRadius * 0.45f) - eyeRadius * 0.8f, eyeY + eyeRadius * 0.9f),
                    size = Size(eyeRadius * 1.6f, eyeRadius * 0.85f),
                )
            }
        }

        // Mouth: animated lip-sync when speaking, gentle curve otherwise
        val mouthY = c.y + radius * 0.22f
        val mouthW = radius * 0.34f
        if (phase == Phase.Speaking || voice > 0.14f) {
            val openH = (radius * 0.10f + radius * 0.22f * voice + abs(sin(pulse * 14f)) * radius * 0.06f)
            drawRoundRect(
                color = eyeColor,
                topLeft = Offset(c.x - mouthW * 0.55f, mouthY - openH * 0.35f),
                size = Size(mouthW * 1.1f, openH),
                cornerRadius = CornerRadius(openH * 0.5f, openH * 0.5f),
            )
        } else {
            val smileCurve = when (emotion) {
                Emotion.HAPPY, Emotion.EXCITED -> radius * 0.14f
                Emotion.FRIENDLY, Emotion.CARING, Emotion.ENCOURAGING -> radius * 0.10f
                Emotion.CALM, Emotion.PROFESSIONAL -> radius * 0.05f
                Emotion.CURIOUS -> radius * 0.04f
                Emotion.SERIOUS -> -radius * 0.02f
                Emotion.SAD -> -radius * 0.08f
                Emotion.ANGRY -> -radius * 0.10f
            }
            mouthPath.reset()
            mouthPath.moveTo(c.x - mouthW * 0.5f, mouthY)
            mouthPath.quadraticTo(c.x, mouthY + smileCurve, c.x + mouthW * 0.5f, mouthY)
            drawPath(mouthPath, eyeColor, style = Stroke(width = 2.6f * density, cap = StrokeCap.Round))
        }
    }
}

/**
 * Live responsive Voice Waveform bar visualizer synchronized with voice loudness [level]
 * and conversation [phase].
 */
@Composable
fun VoiceWaveform(
    phase: Phase,
    level: Float,
    modifier: Modifier = Modifier,
    animationsEnabled: Boolean = true,
    barCount: Int = 24,
) {
    val glass = RinGlass
    val active = phase != Phase.Off
    val smoothLevel by animateFloatAsState(
        targetValue = level.coerceIn(0f, 1f),
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "wave_level",
    )
    val t by if (active && animationsEnabled) {
        rememberInfiniteTransition(label = "wave").animateFloat(
            initialValue = 0f,
            targetValue = (2 * PI).toFloat(),
            animationSpec = infiniteRepeatable(tween(1100, easing = LinearEasing), RepeatMode.Restart),
            label = "wave_phase",
        )
    } else {
        remember { androidx.compose.runtime.mutableFloatStateOf(0f) }
    }

    Canvas(modifier) {
        val barWidth = size.width / (barCount * 1.85f)
        val gap = (size.width - barWidth * barCount) / (barCount - 1).coerceAtLeast(1)
        val centerY = size.height / 2f

        for (i in 0 until barCount) {
            val normPos = (i - barCount / 2f) / (barCount / 2f)
            val envelope = 1f - abs(normPos) * 0.55f
            val wave = if (active) {
                val amp = when (phase) {
                    Phase.Speaking -> 0.45f + 0.55f * smoothLevel
                    Phase.Listening -> 0.25f + 0.70f * smoothLevel
                    Phase.Connecting -> 0.28f
                    Phase.Off -> 0.08f
                }
                (0.18f + amp * envelope * abs(sin(t + i * 0.52f))).coerceIn(0.12f, 1f)
            } else {
                0.10f + 0.05f * envelope
            }
            val barH = size.height * wave
            val x = i * (barWidth + gap)
            drawRoundRect(
                brush = Brush.verticalGradient(listOf(glass.accent, glass.secondaryAccent)),
                topLeft = Offset(x, centerY - barH / 2f),
                size = Size(barWidth, barH),
                cornerRadius = CornerRadius(barWidth / 2f, barWidth / 2f),
                alpha = if (active) 0.92f else 0.35f,
            )
        }
    }
}
