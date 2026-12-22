package app.shilex.android.ui

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.LifecycleResumeEffect
import app.shilex.android.Branding
import app.shilex.android.control.ControlService

/**
 * Asks the user to switch on phone control (Accessibility), with the prominent disclosure
 * Google requires and the "restricted settings" step sideloaded apps need on Android 13+.
 */
@Composable
fun ControlCard(modifier: Modifier = Modifier, showWhenOn: Boolean = false) {
    val context = LocalContext.current
    var enabled by remember { mutableStateOf(controlEnabled(context)) }
    LifecycleResumeEffect(Unit) {
        enabled = controlEnabled(context)
        onPauseOrDispose { }
    }
    if (enabled) {
        if (showWhenOn) {
            InfoRow(
                "Phone Control (Accessibility) ✓",
                "Connected & Active. RIN can open apps, scroll, type, and interact when you ask.",
            ) {
                TextButton(onClick = { openAccessibility(context) }) { Text("Settings") }
            }
        }
        return
    }

    Column(
        modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f), RoundedCornerShape(16.dp))
            .padding(14.dp),
    ) {
        Text("Phone Control (Accessibility) is Off", color = Warning, fontSize = 15.sp)
        Text(
            if (com.example.BuildConfig.AI_SCREEN_CONTROL) {
                "মোবাইল থেকে Accessibility চালু করতে ২টি সহজ ধাপ অনুসরণ করুন:\n" +
                    "১) নিচের \"1. App Info\" বাটনে ট্যাপ করে উপরে ডানদিকে ⋮ মেনু থেকে \"Allow restricted settings\" চালু করুন (Android 13+ এর জন্য)।\n" +
                    "২) এরপর \"2. Accessibility\" বাটনে গিয়ে Installed / Downloaded Apps → ${Branding.APP_NAME} অন করুন।"
            } else {
                "${Branding.ASSISTANT_NAME} uses Android's Accessibility service so you can navigate by voice. Tap below to open App Info / Accessibility settings."
            },
            color = Muted,
            fontSize = 13.sp,
            modifier = Modifier.padding(vertical = 8.dp),
        )
        Row(horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(8.dp)) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                TextButton(onClick = { openAppInfo(context) }) {
                    Text("1. App Info")
                }
            }
            Button(onClick = { openAccessibility(context) }) {
                Text(if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) "2. Accessibility" else "Enable Accessibility")
            }
        }
    }
}

private fun openAccessibility(context: Context) {
    runCatching {
        context.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }.onFailure {
        runCatching {
            context.startActivity(Intent(Settings.ACTION_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }
    }
}

private fun openAppInfo(context: Context) {
    runCatching {
        context.startActivity(
            Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", context.packageName, null))
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
        )
    }
}

private fun controlEnabled(context: Context): Boolean {
    if (ControlService.instance != null) return true
    val wanted = ComponentName(context, ControlService::class.java).flattenToString()
    val enabled = Settings.Secure.getString(context.contentResolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES).orEmpty()
    return enabled.split(':').any { it.equals(wanted, ignoreCase = true) }
}
