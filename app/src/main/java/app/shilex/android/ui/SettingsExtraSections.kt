package app.shilex.android.ui

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.shilex.android.Branding
import com.example.R
import app.shilex.android.ai.AiProvider
import app.shilex.android.assistant.AssistantViewModel
import app.shilex.android.assistant.Emotion
import app.shilex.android.assistant.PersonalityMode
import app.shilex.android.assistant.UiState
import app.shilex.android.data.CompactResponseMode
import app.shilex.android.data.ConversationStyle
import app.shilex.android.data.Settings as AppSettings
import app.shilex.android.data.VoiceOption
import app.shilex.android.data.VoiceSelectionMode
import app.shilex.android.memory.MemoryStore

@Composable
fun SelectedBadge(label: String = "Selected ✓", modifier: Modifier = Modifier) {
    Pill(text = label, color = Accent, modifier = modifier, dot = false)
}

/**
 * Category 1: Companion Profile, 5 Personalities (Girlfriend/Boyfriend/Friendly/Pro/Casual),
 * Voice Selection Mode (Mode-Driven vs Custom), Emotions (including Angry/Hurt), and Anger Exit toggle.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PersonaAndVoicePage(
    assistant: AssistantViewModel,
    state: UiState,
    selectedVoiceOption: VoiceOption,
    onVoiceOptionChange: (VoiceOption) -> Unit,
    voiceSpeed: Float,
    onVoiceSpeedChange: (Float) -> Unit,
    voicePitch: Float,
    onVoicePitchChange: (Float) -> Unit,
    selectedTtsName: String,
    onTtsNameChange: (String) -> Unit,
    geminiVoice: String,
    onGeminiVoiceChange: (String) -> Unit,
    onDirty: () -> Unit,
) {
    val personality by assistant.personality.collectAsStateWithLifecycle()
    val emotion by assistant.emotion.collectAsStateWithLifecycle()
    val adaptiveEmotion by assistant.adaptiveEmotionFlow.collectAsStateWithLifecycle()
    val conversationStyle by assistant.conversationStyle.collectAsStateWithLifecycle()
    val voiceSelectionMode by assistant.voiceSelectionMode.collectAsStateWithLifecycle()
    val allowAngerExit by assistant.allowAngerSelfClose.collectAsStateWithLifecycle()
    val previewingVoice by assistant.previewingVoice.collectAsStateWithLifecycle()
    val voicePreviewStatus by assistant.voicePreviewStatus.collectAsStateWithLifecycle()
    val ttsVoices by assistant.availableTtsVoices.collectAsStateWithLifecycle()
    val ttsReady by assistant.ttsReady.collectAsStateWithLifecycle()
    val activeLocale by assistant.activeTtsLocale.collectAsStateWithLifecycle()
    val savedAiName by assistant.aiNameFlow.collectAsStateWithLifecycle()
    val savedNickname by assistant.userNicknameFlow.collectAsStateWithLifecycle()

    var draftAiName by remember(savedAiName) { mutableStateOf(savedAiName) }
    var draftNickname by remember(savedNickname) { mutableStateOf(savedNickname) }

    Section("Companion Identity & Nickname") {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Icon(Icons.Filled.Favorite, contentDescription = null, tint = Accent)
            Text("Real-Life Companion Profile", style = MaterialTheme.typography.titleMedium)
        }
        Text(
            "রিনের নাম এবং সে আপনাকে কী নামে (যেমন: জান, বন্ধু, স্যার) ডাকবে তা এখান থেকে নির্ধারণ করুন।",
            style = MaterialTheme.typography.bodySmall,
            color = Muted,
            modifier = Modifier.padding(top = 2.dp, bottom = 8.dp),
        )
        OutlinedTextField(
            value = draftAiName,
            onValueChange = {
                draftAiName = it
                assistant.updateAiPersonaProfile(it, draftNickname)
                onDirty()
            },
            label = { Text("Assistant Name (e.g., Rin, Maya, Kabir)") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth().testTag("ai_name_input"),
        )
        Spacer(Modifier.height(8.dp))
        OutlinedTextField(
            value = draftNickname,
            onValueChange = {
                draftNickname = it
                assistant.updateAiPersonaProfile(draftAiName, it)
                onDirty()
            },
            label = { Text("How should $draftAiName address you?") },
            placeholder = { Text("e.g., জান, friend, Sir") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth().testTag("user_nickname_input"),
        )
    }

    Section("Personality Modes (5 Modes)") {
        Text(
            "কথা বলার ধরন বেছে নিন — গার্লফ্রেন্ড মোডে নারী কণ্ঠ এবং বয়ফ্রেন্ড/ফ্রেন্ডলি মোডে স্বয়ংক্রিয়ভাবে মানানসই কণ্ঠ চালু হয়।",
            style = MaterialTheme.typography.bodySmall,
            color = Muted,
            modifier = Modifier.padding(bottom = 4.dp),
        )
        PersonalityMode.entries.forEach { mode ->
            val isSelected = personality == mode
            Row(
                Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .clickable {
                        assistant.setPersonalityMode(mode)
                        onDirty()
                    }
                    .padding(vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                RadioButton(
                    selected = isSelected,
                    onClick = { assistant.setPersonalityMode(mode); onDirty() },
                )
                Column(Modifier.weight(1f).padding(start = 8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(mode.label, style = MaterialTheme.typography.titleMedium)
                        if (isSelected) SelectedBadge()
                    }
                    Text(mode.description, style = MaterialTheme.typography.bodySmall, color = Muted)
                }
            }
        }
    }

    Section("Voice Mode, Speed & Pitch") {
        var ttsMenuOpen by remember { mutableStateOf(false) }
        Text("Voice Selection Mode", style = MaterialTheme.typography.titleMedium)
        Text(
            "Default মোডে পারসোনালিটি অনুযায়ী নারী বা পুরুষ কণ্ঠ স্বয়ংক্রিয়ভাবে নির্ধারিত হয়; Custom মোডে আপনার পছন্দের যেকোনো ভয়েস স্থায়ী করতে পারেন।",
            style = MaterialTheme.typography.bodySmall,
            color = Muted,
            modifier = Modifier.padding(top = 2.dp, bottom = 6.dp),
        )
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            VoiceSelectionMode.entries.forEach { mode ->
                FilterChip(
                    selected = voiceSelectionMode == mode,
                    onClick = {
                        assistant.setVoiceSelectionMode(mode)
                        onDirty()
                    },
                    label = { Text(mode.label + if (voiceSelectionMode == mode) " ✓" else "") },
                )
            }
        }

        if (state.activeProvider == AiProvider.GEMINI) {
            Spacer(Modifier.height(6.dp))
            val currentGeminiVoice = geminiVoice.takeIf { v -> GEMINI_VOICE_CHOICES.any { it.first == v } }
                ?: AppSettings.DEFAULT_FEMALE_GEMINI_VOICE
            ChoiceRow(
                "Gemini Voice ($currentGeminiVoice ✓)",
                "জেমিনি লাইভের নারী (Kore, Aoede, Leda, Zephyr) অথবা পুরুষ (Puck, Charon, Fenrir, Orus) কণ্ঠ নির্বাচন ও প্রিভিউ করুন।",
                GEMINI_VOICE_CHOICES,
                currentGeminiVoice,
            ) { chosen ->
                onGeminiVoiceChange(chosen)
                assistant.setVoiceSelectionMode(VoiceSelectionMode.CUSTOM)
                onVoiceOptionChange(
                    if (chosen in setOf("Puck", "Charon", "Fenrir", "Orus")) VoiceOption.MALE_VOICE else VoiceOption.GEMINI_FEMALE,
                )
                onDirty()
            }
            Row(
                modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                FilledTonalButton(
                    onClick = { assistant.previewGeminiVoice(currentGeminiVoice) },
                    modifier = Modifier.heightIn(min = 48.dp).testTag("live_preview_voice_button"),
                ) {
                    Text(if (previewingVoice == currentGeminiVoice) "Stop Preview" else "Live Preview ($currentGeminiVoice)")
                }
                voicePreviewStatus?.let { msg ->
                    Text(msg, style = MaterialTheme.typography.bodySmall, color = Muted, modifier = Modifier.weight(1f))
                }
            }
        }

        VoiceOption.entries.forEach { option ->
            val isSelected = selectedVoiceOption == option
            Row(
                Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .clickable {
                        assistant.setVoiceSelectionMode(VoiceSelectionMode.CUSTOM)
                        onVoiceOptionChange(option)
                        onDirty()
                    }
                    .padding(vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                RadioButton(
                    selected = isSelected,
                    onClick = {
                        assistant.setVoiceSelectionMode(VoiceSelectionMode.CUSTOM)
                        onVoiceOptionChange(option)
                        onDirty()
                    },
                )
                Column(Modifier.weight(1f).padding(start = 6.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(option.label, style = MaterialTheme.typography.titleMedium)
                        if (isSelected) SelectedBadge()
                    }
                    Text(option.detail, style = MaterialTheme.typography.bodySmall, color = Muted)
                }
            }
        }

        InfoRow(
            "System Fallback TTS",
            selectedTtsName.ifBlank { "Auto (Follows active personality/voice gender)" },
        ) {
            Box {
                TextButton(onClick = { ttsMenuOpen = true }) { Text(if (ttsVoices.isEmpty()) "Auto" else "Choose") }
                DropdownMenu(expanded = ttsMenuOpen, onDismissRequest = { ttsMenuOpen = false }) {
                    DropdownMenuItem(
                        text = { Text("Auto (Follow Gender Mode)") },
                        onClick = { onTtsNameChange(""); ttsMenuOpen = false; onDirty() },
                    )
                    ttsVoices.take(25).forEach { v ->
                        DropdownMenuItem(
                            text = { Text("${v.localeLabel} · ${v.genderHint} (${v.name.takeLast(16)})") },
                            onClick = {
                                onTtsNameChange(v.name)
                                onVoiceOptionChange(VoiceOption.SYSTEM_TTS)
                                ttsMenuOpen = false
                                onDirty()
                            },
                        )
                    }
                }
            }
        }

        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        Column(Modifier.padding(vertical = 8.dp)) {
            Text("Voice Speed (${String.format("%.2fx", voiceSpeed)})", style = MaterialTheme.typography.titleMedium)
            Slider(value = voiceSpeed, onValueChange = { onVoiceSpeedChange(it); onDirty() }, valueRange = 0.65f..1.40f)
            Text("Voice Pitch (${String.format("%.2f", voicePitch)})", style = MaterialTheme.typography.titleMedium)
            Slider(value = voicePitch, onValueChange = { onVoicePitchChange(it); onDirty() }, valueRange = 0.75f..1.35f)
            Text(
                "উপরের দুটি স্লাইডার দিয়ে রিনের কথা বলার গতি এবং কণ্ঠের সূক্ষ্মতা (পিচ) বাড়াতে বা কমাতে পারবেন।",
                style = MaterialTheme.typography.bodySmall,
                color = Muted,
            )
        }
        InfoRow(
            "Voice Engine Status",
            if (ttsReady) "Ready · $activeLocale (${ttsVoices.size} voices)" else "Warming up voice…",
        ) {
            Button(
                onClick = { assistant.testVoice() },
                modifier = Modifier.heightIn(min = 48.dp).testTag("test_voice_button"),
            ) { Text("Test Voice") }
        }
    }

    Section("Emotion Engine & Human Sensitivity") {
        SwitchRow(
            "Adaptive Emotional Feelings",
            "আপনার কথা শুনে রিন মানুষের মতো আনন্দ, মায়া, অভিমান বা রাগ অনুভব করে কণ্ঠ ও কথা বলার ধরন পরিবর্তন করবে।",
            adaptiveEmotion,
            testTag = "adaptive_emotion_switch",
        ) {
            assistant.setAdaptiveEmotion(it)
            onDirty()
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        SwitchRow(
            "Anger / Disrespect Self-Close",
            "রিনের সাথে খুব খারাপ আচরণ করলে বা মন ভাঙা কথা বললে সে মানুষের মতো অভিমান করে নিজ থেকে সেশন ও অ্যাপ বন্ধ করে দিতে পারবে।",
            allowAngerExit,
            testTag = "anger_self_close_switch",
        ) {
            assistant.setAllowAngerSelfClose(it)
            onDirty()
        }
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.padding(top = 8.dp),
        ) {
            Emotion.entries.forEach { item ->
                val isSelected = emotion == item
                FilterChip(
                    selected = isSelected,
                    onClick = { assistant.setEmotionMode(item); onDirty() },
                    label = { Text(item.label + if (isSelected) " ✓" else "") },
                )
            }
        }
        HorizontalDivider(Modifier.padding(vertical = 10.dp), color = MaterialTheme.colorScheme.outlineVariant)
        Text("Conversation Style (${conversationStyle.label})", style = MaterialTheme.typography.titleMedium)
        Text(
            conversationStyle.bnGuide,
            style = MaterialTheme.typography.bodySmall,
            color = Muted,
            modifier = Modifier.padding(top = 2.dp, bottom = 6.dp),
        )
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            ConversationStyle.entries.forEach { style ->
                val selected = conversationStyle == style
                FilterChip(
                    selected = selected,
                    onClick = { assistant.setConversationStyle(style); onDirty() },
                    label = { Text(style.label + if (selected) " ✓" else "") },
                    modifier = Modifier.testTag("conversation_style_${style.id}"),
                )
            }
        }
    }
}

/**
 * Category 4: Infinite Memory, Permanent Directives, Learned App Actions,
 * Post-Task Silent Mode, Conversational Interrupt & Wake Gate.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MemoryAndVoicePage(
    assistant: AssistantViewModel,
    selectedLanguage: String,
    onLanguageChange: (String) -> Unit,
    onDirty: () -> Unit,
) {
    val context = LocalContext.current
    val memory = remember { MemoryStore(context) }
    val bgStatus by assistant.backgroundStatus.collectAsStateWithLifecycle()
    val continuousListening by assistant.continuousListeningFlow.collectAsStateWithLifecycle()
    val backgroundWakeWord by assistant.backgroundWakeWordEnabled.collectAsStateWithLifecycle()
    val infiniteMemory by assistant.infiniteMemoryMode.collectAsStateWithLifecycle()
    val postTaskSilent by assistant.postTaskSilentMode.collectAsStateWithLifecycle()
    val compactMode by assistant.compactResponseMode.collectAsStateWithLifecycle()
    val convInterrupt by assistant.conversationalInterrupt.collectAsStateWithLifecycle()
    val savedUserName by assistant.userNameFlow.collectAsStateWithLifecycle()
    val savedMemories by assistant.memoriesFlow.collectAsStateWithLifecycle()
    val savedDirectives by assistant.directivesFlow.collectAsStateWithLifecycle()
    val learnedActions by assistant.learnedActionsFlow.collectAsStateWithLifecycle()

    var draftName by remember(savedUserName) { mutableStateOf(savedUserName) }
    var draftMemory by remember { mutableStateOf("") }
    var draftDirective by remember { mutableStateOf("") }
    var draftCity by remember { mutableStateOf(assistant.homeCity) }
    var notesCount by remember { mutableIntStateOf(memory.notes().size) }

    LifecycleResumeEffect(Unit) {
        assistant.refreshMemories()
        notesCount = memory.notes().size
        onPauseOrDispose { }
    }

    Section("Language & Local Weather City") {
        LanguageRow(selectedLanguage) { onLanguageChange(it); onDirty() }
        Text(
            "রিনের কথা বলার ও উত্তর দেওয়ার মূল ভাষা (বাংলা, ইংরেজি বা অটো) এখান থেকে নির্ধারণ করুন।",
            style = MaterialTheme.typography.bodySmall,
            color = Muted,
            modifier = Modifier.padding(bottom = 8.dp),
        )
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        Row(
            Modifier.fillMaxWidth().padding(top = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            OutlinedTextField(
                value = draftCity,
                onValueChange = { draftCity = it },
                label = { Text("Weather City") },
                singleLine = true,
                modifier = Modifier.weight(1f).testTag("home_city_input"),
            )
            FilledTonalButton(
                onClick = { assistant.homeCity = draftCity },
                modifier = Modifier.heightIn(min = 48.dp),
            ) { Text("Update") }
        }
        Text(
            "হোম স্ক্রিনে আপনার শহরের লাইভ আবহাওয়া দেখানোর জন্য এখানে শহরের নাম লিখে Update চাপুন।",
            style = MaterialTheme.typography.bodySmall,
            color = Muted,
            modifier = Modifier.padding(top = 4.dp),
        )
    }

    Section("Behavior, Wake Word, Interrupt & Silent Mode") {
        SwitchRow(
            "Background \"Hey Rin\" Wake Word",
            "চালু করলে অফলাইন ভয়েস ইঞ্জিন সবসময় \"Hey Rin\" বা \"Ok Rin\" শোনার জন্য প্রস্তুত থাকবে এবং ডাকলেই রিন সক্রিয় হবে।",
            backgroundWakeWord,
            testTag = "background_wake_word_switch",
        ) {
            assistant.setBackgroundWakeWordEnabled(it)
            onDirty()
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        SwitchRow(
            "Post-Task Silent Mode",
            "চালু করলে যেকোনো কাজ বা ফোনের কমান্ড শেষ হওয়ার পর র‍্যাবিট সম্পূর্ণ নীরব থাকবে এবং মুখে কোনো কথা বলবে না।",
            postTaskSilent,
            testTag = "post_task_silent_switch",
        ) {
            assistant.setPostTaskSilentMode(it)
            onDirty()
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        Text("Compact Response Mode (${compactMode.label})", style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(top = 6.dp))
        Text(
            "ছোট উত্তর মোড: High চালু থাকলে \"YouTube opened.\" বা \"File renamed.\" এর মতো সংক্ষিপ্ত উত্তর দেবে।",
            style = MaterialTheme.typography.bodySmall,
            color = Muted,
            modifier = Modifier.padding(top = 2.dp, bottom = 6.dp),
        )
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            CompactResponseMode.entries.forEach { mode ->
                val selected = compactMode == mode
                FilterChip(
                    selected = selected,
                    onClick = { assistant.setCompactResponseMode(mode); onDirty() },
                    label = { Text(mode.label + if (selected) " ✓" else "") },
                    modifier = Modifier.testTag("compact_mode_${mode.id}"),
                )
            }
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        SwitchRow(
            "Conversational Interrupt & Wake Gate",
            "আপনি কথা শুরু করলে রিন সাথে সাথে চুপ হয়ে শুনবে। এছাড়া \"Rin stop\" বললে বিরতি নেবে এবং \"Hey Rin\" বললে আবার চালু হবে।",
            convInterrupt,
            testTag = "conversational_interrupt_switch",
        ) {
            assistant.setConversationalInterrupt(it)
            onDirty()
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        SwitchRow(
            "Continuous Hands-Free Mic",
            "আপনি বন্ধ না করা পর্যন্ত রিনের মাইক্রোফোন অটোমেটিক শোনার জন্য চালু থাকবে।",
            continuousListening,
            testTag = "settings_continuous_listening_switch",
        ) {
            assistant.setContinuousListening(it)
            onDirty()
        }
        BackgroundServiceCard(
            status = bgStatus,
            onStart = assistant::startBackgroundService,
            onStop = assistant::stopBackgroundService,
            modifier = Modifier.padding(vertical = 4.dp),
        )
        VoiceControlSection()
    }

    Section("Infinite Memory & Priority Directives") {
        SwitchRow(
            "Maximum Infinite Memory Capacity",
            "সর্বোচ্চ মেমরি সক্ষমতা চালু রাখে যাতে আপনার সব কথা, ব্যক্তিগত পছন্দ ও স্থায়ী নির্দেশ কখনোই ভুলে না যায়।",
            infiniteMemory,
            testTag = "infinite_memory_switch",
        ) {
            assistant.setInfiniteMemoryMode(it)
            onDirty()
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        Row(Modifier.fillMaxWidth().padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(value = draftName, onValueChange = { draftName = it }, label = { Text("Your Name") }, singleLine = true, modifier = Modifier.weight(1f).testTag("user_name_input"))
            FilledTonalButton(onClick = { assistant.updateUserName(draftName) }, modifier = Modifier.heightIn(min = 48.dp)) { Text("Save") }
        }
        Spacer(Modifier.height(8.dp))
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(value = draftDirective, onValueChange = { draftDirective = it }, label = { Text("Add Permanent Rule / Directive") }, singleLine = true, modifier = Modifier.weight(1f).testTag("directive_input"))
            FilledTonalButton(enabled = draftDirective.isNotBlank(), onClick = { assistant.addDirective(draftDirective); draftDirective = "" }, modifier = Modifier.heightIn(min = 48.dp)) { Text("Save Rule") }
        }
        Text(
            "এখানে এমন স্থায়ী নির্দেশ দিন (যেমন: সবসময় আমাকে ছোট উত্তর দেবে) যা রিন সাধারণ নিয়মের চেয়েও বেশি গুরুত্ব দিয়ে মানবে।",
            style = MaterialTheme.typography.bodySmall,
            color = Muted,
            modifier = Modifier.padding(top = 2.dp, bottom = 8.dp),
        )
        savedDirectives.takeLast(6).reversed().forEach { rule ->
            InfoRow(rule.text, "Permanent Directive ✓") {
                TextButton(onClick = { assistant.removeDirective(rule.text) }) { Text("Remove", color = MaterialTheme.colorScheme.error) }
            }
        }
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(value = draftMemory, onValueChange = { draftMemory = it }, label = { Text("Add Personal Memory") }, singleLine = true, modifier = Modifier.weight(1f).testTag("manual_memory_input"))
            FilledTonalButton(enabled = draftMemory.isNotBlank(), onClick = { assistant.addManualMemory(draftMemory); draftMemory = "" }, modifier = Modifier.heightIn(min = 48.dp)) { Text("Add") }
        }
        savedMemories.takeLast(6).reversed().forEach { item ->
            InfoRow(item.text, "Saved memory") {
                TextButton(onClick = { assistant.removeMemory(item.text) }) { Text("Remove", color = MaterialTheme.colorScheme.error) }
            }
        }
        if (learnedActions.isNotEmpty()) {
            HorizontalDivider(Modifier.padding(vertical = 6.dp), color = MaterialTheme.colorScheme.outlineVariant)
            Text("Taught App Workflows (${learnedActions.size})", style = MaterialTheme.typography.titleMedium)
            learnedActions.takeLast(5).forEach { act ->
                InfoRow("${act.appName}: \"${act.triggerPhrase}\"", act.stepsDescription)
            }
        }
        if (savedMemories.isNotEmpty() || notesCount > 0) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                TextButton(onClick = { assistant.clearAllMemories(); memory.clearNotes(); notesCount = 0 }) {
                    Text("Clear All Memories", color = MaterialTheme.colorScheme.error)
                }
            }
        }
    }
}

/** Official Developer Profile & App Branding Card for RABBIT AI. */
@Composable
fun DeveloperAboutPage(context: Context) {
    val configMatches = remember { Branding.verifyDeveloperIntegrity() }
    Section("Official Developer Profile") {
        Column(
            modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Image(
                painter = painterResource(R.drawable.rabbit_brand_logo),
                contentDescription = Branding.APP_NAME,
                modifier = Modifier.size(116.dp).clip(RoundedCornerShape(26.dp)),
            )
            Text(
                text = Branding.APP_NAME,
                style = MaterialTheme.typography.headlineSmall,
            )
            Text(
                text = "Version ${versionName(context)} · Official Release Profile",
                style = MaterialTheme.typography.bodySmall,
                color = Muted,
            )
            if (configMatches) {
                Pill(text = "Official Build Identity", color = Accent, dot = true)
            }
        }

        HorizontalDivider(Modifier.padding(vertical = 8.dp), color = MaterialTheme.colorScheme.outlineVariant)

        InfoRow("Application", Branding.APP_NAME) {
            Icon(Icons.Filled.Verified, contentDescription = null, tint = Accent, modifier = Modifier.size(18.dp))
        }
        InfoRow("Developer Name", Branding.DEVELOPER_NAME) {
            Icon(Icons.Filled.Person, contentDescription = null, tint = Accent, modifier = Modifier.size(18.dp))
        }
        InfoRow("Location", Branding.DEVELOPER_LOCATION) {
            Icon(Icons.Filled.LocationOn, contentDescription = null, tint = Accent, modifier = Modifier.size(18.dp))
        }

        HorizontalDivider(Modifier.padding(vertical = 8.dp), color = MaterialTheme.colorScheme.outlineVariant)

        InfoRow(
            title = "Official TikTok ID",
            detail = "Opens ${Branding.DEVELOPER_TIKTOK_URL} in TikTok app or browser",
        )
        Button(
            onClick = { Branding.openDeveloperTikTok(context) },
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 50.dp)
                .padding(top = 6.dp)
                .testTag("developer_tiktok_button"),
        ) {
            Text("Open ${Branding.DEVELOPER_TIKTOK_HANDLE} on TikTok")
            Spacer(Modifier.size(8.dp))
            Icon(Icons.AutoMirrored.Filled.OpenInNew, contentDescription = null, modifier = Modifier.size(18.dp))
        }

        Spacer(Modifier.height(8.dp))
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Icon(Icons.Filled.Lock, contentDescription = null, tint = Muted, modifier = Modifier.size(14.dp))
            Text(
                "অফিশিয়াল অ্যাপ নাম (${Branding.APP_NAME}), ডেভেলপার (${Branding.DEVELOPER_NAME}) ও TikTok আইডি (${Branding.DEVELOPER_TIKTOK_HANDLE}) অ্যাপ সোর্সে সংরক্ষিত এবং সাধারণ ইউজার সেটিংস থেকে পরিবর্তনযোগ্য নয়।",
                style = MaterialTheme.typography.bodySmall,
                color = Muted,
            )
        }
    }

    Section("Safety & Privacy Commitments") {
        InfoRow(
            "Financial & Account Shield",
            "Account changes, logins, passwords, OTPs, and banking/bKash/Nagad/payment actions are strictly blocked.",
        )
        InfoRow(
            "Voice Command Shortcut",
            "বলুন: \"Rabbit, tomar developer ke?\" অথবা সরাসরি প্রোফাইল খুলতে বলুন: \"Rabbit, developer ID kholo.\"",
        )
    }
}

private fun versionName(context: Context): String =
    runCatching { context.packageManager.getPackageInfo(context.packageName, 0).versionName }.getOrNull() ?: "1.0"

private val GEMINI_VOICE_CHOICES = listOf(
    "Aoede" to "Aoede (Female · Default)",
    "Kore" to "Kore (Female · Soft)",
    "Leda" to "Leda (Female · Sweet)",
    "Zephyr" to "Zephyr (Female · Bright)",
    "Puck" to "Puck (Male · Default)",
    "Charon" to "Charon (Male · Calm)",
    "Fenrir" to "Fenrir (Male · Lively)",
    "Orus" to "Orus (Male · Firm)",
)
