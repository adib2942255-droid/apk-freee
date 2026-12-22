package app.shilex.android.ui

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.shilex.android.Branding
import com.example.R
import app.shilex.android.assistant.AssistantViewModel
import app.shilex.android.assistant.Emotion
import app.shilex.android.assistant.PersonalityMode
import app.shilex.android.assistant.Phase
import app.shilex.android.assistant.UiState
import app.shilex.android.data.FontColorOption
import app.shilex.android.data.FontStyleOption
import app.shilex.android.data.OrbDesign
import app.shilex.android.data.UiLayoutStyle
import app.shilex.android.local.ActivityLog
import app.shilex.android.local.LocalPhase
import app.shilex.android.task.BackgroundEngineStatus
import app.shilex.android.task.Task
import app.shilex.android.tools.WeatherSnapshot
import kotlinx.coroutines.delay

private enum class Tab(val label: String, val icon: ImageVector) {
    Home("Home", Icons.Filled.Home),
    Chat("Chat", Icons.AutoMirrored.Filled.Chat),
    Settings("Settings", Icons.Filled.Settings),
    Updates("Updates", Icons.AutoMirrored.Filled.List),
}

@Composable
fun ShilexApp(assistant: AssistantViewModel) {
    val state by assistant.state.collectAsStateWithLifecycle()
    val localPhase by assistant.localPhase.collectAsStateWithLifecycle()
    val activity by assistant.activity.collectAsStateWithLifecycle()
    val level by assistant.level.collectAsStateWithLifecycle()
    val task by assistant.task.collectAsStateWithLifecycle()
    val emotion by assistant.emotion.collectAsStateWithLifecycle()
    val personality by assistant.personality.collectAsStateWithLifecycle()
    val bgStatus by assistant.backgroundStatus.collectAsStateWithLifecycle()
    val weather by assistant.weatherFlow.collectAsStateWithLifecycle()
    val aiName by assistant.aiNameFlow.collectAsStateWithLifecycle()
    val userNickname by assistant.userNicknameFlow.collectAsStateWithLifecycle()
    val userName by assistant.userNameFlow.collectAsStateWithLifecycle()
    val memories by assistant.memoriesFlow.collectAsStateWithLifecycle()
    val learnedActions by assistant.learnedActionsFlow.collectAsStateWithLifecycle()
    val tasksCompleted by assistant.tasksCompletedFlow.collectAsStateWithLifecycle()
    val interactionCount by assistant.interactionCountFlow.collectAsStateWithLifecycle()
    val productivityTracking by assistant.productivityTrackingEnabled.collectAsStateWithLifecycle()
    val appThemePreset by assistant.appThemePreset.collectAsStateWithLifecycle()
    val uiLayoutStyle by assistant.uiLayoutStyle.collectAsStateWithLifecycle()
    val fontStyleOption by assistant.fontStyleOption.collectAsStateWithLifecycle()
    val fontColorOption by assistant.fontColorOption.collectAsStateWithLifecycle()
    val bondScore by assistant.bondScoreFlow.collectAsStateWithLifecycle()
    val orbDesign by assistant.orbDesign.collectAsStateWithLifecycle()
    val uiStylePreset by assistant.uiStylePreset.collectAsStateWithLifecycle()
    val buttonAnimStyle by assistant.buttonAnimStyle.collectAsStateWithLifecycle()
    val customFontHex by assistant.customFontHex.collectAsStateWithLifecycle()
    val fontScaleFactor by assistant.fontScaleFactor.collectAsStateWithLifecycle()
    val glassStrength by assistant.glassStrength.collectAsStateWithLifecycle()
    val reducedMotion by assistant.reducedMotion.collectAsStateWithLifecycle()
    val orbSizeScale by assistant.orbSizeScale.collectAsStateWithLifecycle()
    val orbAnimSpeed by assistant.orbAnimSpeed.collectAsStateWithLifecycle()
    val orbGlowIntensity by assistant.orbGlowIntensity.collectAsStateWithLifecycle()
    val orbParticleDensity by assistant.orbParticleDensity.collectAsStateWithLifecycle()
    val orbCustomHex by assistant.orbCustomHex.collectAsStateWithLifecycle()
    val colorHarmonyEnabled by assistant.colorHarmonyEnabled.collectAsStateWithLifecycle()
    val colorHarmonyModeId by assistant.colorHarmonyModeId.collectAsStateWithLifecycle()
    val colorHarmonyBaseHex by assistant.colorHarmonyBaseHex.collectAsStateWithLifecycle()
    val animationsOn by assistant.animationsEnabled.collectAsStateWithLifecycle()
    val glassOn by assistant.glassEnabled.collectAsStateWithLifecycle()
    val lowEndSmooth by assistant.lowEndPerformanceMode.collectAsStateWithLifecycle()
    val floatingMascotOn by assistant.floatingMascotEnabled.collectAsStateWithLifecycle()

    var onboarded by rememberSaveable { mutableStateOf(assistant.onboarded) }
    var tab by rememberSaveable { mutableIntStateOf(0) }
    var settingsDest by rememberSaveable { mutableStateOf(SettingsDest.Hub) }
    var settingsNavTrigger by rememberSaveable { mutableIntStateOf(0) }
    var showSplash by rememberSaveable { mutableStateOf(true) }
    var showCircleSearch by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        if (showSplash) {
            delay(950L)
            showSplash = false
        }
    }

    LaunchedEffect(showSplash, onboarded) {
        if (!showSplash && onboarded) {
            assistant.greetOnFirstStart()
        }
    }

    ShilexTheme(
        appThemePreset = appThemePreset,
        fontStyleOption = fontStyleOption,
        fontColorOption = fontColorOption,
        glassEnabled = glassOn,
        uiStylePreset = uiStylePreset,
        buttonAnimStyle = buttonAnimStyle,
        customFontHex = customFontHex,
        fontScaleFactor = fontScaleFactor,
        glassStrength = glassStrength,
        reducedMotion = reducedMotion,
        orbSizeScale = orbSizeScale,
        orbAnimSpeed = orbAnimSpeed,
        orbGlowIntensity = orbGlowIntensity,
        orbParticleDensity = orbParticleDensity,
        orbCustomHex = orbCustomHex,
        colorHarmonyEnabled = colorHarmonyEnabled,
        colorHarmonyModeId = colorHarmonyModeId,
        colorHarmonyBaseHex = colorHarmonyBaseHex,
    ) {
        val glass = RinGlass
        Box(
            Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        listOf(glass.backdropTop, glass.backdropBottom, glass.backdropTop),
                    ),
                ),
        ) {
            Content(
                assistant = assistant,
                state = state,
                localPhase = localPhase,
                level = level,
                emotion = emotion,
                personality = personality,
                aiName = aiName,
                userNickname = userNickname,
                userName = userName,
                memoryCount = memories.size,
                bondScore = bondScore,
                learnedActionsCount = learnedActions.size,
                tasksCompletedCount = tasksCompleted,
                interactionCount = interactionCount,
                productivityTrackingEnabled = productivityTracking,
                weather = weather,
                orbDesign = orbDesign,
                uiLayoutStyle = uiLayoutStyle,
                animationsEnabled = animationsOn,
                lowEndSmoothMode = lowEndSmooth,
                floatingMascotEnabled = floatingMascotOn,
                backgroundStatus = bgStatus,
                task = task,
                activity = activity,
                onboarded = onboarded,
                onOnboarded = {
                    onboarded = true
                    assistant.greetOnFirstStart()
                },
                tab = tab,
                setTab = {
                    if (it == Tab.Settings.ordinal) {
                        settingsDest = SettingsDest.Hub
                    }
                    tab = it
                },
                settingsDest = settingsDest,
                settingsNavTrigger = settingsNavTrigger,
                onOpenSettingsCategory = { dest ->
                    settingsDest = dest
                    settingsNavTrigger++
                    tab = Tab.Settings.ordinal
                },
                onOpenCircleSearch = { showCircleSearch = true },
            )

            if (showCircleSearch) {
                CircleSearchDialog(
                    aiName = aiName,
                    onDismiss = { showCircleSearch = false },
                    onSubmit = { query ->
                        assistant.sendChatMessage(query)
                        tab = Tab.Chat.ordinal
                    },
                )
            }

            AnimatedVisibility(
                visible = showSplash,
                enter = fadeIn(tween(240)),
                exit = fadeOut(tween(420)),
            ) {
                RinSplashScreen()
            }
        }
    }
}

@Composable
private fun RinSplashScreen() {
    val glass = RinGlass
    var appear by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(Unit) { appear = true }
    val scale by animateFloatAsState(
        targetValue = if (appear) 1f else 0.86f,
        animationSpec = tween(700, easing = FastOutSlowInEasing),
        label = "splash_scale",
    )
    Box(
        Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(Color(0xFF01000A), Color(0xFF14061E)))),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier.scale(scale).padding(32.dp),
        ) {
            Image(
                painter = painterResource(R.drawable.rabbit_brand_logo),
                contentDescription = Branding.APP_NAME,
                modifier = Modifier
                    .size(164.dp)
                    .clip(RoundedCornerShape(32.dp)),
            )
            Spacer(Modifier.height(18.dp))
            Text(Branding.APP_NAME, style = MaterialTheme.typography.displaySmall, color = Color.White)
            Spacer(Modifier.height(4.dp))
            Text(Branding.APP_TAGLINE, style = MaterialTheme.typography.titleSmall, color = glass.accent)
            Spacer(Modifier.height(14.dp))
            Text(
                "By ${Branding.DEVELOPER_NAME} · ${Branding.DEVELOPER_TIKTOK_HANDLE}",
                style = MaterialTheme.typography.bodySmall,
                color = Color(0xFFA7A0B5),
            )
        }
    }
}

@Composable
private fun Content(
    assistant: AssistantViewModel,
    state: UiState,
    localPhase: LocalPhase,
    level: Float,
    emotion: Emotion,
    personality: PersonalityMode,
    aiName: String,
    userNickname: String,
    userName: String,
    memoryCount: Int,
    bondScore: Int,
    learnedActionsCount: Int,
    tasksCompletedCount: Int,
    interactionCount: Int,
    productivityTrackingEnabled: Boolean,
    weather: WeatherSnapshot?,
    orbDesign: OrbDesign,
    uiLayoutStyle: UiLayoutStyle,
    animationsEnabled: Boolean,
    lowEndSmoothMode: Boolean,
    floatingMascotEnabled: Boolean,
    backgroundStatus: BackgroundEngineStatus,
    task: Task?,
    activity: List<ActivityLog.Entry>,
    onboarded: Boolean,
    onOnboarded: () -> Unit,
    tab: Int,
    setTab: (Int) -> Unit,
    settingsDest: SettingsDest,
    settingsNavTrigger: Int,
    onOpenSettingsCategory: (SettingsDest) -> Unit,
    onOpenCircleSearch: () -> Unit,
) {
    val context = LocalContext.current
    val glass = RinGlass

    val askMic = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) assistant.start() else assistant.micUnavailable()
    }
    val askForTool = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission(), assistant::permissionAnswered)
    LaunchedEffect(state.permissionNeeded) {
        state.permissionNeeded?.let(askForTool::launch)
    }

    val isLive = localPhase != LocalPhase.Idle || state.phase != Phase.Off
    val toggleMic = {
        if (isLive) {
            assistant.stop()
        } else {
            val granted = ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
            if (granted) assistant.start() else askMic.launch(Manifest.permission.RECORD_AUDIO)
        }
    }

    if (!onboarded || (assistant.addingKey && !state.hasKey)) {
        Box(Modifier.fillMaxSize().safeDrawingPadding()) {
            Onboarding(assistant, state.hasKey) {
                assistant.onboarded = true
                assistant.addingKey = false
                onOnboarded()
            }
        }
        return
    }

    Box(Modifier.fillMaxSize()) {
        BoxWithConstraints(Modifier.fillMaxSize()) {
            val useRail = maxWidth >= 600.dp
            if (useRail) {
                Row(Modifier.fillMaxSize().safeDrawingPadding()) {
                    NavigationRail(containerColor = glass.glassFill, modifier = Modifier.fillMaxHeight()) {
                        Spacer(Modifier.height(12.dp))
                        FloatingActionButton(
                            onClick = toggleMic,
                            containerColor = if (isLive) MaterialTheme.colorScheme.error else glass.accent,
                            contentColor = Color.White,
                            modifier = Modifier.testTag("mic_action_button"),
                        ) {
                            Icon(
                                imageVector = if (isLive) Icons.Filled.Close else MicIcon,
                                contentDescription = if (isLive) "Stop listening" else "Talk to $aiName",
                            )
                        }
                        Spacer(Modifier.height(16.dp))
                        Tab.entries.forEach { entry ->
                            NavigationRailItem(
                                selected = tab == entry.ordinal,
                                onClick = { setTab(entry.ordinal) },
                                icon = { Icon(entry.icon, contentDescription = entry.label) },
                                label = { Text(entry.label) },
                                colors = NavigationRailItemDefaults.colors(indicatorColor = glass.accent.copy(alpha = 0.22f)),
                                modifier = Modifier.testTag("nav_${entry.name.lowercase()}"),
                            )
                        }
                    }
                    Box(Modifier.weight(1f).fillMaxHeight()) {
                        FluidTabBody(
                            tab = tab,
                            assistant = assistant,
                            state = state,
                            localPhase = localPhase,
                            level = level,
                            emotion = emotion,
                            personality = personality,
                            aiName = aiName,
                            userNickname = userNickname,
                            userName = userName,
                            memoryCount = memoryCount,
                            bondScore = bondScore,
                            learnedActionsCount = learnedActionsCount,
                            tasksCompletedCount = tasksCompletedCount,
                            interactionCount = interactionCount,
                            productivityTrackingEnabled = productivityTrackingEnabled,
                            weather = weather,
                            orbDesign = orbDesign,
                            uiLayoutStyle = uiLayoutStyle,
                            animationsEnabled = animationsEnabled,
                            lowEndSmoothMode = lowEndSmoothMode,
                            backgroundStatus = backgroundStatus,
                            task = task,
                            activity = activity,
                            onToggleMic = toggleMic,
                            onSelectTab = setTab,
                            settingsDest = settingsDest,
                            settingsNavTrigger = settingsNavTrigger,
                            onOpenSettingsCategory = onOpenSettingsCategory,
                            onCloseSettingsToHome = { setTab(Tab.Home.ordinal) },
                        )
                    }
                }
            } else {
                val hideBottomBarOnMinimalHome = uiLayoutStyle.hideBottomBarOnHome && tab == Tab.Home.ordinal
                Scaffold(
                    containerColor = Color.Transparent,
                    bottomBar = {
                        if (!hideBottomBarOnMinimalHome) {
                            CosmicBottomBar(
                                selectedTab = tab,
                                isLive = isLive,
                                aiName = aiName,
                                onSelectTab = setTab,
                                onMicClick = toggleMic,
                            )
                        }
                    },
                ) { padding ->
                    Box(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().padding(padding)) {
                        FluidTabBody(
                            tab = tab,
                            assistant = assistant,
                            state = state,
                            localPhase = localPhase,
                            level = level,
                            emotion = emotion,
                            personality = personality,
                            aiName = aiName,
                            userNickname = userNickname,
                            userName = userName,
                            memoryCount = memoryCount,
                            bondScore = bondScore,
                            learnedActionsCount = learnedActionsCount,
                            tasksCompletedCount = tasksCompletedCount,
                            interactionCount = interactionCount,
                            productivityTrackingEnabled = productivityTrackingEnabled,
                            weather = weather,
                            orbDesign = orbDesign,
                            uiLayoutStyle = uiLayoutStyle,
                            animationsEnabled = animationsEnabled,
                            lowEndSmoothMode = lowEndSmoothMode,
                            backgroundStatus = backgroundStatus,
                            task = task,
                            activity = activity,
                            onToggleMic = toggleMic,
                            onSelectTab = setTab,
                            settingsDest = settingsDest,
                            settingsNavTrigger = settingsNavTrigger,
                            onOpenSettingsCategory = onOpenSettingsCategory,
                            onCloseSettingsToHome = { setTab(Tab.Home.ordinal) },
                        )
                    }
                }
            }
        }

        if (floatingMascotEnabled) {
            FloatingMascotOverlay(
                aiName = aiName,
                emotion = emotion,
                isLive = isLive,
                onCircleToSearch = onOpenCircleSearch,
                onToggleMic = toggleMic,
                onOpenTasks = { setTab(Tab.Updates.ordinal) },
                onOpenSettings = { setTab(Tab.Settings.ordinal) },
            )
        }

        val powerTab by app.shilex.android.power.PowerHubBridge.activeTab.collectAsStateWithLifecycle()
        AnimatedVisibility(
            visible = powerTab != null,
            enter = fadeIn(tween(200)),
            exit = fadeOut(tween(180)),
        ) {
            app.shilex.android.power.PowerHubScreen(
                initialTab = powerTab ?: app.shilex.android.power.PowerTab.Controls,
                onClose = { app.shilex.android.power.PowerHubBridge.close() },
                onSpeakText = assistant::speakText,
                onRunVoiceCommand = { cmd ->
                    val parsed = app.shilex.android.local.LocalRouter.match(cmd)
                    if (parsed != null) {
                        val res = app.shilex.android.local.LocalActions(context).run(parsed)
                        if (res.reply.isNotBlank()) assistant.speakText(res.reply)
                    } else {
                        assistant.sendChatMessage(cmd)
                    }
                },
            )
        }
    }
}

@Composable
private fun CosmicBottomBar(
    selectedTab: Int,
    isLive: Boolean,
    aiName: String,
    onSelectTab: (Int) -> Unit,
    onMicClick: () -> Unit,
) {
    val glass = RinGlass
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .background(glass.backdropTop.copy(alpha = 0.94f))
            .navigationBarsPadding(),
    ) {
        Column(Modifier.fillMaxWidth()) {
            Box(Modifier.fillMaxWidth().height(1.dp).background(glass.glassBorder))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 66.dp)
                    .padding(horizontal = 6.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceEvenly,
            ) {
                BottomNavItem(Tab.Home, selectedTab == Tab.Home.ordinal) { onSelectTab(Tab.Home.ordinal) }
                BottomNavItem(Tab.Chat, selectedTab == Tab.Chat.ordinal) { onSelectTab(Tab.Chat.ordinal) }

                val micBrush = if (isLive) {
                    Brush.linearGradient(listOf(MaterialTheme.colorScheme.error, Color(0xFFFF6B8B)))
                } else {
                    Brush.linearGradient(listOf(glass.accent, glass.secondaryAccent))
                }
                Box(
                    modifier = Modifier
                        .offset(y = (-10).dp)
                        .size(58.dp)
                        .shadow(14.dp, CircleShape, ambientColor = glass.accent, spotColor = glass.accent)
                        .clip(CircleShape)
                        .background(micBrush, CircleShape)
                        .border(2.dp, Color.White.copy(alpha = 0.30f), CircleShape)
                        .clickable(onClick = onMicClick)
                        .testTag("mic_action_button"),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = if (isLive) Icons.Filled.Close else MicIcon,
                        contentDescription = if (isLive) "Stop listening" else "Talk to $aiName",
                        tint = Color.White,
                        modifier = Modifier.size(26.dp),
                    )
                }

                BottomNavItem(Tab.Settings, selectedTab == Tab.Settings.ordinal) { onSelectTab(Tab.Settings.ordinal) }
                BottomNavItem(Tab.Updates, selectedTab == Tab.Updates.ordinal) { onSelectTab(Tab.Updates.ordinal) }
            }
        }
    }
}

@Composable
private fun RowScope.BottomNavItem(tab: Tab, selected: Boolean, onClick: () -> Unit) {
    val glass = RinGlass
    val color = if (selected) glass.accent else Muted
    val scale by animateFloatAsState(
        targetValue = if (selected) 1.06f else 1.0f,
        animationSpec = tween(220, easing = FastOutSlowInEasing),
        label = "nav_scale",
    )
    Column(
        modifier = Modifier
            .weight(1f)
            .heightIn(min = 48.dp)
            .scale(scale)
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 6.dp)
            .testTag("nav_${tab.name.lowercase()}"),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Icon(tab.icon, contentDescription = tab.label, tint = color, modifier = Modifier.size(22.dp))
        Spacer(Modifier.height(2.dp))
        Text(tab.label, style = MaterialTheme.typography.labelMedium, color = color, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

/** M6: Fluid, consistent animated tab transitions across Home, Chat, Settings, and Updates. */
@Composable
private fun FluidTabBody(
    tab: Int,
    assistant: AssistantViewModel,
    state: UiState,
    localPhase: LocalPhase,
    level: Float,
    emotion: Emotion,
    personality: PersonalityMode,
    aiName: String,
    userNickname: String,
    userName: String,
    memoryCount: Int,
    bondScore: Int,
    learnedActionsCount: Int,
    tasksCompletedCount: Int,
    interactionCount: Int,
    productivityTrackingEnabled: Boolean,
    weather: WeatherSnapshot?,
    orbDesign: OrbDesign,
    uiLayoutStyle: UiLayoutStyle,
    animationsEnabled: Boolean,
    lowEndSmoothMode: Boolean,
    backgroundStatus: BackgroundEngineStatus,
    task: Task?,
    activity: List<ActivityLog.Entry>,
    onToggleMic: () -> Unit,
    onSelectTab: (Int) -> Unit,
    settingsDest: SettingsDest,
    settingsNavTrigger: Int,
    onOpenSettingsCategory: (SettingsDest) -> Unit,
    onCloseSettingsToHome: () -> Unit,
) {
    AnimatedContent(
        targetState = Tab.entries[tab],
        transitionSpec = {
            fadeIn(tween(220, easing = FastOutSlowInEasing)) togetherWith
                fadeOut(tween(180, easing = FastOutSlowInEasing))
        },
        label = "fluid_tabs",
    ) { currentTab ->
        when (currentTab) {
            Tab.Home -> HomeScreen(
                aiName = aiName,
                userNickname = userNickname,
                userName = userName,
                memoryCount = memoryCount,
                bondScore = bondScore,
                replyLanguage = assistant.replyLanguage,
                weather = weather,
                state = state,
                localPhase = localPhase,
                level = level,
                emotion = emotion,
                personality = personality,
                orbDesign = orbDesign,
                uiLayoutStyle = uiLayoutStyle,
                animationsEnabled = animationsEnabled,
                lowEndSmoothMode = lowEndSmoothMode,
                backgroundStatus = backgroundStatus,
                task = task,
                onOrbOrMicClick = onToggleMic,
                onInterrupt = assistant::interrupt,
                onRefreshStatus = assistant::refreshBackgroundStatus,
                onRefreshWeather = assistant::refreshWeather,
                onOpenChat = { onSelectTab(Tab.Chat.ordinal) },
                onSendStarter = { starter ->
                    assistant.sendChatMessage(starter)
                    onSelectTab(Tab.Chat.ordinal)
                },
                onOpenSettingsCategory = onOpenSettingsCategory,
            )
            Tab.Chat -> ChatScreen(
                aiName = aiName,
                personality = personality,
                emotion = emotion,
                state = state,
                onClearConversation = assistant::clearConversation,
                onSendStarter = assistant::sendChatMessage,
                onSpeakLine = assistant::speakText,
            )
            Tab.Settings -> SettingsScreen(
                assistant = assistant,
                initialDest = settingsDest,
                navTrigger = settingsNavTrigger,
                onExitToHome = onCloseSettingsToHome,
            )
            Tab.Updates -> ActivityScreen(
                entries = activity,
                onClear = assistant::clearActivity,
                productivityTrackingEnabled = productivityTrackingEnabled,
                tasksCompletedCount = tasksCompletedCount,
                interactionCount = interactionCount,
                learnedActionsCount = learnedActionsCount,
                quiet = state.phase == Phase.Off && localPhase == LocalPhase.Idle && task == null,
            )
        }
    }
}
