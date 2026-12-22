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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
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
import app.shilex.android.audio.BiometricSensitivity
import app.shilex.android.data.AnimationQuality
import app.shilex.android.data.AppThemePreset
import app.shilex.android.data.FontColorOption
import app.shilex.android.data.FontStyleOption
import app.shilex.android.data.OrbDesign
import app.shilex.android.data.UiLayoutStyle
import kotlinx.coroutines.launch

/**
 * UI Layout Designs, 14 App Theme Presets (including Monochrome Black/White),
 * 23 Touch-Rotatable 3D ORB Designs (including 700-Dot Fibonacci Sphere),
 * Casual & System Fonts + Selectable High-Contrast Font Colors, Low-End Smooth Mode,
 * and Physics 3D Bouncing Mascot settings.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AppearancePage(
    assistant: AssistantViewModel,
    onDirty: () -> Unit,
) {
    val preset by assistant.appThemePreset.collectAsStateWithLifecycle()
    val uiLayout by assistant.uiLayoutStyle.collectAsStateWithLifecycle()
    val fontStyle by assistant.fontStyleOption.collectAsStateWithLifecycle()
    val fontColor by assistant.fontColorOption.collectAsStateWithLifecycle()
    val orbDesign by assistant.orbDesign.collectAsStateWithLifecycle()
    val animationsOn by assistant.animationsEnabled.collectAsStateWithLifecycle()
    val animationQuality by assistant.animationQuality.collectAsStateWithLifecycle()
    val waveformOn by assistant.waveformEnabled.collectAsStateWithLifecycle()
    val glassOn by assistant.glassEnabled.collectAsStateWithLifecycle()
    val lowEndMode by assistant.lowEndPerformanceMode.collectAsStateWithLifecycle()
    val floatingMascot by assistant.floatingMascotEnabled.collectAsStateWithLifecycle()

    Section("Home UI Layout Designs (3 Layouts)") {
        Text(
            "অ্যাপের হোম স্ক্রিন ডিজাইন পরিবর্তন করুন — Cosmic Studio (সম্পূর্ণ ড্যাশবোর্ড), Minimal Focus (শুধুমাত্র ৩ডি বল), বা Companion Dock।",
            style = MaterialTheme.typography.bodySmall,
            color = Muted,
            modifier = Modifier.padding(bottom = 6.dp),
        )
        UiLayoutStyle.entries.forEach { layout ->
            val selected = uiLayout == layout
            Row(
                Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .clickable {
                        assistant.setUiLayoutStyle(layout)
                        onDirty()
                    }
                    .padding(vertical = 6.dp)
                    .testTag("ui_layout_${layout.id}"),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                RadioButton(
                    selected = selected,
                    onClick = { assistant.setUiLayoutStyle(layout); onDirty() },
                )
                Column(Modifier.weight(1f).padding(start = 6.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(layout.label, style = MaterialTheme.typography.titleMedium)
                        if (selected) SelectedBadge()
                    }
                    Text(layout.detail, style = MaterialTheme.typography.bodySmall, color = Muted)
                }
            }
        }
    }

    Section("Touch-Rotatable 3D ORB (${OrbDesign.entries.size} Designs)") {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(166.dp),
            contentAlignment = Alignment.Center,
        ) {
            ParticleOrb(
                phase = Phase.Listening,
                emotion = Emotion.CARING,
                level = 0.42f,
                animationsEnabled = animationsOn,
                orbDesign = orbDesign,
                lowEndSmoothMode = lowEndMode,
                interactiveRotation = true,
                modifier = Modifier.size(156.dp),
            )
        }
        Text(
            "Drag orb preview above with your finger · Selected: ${orbDesign.label}",
            style = MaterialTheme.typography.titleMedium,
        )
        Text(
            "উপরের ৩ডি বলটি আঙুল দিয়ে ঘুরিয়ে দেখতে পারবেন। ৭০০ ডটের Monochrome Sphere সহ মোট ${OrbDesign.entries.size}টি ডিজাইন থেকে পছন্দেরটি বেছে নিন।",
            style = MaterialTheme.typography.bodySmall,
            color = Muted,
            modifier = Modifier.padding(top = 2.dp, bottom = 8.dp),
        )
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            OrbDesign.entries.forEach { design ->
                val selected = orbDesign == design
                FilterChip(
                    selected = selected,
                    onClick = {
                        assistant.setOrbDesign(design)
                        onDirty()
                    },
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
                    modifier = Modifier.testTag("orb_chip_${design.id}"),
                )
            }
        }
    }

    Section("${AppThemePreset.entries.size} Full App Theme & Color Presets") {
        Text(
            "Selected Theme: ${preset.label}",
            style = MaterialTheme.typography.titleMedium,
        )
        Text(
            "পুরো অ্যাপের ব্যাকগ্রাউন্ড, বাটন ও কার্ডের রঙ পরিবর্তন করুন (পিওর Monochrome Black/White সহ ${AppThemePreset.entries.size}টি থিম)।",
            style = MaterialTheme.typography.bodySmall,
            color = Muted,
            modifier = Modifier.padding(top = 2.dp, bottom = 10.dp),
        )
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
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
                        .clickable {
                            assistant.setAppThemePreset(item)
                            onDirty()
                        }
                        .padding(horizontal = 10.dp, vertical = 8.dp)
                        .testTag("theme_preset_${item.id}"),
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
                        text = item.label + if (selected) " ✓" else "",
                        style = MaterialTheme.typography.labelMedium,
                        color = if (item.isDark) Color.White else Color(0xFF0F172A),
                    )
                }
            }
        }
    }

    Section("Typography Font Style & Contrast Font Colors") {
        Text("Font Family (${fontStyle.label})", style = MaterialTheme.typography.titleMedium)
        Text(
            "সহজ, সুন্দর ও পরিষ্কার পাঠযোগ্য ফন্ট নির্বাচন করুন (Casual Rounded, Modern Sans, System বা Monospace)।",
            style = MaterialTheme.typography.bodySmall,
            color = Muted,
            modifier = Modifier.padding(top = 2.dp, bottom = 6.dp),
        )
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            FontStyleOption.entries.forEach { option ->
                val selected = fontStyle == option
                FilterChip(
                    selected = selected,
                    onClick = { assistant.setFontStyleOption(option); onDirty() },
                    label = { Text(option.label + if (selected) " ✓" else "") },
                    modifier = Modifier.testTag("font_style_${option.id}"),
                )
            }
        }
        HorizontalDivider(Modifier.padding(vertical = 10.dp), color = MaterialTheme.colorScheme.outlineVariant)
        Text("Text / Font Color (${fontColor.label})", style = MaterialTheme.typography.titleMedium)
        Text(
            "ব্যাকগ্রাউন্ডের সাথে মানানসই এবং চোখে আরামদায়ক ফন্টের রঙ বেছে নিন (অটো কনট্রাস্ট প্রোটেকশনসহ)।",
            style = MaterialTheme.typography.bodySmall,
            color = Muted,
            modifier = Modifier.padding(top = 2.dp, bottom = 6.dp),
        )
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            FontColorOption.entries.forEach { option ->
                val selected = fontColor == option
                val swatch = if (option == FontColorOption.AUTO_CONTRAST) {
                    MaterialTheme.colorScheme.onBackground
                } else {
                    Color(option.hex)
                }
                FilterChip(
                    selected = selected,
                    onClick = { assistant.setFontColorOption(option); onDirty() },
                    leadingIcon = {
                        Box(
                            Modifier
                                .size(12.dp)
                                .clip(CircleShape)
                                .background(swatch)
                                .border(1.dp, Color.Gray.copy(alpha = 0.6f), CircleShape),
                        )
                    },
                    label = { Text(option.label + if (selected) " ✓" else "") },
                    modifier = Modifier.testTag("font_color_${option.id}"),
                )
            }
        }
    }

    Section("Floating 3D Mascot & Animation Quality") {
        Text("Animation Quality (${animationQuality.label})", style = MaterialTheme.typography.titleMedium)
        Text(
            animationQuality.bnGuide,
            style = MaterialTheme.typography.bodySmall,
            color = Muted,
            modifier = Modifier.padding(top = 2.dp, bottom = 6.dp),
        )
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            AnimationQuality.entries.forEach { q ->
                val selected = animationQuality == q
                FilterChip(
                    selected = selected,
                    onClick = { assistant.setAnimationQuality(q); onDirty() },
                    label = { Text(q.label + if (selected) " ✓" else "") },
                    modifier = Modifier.testTag("anim_quality_${q.id}"),
                )
            }
        }
        HorizontalDivider(Modifier.padding(vertical = 8.dp), color = MaterialTheme.colorScheme.outlineVariant)
        SwitchRow(
            "3D Bouncing Floating Mascot & Radial Menu",
            "চালু করলে স্ক্রিনে একটি ভাসমান ৩ডি বাবল আসবে যা ড্র্যাগ ও বাউন্স করবে; ট্যাপ করলে Circle to Search, Mic ও Settings মেনু খুলবে।",
            floatingMascot,
            testTag = "floating_mascot_switch",
        ) {
            assistant.setFloatingMascotEnabled(it)
            onDirty()
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        SwitchRow(
            "Low-End Smooth Performance Mode",
            "কম ক্ষমতার ফোনে ল্যাগ কমাতে ৩ডি অরব পার্টিকেল ও অ্যানিমেশন লোড অপ্টিমাইজ করে অ্যাপকে অতি দ্রুতগতির রাখে।",
            lowEndMode,
            testTag = "low_end_mode_switch",
        ) {
            assistant.setLowEndPerformanceMode(it)
            onDirty()
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        SwitchRow(
            "3D ORB Sphere Rotation & Pulse",
            "বন্ধ করলে ৩ডি অরব স্বয়ংক্রিয়ভাবে ঘুরবে না; চালু থাকলে কথা ও ইমোশন অনুযায়ী মসৃণভাবে ঘুরবে ও স্পন্দিত হবে।",
            animationsOn,
            testTag = "animations_toggle",
        ) {
            assistant.setAnimationsEnabled(it)
            onDirty()
        }
        SwitchRow(
            "Voice Audio Reactivity",
            "আপনার বা রিনের কথার শব্দের সাথে ৩ডি বলের রিং ও তরঙ্গকে সাড়া দিতে সাহায্য করে।",
            waveformOn,
            testTag = "waveform_toggle",
        ) {
            assistant.setWaveformEnabled(it)
            onDirty()
        }
        SwitchRow(
            "Glassmorphism Translucent Cards",
            "কার্ড ও মেনুগুলোতে আধুনিক স্বচ্ছ কাঁচের মতো গ্লাস এফেক্ট চালু বা বন্ধ করে।",
            glassOn,
            testTag = "glass_toggle",
        ) {
            assistant.setGlassmorphismEnabled(it)
            onDirty()
        }
    }
}

/**
 * Voice Biometrics Enrollment, Productivity Tracking & JSON Backup Export/Import.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun BiometricsAndBackupPage(
    assistant: AssistantViewModel,
    onDirty: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val biometricsEnabled by assistant.voiceBiometricsEnabled.collectAsStateWithLifecycle()
    val bioStatus by assistant.voiceBiometricStatus.collectAsStateWithLifecycle()
    val productivityOn by assistant.productivityTrackingEnabled.collectAsStateWithLifecycle()
    val cloudBackupOn by assistant.cloudBackupEnabled.collectAsStateWithLifecycle()

    var recordingBusy by remember { mutableStateOf(false) }
    var feedback by remember { mutableStateOf<String?>(null) }

    val exportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri: Uri? ->
        if (uri != null) {
            runCatching {
                context.contentResolver.openOutputStream(uri)?.use { out ->
                    out.write(assistant.exportBackupJson().toByteArray(Charsets.UTF_8))
                }
            }.onSuccess {
                feedback = "Backup JSON exported successfully ✓"
            }.onFailure {
                feedback = "Failed to export backup file."
            }
        }
    }
    val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri != null) {
            val content = runCatching {
                context.contentResolver.openInputStream(uri)?.bufferedReader()?.readText()
            }.getOrNull()
            feedback = if (content != null && assistant.importBackupJson(content)) {
                "Backup restored cleanly ✓"
            } else {
                "Could not import backup JSON."
            }
        }
    }

    Section("Owner Voice Biometrics") {
        SwitchRow(
            "Voice Biometric Verification",
            "চালু করলে শুধুমাত্র আপনার নিবন্ধিত কণ্ঠস্বরের সাথে মিললেই সংবেদনশীল কমান্ডগুলো কাজ করবে।",
            biometricsEnabled,
            testTag = "voice_biometrics_switch",
        ) {
            assistant.setVoiceBiometricsEnabled(it)
            onDirty()
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        Row(
            Modifier.fillMaxWidth().padding(top = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Icon(Icons.Filled.Fingerprint, contentDescription = null, tint = Accent)
            Column(Modifier.weight(1f)) {
                Text(
                    if (bioStatus.enrolled) "Voiceprint Enrolled (3/3 ✓)" else "Enrollment Progress: ${bioStatus.sampleCount}/3 Samples",
                    style = MaterialTheme.typography.titleMedium,
                )
                Text(
                    "আপনার কণ্ঠস্বরের ৩টি ছোট নমুনা রেকর্ড করে ভয়েস প্রোফাইল সেভ করুন যাতে অন্য কেউ আপনার কমান্ড চালাতে না পারে।",
                    style = MaterialTheme.typography.bodySmall,
                    color = Muted,
                )
            }
        }
        Spacer(Modifier.height(8.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(
                enabled = !recordingBusy,
                onClick = {
                    recordingBusy = true
                    feedback = "Recording 1.8s sample… Speak \"Hey Rin\""
                    scope.launch {
                        val ok = assistant.enrollVoiceBiometricSample()
                        feedback = if (ok) "Voice sample captured ✓" else "Too quiet or mic unavailable."
                        recordingBusy = false
                    }
                },
                modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("enroll_voice_button"),
            ) {
                Text(if (recordingBusy) "Listening…" else if (bioStatus.sampleCount >= 3) "Re-Sample" else "Record Sample ${bioStatus.sampleCount + 1}/3")
            }
            OutlinedButton(
                enabled = !recordingBusy && bioStatus.enrolled,
                onClick = {
                    recordingBusy = true
                    feedback = "Speak to test voice match…"
                    scope.launch {
                        val res = assistant.testVoiceBiometricMatch()
                        feedback = if (res == null) {
                            "Mic busy or silent."
                        } else if (res.first) {
                            "Owner voice matched ✓ (${(res.second * 100).toInt()}%)"
                        } else {
                            "Voice did not match (${(res.second * 100).toInt()}%)"
                        }
                        recordingBusy = false
                    }
                },
                modifier = Modifier.weight(1f).heightIn(min = 48.dp),
            ) { Text("Test Match") }
        }
        Text(
            "Sensitivity Mode (Strict / Balanced / Relaxed):",
            style = MaterialTheme.typography.titleMedium,
            modifier = Modifier.padding(top = 10.dp),
        )
        Text(
            "কণ্ঠ মেলানোর কঠোরতা নির্ধারণ করুন (Strict সর্বোচ্চ নিরাপত্তা দেয়, Relaxed গলা বসে গেলে বা সর্দিতে সাহায্য করে)।",
            style = MaterialTheme.typography.bodySmall,
            color = Muted,
            modifier = Modifier.padding(bottom = 6.dp),
        )
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            BiometricSensitivity.entries.forEach { sens ->
                FilterChip(
                    selected = bioStatus.sensitivity == sens,
                    onClick = { assistant.setBiometricSensitivity(sens) },
                    label = { Text(sens.label + if (bioStatus.sensitivity == sens) " ✓" else "") },
                )
            }
            if (bioStatus.sampleCount > 0) {
                TextButton(onClick = { assistant.resetBiometricProfile(); feedback = "Voiceprint cleared." }) {
                    Text("Reset Profile", color = MaterialTheme.colorScheme.error)
                }
            }
        }
        feedback?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = Accent, modifier = Modifier.padding(top = 6.dp)) }
    }

    Section("Productivity Tracker & Cloud Sync Backup") {
        SwitchRow(
            "Productivity & Habit Metrics",
            "চালু থাকলে সম্পন্ন হওয়া কাজ ও ইন্টারঅ্যাকশন সংখ্যা Updates ট্যাবে হিসাব রাখা হবে।",
            productivityOn,
            testTag = "productivity_tracking_switch",
        ) {
            assistant.setProductivityTrackingEnabled(it)
            onDirty()
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        SwitchRow(
            "Cloud / File Backup Sync",
            "আপনার স্মৃতি, পার্মানেন্ট নির্দেশ ও শেখানো অ্যাপ অ্যাকশনগুলোর নিরাপদ JSON ব্যাকআপ এবং রিস্টোর সুবিধা চালু করে।",
            cloudBackupOn,
            testTag = "cloud_backup_switch",
        ) {
            assistant.setCloudBackupEnabled(it)
            onDirty()
        }
        Row(Modifier.fillMaxWidth().padding(top = 6.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilledTonalButton(
                onClick = { exportLauncher.launch("rin_ai_backup.json") },
                modifier = Modifier.weight(1f).heightIn(min = 48.dp),
            ) { Text("Export Backup") }
            OutlinedButton(
                onClick = { importLauncher.launch(arrayOf("application/json", "*/*")) },
                modifier = Modifier.weight(1f).heightIn(min = 48.dp),
            ) { Text("Import Backup") }
        }
        Text(
            "Export দিয়ে আপনার সব মেমরি ও রুলস নিরাপদ ফাইলে সেভ রাখুন (এপিআই কীগুলো কখনোই ফাইলে শেয়ার হয় না)।",
            style = MaterialTheme.typography.bodySmall,
            color = Muted,
            modifier = Modifier.padding(top = 4.dp),
        )
    }
}
