package app.shilex.android.ui

import android.content.Intent
import android.provider.Settings as AndroidSettings
import app.shilex.android.Branding
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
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
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.LifecycleResumeEffect
import app.shilex.android.data.Settings
import app.shilex.android.notify.NotificationWatch

/** Settings → Notification briefing: access, "What did I miss?", incoming announcements, and which apps the phone reads. */
@Composable
fun BriefingSection() {
    val context = LocalContext.current
    val settings = remember { Settings(context) }
    var on by remember { mutableStateOf(settings.briefingOn) }
    var access by remember { mutableStateOf(NotificationWatch.allowed(context)) }
    var apps by remember { mutableStateOf(settings.briefingApps) }
    var priority by remember { mutableStateOf(settings.briefingPriority) }
    LifecycleResumeEffect(Unit) {
        access = NotificationWatch.allowed(context)
        onPauseOrDispose { }
    }
    Section("Notification briefing") {
        Text(
            "Say \"What did I miss?\" to hear your new notifications and which ones need you.",
            style = MaterialTheme.typography.bodySmall,
            color = Muted,
        )
        InfoRow(
            "Notification access",
            if (access) {
                "Allowed. Notifications stay on this phone. OTPs and codes are always hidden."
            } else {
                "Off. Tap Open, pick ${Branding.ASSISTANT_NAME}, then Allow."
            },
        ) {
            TextButton(onClick = {
                context.startActivity(Intent(AndroidSettings.ACTION_NOTIFICATION_LISTENER_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            }) { Text(if (access) "Change" else "Open") }
        }
        SwitchRow(
            "Read notifications out loud",
            "For the apps you tick below, the phone reads out who sent it and what it says. " +
                "OTPs and bank alerts are never read. On a locked phone you only hear how many.",
            on,
        ) {
            on = it
            settings.briefingOn = it
        }
        InfoRow(
            "Tell me new messages",
            "Say \"watch my messages\" and ${Branding.ASSISTANT_NAME} tells you each new message or call. " +
                "It never sends a reply until you say yes.",
        )
        // Apps that have notifications now, plus any already chosen. System parts ("Android System",
        // "shell", "Permission controller") have no icon in the app drawer, so they're left out.
        val pm = context.packageManager
        val seen = (NotificationWatch.showing().map { it.packageName to it.app } + apps.map { it to it }).distinctBy { it.first }
            .filter { it.first != context.packageName && (it.first in apps || pm.getLaunchIntentForPackage(it.first) != null) }
            .sortedBy { it.second.lowercase() }
        if (seen.isEmpty()) InfoRow("Apps", "Apps show up here after they send a notification.")
        seen.forEach { (pkg, name) ->
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = pkg in apps, onCheckedChange = { c ->
                        apps = if (c) apps + pkg else apps - pkg
                        settings.briefingApps = apps
                    })
                    Text(if (name == pkg) pkg.substringAfterLast('.') else name)
                }
                FilterChip(selected = pkg in priority, onClick = {
                    priority = if (pkg in priority) priority - pkg else priority + pkg
                    settings.briefingPriority = priority
                }, label = { Text("Read first") })
            }
        }
    }
}
