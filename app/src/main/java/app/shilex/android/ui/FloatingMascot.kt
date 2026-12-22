package app.shilex.android.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import app.shilex.android.assistant.Emotion
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * Physics-based bouncing 3D floating mascot bubble with expandable radial quick-action menu:
 * - Drag & fling around the screen with realistic wall rebound + friction decay
 * - Tap mascot to fan out Radial Quick Actions: Circle to Search, Mic, Updates/Tasks, Settings
 */
@Composable
fun FloatingMascotOverlay(
    aiName: String,
    emotion: Emotion,
    isLive: Boolean,
    onCircleToSearch: () -> Unit,
    onToggleMic: () -> Unit,
    onOpenTasks: () -> Unit,
    onOpenSettings: () -> Unit,
) {
    val glass = RinGlass
    val density = LocalDensity.current

    BoxWithConstraints(Modifier.fillMaxSize()) {
        val bubblePx = with(density) { 58.dp.toPx() }
        val padPx = with(density) { 12.dp.toPx() }
        val bottomGuardPx = with(density) { 96.dp.toPx() }
        val maxX = (constraints.maxWidth - bubblePx - padPx).coerceAtLeast(padPx)
        val maxY = (constraints.maxHeight - bubblePx - bottomGuardPx).coerceAtLeast(padPx)

        var posX by remember(maxX) { mutableFloatStateOf(maxX - with(density) { 6.dp.toPx() }) }
        var posY by remember(maxY) { mutableFloatStateOf((maxY * 0.62f).coerceIn(padPx, maxY)) }
        var velX by remember { mutableFloatStateOf(0f) }
        var velY by remember { mutableFloatStateOf(0f) }
        var dragging by remember { mutableStateOf(false) }
        var menuOpen by remember { mutableStateOf(false) }

        // Edge-bounce inertia simulation loop
        LaunchedEffect(dragging, maxX, maxY) {
            while (isActive && !dragging) {
                if (abs(velX) > 0.6f || abs(velY) > 0.6f) {
                    var nx = posX + velX * 0.016f
                    var ny = posY + velY * 0.016f
                    if (nx < padPx) {
                        nx = padPx
                        velX = abs(velX) * 0.72f
                    } else if (nx > maxX) {
                        nx = maxX
                        velX = -abs(velX) * 0.72f
                    }
                    if (ny < padPx) {
                        ny = padPx
                        velY = abs(velY) * 0.72f
                    } else if (ny > maxY) {
                        ny = maxY
                        velY = -abs(velY) * 0.72f
                    }
                    posX = nx
                    posY = ny
                    velX *= 0.94f
                    velY *= 0.94f
                }
                delay(16L)
            }
        }

        val scale by animateFloatAsState(
            targetValue = if (menuOpen) 1.08f else 1f,
            animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy),
            label = "mascot_scale",
        )

        // Dim scrim when radial menu is expanded
        if (menuOpen) {
            Box(
                Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.28f))
                    .clickable { menuOpen = false },
            )
        }

        // Radial Quick-Action Menu Items positioned toward screen center from bubble
        val radialDistancePx = with(density) { 86.dp.toPx() }
        val baseAngle = if (posX > maxX * 0.5f) PI else 0.0
        val menuItems = listOf(
            Triple("Search", Icons.Filled.Search, onCircleToSearch),
            Triple(if (isLive) "Stop" else "Talk", MicIcon, onToggleMic),
            Triple("Tasks", Icons.AutoMirrored.Filled.List, onOpenTasks),
            Triple("Settings", Icons.Filled.Settings, onOpenSettings),
        )

        menuItems.forEachIndexed { idx, (label, icon, action) ->
            val offsetAngle = when (idx) {
                0 -> -0.58
                1 -> -0.18
                2 -> 0.22
                else -> 0.62
            }
            val angle = baseAngle + (if (posX > maxX * 0.5f) -offsetAngle * PI else offsetAngle * PI)
            val rx = (posX + cos(angle).toFloat() * radialDistancePx).coerceIn(padPx, maxX)
            val ry = (posY + sin(angle).toFloat() * radialDistancePx).coerceIn(padPx, maxY)

            AnimatedVisibility(
                visible = menuOpen,
                enter = fadeIn() + scaleIn(spring(dampingRatio = Spring.DampingRatioMediumBouncy)),
                exit = fadeOut() + scaleOut(),
                modifier = Modifier.offset { IntOffset(rx.roundToInt(), ry.roundToInt()) },
            ) {
                RadialMenuNode(
                    label = label,
                    icon = icon,
                    accent = glass.accent,
                    onClick = {
                        menuOpen = false
                        action()
                    },
                )
            }
        }

        // Draggable 3D Mascot Sphere Bubble
        val emoColor = Color(emotion.glowColorHex)
        Box(
            modifier = Modifier
                .offset { IntOffset(posX.roundToInt(), posY.roundToInt()) }
                .size(58.dp)
                .shadow(14.dp, CircleShape, ambientColor = glass.accent, spotColor = glass.accent)
                .clip(CircleShape)
                .pointerInput(maxX, maxY) {
                    val tracker = VelocityTracker()
                    detectDragGestures(
                        onDragStart = {
                            dragging = true
                            menuOpen = false
                            tracker.resetTracking()
                        },
                        onDragEnd = {
                            dragging = false
                            val v = tracker.calculateVelocity()
                            velX = v.x.coerceIn(-2400f, 2400f)
                            velY = v.y.coerceIn(-2400f, 2400f)
                        },
                        onDragCancel = { dragging = false },
                        onDrag = { change, dragAmount ->
                            change.consume()
                            tracker.addPosition(change.uptimeMillis, change.position)
                            posX = (posX + dragAmount.x).coerceIn(padPx, maxX)
                            posY = (posY + dragAmount.y).coerceIn(padPx, maxY)
                        },
                    )
                }
                .clickable { menuOpen = !menuOpen }
                .semantics { contentDescription = "$aiName floating mascot quick menu" }
                .testTag("floating_mascot_bubble"),
            contentAlignment = Alignment.Center,
        ) {
            Canvas(Modifier.fillMaxSize()) {
                val r = (size.minDimension * 0.5f) * scale
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(Color.White.copy(alpha = 0.92f), glass.accent, emoColor),
                        center = Offset(size.width * 0.34f, size.height * 0.28f),
                        radius = r * 1.35f,
                    ),
                    radius = r,
                )
            }
            if (menuOpen) {
                Icon(Icons.Filled.Close, contentDescription = "Close quick menu", tint = Color.White, modifier = Modifier.size(22.dp))
            } else {
                Text(
                    text = aiName.take(1).uppercase(),
                    style = MaterialTheme.typography.titleLarge,
                    color = Color.White,
                )
            }
        }
    }
}

@Composable
private fun RadialMenuNode(
    label: String,
    icon: ImageVector,
    accent: Color,
    onClick: () -> Unit,
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.96f),
        shadowElevation = 8.dp,
        modifier = Modifier
            .heightIn(min = 48.dp)
            .border(1.dp, accent.copy(alpha = 0.45f), RoundedCornerShape(24.dp))
            .testTag("radial_action_${label.lowercase()}"),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Icon(icon, contentDescription = label, tint = accent, modifier = Modifier.size(18.dp))
            Text(label, style = MaterialTheme.typography.labelLarge)
        }
    }
}

/** Circle to Search prompt dialog triggered from the Mascot Radial Menu. */
@Composable
fun CircleSearchDialog(
    aiName: String,
    onDismiss: () -> Unit,
    onSubmit: (String) -> Unit,
) {
    var query by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Circle to Search with $aiName") },
        text = {
            Column {
                Text(
                    "Ask anything on your mind, search the web, or ask about what is on your screen.",
                    style = MaterialTheme.typography.bodySmall,
                    color = Muted,
                )
                Spacer(Modifier.height(10.dp))
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    label = { Text("Search or Ask") },
                    placeholder = { Text("e.g., Read screen & summarize") },
                    singleLine = false,
                    maxLines = 3,
                    modifier = Modifier.fillMaxWidth().testTag("circle_search_input"),
                )
            }
        },
        confirmButton = {
            Button(
                enabled = query.isNotBlank(),
                onClick = {
                    val text = query.trim()
                    onDismiss()
                    onSubmit(text)
                },
            ) { Text("Search") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        },
    )
}
