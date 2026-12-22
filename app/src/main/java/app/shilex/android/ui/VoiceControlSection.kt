package app.shilex.android.ui

import app.shilex.android.Branding
import android.content.Intent
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import app.shilex.android.data.Settings

/** Settings → Voice control: one example, the follow-up time, opening by button, and the phone's speech service. */
@Composable
fun VoiceControlSection() {
    val context = LocalContext.current
    val settings = remember { Settings(context) }
    var networkOn by remember { mutableStateOf(settings.networkSpeech) }
    var openOn by remember { mutableStateOf(settings.listenOnOpen) }
    var continuousOn by remember { mutableStateOf(settings.continuousListening) }
    val sideKey = remember { Intent(SIDE_KEY_SETTINGS).takeIf { it.resolveActivity(context.packageManager) != null } }
    Section("Voice control") {
        SwitchRow(
            "Continuous Hands-Free Mic (Always Listen)",
            if (continuousOn) {
                "Active: RIN keeps listening in foreground & background until you tap Stop or say \"RIN off\"."
            } else {
                "Off: Mic pauses after the follow-up timeout below."
            },
            continuousOn,
            testTag = "continuous_listening_switch",
        ) {
            continuousOn = it
            settings.continuousListening = it
            if (it) settings.listenSeconds = 0
        }
        InfoRow("Phone commands", "Tap the mic and say \"Open YouTube.\"")
        ListenTimeRow()
        SwitchRow(
            "Listen as soon as it opens",
            "${Branding.ASSISTANT_NAME} starts listening when you open it, so one button press is enough.",
            openOn,
        ) {
            openOn = it
            settings.listenOnOpen = it
        }
        InfoRow(
            "Open with the power button",
            if (sideKey != null) {
                "Side key → Double press → Open app → ${Branding.ASSISTANT_NAME}. Then turn on the switch above."
            } else {
                "Make ${Branding.ASSISTANT_NAME} your assistant app. Then holding the power button (or Home) opens it and it listens."
            },
        ) {
            TextButton(onClick = {
                val intent = sideKey ?: Intent(android.provider.Settings.ACTION_MANAGE_DEFAULT_APPS_SETTINGS)
                runCatching { context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
            }) { Text("Set up") }
        }
        SwitchRow(
            "Phone's speech engine",
            "Try this if ${Branding.ASSISTANT_NAME} often mishears you. Your commands may then go to Google (or your phone maker) to be understood.",
            networkOn,
        ) {
            networkOn = it
            settings.networkSpeech = it
        }
    }
}

/** Samsung's Settings → Advanced features → Side key. Other phones don't have it. */
private const val SIDE_KEY_SETTINGS = "com.samsung.android.intent.action.SIDE_KEY_SETTINGS"
