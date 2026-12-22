package app.shilex.android.ui

import android.content.Intent
import android.net.Uri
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.shilex.android.ai.AiProvider
import app.shilex.android.ai.AiProviderClient
import app.shilex.android.ai.ConnectionTestResult
import app.shilex.android.ai.DiscoveredModel
import app.shilex.android.ai.TaskRouteCategory
import app.shilex.android.assistant.AssistantViewModel
import app.shilex.android.assistant.UiState
import app.shilex.android.data.GeminiSlotInfo
import app.shilex.android.data.GeminiSlotState
import kotlinx.coroutines.launch

/**
 * Category 2: 5 Gemini API Key Slots with Auto-Switch + Coding Agent + Custom Heavyweight API.
 * Strictly English UI with concise Bengali explanatory captions below each setting.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun GeminiKeyVaultPage(
    assistant: AssistantViewModel,
    state: UiState,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val slots by assistant.geminiSlots.collectAsStateWithLifecycle()
    val aiUsage by assistant.aiUsage.collectAsStateWithLifecycle()
    var codingModel by remember { mutableStateOf(assistant.codingAgentModel) }

    Section("Gemini 5-Key Auto-Switch Vault") {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Icon(Icons.Filled.Key, contentDescription = null, tint = Accent)
            Text("5 API Key Slots (Auto-Failover Enabled)", style = MaterialTheme.typography.titleMedium)
        }
        Text(
            "এখানে ৫টি Google Gemini API Key সেভ করতে পারবেন। কোনো ১টির কোটা বা মেয়াদ শেষ হলে রিন নিজ থেকেই পরের সচল Key-তে সুইচ করবে।",
            style = MaterialTheme.typography.bodySmall,
            color = Muted,
            modifier = Modifier.padding(top = 4.dp, bottom = 6.dp),
        )
        TextButton(
            onClick = {
                runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(AiProvider.GEMINI.consoleUrl))) }
            },
        ) {
            Icon(Icons.AutoMirrored.Filled.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(Modifier.padding(horizontal = 4.dp))
            Text("Get Gemini API Key (Google AI Studio)")
        }

        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            slots.forEach { slot ->
                GeminiSlotCard(
                    slot = slot,
                    onSave = { key -> assistant.saveGeminiSlot(slot.index, key) },
                    onTest = { key -> assistant.testGeminiSlot(slot.index, key) },
                    onActivate = { assistant.setActiveGeminiSlot(slot.index) },
                    onDelete = { assistant.removeGeminiSlot(slot.index) },
                )
            }
        }

        var liveTesting by remember { mutableStateOf(false) }
        var liveResult by remember { mutableStateOf<ConnectionTestResult?>(null) }
        Spacer(Modifier.height(10.dp))
        OutlinedButton(
            enabled = !liveTesting && assistant.hasKeyFor(AiProvider.GEMINI),
            onClick = {
                liveTesting = true
                scope.launch {
                    liveResult = assistant.testGeminiLiveConnection()
                    liveTesting = false
                }
            },
            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("gemini_live_ws_test_button"),
        ) {
            Text(if (liveTesting) "Testing Gemini Live WebSocket (9s)…" else "Test Gemini Live Voice Connection (9s)")
        }
        Text(
            "রিনের রিয়েল-টাইম ভয়েস ওয়েবসকেট (BidiGenerateContent) সংযোগ ৯ সেকেন্ডের মধ্যে যাচাই করতে এই বাটনে ট্যাপ করুন।",
            style = MaterialTheme.typography.bodySmall,
            color = Muted,
            modifier = Modifier.padding(top = 4.dp),
        )
        liveResult?.let { res ->
            Text(
                res.message,
                style = MaterialTheme.typography.bodySmall,
                color = if (res.ok) Accent else MaterialTheme.colorScheme.error,
                modifier = Modifier.padding(top = 4.dp),
            )
        }
    }

    Section("Coding Agent & Heavyweight AI Model") {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Icon(Icons.Filled.Code, contentDescription = null, tint = Accent)
            Text("Preferred Coding Agent Model", style = MaterialTheme.typography.titleMedium)
        }
        Text(
            "কোডিং, ডিবাগিং বা জটিল টেকনিক্যাল কাজের সময় রিন কোন শক্তিশালী এআই মডেল (যেমন Gemini Pro, GPT-4o, Claude বা Custom API) ব্যবহার করবে তা নির্বাচন করুন।",
            style = MaterialTheme.typography.bodySmall,
            color = Muted,
            modifier = Modifier.padding(top = 2.dp, bottom = 8.dp),
        )
        val codingModels = listOf("gemini-2.5-pro", "claude-sonnet-4-20250514", "gpt-4o", "o3-mini", "custom-api")
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            codingModels.forEach { m ->
                FilterChip(
                    selected = codingModel == m,
                    onClick = {
                        codingModel = m
                        assistant.codingAgentModel = m
                    },
                    label = { Text(m + if (codingModel == m) " ✓" else "") },
                )
            }
        }
    }

    Section("AI Engine & Custom API Provider") {
        val activeProvider = state.activeProvider
        var draftKey by remember(activeProvider) { mutableStateOf("") }
        var selectedModel by remember(activeProvider, state.activeModel) { mutableStateOf(state.activeModel) }
        var customBaseUrl by remember(activeProvider) { mutableStateOf(assistant.customApiBaseUrl) }
        var customModel by remember(activeProvider) { mutableStateOf(assistant.customApiModel) }
        var modelMenuOpen by remember { mutableStateOf(false) }
        var testing by remember { mutableStateOf(false) }
        var testFeedback by remember(activeProvider) { mutableStateOf<ConnectionTestResult?>(null) }

        Text(
            "মূল এআই প্রোভাইডার (Gemini, OpenAI, Claude বা আপনার নিজস্ব Custom API) নির্বাচন ও কনফিগার করুন।",
            style = MaterialTheme.typography.bodySmall,
            color = Muted,
            modifier = Modifier.padding(bottom = 8.dp),
        )

        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            AiProvider.entries.forEach { provider ->
                val isSelected = activeProvider == provider
                FilterChip(
                    selected = isSelected,
                    onClick = {
                        val nextModel = if (provider == AiProvider.CUSTOM) {
                            customModel.ifBlank { provider.defaultModel }
                        } else {
                            assistant.currentModelFor(provider)
                        }
                        selectedModel = nextModel
                        assistant.setProviderAndModel(provider, nextModel)
                    },
                    label = { Text(provider.displayName + if (isSelected) " ✓" else "") },
                )
            }
        }

        if (activeProvider == AiProvider.CUSTOM) {
            var customApiName by remember { mutableStateOf(assistant.customApiName) }
            var discoveredModels by remember { mutableStateOf<List<DiscoveredModel>>(emptyList()) }
            var discovering by remember { mutableStateOf(false) }
            var discoverStatus by remember { mutableStateOf<String?>(null) }
            var routeCategory by remember { mutableStateOf(TaskRouteCategory.AUTO) }
            var preferFreeOnly by remember { mutableStateOf(false) }

            Spacer(Modifier.height(8.dp))
            OutlinedTextField(
                value = customApiName,
                onValueChange = { customApiName = it; assistant.customApiName = it },
                label = { Text("Custom API Name (e.g., OpenRouter, Groq, DeepSeek)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("custom_api_name_input"),
            )
            Spacer(Modifier.height(8.dp))
            OutlinedTextField(
                value = customBaseUrl,
                onValueChange = { customBaseUrl = it; assistant.customApiBaseUrl = it },
                label = { Text("Custom OpenAI-Compatible Base URL") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("custom_base_url_input"),
            )
            Spacer(Modifier.height(8.dp))
            OutlinedTextField(
                value = customModel,
                onValueChange = {
                    customModel = it
                    selectedModel = it
                    assistant.customApiModel = it
                    assistant.setProviderAndModel(AiProvider.CUSTOM, it)
                },
                label = { Text("Custom Model ID") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("custom_model_input"),
            )
            Spacer(Modifier.height(8.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilledTonalButton(
                    enabled = !discovering,
                    onClick = {
                        discovering = true
                        discoverStatus = null
                        scope.launch {
                            val res = assistant.discoverCustomModels(customBaseUrl, draftKey)
                            res.fold(
                                onSuccess = { list ->
                                    discoveredModels = list
                                    val freeCount = list.count { it.isFreeVerified }
                                    discoverStatus = "Found ${list.size} models ($freeCount verified free in catalog)."
                                    AiProviderClient.selectBestModelForTask(list, routeCategory, preferFreeOnly)?.let { best ->
                                        customModel = best.id
                                        selectedModel = best.id
                                        assistant.customApiModel = best.id
                                        assistant.setProviderAndModel(AiProvider.CUSTOM, best.id)
                                    }
                                },
                                onFailure = { err ->
                                    discoverStatus = err.localizedMessage ?: "Failed to fetch /models catalog."
                                },
                            )
                            discovering = false
                        }
                    },
                    modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("discover_custom_models_button"),
                ) {
                    Text(if (discovering) "Discovering…" else "Discover Models")
                }
                FilterChip(
                    selected = preferFreeOnly,
                    onClick = {
                        preferFreeOnly = !preferFreeOnly
                        AiProviderClient.selectBestModelForTask(discoveredModels, routeCategory, preferFreeOnly)?.let { best ->
                            customModel = best.id
                            selectedModel = best.id
                            assistant.customApiModel = best.id
                            assistant.setProviderAndModel(AiProvider.CUSTOM, best.id)
                        }
                    },
                    label = { Text("Verified Free") },
                )
            }
            Text(
                "টাস্ক অনুযায়ী সেরা মডেল অটো সিলেক্ট করতে নিচের ক্যাটাগরি বেছে নিন (ক্যাটালগে প্রদত্ত তথ্যের বাইরে কোনো মডেলকে 'Free' বলা হয় না)।",
                style = MaterialTheme.typography.bodySmall,
                color = Muted,
                modifier = Modifier.padding(top = 4.dp, bottom = 6.dp),
            )
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                TaskRouteCategory.entries.forEach { cat ->
                    val chosen = routeCategory == cat
                    FilterChip(
                        selected = chosen,
                        onClick = {
                            routeCategory = cat
                            AiProviderClient.selectBestModelForTask(discoveredModels, cat, preferFreeOnly)?.let { best ->
                                customModel = best.id
                                selectedModel = best.id
                                assistant.customApiModel = best.id
                                assistant.setProviderAndModel(AiProvider.CUSTOM, best.id)
                            }
                        },
                        label = { Text(cat.label + if (chosen) " ✓" else "") },
                    )
                }
            }
            discoverStatus?.let { statusMsg ->
                Text(statusMsg, style = MaterialTheme.typography.bodySmall, color = Accent, modifier = Modifier.padding(top = 6.dp))
            }
            if (discoveredModels.isNotEmpty()) {
                val shown = (if (preferFreeOnly) discoveredModels.filter { it.isFreeVerified } else discoveredModels).take(12)
                Spacer(Modifier.height(6.dp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    shown.forEach { m ->
                        val active = customModel == m.id
                        val tag = if (m.isFreeVerified) " · FREE" else ""
                        FilterChip(
                            selected = active,
                            onClick = {
                                customModel = m.id
                                selectedModel = m.id
                                assistant.customApiModel = m.id
                                assistant.setProviderAndModel(AiProvider.CUSTOM, m.id)
                            },
                            label = { Text(m.id.substringAfterLast('/').take(24) + tag + if (active) " ✓" else "") },
                        )
                    }
                }
            }
        } else {
            InfoRow("Active Model (${activeProvider.displayName})", "$selectedModel · Active ✓") {
                Box {
                    TextButton(onClick = { modelMenuOpen = true }) { Text("Change") }
                    DropdownMenu(expanded = modelMenuOpen, onDismissRequest = { modelMenuOpen = false }) {
                        activeProvider.models.forEach { modelName ->
                            DropdownMenuItem(
                                text = { Text(if (modelName == selectedModel) "$modelName ✓" else modelName) },
                                onClick = {
                                    selectedModel = modelName
                                    assistant.setProviderAndModel(activeProvider, modelName)
                                    modelMenuOpen = false
                                },
                            )
                        }
                    }
                }
            }
        }

        if (activeProvider != AiProvider.GEMINI) {
            var showProviderKey by remember { mutableStateOf(false) }
            OutlinedTextField(
                value = draftKey,
                onValueChange = { draftKey = it },
                label = { Text("Enter ${activeProvider.keyLabel}") },
                singleLine = true,
                visualTransformation = if (showProviderKey) VisualTransformation.None else PasswordVisualTransformation(),
                trailingIcon = {
                    IconButton(onClick = { showProviderKey = !showProviderKey }) {
                        Icon(
                            imageVector = if (showProviderKey) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                            contentDescription = if (showProviderKey) "Hide key" else "Show key",
                        )
                    }
                },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                modifier = Modifier.fillMaxWidth().padding(top = 8.dp).testTag("ai_provider_key_input"),
            )
            Spacer(Modifier.height(8.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                    enabled = !testing && (draftKey.isNotBlank() || assistant.hasKeyFor(activeProvider)),
                    onClick = {
                        testing = true
                        scope.launch {
                            val effectiveModel = if (activeProvider == AiProvider.CUSTOM) customModel else selectedModel
                            testFeedback = assistant.testAiConnection(activeProvider, draftKey, effectiveModel, customBaseUrl)
                            testing = false
                        }
                    },
                    modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                ) { Text(if (testing) "Testing…" else "Test") }
                Button(
                    enabled = !testing && draftKey.isNotBlank(),
                    onClick = {
                        testing = true
                        scope.launch {
                            val effectiveModel = if (activeProvider == AiProvider.CUSTOM) customModel else selectedModel
                            val err = assistant.saveProviderKey(activeProvider, draftKey, effectiveModel, false, customBaseUrl)
                            testFeedback = if (err == null) {
                                draftKey = ""
                                ConnectionTestResult(true, "Saved securely ✓", 0L)
                            } else {
                                ConnectionTestResult(false, err, 0L)
                            }
                            testing = false
                        }
                    },
                    modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                ) { Text("Save Key") }
            }
            testFeedback?.let { res ->
                Text(
                    res.message,
                    style = MaterialTheme.typography.bodySmall,
                    color = if (res.ok) Accent else MaterialTheme.colorScheme.error,
                    modifier = Modifier.padding(top = 6.dp),
                )
            }
        }

        HorizontalDivider(Modifier.padding(vertical = 8.dp), color = MaterialTheme.colorScheme.outlineVariant)
        InfoRow(
            "API Telemetry",
            "${aiUsage.statusText} · Requests: ${aiUsage.totalRequests}" +
                (aiUsage.lastLatencyMs?.let { " · ${it}ms" } ?: ""),
        )
    }
}

@Composable
private fun GeminiSlotCard(
    slot: GeminiSlotInfo,
    onSave: suspend (String) -> String?,
    onTest: suspend (String?) -> ConnectionTestResult,
    onActivate: () -> Unit,
    onDelete: () -> Unit,
) {
    val glass = RinGlass
    val scope = rememberCoroutineScope()
    var expanded by remember(slot.index) { mutableStateOf(!slot.hasKey && slot.index == 0) }
    var draftKey by remember(slot.index) { mutableStateOf("") }
    var busy by remember(slot.index) { mutableStateOf(false) }
    var message by remember(slot.index) { mutableStateOf<Pair<Boolean, String>?>(null) }

    val badgeColor = when (slot.state) {
        GeminiSlotState.ACTIVE -> Accent
        GeminiSlotState.STANDBY -> glass.secondaryAccent
        GeminiSlotState.EXHAUSTED -> Warning
        GeminiSlotState.INVALID -> MaterialTheme.colorScheme.error
        GeminiSlotState.EMPTY -> Muted
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(glass.glassFillElevated, RoundedCornerShape(16.dp))
            .border(
                width = if (slot.state == GeminiSlotState.ACTIVE) 1.5.dp else 1.dp,
                color = if (slot.state == GeminiSlotState.ACTIVE) Accent.copy(alpha = 0.6f) else glass.glassBorder,
                shape = RoundedCornerShape(16.dp),
            )
            .padding(12.dp)
            .testTag("gemini_slot_card_${slot.index + 1}"),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().clickable { expanded = !expanded },
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Column(Modifier.weight(1f)) {
                Text("Gemini Key Slot ${slot.index + 1}", style = MaterialTheme.typography.titleMedium)
                Text(
                    if (slot.hasKey) slot.maskedKey else "Tap to configure Key #${slot.index + 1}",
                    style = MaterialTheme.typography.bodySmall,
                    color = Muted,
                )
            }
            Pill(text = slot.state.label, color = badgeColor, dot = slot.state == GeminiSlotState.ACTIVE)
            if (slot.hasKey) {
                IconButton(
                    onClick = { message = null; onDelete() },
                    modifier = Modifier.testTag("delete_slot_${slot.index + 1}"),
                ) {
                    Icon(Icons.Filled.Delete, contentDescription = "Remove key slot ${slot.index + 1}", tint = MaterialTheme.colorScheme.error)
                }
            }
        }

        if (expanded || !slot.hasKey) {
            var showSlotKey by remember(slot.index) { mutableStateOf(false) }
            Spacer(Modifier.height(8.dp))
            OutlinedTextField(
                value = draftKey,
                onValueChange = { draftKey = it; message = null },
                label = { Text(if (slot.hasKey) "Replace Slot ${slot.index + 1} Key" else "Paste Gemini API Key #${slot.index + 1}") },
                singleLine = true,
                visualTransformation = if (showSlotKey) VisualTransformation.None else PasswordVisualTransformation(),
                trailingIcon = {
                    IconButton(onClick = { showSlotKey = !showSlotKey }) {
                        Icon(
                            imageVector = if (showSlotKey) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                            contentDescription = if (showSlotKey) "Hide key" else "Show key",
                        )
                    }
                },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                modifier = Modifier.fillMaxWidth().testTag("gemini_slot_input_${slot.index + 1}"),
            )
            Spacer(Modifier.height(8.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                    enabled = !busy && (draftKey.isNotBlank() || slot.hasKey),
                    onClick = {
                        busy = true
                        scope.launch {
                            val res = onTest(draftKey.takeIf { it.isNotBlank() })
                            message = res.ok to res.message
                            busy = false
                        }
                    },
                    modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("test_slot_${slot.index + 1}"),
                ) { Text(if (busy) "Testing…" else "Test") }
                Button(
                    enabled = !busy && draftKey.isNotBlank(),
                    onClick = {
                        busy = true
                        scope.launch {
                            val err = onSave(draftKey)
                            if (err == null) {
                                message = true to "Slot ${slot.index + 1} saved & verified ✓"
                                draftKey = ""
                            } else {
                                message = false to err
                            }
                            busy = false
                        }
                    },
                    modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("save_slot_${slot.index + 1}"),
                ) { Text("Save") }
                if (slot.hasKey && slot.state != GeminiSlotState.ACTIVE) {
                    FilledTonalButton(
                        enabled = !busy,
                        onClick = { onActivate(); message = true to "Switched to Slot ${slot.index + 1} ✓" },
                        modifier = Modifier.heightIn(min = 48.dp).testTag("use_slot_${slot.index + 1}"),
                        colors = ButtonDefaults.filledTonalButtonColors(containerColor = Accent.copy(alpha = 0.2f), contentColor = Accent),
                    ) {
                        Icon(Icons.Filled.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.padding(horizontal = 2.dp))
                        Text("Use")
                    }
                }
            }
            message?.let { (ok, text) ->
                Text(
                    text = text,
                    style = MaterialTheme.typography.bodySmall,
                    color = if (ok) Accent else MaterialTheme.colorScheme.error,
                    modifier = Modifier.padding(top = 6.dp),
                )
            }
        }
    }
}
