package app.shilex.android.ui

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.shilex.android.Branding
import app.shilex.android.assistant.AssistantViewModel
import app.shilex.android.assistant.Emotion
import app.shilex.android.assistant.Phase

private enum class Step { Welcome, Performance, Key, LocalCloud, Mic, Control, Done }

/**
 * First-run setup for RIN AI (RUN RIN): welcome, optional AI key, privacy architecture,
 * microphone, and optional Accessibility phone control.
 */
@Composable
fun Onboarding(assistant: AssistantViewModel, hasKey: Boolean, onFinished: () -> Unit) {
    var index by rememberSaveable { mutableIntStateOf(if (assistant.onboarded) Step.Key.ordinal else 0) }
    val step = Step.entries[index]
    val next: () -> Unit = { if (index < Step.entries.lastIndex) index++ else onFinished() }

    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        Column(Modifier.fillMaxSize().widthIn(max = 620.dp).padding(horizontal = 24.dp)) {
            Progress(index, Modifier.padding(top = 20.dp, bottom = 8.dp))
            AnimatedContent(step, label = "step", modifier = Modifier.weight(1f)) { shown ->
                Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(top = 24.dp)) {
                    when (shown) {
                        Step.Welcome -> Page(
                            "${Branding.APP_NAME} · ${Branding.APP_TAGLINE}",
                            "আসসালামু আলাইকুম! আমি ${Branding.ASSISTANT_NAME}, বাংলা ও ইংরেজি ভয়েস অ্যাসিস্ট্যান্ট।",
                        ) {
                            Box(Modifier.fillMaxWidth().padding(vertical = 24.dp), contentAlignment = Alignment.Center) {
                                RinCharacter(Phase.Listening, Emotion.FRIENDLY, Modifier.size(180.dp))
                            }
                            Primary("Get started", next)
                        }
                        Step.Performance -> {
                            val selectedProfile by assistant.devicePerformanceProfile.collectAsStateWithLifecycle()
                            Page(
                                "Device Performance Profile",
                                "আপনার ফোনের গতি ও ব্যাটারি অনুযায়ী সেরা পারফরম্যান্স বেছে নিন। পরে Settings থেকে বদলাতে পারবেন।",
                            ) {
                                DevicePerformanceSelector(
                                    selected = selectedProfile,
                                    report = assistant.hardwareReport,
                                    onSelect = { assistant.setDevicePerformanceProfile(it) },
                                )
                                Spacer(Modifier.height(20.dp))
                                Primary("Continue", next)
                            }
                        }
                        Step.Key -> Page(
                            "Connect AI Provider (Optional)",
                            "${Branding.APP_NAME} supports Google Gemini, OpenAI, and Anthropic Claude with your own encrypted API key. Device commands work even without a key.",
                        ) {
                            if (hasKey) {
                                Text("Your AI provider key is saved securely.", color = Accent, style = MaterialTheme.typography.titleMedium)
                                Spacer(Modifier.height(16.dp))
                                Primary("Continue", next)
                            } else {
                                KeyForm(onSave = { key -> assistant.saveKey(key).also { if (it == null) next() } })
                                TextButton(
                                    onClick = {
                                        if (assistant.addingKey) {
                                            assistant.addingKey = false
                                        } else {
                                            next()
                                        }
                                    },
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Text("Continue without a key (local commands only)")
                                }
                            }
                        }
                        Step.LocalCloud -> Page(
                            "Privacy & Smart Execution",
                            "Device commands stay on your phone. AI questions go only to your chosen provider.",
                        ) {
                            Section(null) {
                                InfoRow("On this phone", "Open apps, scroll, back/home, torch, volume, battery, alarms, and reminders.") {
                                    Pill("Local", Accent)
                                }
                                InfoRow("With AI Provider", "Natural Bengali & English conversation via Google Gemini, OpenAI, or Claude.") {
                                    Pill("AI", Warning)
                                }
                            }
                            Spacer(Modifier.height(24.dp))
                            Primary("Continue", next)
                        }
                        Step.Mic -> MicStep(next)
                        Step.Control -> Page(
                            "Phone control (optional)",
                            "Allows ${Branding.ASSISTANT_NAME} to open apps, scroll, tap buttons, and navigate when you grant Accessibility permission. No floating watermarks are shown.",
                        ) {
                            ControlCard(showWhenOn = true)
                            Spacer(Modifier.height(24.dp))
                            Primary("Continue", next)
                            TextButton(onClick = next, modifier = Modifier.fillMaxWidth()) { Text("Skip for now") }
                        }
                        Step.Done -> Page(
                            "You're set",
                            "Tap the mic or type anytime. All voice, personality, emotion, and AI settings can be customized in Settings.",
                        ) {
                            Spacer(Modifier.height(16.dp))
                            Primary("Start ${Branding.APP_NAME}", onFinished)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MicStep(next: () -> Unit) {
    var allowed by remember { mutableStateOf(false) }
    val ask = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { allowed = it }
    val already = micAllowed()
    Page("Microphone", "Needed so ${Branding.ASSISTANT_NAME} can listen when you tap the mic.") {
        if (already || allowed) {
            Text("Microphone allowed.", color = Accent, style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(16.dp))
            Primary("Continue", next)
        } else {
            Primary("Allow microphone") { ask.launch(Manifest.permission.RECORD_AUDIO) }
            TextButton(onClick = next, modifier = Modifier.fillMaxWidth()) { Text("Not now") }
        }
    }
}

@Composable
private fun micAllowed(): Boolean =
    ContextCompat.checkSelfPermission(LocalContext.current, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED

@Composable
private fun Page(title: String, detail: String, content: @Composable ColumnScope.() -> Unit) {
    Text(title, style = MaterialTheme.typography.displaySmall)
    Text(detail, style = MaterialTheme.typography.bodyLarge, color = Muted, modifier = Modifier.padding(top = 8.dp, bottom = 24.dp))
    Column(content = content)
}

@Composable
private fun Primary(label: String, onClick: () -> Unit) {
    Button(onClick = onClick, modifier = Modifier.fillMaxWidth().height(52.dp)) { Text(label) }
}

@Composable
private fun Progress(index: Int, modifier: Modifier) {
    Row(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Step.entries.forEach {
            Box(
                Modifier
                    .weight(1f)
                    .height(4.dp)
                    .background(if (it.ordinal <= index) Accent else MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(2.dp)),
            )
        }
    }
}
