package app.shilex.android.power

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.RadioButtonUnchecked
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Sms
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.shilex.android.ui.Muted
import app.shilex.android.ui.RinGlass

@Composable
internal fun PowerToolsTab(
    engine: DeviceControlEngine,
    store: PowerStore,
    onStatus: (String) -> Unit,
    onSpeakText: (String) -> Unit,
) {
    val glass = RinGlass
    var notes by remember { mutableStateOf(store.loadNotes()) }
    var noteTitle by remember { mutableStateOf("") }
    var noteBody by remember { mutableStateOf("") }

    var habits by remember { mutableStateOf(store.loadHabits()) }
    var newHabit by remember { mutableStateOf("") }

    var clips by remember { mutableStateOf(store.loadClips()) }

    var commPhone by remember { mutableStateOf("") }
    var commMessage by remember { mutableStateOf("") }
    var emailTo by remember { mutableStateOf("") }
    var emailSubject by remember { mutableStateOf("") }
    var mapDest by remember { mutableStateOf("") }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        // 1. Direct WhatsApp, SMS, Call & Email Hub
        PowerSectionCard(title = "Direct Comm Hub (WhatsApp / Call / SMS / Email)") {
            OutlinedTextField(
                value = commPhone,
                onValueChange = { commPhone = it },
                label = { Text("Phone number (e.g. +8801...)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("comm_phone_input"),
            )
            OutlinedTextField(
                value = commMessage,
                onValueChange = { commMessage = it },
                label = { Text("Message / Email body") },
                maxLines = 3,
                modifier = Modifier.fillMaxWidth().testTag("comm_msg_input"),
            )
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = {
                        if (engine.openWhatsAppDirect(commPhone, commMessage)) onStatus("Opened WhatsApp chat.")
                        else onStatus("Enter a valid phone number.")
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = glass.accent),
                    modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("comm_whatsapp_btn"),
                ) {
                    Text("WhatsApp", color = Color.White, maxLines = 1)
                }
                Button(
                    onClick = {
                        if (engine.dialNumber(commPhone)) onStatus("Opened dialer.")
                        else onStatus("Enter a phone number.")
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = glass.secondaryAccent),
                    modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("comm_call_btn"),
                ) {
                    Icon(Icons.Filled.Call, contentDescription = null, modifier = Modifier.size(16.dp), tint = Color.White)
                    Text(" Call", color = Color.White, maxLines = 1)
                }
                Button(
                    onClick = {
                        engine.composeSms(commPhone, commMessage)
                        onStatus("Opened SMS composer.")
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = glass.glassFillElevated),
                    modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("comm_sms_btn"),
                ) {
                    Icon(Icons.Filled.Sms, contentDescription = null, modifier = Modifier.size(16.dp))
                    Text(" SMS", maxLines = 1)
                }
            }
            Spacer(Modifier.height(4.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = emailTo,
                    onValueChange = { emailTo = it },
                    label = { Text("Email") },
                    singleLine = true,
                    modifier = Modifier.weight(1f),
                )
                OutlinedTextField(
                    value = emailSubject,
                    onValueChange = { emailSubject = it },
                    label = { Text("Subject") },
                    singleLine = true,
                    modifier = Modifier.weight(1f),
                )
            }
            Button(
                onClick = {
                    engine.composeEmail(emailTo, emailSubject, commMessage)
                    onStatus("Opened email composer.")
                },
                colors = ButtonDefaults.buttonColors(containerColor = glass.glassFillElevated),
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
            ) {
                Icon(Icons.Filled.Email, contentDescription = null, modifier = Modifier.size(18.dp))
                Text("  Compose Email")
            }
        }

        // 2. Maps Navigation & Nearby Finder
        PowerSectionCard(title = "Live GPS Maps & Nearby Places") {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(
                    value = mapDest,
                    onValueChange = { mapDest = it },
                    label = { Text("Destination or place") },
                    singleLine = true,
                    modifier = Modifier.weight(1f),
                )
                Button(
                    onClick = {
                        if (mapDest.isNotBlank()) {
                            engine.startMapsNavigation(mapDest)
                            onStatus("Navigating to $mapDest")
                        } else onStatus("Enter a destination first.")
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = glass.accent),
                    modifier = Modifier.heightIn(min = 48.dp),
                ) {
                    Icon(Icons.Filled.Map, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
                    Text(" Go", color = Color.White)
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                listOf("Hospital", "Mosque", "Pharmacy", "ATM", "Petrol pump", "Restaurant", "Bus stop").forEach { place ->
                    PowerSmallChip(
                        label = place,
                        active = false,
                        onClick = {
                            engine.openMapsSearch("nearby $place")
                            onStatus("Searching nearby $place")
                        },
                    )
                }
            }
        }

        // 3. Smart Clipboard Manager
        PowerSectionCard(
            title = "Smart Clipboard Manager (${clips.size})",
            trailing = {
                Row {
                    IconButton(onClick = {
                        val current = engine.readClipboard()
                        if (current.isBlank()) onStatus("Clipboard is empty.")
                        else {
                            clips = store.addClip(clips, current)
                            onStatus("Captured clipboard item!")
                        }
                    }) {
                        Icon(Icons.Filled.ContentPaste, contentDescription = "Save clipboard", tint = glass.accent)
                    }
                    if (clips.isNotEmpty()) {
                        IconButton(onClick = {
                            clips = emptyList()
                            store.saveClips(clips)
                            onStatus("Clipboard history cleared.")
                        }) {
                            Icon(Icons.Filled.Delete, contentDescription = "Clear history", tint = Muted)
                        }
                    }
                }
            },
        ) {
            if (clips.isEmpty()) {
                Text(
                    "Tap the paste icon to capture your current clipboard text for quick copy, share, or read-aloud.",
                    style = MaterialTheme.typography.bodySmall,
                    color = Muted,
                )
            } else {
                clips.take(6).forEach { entry ->
                    val shape = RoundedCornerShape(12.dp)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(shape)
                            .background(glass.glassFill, shape)
                            .border(1.dp, if (entry.pinned) glass.accent.copy(alpha = 0.5f) else glass.glassBorder, shape)
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            entry.text,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                        IconButton(onClick = {
                            engine.writeClipboard(entry.text)
                            onStatus("Copied to clipboard!")
                        }) {
                            Icon(Icons.Filled.ContentCopy, contentDescription = "Copy", tint = glass.accent, modifier = Modifier.size(18.dp))
                        }
                        IconButton(onClick = {
                            clips = clips.map { if (it.id == entry.id) it.copy(pinned = !it.pinned) else it }
                                .sortedWith(compareByDescending<ClipEntry> { it.pinned }.thenByDescending { it.savedAt })
                            store.saveClips(clips)
                        }) {
                            Icon(Icons.Filled.PushPin, contentDescription = "Pin", tint = if (entry.pinned) glass.accent else Muted, modifier = Modifier.size(18.dp))
                        }
                    }
                }
            }
        }

        // 4. Daily Habit & Checklist Tracker
        val doneCount = habits.count { it.doneToday }
        PowerSectionCard(title = "Daily Habits & Tasks ($doneCount/${habits.size})") {
            if (habits.isNotEmpty()) {
                LinearProgressIndicator(
                    progress = { doneCount.toFloat() / habits.size.coerceAtLeast(1) },
                    modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(3.dp)),
                    color = glass.accent,
                    trackColor = glass.glassBorder,
                )
            }
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = newHabit,
                    onValueChange = { newHabit = it },
                    label = { Text("Add habit or daily task") },
                    singleLine = true,
                    modifier = Modifier.weight(1f),
                )
                IconButton(
                    onClick = {
                        if (newHabit.isNotBlank()) {
                            habits = listOf(HabitItem(title = newHabit.trim())) + habits
                            store.saveHabits(habits)
                            newHabit = ""
                            onStatus("Added daily habit.")
                        }
                    },
                    modifier = Modifier.size(48.dp),
                ) {
                    Icon(Icons.Filled.Add, contentDescription = "Add habit", tint = glass.accent)
                }
            }
            habits.forEach { habit ->
                val shape = RoundedCornerShape(12.dp)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .clip(shape)
                        .background(glass.glassFill, shape)
                        .clickable {
                            habits = store.toggleHabit(habits, habit.id)
                            engine.vibrate(20L)
                        }
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        imageVector = if (habit.doneToday) Icons.Filled.CheckCircle else Icons.Filled.RadioButtonUnchecked,
                        contentDescription = "Toggle habit",
                        tint = if (habit.doneToday) glass.accent else Muted,
                        modifier = Modifier.size(22.dp),
                    )
                    Column(Modifier.weight(1f).padding(horizontal = 10.dp)) {
                        Text(
                            habit.title,
                            style = MaterialTheme.typography.bodyMedium.copy(
                                textDecoration = if (habit.doneToday) TextDecoration.LineThrough else TextDecoration.None
                            ),
                            color = if (habit.doneToday) Muted else MaterialTheme.colorScheme.onSurface,
                        )
                        Text("Streak: ${habit.streak} day(s)", style = MaterialTheme.typography.labelSmall, color = Muted)
                    }
                    IconButton(onClick = {
                        habits = habits.filterNot { it.id == habit.id }
                        store.saveHabits(habits)
                    }) {
                        Icon(Icons.Filled.Delete, contentDescription = "Delete habit", tint = Muted, modifier = Modifier.size(18.dp))
                    }
                }
            }
        }

        // 5. Quick Notes & Memos w/ TTS
        PowerSectionCard(title = "Quick Notes & Voice Memos (${notes.size})") {
            OutlinedTextField(
                value = noteTitle,
                onValueChange = { noteTitle = it },
                label = { Text("Note title") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            OutlinedTextField(
                value = noteBody,
                onValueChange = { noteBody = it },
                label = { Text("Write a note in Bengali or English") },
                maxLines = 3,
                modifier = Modifier.fillMaxWidth(),
            )
            Button(
                onClick = {
                    if (noteTitle.isNotBlank() || noteBody.isNotBlank()) {
                        val item = QuickNote(
                            title = noteTitle.trim().ifEmpty { "Quick Note" },
                            body = noteBody.trim(),
                        )
                        notes = (listOf(item) + notes)
                            .sortedWith(compareByDescending<QuickNote> { it.pinned }.thenByDescending { it.createdAt })
                        store.saveNotes(notes)
                        noteTitle = ""
                        noteBody = ""
                        onStatus("Note saved locally.")
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = glass.accent),
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("note_save_btn"),
            ) {
                Text("Save Note", color = Color.White)
            }
            notes.forEach { note ->
                val shape = RoundedCornerShape(12.dp)
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(shape)
                        .background(glass.glassFill, shape)
                        .border(1.dp, if (note.pinned) glass.accent.copy(alpha = 0.5f) else glass.glassBorder, shape)
                        .padding(10.dp),
                ) {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text(note.title, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurface, modifier = Modifier.weight(1f))
                        IconButton(onClick = { onSpeakText("${note.title}. ${note.body}") }) {
                            Icon(Icons.AutoMirrored.Filled.VolumeUp, contentDescription = "Read note aloud", tint = glass.accent, modifier = Modifier.size(18.dp))
                        }
                        IconButton(onClick = {
                            engine.shareText("${note.title}\n\n${note.body}")
                        }) {
                            Icon(Icons.Filled.Share, contentDescription = "Share note", tint = Muted, modifier = Modifier.size(18.dp))
                        }
                        IconButton(onClick = {
                            notes = notes.filterNot { it.id == note.id }
                            store.saveNotes(notes)
                        }) {
                            Icon(Icons.Filled.Delete, contentDescription = "Delete note", tint = Muted, modifier = Modifier.size(18.dp))
                        }
                    }
                    if (note.body.isNotBlank()) {
                        Text(note.body, style = MaterialTheme.typography.bodySmall, color = Muted)
                    }
                }
            }
        }
        Spacer(Modifier.height(16.dp))
    }
}
