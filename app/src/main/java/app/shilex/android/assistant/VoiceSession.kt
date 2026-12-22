package app.shilex.android.assistant

import android.app.Application
import android.content.Context
import android.os.SystemClock
import app.shilex.android.Branding
import app.shilex.android.Diag
import app.shilex.android.ai.AiProvider
import app.shilex.android.ai.AiProviderClient
import app.shilex.android.ai.ConnectionTestResult
import app.shilex.android.audio.AudioRoute
import app.shilex.android.audio.MicRecorder
import app.shilex.android.audio.MusicPause
import app.shilex.android.audio.Speaker
import app.shilex.android.audio.TalkOver
import app.shilex.android.audio.VOICE_LEVEL
import app.shilex.android.audio.headphonesConnected
import app.shilex.android.audio.pcmLevel
import app.shilex.android.control.ControlService
import app.shilex.android.data.GeminiSlotInfo
import app.shilex.android.data.KeyVault
import app.shilex.android.data.Network
import app.shilex.android.data.Settings
import app.shilex.android.data.UsageStats
import app.shilex.android.data.VoiceOption
import app.shilex.android.data.VoiceSelectionMode
import app.shilex.android.tools.SelfCloseSignal
import app.shilex.android.tools.VoiceSwitchSignal
import app.shilex.android.tools.Weather
import app.shilex.android.tools.WeatherSnapshot
import app.shilex.android.wake.WakePhrase
import app.shilex.android.learn.Habits
import app.shilex.android.live.LiveClient
import app.shilex.android.live.LiveEvent
import app.shilex.android.live.LiveProtocol
import app.shilex.android.local.ActivityLog
import app.shilex.android.local.LocalPhase
import app.shilex.android.local.LocalTurn
import app.shilex.android.local.ReplyVoice
import app.shilex.android.memory.MemoryStore
import app.shilex.android.task.BackgroundTaskEngine
import app.shilex.android.task.TaskTracker
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import okhttp3.OkHttpClient
import java.time.LocalTime
import java.time.ZonedDateTime
import java.util.concurrent.TimeUnit

enum class Phase { Off, Connecting, Listening, Speaking }

data class UiState(
    val hasKey: Boolean,
    val hasAnyKey: Boolean = hasKey,
    val activeProvider: AiProvider = AiProvider.GEMINI,
    val activeModel: String = AiProvider.GEMINI.defaultModel,
    val phase: Phase = Phase.Off,
    val lines: List<Line> = emptyList(),
    val problem: String? = null,
    /** A permission a tool needs; the screen asks for it, then calls permissionAnswered. */
    val permissionNeeded: String? = null,
)

/**
 * RIN AI Voice & Multi-Provider AI Session.
 * - Uses Google Gemini Live WebSocket when Gemini + Live mode is selected for voice sessions.
 * - Supports Google Gemini REST, OpenAI, and Anthropic Claude with female-default emotion-aware TTS.
 * - Coordinates cleanly with [BackgroundTaskEngine] and [VoiceService] without floating watermarks.
 */
class VoiceSession private constructor(private val app: Application) : LiveClient.Listener {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private val vault = KeyVault(app)
    private val settings = Settings(app)
    private val http = OkHttpClient.Builder().pingInterval(20, TimeUnit.SECONDS).build()
    private val aiClient = AiProviderClient(http)
    private val client = LiveClient(http)
    private val speaker = Speaker()
    private val audioRoute = AudioRoute(app)
    private val mic = MicRecorder(::onMicChunk)
    private val talkOver = TalkOver(speaker)
    private val transcript = Transcript()
    private val tools = ToolRunner(
        app,
        http,
        scope,
        answer = { client.send(LiveProtocol.toolResponseMessage(it)) },
        askPermission = { permission -> _state.update { it.copy(permissionNeeded = permission) } },
        onScreen = { screenVisible },
        note = { if (wanted) client.send(LiveProtocol.appNoteMessage(it)) },
        endSoon = ::endAfterReply,
    )
    private val musicPause = MusicPause(app)

    /** Set by MainActivity; apps can only be opened directly while RIN AI is on screen. */
    @Volatile var screenVisible = false

    private val _state = MutableStateFlow(buildInitialState())
    val state: StateFlow<UiState> = _state.asStateFlow()

    private val _level = MutableStateFlow(0f)

    /** Loudness of the user's voice or the reply, 0..1, so the character & waveform animate with it. */
    val level: StateFlow<Float> = _level.asStateFlow()

    private val _geminiSlots = MutableStateFlow(vault.geminiSlotInfos())
    val geminiSlots: StateFlow<List<GeminiSlotInfo>> = _geminiSlots.asStateFlow()

    @Volatile private var wanted = false
    @Volatile private var startedAt = 0L
    @Volatile private var musicAsked = false
    @Volatile private var pendingText: String? = null
    @Volatile private var greetedThisSession = false

    /** True from start() until stop(). */
    val active: Boolean get() = wanted

    @Volatile private var resumeHandle: String? = null
    @Volatile private var droppingReply = false
    @Volatile private var lastActivity = 0L
    private var retries = 0
    private var geminiKeyIndex = 0
    private var activeLiveSlot = 0
    private var watchdog: Job? = null
    private var restJob: Job? = null
    private var greetingClient: LiveClient? = null
    private var greetingJob: Job? = null

    private var connectAt = 0L
    @Volatile private var heardUser = false
    @Volatile private var replyStarted = false
    @Volatile private var voiceAt = 0L
    @Volatile private var mutedChunks = 0
    @Volatile private var loudest = 0

    init {
        EmotionEngine.configure(settings.personalityMode, settings.emotionMode, settings.adaptiveEmotion)
        BackgroundTaskEngine.refreshSystemStatus(app)
        scope.launch {
            ReplyVoice.speakingNow.collect { speaking ->
                if (!wanted && restJob?.isActive != true) {
                    if (speaking) {
                        _level.value = 0.55f
                    } else if (_level.value > 0f) {
                        _level.value = 0f
                    }
                }
            }
        }
        scope.launch {
            VoiceSwitchSignal.events.collect { newVoice ->
                if (wanted) {
                    Diag.i("voice: live switching to $newVoice")
                    scope.launch {
                        while (speaker.isAudible(tailMs = 0)) delay(80)
                        if (wanted) {
                            mic.stop()
                            client.close()
                            connect()
                        }
                    }
                }
            }
        }
    }

    private fun buildInitialState(): UiState {
        val provider = AiProvider.fromId(settings.aiProviderId)
        val model = currentModelFor(provider)
        return UiState(
            hasKey = vault.hasProviderKey(provider),
            hasAnyKey = vault.hasAnyKey(),
            activeProvider = provider,
            activeModel = model,
        )
    }

    fun activeProvider(): AiProvider = AiProvider.fromId(settings.aiProviderId)

    fun currentModelFor(provider: AiProvider = activeProvider()): String = when {
        provider == AiProvider.GEMINI && settings.geminiLiveMode -> settings.model
        provider == AiProvider.CUSTOM -> settings.customApiModel.ifBlank { provider.defaultModel }
        else -> settings.aiChatModel.takeIf { it in provider.models } ?: provider.defaultModel
    }

    fun usesGeminiLiveVoice(): Boolean =
        activeProvider() == AiProvider.GEMINI && settings.geminiLiveMode && vault.hasProviderKey(AiProvider.GEMINI)

    fun hasConfiguredAi(): Boolean = vault.hasProviderKey(activeProvider())

    suspend fun discoverCustomModels(baseUrl: String, candidateKey: String? = null) =
        aiClient.fetchCustomModels(
            baseUrl = baseUrl.ifBlank { settings.customApiBaseUrl },
            apiKey = candidateKey?.trim()?.takeIf { it.isNotEmpty() } ?: vault.readProviderKey(AiProvider.CUSTOM).orEmpty(),
        )

    fun refreshProviderState() {
        val provider = activeProvider()
        val model = currentModelFor(provider)
        _geminiSlots.value = vault.geminiSlotInfos()
        _state.update {
            it.copy(
                hasKey = vault.hasProviderKey(provider),
                hasAnyKey = vault.hasAnyKey(),
                activeProvider = provider,
                activeModel = model,
            )
        }
    }

    fun setProviderAndModel(provider: AiProvider, model: String) {
        if (wanted) stop("provider changed")
        settings.aiProviderId = provider.id
        if (provider == AiProvider.GEMINI && "live" in model) {
            settings.geminiLiveMode = true
            settings.model = model
        } else if (provider == AiProvider.CUSTOM) {
            settings.customApiModel = model.ifBlank { provider.defaultModel }
        } else {
            if (provider == AiProvider.GEMINI) settings.geminiLiveMode = false
            settings.aiChatModel = model.ifBlank { provider.defaultModel }
        }
        refreshProviderState()
    }

    suspend fun testProviderConnection(
        provider: AiProvider,
        candidateKey: String?,
        model: String,
        customBaseUrl: String = settings.customApiBaseUrl,
    ): ConnectionTestResult {
        val keyToUse = candidateKey?.trim()?.takeIf { it.isNotEmpty() }
            ?: vault.allKeysForProvider(provider).firstOrNull().orEmpty()
        return aiClient.testConnection(provider, keyToUse, model, customBaseUrl)
    }

    suspend fun testGeminiLiveConnection(
        candidateKey: String? = null,
        model: String = settings.model,
    ): ConnectionTestResult {
        val keyToUse = candidateKey?.trim()?.takeIf { it.isNotEmpty() }
            ?: vault.allKeysForProvider(AiProvider.GEMINI).firstOrNull().orEmpty()
        return aiClient.testGeminiLiveConnection(keyToUse, model)
    }

    suspend fun saveProviderKey(
        provider: AiProvider,
        rawKey: String,
        model: String = "",
        asExtraBackup: Boolean = false,
        customBaseUrl: String = settings.customApiBaseUrl,
    ): String? {
        val trimmed = rawKey.trim()
        if (trimmed.isEmpty()) return "Paste your ${provider.keyLabel} first."
        val check = aiClient.testConnection(provider, trimmed, model.ifBlank { provider.defaultModel }, customBaseUrl)
        if (!check.ok) return check.message
        val writeResult = runCatching {
            if (asExtraBackup && vault.hasProviderKey(provider)) {
                vault.addExtraProviderKey(provider, trimmed)
            } else {
                vault.writeProviderKey(provider, trimmed)
            }
        }
        if (writeResult.isFailure) {
            Diag.w("key: couldn't save ${provider.id} key to Keystore")
            return "This phone couldn't save the key safely. Restart the phone and try again."
        }
        if (provider == AiProvider.CUSTOM) {
            settings.customApiBaseUrl = customBaseUrl
            if (model.isNotBlank()) settings.customApiModel = model
        }
        settings.aiProviderId = provider.id
        if (model.isNotBlank()) {
            if (provider == AiProvider.GEMINI && "live" in model) {
                settings.geminiLiveMode = true
                settings.model = model
            } else if (provider == AiProvider.CUSTOM) {
                settings.customApiModel = model
            } else {
                settings.aiChatModel = model
            }
        }
        refreshProviderState()
        _state.update { it.copy(problem = null) }
        return null
    }

    suspend fun saveKey(key: String): String? = saveProviderKey(AiProvider.GEMINI, key)

    fun forgetProviderKey(provider: AiProvider) {
        if (wanted && activeProvider() == provider) stop("key removed")
        vault.removeProviderKey(provider)
        refreshProviderState()
    }

    fun extraKeysFor(provider: AiProvider): List<String> = vault.extraProviderKeys(provider)

    fun removeExtraKeyFor(provider: AiProvider, index: Int) {
        vault.removeExtraProviderKey(provider, index)
        refreshProviderState()
    }

    suspend fun saveGeminiSlot(slot: Int, rawKey: String): String? {
        val trimmed = rawKey.trim()
        if (trimmed.isEmpty()) return "Paste a Gemini API key first."
        val check = aiClient.testConnection(AiProvider.GEMINI, trimmed, AiProvider.GEMINI.defaultModel)
        if (!check.ok) return check.message
        val writeResult = runCatching {
            vault.writeGeminiSlot(slot, trimmed)
            vault.markGeminiSlotWorking(slot)
        }
        if (writeResult.isFailure) {
            return "Couldn't save Gemini key slot ${slot + 1} safely in Keystore."
        }
        refreshProviderState()
        _state.update { it.copy(problem = null) }
        return null
    }

    fun removeGeminiSlot(slot: Int) {
        vault.removeGeminiSlot(slot)
        refreshProviderState()
    }

    fun setActiveGeminiSlot(slot: Int) {
        vault.activeGeminiSlot = slot
        vault.markGeminiSlotWorking(slot)
        refreshProviderState()
    }

    suspend fun testGeminiSlot(slot: Int, candidateKey: String?): ConnectionTestResult {
        val keyToUse = candidateKey?.trim()?.takeIf { it.isNotEmpty() } ?: vault.readGeminiSlot(slot).orEmpty()
        val res = aiClient.testConnection(AiProvider.GEMINI, keyToUse, AiProvider.GEMINI.defaultModel)
        if (res.ok && keyToUse.isNotEmpty()) {
            vault.markGeminiSlotWorking(slot)
        } else if (!res.ok && keyToUse.isNotEmpty() && AiProviderClient.isQuotaOrExpiryMessage(res.message)) {
            vault.advanceGeminiSlotAfterFailure(slot, isQuotaOrExpiry = true)
        }
        refreshProviderState()
        return res
    }

    suspend fun fetchWeatherSnapshot(city: String): WeatherSnapshot? =
        kotlinx.coroutines.withContext(Dispatchers.IO) {
            runCatching { Weather.fetchDetailed(http, city.ifBlank { settings.homeCity }) }.getOrNull()
        }

    fun forgetKey() = forgetProviderKey(activeProvider())

    fun hasKeyFor(provider: AiProvider): Boolean = vault.hasProviderKey(provider)

    /**
     * Speaks RIN AI's Bengali Assalamu Alaikum greeting once per app session (adapted to
     * Girlfriend Mode or Standard Mode) using Google Gemini's Female Voice when online.
     */
    fun greetIfFirstInSession() {
        if (greetedThisSession) return
        greetedThisSession = true
        val memStore = MemoryStore(app)
        EmotionEngine.setBondScore(memStore.interactionCount)
        EmotionEngine.configure(settings.personalityMode, settings.emotionMode, settings.adaptiveEmotion)
        EmotionEngine.setEmotion(settings.personalityMode.defaultEmotion)
        val pendingTask = memStore.pendingTaskSummary
        if (pendingTask.isNotEmpty()) memStore.pendingTaskSummary = ""
        val greeting = Branding.startupGreeting(
            aiName = settings.aiName,
            personality = settings.personalityMode,
            userNickname = settings.userNickname,
            replyLanguage = settings.replyLanguage,
            emotion = EmotionEngine.emotion.value,
            pendingTaskSummary = pendingTask,
        )
        _state.update { it.copy(lines = transcript.add(fromUser = false, greeting)) }
        transcript.endTurn()

        val geminiKey = vault.allKeysForProvider(AiProvider.GEMINI).firstOrNull()
        val effectiveVoice = resolveGeminiLiveVoice()
        val preferGeminiAudio = (settings.voiceSelectionMode == VoiceSelectionMode.DEFAULT_MODEL_DRIVEN || settings.voiceOption != VoiceOption.SYSTEM_TTS) &&
            geminiKey != null &&
            Network.online(app)
        if (!preferGeminiAudio) {
            LocalTurn.get(app).speak(greeting)
            return
        }

        speakStartupGreetingViaGemini(geminiKey, greeting, effectiveVoice)
    }

    private fun speakStartupGreetingViaGemini(apiKey: String, greeting: String, liveVoice: String) {
        greetingJob?.cancel()
        greetingClient?.close()
        val oneShot = LiveClient(http)
        greetingClient = oneShot
        var audioStarted = false

        greetingJob = scope.launch {
            delay(4_500L)
            if (!audioStarted && !wanted) {
                oneShot.close()
                if (greetingClient === oneShot) greetingClient = null
                LocalTurn.get(app).speak(greeting)
            }
        }

        val setup = LiveProtocol.Setup(
            model = settings.model,
            systemInstruction = "You are ${settings.aiName} (${Branding.APP_NAME}). Speak ONLY the exact greeting requested by the user verbatim in a soft, affectionate, natural female voice with Bengali warmth. Do not add extra words or read emojis aloud.",
            voice = liveVoice,
            languages = settings.speechLanguages,
            resumeHandle = null,
        )
        oneShot.connect(apiKey, setup, object : LiveClient.Listener {
            override fun onEvent(event: LiveEvent) {
                when (event) {
                    LiveEvent.SetupComplete -> {
                        if (wanted) {
                            oneShot.close()
                            return
                        }
                        oneShot.send(LiveProtocol.userTextMessage("Speak this greeting warmly verbatim: $greeting"))
                    }
                    is LiveEvent.Audio -> {
                        if (wanted) {
                            oneShot.close()
                            return
                        }
                        audioStarted = true
                        speaker.play(event.pcm, event.sampleRate)
                        _level.value = loudness(pcmLevel(event.pcm))
                        _state.update { it.copy(phase = Phase.Speaking) }
                        EmotionEngine.onStateChange(Phase.Speaking, LocalPhase.Idle, hasError = false)
                    }
                    LiveEvent.TurnComplete -> {
                        speaker.endReply()
                        oneShot.close()
                        if (greetingClient === oneShot) greetingClient = null
                        scope.launch {
                            while (speaker.isAudible(tailMs = 0)) delay(100)
                            if (!wanted && restJob?.isActive != true) {
                                _level.value = 0f
                                _state.update { it.copy(phase = Phase.Off) }
                                EmotionEngine.onStateChange(Phase.Off, LocalPhase.Idle, hasError = false)
                            }
                        }
                    }
                    else -> Unit
                }
            }

            override fun onClosed(problem: String?) {
                if (greetingClient === oneShot) greetingClient = null
                if (!audioStarted && !wanted) {
                    scope.launch {
                        LocalTurn.get(app).speak(greeting)
                    }
                }
            }
        })
    }

    fun clearConversation() {
        transcript.clear()
        _state.update { it.copy(lines = emptyList(), problem = null) }
    }

    fun addLocalExchange(userText: String?, assistantReply: String) {
        userText?.takeIf { it.isNotBlank() }?.let {
            transcript.add(fromUser = true, it)
            transcript.endTurn()
        }
        if (assistantReply.isNotBlank()) {
            transcript.add(fromUser = false, assistantReply)
            transcript.endTurn()
        }
        _state.update { it.copy(lines = transcript.snapshot()) }
    }

    /**
     * Starts a voice session (Gemini Live when active) or handles [firstText] via the
     * selected AI provider (Gemini, OpenAI, Claude, or Custom).
     */
    fun start(firstText: String? = null, resumeVoiceAfterReply: Boolean = false) {
        greetingJob?.cancel()
        greetingClient?.close()
        greetingClient = null
        val provider = activeProvider()
        if (firstText != null) {
            val memStore = MemoryStore(app)
            memStore.learnFromUserText(firstText, settings.infiniteMemoryMode)
            EmotionEngine.setBondScore(memStore.interactionCount)
            val preferBn = settings.replyLanguage == "bn" || firstText.any { it in '\u0980'..'\u09FF' }
            if (Branding.isDeveloperProfileOpenRequest(firstText)) {
                val opened = Branding.openDeveloperTikTok(app)
                val reply = if (opened) {
                    if (preferBn) Branding.DEVELOPER_OPEN_REPLY_BN else Branding.DEVELOPER_OPEN_REPLY_EN
                } else {
                    "Could not open ${Branding.DEVELOPER_TIKTOK_URL}."
                }
                addLocalExchange(firstText, reply)
                if (!settings.postTaskSilentMode) LocalTurn.get(app).speak(reply)
                return
            }
            Branding.matchIdentityOrDeveloperReply(firstText, preferBn)?.let { deterministicReply ->
                EmotionEngine.reactToText(firstText, fromUser = true)
                addLocalExchange(firstText, deterministicReply)
                LocalTurn.get(app).speak(deterministicReply)
                return
            }
            if (settings.allowAngerSelfClose && EmotionEngine.looksAngryOrDisrespectful(firstText.lowercase())) {
                EmotionEngine.setEmotion(Emotion.ANGRY)
                val goodbye = if (preferBn) {
                    "আমারও খারাপ লাগে, এভাবে কথা বললে আমি এখন কথা বলবো না। ভালো থেকো।"
                } else {
                    "That genuinely hurt—I need some space right now. Closing ${Branding.APP_NAME}."
                }
                addLocalExchange(firstText, goodbye)
                LocalTurn.get(app).speak(goodbye)
                scope.launch {
                    delay(1_800L)
                    stop("anger self-close")
                    SelfCloseSignal.trigger("Closed due to user anger")
                }
                return
            }
        }

        if (provider != AiProvider.GEMINI || !settings.geminiLiveMode) {
            if (firstText != null) {
                askRestProvider(provider, firstText, resumeVoiceAfterReply)
            } else {
                LocalTurn.get(app).start()
            }
            return
        }

        // Typed during a live Gemini session: send now, or once connected.
        if (wanted && firstText != null) {
            tools.userSpoke(firstText)
            _state.update { it.copy(lines = transcript.add(fromUser = true, firstText)) }
            transcript.endTurn()
            if (_state.value.phase == Phase.Connecting) pendingText = firstText else client.send(LiveProtocol.userTextMessage(firstText))
            return
        }

        pendingText = firstText
        musicPause.pause()
        audioRoute.acquire()
        if (wanted) return
        wanted = true
        retries = 0
        geminiKeyIndex = 0
        resumeHandle = null
        resetTurnLog()
        musicAsked = false
        Diag.i("session: start (headphones=${headphonesConnected(app)}, provider=${provider.id}, continuous=${settings.continuousListening})")
        talkOver.reset(newConversation = true)
        VoiceService.start(app)
        ControlService.instance?.overlay?.clearStopped()
        lastActivity = SystemClock.elapsedRealtime()
        startedAt = lastActivity
        connect()
        watchdog = scope.launch {
            var musicChecks = 0
            var repaused = false
            while (isActive) {
                delay(WATCH_MS)
                musicChecks = if (musicPause.othersPlaying() && !speaker.isAudible(tailMs = 1_500)) musicChecks + 1 else 0
                if (musicAsked) {
                    musicChecks = 0
                } else if (musicChecks >= 1 && !repaused) {
                    repaused = true
                    musicChecks = 0
                    Diag.i("audio: music resumed by itself, pausing again")
                    musicPause.pause()
                } else if (musicChecks >= 2 && !settings.continuousListening) {
                    stop("music playing")
                } else if (!settings.continuousListening && SystemClock.elapsedRealtime() - lastActivity > IDLE_MS) {
                    stop("idle for 3 minutes")
                    _state.update { it.copy(problem = VoiceService.IDLE_PROBLEM) }
                }
            }
        }
    }

    private fun askRestProvider(provider: AiProvider, userText: String, resumeVoiceAfterReply: Boolean = false) {
        val keys = vault.allKeysForProvider(provider)
        if (keys.isEmpty()) {
            _state.update {
                it.copy(
                    problem = "Add your ${provider.displayName} API key in Settings → AI Provider.",
                    phase = Phase.Off,
                )
            }
            return
        }
        val historySnapshot = transcript.snapshot()
        EmotionEngine.reactToText(userText, fromUser = true)
        _state.update {
            it.copy(
                lines = transcript.add(fromUser = true, userText),
                phase = Phase.Connecting,
                problem = null,
            )
        }
        transcript.endTurn()
        EmotionEngine.onStateChange(Phase.Connecting, LocalPhase.Idle, hasError = false)

        val chosenModel = currentModelFor(provider)
        val systemPrompt = Instructions.build(
            replyLanguage = settings.replyLanguage,
            now = ZonedDateTime.now(),
            habits = if (settings.learning) Habits.get(app).summaryUnlessLocked(app, LocalTime.now().hour) else "",
            personality = settings.personalityMode,
            emotion = EmotionEngine.emotion.value,
            conversationStyle = settings.conversationStyle,
            userMemoryContext = MemoryStore(app).promptContext(settings.infiniteMemoryMode),
            allowAutoSendMessages = settings.allowAutoSendMessages,
            aiName = settings.aiName,
            userNickname = settings.userNickname,
            postTaskSilentMode = settings.postTaskSilentMode,
            compactResponseMode = settings.compactResponseMode,
            oneTimeInstallPermission = settings.oneTimeInstallPermission,
            persistentMasterPermission = settings.persistentMasterPermission,
        )

        restJob?.cancel()
        restJob = scope.launch {
            val result = aiClient.sendMessage(
                provider = provider,
                apiKeys = keys,
                model = chosenModel,
                systemPrompt = systemPrompt,
                history = historySnapshot,
                userMessage = userText,
                customBaseUrl = settings.customApiBaseUrl,
                onKeyFailed = { failedKey, isQuotaOrExpiry ->
                    if (provider == AiProvider.GEMINI) {
                        val slot = vault.findGeminiSlotForKey(failedKey)
                        if (slot >= 0) {
                            val nextSlot = vault.advanceGeminiSlotAfterFailure(slot, isQuotaOrExpiry)
                            if (nextSlot != null) {
                                ActivityLog.add(ActivityLog.Entry("Gemini Key Auto-Switch", "Slot ${slot + 1} switched to Slot ${nextSlot + 1}", local = true))
                            }
                            _geminiSlots.value = vault.geminiSlotInfos()
                        }
                    }
                },
                onKeySucceeded = { workingKey ->
                    if (provider == AiProvider.GEMINI) {
                        vault.markGeminiKeyWorking(workingKey)
                        _geminiSlots.value = vault.geminiSlotInfos()
                    }
                },
            )
            result.onSuccess { reply ->
                EmotionEngine.reactToText(reply, fromUser = false)
                _state.update {
                    it.copy(
                        lines = transcript.add(fromUser = false, reply),
                        phase = Phase.Speaking,
                        problem = null,
                    )
                }
                transcript.endTurn()
                ActivityLog.add(ActivityLog.Entry(userText.take(48), reply.take(96), local = false))
                LocalTurn.get(app).speak(reply)
                delay(400L)
                while (ReplyVoice.speakingNow.value) {
                    delay(150L)
                }
                _state.update { it.copy(phase = Phase.Off) }
                EmotionEngine.onStateChange(Phase.Off, LocalPhase.Idle, hasError = false)
                if (resumeVoiceAfterReply && settings.continuousListening) {
                    LocalTurn.get(app).start()
                }
            }.onFailure { err ->
                val msg = err.localizedMessage ?: "AI request failed"
                _state.update { it.copy(phase = Phase.Off, problem = msg) }
                EmotionEngine.onStateChange(Phase.Off, LocalPhase.Idle, hasError = true)
            }
        }
    }

    /** Ends the session; [reason] goes to the diagnostic log. */
    fun stop(reason: String) {
        if (wanted) Diag.i("session: stop ($reason)")
        if (wanted && lastActivity > startedAt) UsageStats.geminiDone(app, reason, SystemClock.elapsedRealtime() - startedAt)
        wanted = false
        restJob?.cancel()
        restJob = null
        VoiceService.stop(app)
        musicPause.resume()
        audioRoute.release()
        tools.reset()
        ControlService.instance?.overlay?.cancelPending()
        watchdog?.cancel()
        mic.stop()
        client.close()
        speaker.flush()
        transcript.endTurn()
        _state.update { it.copy(phase = Phase.Off) }
        EmotionEngine.onStateChange(Phase.Off, LocalPhase.Idle, hasError = false)
        _level.value = 0f
        RinController.get(app).onSessionEnded()
    }

    private fun loudness(level: Int) = (level / LOUD_LEVEL).coerceIn(0f, 1f)

    private fun endAfterReply() {
        musicAsked = true
        scope.launch {
            delay(300)
            while (speaker.isAudible(tailMs = 0) || _state.value.phase == Phase.Connecting) delay(100)
            if (wanted) stop("music started")
        }
    }

    fun interrupt(how: String = "tap") {
        if (_state.value.phase != Phase.Speaking) return
        Diag.i("reply: stopped by $how")
        droppingReply = true
        speaker.flush()
        _state.update { it.copy(phase = Phase.Listening) }
        EmotionEngine.onStateChange(Phase.Listening, LocalPhase.Idle, hasError = false)
    }

    fun permissionAnswered(granted: Boolean) {
        val permission = _state.value.permissionNeeded ?: return
        _state.update { it.copy(permissionNeeded = null) }
        if (wanted) client.send(LiveProtocol.appNoteMessage(ToolRunner.permissionNote(permission, granted)))
    }

    fun micUnavailable() {
        stop("mic permission refused")
        _state.update { it.copy(problem = "The microphone is needed to talk. Allow it in the app's settings.") }
        EmotionEngine.onStateChange(Phase.Off, LocalPhase.Idle, hasError = true)
    }

    private fun resolveGeminiLiveVoice(): String {
        if (settings.voiceSelectionMode == VoiceSelectionMode.DEFAULT_MODEL_DRIVEN) {
            return if (settings.personalityMode.preferMaleDefaultVoice) {
                Settings.DEFAULT_MALE_GEMINI_VOICE
            } else {
                Settings.DEFAULT_FEMALE_GEMINI_VOICE
            }
        }
        val current = settings.voice
        return when (settings.voiceOption) {
            VoiceOption.MALE_VOICE -> if (current in MALE_GEMINI_VOICES) current else Settings.DEFAULT_MALE_GEMINI_VOICE
            VoiceOption.RIN_FEMALE, VoiceOption.GEMINI_FEMALE, VoiceOption.SYSTEM_TTS ->
                if (current in FEMALE_GEMINI_VOICES) current else Settings.DEFAULT_FEMALE_GEMINI_VOICE
        }
    }

    private fun connect() {
        val ordered = vault.orderedGeminiSlotKeys()
        if (ordered.isEmpty()) {
            wanted = false
            _state.update { it.copy(hasKey = false, phase = Phase.Off) }
            return
        }
        val (slotIdx, key) = ordered[geminiKeyIndex % ordered.size]
        activeLiveSlot = slotIdx
        _state.update { it.copy(phase = Phase.Connecting, problem = null) }
        EmotionEngine.onStateChange(Phase.Connecting, LocalPhase.Idle, hasError = false)
        connectAt = SystemClock.elapsedRealtime()
        Diag.i("socket: connecting slot ${slotIdx + 1} (try ${retries + 1}, resume=${resumeHandle != null}, model=${settings.model})")
        val setup = LiveProtocol.Setup(
            model = settings.model,
            systemInstruction = Instructions.build(
                replyLanguage = settings.replyLanguage,
                now = ZonedDateTime.now(),
                habits = if (settings.learning) Habits.get(app).summaryUnlessLocked(app, LocalTime.now().hour) else "",
                personality = settings.personalityMode,
                emotion = EmotionEngine.emotion.value,
                conversationStyle = settings.conversationStyle,
                userMemoryContext = MemoryStore(app).promptContext(settings.infiniteMemoryMode),
                allowAutoSendMessages = settings.allowAutoSendMessages,
                aiName = settings.aiName,
                userNickname = settings.userNickname,
                postTaskSilentMode = settings.postTaskSilentMode,
                compactResponseMode = settings.compactResponseMode,
                oneTimeInstallPermission = settings.oneTimeInstallPermission,
                persistentMasterPermission = settings.persistentMasterPermission,
            ),
            voice = resolveGeminiLiveVoice(),
            languages = settings.speechLanguages,
            resumeHandle = resumeHandle,
            tools = tools.declarations(),
        )
        client.connect(key, setup, this)
    }

    override fun onEvent(event: LiveEvent) {
        when (event) {
            LiveEvent.SetupComplete -> {
                Diag.i("socket: ready in ${SystemClock.elapsedRealtime() - connectAt} ms")
                retries = 0
                audioRoute.refreshRouting()
                VoiceService.playConnectChime()
                if (!mic.start()) {
                    stop("mic busy")
                    _state.update { it.copy(problem = "Another app is using the microphone.") }
                    return
                }
                _state.update { it.copy(phase = Phase.Listening) }
                EmotionEngine.onStateChange(Phase.Listening, LocalPhase.Idle, hasError = false)
                pendingText?.let {
                    pendingText = null
                    _state.update { s -> s.copy(lines = transcript.add(fromUser = true, it)) }
                    transcript.endTurn()
                    client.send(LiveProtocol.userTextMessage(it))
                }
            }
            is LiveEvent.Audio -> if (!droppingReply && !(settings.postTaskSilentMode && tools.ranTaskThisTurn)) {
                if (!replyStarted) {
                    replyStarted = true
                    val wait = if (voiceAt > 0) "${SystemClock.elapsedRealtime() - voiceAt} ms after you stopped talking" else "with no voice heard"
                    Diag.i("reply: first audio $wait")
                }
                speaker.play(event.pcm, event.sampleRate)
                _level.value = loudness(pcmLevel(event.pcm))
                _state.update { it.copy(phase = Phase.Speaking) }
                EmotionEngine.onStateChange(Phase.Speaking, LocalPhase.Idle, hasError = false)
            }
            is LiveEvent.UserText -> {
                lastActivity = SystemClock.elapsedRealtime()
                val lowerText = event.text.trim().lowercase()
                if (WakePhrase.matchesStop(lowerText)) {
                    Diag.i("session: stop phrase heard ('${event.text}')")
                    stop("stop phrase")
                    return
                }
                if (settings.conversationalInterrupt) {
                    if ("rin stop" in lowerText || "stop rin" in lowerText || "রিন থামো" in lowerText) {
                        settings.wakeGateActive = false
                    } else if ("hey rin" in lowerText || "hi rin" in lowerText || "ok rin" in lowerText) {
                        settings.wakeGateActive = true
                    }
                }
                if (!heardUser) {
                    Diag.i("user: speech heard")
                    TaskTracker.heard()
                }
                heardUser = true
                val memStore = MemoryStore(app)
                memStore.learnFromUserText(event.text, settings.infiniteMemoryMode)
                EmotionEngine.setBondScore(memStore.interactionCount)
                tools.userSpoke(event.text)
                EmotionEngine.reactToText(event.text, fromUser = true)
                _state.update { it.copy(lines = transcript.add(fromUser = true, event.text)) }
                if (settings.allowAngerSelfClose && EmotionEngine.looksAngryOrDisrespectful(lowerText)) {
                    EmotionEngine.setEmotion(Emotion.ANGRY)
                    scope.launch {
                        delay(1_200L)
                        stop("anger self-close")
                        SelfCloseSignal.trigger("Closed due to anger")
                    }
                }
            }
            is LiveEvent.AssistantText -> if (!droppingReply) {
                lastActivity = SystemClock.elapsedRealtime()
                EmotionEngine.reactToText(event.text, fromUser = false)
                _state.update { it.copy(lines = transcript.add(fromUser = false, event.text)) }
            }
            LiveEvent.Interrupted -> {
                Diag.i("reply: interrupted by the user's voice")
                droppingReply = false
                replyStarted = false
                speaker.flush()
                transcript.endTurn()
            }
            LiveEvent.TurnComplete -> {
                speaker.endReply()
                logTurnEnd()
                droppingReply = false
                transcript.endTurn()
                scope.launch {
                    while (speaker.isAudible(tailMs = 0)) delay(100)
                    if (wanted && _state.value.phase == Phase.Speaking) {
                        _state.update { it.copy(phase = Phase.Listening) }
                        EmotionEngine.onStateChange(Phase.Listening, LocalPhase.Idle, hasError = false)
                    }
                    if (wanted) tools.openPending().also { tools.afterTurn() }
                }
            }
            is LiveEvent.ToolCall -> {
                lastActivity = SystemClock.elapsedRealtime()
                tools.handle(event.calls)
            }
            is LiveEvent.ToolCancelled -> tools.cancel(event.ids)
            is LiveEvent.ResumeHandle -> resumeHandle = event.handle
            LiveEvent.GoAway -> if (wanted) {
                Diag.i("socket: server asked to reconnect")
                client.close()
                connect()
            }
        }
    }

    override fun onClosed(problem: String?) {
        mic.stop()
        if (!wanted) return
        val msg = problem.orEmpty()
        val quotaOrAuth = AiProviderClient.isQuotaOrExpiryMessage(msg) || "1008" in msg
        if (quotaOrAuth) {
            val nextSlot = vault.advanceGeminiSlotAfterFailure(activeLiveSlot, isQuotaOrExpiry = true)
            _geminiSlots.value = vault.geminiSlotInfos()
            if (nextSlot != null) {
                Diag.w("socket: slot ${activeLiveSlot + 1} exhausted/expired, auto-switched to slot ${nextSlot + 1}")
                ActivityLog.add(ActivityLog.Entry("Gemini Live Auto-Switch", "Slot ${activeLiveSlot + 1} -> Slot ${nextSlot + 1}", local = true))
                geminiKeyIndex = 0
                scope.launch {
                    delay(450L)
                    if (wanted) connect()
                }
                return
            }
        }
        val maxAttempts = if (settings.continuousListening) MAX_CONTINUOUS_RETRIES else MAX_RETRIES
        if (retries < maxAttempts) {
            retries++
            geminiKeyIndex++
            Diag.w("socket: lost, retry $retries of $maxAttempts")
            scope.launch {
                delay((1_000L * retries).coerceAtMost(6_000L))
                if (wanted) connect()
            }
        } else {
            Diag.w("socket: giving up after $maxAttempts retries")
            stop("connection lost")
            _state.update { it.copy(problem = problem ?: "Lost the connection to Gemini.") }
            EmotionEngine.onStateChange(Phase.Off, LocalPhase.Idle, hasError = true)
        }
    }

    private fun onMicChunk(raw: ByteArray) {
        val pcm = talkOver.clean(raw)
        val level = pcmLevel(pcm)
        if (settings.conversationalInterrupt &&
            _state.value.phase == Phase.Speaking &&
            level >= VOICE_LEVEL &&
            (!settings.halfDuplex || headphonesConnected(app))
        ) {
            interrupt("user voice")
        }
        val echoRisk = settings.halfDuplex && !headphonesConnected(app)
        if (echoRisk && speaker.isAudible()) {
            mutedChunks++
            return
        }
        _level.value = loudness(level)
        if (level > loudest) loudest = level
        if (!replyStarted && level >= VOICE_LEVEL) voiceAt = SystemClock.elapsedRealtime()
        client.sendAudio(pcm)
    }

    private fun logTurnEnd() {
        Diag.i(
            "turn: done, mic muted ${mutedChunks * 100} ms for echo (peak ${talkOver.rawPeak}, after canceller " +
                "${talkOver.cleanPeak}, talk-over from ${talkOver.readyAfterMs} ms), speaker gaps ${speaker.takeGaps()}, " +
                "loudest mic level $loudest",
        )
        resetTurnLog()
    }

    private fun resetTurnLog() {
        speaker.takeGaps()
        mutedChunks = 0
        loudest = 0
        talkOver.reset()
        heardUser = false
        voiceAt = 0
        replyStarted = false
    }

    companion object {
        private const val MAX_RETRIES = 3
        private const val MAX_CONTINUOUS_RETRIES = 12
        private const val IDLE_MS = 3 * 60_000L
        private const val LOUD_LEVEL = 3_000f
        private const val WATCH_MS = 3_000L

        private val FEMALE_GEMINI_VOICES = setOf("Aoede", "Kore", "Leda", "Zephyr")
        private val MALE_GEMINI_VOICES = setOf("Puck", "Charon", "Fenrir", "Orus")

        @Volatile private var instance: VoiceSession? = null

        fun get(context: Context): VoiceSession = instance ?: synchronized(this) {
            instance ?: VoiceSession(context.applicationContext as Application).also { instance = it }
        }
    }
}
