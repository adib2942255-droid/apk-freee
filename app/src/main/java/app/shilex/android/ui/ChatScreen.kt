package app.shilex.android.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import app.shilex.android.assistant.Emotion
import app.shilex.android.assistant.Line
import app.shilex.android.assistant.PersonalityMode
import app.shilex.android.assistant.UiState

/** Dedicated clean English-interface Chat Screen supporting Bengali, Banglish, and English messages. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ChatScreen(
    aiName: String,
    personality: PersonalityMode,
    emotion: Emotion,
    state: UiState,
    onClearConversation: () -> Unit,
    onSendStarter: (String) -> Unit,
    onSpeakLine: (String) -> Unit,
) {
    val glass = RinGlass
    val listState = rememberLazyListState()
    LaunchedEffect(state.lines.size, state.lines.lastOrNull()?.text) {
        if (state.lines.isNotEmpty()) listState.animateScrollToItem(state.lines.lastIndex)
    }

    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        Column(
            Modifier
                .fillMaxSize()
                .widthIn(max = 680.dp)
                .padding(horizontal = 18.dp),
        ) {
            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(top = 12.dp, bottom = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Text("$aiName · Chat", style = MaterialTheme.typography.headlineSmall)
                    Text(
                        "${personality.label} · ${emotion.label}",
                        style = MaterialTheme.typography.bodySmall,
                        color = Accent,
                    )
                }
                if (state.lines.isNotEmpty()) {
                    IconButton(
                        onClick = onClearConversation,
                        modifier = Modifier.testTag("clear_conversation_button"),
                    ) {
                        Icon(Icons.Filled.DeleteSweep, contentDescription = "Clear conversation", tint = Muted)
                    }
                }
            }

            if (state.lines.isEmpty()) {
                GlassCard(modifier = Modifier.padding(top = 8.dp), elevated = true) {
                    Text(
                        "Assalamu Alaikum! I am $aiName. Type or speak naturally in Bengali, Banglish, or English.",
                        style = MaterialTheme.typography.bodyLarge,
                    )
                    Spacer(Modifier.height(10.dp))
                    Text("Quick Starters:", style = MaterialTheme.typography.labelMedium, color = Muted)
                    Spacer(Modifier.height(8.dp))
                    val starters = if (personality == PersonalityMode.GIRLFRIEND_MODE || personality == PersonalityMode.BOYFRIEND_MODE) {
                        listOf(
                            "How are you today?",
                            "কেমন আছো জান?",
                            "I missed you today",
                            "Write a Kotlin coroutine helper",
                            "Open YouTube",
                        )
                    } else {
                        listOf(
                            "How are you?",
                            "What is the weather today?",
                            "Open YouTube",
                            "Write a Python script",
                        )
                    }
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        starters.forEach { starter ->
                            FilterChip(
                                selected = false,
                                onClick = { onSendStarter(starter) },
                                label = { Text(starter) },
                            )
                        }
                    }
                }
                Spacer(Modifier.weight(1f))
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxWidth().weight(1f),
                    state = listState,
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    items(state.lines, key = { it.id }) { line ->
                        ChatBubble(line = line, glass = glass, onSpeakLine = onSpeakLine)
                    }
                }
            }

            Box(Modifier.fillMaxWidth().padding(vertical = 10.dp)) {
                TypeField(Modifier.fillMaxWidth())
            }
        }
    }
}

@Composable
private fun ChatBubble(
    line: Line,
    glass: RinGlassTokens,
    onSpeakLine: (String) -> Unit,
) {
    Box(
        Modifier.fillMaxWidth(),
        contentAlignment = if (line.fromUser) Alignment.CenterEnd else Alignment.CenterStart,
    ) {
        val bubbleShape = RoundedCornerShape(
            topStart = 18.dp,
            topEnd = 18.dp,
            bottomStart = if (line.fromUser) 18.dp else 4.dp,
            bottomEnd = if (line.fromUser) 4.dp else 18.dp,
        )
        val bgBrush = if (line.fromUser) {
            Brush.linearGradient(listOf(glass.accent, glass.secondaryAccent))
        } else {
            Brush.linearGradient(listOf(glass.glassFillElevated, glass.glassFill))
        }
        Row(
            modifier = Modifier
                .widthIn(max = 520.dp)
                .clip(bubbleShape)
                .background(bgBrush, bubbleShape)
                .border(1.dp, if (line.fromUser) Color.Transparent else glass.glassBorder, bubbleShape)
                .padding(start = 14.dp, top = 10.dp, bottom = 10.dp, end = if (line.fromUser) 14.dp else 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Text(
                text = line.text,
                style = MaterialTheme.typography.bodyMedium,
                color = if (line.fromUser) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f, fill = false),
            )
            if (!line.fromUser) {
                IconButton(
                    onClick = { onSpeakLine(line.text) },
                    modifier = Modifier.heightIn(min = 48.dp),
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.VolumeUp,
                        contentDescription = "Speak reply",
                        tint = glass.accent,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
        }
    }
}
