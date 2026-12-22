package app.shilex.android.power

import android.media.AudioManager
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.AccessTime
import androidx.compose.material.icons.filled.AirplanemodeActive
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.BatteryChargingFull
import androidx.compose.material.icons.filled.Bluetooth
import androidx.compose.material.icons.filled.BrightnessHigh
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.CellTower
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.DoNotDisturbOn
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.FlashlightOff
import androidx.compose.material.icons.filled.FlashlightOn
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.Nfc
import androidx.compose.material.icons.filled.NotificationsOff
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.ScreenRotation
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.SettingsAccessibility
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Vibration
import androidx.compose.material.icons.filled.VolumeOff
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material.icons.filled.WifiTethering
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.shilex.android.ui.Muted
import app.shilex.android.ui.RinGlass
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import java.util.Locale

enum class PowerTab(val label: String, val icon: ImageVector) {
    Controls("Controls", Icons.Filled.Tune),
    Macros("Macros", Icons.Filled.AutoAwesome),
    Tools("Tools", Icons.Filled.Build),
    Utils("Utils", Icons.Filled.AccessTime),
    Sensors("Sensors", Icons.Filled.Explore),
}

/**
 * Full-screen A-to-Z Mobile Control & Daily Power Suite styled seamlessly with RABBIT AI's
 * glassmorphic theme tokens, rounded geometry, and accent palette.
 */
@Composable
fun PowerHubScreen(
    initialTab: PowerTab = PowerTab.Controls,
    onClose: () -> Unit,
    onSpeakText: (String) -> Unit,
    onRunVoiceCommand: (String) -> Unit,
) {
    BackHandler(onBack = onClose)
    val context = LocalContext.current
    val engine = remember(context) { DeviceControlEngine(context) }
    val store = remember(context) { PowerStore(context) }
    val scope = rememberCoroutineScope()
    val glass = RinGlass

    var selectedTab by remember(initialTab) { mutableStateOf(initialTab) }
    var statusBanner by remember { mutableStateOf<String?>(null) }
    var torchOn by remember { mutableStateOf(false) }
    var sosJob by remember { mutableStateOf<Job?>(null) }

    DisposableEffect(Unit) {
        onDispose { sosJob?.cancel() }
    }

    fun showStatus(msg: String) {
        statusBanner = msg
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(glass.backdropTop, glass.backdropBottom, glass.backdropTop)))
            .statusBarsPadding()
            .navigationBarsPadding(),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        // Header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 720.dp)
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(
                onClick = onClose,
                modifier = Modifier.testTag("power_hub_back"),
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = "Back to Home",
                    tint = MaterialTheme.colorScheme.onBackground,
                )
            }
            Column(Modifier.weight(1f)) {
                Text(
                    text = "A-to-Z Command Hub",
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onBackground,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = "32+ real mobile controls, macros & daily utilities",
                    style = MaterialTheme.typography.bodySmall,
                    color = Muted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            IconButton(
                onClick = {
                    val next = !torchOn
                    engine.setTorch(next)
                        .onSuccess {
                            torchOn = next
                            engine.vibrate(25L)
                            showStatus(it)
                        }
                        .onFailure { showStatus(it.message ?: "Flashlight unavailable") }
                },
                modifier = Modifier.testTag("power_hub_quick_torch"),
            ) {
                Icon(
                    imageVector = if (torchOn) Icons.Filled.FlashlightOn else Icons.Filled.FlashlightOff,
                    contentDescription = "Toggle flashlight",
                    tint = if (torchOn) glass.accent else MaterialTheme.colorScheme.onBackground,
                )
            }
        }

        // Pill Tabs
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 720.dp)
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            PowerTab.entries.forEach { tab ->
                val active = tab == selectedTab
                val shape = RoundedCornerShape(50)
                Row(
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .clip(shape)
                        .background(
                            if (active) Brush.linearGradient(listOf(glass.accent, glass.secondaryAccent))
                            else Brush.linearGradient(listOf(glass.glassFill, glass.glassFill)),
                            shape,
                        )
                        .border(1.dp, if (active) Color.Transparent else glass.glassBorder, shape)
                        .clickable {
                            engine.vibrate(18L)
                            selectedTab = tab
                        }
                        .padding(horizontal = 16.dp, vertical = 10.dp)
                        .testTag("power_tab_${tab.name.lowercase()}"),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Icon(
                        imageVector = tab.icon,
                        contentDescription = null,
                        tint = if (active) Color.White else MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.size(18.dp),
                    )
                    Text(
                        text = tab.label,
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                        color = if (active) Color.White else MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                    )
                }
            }
        }

        // Live Feedback Banner
        AnimatedVisibility(visible = statusBanner != null) {
            val msg = statusBanner.orEmpty()
            val shape = RoundedCornerShape(14.dp)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 720.dp)
                    .padding(horizontal = 16.dp, vertical = 6.dp)
                    .clip(shape)
                    .background(glass.accent.copy(alpha = 0.16f), shape)
                    .border(1.dp, glass.accent.copy(alpha = 0.45f), shape)
                    .clickable { statusBanner = null }
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = msg,
                    style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f),
                )
                Text(
                    text = "OK",
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                    color = glass.accent,
                    modifier = Modifier.padding(start = 10.dp),
                )
            }
        }

        // Body
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentAlignment = Alignment.TopCenter,
        ) {
            AnimatedContent(
                targetState = selectedTab,
                transitionSpec = { fadeIn() togetherWith fadeOut() },
                label = "power_tab_content",
                modifier = Modifier.widthIn(max = 720.dp).fillMaxSize(),
            ) { tab ->
                when (tab) {
                    PowerTab.Controls -> PowerControlsTab(
                        engine = engine,
                        torchOn = torchOn,
                        sosActive = sosJob?.isActive == true,
                        onToggleTorch = {
                            val next = !torchOn
                            engine.setTorch(next)
                                .onSuccess {
                                    torchOn = next
                                    engine.vibrate(25L)
                                    showStatus(it)
                                }
                                .onFailure { showStatus(it.message ?: "Flashlight unavailable") }
                        },
                        onToggleSos = {
                            if (sosJob?.isActive == true) {
                                sosJob?.cancel()
                                sosJob = null
                                torchOn = false
                                showStatus("SOS strobe stopped.")
                            } else if (!engine.hasFlash()) {
                                showStatus("No flashlight available for SOS strobe.")
                            } else {
                                showStatus("SOS flashlight strobe running (3 cycles)...")
                                sosJob = scope.launch {
                                    engine.runSosStrobe(3)
                                    torchOn = false
                                    showStatus("SOS strobe finished.")
                                }
                            }
                        },
                        onStatus = ::showStatus,
                    )
                    PowerTab.Macros -> PowerMacrosTab(
                        engine = engine,
                        onStatus = ::showStatus,
                        onSpeakText = onSpeakText,
                        onRunVoiceCommand = { cmd ->
                            onRunVoiceCommand(cmd)
                            showStatus("Ran command: \"$cmd\"")
                        },
                    )
                    PowerTab.Tools -> PowerToolsTab(
                        engine = engine,
                        store = store,
                        onStatus = ::showStatus,
                        onSpeakText = onSpeakText,
                    )
                    PowerTab.Utils -> PowerUtilsTab(
                        engine = engine,
                        onStatus = ::showStatus,
                        onSpeakText = onSpeakText,
                    )
                    PowerTab.Sensors -> PowerSensorsTab(
                        engine = engine,
                        onStatus = ::showStatus,
                    )
                }
            }
        }
    }
}

@Composable
private fun PowerControlsTab(
    engine: DeviceControlEngine,
    torchOn: Boolean,
    sosActive: Boolean,
    onToggleTorch: () -> Unit,
    onToggleSos: () -> Unit,
    onStatus: (String) -> Unit,
) {
    val glass = RinGlass
    var ringerMode by remember { mutableIntStateOf(engine.getRingerMode()) }
    var brightness by remember { mutableFloatStateOf(engine.getBrightnessPercent().toFloat()) }
    var autoBrightness by remember { mutableStateOf(engine.isAutoBrightness()) }
    var autoRotate by remember { mutableStateOf(engine.isAutoRotate()) }
    var timeoutMs by remember { mutableIntStateOf(engine.getScreenTimeoutMs()) }
    var mediaVol by remember { mutableFloatStateOf(engine.getStreamPercent(AudioManager.STREAM_MUSIC).toFloat()) }
    var ringVol by remember { mutableFloatStateOf(engine.getStreamPercent(AudioManager.STREAM_RING).toFloat()) }
    var alarmVol by remember { mutableFloatStateOf(engine.getStreamPercent(AudioManager.STREAM_ALARM).toFloat()) }
    var notifVol by remember { mutableFloatStateOf(engine.getStreamPercent(AudioManager.STREAM_NOTIFICATION).toFloat()) }
    var battery by remember { mutableStateOf(engine.getBatterySnapshot()) }
    var storageRam by remember { mutableStateOf(engine.getStorageRamSnapshot()) }

    LaunchedEffect(Unit) {
        battery = engine.getBatterySnapshot()
        storageRam = engine.getStorageRamSnapshot()
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        // Quick Core Switches
        PowerSectionCard(title = "Instant Hardware Controls") {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                PowerToggleTile(
                    icon = if (torchOn) Icons.Filled.FlashlightOn else Icons.Filled.FlashlightOff,
                    label = "Torch",
                    value = if (torchOn) "ON" else "OFF",
                    active = torchOn,
                    onClick = onToggleTorch,
                    modifier = Modifier.weight(1f).testTag("ctrl_torch"),
                )
                PowerToggleTile(
                    icon = Icons.Filled.FlashlightOn,
                    label = "SOS Blink",
                    value = if (sosActive) "STOP" else "READY",
                    active = sosActive,
                    onClick = onToggleSos,
                    modifier = Modifier.weight(1f).testTag("ctrl_sos"),
                )
                PowerToggleTile(
                    icon = Icons.Filled.ScreenRotation,
                    label = "Rotate",
                    value = if (autoRotate) "AUTO" else "LOCK",
                    active = autoRotate,
                    onClick = {
                        val next = !autoRotate
                        val msg = engine.setAutoRotate(next)
                        if (engine.canWriteSettings()) autoRotate = next
                        onStatus(msg)
                    },
                    modifier = Modifier.weight(1f).testTag("ctrl_rotate"),
                )
            }
            Spacer(Modifier.height(8.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                PowerToggleTile(
                    icon = Icons.AutoMirrored.Filled.VolumeUp,
                    label = "Normal",
                    value = "RING",
                    active = ringerMode == AudioManager.RINGER_MODE_NORMAL,
                    onClick = {
                        onStatus(engine.setRingerMode(AudioManager.RINGER_MODE_NORMAL))
                        ringerMode = engine.getRingerMode()
                    },
                    modifier = Modifier.weight(1f).testTag("ctrl_ring_normal"),
                )
                PowerToggleTile(
                    icon = Icons.Filled.Vibration,
                    label = "Vibrate",
                    value = "MODE",
                    active = ringerMode == AudioManager.RINGER_MODE_VIBRATE,
                    onClick = {
                        onStatus(engine.setRingerMode(AudioManager.RINGER_MODE_VIBRATE))
                        ringerMode = engine.getRingerMode()
                    },
                    modifier = Modifier.weight(1f).testTag("ctrl_ring_vibrate"),
                )
                PowerToggleTile(
                    icon = Icons.Filled.NotificationsOff,
                    label = "Silent",
                    value = "MUTE",
                    active = ringerMode == AudioManager.RINGER_MODE_SILENT,
                    onClick = {
                        onStatus(engine.setRingerMode(AudioManager.RINGER_MODE_SILENT))
                        ringerMode = engine.getRingerMode()
                    },
                    modifier = Modifier.weight(1f).testTag("ctrl_ring_silent"),
                )
            }
        }

        // Brightness & Timeout
        PowerSectionCard(title = "Display, Brightness & Timeout") {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.BrightnessHigh, contentDescription = null, tint = glass.accent, modifier = Modifier.size(18.dp))
                Text(
                    "  Brightness: ${brightness.toInt()}%",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f),
                )
                PowerSmallChip(
                    label = if (autoBrightness) "Auto ON" else "Auto OFF",
                    active = autoBrightness,
                    onClick = {
                        val next = !autoBrightness
                        onStatus(engine.setAutoBrightness(next))
                        if (engine.canWriteSettings()) autoBrightness = next
                    },
                )
            }
            Slider(
                value = brightness,
                onValueChange = { brightness = it },
                onValueChangeFinished = {
                    onStatus(engine.setBrightnessPercent(brightness.toInt()))
                },
                valueRange = 1f..100f,
                colors = SliderDefaults.colors(thumbColor = glass.accent, activeTrackColor = glass.accent),
                modifier = Modifier.testTag("ctrl_brightness_slider"),
            )
            Text("Screen Timeout", style = MaterialTheme.typography.bodySmall, color = Muted)
            Spacer(Modifier.height(6.dp))
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                listOf(15_000 to "15s", 30_000 to "30s", 60_000 to "1m", 120_000 to "2m", 300_000 to "5m", 600_000 to "10m")
                    .forEach { (ms, label) ->
                        PowerSmallChip(
                            label = label,
                            active = timeoutMs == ms,
                            onClick = {
                                onStatus(engine.setScreenTimeoutMs(ms))
                                if (engine.canWriteSettings()) timeoutMs = ms
                            },
                        )
                    }
            }
        }

        // Volume Mixer
        PowerSectionCard(title = "4-Channel Volume Mixer") {
            VolumeSliderRow("Media", mediaVol, onChange = { mediaVol = it }) {
                engine.setStreamPercent(AudioManager.STREAM_MUSIC, mediaVol.toInt(), false)
            }
            VolumeSliderRow("Ringtone", ringVol, onChange = { ringVol = it }) {
                engine.setStreamPercent(AudioManager.STREAM_RING, ringVol.toInt(), false)
            }
            VolumeSliderRow("Alarm", alarmVol, onChange = { alarmVol = it }) {
                engine.setStreamPercent(AudioManager.STREAM_ALARM, alarmVol.toInt(), false)
            }
            VolumeSliderRow("Notifications", notifVol, onChange = { notifVol = it }) {
                engine.setStreamPercent(AudioManager.STREAM_NOTIFICATION, notifVol.toInt(), false)
            }
        }

        // Live Battery & Storage/RAM Diagnostics
        PowerSectionCard(
            title = "Live Device Health",
            trailing = {
                IconButton(onClick = {
                    battery = engine.getBatterySnapshot()
                    storageRam = engine.getStorageRamSnapshot()
                    onStatus("Diagnostics refreshed.")
                }) {
                    Icon(Icons.Filled.Refresh, contentDescription = "Refresh health", tint = glass.accent)
                }
            },
        ) {
            val battPct = battery.level / 100f
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Filled.BatteryChargingFull, contentDescription = null, tint = glass.accent, modifier = Modifier.size(20.dp))
                Text(
                    "Battery ${battery.level}% · ${battery.source} · ${battery.health}",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }
            Spacer(Modifier.height(4.dp))
            LinearProgressIndicator(
                progress = { battPct },
                modifier = Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(4.dp)),
                color = if (battery.level < 20) MaterialTheme.colorScheme.error else glass.accent,
                trackColor = glass.glassBorder,
            )
            Text(
                "Temp: ${String.format(Locale.US, "%.1f", battery.tempC)}°C · Voltage: ${battery.voltageMv} mV · ${battery.technology}",
                style = MaterialTheme.typography.bodySmall,
                color = Muted,
            )
            Spacer(Modifier.height(10.dp))
            val usedStor = (storageRam.storageTotalGb - storageRam.storageFreeGb).coerceAtLeast(0.0)
            val storRatio = (usedStor / storageRam.storageTotalGb.coerceAtLeast(1.0)).toFloat().coerceIn(0f, 1f)
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Filled.Storage, contentDescription = null, tint = glass.secondaryAccent, modifier = Modifier.size(18.dp))
                Text(
                    "Storage: ${String.format(Locale.US, "%.1f", storageRam.storageFreeGb)} GB free / ${String.format(Locale.US, "%.1f", storageRam.storageTotalGb)} GB",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }
            Spacer(Modifier.height(4.dp))
            LinearProgressIndicator(
                progress = { storRatio },
                modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(3.dp)),
                color = glass.secondaryAccent,
                trackColor = glass.glassBorder,
            )
            Spacer(Modifier.height(8.dp))
            val usedRam = (storageRam.ramTotalMb - storageRam.ramFreeMb).coerceAtLeast(0L)
            val ramRatio = (usedRam.toFloat() / storageRam.ramTotalMb.coerceAtLeast(1L)).coerceIn(0f, 1f)
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Filled.Memory, contentDescription = null, tint = glass.accent, modifier = Modifier.size(18.dp))
                Text(
                    "RAM: ${storageRam.ramFreeMb} MB free / ${storageRam.ramTotalMb} MB" + if (storageRam.lowMemory) " (Low)" else "",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }
            Spacer(Modifier.height(4.dp))
            LinearProgressIndicator(
                progress = { ramRatio },
                modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(3.dp)),
                color = glass.accent,
                trackColor = glass.glassBorder,
            )
        }

        // System Control Panels Grid (12 real Android OS panels)
        PowerSectionCard(title = "A-to-Z System Control Panels") {
            val panels = listOf(
                Triple(Icons.Filled.Wifi, "Wi-Fi Panel") { engine.openWifiPanel() },
                Triple(Icons.Filled.Bluetooth, "Bluetooth") { engine.openBluetoothSettings() },
                Triple(Icons.Filled.WifiTethering, "Hotspot") { engine.openHotspotSettings() },
                Triple(Icons.Filled.CellTower, "Mobile Data") { engine.openMobileDataSettings() },
                Triple(Icons.Filled.AirplanemodeActive, "Airplane") { engine.openAirplaneSettings() },
                Triple(Icons.Filled.LocationOn, "GPS / Loc") { engine.openLocationSettings() },
                Triple(Icons.Filled.DoNotDisturbOn, "DND Access") { engine.openDndSettings() },
                Triple(Icons.Filled.VolumeOff, "Volume UI") { engine.openVolumePanel() },
                Triple(Icons.Filled.BatteryChargingFull, "Power Saver") { engine.openBatterySaverSettings() },
                Triple(Icons.Filled.Nfc, "NFC") { engine.openNfcSettings() },
                Triple(Icons.Filled.SettingsAccessibility, "Accessibility") { engine.openAccessibilitySettings() },
                Triple(Icons.Filled.Code, "Dev Options") { engine.openDevOptions() },
                Triple(Icons.Filled.Storage, "Storage") { engine.openStorageSettings() },
                Triple(Icons.Filled.Apps, "All Apps") { engine.openAppsSettings() },
                Triple(Icons.Filled.PhoneAndroid, "Display") { engine.openDisplaySettings() },
                Triple(Icons.Filled.Settings, "Date & Time") { engine.openDateSettings() },
            )
            panels.chunked(4).forEach { row ->
                Row(
                    modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    row.forEach { (icon, label, action) ->
                        PowerPanelTile(
                            icon = icon,
                            label = label,
                            onClick = {
                                engine.vibrate(15L)
                                action()
                            },
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }
        }
        Spacer(Modifier.height(16.dp))
    }
}

@Composable
internal fun PowerSectionCard(
    title: String,
    trailing: (@Composable () -> Unit)? = null,
    content: @Composable () -> Unit,
) {
    val glass = RinGlass
    val shape = RoundedCornerShape(20.dp)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(Brush.linearGradient(listOf(glass.glassFillElevated, glass.glassFill)), shape)
            .border(1.dp, glass.glassBorder, shape)
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurface,
            )
            trailing?.invoke()
        }
        content()
    }
}

@Composable
internal fun PowerToggleTile(
    icon: ImageVector,
    label: String,
    value: String,
    active: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val glass = RinGlass
    val shape = RoundedCornerShape(16.dp)
    Column(
        modifier = modifier
            .heightIn(min = 78.dp)
            .clip(shape)
            .background(
                if (active) Brush.linearGradient(listOf(glass.accent.copy(alpha = 0.28f), glass.secondaryAccent.copy(alpha = 0.22f)))
                else Brush.linearGradient(listOf(glass.glassFill, glass.glassFill)),
                shape,
            )
            .border(1.dp, if (active) glass.accent.copy(alpha = 0.7f) else glass.glassBorder, shape)
            .clickable(onClick = onClick)
            .padding(10.dp),
        verticalArrangement = Arrangement.SpaceBetween,
        horizontalAlignment = Alignment.Start,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = if (active) glass.accent else Muted,
            modifier = Modifier.size(22.dp),
        )
        Column {
            Text(label, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurface, maxLines = 1)
            Text(value, style = MaterialTheme.typography.labelSmall, color = if (active) glass.accent else Muted, maxLines = 1)
        }
    }
}

@Composable
internal fun PowerPanelTile(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val glass = RinGlass
    val shape = RoundedCornerShape(14.dp)
    Column(
        modifier = modifier
            .heightIn(min = 66.dp)
            .clip(shape)
            .background(glass.glassFill, shape)
            .border(1.dp, glass.glassBorder, shape)
            .clickable(onClick = onClick)
            .padding(horizontal = 4.dp, vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Icon(icon, contentDescription = label, tint = glass.accent, modifier = Modifier.size(20.dp))
        Spacer(Modifier.height(4.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
internal fun PowerSmallChip(
    label: String,
    active: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val glass = RinGlass
    val shape = RoundedCornerShape(50)
    Box(
        modifier = modifier
            .heightIn(min = 48.dp)
            .clip(shape)
            .background(if (active) glass.accent.copy(alpha = 0.25f) else glass.glassFill, shape)
            .border(1.dp, if (active) glass.accent else glass.glassBorder, shape)
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
            color = if (active) glass.accent else MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
        )
    }
}

@Composable
private fun VolumeSliderRow(
    label: String,
    value: Float,
    onChange: (Float) -> Unit,
    onDone: () -> Unit,
) {
    val glass = RinGlass
    Column(Modifier.fillMaxWidth()) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurface)
            Text("${value.toInt()}%", style = MaterialTheme.typography.labelSmall, color = glass.accent)
        }
        Slider(
            value = value,
            onValueChange = onChange,
            onValueChangeFinished = onDone,
            valueRange = 0f..100f,
            colors = SliderDefaults.colors(thumbColor = glass.accent, activeTrackColor = glass.accent),
        )
    }
}
