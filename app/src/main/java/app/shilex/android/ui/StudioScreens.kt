package app.shilex.android.ui

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.shilex.android.assistant.AssistantViewModel
import app.shilex.android.assistant.Emotion
import app.shilex.android.assistant.Phase
import app.shilex.android.data.AnimationQuality
import app.shilex.android.data.AppThemePreset
import app.shilex.android.data.ButtonAnimStyle
import app.shilex.android.data.FontColorOption
import app.shilex.android.data.FontStyleOption
import app.shilex.android.data.OrbDesign
import app.shilex.android.data.Settings
import app.shilex.android.data.UiStylePreset

private val QUICK_HEX_SWATCHES = listOf("#FFFFFF", "#00D9FF", "#8B5CF6", "#FF4FD8", "#00FF9C", "#FBBF24")

/**
 * Dedicated Orb Studio featuring live touch-rotatable preview across all 25 unique designs,
 * size/speed/glow/particle density sliders, voice-reactive phase preview, and custom HEX accent.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun OrbStudioPage(
    assistant: AssistantViewModel,
    onDirty: () -> Unit,
) {
    val orbDesign by assistant.orbDesign.collectAsStateWithLifecycle()
    val animationsOn by assistant.animationsEnabled.collectAsStateWithLifecycle()
    val lowEndMode by assistant.lowEndPerformanceMode.collectAsStateWithLifecycle()
    val orbSize by assistant.orbSizeScale.collectAsStateWithLifecycle()
    val orbSpeed by assistant.orbAnimSpeed.collectAsStateWithLifecycle()
    val orbGlow by assistant.orbGlowIntensity.collectAsStateWithLifecycle()
    val orbDensity by assistant.orbParticleDensity.collectAsStateWithLifecycle()
    val orbCustomHex by assistant.orbCustomHex.collectAsStateWithLifecycle()

    var previewPhase by remember { mutableStateOf(Phase.Listening) }
    var hexDraft by remember(orbCustomHex) { mutableStateOf(orbCustomHex) }

    Section("Live Orb Studio Preview (${OrbDesign.entries.size} Unique Designs)") {
        Box(
            modifier = Modifier.fillMaxWidth().height(206.dp),
            contentAlignment = Alignment.Center,
        ) {
            ParticleOrb(
                phase = previewPhase,
                emotion = Emotion.CARING,
                level = when (previewPhase) {
                    Phase.Speaking -> 0.78f
                    Phase.Listening -> 0.45f
                    Phase.Connecting -> 0.55f
                    Phase.Off -> 0.08f
                },
                animationsEnabled = animationsOn,
                orbDesign = orbDesign,
                lowEndSmoothMode = lowEndMode,
                interactiveRotation = true,
                modifier = Modifier.size(196.dp),
            )
        }
        Text(
            "Selected: ${orbDesign.label} · আঙুল দিয়ে ঘুরিয়ে দেখুন",
            style = MaterialTheme.typography.titleMedium,
        )
        Text(
            "ভয়েস ও স্টেট প্রিভিউ পরিবর্তন করে অরবের রিঅ্যাকশন দেখুন:",
            style = MaterialTheme.typography.bodySmall,
            color = Muted,
            modifier = Modifier.padding(top = 2.dp, bottom = 6.dp),
        )
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf(Phase.Off to "Idle", Phase.Listening to "Listening", Phase.Connecting to "Thinking", Phase.Speaking to "Speaking").forEach { (p, label) ->
                FilterChip(
                    selected = previewPhase == p,
                    onClick = { previewPhase = p },
                    label = { Text(label) },
                    modifier = Modifier.testTag("orb_preview_phase_${label.lowercase()}"),
                )
            }
        }
    }

    Section("Orb Design Collection (${OrbDesign.entries.size} Designs)") {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            OrbDesign.entries.forEach { design ->
                val selected = orbDesign == design
                FilterChip(
                    selected = selected,
                    onClick = { assistant.setOrbDesign(design); onDirty() },
                    leadingIcon = {
                        Box(
                            Modifier
                                .size(12.dp)
                                .clip(CircleShape)
                                .background(Color(design.primaryHex))
                                .border(1.dp, Color.Gray.copy(alpha = 0.5f), CircleShape),
                        )
                    },
                    label = { Text(design.label + if (selected) " ✓" else "") },
                    modifier = Modifier.testTag("orb_studio_chip_${design.id}"),
                )
            }
        }
    }

    Section("Orb Tuning & Custom Color") {
        StudioSliderRow("Orb Size", "${(orbSize * 100).toInt()}%", orbSize, 0.72f..1.28f) {
            assistant.setOrbSizeScale(it); onDirty()
        }
        StudioSliderRow("Rotation & Wave Speed", "${String.format("%.1f", orbSpeed)}x", orbSpeed, 0.4f..2.0f) {
            assistant.setOrbAnimSpeed(it); onDirty()
        }
        StudioSliderRow("Glow Intensity", "${(orbGlow * 100).toInt()}%", orbGlow, 0f..1.5f) {
            assistant.setOrbGlowIntensity(it); onDirty()
        }
        StudioSliderRow("Particle Density", "${(orbDensity * 100).toInt()}%", orbDensity, 0.35f..1.5f) {
            assistant.setOrbParticleDensity(it); onDirty()
        }
        HorizontalDivider(Modifier.padding(vertical = 8.dp), color = MaterialTheme.colorScheme.outlineVariant)
        Text("Custom Orb Accent HEX (Optional)", style = MaterialTheme.typography.titleMedium)
        Text(
            "পছন্দের #RRGGBB রঙ দিলে অরব সেই রঙে জ্বলবে। খালি রাখলে প্রিসেটের আসল রঙ ব্যবহার হবে।",
            style = MaterialTheme.typography.bodySmall,
            color = Muted,
            modifier = Modifier.padding(top = 2.dp, bottom = 6.dp),
        )
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            QUICK_HEX_SWATCHES.forEach { hex ->
                val parsed = Settings.parseHexColor(hex)?.let(::Color) ?: Color.White
                Box(
                    Modifier
                        .size(34.dp)
                        .clip(CircleShape)
                        .background(parsed)
                        .border(if (orbCustomHex.equals(hex, ignoreCase = true)) 2.5.dp else 1.dp, Color.White.copy(alpha = 0.75f), CircleShape)
                        .clickable {
                            hexDraft = hex
                            assistant.setOrbCustomHex(hex)
                            onDirty()
                        },
                )
            }
            TextButton(onClick = {
                hexDraft = ""
                assistant.setOrbCustomHex("")
                onDirty()
            }) { Text("Reset Color") }
        }
        Spacer(Modifier.height(6.dp))
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
                value = hexDraft,
                onValueChange = { hexDraft = it.take(7) },
                placeholder = { Text("#00D9FF") },
                singleLine = true,
                modifier = Modifier.weight(1f).testTag("orb_hex_input"),
            )
            AnimatedRabbitButton(
                text = "Apply",
                onClick = { assistant.setOrbCustomHex(hexDraft); onDirty() },
                enabled = hexDraft.isBlank() || Settings.parseHexColor(hexDraft) != null,
                testTag = "orb_hex_apply_button",
            )
        }
    }
}

/**
 * Dedicated Theme (25 presets), UI Style (12 distinct visual systems), Glassmorphism,
 * Animated Buttons, Custom HEX Text Colors, and Preset Export/Import Studio.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ThemeAndUiStudioPage(
    assistant: AssistantViewModel,
    onDirty: () -> Unit,
) {
    val context = LocalContext.current
    val preset by assistant.appThemePreset.collectAsStateWithLifecycle()
    val uiStyle by assistant.uiStylePreset.collectAsStateWithLifecycle()
    val buttonAnim by assistant.buttonAnimStyle.collectAsStateWithLifecycle()
    val fontStyle by assistant.fontStyleOption.collectAsStateWithLifecycle()
    val fontColor by assistant.fontColorOption.collectAsStateWithLifecycle()
    val customFontHex by assistant.customFontHex.collectAsStateWithLifecycle()
    val fontScale by assistant.fontScaleFactor.collectAsStateWithLifecycle()
    val glassOn by assistant.glassEnabled.collectAsStateWithLifecycle()
    val glassStrength by assistant.glassStrength.collectAsStateWithLifecycle()
    val animQuality by assistant.animationQuality.collectAsStateWithLifecycle()
    val reducedMotion by assistant.reducedMotion.collectAsStateWithLifecycle()
    val harmonyOn by assistant.colorHarmonyEnabled.collectAsStateWithLifecycle()
    val harmonyModeId by assistant.colorHarmonyModeId.collectAsStateWithLifecycle()
    val harmonyBaseHex by assistant.colorHarmonyBaseHex.collectAsStateWithLifecycle()
    val perfProfile by assistant.devicePerformanceProfile.collectAsStateWithLifecycle()

    var hexDraft by remember(customFontHex) { mutableStateOf(customFontHex) }
    var harmonyHexDraft by remember(harmonyBaseHex) { mutableStateOf(harmonyBaseHex) }
    var demoBtnState by remember { mutableStateOf(RabbitButtonState.Normal) }
    var presetStatus by remember { mutableStateOf<String?>(null) }

    val exportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri: Uri? ->
        if (uri != null) {
            runCatching {
                context.contentResolver.openOutputStream(uri)?.use { it.write(assistant.exportCustomizationPresetJson().toByteArray(Charsets.UTF_8)) }
            }.onSuccess { presetStatus = "Customization preset exported ✓" }
                .onFailure { presetStatus = "Could not export preset." }
        }
    }
    val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri != null) {
            val raw = runCatching { context.contentResolver.openInputStream(uri)?.bufferedReader()?.readText() }.getOrNull()
            presetStatus = if (raw != null && assistant.importCustomizationPresetJson(raw)) {
                onDirty()
                "Customization preset imported ✓"
            } else {
                "Invalid preset file."
            }
        }
    }

    Section("Live Coordinated Preview") {
        Text("RABBIT AI — বাংলা ও English Preview", style = MaterialTheme.typography.titleMedium)
        Text(
            "থিম: ${preset.label} · স্টাইল: ${uiStyle.label} · গ্লাস: ${(glassStrength * 100).toInt()}%",
            style = MaterialTheme.typography.bodySmall,
            color = Muted,
            modifier = Modifier.padding(top = 2.dp, bottom = 10.dp),
        )
        AnimatedRabbitButton(
            text = when (demoBtnState) {
                RabbitButtonState.Success -> "Saved & Animated"
                RabbitButtonState.Normal -> "Test Button Animation"
                else -> "Preview"
            },
            buttonState = demoBtnState,
            onClick = {
                demoBtnState = if (demoBtnState == RabbitButtonState.Normal) RabbitButtonState.Success else RabbitButtonState.Normal
            },
            modifier = Modifier.fillMaxWidth(),
            testTag = "studio_demo_animated_button",
        )
    }

    Section("${AppThemePreset.entries.size} Coordinated Premium Themes") {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            AppThemePreset.entries.forEach { item ->
                val selected = preset == item
                Row(
                    modifier = Modifier
                        .widthIn(min = 148.dp)
                        .heightIn(min = 48.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(Brush.linearGradient(listOf(Color(item.bgTopHex), Color(item.bgBottomHex))))
                        .border(
                            width = if (selected) 2.dp else 1.dp,
                            color = if (selected) Color(item.primaryHex) else Color.Gray.copy(alpha = 0.45f),
                            shape = RoundedCornerShape(14.dp),
                        )
                        .clickable { assistant.setAppThemePreset(item); onDirty() }
                        .padding(horizontal = 10.dp, vertical = 8.dp)
                        .testTag("studio_theme_${item.id}"),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Box(
                        Modifier
                            .size(16.dp)
                            .clip(CircleShape)
                            .background(Color(item.primaryHex))
                            .border(1.dp, Color.Gray.copy(alpha = 0.5f), CircleShape),
                    )
                    Text(
                        item.label + if (selected) " ✓" else "",
                        style = MaterialTheme.typography.labelMedium,
                        color = if (item.isDark) Color.White else Color(0xFF0F172A),
                    )
                }
            }
        }
    }

    Section("Automatic Color Harmony Generator (12 Modes)") {
        val activeHarmonyMode = ColorHarmonyMode.fromId(harmonyModeId)
        val previewBase = Settings.parseHexColor(harmonyBaseHex) ?: preset.primaryHex
        val generated = ColorHarmonyEngine.generate(previewBase, activeHarmonyMode, preset.isDark)
        SwitchRow(
            "Enable Auto Color Harmony",
            "একটি মূল রঙ নির্বাচন করলে পুরো অ্যাপের ব্যাকগ্রাউন্ড, কার্ড, অ্যাক্সেন্ট ও টেক্সট কনট্রাস্ট স্বয়ংক্রিয়ভাবে মানানসইভাবে তৈরি হবে।",
            harmonyOn,
            testTag = "color_harmony_switch",
        ) { assistant.setColorHarmonyEnabled(it); onDirty() }
        Spacer(Modifier.height(6.dp))
        Row(
            Modifier.fillMaxWidth().padding(bottom = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            listOf(generated.bgTopHex, generated.cardHex, generated.primaryHex, generated.secondaryHex, generated.onTextHex).forEach { hex ->
                Box(
                    Modifier
                        .weight(1f)
                        .height(32.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(Color(hex))
                        .border(1.dp, Color.Gray.copy(alpha = 0.45f), RoundedCornerShape(8.dp)),
                )
            }
        }
        Text(activeHarmonyMode.bnGuide, style = MaterialTheme.typography.bodySmall, color = Muted, modifier = Modifier.padding(bottom = 6.dp))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            ColorHarmonyMode.entries.forEach { mode ->
                val selected = activeHarmonyMode == mode
                FilterChip(
                    selected = selected,
                    onClick = {
                        assistant.setColorHarmonyModeId(mode.id)
                        assistant.setColorHarmonyEnabled(true)
                        onDirty()
                    },
                    label = { Text(mode.label + if (selected) " ✓" else "") },
                    modifier = Modifier.testTag("harmony_mode_${mode.id}"),
                )
            }
        }
        Spacer(Modifier.height(6.dp))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            QUICK_HEX_SWATCHES.forEach { hex ->
                val parsed = Settings.parseHexColor(hex)?.let(::Color) ?: Color.White
                Box(
                    Modifier
                        .size(34.dp)
                        .clip(CircleShape)
                        .background(parsed)
                        .border(if (harmonyBaseHex.equals(hex, ignoreCase = true)) 2.5.dp else 1.dp, Color.Gray.copy(alpha = 0.7f), CircleShape)
                        .clickable {
                            harmonyHexDraft = hex
                            assistant.setColorHarmonyBaseHex(hex)
                            assistant.setColorHarmonyEnabled(true)
                            onDirty()
                        },
                )
            }
        }
        Spacer(Modifier.height(6.dp))
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
                value = harmonyHexDraft,
                onValueChange = { harmonyHexDraft = it.take(7) },
                placeholder = { Text("#8B5CF6") },
                singleLine = true,
                modifier = Modifier.weight(1f).testTag("harmony_hex_input"),
            )
            AnimatedRabbitButton(
                text = "Generate",
                onClick = {
                    assistant.setColorHarmonyBaseHex(harmonyHexDraft)
                    assistant.setColorHarmonyEnabled(true)
                    onDirty()
                },
                enabled = Settings.parseHexColor(harmonyHexDraft) != null,
                testTag = "harmony_hex_apply_button",
            )
        }
    }

    Section("Device Performance Profile") {
        DevicePerformanceSelector(
            selected = perfProfile,
            report = assistant.hardwareReport,
            onSelect = { assistant.setDevicePerformanceProfile(it); onDirty() },
        )
    }

    Section("${UiStylePreset.entries.size} Distinct UI Styles (Surface, Border & Radius)") {
        Text(
            "প্রতিটি স্টাইল কার্ডের কোণা, বর্ডার, গ্লাস স্বচ্ছতা, শ্যাডো ও বাটনের গঠন আসলভাবে পরিবর্তন করে।",
            style = MaterialTheme.typography.bodySmall,
            color = Muted,
            modifier = Modifier.padding(bottom = 8.dp),
        )
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            UiStylePreset.entries.forEach { style ->
                val selected = uiStyle == style
                FilterChip(
                    selected = selected,
                    onClick = { assistant.setUiStylePreset(style); onDirty() },
                    label = { Text(style.label + if (selected) " ✓" else "") },
                    modifier = Modifier.testTag("ui_style_${style.id}"),
                )
            }
        }
    }

    Section("Glass UI & Button Animation Studio") {
        SwitchRow(
            "Glassmorphism Translucent Surfaces",
            "কার্ড ও প্যানেলগুলোতে আধুনিক স্বচ্ছ কাঁচের লুক চালু/বন্ধ করুন।",
            glassOn,
            testTag = "studio_glass_switch",
        ) { assistant.setGlassmorphismEnabled(it); onDirty() }
        StudioSliderRow("Glass Transparency Strength", "${(glassStrength * 100).toInt()}%", glassStrength, 0f..1f) {
            assistant.setGlassStrength(it); onDirty()
        }
        HorizontalDivider(Modifier.padding(vertical = 6.dp), color = MaterialTheme.colorScheme.outlineVariant)
        Text("Button Animation Style (${buttonAnim.label})", style = MaterialTheme.typography.titleMedium)
        Text(buttonAnim.bnGuide, style = MaterialTheme.typography.bodySmall, color = Muted, modifier = Modifier.padding(top = 2.dp, bottom = 6.dp))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            ButtonAnimStyle.entries.forEach { style ->
                val selected = buttonAnim == style
                FilterChip(
                    selected = selected,
                    onClick = { assistant.setButtonAnimStyle(style); onDirty() },
                    label = { Text(style.label + if (selected) " ✓" else "") },
                    modifier = Modifier.testTag("btn_anim_${style.id}"),
                )
            }
        }
        HorizontalDivider(Modifier.padding(vertical = 6.dp), color = MaterialTheme.colorScheme.outlineVariant)
        Text("Performance & Motion Quality (${animQuality.label})", style = MaterialTheme.typography.titleMedium)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            AnimationQuality.entries.forEach { q ->
                val selected = animQuality == q
                FilterChip(
                    selected = selected,
                    onClick = { assistant.setAnimationQuality(q); onDirty() },
                    label = { Text(q.label + if (selected) " ✓" else "") },
                    modifier = Modifier.testTag("studio_anim_q_${q.id}"),
                )
            }
        }
        SwitchRow(
            "Reduced Motion",
            "ব্যাটারি সাশ্রয় ও শান্ত অভিজ্ঞতার জন্য ঘূর্ণন ও পালস অ্যানিমেশন কমিয়ে রাখুন।",
            reducedMotion,
            testTag = "reduced_motion_switch",
        ) { assistant.setReducedMotion(it); onDirty() }
    }

    Section("Text Color HEX Studio & Typography") {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            FontStyleOption.entries.forEach { opt ->
                val selected = fontStyle == opt
                FilterChip(
                    selected = selected,
                    onClick = { assistant.setFontStyleOption(opt); onDirty() },
                    label = { Text(opt.label + if (selected) " ✓" else "") },
                )
            }
        }
        StudioSliderRow("Text Size Scale", "${(fontScale * 100).toInt()}%", fontScale, 0.88f..1.20f) {
            assistant.setFontScaleFactor(it); onDirty()
        }
        HorizontalDivider(Modifier.padding(vertical = 6.dp), color = MaterialTheme.colorScheme.outlineVariant)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            FontColorOption.entries.forEach { opt ->
                FilterChip(
                    selected = customFontHex.isEmpty() && fontColor == opt,
                    onClick = {
                        hexDraft = ""
                        assistant.setCustomFontHex("")
                        assistant.setFontColorOption(opt)
                        onDirty()
                    },
                    label = { Text(opt.label) },
                )
            }
        }
        Spacer(Modifier.height(6.dp))
        Text("Custom Text HEX Color (#RRGGBB)", style = MaterialTheme.typography.titleMedium)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            QUICK_HEX_SWATCHES.forEach { hex ->
                val parsed = Settings.parseHexColor(hex)?.let(::Color) ?: Color.White
                Box(
                    Modifier
                        .size(34.dp)
                        .clip(CircleShape)
                        .background(parsed)
                        .border(if (customFontHex.equals(hex, ignoreCase = true)) 2.5.dp else 1.dp, Color.Gray.copy(alpha = 0.7f), CircleShape)
                        .clickable {
                            hexDraft = hex
                            assistant.setCustomFontHex(hex)
                            onDirty()
                        },
                )
            }
        }
        Spacer(Modifier.height(6.dp))
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
                value = hexDraft,
                onValueChange = { hexDraft = it.take(7) },
                placeholder = { Text("#00D9FF") },
                singleLine = true,
                modifier = Modifier.weight(1f).testTag("font_hex_input"),
            )
            AnimatedRabbitButton(
                text = "Apply",
                onClick = { assistant.setCustomFontHex(hexDraft); onDirty() },
                enabled = hexDraft.isBlank() || Settings.parseHexColor(hexDraft) != null,
                testTag = "font_hex_apply_button",
            )
        }
    }

    Section("Preset Manager (Export / Import / Reset)") {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(
                onClick = { exportLauncher.launch("rabbit_ai_studio_preset.json") },
                modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("export_studio_preset_button"),
            ) { Text("Export Preset") }
            OutlinedButton(
                onClick = { importLauncher.launch(arrayOf("application/json", "*/*")) },
                modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("import_studio_preset_button"),
            ) { Text("Import Preset") }
        }
        Spacer(Modifier.height(6.dp))
        TextButton(
            onClick = {
                assistant.resetStudioToDefault()
                hexDraft = ""
                presetStatus = "Studio reset to classic default ✓"
                onDirty()
            },
            modifier = Modifier.testTag("reset_studio_button"),
        ) { Text("Reset Studio to Default", color = MaterialTheme.colorScheme.error) }
        presetStatus?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = Accent) }
    }
}

@Composable
private fun StudioSliderRow(
    label: String,
    valueText: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    onChange: (Float) -> Unit,
) {
    Column(Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(label, style = MaterialTheme.typography.labelLarge)
            Text(valueText, style = MaterialTheme.typography.labelLarge, color = Accent)
        }
        Slider(value = value, onValueChange = onChange, valueRange = range)
    }
}
