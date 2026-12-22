package app.shilex.android.power

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BatterySaver
import androidx.compose.material.icons.filled.Bedtime
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.FlightTakeoff
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.Mosque
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.SportsEsports
import androidx.compose.material.icons.filled.WbSunny
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.shilex.android.ui.Muted
import app.shilex.android.ui.RinGlass
import kotlinx.coroutines.launch

private data class VoiceGuideItem(
    val title: String,
    val command: String,
    val exampleBn: String,
)

@Composable
internal fun PowerMacrosTab(
    engine: DeviceControlEngine,
    onStatus: (String) -> Unit,
    onSpeakText: (String) -> Unit,
    onRunVoiceCommand: (String) -> Unit,
) {
    val glass = RinGlass
    val scope = rememberCoroutineScope()
    var runningMacro by remember { mutableStateOf<MacroScenario?>(null) }
    var currentStep by remember { mutableStateOf("") }

    fun iconFor(macro: MacroScenario): ImageVector = when (macro) {
        MacroScenario.MORNING -> Icons.Filled.WbSunny
        MacroScenario.FOCUS -> Icons.Filled.MenuBook
        MacroScenario.GAMING -> Icons.Filled.SportsEsports
        MacroScenario.DRIVING -> Icons.Filled.DirectionsCar
        MacroScenario.SLEEP -> Icons.Filled.Bedtime
        MacroScenario.BATTERY_SAVER -> Icons.Filled.BatterySaver
        MacroScenario.MOSQUE_MEETING -> Icons.Filled.Mosque
        MacroScenario.TRAVEL -> Icons.Filled.FlightTakeoff
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        if (runningMacro != null) {
            PowerSectionCard(title = "Running: ${runningMacro?.title}") {
                LinearProgressIndicator(
                    modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(3.dp)),
                    color = glass.accent,
                    trackColor = glass.glassBorder,
                )
                Text(currentStep, style = MaterialTheme.typography.bodySmall, color = glass.accent)
            }
        }

        PowerSectionCard(title = "One-Tap A-to-Z Macro Scenarios") {
            MacroScenario.entries.chunked(2).forEach { pair ->
                Row(
                    modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    pair.forEach { macro ->
                        val shape = RoundedCornerShape(16.dp)
                        val active = runningMacro == macro
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 106.dp)
                                .clip(shape)
                                .background(
                                    if (active) Brush.linearGradient(listOf(glass.accent.copy(alpha = 0.25f), glass.secondaryAccent.copy(alpha = 0.2f)))
                                    else Brush.linearGradient(listOf(glass.glassFill, glass.glassFill)),
                                    shape,
                                )
                                .border(1.dp, if (active) glass.accent else glass.glassBorder, shape)
                                .clickable(enabled = runningMacro == null) {
                                    runningMacro = macro
                                    scope.launch {
                                        val result = engine.executeMacro(macro) { step -> currentStep = step }
                                        runningMacro = null
                                        currentStep = ""
                                        onStatus(result)
                                        onSpeakText(result)
                                    }
                                }
                                .padding(12.dp)
                                .testTag("macro_${macro.id}"),
                            verticalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Icon(iconFor(macro), contentDescription = null, tint = glass.accent, modifier = Modifier.size(22.dp))
                                Text(macro.titleBn, style = MaterialTheme.typography.labelSmall, color = Muted, maxLines = 1)
                            }
                            Column {
                                Text(macro.title, style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold), color = MaterialTheme.colorScheme.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(macro.subtitle, style = MaterialTheme.typography.bodySmall, color = Muted, maxLines = 2, overflow = TextOverflow.Ellipsis)
                            }
                        }
                    }
                }
            }
        }

        // Voice Command Cheat-Sheet with Instant Run
        val guide = listOf(
            VoiceGuideItem("Flashlight ON", "turn on torch", "টর্চ অন করো"),
            VoiceGuideItem("Flashlight OFF", "turn off torch", "টর্চ অফ করো"),
            VoiceGuideItem("Battery Check", "battery", "ব্যাটারি কত"),
            VoiceGuideItem("Wi-Fi Panel", "wifi settings", "ওয়াইফাই খোলো"),
            VoiceGuideItem("Bluetooth Panel", "bluetooth settings", "ব্লুটুথ খোলো"),
            VoiceGuideItem("Hotspot Panel", "hotspot settings", "হটস্পট খোলো"),
            VoiceGuideItem("Airplane Mode", "airplane mode", "ফ্লাইট মোড"),
            VoiceGuideItem("Battery Saver", "battery saver", "ব্যাটারি সেভার"),
            VoiceGuideItem("Location / GPS", "location settings", "লোকেশন খোলো"),
            VoiceGuideItem("Vibrate Mode", "vibrate mode", "ভাইব্রেট মোড"),
            VoiceGuideItem("Normal Ring", "normal mode", "নরমাল মোড"),
            VoiceGuideItem("Brightness 80%", "brightness 80", "ব্রাইটনেস ৮০"),
            VoiceGuideItem("Volume 60%", "volume 60", "ভলিউম ৬০"),
            VoiceGuideItem("Storage & RAM", "storage info", "স্টোরেজ কত"),
            VoiceGuideItem("Focus Mode", "focus mode", "ফোকাস মোড"),
            VoiceGuideItem("Sleep Mode", "sleep mode", "স্লিপ মোড"),
            VoiceGuideItem("Mosque / Meeting", "mosque mode", "মসজিদ মোড"),
            VoiceGuideItem("Open Maps Hospital", "nearby hospital", "কাছের হাসপাতাল"),
            VoiceGuideItem("Open Maps Mosque", "nearby mosque", "কাছের মসজিদ"),
            VoiceGuideItem("Read Clipboard", "read clipboard", "ক্লিপবোর্ড পড়ো"),
            VoiceGuideItem("Current Time", "what time is it", "এখন কয়টা বাজে"),
            VoiceGuideItem("Current Date", "what date is it", "আজকে কত তারিখ"),
            VoiceGuideItem("Set 5 min Timer", "set timer 5 minutes", "৫ মিনিটের টাইমার"),
            VoiceGuideItem("Play / Pause Music", "pause music", "গান থামাও"),
        )

        PowerSectionCard(title = "Voice & Text Commands (${guide.size} Instant)") {
            guide.forEach { item ->
                val shape = RoundedCornerShape(12.dp)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 52.dp)
                        .clip(shape)
                        .background(glass.glassFill, shape)
                        .border(1.dp, glass.glassBorder, shape)
                        .clickable { onRunVoiceCommand(item.command) }
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(item.title, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurface)
                        Text("\"${item.command}\" · ${item.exampleBn}", style = MaterialTheme.typography.bodySmall, color = Muted, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    Icon(Icons.Filled.PlayArrow, contentDescription = "Run ${item.title}", tint = glass.accent, modifier = Modifier.size(22.dp))
                }
                Spacer(Modifier.height(4.dp))
            }
        }
        Spacer(Modifier.height(16.dp))
    }
}
