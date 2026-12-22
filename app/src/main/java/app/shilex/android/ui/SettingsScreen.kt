package app.shilex.android.ui

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ColorLens
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Psychology
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Security
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.shilex.android.Branding
import com.example.R
import app.shilex.android.assistant.AssistantViewModel
import app.shilex.android.control.ControlService
import app.shilex.android.data.GeminiSlotState

enum class SettingsDest(val title: String, val subtitle: String) {
    Hub("Settings & Intelligence", "Voice, Persona, 5 Gemini Keys, Control, Themes & Security"),
    PersonaAndVoice("Persona, Emotion & Voice", "5 modes, voice gender, speed, pitch & human sensitivity"),
    GeminiKeyVault("Gemini 5-Key Vault & Coding AI", "Auto-switching slots, Coding Agent & Custom API"),
    ControlAndSecurity("Phone Control & Master Permissions", "Accessibility, scroll, install & persistent master authorization"),
    MemoryAndVoice("Infinite Memory, Wake Word & Mic", "Directives, Hey Rin wake engine, silent mode & hands-free voice"),
    Appearance("Layouts, 25 Themes, Fonts & 25 Orbs", "20 UI models, 25 themes, animation quality, casual fonts & 700-dot orb"),
    OrbStudio("URB Ball / Orb Studio (25 Designs)", "Live 3D preview, Black Hole, AI Wave, size, speed, glow & HEX"),
    UiStudio("UI Studio (20 Layout Models)", "Real visual layout previews, Apply & Revert across 20 distinct layouts"),
    ThemeStudio("Theme Studio & Color Harmony", "25 themes, 12 harmony modes, performance profile, glass & HEX"),
    BiometricsAndBackup("Voice Biometrics & Cloud Backup", "Voiceprint security, productivity tracking & JSON restore"),
    DeveloperAbout("Developer Profile", "MAHMUD · Brahmanbaria, Bangladesh · @ffrabbit801"),
}

/**
 * Clean English Settings Hub & Sub-Pages with concise Bengali explanations below every option,
 * unsaved-changes guard ('X' Discard/Revert vs Save as Apply), animated Save as Apply footer,
 * Master Reset (keeping all API keys), and App Restart.
 */
@Composable
fun SettingsScreen(
    assistant: AssistantViewModel,
    initialDest: SettingsDest = SettingsDest.Hub,
    navTrigger: Int = 0,
    onExitToHome: () -> Unit = {},
) {
    val context = LocalContext.current
    val state by assistant.state.collectAsStateWithLifecycle()
    val personality by assistant.personality.collectAsStateWithLifecycle()
    val aiName by assistant.aiNameFlow.collectAsStateWithLifecycle()
    val slots by assistant.geminiSlots.collectAsStateWithLifecycle()
    val bgStatus by assistant.backgroundStatus.collectAsStateWithLifecycle()
    val memories by assistant.memoriesFlow.collectAsStateWithLifecycle()
    val continuousListening by assistant.continuousListeningFlow.collectAsStateWithLifecycle()
    val orbDesign by assistant.orbDesign.collectAsStateWithLifecycle()
    val themePreset by assistant.appThemePreset.collectAsStateWithLifecycle()
    val uiLayout by assistant.uiLayoutStyle.collectAsStateWithLifecycle()
    val fontStyle by assistant.fontStyleOption.collectAsStateWithLifecycle()

    var dest by remember { mutableStateOf(initialDest) }
    LaunchedEffect(initialDest, navTrigger) { dest = initialDest }

    var baseline by remember { mutableStateOf(assistant.snapshotSettings()) }
    var dirtyCount by remember { mutableIntStateOf(0) }
    var showUnsavedDialog by remember { mutableStateOf(false) }
    var showMasterResetDialog by remember { mutableStateOf(false) }
    var savedBannerText by remember { mutableStateOf<String?>(null) }

    var batteryExempt by remember { mutableStateOf(assistant.batteryExempt) }
    var selectedVoiceOption by remember { mutableStateOf(assistant.voiceOption) }
    var voiceSpeed by remember { mutableFloatStateOf(assistant.voiceSpeed) }
    var voicePitch by remember { mutableFloatStateOf(assistant.voicePitch) }
    var selectedTtsName by remember { mutableStateOf(assistant.systemTtsVoiceName) }
    var geminiVoice by remember { mutableStateOf(assistant.geminiVoiceName) }
    var selectedLanguage by remember { mutableStateOf(assistant.replyLanguage) }

    val markDirty = {
        dirtyCount++
        savedBannerText = null
    }

    val applyAndSave = {
        assistant.voiceOption = selectedVoiceOption
        assistant.voiceSpeed = voiceSpeed
        assistant.voicePitch = voicePitch
        assistant.replyLanguage = selectedLanguage
        assistant.applyAndConfirmSettings()
        baseline = assistant.snapshotSettings()
        dirtyCount = 0
        savedBannerText = "✓ Settings Saved & Applied!"
    }

    val requestExitSettings = {
        if (dirtyCount > 0) {
            showUnsavedDialog = true
        } else {
            onExitToHome()
        }
    }

    BackHandler(enabled = dest != SettingsDest.Hub || dirtyCount > 0) {
        if (dest != SettingsDest.Hub) {
            dest = SettingsDest.Hub
        } else {
            requestExitSettings()
        }
    }

    LifecycleResumeEffect(Unit) {
        batteryExempt = assistant.batteryExempt
        assistant.refreshBackgroundStatus()
        assistant.refreshMemories()
        onPauseOrDispose { }
    }

    if (showUnsavedDialog) {
        AlertDialog(
            onDismissRequest = { showUnsavedDialog = false },
            title = { Text("Unsaved Settings Changes") },
            text = {
                Text(
                    "Apply your pending changes or discard them to revert back?\n\n(সেভ না করে বের হলে করা পরিবর্তনগুলো বাতিল হয়ে আগের অবস্থায় ফিরে যাবে।)",
                    style = MaterialTheme.typography.bodySmall,
                )
            },
            confirmButton = {
                Button(onClick = {
                    applyAndSave()
                    showUnsavedDialog = false
                    onExitToHome()
                }) { Text("Save as Apply") }
            },
            dismissButton = {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TextButton(onClick = { showUnsavedDialog = false }) { Text("Cancel") }
                    TextButton(onClick = {
                        assistant.restoreSettings(baseline)
                        selectedVoiceOption = baseline.voiceOption
                        voiceSpeed = baseline.voiceSpeed
                        voicePitch = baseline.voicePitch
                        selectedTtsName = baseline.systemTtsVoiceName
                        geminiVoice = baseline.geminiVoice
                        selectedLanguage = baseline.replyLanguage
                        dirtyCount = 0
                        showUnsavedDialog = false
                        onExitToHome()
                    }) { Text("Discard & Exit", color = MaterialTheme.colorScheme.error) }
                }
            },
        )
    }

    if (showMasterResetDialog) {
        AlertDialog(
            onDismissRequest = { showMasterResetDialog = false },
            title = { Text("Master Reset to Factory Defaults?") },
            text = {
                Text(
                    "Reverts all themes, UI presets, 3D ORB designs, and feature toggles to factory defaults. Your 5 Gemini API keys and provider keys stay 100% preserved.\n\n(সব থিম, অরব এবং টগল রিসেট হবে, তবে আপনার সেভ করা API Key গুলো সম্পূর্ণ নিরাপদ থাকবে।)",
                    style = MaterialTheme.typography.bodySmall,
                )
            },
            confirmButton = {
                Button(
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                    onClick = {
                        assistant.masterResetKeepingApiKeys()
                        baseline = assistant.snapshotSettings()
                        selectedVoiceOption = baseline.voiceOption
                        voiceSpeed = baseline.voiceSpeed
                        voicePitch = baseline.voicePitch
                        selectedTtsName = baseline.systemTtsVoiceName
                        geminiVoice = baseline.geminiVoice
                        selectedLanguage = baseline.replyLanguage
                        dirtyCount = 0
                        showMasterResetDialog = false
                        savedBannerText = "✓ Master Reset Done (API Keys Preserved)"
                    },
                ) { Text("Reset Now") }
            },
            dismissButton = {
                TextButton(onClick = { showMasterResetDialog = false }) { Text("Cancel") }
            },
        )
    }

    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        Column(Modifier.fillMaxSize().widthIn(max = 680.dp)) {
            if (dest == SettingsDest.Hub) {
                Row(
                    Modifier.fillMaxWidth().padding(start = 18.dp, end = 8.dp, top = 12.dp, bottom = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f)) {
                        Text("Settings & Intelligence", style = MaterialTheme.typography.headlineSmall)
                        Text(
                            "প্রতিটি সেটিংসের নিচে বাংলায় ব্যবহারবিধি দেওয়া আছে",
                            style = MaterialTheme.typography.bodySmall,
                            color = Muted,
                        )
                    }
                    IconButton(
                        onClick = requestExitSettings,
                        modifier = Modifier.testTag("settings_close_x_button"),
                    ) {
                        Icon(Icons.Filled.Close, contentDescription = "Close Settings")
                    }
                }
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    IconButton(
                        onClick = { dest = SettingsDest.Hub },
                        modifier = Modifier.testTag("settings_back_button"),
                    ) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back to settings")
                    }
                    Column(Modifier.weight(1f)) {
                        Text(dest.title, style = MaterialTheme.typography.titleLarge)
                        Text(dest.subtitle, style = MaterialTheme.typography.bodySmall, color = Muted)
                    }
                    IconButton(onClick = requestExitSettings) {
                        Icon(Icons.Filled.Close, contentDescription = "Exit Settings")
                    }
                }
            }

            AnimatedContent(
                targetState = dest,
                modifier = Modifier.weight(1f).fillMaxWidth(),
                label = "settings_dest",
            ) { currentDest ->
                Column(
                    Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 18.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    when (currentDest) {
                        SettingsDest.Hub -> SettingsHubContent(
                            aiName = aiName,
                            personalityLabel = personality.label,
                            voiceLabel = "$geminiVoice · ${selectedVoiceOption.label.substringBefore(" (")}",
                            activeKeyCount = slots.count { it.hasKey },
                            activeSlotNumber = (slots.firstOrNull { it.state == GeminiSlotState.ACTIVE }?.index ?: 0) + 1,
                            accessibilityOn = ControlService.instance != null || bgStatus.accessibilityConnected,
                            memoryCount = memories.size,
                            continuousOn = continuousListening,
                            appearanceSummary = "${uiLayout.label} · ${themePreset.label} · ${fontStyle.label.substringBefore(" ")} · ${orbDesign.label}",
                            onTestVoice = { assistant.testVoice() },
                            onNavigate = { dest = it },
                            onMasterReset = { showMasterResetDialog = true },
                            onRestartApp = { assistant.restartApp() },
                        )
                        SettingsDest.PersonaAndVoice -> PersonaAndVoicePage(
                            assistant = assistant,
                            state = state,
                            selectedVoiceOption = selectedVoiceOption,
                            onVoiceOptionChange = { selectedVoiceOption = it; assistant.voiceOption = it; geminiVoice = assistant.geminiVoiceName },
                            voiceSpeed = voiceSpeed,
                            onVoiceSpeedChange = { voiceSpeed = it; assistant.voiceSpeed = it },
                            voicePitch = voicePitch,
                            onVoicePitchChange = { voicePitch = it; assistant.voicePitch = it },
                            selectedTtsName = selectedTtsName,
                            onTtsNameChange = { selectedTtsName = it; assistant.systemTtsVoiceName = it },
                            geminiVoice = geminiVoice,
                            onGeminiVoiceChange = { geminiVoice = it; assistant.geminiVoiceName = it },
                            onDirty = markDirty,
                        )
                        SettingsDest.GeminiKeyVault -> GeminiKeyVaultPage(assistant = assistant, state = state)
                        SettingsDest.ControlAndSecurity -> ControlAndSecurityPage(assistant = assistant, batteryExempt = batteryExempt, onDirty = markDirty)
                        SettingsDest.MemoryAndVoice -> MemoryAndVoicePage(
                            assistant = assistant,
                            selectedLanguage = selectedLanguage,
                            onLanguageChange = { selectedLanguage = it; assistant.replyLanguage = it },
                            onDirty = markDirty,
                        )
                        SettingsDest.Appearance -> AppearancePage(assistant = assistant, onDirty = markDirty)
                        SettingsDest.OrbStudio -> OrbStudioPage(assistant = assistant, onDirty = markDirty)
                        SettingsDest.UiStudio -> UiStudioPage(assistant = assistant, onDirty = markDirty)
                        SettingsDest.ThemeStudio -> ThemeAndUiStudioPage(assistant = assistant, onDirty = markDirty)
                        SettingsDest.BiometricsAndBackup -> BiometricsAndBackupPage(assistant = assistant, onDirty = markDirty)
                        SettingsDest.DeveloperAbout -> DeveloperAboutPage(context = context)
                    }
                    Spacer(Modifier.height(10.dp))
                }
            }

            // Sticky Animated Save as Apply Footer
            val pulseScale by rememberInfiniteTransition(label = "save_pulse").animateFloat(
                initialValue = 1f,
                targetValue = if (dirtyCount > 0) 1.025f else 1f,
                animationSpec = infiniteRepeatable(tween(700), RepeatMode.Reverse),
                label = "save_btn_scale",
            )
            Surface(
                tonalElevation = 6.dp,
                shadowElevation = 8.dp,
                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.96f),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    AnimatedVisibility(visible = savedBannerText != null) {
                        Text(savedBannerText.orEmpty(), style = MaterialTheme.typography.labelLarge, color = Accent, modifier = Modifier.testTag("settings_saved_banner"))
                    }
                    Button(
                        onClick = applyAndSave,
                        modifier = Modifier
                            .fillMaxWidth()
                            .scale(if (dirtyCount > 0) pulseScale else 1f)
                            .heightIn(min = 48.dp)
                            .testTag("save_apply_settings_button"),
                    ) {
                        Text(if (dirtyCount > 0) "Save as Apply ($dirtyCount Pending) *" else "Save as Apply")
                    }
                }
            }
        }
    }
}

@Composable
private fun SettingsHubContent(
    aiName: String,
    personalityLabel: String,
    voiceLabel: String,
    activeKeyCount: Int,
    activeSlotNumber: Int,
    accessibilityOn: Boolean,
    memoryCount: Int,
    continuousOn: Boolean,
    appearanceSummary: String,
    onTestVoice: () -> Unit,
    onNavigate: (SettingsDest) -> Unit,
    onMasterReset: () -> Unit,
    onRestartApp: () -> Unit,
) {
    val context = LocalContext.current
    var searchQuery by remember { mutableStateOf("") }
    val q = searchQuery.trim().lowercase()
    fun matches(vararg terms: String): Boolean = q.isEmpty() || terms.any { q in it.lowercase() }

    GlassCard(elevated = true) {
        Row(
            Modifier.fillMaxWidth().padding(vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Image(
                painter = painterResource(R.drawable.rabbit_brand_logo),
                contentDescription = Branding.APP_NAME,
                modifier = Modifier.size(58.dp).clip(RoundedCornerShape(14.dp)),
            )
            Column(Modifier.weight(1f)) {
                Text("$aiName · ${Branding.APP_NAME}", style = MaterialTheme.typography.titleLarge)
                Text(personalityLabel, style = MaterialTheme.typography.bodySmall, color = Accent)
                Text(voiceLabel, style = MaterialTheme.typography.bodySmall, color = Muted)
            }
            TextButton(onClick = onTestVoice, modifier = Modifier.testTag("hub_test_voice")) { Text("Test Voice") }
        }
    }

    OutlinedTextField(
        value = searchQuery,
        onValueChange = { searchQuery = it },
        leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
        trailingIcon = {
            if (searchQuery.isNotEmpty()) {
                IconButton(onClick = { searchQuery = "" }) {
                    Icon(Icons.Filled.Close, contentDescription = "Clear search")
                }
            }
        },
        placeholder = { Text("Search settings (voice, api, orb, theme, developer)…") },
        singleLine = true,
        modifier = Modifier.fillMaxWidth().testTag("settings_search_input"),
    )

    if (matches("persona", "emotion", "voice", "girlfriend", "boyfriend", "kore", "aoede", "speed", "pitch", "style")) {
        Section("Companion, Memory & Behavior") {
            if (matches("persona", "emotion", "voice", "girlfriend", "boyfriend", "kore", "aoede", "speed", "pitch", "style")) {
                SettingsCategoryRow(
                    icon = Icons.Filled.Favorite,
                    title = "Persona, Emotion & Voice",
                    subtitle = "এখানে ৫টি পারসোনালিটি মোড, কণ্ঠস্বরের লিঙ্গ, স্পিড ও ইমোশন পরিবর্তন করতে পারবেন।",
                    badge = "5 Modes",
                    onClick = { onNavigate(SettingsDest.PersonaAndVoice) },
                    testTag = "settings_cat_persona",
                )
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            SettingsCategoryRow(
                icon = Icons.Filled.Psychology,
                title = "Infinite Memory, Silent, Compact & Mic",
                subtitle = "মেমরি ভান্ডার ($memoryCount), সাইলেন্ট ও কম্প্যাক্ট মোড, ওয়েক ওয়ার্ড এবং ${if (continuousOn) "সবসময় চালু মাইক" else "সাধারণ মাইক"}।",
                badge = if (continuousOn) "Always On" else null,
                onClick = { onNavigate(SettingsDest.MemoryAndVoice) },
                testTag = "settings_cat_memory",
            )
        }
    } else if (matches("memory", "wake", "mic", "silent", "compact", "language", "weather")) {
        Section("Memory, Wake Word & Response") {
            SettingsCategoryRow(
                icon = Icons.Filled.Psychology,
                title = "Infinite Memory, Silent, Compact & Mic",
                subtitle = "মেমরি ভান্ডার ($memoryCount), সাইলেন্ট ও কম্প্যাক্ট মোড, ওয়েক ওয়ার্ড এবং ${if (continuousOn) "সবসময় চালু মাইক" else "সাধারণ মাইক"}।",
                badge = if (continuousOn) "Always On" else null,
                onClick = { onNavigate(SettingsDest.MemoryAndVoice) },
                testTag = "settings_cat_memory",
            )
        }
    }

    if (matches("api", "gemini", "key", "custom", "model", "coding", "control", "accessibility", "permission", "theme", "orb", "layout", "font", "animation", "biometric", "backup")) {
        Section("AI Keys, Control & Appearance") {
            if (matches("api", "gemini", "key", "custom", "model", "coding")) {
                SettingsCategoryRow(
                    icon = Icons.Filled.Key,
                    title = "Gemini 5-Key Vault & Custom API",
                    subtitle = if (activeKeyCount > 0) "$activeKeyCount/5 Key সেভ করা (Slot $activeSlotNumber সক্রিয়) এবং মডেল ডিসকভারি।" else "৫টি Gemini Key ও Custom API যুক্ত করুন।",
                    badge = if (activeKeyCount > 0) "$activeKeyCount/5 ✓" else "Add Key",
                    onClick = { onNavigate(SettingsDest.GeminiKeyVault) },
                    testTag = "settings_cat_keys",
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            }
            if (matches("control", "accessibility", "permission", "scroll", "send", "install")) {
                SettingsCategoryRow(
                    icon = Icons.Filled.Security,
                    title = "Phone Control & Master Permissions",
                    subtitle = "অ্যাক্সেসিবিলিটি, সেন্টার-আপ স্ক্রল, অ্যাপ ইনস্টল ও মাস্টার পারমিশন নিয়ন্ত্রণ।",
                    badge = if (accessibilityOn) "Active ✓" else "Setup",
                    onClick = { onNavigate(SettingsDest.ControlAndSecurity) },
                    testTag = "settings_cat_control",
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            }
            if (matches("theme", "orb", "urb", "layout", "font", "color", "animation", "appearance", "studio", "glass", "button", "hex", "harmony", "performance")) {
                SettingsCategoryRow(
                    icon = Icons.Filled.ColorLens,
                    title = "URB Ball / Orb Studio (25 Designs)",
                    subtitle = "Black Hole, AI Wave, Diamond Prism, 700-Dot Sphere, সাইজ, স্পিড ও HEX কালার।",
                    badge = "25 Orbs",
                    onClick = { onNavigate(SettingsDest.OrbStudio) },
                    testTag = "settings_cat_orb_studio",
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                SettingsCategoryRow(
                    icon = Icons.Filled.ColorLens,
                    title = "UI Studio (20 Distinct Layouts)",
                    subtitle = "প্রতিটি লেআউটের আসল ভিজ্যুয়াল প্রিভিউ দেখে Apply/Revert ও বর্ডার স্টাইল।",
                    badge = "20 UIs",
                    onClick = { onNavigate(SettingsDest.UiStudio) },
                    testTag = "settings_cat_ui_studio",
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                SettingsCategoryRow(
                    icon = Icons.Filled.ColorLens,
                    title = "Theme Studio & Color Harmony",
                    subtitle = "25টি থিম, 12টি অটো কালার হারমনি মোড, পারফরম্যান্স প্রোফাইল ও HEX ফন্ট।",
                    badge = "25 Themes",
                    onClick = { onNavigate(SettingsDest.ThemeStudio) },
                    testTag = "settings_cat_theme_studio",
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                SettingsCategoryRow(
                    icon = Icons.Filled.ColorLens,
                    title = "Quick Layouts, Themes & Mascot",
                    subtitle = "$appearanceSummary · দ্রুত থিম ও ফ্লোটিং মাসকট।",
                    badge = "Quick",
                    onClick = { onNavigate(SettingsDest.Appearance) },
                    testTag = "settings_cat_appearance",
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            }
            if (matches("biometric", "backup", "security", "voice lock", "json")) {
                SettingsCategoryRow(
                    icon = Icons.Filled.Fingerprint,
                    title = "Voice Biometrics & Cloud Backup",
                    subtitle = "নিজস্ব ভয়েস লক, প্রোডাক্টিভিটি ট্র্যাকার এবং JSON মেমরি ব্যাকআপ।",
                    badge = "Security",
                    onClick = { onNavigate(SettingsDest.BiometricsAndBackup) },
                    testTag = "settings_cat_biometrics",
                )
            }
        }
    }

    if (matches("developer", "about", "mahmud", "tiktok", "ffrabbit801", "reset", "restart", "identity", "rabbit")) {
        Section("Developer Profile & System Actions") {
            SettingsCategoryRow(
                icon = Icons.Filled.Info,
                title = "Developer Profile (${Branding.DEVELOPER_NAME})",
                subtitle = "${Branding.DEVELOPER_LOCATION} · অফিশিয়াল TikTok (${Branding.DEVELOPER_TIKTOK_HANDLE})।",
                badge = Branding.DEVELOPER_TIKTOK_HANDLE,
                onClick = { onNavigate(SettingsDest.DeveloperAbout) },
                testTag = "settings_cat_developer",
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Spacer(Modifier.height(8.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedButton(
                    onClick = onMasterReset,
                    modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("master_reset_button"),
                ) {
                    Text("Master Reset", color = MaterialTheme.colorScheme.error)
                }
                FilledTonalButton(
                    onClick = onRestartApp,
                    modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("restart_app_button"),
                ) {
                    Icon(Icons.Filled.RestartAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.padding(horizontal = 2.dp))
                    Text("Restart App")
                }
            }
            Text(
                "Master Reset সব থিম, অরব ও সেটিংস আগের অবস্থায় ফিরিয়ে আনবে (আপনার ৫টি API Key মুছবে না)। Restart App পুরো অ্যাপ নতুন করে চালু করবে।",
                style = MaterialTheme.typography.bodySmall,
                color = Muted,
                modifier = Modifier.padding(top = 6.dp, bottom = 4.dp),
            )
        }
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable { Branding.openDeveloperTikTok(context) }
            .heightIn(min = 48.dp)
            .padding(vertical = 8.dp)
            .testTag("settings_footer_tiktok_link"),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            "${Branding.APP_NAME} · Developer: ${Branding.DEVELOPER_NAME} · ${Branding.DEVELOPER_TIKTOK_HANDLE}",
            style = MaterialTheme.typography.labelMedium,
            color = Muted,
        )
    }
}

@Composable
private fun SettingsCategoryRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    badge: String?,
    onClick: () -> Unit,
    testTag: String,
) {
    Row(
        modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp).clickable(onClick = onClick).padding(vertical = 10.dp).testTag(testTag),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Icon(icon, contentDescription = null, tint = Accent, modifier = Modifier.size(22.dp))
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = Muted)
        }
        if (badge != null) Pill(text = badge, color = Accent, dot = false)
        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = Muted)
    }
}

@Composable
private fun ControlAndSecurityPage(
    assistant: AssistantViewModel,
    batteryExempt: Boolean,
    onDirty: () -> Unit,
) {
    val context = LocalContext.current
    val allowAutoSend by assistant.allowAutoSendFlow.collectAsStateWithLifecycle()
    val centerUpScroll by assistant.centerUpwardScrollFlow.collectAsStateWithLifecycle()
    val oneTimeInstall by assistant.oneTimeInstallPermission.collectAsStateWithLifecycle()
    val persistentMaster by assistant.persistentMasterPermission.collectAsStateWithLifecycle()

    PermissionCenterSection(assistant = assistant, batteryExempt = batteryExempt)

    Section("Master Authorization & Scroll Controls") {
        SwitchRow(
            "Persistent Master Permission",
            "একবার চালু করলে বারবার অনুমতি চাওয়া ছাড়াই রিন ফোনের যাবতীয় সাধারণ কমান্ড (আর্থিক ও অ্যাকাউন্ট বাদে) স্থায়ীভাবে নিয়ন্ত্রণ করতে পারবে।",
            persistentMaster,
            testTag = "persistent_master_switch",
        ) {
            assistant.setPersistentMasterPermission(it)
            onDirty()
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        SwitchRow(
            "One-Time App Install Authorization",
            "চালু করলে রিন সরাসরি আপনার অনুমতিক্রমে Play Store থেকে প্রয়োজনীয় অ্যাপ ওপেন ও ইনস্টল করতে পারবে।",
            oneTimeInstall,
            testTag = "one_time_install_switch",
        ) {
            assistant.setOneTimeInstallPermission(it)
            onDirty()
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        SwitchRow(
            "Display Center-Upward Scroll",
            "স্ক্রল কমান্ড দিলে স্ক্রিনের মাঝখান (৫৪%) থেকে উপরের দিকে (২০%) স্মুথভাবে স্ক্রল করবে।",
            centerUpScroll,
            testTag = "center_upward_scroll_switch",
        ) {
            assistant.setCenterUpwardScroll(it)
            onDirty()
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        SwitchRow(
            "Auto-Tap Send on Messages",
            "চালু থাকলে WhatsApp বা SMS-এ মেসেজ লিখে দেওয়ার পর রিন নিজ থেকেই Send বাটনে চাপ দিতে পারবে।",
            allowAutoSend,
            testTag = "allow_auto_send_switch",
        ) {
            assistant.setAllowAutoSendMessages(it)
            onDirty()
        }
    }

    Section("Account & Financial Safety Shield") {
        InfoRow(
            "Strict Protection Active ✓",
            "বিকাশ, নগদ, রকেট, ব্যাংকিং অ্যাপ, পেমেন্ট, ট্রান্সফার, পাসওয়ার্ড ও ওটিপি (OTP) সবসময় নিরাপদভাবে সুরক্ষিত এবং রিনের অ্যাক্সেসের বাইরে রাখা হয়েছে।",
        )
    }
}
