package app.shilex.android.ui

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.shilex.android.assistant.AssistantViewModel
import app.shilex.android.control.ControlService
import app.shilex.android.notify.NotificationWatch

/**
 * Professional Android Permission & Automation Diagnostic Center.
 * Requests permissions exclusively through official Android system APIs/Intents and
 * never re-prompts for already-granted permissions.
 */
@Composable
fun PermissionCenterSection(
    assistant: AssistantViewModel,
    batteryExempt: Boolean,
) {
    val context = LocalContext.current
    val bgStatus by assistant.backgroundStatus.collectAsStateWithLifecycle()

    fun hasPerm(p: String) = ContextCompat.checkSelfPermission(context, p) == PackageManager.PERMISSION_GRANTED
    fun hasNotifListener(): Boolean = NotificationWatch.allowed(context)

    var micOk by remember { mutableStateOf(hasPerm(Manifest.permission.RECORD_AUDIO)) }
    var notifOk by remember { mutableStateOf(Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU || hasPerm(Manifest.permission.POST_NOTIFICATIONS)) }
    var contactsOk by remember { mutableStateOf(hasPerm(Manifest.permission.READ_CONTACTS)) }
    var calendarOk by remember { mutableStateOf(hasPerm(Manifest.permission.READ_CALENDAR)) }
    var notifListenerOk by remember { mutableStateOf(hasNotifListener()) }
    var accessOk by remember { mutableStateOf(ControlService.instance != null || bgStatus.accessibilityConnected) }

    LifecycleResumeEffect(Unit) {
        micOk = hasPerm(Manifest.permission.RECORD_AUDIO)
        notifOk = Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU || hasPerm(Manifest.permission.POST_NOTIFICATIONS)
        contactsOk = hasPerm(Manifest.permission.READ_CONTACTS)
        calendarOk = hasPerm(Manifest.permission.READ_CALENDAR)
        notifListenerOk = hasNotifListener()
        accessOk = ControlService.instance != null || bgStatus.accessibilityConnected
        onPauseOrDispose { }
    }

    val askMic = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { micOk = it }
    val askNotif = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { notifOk = it }
    val askContacts = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { contactsOk = it }
    val askCalendar = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { calendarOk = it }

    val openIntent = { action: String ->
        runCatching { context.startActivity(Intent(action).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
    }

    val grantedCount = listOf(micOk, notifOk, contactsOk, calendarOk, notifListenerOk, accessOk, batteryExempt).count { it }

    Section("Permission Diagnostics ($grantedCount/7 Active)") {
        Text(
            "একবার পারমিশন দিলে র‍্যাবিট আর বারবার অনুমতি চাইবে না। সকল পারমিশন অ্যান্ড্রয়েডের অফিশিয়াল সিস্টেম ডায়ালগের মাধ্যমে নিরাপদে নেওয়া হয়।",
            style = MaterialTheme.typography.bodySmall,
            color = Muted,
            modifier = Modifier.padding(bottom = 6.dp),
        )
        InfoRow("Microphone Access", "বাংলা ও ইংরেজি ভয়েস কমান্ড এবং ওয়েক ওয়ার্ডের জন্য আবশ্যক।") {
            if (micOk) SelectedBadge("Granted ✓") else Button(onClick = { askMic.launch(Manifest.permission.RECORD_AUDIO) }, modifier = Modifier.testTag("perm_grant_mic")) { Text("Grant") }
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            InfoRow("Notifications", "ব্যাকগ্রাউন্ড সার্ভিস ও রিমাইন্ডার সচল রাখতে প্রয়োজন।") {
                if (notifOk) SelectedBadge("Granted ✓") else Button(onClick = { askNotif.launch(Manifest.permission.POST_NOTIFICATIONS) }, modifier = Modifier.testTag("perm_grant_notif")) { Text("Grant") }
            }
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        InfoRow("Notification Access (SMS / WhatsApp / TikTok)", "অনুমোদিত নোটিফিকেশন ও ইনবক্স মেসেজ পড়ে সারসংক্ষেপ ও উত্তর সাজাতে।") {
            if (notifListenerOk) SelectedBadge("Active ✓") else TextButton(onClick = { openIntent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS) }, modifier = Modifier.testTag("perm_open_notif_listener")) { Text("Enable") }
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        InfoRow("Contacts Access", "নাম বলে কল বা মেসেজ করার জন্য।") {
            if (contactsOk) SelectedBadge("Granted ✓") else Button(onClick = { askContacts.launch(Manifest.permission.READ_CONTACTS) }, modifier = Modifier.testTag("perm_grant_contacts")) { Text("Grant") }
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        InfoRow("Calendar Access", "শিডিউল, ইভেন্ট ও রিমাইন্ডার দেখার জন্য।") {
            if (calendarOk) SelectedBadge("Granted ✓") else Button(onClick = { askCalendar.launch(Manifest.permission.READ_CALENDAR) }, modifier = Modifier.testTag("perm_grant_calendar")) { Text("Grant") }
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        ControlCard(Modifier.padding(vertical = 6.dp), showWhenOn = true)
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        InfoRow("Battery Optimization", if (batteryExempt) "Unrestricted ✓ (ব্যাকগ্রাউন্ডে নিরাপদ)" else "ব্যাকগ্রাউন্ডে সচল রাখতে Unrestricted করুন।") {
            TextButton(onClick = { openIntent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS) }) { Text(if (batteryExempt) "Manage" else "Allow") }
        }
        InfoRow("Default Assistant App", "পাওয়ার বা হোম বাটন দিয়ে সরাসরি RABBIT AI ওপেন করুন।") {
            TextButton(onClick = { openIntent(Settings.ACTION_MANAGE_DEFAULT_APPS_SETTINGS) }) { Text("Open") }
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        Column(Modifier.fillMaxWidth().padding(top = 6.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text("Setup Guide (দ্রুত সেটআপ নির্দেশিকা)", style = MaterialTheme.typography.titleMedium)
            Text(
                "১. Microphone ও Notification Allow করুন।\n২. মেসেজ পড়তে Notification Access চালু করুন।\n৩. স্ক্রিন কন্ট্রোল ও অটোমেশনের জন্য Accessibility চালু করুন।\n৪. Android সিকিউরিটি নীতি অনুযায়ী ব্যাংকিং/OTP অ্যাপ সবসময় ব্লক থাকবে।",
                style = MaterialTheme.typography.bodySmall,
                color = Muted,
            )
        }
    }
}
