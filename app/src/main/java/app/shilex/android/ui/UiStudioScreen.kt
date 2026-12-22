package app.shilex.android.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.shilex.android.assistant.AssistantViewModel
import app.shilex.android.data.HomeArchetype
import app.shilex.android.data.UiLayoutStyle
import app.shilex.android.data.UiStylePreset

/**
 * Dedicated UI Studio (Phase 12 & 17), separate from Orb Studio and Theme Studio.
 * Displays real miniature layout wireframe previews for all 20 distinct UI layout models,
 * supports preview-before-apply, return-to-previous, and live surface/border style controls.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun UiStudioPage(
    assistant: AssistantViewModel,
    onDirty: () -> Unit,
) {
    val activeLayout by assistant.uiLayoutStyle.collectAsStateWithLifecycle()
    val uiStyle by assistant.uiStylePreset.collectAsStateWithLifecycle()
    val glass = RinGlass

    var previewLayout by remember(activeLayout) { mutableStateOf(activeLayout) }
    var previousLayout by remember { mutableStateOf<UiLayoutStyle?>(null) }

    Section("Active UI Layout Preview (${UiLayoutStyle.entries.size} Models)") {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            UiLayoutMiniPreview(
                layout = previewLayout,
                accent = glass.accent,
                secondary = glass.secondaryAccent,
                bgColor = glass.backdropBottom,
                cardColor = glass.glassFillElevated,
                borderColor = glass.glassBorder,
                modifier = Modifier.width(102.dp).height(176.dp),
            )
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Pill(
                    text = previewLayout.archetype.name.replace('_', ' '),
                    color = glass.accent,
                    dot = false,
                )
                Text(previewLayout.label, style = MaterialTheme.typography.titleLarge)
                Text(previewLayout.detail, style = MaterialTheme.typography.bodySmall, color = Muted)
                Text(
                    "Orb: ${previewLayout.orbSizeDp}dp · " +
                        (if (previewLayout.showWeather) "Weather ✓ · " else "") +
                        (if (previewLayout.showStarters) "Starters ✓ · " else "") +
                        (if (previewLayout.showDashboardMetrics) "Metrics ✓" else "Clean Focus"),
                    style = MaterialTheme.typography.labelMedium,
                    color = glass.accent,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = {
                            if (activeLayout != previewLayout) {
                                previousLayout = activeLayout
                                assistant.setUiLayoutStyle(previewLayout)
                                onDirty()
                            }
                        },
                        enabled = activeLayout != previewLayout,
                        modifier = Modifier.heightIn(min = 48.dp).testTag("ui_studio_apply_button"),
                    ) {
                        Text(if (activeLayout == previewLayout) "Applied ✓" else "Apply Layout")
                    }
                }
                if (previousLayout != null && previousLayout != activeLayout) {
                    TextButton(
                        onClick = {
                            val prev = previousLayout ?: return@TextButton
                            previousLayout = activeLayout
                            previewLayout = prev
                            assistant.setUiLayoutStyle(prev)
                            onDirty()
                        },
                        modifier = Modifier.testTag("ui_studio_revert_button"),
                    ) { Text("Revert to ${previousLayout!!.label}") }
                }
            }
        }
    }

    Section("${UiLayoutStyle.entries.size} Distinct UI Layout Models (Tap to Preview)") {
        Text(
            "প্রতিটি কার্ডে লেআউটের আসল কাঠামো (অরবের অবস্থান, হেডার, মেট্রিক্স ও কার্ড বিন্যাস) দেখানো হয়েছে। পছন্দের কার্ডে ট্যাপ করে প্রিভিউ ও Apply করুন।",
            style = MaterialTheme.typography.bodySmall,
            color = Muted,
            modifier = Modifier.padding(bottom = 8.dp),
        )
        val rows = UiLayoutStyle.entries.chunked(2)
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            rows.forEach { pair ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    pair.forEach { item ->
                        val isPreviewing = previewLayout == item
                        val isApplied = activeLayout == item
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(16.dp))
                                .background(
                                    if (isPreviewing) glass.accent.copy(alpha = 0.14f) else glass.glassFill,
                                )
                                .border(
                                    width = if (isApplied) 2.dp else if (isPreviewing) 1.5.dp else 1.dp,
                                    color = when {
                                        isApplied -> glass.accent
                                        isPreviewing -> glass.secondaryAccent
                                        else -> glass.glassBorder
                                    },
                                    shape = RoundedCornerShape(16.dp),
                                )
                                .clickable { previewLayout = item }
                                .padding(10.dp)
                                .testTag("ui_model_card_${item.id}"),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            UiLayoutMiniPreview(
                                layout = item,
                                accent = glass.accent,
                                secondary = glass.secondaryAccent,
                                bgColor = glass.backdropBottom,
                                cardColor = glass.glassFillElevated,
                                borderColor = glass.glassBorder,
                                modifier = Modifier.width(68.dp).height(106.dp),
                            )
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = item.label + if (isApplied) " ✓" else "",
                                style = MaterialTheme.typography.labelLarge,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = item.archetype.name.replace('_', ' ').lowercase().replaceFirstChar { it.uppercase() },
                                style = MaterialTheme.typography.bodySmall,
                                color = Muted,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                    if (pair.size == 1) Spacer(Modifier.weight(1f))
                }
            }
        }
    }

    Section("Surface & Border Style (${UiStylePreset.entries.size} Styles)") {
        Text(
            "কার্ডের কোণা, বর্ডার থিকনেস, গ্লাস স্বচ্ছতা ও এলিভেশন পরিবর্তন করে।",
            style = MaterialTheme.typography.bodySmall,
            color = Muted,
            modifier = Modifier.padding(bottom = 6.dp),
        )
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            UiStylePreset.entries.forEach { style ->
                val selected = uiStyle == style
                FilterChip(
                    selected = selected,
                    onClick = { assistant.setUiStylePreset(style); onDirty() },
                    label = { Text(style.label + if (selected) " ✓" else "") },
                    modifier = Modifier.testTag("ui_studio_style_${style.id}"),
                )
            }
        }
        Spacer(Modifier.height(6.dp))
        OutlinedButton(
            onClick = {
                previousLayout = activeLayout
                previewLayout = UiLayoutStyle.COSMIC_STUDIO
                assistant.setUiLayoutStyle(UiLayoutStyle.COSMIC_STUDIO)
                assistant.setUiStylePreset(UiStylePreset.PREMIUM_GLASS)
                onDirty()
            },
            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("ui_studio_reset_button"),
        ) { Text("Reset UI Layout to Default") }
    }
}

/** Draws a real structural miniature wireframe representing the chosen [UiLayoutStyle]. */
@Composable
fun UiLayoutMiniPreview(
    layout: UiLayoutStyle,
    accent: Color,
    secondary: Color,
    bgColor: Color,
    cardColor: Color,
    borderColor: Color,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier
            .clip(RoundedCornerShape(14.dp))
            .background(bgColor)
            .border(1.dp, borderColor, RoundedCornerShape(14.dp)),
    ) {
        Canvas(Modifier.matchParentSize().padding(6.dp)) {
            val w = size.width
            val h = size.height
            val pad = 4f
            var y = 4f

            // Header bar
            val headerH = if (layout.compactHeader) h * 0.06f else h * 0.09f
            if (layout.roundedHeaderPill) {
                drawRoundRect(
                    color = cardColor,
                    topLeft = Offset(w * 0.14f, y),
                    size = Size(w * 0.72f, headerH),
                    cornerRadius = CornerRadius(headerH, headerH),
                )
            } else {
                drawRoundRect(
                    color = cardColor.copy(alpha = 0.75f),
                    topLeft = Offset(pad, y),
                    size = Size(w - pad * 2, headerH),
                    cornerRadius = CornerRadius(6f, 6f),
                )
            }
            y += headerH + 6f

            // Optional top telemetry dashboard strip
            if (layout.showDashboardMetrics) {
                val mw = (w - pad * 4) / 3f
                val mh = h * 0.10f
                repeat(3) { i ->
                    drawRoundRect(
                        color = if (i == 0) accent.copy(alpha = 0.45f) else cardColor,
                        topLeft = Offset(pad + i * (mw + pad), y),
                        size = Size(mw, mh),
                        cornerRadius = CornerRadius(6f, 6f),
                    )
                }
                y += mh + 6f
            }

            // Orb centerpiece scaled relative to real orbSizeDp
            val orbFraction = ((layout.orbSizeDp - 120f) / 220f).coerceIn(0.22f, 0.56f)
            val orbRadius = (minOf(w, h) * orbFraction * 0.52f).coerceIn(10f, w * 0.34f)
            val orbCenterY = when {
                layout.orbTopAligned -> y + orbRadius + 4f
                layout.archetype == HomeArchetype.MINIMAL_FOCUS -> h * 0.46f
                else -> y + orbRadius + 8f
            }
            drawCircle(
                color = secondary.copy(alpha = 0.25f),
                radius = orbRadius * 1.25f,
                center = Offset(w / 2f, orbCenterY),
            )
            drawCircle(
                color = accent,
                radius = orbRadius,
                center = Offset(w / 2f, orbCenterY),
            )
            y = orbCenterY + orbRadius + 10f

            // Status pill
            val pillH = h * 0.055f
            if (y + pillH < h * 0.86f) {
                drawRoundRect(
                    color = accent.copy(alpha = 0.55f),
                    topLeft = Offset(w * 0.20f, y),
                    size = Size(w * 0.60f, pillH),
                    cornerRadius = CornerRadius(pillH, pillH),
                )
                y += pillH + 7f
            }

            // Weather card
            if (layout.showWeather && y + h * 0.12f < h * 0.88f) {
                val wh = h * 0.11f
                drawRoundRect(
                    color = cardColor,
                    topLeft = Offset(pad, y),
                    size = Size(w - pad * 2, wh),
                    cornerRadius = CornerRadius(8f, 8f),
                )
                y += wh + 6f
            }

            // Quick starters / action tiles
            if (layout.showStarters && y + h * 0.10f < h * 0.89f) {
                repeat(2) {
                    if (y + h * 0.065f < h * 0.89f) {
                        drawRoundRect(
                            color = cardColor.copy(alpha = 0.9f),
                            topLeft = Offset(pad, y),
                            size = Size(w - pad * 2, h * 0.06f),
                            cornerRadius = CornerRadius(6f, 6f),
                        )
                        y += h * 0.075f
                    }
                }
            } else if (layout.archetype == HomeArchetype.COSMIC_ORB && y + h * 0.10f < h * 0.89f) {
                val tw = (w - pad * 4) / 3f
                repeat(3) { i ->
                    drawRoundRect(
                        color = cardColor,
                        topLeft = Offset(pad + i * (tw + pad), y),
                        size = Size(tw, h * 0.095f),
                        cornerRadius = CornerRadius(6f, 6f),
                    )
                }
            }

            // Bottom nav bar indicator
            if (!layout.hideBottomBarOnHome) {
                val navH = h * 0.085f
                drawRoundRect(
                    color = cardColor.copy(alpha = 0.95f),
                    topLeft = Offset(pad, h - navH),
                    size = Size(w - pad * 2, navH),
                    cornerRadius = CornerRadius(8f, 8f),
                )
                drawCircle(
                    color = accent,
                    radius = navH * 0.42f,
                    center = Offset(w / 2f, h - navH * 0.65f),
                )
            }
        }
    }
}
