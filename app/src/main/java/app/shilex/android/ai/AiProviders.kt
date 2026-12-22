package app.shilex.android.ai

import app.shilex.android.Diag
import app.shilex.android.assistant.Line
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException

enum class AiProvider(
    val id: String,
    val displayName: String,
    val defaultModel: String,
    val models: List<String>,
    val supportsLiveVoice: Boolean,
    val keyLabel: String,
    val consoleUrl: String,
) {
    GEMINI(
        id = "gemini",
        displayName = "Google Gemini (Best for Voice)",
        defaultModel = "gemini-2.5-flash",
        models = listOf("gemini-2.5-flash", "gemini-2.5-pro", "gemini-3.1-flash-live-preview"),
        supportsLiveVoice = true,
        keyLabel = "Gemini API Key",
        consoleUrl = "https://aistudio.google.com/apikey",
    ),
    OPENAI(
        id = "openai",
        displayName = "OpenAI",
        defaultModel = "gpt-4o-mini",
        models = listOf("gpt-4o-mini", "gpt-4o", "o3-mini"),
        supportsLiveVoice = false,
        keyLabel = "OpenAI API Key",
        consoleUrl = "https://platform.openai.com/api-keys",
    ),
    CLAUDE(
        id = "claude",
        displayName = "Anthropic Claude",
        defaultModel = "claude-3-5-haiku-20241022",
        models = listOf("claude-3-5-haiku-20241022", "claude-sonnet-4-20250514"),
        supportsLiveVoice = false,
        keyLabel = "Anthropic API Key",
        consoleUrl = "https://console.anthropic.com/settings/keys",
    ),
    CUSTOM(
        id = "custom",
        displayName = "Custom AI (OpenAI API)",
        defaultModel = "gpt-4o-mini",
        models = listOf("gpt-4o-mini", "llama-3.3-70b-versatile", "deepseek-chat", "qwen-2.5-72b-instruct"),
        supportsLiveVoice = false,
        keyLabel = "Custom API Key",
        consoleUrl = "https://openrouter.ai/keys",
    ),
    ;

    companion object {
        fun fromId(id: String?): AiProvider =
            entries.firstOrNull { it.id.equals(id, ignoreCase = true) } ?: GEMINI
    }
}

data class AiUsageStatus(
    val provider: AiProvider = AiProvider.GEMINI,
    val model: String = AiProvider.GEMINI.defaultModel,
    val statusText: String = "Ready",
    val lastLatencyMs: Long? = null,
    val totalRequests: Int = 0,
    val lastError: String? = null,
)

data class ConnectionTestResult(
    val ok: Boolean,
    val message: String,
    val latencyMs: Long,
)

enum class TaskRouteCategory(val id: String, val label: String) {
    AUTO("auto", "Auto — Best Available"),
    CODING("coding", "Coding"),
    REASONING("reasoning", "Complex Reasoning"),
    GENERAL_CHAT("chat", "General Chat"),
    RESEARCH("research", "Research"),
    MULTIMODAL("vision", "Image / Vision"),
}

data class DiscoveredModel(
    val id: String,
    val name: String,
    val contextLength: Int? = null,
    val isFreeVerified: Boolean = false,
    val supportsCoding: Boolean = false,
    val supportsReasoning: Boolean = false,
    val supportsVision: Boolean = false,
)

/**
 * Multi-provider REST client for Google Gemini, OpenAI, Anthropic Claude, and Custom OpenAI-compatible APIs.
 * Supports primary + extra/backup API key failover and live connection testing.
 */
class AiProviderClient(private val http: OkHttpClient) {

    suspend fun testConnection(
        provider: AiProvider,
        apiKey: String,
        model: String,
        customBaseUrl: String = DEFAULT_CUSTOM_BASE_URL,
    ): ConnectionTestResult = withContext(Dispatchers.IO) {
        val cleanKey = apiKey.trim()
        if (cleanKey.isEmpty()) {
            return@withContext ConnectionTestResult(false, "Please enter an API key first.", 0L)
        }
        val started = System.currentTimeMillis()
        try {
            val result = when (provider) {
                AiProvider.GEMINI -> testGemini(cleanKey)
                AiProvider.OPENAI -> testOpenAi(cleanKey)
                AiProvider.CLAUDE -> testClaude(cleanKey, model.ifBlank { provider.defaultModel })
                AiProvider.CUSTOM -> testCustom(cleanKey, customBaseUrl, model.ifBlank { provider.defaultModel })
            }
            val elapsed = System.currentTimeMillis() - started
            _usage.update {
                it.copy(
                    provider = provider,
                    model = model.ifBlank { provider.defaultModel },
                    statusText = if (result.ok) "Connected (${elapsed}ms)" else "Test failed",
                    lastLatencyMs = elapsed,
                    lastError = if (result.ok) null else result.message,
                )
            }
            result.copy(latencyMs = elapsed)
        } catch (e: IOException) {
            val elapsed = System.currentTimeMillis() - started
            val msg = "Network error: ${e.localizedMessage ?: "No internet connection"}"
            _usage.update { it.copy(statusText = "Offline", lastLatencyMs = elapsed, lastError = msg) }
            ConnectionTestResult(false, msg, elapsed)
        } catch (e: Exception) {
            val elapsed = System.currentTimeMillis() - started
            val msg = e.localizedMessage ?: "Invalid key format or request error"
            _usage.update { it.copy(statusText = "Error", lastLatencyMs = elapsed, lastError = msg) }
            ConnectionTestResult(false, msg, elapsed)
        }
    }

    private fun testGemini(key: String): ConnectionTestResult {
        val req = Request.Builder()
            .url("https://generativelanguage.googleapis.com/v1beta/models?pageSize=25")
            .header("x-goog-api-key", key)
            .build()
        http.newCall(req).execute().use { res ->
            val body = res.body?.string().orEmpty()
            if (!res.isSuccessful) return ConnectionTestResult(false, parseHttpError("Gemini", res.code, body), 0L)
            val count = runCatching { JSONObject(body).optJSONArray("models")?.length() ?: 0 }.getOrDefault(0)
            return ConnectionTestResult(true, "Connected to Google Gemini ($count models accessible).", 0L)
        }
    }

    /**
     * Real Gemini Live WebSocket setup check: opens `BidiGenerateContent`, sends setup JSON with the
     * selected model, waits up to 9 seconds for `setupComplete` (text or binary JSON), then closes cleanly.
     */
    suspend fun testGeminiLiveConnection(apiKey: String, model: String): ConnectionTestResult = withContext(Dispatchers.IO) {
        val cleanKey = apiKey.trim()
        if (cleanKey.isEmpty()) {
            return@withContext ConnectionTestResult(false, "Please enter a Gemini API key first.", 0L)
        }
        val liveModel = if ("live" in model) model else "gemini-3.1-flash-live-preview"
        val started = System.currentTimeMillis()
        val deferred = kotlinx.coroutines.CompletableDeferred<ConnectionTestResult>()
        val wsUrl = "wss://generativelanguage.googleapis.com/ws/" +
            "google.ai.generativelanguage.v1beta.GenerativeService.BidiGenerateContent"
        val request = Request.Builder()
            .url(wsUrl)
            .header("x-goog-api-key", cleanKey)
            .build()
        val ws = http.newWebSocket(request, object : okhttp3.WebSocketListener() {
            override fun onOpen(webSocket: okhttp3.WebSocket, response: okhttp3.Response) {
                val setupJson = app.shilex.android.live.LiveProtocol.setupMessage(
                    app.shilex.android.live.LiveProtocol.Setup(
                        model = liveModel,
                        systemInstruction = "Connection diagnostic check.",
                        voice = "Kore",
                        languages = listOf("en", "bn"),
                        resumeHandle = null,
                    ),
                )
                webSocket.send(setupJson)
            }

            override fun onMessage(webSocket: okhttp3.WebSocket, text: String) {
                val events = app.shilex.android.live.LiveProtocol.parse(text)
                if (app.shilex.android.live.LiveEvent.SetupComplete in events && !deferred.isCompleted) {
                    val ms = System.currentTimeMillis() - started
                    deferred.complete(ConnectionTestResult(true, "Gemini Live WebSocket ready ($liveModel) in ${ms}ms.", ms))
                    webSocket.close(1000, "test complete")
                }
            }

            override fun onMessage(webSocket: okhttp3.WebSocket, bytes: okio.ByteString) {
                onMessage(webSocket, bytes.utf8())
            }

            override fun onClosed(webSocket: okhttp3.WebSocket, code: Int, reason: String) {
                if (!deferred.isCompleted) {
                    val ms = System.currentTimeMillis() - started
                    deferred.complete(ConnectionTestResult(false, app.shilex.android.live.LiveProtocol.describeClose(code, reason), ms))
                }
            }

            override fun onFailure(webSocket: okhttp3.WebSocket, t: Throwable, response: okhttp3.Response?) {
                if (!deferred.isCompleted) {
                    val ms = System.currentTimeMillis() - started
                    val msg = response?.message?.takeIf { it.isNotBlank() } ?: (t.localizedMessage ?: "Live WebSocket handshake failed")
                    deferred.complete(ConnectionTestResult(false, msg, ms))
                }
            }
        })

        val res = kotlinx.coroutines.withTimeoutOrNull(9_000L) {
            deferred.await()
        } ?: run {
            ws.close(1000, "timeout")
            val ms = System.currentTimeMillis() - started
            ConnectionTestResult(false, "Gemini Live setup timed out after 9 seconds.", ms)
        }
        _usage.update {
            it.copy(
                provider = AiProvider.GEMINI,
                model = liveModel,
                statusText = if (res.ok) "Live OK (${res.latencyMs}ms)" else "Live Failed",
                lastLatencyMs = res.latencyMs,
                lastError = if (res.ok) null else res.message,
            )
        }
        res
    }

    private fun testOpenAi(key: String): ConnectionTestResult {
        val req = Request.Builder()
            .url("https://api.openai.com/v1/models")
            .header("Authorization", "Bearer $key")
            .build()
        http.newCall(req).execute().use { res ->
            val body = res.body?.string().orEmpty()
            if (!res.isSuccessful) return ConnectionTestResult(false, parseHttpError("OpenAI", res.code, body), 0L)
            val count = runCatching { JSONObject(body).optJSONArray("data")?.length() ?: 0 }.getOrDefault(0)
            return ConnectionTestResult(true, "Connected to OpenAI ($count models accessible).", 0L)
        }
    }

    private fun testClaude(key: String, model: String): ConnectionTestResult {
        val payload = JSONObject()
            .put("model", model)
            .put("max_tokens", 12)
            .put("messages", JSONArray().put(JSONObject().put("role", "user").put("content", "Reply OK")))
            .toString()
        val req = Request.Builder()
            .url("https://api.anthropic.com/v1/messages")
            .header("x-api-key", key)
            .header("anthropic-version", "2023-06-01")
            .post(payload.toRequestBody(JSON_MEDIA))
            .build()
        http.newCall(req).execute().use { res ->
            val body = res.body?.string().orEmpty()
            if (!res.isSuccessful) return ConnectionTestResult(false, parseHttpError("Anthropic Claude", res.code, body), 0L)
            return ConnectionTestResult(true, "Connected to Anthropic Claude ($model).", 0L)
        }
    }

    private fun testCustom(key: String, baseUrl: String, model: String): ConnectionTestResult {
        val endpoint = normalizeChatCompletionsUrl(baseUrl)
        val payload = JSONObject()
            .put("model", model)
            .put("max_tokens", 12)
            .put("messages", JSONArray().put(JSONObject().put("role", "user").put("content", "Reply OK")))
            .toString()
        val req = Request.Builder()
            .url(endpoint)
            .header("Authorization", "Bearer $key")
            .post(payload.toRequestBody(JSON_MEDIA))
            .build()
        http.newCall(req).execute().use { res ->
            val body = res.body?.string().orEmpty()
            if (!res.isSuccessful) return ConnectionTestResult(false, parseHttpError("Custom AI", res.code, body), 0L)
            return ConnectionTestResult(true, "Connected to Custom AI ($model).", 0L)
        }
    }

    suspend fun fetchCustomModels(
        baseUrl: String,
        apiKey: String = "",
    ): Result<List<DiscoveredModel>> = withContext(Dispatchers.IO) {
        val trimmed = baseUrl.trim().trimEnd('/').ifBlank { DEFAULT_CUSTOM_BASE_URL }
        val modelsUrl = when {
            trimmed.endsWith("/models", ignoreCase = true) -> trimmed
            trimmed.endsWith("/chat/completions", ignoreCase = true) -> trimmed.removeSuffix("/chat/completions") + "/models"
            else -> "$trimmed/models"
        }
        val reqBuilder = Request.Builder().url(modelsUrl).get()
        if (apiKey.isNotBlank()) reqBuilder.header("Authorization", "Bearer ${apiKey.trim()}")
        try {
            http.newCall(reqBuilder.build()).execute().use { res ->
                val body = res.body?.string().orEmpty()
                if (!res.isSuccessful) return@withContext Result.failure(IOException(parseHttpError("Custom API", res.code, body)))
                Result.success(parseModelsCatalog(body))
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun sendMessage(
        provider: AiProvider,
        apiKeys: List<String>,
        model: String,
        systemPrompt: String,
        history: List<Line>,
        userMessage: String,
        customBaseUrl: String = DEFAULT_CUSTOM_BASE_URL,
        onKeyFailed: ((failedKey: String, isQuotaOrExpiry: Boolean) -> Unit)? = null,
        onKeySucceeded: ((workingKey: String) -> Unit)? = null,
    ): Result<String> = withContext(Dispatchers.IO) {
        val cleanKeys = apiKeys.map { it.trim() }.filter { it.isNotEmpty() }.distinct()
        if (cleanKeys.isEmpty()) return@withContext Result.failure(IllegalStateException("No API key configured."))
        val chosenModel = model.ifBlank { provider.defaultModel }
        val started = System.currentTimeMillis()
        _usage.update { it.copy(provider = provider, model = chosenModel, statusText = "Thinking…", lastError = null) }
        var lastError: Exception? = null
        for (key in cleanKeys) {
            try {
                val reply = when (provider) {
                    AiProvider.GEMINI -> callGemini(key, chosenModel, systemPrompt, history, userMessage)
                    AiProvider.OPENAI -> callOpenAi(key, chosenModel, systemPrompt, history, userMessage, "https://api.openai.com/v1/chat/completions", "OpenAI")
                    AiProvider.CLAUDE -> callClaude(key, chosenModel, systemPrompt, history, userMessage)
                    AiProvider.CUSTOM -> callOpenAi(key, chosenModel, systemPrompt, history, userMessage, normalizeChatCompletionsUrl(customBaseUrl), "Custom AI")
                }
                onKeySucceeded?.invoke(key)
                val elapsed = System.currentTimeMillis() - started
                _usage.update {
                    it.copy(
                        provider = provider,
                        model = chosenModel,
                        statusText = "OK (${elapsed}ms)",
                        lastLatencyMs = elapsed,
                        totalRequests = it.totalRequests + 1,
                        lastError = null,
                    )
                }
                return@withContext Result.success(reply)
            } catch (e: Exception) {
                lastError = e
                val msg = e.message.orEmpty()
                val quotaOrExpiry = isQuotaOrExpiryMessage(msg)
                onKeyFailed?.invoke(key, quotaOrExpiry)
                Diag.w("ai: ${provider.displayName} key attempt failed ($msg)")
            }
        }
        val elapsed = System.currentTimeMillis() - started
        val msg = lastError?.localizedMessage ?: "AI request failed"
        _usage.update {
            it.copy(
                provider = provider,
                model = chosenModel,
                statusText = "Error",
                lastLatencyMs = elapsed,
                lastError = msg,
            )
        }
        Result.failure(lastError ?: IllegalStateException(msg))
    }

    suspend fun sendMessage(
        provider: AiProvider,
        apiKey: String,
        model: String,
        systemPrompt: String,
        history: List<Line>,
        userMessage: String,
    ): Result<String> = sendMessage(provider, listOf(apiKey), model, systemPrompt, history, userMessage)

    private fun callGemini(
        key: String,
        model: String,
        systemPrompt: String,
        history: List<Line>,
        userMessage: String,
    ): String {
        // Fallback from live-preview model to REST-compatible gemini-2.5-flash if user selected live preview.
        val restModel = if ("live" in model) "gemini-2.5-flash" else model
        val contents = JSONArray()
        history.takeLast(12).forEach { line ->
            contents.put(
                JSONObject()
                    .put("role", if (line.fromUser) "user" else "model")
                    .put("parts", JSONArray().put(JSONObject().put("text", line.text))),
            )
        }
        contents.put(
            JSONObject()
                .put("role", "user")
                .put("parts", JSONArray().put(JSONObject().put("text", userMessage))),
        )
        val payload = JSONObject()
            .put("systemInstruction", JSONObject().put("parts", JSONArray().put(JSONObject().put("text", systemPrompt))))
            .put("contents", contents)
            .toString()

        val req = Request.Builder()
            .url("https://generativelanguage.googleapis.com/v1beta/models/$restModel:generateContent")
            .header("x-goog-api-key", key)
            .post(payload.toRequestBody(JSON_MEDIA))
            .build()

        http.newCall(req).execute().use { res ->
            val body = res.body?.string().orEmpty()
            if (!res.isSuccessful) error(parseHttpError("Gemini", res.code, body))
            val json = JSONObject(body)
            val text = json.optJSONArray("candidates")
                ?.optJSONObject(0)
                ?.optJSONObject("content")
                ?.optJSONArray("parts")
                ?.optJSONObject(0)
                ?.optString("text")
                ?.trim()
                .orEmpty()
            if (text.isEmpty()) error("Gemini returned an empty response.")
            return text
        }
    }

    private fun callOpenAi(
        key: String,
        model: String,
        systemPrompt: String,
        history: List<Line>,
        userMessage: String,
        endpoint: String,
        providerLabel: String,
    ): String {
        val messages = JSONArray()
        messages.put(JSONObject().put("role", "system").put("content", systemPrompt))
        history.takeLast(12).forEach { line ->
            messages.put(
                JSONObject()
                    .put("role", if (line.fromUser) "user" else "assistant")
                    .put("content", line.text),
            )
        }
        messages.put(JSONObject().put("role", "user").put("content", userMessage))
        val payload = JSONObject()
            .put("model", model)
            .put("messages", messages)
            .toString()

        val req = Request.Builder()
            .url(endpoint)
            .header("Authorization", "Bearer $key")
            .post(payload.toRequestBody(JSON_MEDIA))
            .build()

        http.newCall(req).execute().use { res ->
            val body = res.body?.string().orEmpty()
            if (!res.isSuccessful) error(parseHttpError(providerLabel, res.code, body))
            val text = JSONObject(body)
                .optJSONArray("choices")
                ?.optJSONObject(0)
                ?.optJSONObject("message")
                ?.optString("content")
                ?.trim()
                .orEmpty()
            if (text.isEmpty()) error("$providerLabel returned an empty response.")
            return text
        }
    }

    private fun normalizeChatCompletionsUrl(baseUrl: String): String {
        val trimmed = baseUrl.trim().trimEnd('/').ifBlank { DEFAULT_CUSTOM_BASE_URL }
        return if (trimmed.endsWith("/chat/completions", ignoreCase = true)) {
            trimmed
        } else {
            "$trimmed/chat/completions"
        }
    }

    private fun callClaude(
        key: String,
        model: String,
        systemPrompt: String,
        history: List<Line>,
        userMessage: String,
    ): String {
        val messages = JSONArray()
        history.takeLast(12).forEach { line ->
            messages.put(
                JSONObject()
                    .put("role", if (line.fromUser) "user" else "assistant")
                    .put("content", line.text),
            )
        }
        messages.put(JSONObject().put("role", "user").put("content", userMessage))
        val payload = JSONObject()
            .put("model", model)
            .put("max_tokens", 1024)
            .put("system", systemPrompt)
            .put("messages", messages)
            .toString()

        val req = Request.Builder()
            .url("https://api.anthropic.com/v1/messages")
            .header("x-api-key", key)
            .header("anthropic-version", "2023-06-01")
            .post(payload.toRequestBody(JSON_MEDIA))
            .build()

        http.newCall(req).execute().use { res ->
            val body = res.body?.string().orEmpty()
            if (!res.isSuccessful) error(parseHttpError("Anthropic Claude", res.code, body))
            val text = JSONObject(body)
                .optJSONArray("content")
                ?.optJSONObject(0)
                ?.optString("text")
                ?.trim()
                .orEmpty()
            if (text.isEmpty()) error("Claude returned an empty response.")
            return text
        }
    }

    private fun parseHttpError(provider: String, code: Int, body: String): String {
        val apiMsg = runCatching {
            val j = JSONObject(body)
            j.optJSONObject("error")?.optString("message")
                ?: j.optString("message")
        }.getOrNull()?.takeIf { it.isNotBlank() }
        return when (code) {
            401, 403 -> "$provider rejected the API key ($code). Check your key in AI Provider Settings."
            429 -> "$provider rate limit or quota reached (429). Please wait or check billing."
            else -> apiMsg ?: "$provider returned HTTP $code."
        }
    }

    companion object {
        const val DEFAULT_CUSTOM_BASE_URL = "https://openrouter.ai/api/v1"
        private val JSON_MEDIA = "application/json; charset=utf-8".toMediaType()
        private val _usage = MutableStateFlow(AiUsageStatus())
        val usage: StateFlow<AiUsageStatus> = _usage.asStateFlow()

        fun isQuotaOrExpiryMessage(msg: String): Boolean {
            val m = msg.lowercase()
            return listOf(
                "429", "quota", "exceeded", "resource_exhausted", "rate limit",
                "expired", "401", "403", "api key not valid", "invalid api key", "billing",
            ).any { it in m }
        }

        /** Parses an OpenAI-compatible `/models` JSON catalog without fabricating free/paid labels. */
        fun parseModelsCatalog(jsonBody: String): List<DiscoveredModel> {
            val data = runCatching { JSONObject(jsonBody).optJSONArray("data") }.getOrNull() ?: return emptyList()
            val out = mutableListOf<DiscoveredModel>()
            for (i in 0 until data.length()) {
                val obj = data.optJSONObject(i) ?: continue
                val id = obj.optString("id").trim()
                if (id.isEmpty()) continue
                val lower = id.lowercase()
                val name = obj.optString("name").ifBlank { id }
                val ctx = obj.optInt("context_length", -1).takeIf { it > 0 }
                    ?: obj.optInt("context_window", -1).takeIf { it > 0 }
                val pricing = obj.optJSONObject("pricing")
                val freeFromPricing = pricing != null &&
                    (pricing.optString("prompt") == "0" || pricing.optDouble("prompt", 1.0) == 0.0) &&
                    (pricing.optString("completion") == "0" || pricing.optDouble("completion", 1.0) == 0.0)
                val isFreeVerified = freeFromPricing || lower.endsWith(":free")
                val supportsCoding = listOf("coder", "codex", "deepseek", "qwen", "claude", "gpt-4o", "sonnet", "gemini-2.5-pro").any { it in lower }
                val supportsReasoning = listOf("r1", "o1", "o3", "thinking", "reason", "pro", "sonnet", "opus").any { it in lower }
                val supportsVision = listOf("vision", "vl", "gpt-4o", "gemini", "claude-3", "claude-sonnet", "pixtral", "llava").any { it in lower }
                out += DiscoveredModel(
                    id = id,
                    name = name,
                    contextLength = ctx,
                    isFreeVerified = isFreeVerified,
                    supportsCoding = supportsCoding,
                    supportsReasoning = supportsReasoning,
                    supportsVision = supportsVision,
                )
            }
            return out.distinctBy { it.id }
        }

        /** Picks the strongest eligible model for [category] from a discovered catalog. */
        fun selectBestModelForTask(
            models: List<DiscoveredModel>,
            category: TaskRouteCategory,
            preferFree: Boolean = false,
        ): DiscoveredModel? {
            if (models.isEmpty()) return null
            val pool = if (preferFree) models.filter { it.isFreeVerified }.ifEmpty { models } else models
            return pool.maxByOrNull { m ->
                var score = 0
                if (m.isFreeVerified && preferFree) score += 20
                score += (m.contextLength ?: 0) / 32_000
                when (category) {
                    TaskRouteCategory.CODING -> if (m.supportsCoding) score += 50
                    TaskRouteCategory.REASONING -> if (m.supportsReasoning) score += 50
                    TaskRouteCategory.MULTIMODAL -> if (m.supportsVision) score += 50
                    TaskRouteCategory.RESEARCH -> {
                        if (m.supportsReasoning) score += 25
                        if ((m.contextLength ?: 0) >= 64_000) score += 25
                    }
                    TaskRouteCategory.GENERAL_CHAT -> {
                        if ("flash" in m.id.lowercase() || "mini" in m.id.lowercase()) score += 30
                    }
                    TaskRouteCategory.AUTO -> {
                        if (m.supportsCoding) score += 20
                        if (m.supportsReasoning) score += 20
                        if (m.supportsVision) score += 10
                    }
                }
                score
            }
        }
    }
}
