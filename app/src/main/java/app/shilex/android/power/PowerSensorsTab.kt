package app.shilex.android.power

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Launch
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.shilex.android.ui.Muted
import app.shilex.android.ui.RinGlass
import java.util.Locale

@Composable
internal fun PowerSensorsTab(
    engine: DeviceControlEngine,
    onStatus: (String) -> Unit,
) {
    val context = LocalContext.current
    val glass = RinGlass
    val orientationFlow = remember(context) { SensorTools.observeOrientation(context) }
    val reading by orientationFlow.collectAsState(initial = OrientationReading())
    val deviceInfo = remember { engine.getDeviceInfo() }
    val allApps = remember { engine.getInstalledApps() }
    var appQuery by remember { mutableStateOf("") }
    val filteredApps = remember(allApps, appQuery) {
        if (appQuery.isBlank()) allApps.take(18)
        else allApps.filter {
            it.label.contains(appQuery, ignoreCase = true) ||
                it.packageName.contains(appQuery, ignoreCase = true)
        }.take(24)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        // 1. Live Digital Compass
        PowerSectionCard(title = "Live Digital Compass") {
            Row(
                modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(18.dp),
            ) {
                val mutedColor = Muted
                Box(Modifier.size(124.dp), contentAlignment = Alignment.Center) {
                    Canvas(Modifier.fillMaxSize()) {
                        val r = size.minDimension / 2f - 6f
                        val c = Offset(size.width / 2f, size.height / 2f)
                        drawCircle(color = glass.glassBorder, radius = r, center = c, style = Stroke(width = 4f))
                        for (deg in 0 until 360 step 30) {
                            rotate(deg.toFloat(), pivot = c) {
                                val len = if (deg % 90 == 0) 14f else 7f
                                drawLine(
                                    color = if (deg == 0) glass.accent else mutedColor.copy(alpha = 0.6f),
                                    start = Offset(c.x, c.y - r),
                                    end = Offset(c.x, c.y - r + len),
                                    strokeWidth = if (deg % 90 == 0) 4f else 2f,
                                )
                            }
                        }
                        rotate(-reading.azimuthDeg, pivot = c) {
                            drawLine(
                                color = glass.accent,
                                start = c,
                                end = Offset(c.x, c.y - r + 18f),
                                strokeWidth = 6f,
                            )
                            drawLine(
                                color = Color.LightGray.copy(alpha = 0.7f),
                                start = c,
                                end = Offset(c.x, c.y + r - 22f),
                                strokeWidth = 4f,
                            )
                        }
                        drawCircle(color = glass.accent, radius = 6f, center = c)
                    }
                }
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = if (reading.hasCompass) "${reading.azimuthDeg.toInt()}° ${reading.cardinal}" else "Sensor ready",
                        style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                        color = glass.accent,
                    )
                    Text(
                        text = if (reading.hasCompass) "Rotate phone flat in a figure-8 to calibrate if needed."
                        else "Magnetometer not detected on this device; spirit level below still works with accelerometer.",
                        style = MaterialTheme.typography.bodySmall,
                        color = Muted,
                    )
                }
            }
        }

        // 2. Real Spirit Bubble Level
        PowerSectionCard(title = "Spirit Level / Surface Balance") {
            Row(
                modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(18.dp),
            ) {
                val okColor = if (reading.isLevel) Color(0xFF22C55E) else glass.accent
                Box(Modifier.size(100.dp), contentAlignment = Alignment.Center) {
                    Canvas(Modifier.fillMaxSize()) {
                        val r = size.minDimension / 2f - 4f
                        val c = Offset(size.width / 2f, size.height / 2f)
                        drawCircle(color = okColor.copy(alpha = 0.25f), radius = r, center = c)
                        drawCircle(color = okColor, radius = r, center = c, style = Stroke(width = 3f))
                        drawCircle(color = okColor.copy(alpha = 0.4f), radius = r * 0.35f, center = c, style = Stroke(width = 2f))
                        val dx = (reading.rollDeg / 45f).coerceIn(-1f, 1f) * (r - 14f)
                        val dy = (reading.pitchDeg / 45f).coerceIn(-1f, 1f) * (r - 14f)
                        drawCircle(color = okColor, radius = 12f, center = Offset(c.x + dx, c.y + dy))
                    }
                }
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = if (reading.isLevel) "PERFECTLY LEVEL" else "TILTED",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = okColor,
                    )
                    Text(
                        "Pitch: ${String.format(Locale.US, "%.1f", reading.pitchDeg)}°   Roll: ${String.format(Locale.US, "%.1f", reading.rollDeg)}°",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }
            }
        }

        // 3. Full Live Device Info Specs
        PowerSectionCard(title = "Device Specs & Network Inspector") {
            SpecRow("Device", "${deviceInfo.manufacturer} ${deviceInfo.model}")
            SpecRow("Android", "${deviceInfo.androidVersion} (API ${deviceInfo.sdkInt})")
            SpecRow("Architecture", deviceInfo.abi)
            SpecRow("Display", "${deviceInfo.resolution} @ ${deviceInfo.densityDpi} dpi")
            SpecRow("Network", deviceInfo.networkType)
            SpecRow("Local IP", deviceInfo.ipAddress)
        }

        // 4. Installed App Quick Launcher + Info / Uninstall
        PowerSectionCard(title = "App Launcher & Manager (${allApps.size} apps)") {
            OutlinedTextField(
                value = appQuery,
                onValueChange = { appQuery = it },
                label = { Text("Search installed apps") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            filteredApps.forEach { app ->
                val shape = RoundedCornerShape(12.dp)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 50.dp)
                        .clip(shape)
                        .background(glass.glassFill, shape)
                        .border(1.dp, glass.glassBorder, shape)
                        .clickable {
                            if (engine.launchApp(app.packageName)) onStatus("Launched ${app.label}")
                            else onStatus("Could not open ${app.label}")
                        }
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(Icons.Filled.Apps, contentDescription = null, tint = glass.accent, modifier = Modifier.size(20.dp))
                    Column(Modifier.weight(1f).padding(horizontal = 10.dp)) {
                        Text(app.label, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(app.packageName, style = MaterialTheme.typography.labelSmall, color = Muted, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    IconButton(onClick = { engine.openAppInfo(app.packageName) }) {
                        Icon(Icons.Filled.Info, contentDescription = "App info", tint = Muted, modifier = Modifier.size(18.dp))
                    }
                    IconButton(onClick = { engine.openUninstall(app.packageName) }) {
                        Icon(Icons.Filled.DeleteOutline, contentDescription = "Uninstall", tint = Muted, modifier = Modifier.size(18.dp))
                    }
                    IconButton(onClick = { engine.launchApp(app.packageName) }) {
                        Icon(Icons.Filled.Launch, contentDescription = "Open ${app.label}", tint = glass.accent, modifier = Modifier.size(18.dp))
                    }
                }
                Spacer(Modifier.height(4.dp))
            }
        }
        Spacer(Modifier.height(16.dp))
    }
}

@Composable
private fun SpecRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(label, style = MaterialTheme.typography.bodySmall, color = Muted)
        Text(value, style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold), color = MaterialTheme.colorScheme.onSurface)
    }
}
