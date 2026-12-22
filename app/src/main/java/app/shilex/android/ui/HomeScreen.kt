package app.shilex.android.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Psychology
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.ScreenshotMonitor
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.WbSunny
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.shilex.android.Branding
import app.shilex.android.assistant.Emotion
import app.shilex.android.assistant.PersonalityMode
import app.shilex.android.assistant.Phase
import app.shilex.android.assistant.UiState
import app.shilex.android.control.ControlService
import app.shilex.android.control.ControlSession
import app.shilex.android.data.OrbDesign
import app.shilex.android.data.UiLayoutStyle
import app.shilex.android.local.LocalPhase
import app.shilex.android.task.BackgroundEngineStatus
import app.shilex.android.task.Task
import app.shilex.android.tools.WeatherSnapshot
import java.time.LocalTime

private data class HomeStatus(
    val pillLabel: String,
    val minimalStatus: String,
    val hint: String,
    val phase: Phase,
    val live: Boolean,
)

private fun resolveHomeStatus(
    aiName: String,
    state: UiState,
    local: LocalPhase,
    controlSessionActive: Boolean,
): HomeStatus = when {
    local == LocalPhase.Listening -> HomeStatus(
        pillLabel = "MIC ON · Listening…",
        minimalStatus = "listening",
        hint = "Drag orb to rotate · Speak in Bengali, Banglish, or English",
        phase = Phase.Listening,
        live = true,
    )
    local == LocalPhase.Doing -> HomeStatus(
        pillLabel = "$aiName WORKING · Executing…",
        minimalStatus = "thinking",
        hint = "Completing your phone task now",
        phase = Phase.Connecting,
        live = true,
    )
    local == LocalPhase.Speaking -> HomeStatus(
        pillLabel = "$aiName SPEAKING",
        minimalStatus = "speaking",
        hint = "Speak or tap orb to interrupt · Drag to rotate",
        phase = Phase.Speaking,
        live = true,
    )
    state.phase == Phase.Connecting -> HomeStatus(
        pillLabel = "CONNECTING…",
        minimalStatus = "connecting",
        hint = "Connecting to ${state.activeProvider.displayName}",
        phase = Phase.Connecting,
        live = true,
    )
    state.phase == Phase.Listening -> HomeStatus(
        pillLabel = "MIC ON · Listening…",
        minimalStatus = "listening",
        hint = "Listening continuously · Say \"Rabbit stop\" to pause",
        phase = Phase.Listening,
        live = true,
    )
    state.phase == Phase.Speaking -> HomeStatus(
        pillLabel = "$aiName SPEAKING",
        minimalStatus = "speaking",
        hint = "Speak or tap orb to interrupt · Drag to rotate",
        phase = Phase.Speaking,
        live = true,
    )
    !state.hasKey && state.problem != null -> HomeStatus(
        pillLabel = "SETUP KEY IN SETTINGS",
        minimalStatus = "add your api key in settings",
        hint = state.problem,
        phase = Phase.Off,
        live = false,
    )
    state.problem != null -> HomeStatus(
        pillLabel = "CONNECTION / MIC NOTICE",
        minimalStatus = "temporary connection or microphone error",
        hint = state.problem,
        phase = Phase.Off,
        live = false,
    )
    controlSessionActive -> HomeStatus(
        pillLabel = "$aiName ACTIVE · Ready",
        minimalStatus = "standby",
        hint = "Drag orb to rotate · Give your next command",
        phase = Phase.Off,
        live = false,
    )
    else -> HomeStatus(
        pillLabel = "${aiName.uppercase()} READY · Tap to Talk",
        minimalStatus = "standby",
        hint = "Drag orb to rotate · Tap orb or mic to talk",
        phase = Phase.Off,
        live = false,
    )
}

private fun timeOfDayGreeting(userLabel: String): String {
    val h = LocalTime.now().hour
    val prefix = when (h) {
        in 5..11 -> "Good morning"
        in 12..16 -> "Good afternoon"
        in 17..21 -> "Good evening"
        else -> "Welcome back"
    }
    return "$prefix, $userLabel"
}

/**
 * Multi-Layout Home Screen for RIN AI supporting:
 * 1. [UiLayoutStyle.COSMIC_STUDIO]: Interactive 3D orb centerpiece, top Chat/Settings, Weather, 3 quick tiles.
 * 2. [UiLayoutStyle.MINIMAL_MONOCHROME]: Clean centered orb, monospace status line, plain "settings" button, long-press debug row.
 * 3. [UiLayoutStyle.COMPANION_CARD]: Rotatable orb with companion bond score, active mood pill, and quick conversation starters.
 */
@Composable
fun HomeScreen(
    aiName: String,
    userNickname: String,
    userName: String,
    memoryCount: Int,
    bondScore: Int,
    replyLanguage: String,
    weather: WeatherSnapshot?,
    state: UiState,
    localPhase: LocalPhase,
    level: Float,
    emotion: Emotion,
    personality: PersonalityMode,
    orbDesign: OrbDesign,
    uiLayoutStyle: UiLayoutStyle,
    animationsEnabled: Boolean,
    lowEndSmoothMode: Boolean,
    backgroundStatus: BackgroundEngineStatus,
    task: Task?,
    onOrbOrMicClick: () -> Unit,
    onInterrupt: () -> Unit,
    onRefreshStatus: () -> Unit,
    onRefreshWeather: () -> Unit,
    onOpenChat: () -> Unit,
    onSendStarter: (String) -> Unit,
    onOpenSettingsCategory: (SettingsDest) -> Unit,
) {
    val controlActive by ControlSession.active.collectAsStateWithLifecycle()

    LifecycleResumeEffect(Unit) {
        onRefreshStatus()
        onPauseOrDispose { }
    }

    val now = resolveHomeStatus(aiName, state, localPhase, controlActive)
    val hasProblem = state.problem != null && !now.live
    val displayTitleName = userNickname.ifBlank { userName }.ifBlank { aiName }
    val accessibilityOn = ControlService.instance != null || backgroundStatus.accessibilityConnected

    when (uiLayoutStyle.archetype) {
        app.shilex.android.data.HomeArchetype.MINIMAL_FOCUS -> MinimalHomeLayout(
            aiName = aiName,
            state = state,
            now = now,
            hasProblem = hasProblem,
            level = level,
            emotion = emotion,
            orbDesign = orbDesign,
            animationsEnabled = animationsEnabled,
            lowEndSmoothMode = lowEndSmoothMode,
            onOrbClick = { if (now.phase == Phase.Speaking) onInterrupt() else onOrbOrMicClick() },
            onOpenSettings = { onOpenSettingsCategory(SettingsDest.Hub) },
            onOpenChat = onOpenChat,
        )
        app.shilex.android.data.HomeArchetype.COMPANION_DOCK,
        app.shilex.android.data.HomeArchetype.COMMAND_SPLIT,
        -> CompanionHomeLayout(
            aiName = aiName,
            displayTitleName = displayTitleName,
            bondScore = bondScore,
            weather = if (uiLayoutStyle.showWeather) weather else null,
            now = now,
            hasProblem = hasProblem,
            level = level,
            emotion = emotion,
            personality = personality,
            orbDesign = orbDesign,
            animationsEnabled = animationsEnabled,
            lowEndSmoothMode = lowEndSmoothMode,
            task = task,
            onOrbOrMicClick = onOrbOrMicClick,
            onInterrupt = onInterrupt,
            onRefreshWeather = onRefreshWeather,
            onSendStarter = onSendStarter,
            onOpenSettingsCategory = onOpenSettingsCategory,
        )
        app.shilex.android.data.HomeArchetype.COSMIC_ORB,
        app.shilex.android.data.HomeArchetype.PRO_DASHBOARD,
        app.shilex.android.data.HomeArchetype.FLOATING_VOICE,
        app.shilex.android.data.HomeArchetype.ZEN_COMPACT,
        -> CosmicStudioHomeLayout(
            aiName = aiName,
            displayTitleName = displayTitleName,
            memoryCount = memoryCount,
            replyLanguage = replyLanguage,
            weather = weather,
            now = now,
            hasProblem = hasProblem,
            level = level,
            emotion = emotion,
            personality = personality,
            orbDesign = orbDesign,
            uiLayoutStyle = uiLayoutStyle,
            animationsEnabled = animationsEnabled,
            lowEndSmoothMode = lowEndSmoothMode,
            accessibilityOn = accessibilityOn,
            task = task,
            onOrbOrMicClick = onOrbOrMicClick,
            onInterrupt = onInterrupt,
            onRefreshWeather = onRefreshWeather,
            onOpenChat = onOpenChat,
            onOpenSettingsCategory = onOpenSettingsCategory,
        )
    }
}

@Composable
private fun CosmicStudioHomeLayout(
    aiName: String,
    displayTitleName: String,
    memoryCount: Int,
    replyLanguage: String,
    weather: WeatherSnapshot?,
    now: HomeStatus,
    hasProblem: Boolean,
    level: Float,
    emotion: Emotion,
    personality: PersonalityMode,
    orbDesign: OrbDesign,
    uiLayoutStyle: UiLayoutStyle,
    animationsEnabled: Boolean,
    lowEndSmoothMode: Boolean,
    accessibilityOn: Boolean,
    task: Task?,
    onOrbOrMicClick: () -> Unit,
    onInterrupt: () -> Unit,
    onRefreshWeather: () -> Unit,
    onOpenChat: () -> Unit,
    onOpenSettingsCategory: (SettingsDest) -> Unit,
) {
    val glass = RinGlass
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 640.dp)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(
                    onClick = onOpenChat,
                    modifier = Modifier.testTag("home_chat_button"),
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.Chat,
                        contentDescription = "Open Chat",
                        tint = MaterialTheme.colorScheme.onBackground,
                    )
                }
                Column(
                    modifier = Modifier.weight(1f),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(
                        text = timeOfDayGreeting(displayTitleName),
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onBackground,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Spacer(Modifier.height(2.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Icon(
                            imageVector = if (personality == PersonalityMode.GIRLFRIEND_MODE || personality == PersonalityMode.BOYFRIEND_MODE) {
                                Icons.Filled.Favorite
                            } else {
                                Icons.Filled.AutoAwesome
                            },
                            contentDescription = null,
                            tint = glass.accent,
                            modifier = Modifier.size(13.dp),
                        )
                        Text(
                            text = "$aiName · ${personality.label} · ${emotion.label}",
                            style = MaterialTheme.typography.bodySmall,
                            color = Muted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                IconButton(
                    onClick = { onOpenSettingsCategory(SettingsDest.Hub) },
                    modifier = Modifier.testTag("home_settings_gear"),
                ) {
                    Icon(
                        imageVector = Icons.Filled.Settings,
                        contentDescription = "Open Settings",
                        tint = MaterialTheme.colorScheme.onBackground,
                    )
                }
            }

            if (uiLayoutStyle.showDashboardMetrics) {
                Spacer(Modifier.height(8.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    HomeMetricChip("Control", if (accessibilityOn) "ON" else "OFF", accessibilityOn, Modifier.weight(1f))
                    HomeMetricChip("Memories", "$memoryCount", memoryCount > 0, Modifier.weight(1f))
                    HomeMetricChip("Lang", replyLanguage.uppercase(), true, Modifier.weight(1f))
                }
            }

            Spacer(Modifier.height(6.dp))

            Box(
                modifier = Modifier
                    .size(uiLayoutStyle.orbSizeDp.dp)
                    .semantics { contentDescription = "$aiName 3D orb: ${now.pillLabel}" }
                    .testTag("rin_character_avatar")
                    .clickable(remember { MutableInteractionSource() }, indication = null) {
                        if (now.phase == Phase.Speaking) onInterrupt() else onOrbOrMicClick()
                    },
                contentAlignment = Alignment.Center,
            ) {
                ParticleOrb(
                    phase = now.phase,
                    emotion = emotion,
                    level = level,
                    animationsEnabled = animationsEnabled,
                    orbDesign = orbDesign,
                    lowEndSmoothMode = lowEndSmoothMode,
                    interactiveRotation = true,
                    modifier = Modifier.fillMaxSize(),
                )
            }

            val pillColor = when {
                hasProblem -> Warning
                now.live -> glass.accent
                else -> glass.secondaryAccent
            }
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .background(glass.glassFillElevated, RoundedCornerShape(50))
                    .border(1.dp, pillColor.copy(alpha = 0.45f), RoundedCornerShape(50))
                    .clickable { if (now.phase == Phase.Speaking) onInterrupt() else onOrbOrMicClick() }
                    .heightIn(min = 48.dp)
                    .padding(horizontal = 18.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Box(Modifier.size(8.dp).background(pillColor, CircleShape))
                AnimatedContent(now.pillLabel, label = "orb_pill") { label ->
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            Spacer(Modifier.height(6.dp))
            Text(
                text = now.hint,
                style = MaterialTheme.typography.bodySmall,
                color = if (hasProblem) Warning else Muted,
                textAlign = TextAlign.Center,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(horizontal = 12.dp),
            )

            val recentTask = task?.takeIf { now.live || System.currentTimeMillis() - it.at < TASK_SHOWN_MS }
            if (recentTask != null) {
                Spacer(Modifier.height(14.dp))
                TaskCard(recentTask, Modifier.fillMaxWidth())
            }

            if (uiLayoutStyle.showWeather) {
                Spacer(Modifier.height(16.dp))
                WeatherCard(snapshot = weather, onRefresh = onRefreshWeather)
            }

            Spacer(Modifier.height(12.dp))
            HomePowerDock()
            Spacer(Modifier.height(12.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                HomeQuickTile(
                    icon = Icons.Filled.ScreenshotMonitor,
                    title = "Screen",
                    subtitle = if (accessibilityOn) "Control Active" else "Tap to setup",
                    highlight = accessibilityOn,
                    onClick = { onOpenSettingsCategory(SettingsDest.ControlAndSecurity) },
                    modifier = Modifier.weight(1f).testTag("home_tile_screen"),
                )
                HomeQuickTile(
                    icon = Icons.Filled.Psychology,
                    title = "Memories",
                    subtitle = if (memoryCount == 0) "Recall Core" else "$memoryCount saved",
                    highlight = memoryCount > 0,
                    onClick = { onOpenSettingsCategory(SettingsDest.MemoryAndVoice) },
                    modifier = Modifier.weight(1f).testTag("home_tile_memories"),
                )
                HomeQuickTile(
                    icon = Icons.Filled.Language,
                    title = "Persona",
                    subtitle = "${if (replyLanguage == "bn") "BN" else if (replyLanguage == "en") "EN" else "Auto"} · ${personality.label.substringBefore(" ")}",
                    highlight = personality == PersonalityMode.GIRLFRIEND_MODE || personality == PersonalityMode.BOYFRIEND_MODE,
                    onClick = { onOpenSettingsCategory(SettingsDest.PersonaAndVoice) },
                    modifier = Modifier.weight(1f).testTag("home_tile_mode"),
                )
            }

            Spacer(Modifier.height(14.dp))
            DeveloperCreditFooter()
            Spacer(Modifier.height(10.dp))
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun MinimalHomeLayout(
    aiName: String,
    state: UiState,
    now: HomeStatus,
    hasProblem: Boolean,
    level: Float,
    emotion: Emotion,
    orbDesign: OrbDesign,
    animationsEnabled: Boolean,
    lowEndSmoothMode: Boolean,
    onOrbClick: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenChat: () -> Unit,
) {
    var showDebug by remember { mutableStateOf(false) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 24.dp, vertical = 18.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().align(Alignment.TopCenter),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "chat",
                style = MaterialTheme.typography.bodyMedium.copy(fontFamily = FontFamily.Monospace, letterSpacing = 1.sp),
                color = Muted,
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .clickable(onClick = onOpenChat)
                    .padding(horizontal = 12.dp, vertical = 12.dp)
                    .testTag("minimal_chat_link"),
            )
            Text(
                text = "settings",
                style = MaterialTheme.typography.bodyMedium.copy(fontFamily = FontFamily.Monospace, letterSpacing = 1.sp),
                color = MaterialTheme.colorScheme.onBackground,
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .clickable(onClick = onOpenSettings)
                    .padding(horizontal = 12.dp, vertical = 12.dp)
                    .testTag("minimal_settings_link"),
            )
        }

        Column(
            modifier = Modifier.align(Alignment.Center).widthIn(max = 520.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Box(
                modifier = Modifier
                    .size(310.dp)
                    .semantics { contentDescription = "$aiName 3D orb: ${now.minimalStatus}" }
                    .testTag("rin_character_avatar")
                    .clickable(remember { MutableInteractionSource() }, indication = null, onClick = onOrbClick),
                contentAlignment = Alignment.Center,
            ) {
                ParticleOrb(
                    phase = now.phase,
                    emotion = emotion,
                    level = level,
                    animationsEnabled = animationsEnabled,
                    orbDesign = orbDesign,
                    lowEndSmoothMode = lowEndSmoothMode,
                    interactiveRotation = true,
                    modifier = Modifier.fillMaxSize(),
                )
            }

            Spacer(Modifier.height(22.dp))

            Text(
                text = now.minimalStatus,
                style = MaterialTheme.typography.bodyMedium.copy(
                    fontFamily = FontFamily.Monospace,
                    letterSpacing = 2.sp,
                    fontWeight = FontWeight.Medium,
                ),
                color = if (hasProblem) Warning else MaterialTheme.colorScheme.onBackground,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .combinedClickable(
                        onClick = onOrbClick,
                        onLongClick = { showDebug = !showDebug },
                    )
                    .padding(horizontal = 16.dp, vertical = 12.dp)
                    .testTag("minimal_status_text"),
            )

            Text(
                text = "drag to rotate · tap to talk",
                style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                color = Muted,
                textAlign = TextAlign.Center,
            )

            Spacer(Modifier.height(16.dp))
            HomePowerHubPill()

            AnimatedVisibility(visible = showDebug) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surface,
                    modifier = Modifier.padding(top = 14.dp).fillMaxWidth(),
                ) {
                    Text(
                        text = "provider=${state.activeProvider.id} | model=${state.activeModel} | orb=${orbDesign.id} | phase=${now.phase.name} | mic_level=${"%.2f".format(level)}",
                        style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace, fontSize = 11.sp),
                        color = Muted,
                        modifier = Modifier.padding(12.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun CompanionHomeLayout(
    aiName: String,
    displayTitleName: String,
    bondScore: Int,
    weather: WeatherSnapshot?,
    now: HomeStatus,
    hasProblem: Boolean,
    level: Float,
    emotion: Emotion,
    personality: PersonalityMode,
    orbDesign: OrbDesign,
    animationsEnabled: Boolean,
    lowEndSmoothMode: Boolean,
    task: Task?,
    onOrbOrMicClick: () -> Unit,
    onInterrupt: () -> Unit,
    onRefreshWeather: () -> Unit,
    onSendStarter: (String) -> Unit,
    onOpenSettingsCategory: (SettingsDest) -> Unit,
) {
    val glass = RinGlass
    val starters = listOf(
        "কেমন আছো জান?" to "Heart check-in",
        "Summarize my day" to "Quick daily brief",
        "Play relaxing music" to "Instant playback",
    )

    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 640.dp)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Surface(
                    shape = RoundedCornerShape(50),
                    color = glass.accent.copy(alpha = 0.16f),
                    modifier = Modifier.border(1.dp, glass.accent.copy(alpha = 0.40f), RoundedCornerShape(50)),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Icon(Icons.Filled.Favorite, contentDescription = null, tint = glass.accent, modifier = Modifier.size(14.dp))
                        Text(
                            "$aiName · Bond $bondScore",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onBackground,
                        )
                    }
                }
                IconButton(onClick = { onOpenSettingsCategory(SettingsDest.Hub) }) {
                    Icon(Icons.Filled.Settings, contentDescription = "Open Settings", tint = MaterialTheme.colorScheme.onBackground)
                }
            }

            Spacer(Modifier.height(6.dp))
            Text(
                text = timeOfDayGreeting(displayTitleName),
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onBackground,
            )
            Text(
                text = "${personality.label} · Feeling ${emotion.label} (${emotion.bnLabel})",
                style = MaterialTheme.typography.bodySmall,
                color = Muted,
            )

            Box(
                modifier = Modifier
                    .size(230.dp)
                    .semantics { contentDescription = "$aiName 3D orb: ${now.pillLabel}" }
                    .testTag("rin_character_avatar")
                    .clickable(remember { MutableInteractionSource() }, indication = null) {
                        if (now.phase == Phase.Speaking) onInterrupt() else onOrbOrMicClick()
                    },
                contentAlignment = Alignment.Center,
            ) {
                ParticleOrb(
                    phase = now.phase,
                    emotion = emotion,
                    level = level,
                    animationsEnabled = animationsEnabled,
                    orbDesign = orbDesign,
                    lowEndSmoothMode = lowEndSmoothMode,
                    interactiveRotation = true,
                    modifier = Modifier.fillMaxSize(),
                )
            }

            Text(
                text = now.pillLabel,
                style = MaterialTheme.typography.titleMedium,
                color = if (hasProblem) Warning else glass.accent,
            )
            Text(
                text = now.hint,
                style = MaterialTheme.typography.bodySmall,
                color = Muted,
                textAlign = TextAlign.Center,
            )

            Spacer(Modifier.height(14.dp))
            WeatherCard(snapshot = weather, onRefresh = onRefreshWeather)

            Spacer(Modifier.height(12.dp))
            HomePowerDock()

            if (task != null && (now.live || System.currentTimeMillis() - task.at < TASK_SHOWN_MS)) {
                Spacer(Modifier.height(12.dp))
                TaskCard(task, Modifier.fillMaxWidth())
            }

            Spacer(Modifier.height(14.dp))
            Text(
                text = "QUICK CONVERSATION STARTERS",
                style = MaterialTheme.typography.titleSmall,
                color = Muted,
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(8.dp))
            starters.forEach { (prompt, subtitle) ->
                Surface(
                    onClick = { onSendStarter(prompt) },
                    shape = MaterialTheme.shapes.medium,
                    color = glass.glassFill,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 4.dp)
                        .border(1.dp, glass.glassBorder, MaterialTheme.shapes.medium),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(prompt, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
                            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = Muted)
                        }
                        Icon(Icons.AutoMirrored.Filled.Chat, contentDescription = null, tint = glass.accent, modifier = Modifier.size(18.dp))
                    }
                }
            }
            Spacer(Modifier.height(12.dp))
            DeveloperCreditFooter()
        }
    }
}

@Composable
private fun DeveloperCreditFooter() {
    val context = LocalContext.current
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .clickable { Branding.openDeveloperTikTok(context) }
            .heightIn(min = 48.dp)
            .padding(horizontal = 14.dp, vertical = 10.dp)
            .testTag("home_developer_tiktok_link"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Text(
            text = "${Branding.APP_NAME} · ${Branding.DEVELOPER_NAME} · ${Branding.DEVELOPER_TIKTOK_HANDLE}",
            style = MaterialTheme.typography.labelMedium,
            color = Muted,
        )
    }
}

@Composable
private fun WeatherCard(
    snapshot: WeatherSnapshot?,
    onRefresh: () -> Unit,
) {
    val glass = RinGlass
    val shape = MaterialTheme.shapes.medium
    val city = snapshot?.city ?: Branding.DEVELOPER_CITY
    val temp = snapshot?.tempC?.let { "${it}°C" } ?: "--°C"
    val condition = snapshot?.condition ?: "Live Weather"
    val detail = if (snapshot != null) {
        "Feels ${snapshot.feelsLikeC}° · H ${snapshot.highC}° · L ${snapshot.lowC}° · ${snapshot.humidityPercent}% humidity"
    } else {
        "Tap refresh for live $city weather"
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(Brush.linearGradient(listOf(glass.glassFillElevated, glass.glassFill)), shape)
            .border(1.dp, glass.glassBorder, shape)
            .clickable(onClick = onRefresh)
            .padding(horizontal = 16.dp, vertical = 14.dp)
            .testTag("weather_card"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(
            text = temp,
            style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
            color = MaterialTheme.colorScheme.onSurface,
        )
        Column(Modifier.weight(1f)) {
            Text("$condition · $city", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(detail, style = MaterialTheme.typography.bodySmall, color = Muted, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        IconButton(onClick = onRefresh) {
            Icon(
                imageVector = if (snapshot == null) Icons.Filled.Refresh else Icons.Filled.WbSunny,
                contentDescription = "Refresh weather",
                tint = glass.accent,
            )
        }
    }
}

@Composable
private fun HomeQuickTile(
    icon: ImageVector,
    title: String,
    subtitle: String,
    highlight: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val glass = RinGlass
    val shape = MaterialTheme.shapes.medium
    val borderColor = if (highlight) glass.accent.copy(alpha = 0.45f) else glass.glassBorder

    Column(
        modifier = modifier
            .heightIn(min = 82.dp)
            .clip(shape)
            .background(glass.glassFill, shape)
            .border(1.dp, borderColor, shape)
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 12.dp),
        horizontalAlignment = Alignment.Start,
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = if (highlight) glass.accent else Muted,
            modifier = Modifier.size(20.dp),
        )
        Spacer(Modifier.height(6.dp))
        Text(title, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text(subtitle, style = MaterialTheme.typography.bodySmall, color = Muted, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun HomeMetricChip(label: String, value: String, active: Boolean, modifier: Modifier = Modifier) {
    val glass = RinGlass
    val shape = RoundedCornerShape(12.dp)
    Column(
        modifier = modifier
            .clip(shape)
            .background(glass.glassFill, shape)
            .border(1.dp, if (active) glass.accent.copy(alpha = 0.45f) else glass.glassBorder, shape)
            .padding(horizontal = 10.dp, vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(value, style = MaterialTheme.typography.titleMedium, color = if (active) glass.accent else MaterialTheme.colorScheme.onSurface)
        Text(label, style = MaterialTheme.typography.bodySmall, color = Muted, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun HomePowerHubPill() {
    val glass = RinGlass
    val shape = RoundedCornerShape(50)
    Row(
        modifier = Modifier
            .heightIn(min = 48.dp)
            .clip(shape)
            .background(Brush.linearGradient(listOf(glass.accent.copy(alpha = 0.24f), glass.secondaryAccent.copy(alpha = 0.20f))), shape)
            .border(1.dp, glass.accent.copy(alpha = 0.55f), shape)
            .clickable { app.shilex.android.power.PowerHubBridge.open(app.shilex.android.power.PowerTab.Controls) }
            .padding(horizontal = 18.dp, vertical = 10.dp)
            .testTag("home_open_power_hub"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Icon(Icons.Filled.AutoAwesome, contentDescription = null, tint = glass.accent, modifier = Modifier.size(18.dp))
        Text(
            text = "A-to-Z Command Hub · 32+ Tools",
            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
            color = MaterialTheme.colorScheme.onSurface,
        )
    }
}

@Composable
private fun HomePowerDock() {
    val glass = RinGlass
    val shape = MaterialTheme.shapes.medium
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(Brush.linearGradient(listOf(glass.glassFillElevated, glass.glassFill)), shape)
            .border(1.dp, glass.accent.copy(alpha = 0.35f), shape)
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable { app.shilex.android.power.PowerHubBridge.open(app.shilex.android.power.PowerTab.Controls) }
                .testTag("home_power_hub_banner"),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Icon(Icons.Filled.AutoAwesome, contentDescription = null, tint = glass.accent, modifier = Modifier.size(16.dp))
                Text(
                    text = "A-to-Z Control Hub",
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }
            Text(
                text = "32+ Tools →",
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                color = glass.accent,
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            DockChip("Controls", app.shilex.android.power.PowerTab.Controls, Modifier.weight(1f))
            DockChip("Macros", app.shilex.android.power.PowerTab.Macros, Modifier.weight(1f))
            DockChip("Tools", app.shilex.android.power.PowerTab.Tools, Modifier.weight(1f))
            DockChip("Utils", app.shilex.android.power.PowerTab.Utils, Modifier.weight(1f))
            DockChip("Compass", app.shilex.android.power.PowerTab.Sensors, Modifier.weight(1f))
        }
    }
}

@Composable
private fun DockChip(label: String, tab: app.shilex.android.power.PowerTab, modifier: Modifier = Modifier) {
    val glass = RinGlass
    val shape = RoundedCornerShape(12.dp)
    Box(
        modifier = modifier
            .heightIn(min = 48.dp)
            .clip(shape)
            .background(glass.glassFill, shape)
            .border(1.dp, glass.glassBorder, shape)
            .clickable { app.shilex.android.power.PowerHubBridge.open(tab) }
            .padding(horizontal = 4.dp, vertical = 8.dp)
            .testTag("home_dock_${tab.name.lowercase()}"),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

private const val TASK_SHOWN_MS = 2 * 60_000L
