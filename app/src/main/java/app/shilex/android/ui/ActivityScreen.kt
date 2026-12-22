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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import app.shilex.android.local.ActivityLog
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** Activity & Productivity Updates screen showing completed tasks, interactions, and recent actions. */
@Composable
fun ActivityScreen(
    entries: List<ActivityLog.Entry>,
    onClear: () -> Unit,
    productivityTrackingEnabled: Boolean = true,
    tasksCompletedCount: Int = 0,
    interactionCount: Int = 1,
    learnedActionsCount: Int = 0,
    @Suppress("UNUSED_PARAMETER") quiet: Boolean = false,
) {
    Box(
        Modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter,
    ) {
        Column(Modifier.fillMaxSize().widthIn(max = 680.dp).padding(horizontal = 18.dp)) {
            Row(Modifier.fillMaxWidth().padding(top = 12.dp, bottom = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("Updates & Productivity", style = MaterialTheme.typography.headlineSmall, modifier = Modifier.weight(1f))
                if (entries.isNotEmpty()) TextButton(onClick = onClear) { Text("Clear") }
            }
            Text(
                "Real-time actions, device telemetry, and productivity milestones.",
                style = MaterialTheme.typography.bodySmall,
                color = Muted,
                modifier = Modifier.padding(bottom = 10.dp),
            )

            if (productivityTrackingEnabled) {
                GlassCard(elevated = true) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Column(horizontalAlignment = Alignment.Start) {
                            Text("Tasks Done", style = MaterialTheme.typography.labelMedium, color = Muted)
                            Text("$tasksCompletedCount", style = MaterialTheme.typography.headlineSmall, color = Accent)
                        }
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text("Interactions", style = MaterialTheme.typography.labelMedium, color = Muted)
                            Text("$interactionCount", style = MaterialTheme.typography.headlineSmall)
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text("Taught Actions", style = MaterialTheme.typography.labelMedium, color = Muted)
                            Text("$learnedActionsCount", style = MaterialTheme.typography.headlineSmall)
                        }
                    }
                }
                Spacer(Modifier.height(10.dp))
            }

            if (entries.isEmpty()) {
                GlassCard {
                    Text("No recent events yet. Commands and AI actions you run appear here.", style = MaterialTheme.typography.bodyMedium, color = Muted)
                }
            } else {
                GlassCard {
                    LazyColumn(Modifier.weight(1f, fill = false)) {
                        items(entries, key = { it.at.toString() + it.what }) { entry ->
                            ActivityRow(entry)
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun ActivityRow(entry: ActivityLog.Entry) {
    Row(Modifier.fillMaxWidth().padding(vertical = 10.dp, horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(entry.what, style = MaterialTheme.typography.titleMedium)
            Text(entry.result, style = MaterialTheme.typography.bodySmall, color = Muted)
        }
        Spacer(Modifier.width(8.dp))
        Column(horizontalAlignment = Alignment.End) {
            Pill(if (entry.local) "On phone" else "AI", if (entry.local) Accent else Warning, dot = false)
            Text(
                SimpleDateFormat("h:mm a", Locale.ENGLISH).format(Date(entry.at)),
                style = MaterialTheme.typography.bodySmall,
                color = Muted,
                modifier = Modifier.padding(top = 4.dp),
            )
        }
    }
}
