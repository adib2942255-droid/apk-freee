package app.shilex.android.assistant

import android.app.Application
import android.content.Intent
import android.os.PowerManager
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import app.shilex.android.Branding
import app.shilex.android.MainActivity
import app.shilex.android.ai.AiProvider
import app.shilex.android.ai.AiProviderClient
import app.shilex.android.ai.AiUsageStatus
import app.shilex.android.ai.ConnectionTestResult
import app.shilex.android.audio.BiometricSensitivity
import app.shilex.android.audio.MicRecorder
import app.shilex.android.audio.VoiceBiometricStatus
import app.shilex.android.audio.VoiceBiometrics
import app.shilex.android.data.AccentColorOption
import app.shilex.android.data.AnimationQuality
import app.shilex.android.data.AppThemePreset
import app.shilex.android.data.ButtonAnimStyle
import app.shilex.android.data.CompactResponseMode
import app.shilex.android.data.ConversationStyle
import app.shilex.android.data.DeviceCapabilityDetector
import app.shilex.android.data.DeviceHardwareReport
import app.shilex.android.data.DevicePerformanceProfile
import app.shilex.android.data.FontColorOption
import app.shilex.android.data.FontStyleOption
import app.shilex.android.data.GeminiSlotInfo
import app.shilex.android.data.OrbDesign
import app.shilex.android.data.Settings
import app.shilex.android.data.SettingsSnapshot
import app.shilex.android.data.ThemePreference
import app.shilex.android.data.UiLayoutStyle
import app.shilex.android.data.UiStylePreset
import app.shilex.android.data.UsageStats
import app.shilex.android.data.VoiceOption
import app.shilex.android.data.VoiceSelectionMode
import app.shilex.android.live.VoicePreviewPlayer
import app.shilex.android.learn.Habits
import app.shilex.android.local.ActivityLog
import app.shilex.android.local.LocalCommand
import app.shilex.android.local.LocalPhase
import app.shilex.android.local.LocalTurn
import app.shilex.android.local.ReplyVoice
import app.shilex.android.local.TtsVoiceInfo
import app.shilex.android.memory.LearnedAppAction
import app.shilex.android.memory.MemoryStore
import app.shilex.android.memory.Note
import app.shilex.android.task.BackgroundEngineStatus
import app.shilex.android.task.BackgroundTaskEngine
import app.shilex.android.task.QueuedTask
import app.shilex.android.task.Task
import app.shilex.android.task.TaskTracker
import app.shilex.android.tools.WeatherSnapshot
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream

/**
 * Unified UI state & control facade over [VoiceSession], [LocalTurn], [EmotionEngine],
 * [MemoryStore], [VoiceBiometrics], and [BackgroundTaskEngine].
 */
class AssistantViewModel(app: Application) : AndroidViewModel(app) {
    private val session = VoiceSession.get(app)
    private val settings = Settings(app)
    private val local = LocalTurn.get(app)
    private val memory = MemoryStore(app)
    private val voicePreviewPlayer = VoicePreviewPlayer(app)

    val state: StateFlow<UiState> = session.state
    val level: StateFlow<Float> = session.level
    val task: StateFlow<Task?> = TaskTracker.current
    val localPhase: StateFlow<LocalPhase> = local.phase
    val activity: StateFlow<List<ActivityLog.Entry>> = ActivityLog.entries
    val previewingVoice: StateFlow<String?> = voicePreviewPlayer.previewingVoice
    val voicePreviewStatus: StateFlow<String?> = voicePreviewPlayer.lastStatus

    val emotion: StateFlow<Emotion> = EmotionEngine.emotion
    val personality: StateFlow<PersonalityMode> = EmotionEngine.personality
    val adaptiveEmotionFlow: StateFlow<Boolean> = EmotionEngine.adaptive
    val bondScoreFlow: StateFlow<Int> = EmotionEngine.bondScore
    val backgroundStatus: StateFlow<BackgroundEngineStatus> = BackgroundTaskEngine.status
    val backgroundQueue: StateFlow<List<QueuedTask>> = BackgroundTaskEngine.queueSnapshot
    val aiUsage: StateFlow<AiUsageStatus> = AiProviderClient.usage
    val availableTtsVoices: StateFlow<List<TtsVoiceInfo>> = ReplyVoice.availableVoices
    val ttsReady: StateFlow<Boolean> = ReplyVoice.engineReady
    val activeTtsLocale: StateFlow<String> = ReplyVoice.activeLocale
    val geminiSlots: StateFlow<List<GeminiSlotInfo>> = session.geminiSlots
    val voiceBiometricStatus: StateFlow<VoiceBiometricStatus> = VoiceBiometrics.status

    private val _themePref = MutableStateFlow(settings.themePreference)
    val themePref: StateFlow<ThemePreference> = _themePref.asStateFlow()

    private val _accentColor = MutableStateFlow(settings.accentColor)
    val accentColor: StateFlow<AccentColorOption> = _accentColor.asStateFlow()

    private val _appThemePreset = MutableStateFlow(settings.appThemePreset)
    val appThemePreset: StateFlow<AppThemePreset> = _appThemePreset.asStateFlow()

    private val _uiLayoutStyle = MutableStateFlow(settings.uiLayoutStyle)
    val uiLayoutStyle: StateFlow<UiLayoutStyle> = _uiLayoutStyle.asStateFlow()

    private val _fontStyleOption = MutableStateFlow(settings.fontStyleOption)
    val fontStyleOption: StateFlow<FontStyleOption> = _fontStyleOption.asStateFlow()

    private val _fontColorOption = MutableStateFlow(settings.fontColorOption)
    val fontColorOption: StateFlow<FontColorOption> = _fontColorOption.asStateFlow()

    private val _conversationStyle = MutableStateFlow(settings.conversationStyle)
    val conversationStyle: StateFlow<ConversationStyle> = _conversationStyle.asStateFlow()

    private val _compactResponseMode = MutableStateFlow(settings.compactResponseMode)
    val compactResponseMode: StateFlow<CompactResponseMode> = _compactResponseMode.asStateFlow()

    private val _animationQuality = MutableStateFlow(settings.animationQuality)
    val animationQuality: StateFlow<AnimationQuality> = _animationQuality.asStateFlow()

    private val _backgroundWakeWordEnabled = MutableStateFlow(settings.backgroundWakeWordEnabled)
    val backgroundWakeWordEnabled: StateFlow<Boolean> = _backgroundWakeWordEnabled.asStateFlow()

    private val _orbDesign = MutableStateFlow(settings.orbDesign)
    val orbDesign: StateFlow<OrbDesign> = _orbDesign.asStateFlow()

    private val _uiStylePreset = MutableStateFlow(settings.uiStylePreset)
    val uiStylePreset: StateFlow<UiStylePreset> = _uiStylePreset.asStateFlow()

    private val _buttonAnimStyle = MutableStateFlow(settings.buttonAnimStyle)
    val buttonAnimStyle: StateFlow<ButtonAnimStyle> = _buttonAnimStyle.asStateFlow()

    private val _customFontHex = MutableStateFlow(settings.customFontHex)
    val customFontHex: StateFlow<String> = _customFontHex.asStateFlow()

    private val _fontScaleFactor = MutableStateFlow(settings.fontScaleFactor)
    val fontScaleFactor: StateFlow<Float> = _fontScaleFactor.asStateFlow()

    private val _glassStrength = MutableStateFlow(settings.glassStrength)
    val glassStrength: StateFlow<Float> = _glassStrength.asStateFlow()

    private val _reducedMotion = MutableStateFlow(settings.reducedMotion)
    val reducedMotion: StateFlow<Boolean> = _reducedMotion.asStateFlow()

    private val _orbSizeScale = MutableStateFlow(settings.orbSizeScale)
    val orbSizeScale: StateFlow<Float> = _orbSizeScale.asStateFlow()

    private val _orbAnimSpeed = MutableStateFlow(settings.orbAnimSpeed)
    val orbAnimSpeed: StateFlow<Float> = _orbAnimSpeed.asStateFlow()

    private val _orbGlowIntensity = MutableStateFlow(settings.orbGlowIntensity)
    val orbGlowIntensity: StateFlow<Float> = _orbGlowIntensity.asStateFlow()

    private val _orbParticleDensity = MutableStateFlow(settings.orbParticleDensity)
    val orbParticleDensity: StateFlow<Float> = _orbParticleDensity.asStateFlow()

    private val _orbCustomHex = MutableStateFlow(settings.orbCustomHex)
    val orbCustomHex: StateFlow<String> = _orbCustomHex.asStateFlow()

    private val _devicePerformanceProfile = MutableStateFlow(settings.devicePerformanceProfile)
    val devicePerformanceProfile: StateFlow<DevicePerformanceProfile> = _devicePerformanceProfile.asStateFlow()

    val hardwareReport: DeviceHardwareReport = DeviceCapabilityDetector.detect(app)

    private val _colorHarmonyEnabled = MutableStateFlow(settings.colorHarmonyEnabled)
    val colorHarmonyEnabled: StateFlow<Boolean> = _colorHarmonyEnabled.asStateFlow()

    private val _colorHarmonyModeId = MutableStateFlow(settings.colorHarmonyModeId)
    val colorHarmonyModeId: StateFlow<String> = _colorHarmonyModeId.asStateFlow()

    private val _colorHarmonyBaseHex = MutableStateFlow(settings.colorHarmonyBaseHex)
    val colorHarmonyBaseHex: StateFlow<String> = _colorHarmonyBaseHex.asStateFlow()

    private val _animationsEnabled = MutableStateFlow(settings.animationsEnabled)
    val animationsEnabled: StateFlow<Boolean> = _animationsEnabled.asStateFlow()

    private val _waveformEnabled = MutableStateFlow(settings.waveformEnabled)
    val waveformEnabled: StateFlow<Boolean> = _waveformEnabled.asStateFlow()

    private val _glassEnabled = MutableStateFlow(settings.glassmorphismEnabled)
    val glassEnabled: StateFlow<Boolean> = _glassEnabled.asStateFlow()

    private val _lowEndPerformanceMode = MutableStateFlow(settings.lowEndPerformanceMode)
    val lowEndPerformanceMode: StateFlow<Boolean> = _lowEndPerformanceMode.asStateFlow()

    private val _infiniteMemoryMode = MutableStateFlow(settings.infiniteMemoryMode)
    val infiniteMemoryMode: StateFlow<Boolean> = _infiniteMemoryMode.asStateFlow()

    private val _postTaskSilentMode = MutableStateFlow(settings.postTaskSilentMode)
    val postTaskSilentMode: StateFlow<Boolean> = _postTaskSilentMode.asStateFlow()

    private val _conversationalInterrupt = MutableStateFlow(settings.conversationalInterrupt)
    val conversationalInterrupt: StateFlow<Boolean> = _conversationalInterrupt.asStateFlow()

    private val _wakeGateActive = MutableStateFlow(settings.wakeGateActive)
    val wakeGateActive: StateFlow<Boolean> = _wakeGateActive.asStateFlow()

    private val _oneTimeInstallPermission = MutableStateFlow(settings.oneTimeInstallPermission)
    val oneTimeInstallPermission: StateFlow<Boolean> = _oneTimeInstallPermission.asStateFlow()

    private val _persistentMasterPermission = MutableStateFlow(settings.persistentMasterPermission)
    val persistentMasterPermission: StateFlow<Boolean> = _persistentMasterPermission.asStateFlow()

    private val _floatingMascotEnabled = MutableStateFlow(settings.floatingMascotEnabled)
    val floatingMascotEnabled: StateFlow<Boolean> = _floatingMascotEnabled.asStateFlow()

    private val _voiceBiometricsEnabled = MutableStateFlow(settings.voiceBiometricsEnabled)
    val voiceBiometricsEnabled: StateFlow<Boolean> = _voiceBiometricsEnabled.asStateFlow()

    private val _productivityTrackingEnabled = MutableStateFlow(settings.productivityTrackingEnabled)
    val productivityTrackingEnabled: StateFlow<Boolean> = _productivityTrackingEnabled.asStateFlow()

    private val _allowAngerSelfClose = MutableStateFlow(settings.allowAngerSelfClose)
    val allowAngerSelfClose: StateFlow<Boolean> = _allowAngerSelfClose.asStateFlow()

    private val _cloudBackupEnabled = MutableStateFlow(settings.cloudBackupEnabled)
    val cloudBackupEnabled: StateFlow<Boolean> = _cloudBackupEnabled.asStateFlow()

    private val _voiceSelectionMode = MutableStateFlow(settings.voiceSelectionMode)
    val voiceSelectionMode: StateFlow<VoiceSelectionMode> = _voiceSelectionMode.asStateFlow()

    private val _continuousListeningFlow = MutableStateFlow(settings.continuousListening)
    val continuousListeningFlow: StateFlow<Boolean> = _continuousListeningFlow.asStateFlow()

    private val _allowAutoSendFlow = MutableStateFlow(settings.allowAutoSendMessages)
    val allowAutoSendFlow: StateFlow<Boolean> = _allowAutoSendFlow.asStateFlow()

    private val _centerUpwardScrollFlow = MutableStateFlow(settings.centerUpwardScroll)
    val centerUpwardScrollFlow: StateFlow<Boolean> = _centerUpwardScrollFlow.asStateFlow()

    private val _aiNameFlow = MutableStateFlow(settings.aiName)
    val aiNameFlow: StateFlow<String> = _aiNameFlow.asStateFlow()

    private val _userNicknameFlow = MutableStateFlow(settings.userNickname)
    val userNicknameFlow: StateFlow<String> = _userNicknameFlow.asStateFlow()

    private val _userNameFlow = MutableStateFlow(memory.userName)
    val userNameFlow: StateFlow<String> = _userNameFlow.asStateFlow()

    private val _memoriesFlow = MutableStateFlow(memory.userMemories())
    val memoriesFlow: StateFlow<List<Note>> = _memoriesFlow.asStateFlow()

    private val _directivesFlow = MutableStateFlow(memory.directives())
    val directivesFlow: StateFlow<List<Note>> = _directivesFlow.asStateFlow()

    private val _learnedActionsFlow = MutableStateFlow(memory.learnedAppActions())
    val learnedActionsFlow: StateFlow<List<LearnedAppAction>> = _learnedActionsFlow.asStateFlow()

    private val _tasksCompletedFlow = MutableStateFlow(memory.tasksCompletedCount)
    val tasksCompletedFlow: StateFlow<Int> = _tasksCompletedFlow.asStateFlow()

    private val _interactionCountFlow = MutableStateFlow(memory.interactionCount)
    val interactionCountFlow: StateFlow<Int> = _interactionCountFlow.asStateFlow()

    private val _weatherFlow = MutableStateFlow<WeatherSnapshot?>(null)
    val weatherFlow: StateFlow<WeatherSnapshot?> = _weatherFlow.asStateFlow()

    private val prefListener = settings.watch { syncSettingsFlows() }

    init {
        EmotionEngine.configure(settings.personalityMode, settings.emotionMode, settings.adaptiveEmotion)
        EmotionEngine.setBondScore(memory.interactionCount)
        VoiceBiometrics.refresh(app)
        BackgroundTaskEngine.refreshSystemStatus(app)
        local.refreshVoices()
        refreshWeather()
        RinController.get(app).syncWakeEngine()
    }

    override fun onCleared() {
        voicePreviewPlayer.stop()
        settings.unwatch(prefListener)
        super.onCleared()
    }

    private fun syncSettingsFlows() {
        _themePref.value = settings.themePreference
        _accentColor.value = settings.accentColor
        _appThemePreset.value = settings.appThemePreset
        _uiLayoutStyle.value = settings.uiLayoutStyle
        _fontStyleOption.value = settings.fontStyleOption
        _fontColorOption.value = settings.fontColorOption
        _conversationStyle.value = settings.conversationStyle
        _compactResponseMode.value = settings.compactResponseMode
        _animationQuality.value = settings.animationQuality
        _backgroundWakeWordEnabled.value = settings.backgroundWakeWordEnabled
        _orbDesign.value = settings.orbDesign
        _uiStylePreset.value = settings.uiStylePreset
        _buttonAnimStyle.value = settings.buttonAnimStyle
        _customFontHex.value = settings.customFontHex
        _fontScaleFactor.value = settings.fontScaleFactor
        _glassStrength.value = settings.glassStrength
        _reducedMotion.value = settings.reducedMotion
        _orbSizeScale.value = settings.orbSizeScale
        _orbAnimSpeed.value = settings.orbAnimSpeed
        _orbGlowIntensity.value = settings.orbGlowIntensity
        _orbParticleDensity.value = settings.orbParticleDensity
        _orbCustomHex.value = settings.orbCustomHex
        _devicePerformanceProfile.value = settings.devicePerformanceProfile
        _colorHarmonyEnabled.value = settings.colorHarmonyEnabled
        _colorHarmonyModeId.value = settings.colorHarmonyModeId
        _colorHarmonyBaseHex.value = settings.colorHarmonyBaseHex
        _animationsEnabled.value = settings.animationsEnabled
        _waveformEnabled.value = settings.waveformEnabled
        _glassEnabled.value = settings.glassmorphismEnabled
        _lowEndPerformanceMode.value = settings.lowEndPerformanceMode
        _infiniteMemoryMode.value = settings.infiniteMemoryMode
        _postTaskSilentMode.value = settings.postTaskSilentMode
        _conversationalInterrupt.value = settings.conversationalInterrupt
        _wakeGateActive.value = settings.wakeGateActive
        _oneTimeInstallPermission.value = settings.oneTimeInstallPermission
        _persistentMasterPermission.value = settings.persistentMasterPermission
        _floatingMascotEnabled.value = settings.floatingMascotEnabled
        _voiceBiometricsEnabled.value = settings.voiceBiometricsEnabled
        _productivityTrackingEnabled.value = settings.productivityTrackingEnabled
        _allowAngerSelfClose.value = settings.allowAngerSelfClose
        _cloudBackupEnabled.value = settings.cloudBackupEnabled
        _voiceSelectionMode.value = settings.voiceSelectionMode
        _continuousListeningFlow.value = settings.continuousListening
        _allowAutoSendFlow.value = settings.allowAutoSendMessages
        _centerUpwardScrollFlow.value = settings.centerUpwardScroll
        _aiNameFlow.value = settings.aiName
        _userNicknameFlow.value = settings.userNickname
    }

    fun refreshWeather() {
        viewModelScope.launch {
            _weatherFlow.value = session.fetchWeatherSnapshot(settings.homeCity)
        }
    }

    fun quick(command: LocalCommand): String = local.runNow(command)
    fun clearActivity() = ActivityLog.clear()
    fun clearConversation() = session.clearConversation()
    fun greetOnFirstStart() { if (settings.onboarded) session.greetIfFirstInSession() }

    fun refreshMemories() {
        _userNameFlow.value = memory.userName
        _memoriesFlow.value = memory.userMemories()
        _directivesFlow.value = memory.directives()
        _learnedActionsFlow.value = memory.learnedAppActions()
        _tasksCompletedFlow.value = memory.tasksCompletedCount
        _interactionCountFlow.value = memory.interactionCount
        EmotionEngine.setBondScore(memory.interactionCount)
    }

    fun updateUserName(name: String) { memory.userName = name; _userNameFlow.value = memory.userName }
    fun addManualMemory(text: String) { memory.addUserMemory(text, settings.infiniteMemoryMode); _memoriesFlow.value = memory.userMemories() }
    fun removeMemory(text: String) { memory.removeUserMemory(text); _memoriesFlow.value = memory.userMemories() }
    fun addDirective(text: String) { memory.addDirective(text); _directivesFlow.value = memory.directives() }
    fun removeDirective(text: String) { memory.removeDirective(text); _directivesFlow.value = memory.directives() }
    fun clearAllMemories() { memory.clearUserMemories(); refreshMemories() }

    fun exportBackupJson(): String = memory.exportBackupJson()
    fun importBackupJson(raw: String): Boolean = memory.importBackupJson(raw).also { if (it) refreshMemories() }

    private val habits get() = Habits.get(getApplication())
    val learning: Boolean get() = settings.learning
    fun favourites(): List<LocalCommand> = if (settings.learning) habits.top(4) else emptyList()
    fun forgetLearned() = habits.forget()

    var addingKey by mutableStateOf(false)
    var onboarded: Boolean
        get() = settings.onboarded
        set(value) { settings.onboarded = value }
    var replyLanguage: String
        get() = settings.replyLanguage
        set(value) { settings.replyLanguage = value }
    var customApiBaseUrl: String
        get() = settings.customApiBaseUrl
        set(value) { settings.customApiBaseUrl = value }
    var customApiModel: String
        get() = settings.customApiModel
        set(value) { settings.customApiModel = value }
    var customApiName: String
        get() = settings.customApiName
        set(value) { settings.customApiName = value }
    var customApiAutoModel: Boolean
        get() = settings.customApiAutoModel
        set(value) { settings.customApiAutoModel = value }
    var codingAgentModel: String
        get() = settings.codingAgentModel
        set(value) { settings.codingAgentModel = value }
    var homeCity: String
        get() = settings.homeCity
        set(value) { settings.homeCity = value; refreshWeather() }

    fun updateAiPersonaProfile(aiName: String, nickname: String) {
        settings.aiName = aiName; settings.userNickname = nickname
        syncSettingsFlows()
    }

    // Feature Toggles
    fun setContinuousListening(enabled: Boolean) { settings.continuousListening = enabled; if (enabled) settings.listenSeconds = 0 }
    fun setAllowAutoSendMessages(enabled: Boolean) { settings.allowAutoSendMessages = enabled }
    fun setCenterUpwardScroll(enabled: Boolean) { settings.centerUpwardScroll = enabled }
    fun setInfiniteMemoryMode(enabled: Boolean) { settings.infiniteMemoryMode = enabled }
    fun setPostTaskSilentMode(enabled: Boolean) { settings.postTaskSilentMode = enabled }
    fun setConversationalInterrupt(enabled: Boolean) { settings.conversationalInterrupt = enabled }
    fun setOneTimeInstallPermission(enabled: Boolean) { settings.oneTimeInstallPermission = enabled }
    fun setPersistentMasterPermission(enabled: Boolean) { settings.persistentMasterPermission = enabled }
    fun setFloatingMascotEnabled(enabled: Boolean) { settings.floatingMascotEnabled = enabled }
    fun setVoiceBiometricsEnabled(enabled: Boolean) { settings.voiceBiometricsEnabled = enabled }
    fun setProductivityTrackingEnabled(enabled: Boolean) { settings.productivityTrackingEnabled = enabled }
    fun setLowEndPerformanceMode(enabled: Boolean) { settings.lowEndPerformanceMode = enabled }
    fun setAllowAngerSelfClose(enabled: Boolean) { settings.allowAngerSelfClose = enabled }
    fun setCloudBackupEnabled(enabled: Boolean) { settings.cloudBackupEnabled = enabled }
    fun setVoiceSelectionMode(mode: VoiceSelectionMode) { settings.voiceSelectionMode = mode }
    fun setAppThemePreset(preset: AppThemePreset) { settings.appThemePreset = preset; _appThemePreset.value = preset }
    fun setUiLayoutStyle(layout: UiLayoutStyle) { settings.uiLayoutStyle = layout; _uiLayoutStyle.value = layout }
    fun setFontStyleOption(font: FontStyleOption) { settings.fontStyleOption = font; _fontStyleOption.value = font }
    fun setFontColorOption(color: FontColorOption) { settings.fontColorOption = color; _fontColorOption.value = color }
    fun setConversationStyle(style: ConversationStyle) { settings.conversationStyle = style; _conversationStyle.value = style }
    fun setCompactResponseMode(mode: CompactResponseMode) { settings.compactResponseMode = mode; _compactResponseMode.value = mode }
    fun setAnimationQuality(quality: AnimationQuality) {
        settings.animationQuality = quality
        _animationQuality.value = quality
        _animationsEnabled.value = settings.animationsEnabled
        _lowEndPerformanceMode.value = settings.lowEndPerformanceMode
    }
    fun setBackgroundWakeWordEnabled(enabled: Boolean) {
        settings.backgroundWakeWordEnabled = enabled
        _backgroundWakeWordEnabled.value = enabled
        RinController.get(getApplication()).syncWakeEngine()
    }
    fun setOrbDesign(design: OrbDesign) { settings.orbDesign = design; _orbDesign.value = design }
    fun setUiStylePreset(style: UiStylePreset) { settings.uiStylePreset = style; _uiStylePreset.value = style }
    fun setButtonAnimStyle(style: ButtonAnimStyle) { settings.buttonAnimStyle = style; _buttonAnimStyle.value = style }
    fun setCustomFontHex(hex: String) { settings.customFontHex = hex; _customFontHex.value = settings.customFontHex }
    fun setFontScaleFactor(scale: Float) { settings.fontScaleFactor = scale; _fontScaleFactor.value = settings.fontScaleFactor }
    fun setGlassStrength(strength: Float) { settings.glassStrength = strength; _glassStrength.value = settings.glassStrength }
    fun setReducedMotion(enabled: Boolean) { settings.reducedMotion = enabled; _reducedMotion.value = enabled }
    fun setOrbSizeScale(scale: Float) { settings.orbSizeScale = scale; _orbSizeScale.value = settings.orbSizeScale }
    fun setOrbAnimSpeed(speed: Float) { settings.orbAnimSpeed = speed; _orbAnimSpeed.value = settings.orbAnimSpeed }
    fun setOrbGlowIntensity(glow: Float) { settings.orbGlowIntensity = glow; _orbGlowIntensity.value = settings.orbGlowIntensity }
    fun setOrbParticleDensity(density: Float) { settings.orbParticleDensity = density; _orbParticleDensity.value = settings.orbParticleDensity }
    fun setOrbCustomHex(hex: String) { settings.orbCustomHex = hex; _orbCustomHex.value = settings.orbCustomHex }
    fun setDevicePerformanceProfile(profile: DevicePerformanceProfile) {
        settings.devicePerformanceProfile = profile
        val eff = DeviceCapabilityDetector.effectiveProfile(getApplication(), profile)
        if (profile == DevicePerformanceProfile.AUTO) {
            settings.animationQuality = eff.animQuality
            settings.lowEndPerformanceMode = eff.lowEndSmooth
            settings.glassmorphismEnabled = eff.allowGlass
        }
        syncSettingsFlows()
    }
    fun setColorHarmonyEnabled(enabled: Boolean) { settings.colorHarmonyEnabled = enabled; _colorHarmonyEnabled.value = enabled }
    fun setColorHarmonyModeId(modeId: String) { settings.colorHarmonyModeId = modeId; _colorHarmonyModeId.value = settings.colorHarmonyModeId }
    fun setColorHarmonyBaseHex(hex: String) { settings.colorHarmonyBaseHex = hex; _colorHarmonyBaseHex.value = settings.colorHarmonyBaseHex }
    fun exportCustomizationPresetJson(): String = settings.exportCustomizationPresetJson()
    fun importCustomizationPresetJson(raw: String): Boolean = settings.importCustomizationPresetJson(raw).also { if (it) syncSettingsFlows() }
    fun resetStudioToDefault() { settings.resetStudioToDefault(); syncSettingsFlows() }
    fun setThemePreference(pref: ThemePreference) { settings.themePreference = pref }
    fun setAccentColor(option: AccentColorOption) { settings.accentColor = option }
    fun setAnimationsEnabled(enabled: Boolean) { settings.animationsEnabled = enabled }
    fun setWaveformEnabled(enabled: Boolean) { settings.waveformEnabled = enabled }
    fun setGlassmorphismEnabled(enabled: Boolean) { settings.glassmorphismEnabled = enabled }

    // Draft Snapshot / Discard / Master Reset / Restart
    fun snapshotSettings(): SettingsSnapshot = settings.snapshot()
    fun restoreSettings(snapshot: SettingsSnapshot) {
        settings.restore(snapshot)
        EmotionEngine.configure(snapshot.personalityMode, snapshot.emotionMode, snapshot.adaptiveEmotion)
        syncSettingsFlows()
    }

    fun masterResetKeepingApiKeys() {
        settings.masterResetKeepingApiKeys()
        EmotionEngine.configure(settings.personalityMode, settings.emotionMode, settings.adaptiveEmotion)
        syncSettingsFlows()
        applyAndConfirmSettings()
    }

    fun restartApp() {
        val ctx = getApplication<Application>()
        val launch = Intent(ctx, MainActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
        }
        ctx.startActivity(launch)
    }

    // Real Voice Biometrics Sample Enrollment & Test (reads actual PCM from MicRecorder)
    suspend fun enrollVoiceBiometricSample(): Boolean = recordPcmSample()?.let {
        VoiceBiometrics.enrollSample(getApplication(), it)
    } ?: false

    suspend fun testVoiceBiometricMatch(): Pair<Boolean, Float>? = recordPcmSample()?.let {
        VoiceBiometrics.verify(getApplication(), it)
    }

    fun setBiometricSensitivity(sensitivity: BiometricSensitivity) =
        VoiceBiometrics.setSensitivity(getApplication(), sensitivity)

    fun resetBiometricProfile() = VoiceBiometrics.resetProfile(getApplication())

    private suspend fun recordPcmSample(): ByteArray? = withContext(Dispatchers.IO) {
        val stream = ByteArrayOutputStream()
        val recorder = MicRecorder { chunk -> synchronized(stream) { stream.write(chunk) } }
        if (!recorder.start()) return@withContext null
        delay(1_800L)
        recorder.stop()
        synchronized(stream) { stream.toByteArray() }
    }

    // Gemini Slots & AI Providers
    suspend fun saveGeminiSlot(slot: Int, key: String): String? = session.saveGeminiSlot(slot, key)
    fun removeGeminiSlot(slot: Int) = session.removeGeminiSlot(slot)
    fun setActiveGeminiSlot(slot: Int) = session.setActiveGeminiSlot(slot)
    suspend fun testGeminiSlot(slot: Int, candidateKey: String?): ConnectionTestResult = session.testGeminiSlot(slot, candidateKey)
    val speechEngine: String? get() = local.recogniser()

    val batteryExempt: Boolean
        get() = runCatching {
            getApplication<Application>().getSystemService(PowerManager::class.java)
                .isIgnoringBatteryOptimizations(getApplication<Application>().packageName)
        }.getOrDefault(false)

    var voiceOption: VoiceOption
        get() = settings.voiceOption
        set(value) {
            settings.voiceOption = value
            if (value == VoiceOption.MALE_VOICE && settings.voice in setOf("Aoede", "Kore", "Leda", "Zephyr")) {
                settings.voice = "Puck"
            } else if ((value == VoiceOption.RIN_FEMALE || value == VoiceOption.GEMINI_FEMALE) &&
                settings.voice in setOf("Puck", "Charon", "Fenrir", "Orus")
            ) {
                settings.voice = Settings.DEFAULT_FEMALE_GEMINI_VOICE
            }
            local.refreshVoices()
        }

    var systemTtsVoiceName: String
        get() = settings.systemTtsVoiceName
        set(value) { settings.systemTtsVoiceName = value; local.refreshVoices() }
    var geminiVoiceName: String
        get() = settings.voice
        set(value) { settings.voice = value }
    var voiceSpeed: Float
        get() = settings.voiceSpeed
        set(value) { settings.voiceSpeed = value }
    var voicePitch: Float
        get() = settings.voicePitch
        set(value) { settings.voicePitch = value }

    fun setPersonalityMode(mode: PersonalityMode) {
        settings.personalityMode = mode
        EmotionEngine.configure(mode, settings.emotionMode, settings.adaptiveEmotion)
        if (settings.adaptiveEmotion) EmotionEngine.setEmotion(mode.defaultEmotion)
    }

    fun setEmotionMode(emotionValue: Emotion) { settings.emotionMode = emotionValue; EmotionEngine.setEmotion(emotionValue) }
    fun setAdaptiveEmotion(enabled: Boolean) {
        settings.adaptiveEmotion = enabled
        EmotionEngine.configure(settings.personalityMode, settings.emotionMode, enabled)
    }

    fun speakText(text: String) { if (text.isNotBlank()) local.speak(text) }
    fun sendChatMessage(text: String) { val clean = text.trim(); if (clean.isNotEmpty()) local.typed(clean) }

    fun testVoice(sampleText: String? = null) {
        local.refreshVoices()
        val phrase = sampleText ?: Branding.startupGreeting(
            aiName = settings.aiName,
            personality = settings.personalityMode,
            userNickname = settings.userNickname,
            replyLanguage = settings.replyLanguage,
            emotion = EmotionEngine.emotion.value,
        )
        local.speak(phrase)
    }

    fun previewGeminiVoice(voiceName: String) {
        if (previewingVoice.value == voiceName) {
            voicePreviewPlayer.stop()
        } else {
            voicePreviewPlayer.preview(voiceName)
        }
    }

    fun stopVoicePreview() = voicePreviewPlayer.stop()

    fun applyAndConfirmSettings() {
        EmotionEngine.configure(settings.personalityMode, settings.emotionMode, settings.adaptiveEmotion)
        local.refreshVoices()
        session.refreshProviderState()
        refreshMemories()
        BackgroundTaskEngine.refreshSystemStatus(getApplication())
        RinController.get(getApplication()).syncWakeEngine()
        if (settings.backgroundServiceEnabled && !BackgroundTaskEngine.status.value.enabled) {
            BackgroundTaskEngine.start(getApplication())
        }
    }

    fun refreshBackgroundStatus() = BackgroundTaskEngine.refreshSystemStatus(getApplication())
    fun startBackgroundService() = BackgroundTaskEngine.start(getApplication())
    fun stopBackgroundService() {
        settings.backgroundWakeWordEnabled = false
        RinController.get(getApplication()).stopAssistantSession("Stopped by user")
        BackgroundTaskEngine.stop(getApplication())
    }

    fun hasKeyFor(provider: AiProvider): Boolean = session.hasKeyFor(provider)
    fun currentModelFor(provider: AiProvider): String = session.currentModelFor(provider)
    fun setProviderAndModel(provider: AiProvider, model: String) = session.setProviderAndModel(provider, model)

    suspend fun testAiConnection(provider: AiProvider, candidateKey: String?, model: String, customBaseUrl: String = settings.customApiBaseUrl) =
        session.testProviderConnection(provider, candidateKey, model, customBaseUrl)

    suspend fun testGeminiLiveConnection(candidateKey: String? = null, model: String = settings.model) =
        session.testGeminiLiveConnection(candidateKey, model)

    suspend fun discoverCustomModels(baseUrl: String = settings.customApiBaseUrl, candidateKey: String? = null) =
        session.discoverCustomModels(baseUrl, candidateKey)

    suspend fun saveProviderKey(provider: AiProvider, key: String, model: String = "", asExtraBackup: Boolean = false, customBaseUrl: String = settings.customApiBaseUrl) =
        session.saveProviderKey(provider, key, model, asExtraBackup, customBaseUrl)

    fun removeProviderKey(provider: AiProvider) = session.forgetProviderKey(provider)
    suspend fun saveKey(key: String): String? = session.saveKey(key)
    fun forgetKey() = session.forgetKey()

    fun start() {
        voicePreviewPlayer.stop()
        RinController.get(getApplication()).startAssistantSession()
    }

    fun stop() {
        voicePreviewPlayer.stop()
        RinController.get(getApplication()).stopAssistantSession("Stop button")
    }
    fun interrupt() { local.stop(); session.interrupt() }
    fun permissionAnswered(granted: Boolean) = session.permissionAnswered(granted)
    fun micUnavailable() = session.micUnavailable()
    var analyticsConsent: Boolean?
        get() = settings.analyticsConsent
        set(value) { settings.analyticsConsent = value; UsageStats.applyConsent(getApplication()) }
}
