package app.shilex.android.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import app.shilex.android.memory.MemoryRules
import app.shilex.android.memory.MemoryStore

private class Command(val title: String, val examples: String)

private val LOCAL = listOf(
    Command("Open Apps (বাংলা ও English)", "\"RIN, open YouTube\" · \"RIN, open Settings\" · \"RIN, open Chrome\" · \"ইউটিউব খোলো\""),
    Command("Device Navigation", "\"RIN, scroll down\" · \"RIN, go back\" · \"Go home\" · \"নিচে যাও\""),
    Command("Web Search", "\"RIN, search for Dhaka weather\" · \"বাংলাদেশ ক্রিকেট খুঁজো\""),
    Command("Volume & Media", "\"Volume 40 percent\" · \"Music pause\" · \"Next song\""),
    Command("Flashlight, Time & Battery", "\"Torch on\" · \"Battery\" · \"Time\" · \"5 minute timer\""),
    Command("Identity & Creator", "\"তোমাকে কে তৈরি করেছে?\" · \"Who is your developer?\" · \"Who are you?\""),
)

private val TASKS = listOf(
    Command(
        "WhatsApp & Messages",
        "Prepares messages for confirmation before sending. Sensitive taps always pause for your Allow tap.",
    ),
    Command(
        "Calls",
        "\"Call Mom\" — opens the dialer with the contact ready for you to tap Call.",
    ),
)

private val CLOUD = listOf(
    Command("Natural Conversation (বাংলা / English)", "Friendly, Professional, or Casual companion replies via Google Gemini, OpenAI, or Claude."),
    Command("Screen Reading & Multi-Step Tasks", "\"What's on my screen?\" · Multi-step app interactions (with Accessibility enabled)."),
    Command("Reminders & Briefing", "\"Remind me at 5 PM\" · \"What did I miss?\""),
)

@Composable
fun AutomationsScreen() {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        Column(
            Modifier
                .fillMaxSize()
                .widthIn(max = 680.dp)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 18.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp),
        ) {
            Column(Modifier.padding(top = 12.dp)) {
                Text("Commands & Automations", style = MaterialTheme.typography.headlineSmall)
                Text(
                    "Tap the mic or type in Bengali or English. Device commands execute immediately.",
                    style = MaterialTheme.typography.bodySmall,
                    color = Muted,
                    modifier = Modifier.padding(top = 4.dp),
                )
            }
            Routines()
            Group("On This Phone", "Works locally on your device without any API key.", Accent, "Local", LOCAL)
            Group("Confirm Before Action", "Sensitive actions wait for your explicit confirmation.", Warning, "Safe", TASKS)
            Group("With AI Provider", "Uses your configured Gemini, OpenAI, or Claude key.", Accent, "AI", CLOUD)
            Spacer(Modifier.height(12.dp))
        }
    }
}

@Composable
private fun Routines() {
    val context = LocalContext.current
    val store = remember { MemoryStore(context) }
    var routines by remember { mutableStateOf(store.routines()) }
    LifecycleResumeEffect(Unit) {
        routines = store.routines()
        onPauseOrDispose { }
    }
    Section("Routines") {
        Text(
            "Say a routine's name to run its steps in sequence.",
            style = MaterialTheme.typography.bodySmall,
            color = Muted,
            modifier = Modifier.padding(top = 2.dp, bottom = 6.dp),
        )
        routines.forEach { r ->
            InfoRow(r.name, r.steps.joinToString(" · ")) {
                if (r !== MemoryRules.GOOD_MORNING) {
                    TextButton(onClick = { store.deleteRoutine(r.name).also { routines = store.routines() } }) { Text("Delete") }
                }
            }
        }
    }
}

@Composable
private fun Group(title: String, detail: String, color: Color, badge: String, commands: List<Command>) {
    Section(null) {
        Row(Modifier.fillMaxWidth().padding(top = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(title, style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
            Pill(badge, color)
        }
        Text(detail, style = MaterialTheme.typography.bodySmall, color = Muted, modifier = Modifier.padding(top = 2.dp, bottom = 6.dp))
        commands.forEach { InfoRow(it.title, it.examples) }
    }
}
