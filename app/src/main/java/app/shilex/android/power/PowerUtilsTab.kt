package app.shilex.android.power

import android.graphics.Bitmap
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import app.shilex.android.ui.Muted
import app.shilex.android.ui.RinGlass
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

@Composable
internal fun PowerUtilsTab(
    engine: DeviceControlEngine,
    onStatus: (String) -> Unit,
    onSpeakText: (String) -> Unit,
) {
    val glass = RinGlass

    // ─── Pomodoro Focus Timer ──────────────────────────────────────────────────
    var focusPresetSec by remember { mutableIntStateOf(25 * 60) }
    var focusRemainingSec by remember { mutableIntStateOf(25 * 60) }
    var focusRunning by remember { mutableStateOf(false) }

    LaunchedEffect(focusRunning) {
        while (focusRunning && focusRemainingSec > 0) {
            delay(1000L)
            focusRemainingSec--
        }
        if (focusRunning && focusRemainingSec == 0) {
            focusRunning = false
            engine.vibrate(250L)
            onSpeakText("Focus session complete! Time for a break.")
            onStatus("Focus timer complete!")
        }
    }

    // ─── Stopwatch w/ Laps ─────────────────────────────────────────────────────
    var swRunning by remember { mutableStateOf(false) }
    var swElapsedMs by remember { mutableLongStateOf(0L) }
    var swLaps by remember { mutableStateOf(listOf<Long>()) }
    LaunchedEffect(swRunning) {
        var last = System.currentTimeMillis()
        while (swRunning) {
            delay(50L)
            val now = System.currentTimeMillis()
            swElapsedMs += (now - last)
            last = now
        }
    }

    // ─── Calculator & Bill Splitter ────────────────────────────────────────────
    var calcAmount by remember { mutableStateOf("1000") }
    var calcDiscount by remember { mutableStateOf("15") }
    var calcPeople by remember { mutableStateOf("2") }

    // ─── Unit Converter ────────────────────────────────────────────────────────
    var unitCategory by remember { mutableStateOf("Length") }
    var unitInput by remember { mutableStateOf("10") }

    // ─── TTS Reader ────────────────────────────────────────────────────────────
    var ttsInput by remember { mutableStateOf("") }

    // ─── QR Code Generator ─────────────────────────────────────────────────────
    var qrInput by remember { mutableStateOf("https://github.com/rinruh143-bit/rabbit.AI") }
    var qrBitmap by remember { mutableStateOf<Bitmap?>(null) }
    LaunchedEffect(Unit) {
        qrBitmap = QrGenerator.encode(qrInput)
    }

    // ─── World Clock Tick ──────────────────────────────────────────────────────
    var clockTick by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(30_000L)
            clockTick = System.currentTimeMillis()
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        // 1. Smart Focus / Pomodoro Timer
        PowerSectionCard(title = "Smart Focus / Pomodoro Timer") {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(15 to "15m", 25 to "25m", 50 to "50m", 5 to "5m Break").forEach { (mins, lbl) ->
                    PowerSmallChip(
                        label = lbl,
                        active = focusPresetSec == mins * 60,
                        onClick = {
                            focusRunning = false
                            focusPresetSec = mins * 60
                            focusRemainingSec = mins * 60
                        },
                    )
                }
            }
            val progress = focusRemainingSec.toFloat() / focusPresetSec.coerceAtLeast(1)
            Row(
                modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                Box(Modifier.size(86.dp), contentAlignment = Alignment.Center) {
                    Canvas(Modifier.fillMaxSize()) {
                        drawArc(
                            color = glass.glassBorder,
                            startAngle = -90f,
                            sweepAngle = 360f,
                            useCenter = false,
                            style = Stroke(width = 10f, cap = StrokeCap.Round),
                        )
                        drawArc(
                            color = glass.accent,
                            startAngle = -90f,
                            sweepAngle = 360f * progress,
                            useCenter = false,
                            style = Stroke(width = 10f, cap = StrokeCap.Round),
                        )
                    }
                    Text(
                        text = String.format(Locale.US, "%02d:%02d", focusRemainingSec / 60, focusRemainingSec % 60),
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = { focusRunning = !focusRunning },
                        colors = ButtonDefaults.buttonColors(containerColor = glass.accent),
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("pomodoro_toggle"),
                    ) {
                        Icon(if (focusRunning) Icons.Filled.Pause else Icons.Filled.PlayArrow, contentDescription = null, tint = Color.White)
                        Text(if (focusRunning) " Pause" else " Start Focus", color = Color.White)
                    }
                    Button(
                        onClick = {
                            focusRunning = false
                            focusRemainingSec = focusPresetSec
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = glass.glassFillElevated),
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                    ) {
                        Icon(Icons.Filled.RestartAlt, contentDescription = null)
                        Text(" Reset")
                    }
                }
            }
        }

        // 2. Stopwatch w/ Laps
        PowerSectionCard(title = "Precision Stopwatch & Laps") {
            val secs = (swElapsedMs / 1000L) % 60L
            val mins = (swElapsedMs / 60_000L)
            val tenths = (swElapsedMs / 100L) % 10L
            Text(
                text = String.format(Locale.US, "%02d:%02d.%d", mins, secs, tenths),
                style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold),
                color = glass.accent,
            )
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = { swRunning = !swRunning },
                    colors = ButtonDefaults.buttonColors(containerColor = glass.accent),
                    modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                ) {
                    Text(if (swRunning) "Pause" else "Start", color = Color.White)
                }
                Button(
                    onClick = { if (swElapsedMs > 0L) swLaps = listOf(swElapsedMs) + swLaps.take(4) },
                    colors = ButtonDefaults.buttonColors(containerColor = glass.secondaryAccent),
                    modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                ) {
                    Icon(Icons.Filled.Flag, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                    Text(" Lap", color = Color.White)
                }
                Button(
                    onClick = {
                        swRunning = false
                        swElapsedMs = 0L
                        swLaps = emptyList()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = glass.glassFillElevated),
                    modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                ) {
                    Text("Reset")
                }
            }
            if (swLaps.isNotEmpty()) {
                swLaps.forEachIndexed { idx, ms ->
                    val s = (ms / 1000L) % 60L
                    val m = (ms / 60_000L)
                    val t = (ms / 100L) % 10L
                    Text(
                        "Lap ${swLaps.size - idx}: ${String.format(Locale.US, "%02d:%02d.%d", m, s, t)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = Muted,
                    )
                }
            }
        }

        // 3. World Clock Board
        PowerSectionCard(title = "World Clock Board") {
            val zones = listOf(
                "Dhaka" to "Asia/Dhaka",
                "Makkah" to "Asia/Riyadh",
                "Dubai" to "Asia/Dubai",
                "London" to "Europe/London",
                "New York" to "America/New_York",
                "Tokyo" to "Asia/Tokyo",
            )
            val now = Date(clockTick)
            zones.chunked(2).forEach { pair ->
                Row(Modifier.fillMaxWidth().padding(bottom = 6.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    pair.forEach { (city, tzId) ->
                        val fmt = SimpleDateFormat("hh:mm a", Locale.ENGLISH).apply {
                            timeZone = TimeZone.getTimeZone(tzId)
                        }
                        val shape = RoundedCornerShape(12.dp)
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .clip(shape)
                                .background(glass.glassFill, shape)
                                .border(1.dp, glass.glassBorder, shape)
                                .padding(10.dp),
                        ) {
                            Text(city, style = MaterialTheme.typography.labelSmall, color = Muted)
                            Text(fmt.format(now), style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold), color = MaterialTheme.colorScheme.onSurface)
                        }
                    }
                }
            }
        }

        // 4. Smart Discount & Split Bill Calculator
        PowerSectionCard(title = "Discount, Tax & Split Bill Calculator") {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = calcAmount,
                    onValueChange = { calcAmount = it },
                    label = { Text("Amount") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.weight(1f),
                )
                OutlinedTextField(
                    value = calcDiscount,
                    onValueChange = { calcDiscount = it },
                    label = { Text("Disc %") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.weight(1f),
                )
                OutlinedTextField(
                    value = calcPeople,
                    onValueChange = { calcPeople = it },
                    label = { Text("People") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.weight(1f),
                )
            }
            val amt = calcAmount.toDoubleOrNull() ?: 0.0
            val disc = (calcDiscount.toDoubleOrNull() ?: 0.0).coerceIn(0.0, 100.0)
            val ppl = (calcPeople.toIntOrNull() ?: 1).coerceAtLeast(1)
            val saved = amt * (disc / 100.0)
            val finalTotal = amt - saved
            val perPerson = finalTotal / ppl
            Text(
                text = "Final: ${String.format(Locale.US, "%.2f", finalTotal)}  ·  Saved: ${String.format(Locale.US, "%.2f", saved)}  ·  Each: ${String.format(Locale.US, "%.2f", perPerson)}",
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                color = glass.accent,
            )
        }

        // 5. Universal Unit Converter
        PowerSectionCard(title = "Universal Unit Converter") {
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                listOf("Length", "Weight", "Temp", "Speed", "Data").forEach { cat ->
                    PowerSmallChip(label = cat, active = unitCategory == cat, onClick = { unitCategory = cat })
                }
            }
            OutlinedTextField(
                value = unitInput,
                onValueChange = { unitInput = it },
                label = { Text("Enter value") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            val v = unitInput.toDoubleOrNull() ?: 0.0
            val convLines = when (unitCategory) {
                "Length" -> listOf(
                    "${fmt2(v)} km = ${fmt2(v * 0.621371)} mi",
                    "${fmt2(v)} m = ${fmt2(v * 3.28084)} ft",
                    "${fmt2(v)} cm = ${fmt2(v * 0.393701)} in",
                )
                "Weight" -> listOf(
                    "${fmt2(v)} kg = ${fmt2(v * 2.20462)} lb",
                    "${fmt2(v)} g = ${fmt2(v * 0.035274)} oz",
                    "${fmt2(v)} kg = ${fmt2(v * 1000)} g",
                )
                "Temp" -> listOf(
                    "${fmt2(v)} °C = ${fmt2(v * 9 / 5 + 32)} °F",
                    "${fmt2(v)} °F = ${fmt2((v - 32) * 5 / 9)} °C",
                    "${fmt2(v)} °C = ${fmt2(v + 273.15)} K",
                )
                "Speed" -> listOf(
                    "${fmt2(v)} km/h = ${fmt2(v * 0.621371)} mph",
                    "${fmt2(v)} m/s = ${fmt2(v * 3.6)} km/h",
                    "${fmt2(v)} mph = ${fmt2(v * 1.60934)} km/h",
                )
                else -> listOf(
                    "${fmt2(v)} GB = ${fmt2(v * 1024)} MB",
                    "${fmt2(v)} MB = ${fmt2(v * 1024)} KB",
                    "${fmt2(v)} TB = ${fmt2(v * 1024)} GB",
                )
            }
            convLines.forEach { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurface) }
        }

        // 6. Bengali / English Text-to-Speech Reader
        PowerSectionCard(title = "Voice Reader (Text to Speech)") {
            OutlinedTextField(
                value = ttsInput,
                onValueChange = { ttsInput = it },
                label = { Text("Paste or type text to read aloud") },
                maxLines = 3,
                modifier = Modifier.fillMaxWidth(),
            )
            Button(
                onClick = {
                    if (ttsInput.isNotBlank()) {
                        onSpeakText(ttsInput)
                        onStatus("Speaking text aloud…")
                    } else onStatus("Enter text to speak first.")
                },
                colors = ButtonDefaults.buttonColors(containerColor = glass.accent),
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
            ) {
                Icon(Icons.AutoMirrored.Filled.VolumeUp, contentDescription = null, tint = Color.White)
                Text("  Speak Aloud", color = Color.White)
            }
        }

        // 7. Offline Scannable QR Code Generator
        PowerSectionCard(title = "Offline QR Code Generator") {
            OutlinedTextField(
                value = qrInput,
                onValueChange = { qrInput = it },
                label = { Text("URL, text, phone, or Wi-Fi (max 134 bytes)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("qr_input"),
            )
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = {
                        val bmp = QrGenerator.encode(qrInput.trim())
                        if (bmp != null) {
                            qrBitmap = bmp
                            onStatus("QR code generated offline!")
                        } else {
                            onStatus("Keep text between 1 and 134 bytes.")
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = glass.accent),
                    modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("qr_generate_btn"),
                ) {
                    Icon(Icons.Filled.QrCode2, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
                    Text(" Generate QR", color = Color.White)
                }
                Button(
                    onClick = {
                        val clip = engine.readClipboard()
                        if (clip.isNotBlank()) {
                            qrInput = clip.take(134)
                            qrBitmap = QrGenerator.encode(qrInput)
                            onStatus("QR generated from clipboard!")
                        } else onStatus("Clipboard is empty.")
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = glass.glassFillElevated),
                    modifier = Modifier.heightIn(min = 48.dp),
                ) {
                    Text("Paste")
                }
            }
            qrBitmap?.let { bmp ->
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 8.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Image(
                        bitmap = bmp.asImageBitmap(),
                        contentDescription = "Generated QR code",
                        modifier = Modifier
                            .size(190.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(Color.White)
                            .padding(8.dp),
                    )
                }
            }
        }
        Spacer(Modifier.height(16.dp))
    }
}

private fun fmt2(x: Double): String = String.format(Locale.US, "%.2f", x)
