package app.shilex.android.ui

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import app.shilex.android.data.ButtonAnimStyle
import app.shilex.android.data.UiStylePreset
import app.shilex.android.task.BackgroundEngineStatus

/** State feedback variants supported by [AnimatedRabbitButton]. */
enum class RabbitButtonState { Normal, Loading, Success, Error }

/** Glassmorphic container reflecting the active [UiStylePreset] borders, corners, elevation, and sheen. */
@Composable
fun GlassCard(
    modifier: Modifier = Modifier,
    elevated: Boolean = false,
    content: @Composable ColumnScope.() -> Unit,
) {
    val glass = RinGlass
    val style = glass.uiStyle
    val shape = RoundedCornerShape(style.cardCornerDp.dp)
    val fill = if (elevated) glass.glassFillElevated else glass.glassFill
    val borderBrush = if (style == UiStylePreset.HOLOGRAPHIC || style == UiStylePreset.DYNAMIC_AURORA || style == UiStylePreset.NEON_DARK) {
        Brush.linearGradient(listOf(glass.accent.copy(alpha = 0.72f), glass.secondaryAccent.copy(alpha = 0.62f), glass.glassBorder))
    } else {
        SolidColor(glass.glassBorder)
    }
    val elev = if (elevated && glass.glassEnabled) style.elevationDp.dp else 0.dp
    Column(
        modifier = modifier
            .fillMaxWidth()
            .then(
                if (elev > 0.dp) Modifier.shadow(elev, shape, ambientColor = glass.accent.copy(alpha = style.glowAlpha), spotColor = glass.accent.copy(alpha = style.glowAlpha)) else Modifier,
            )
            .clip(shape)
            .background(
                brush = Brush.verticalGradient(
                    listOf(
                        fill,
                        fill.copy(alpha = (fill.alpha * if (glass.glassEnabled) 0.86f else 1f).coerceIn(0f, 1f)),
                    ),
                ),
                shape = shape,
            )
            .border(style.borderWidthDp.dp, borderBrush, shape),
    ) {
        if (glass.glassEnabled && glass.glassStrength > 0.25f) {
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(1.dp)
                    .background(
                        Brush.horizontalGradient(
                            listOf(Color.Transparent, Color.White.copy(alpha = if (glass.isDark) 0.24f * glass.glassStrength else 0.55f), Color.Transparent),
                        ),
                    ),
            )
        }
        Column(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
            content = content,
        )
    }
}

/** Interactive button honoring [ButtonAnimStyle], [UiStylePreset] shape, haptics, and state feedback. */
@Composable
fun AnimatedRabbitButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    buttonState: RabbitButtonState = RabbitButtonState.Normal,
    testTag: String? = null,
) {
    val glass = RinGlass
    val haptic = LocalHapticFeedback.current
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val animEnabled = !glass.reducedMotion && glass.buttonAnimStyle != ButtonAnimStyle.SUBTLE_OFF
    val shape = RoundedCornerShape(glass.uiStyle.buttonCornerDp.dp)

    val pressScale by animateFloatAsState(
        targetValue = if (pressed && animEnabled && enabled) 0.96f else 1.0f,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow, dampingRatio = 0.65f),
        label = "rabbit_btn_scale",
    )

    val pulseAlpha = if (animEnabled && glass.buttonAnimStyle == ButtonAnimStyle.NEON_PULSE && enabled) {
        rememberInfiniteTransition(label = "rabbit_btn_pulse").animateFloat(
            initialValue = 0.45f,
            targetValue = 0.92f,
            animationSpec = infiniteRepeatable(tween(950), RepeatMode.Reverse),
            label = "pulse_alpha",
        ).value
    } else {
        0.55f
    }

    val shimmerShift = if (animEnabled && glass.buttonAnimStyle == ButtonAnimStyle.GLASS_SHIMMER && enabled) {
        rememberInfiniteTransition(label = "rabbit_btn_shimmer").animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(tween(1800), RepeatMode.Restart),
            label = "shimmer_shift",
        ).value
    } else {
        0f
    }

    val bgBrush = when (buttonState) {
        RabbitButtonState.Success -> SolidColor(Color(0xFF10B981))
        RabbitButtonState.Error -> SolidColor(MaterialTheme.colorScheme.error)
        else -> if (!enabled) {
            SolidColor(MaterialTheme.colorScheme.surfaceVariant)
        } else if (glass.buttonAnimStyle == ButtonAnimStyle.GLASS_SHIMMER && animEnabled) {
            Brush.linearGradient(
                colorStops = arrayOf(
                    0f to glass.accent,
                    (shimmerShift * 0.8f).coerceIn(0.05f, 0.85f) to Color.White.copy(alpha = 0.35f),
                    1f to glass.secondaryAccent,
                ),
            )
        } else {
            Brush.linearGradient(listOf(glass.accent, glass.secondaryAccent))
        }
    }

    val labelColor = if (!enabled) Muted else Color.White
    val tagMod = if (testTag != null) Modifier.testTag(testTag) else Modifier
    Box(
        modifier = modifier
            .then(tagMod)
            .heightIn(min = 48.dp)
            .scale(pressScale)
            .then(
                if (enabled && glass.buttonAnimStyle == ButtonAnimStyle.NEON_PULSE && animEnabled) {
                    Modifier.shadow(10.dp, shape, ambientColor = glass.accent.copy(alpha = pulseAlpha), spotColor = glass.accent.copy(alpha = pulseAlpha))
                } else {
                    Modifier
                },
            )
            .clip(shape)
            .background(bgBrush, shape)
            .border(1.dp, Color.White.copy(alpha = if (glass.buttonAnimStyle == ButtonAnimStyle.NEON_PULSE) pulseAlpha else 0.25f), shape)
            .clickable(
                enabled = enabled && buttonState != RabbitButtonState.Loading,
                interactionSource = interactionSource,
                indication = androidx.compose.material3.ripple(color = Color.White),
                onClick = {
                    if (glass.buttonAnimStyle != ButtonAnimStyle.SUBTLE_OFF) {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    }
                    onClick()
                },
            )
            .padding(horizontal = 18.dp, vertical = 12.dp),
        contentAlignment = Alignment.Center,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (buttonState == RabbitButtonState.Loading) {
                CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = labelColor)
            }
            val displayText = when (buttonState) {
                RabbitButtonState.Success -> "✓ $text"
                RabbitButtonState.Error -> "! $text"
                else -> text
            }
            Text(displayText, style = MaterialTheme.typography.labelLarge, color = labelColor)
        }
    }
}

/** A titled group of rows on a glassmorphic card. */
@Composable
fun Section(title: String?, modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Column(modifier.fillMaxWidth()) {
        if (title != null) {
            Text(
                title.uppercase(),
                style = MaterialTheme.typography.titleSmall,
                color = Accent,
                modifier = Modifier.padding(start = 6.dp, bottom = 8.dp),
            )
        }
        GlassCard(content = content)
    }
}

/** One setting: a title, a plain-language explanation and a switch. */
@Composable
fun SwitchRow(
    title: String,
    detail: String,
    checked: Boolean,
    enabled: Boolean = true,
    testTag: String? = null,
    onChange: (Boolean) -> Unit,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 52.dp)
            .padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            Text(detail, style = MaterialTheme.typography.bodySmall, color = Muted, modifier = Modifier.padding(top = 2.dp))
        }
        Spacer(Modifier.width(12.dp))
        Switch(
            checked = checked,
            enabled = enabled,
            onCheckedChange = onChange,
            modifier = if (testTag != null) Modifier.testTag(testTag) else Modifier,
        )
    }
}

/** A row of text with an optional trailing control. */
@Composable
fun InfoRow(title: String, detail: String, trailing: @Composable (() -> Unit)? = null) {
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            if (detail.isNotEmpty()) {
                Text(detail, style = MaterialTheme.typography.bodySmall, color = Muted, modifier = Modifier.padding(top = 2.dp))
            }
        }
        if (trailing != null) {
            Spacer(Modifier.width(12.dp))
            trailing()
        }
    }
}

/** Transparent Background Service status bar with Start/Stop button (no floating watermark). */
@Composable
fun BackgroundServiceCard(
    status: BackgroundEngineStatus,
    onStart: () -> Unit,
    onStop: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val activeColor = if (status.enabled) Accent else Muted
    GlassCard(modifier = modifier, elevated = true) {
        Row(
            Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Box(Modifier.size(8.dp).background(activeColor, CircleShape))
                    Text(
                        if (status.enabled) "Background Engine Active" else "Background Engine Paused",
                        style = MaterialTheme.typography.titleMedium,
                    )
                }
                val summary = buildString {
                    append(if (status.accessibilityConnected) "Accessibility: Connected" else "Accessibility: Off")
                    append(" · ")
                    append(if (status.ttsReady) "Voice: Ready" else "Voice: Warming up")
                    if (status.activeTaskTitle != null) {
                        append(" · Running: ${status.activeTaskTitle}")
                    } else if (status.queueSize > 0) {
                        append(" · Queue: ${status.queueSize}")
                    }
                }
                Text(summary, style = MaterialTheme.typography.bodySmall, color = Muted, modifier = Modifier.padding(top = 3.dp))
            }
            Spacer(Modifier.width(10.dp))
            FilledTonalButton(
                onClick = { if (status.enabled) onStop() else onStart() },
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("background_service_toggle_button"),
                colors = ButtonDefaults.filledTonalButtonColors(
                    containerColor = if (status.enabled) MaterialTheme.colorScheme.error.copy(alpha = 0.16f) else Accent.copy(alpha = 0.18f),
                    contentColor = if (status.enabled) MaterialTheme.colorScheme.error else Accent,
                ),
            ) {
                Text(if (status.enabled) "Stop" else "Start")
            }
        }
    }
}

/** A small rounded label, e.g. "Happy", "Google Gemini", or "On phone". */
@Composable
fun Pill(text: String, color: Color, modifier: Modifier = Modifier, dot: Boolean = true) {
    Row(
        modifier
            .background(color.copy(alpha = 0.14f), RoundedCornerShape(50))
            .border(1.dp, color.copy(alpha = 0.25f), RoundedCornerShape(50))
            .padding(horizontal = 10.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        if (dot) Box(Modifier.size(6.dp).background(color, CircleShape))
        Text(text, style = MaterialTheme.typography.labelMedium, color = color)
    }
}

/** Material's microphone glyph (not in the core icon set). */
val MicIcon: ImageVector by lazy {
    ImageVector.Builder("Mic", 24.dp, 24.dp, 24f, 24f).apply {
        path(fill = SolidColor(Color.Black)) {
            moveTo(12f, 14f)
            curveToRelative(1.66f, 0f, 2.99f, -1.34f, 2.99f, -3f)
            lineTo(15f, 5f)
            curveToRelative(0f, -1.66f, -1.34f, -3f, -3f, -3f)
            reflectiveCurveTo(9f, 3.34f, 9f, 5f)
            verticalLineToRelative(6f)
            curveToRelative(0f, 1.66f, 1.34f, 3f, 3f, 3f)
            close()
            moveTo(17.3f, 11f)
            curveToRelative(0f, 3f, -2.54f, 5.1f, -5.3f, 5.1f)
            reflectiveCurveTo(6.7f, 14f, 6.7f, 11f)
            lineTo(5f, 11f)
            curveToRelative(0f, 3.41f, 2.72f, 6.23f, 6f, 6.72f)
            lineTo(11f, 21f)
            horizontalLineToRelative(2f)
            verticalLineToRelative(-3.28f)
            curveToRelative(3.28f, -0.48f, 6f, -3.3f, 6f, -6.72f)
            horizontalLineToRelative(-1.7f)
            close()
        }
    }.build()
}
