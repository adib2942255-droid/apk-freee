package app.shilex.android.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import app.shilex.android.Branding
import app.shilex.android.data.Settings as AppSettings

/** One choice from a short list, as a settings row with a menu. */
@Composable
fun <T> ChoiceRow(title: String, detail: String, choices: List<Pair<T, String>>, current: T, onChange: (T) -> Unit) {
    var open by remember { mutableStateOf(false) }
    var value by remember { mutableStateOf(current) }
    InfoRow(title, detail) {
        Box {
            TextButton(onClick = { open = true }) { Text(choices.firstOrNull { it.first == value }?.second?.substringBefore(" (") ?: "") }
            DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
                choices.forEach { (choice, label) ->
                    DropdownMenuItem(text = { Text(label) }, onClick = {
                        value = choice
                        onChange(choice)
                        open = false
                    })
                }
            }
        }
    }
}

/** Settings rows: Gemini Live voice selector (female default). */
@Composable
fun VoiceRows() {
    val context = LocalContext.current
    val prefs = remember { AppSettings(context) }
    ChoiceRow(
        "${Branding.ASSISTANT_NAME}'s voice",
        "Female voice is default. Applies to Gemini Live responses.",
        GEMINI_VOICES,
        prefs.voice.takeIf { v -> GEMINI_VOICES.any { it.first == v } } ?: AppSettings.DEFAULT_FEMALE_GEMINI_VOICE,
    ) { prefs.voice = it }
}

/** Gemini Live's built-in voices. */
private val GEMINI_VOICES = listOf(
    "Aoede" to "Aoede (female, easy-going default)",
    "Kore" to "Kore (female, firm)",
    "Leda" to "Leda (female, young)",
    "Zephyr" to "Zephyr (female, bright)",
    "Puck" to "Puck (male, upbeat)",
    "Charon" to "Charon (male, calm)",
    "Fenrir" to "Fenrir (male, lively)",
    "Orus" to "Orus (male, firm)",
)
