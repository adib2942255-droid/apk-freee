package app.shilex.android.data

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import app.shilex.android.ai.AiProvider
import java.security.KeyStore
import java.util.Base64
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

enum class GeminiSlotState(val label: String) {
    EMPTY("Empty"),
    ACTIVE("Active ✓"),
    STANDBY("Standby Ready"),
    EXHAUSTED("Quota/Expired · Auto-Switched"),
    INVALID("Invalid Key"),
}

data class GeminiSlotInfo(
    val index: Int,
    val hasKey: Boolean,
    val maskedKey: String,
    val state: GeminiSlotState,
)

/**
 * Secrets encrypted with an AES key that lives in the Android Keystore and never
 * leaves this phone. Only the ciphertext is stored in app-private preferences.
 * Supports 5 dedicated Gemini API Key slots with automatic quota/expiry failover,
 * plus OpenAI, Anthropic Claude, and Custom OpenAI-compatible AI keys.
 */
class KeyVault(context: Context) {
    private val prefs = context.getSharedPreferences("vault", Context.MODE_PRIVATE)

    fun read(name: String): String? {
        val stored = prefs.getString(name, null) ?: return null
        return runCatching { decrypt(stored) }.getOrNull()
    }

    fun write(name: String, value: String) {
        prefs.edit().putString(name, encrypt(value)).apply()
    }

    fun remove(name: String) {
        prefs.edit().remove(name).apply()
    }

    // --- 5-Slot Gemini API Key Vault with Auto-Failover ---

    var activeGeminiSlot: Int
        get() = prefs.getInt(ACTIVE_GEMINI_SLOT, 0).coerceIn(0, GEMINI_SLOT_COUNT - 1)
        set(value) {
            val idx = value.coerceIn(0, GEMINI_SLOT_COUNT - 1)
            prefs.edit().putInt(ACTIVE_GEMINI_SLOT, idx).apply()
            syncLegacyGeminiKey()
        }

    fun readGeminiSlot(slot: Int): String? {
        if (slot !in 0 until GEMINI_SLOT_COUNT) return null
        val direct = read(geminiSlotPref(slot))?.trim()?.takeIf { it.isNotEmpty() }
        if (direct != null) return direct
        // Transparent migration from single-key storage to Slot 1 (index 0)
        if (slot == 0 && !prefs.contains(geminiSlotPref(0))) {
            val legacy = read(GEMINI_KEY)?.trim()?.takeIf { it.isNotEmpty() }
            if (legacy != null) {
                write(geminiSlotPref(0), legacy)
                return legacy
            }
        }
        return null
    }

    fun writeGeminiSlot(slot: Int, key: String) {
        if (slot !in 0 until GEMINI_SLOT_COUNT) return
        val clean = key.trim()
        if (clean.isEmpty()) return
        write(geminiSlotPref(slot), clean)
        setSlotHealth(slot, HEALTH_OK)
        val currentActiveKey = readGeminiSlot(activeGeminiSlot)
        if (currentActiveKey.isNullOrEmpty() || getSlotHealth(activeGeminiSlot) != HEALTH_OK) {
            activeGeminiSlot = slot
        } else {
            syncLegacyGeminiKey()
        }
    }

    fun removeGeminiSlot(slot: Int) {
        if (slot !in 0 until GEMINI_SLOT_COUNT) return
        remove(geminiSlotPref(slot))
        clearSlotHealth(slot)
        if (slot == 0) remove(GEMINI_KEY)
        if (activeGeminiSlot == slot) {
            val next = (0 until GEMINI_SLOT_COUNT).firstOrNull { !readGeminiSlot(it).isNullOrEmpty() } ?: 0
            activeGeminiSlot = next
        } else {
            syncLegacyGeminiKey()
        }
    }

    fun markGeminiSlotWorking(slot: Int) {
        if (slot !in 0 until GEMINI_SLOT_COUNT) return
        setSlotHealth(slot, HEALTH_OK)
        activeGeminiSlot = slot
    }

    fun markGeminiKeyWorking(key: String) {
        val idx = findGeminiSlotForKey(key)
        if (idx >= 0) markGeminiSlotWorking(idx)
    }

    /**
     * Marks [slot] as exhausted or invalid and automatically advances [activeGeminiSlot]
     * to the next working slot. Returns the new active slot index, or null if none remain.
     */
    fun advanceGeminiSlotAfterFailure(slot: Int, isQuotaOrExpiry: Boolean): Int? {
        if (slot in 0 until GEMINI_SLOT_COUNT) {
            setSlotHealth(slot, if (isQuotaOrExpiry) HEALTH_EXHAUSTED else HEALTH_INVALID)
        }
        for (offset in 1..GEMINI_SLOT_COUNT) {
            val candidate = (slot.coerceAtLeast(0) + offset) % GEMINI_SLOT_COUNT
            val key = readGeminiSlot(candidate)
            val health = getSlotHealth(candidate)
            if (!key.isNullOrEmpty() && health == HEALTH_OK) {
                activeGeminiSlot = candidate
                return candidate
            }
        }
        return null
    }

    fun findGeminiSlotForKey(key: String): Int {
        val clean = key.trim()
        if (clean.isEmpty()) return -1
        for (i in 0 until GEMINI_SLOT_COUNT) {
            if (readGeminiSlot(i) == clean) return i
        }
        return -1
    }

    fun geminiSlotInfos(): List<GeminiSlotInfo> {
        val active = activeGeminiSlot
        val now = System.currentTimeMillis()
        return (0 until GEMINI_SLOT_COUNT).map { idx ->
            val key = readGeminiSlot(idx).orEmpty()
            val hasKey = key.isNotEmpty()
            val health = getSlotHealth(idx)
            val cooldownExpired = health == HEALTH_EXHAUSTED && now >= getSlotCooldownUntil(idx)
            if (cooldownExpired) setSlotHealth(idx, HEALTH_OK)
            val effectiveHealth = if (cooldownExpired) HEALTH_OK else health
            val state = when {
                !hasKey -> GeminiSlotState.EMPTY
                effectiveHealth == HEALTH_EXHAUSTED -> GeminiSlotState.EXHAUSTED
                effectiveHealth == HEALTH_INVALID -> GeminiSlotState.INVALID
                idx == active -> GeminiSlotState.ACTIVE
                else -> GeminiSlotState.STANDBY
            }
            GeminiSlotInfo(
                index = idx,
                hasKey = hasKey,
                maskedKey = if (hasKey) maskKey(key) else "",
                state = state,
            )
        }
    }

    /** Ordered list of `(slotIndex, apiKey)` prioritizing active & healthy slots first. */
    fun orderedGeminiSlotKeys(): List<Pair<Int, String>> {
        val active = activeGeminiSlot
        val rotated = (0 until GEMINI_SLOT_COUNT).map { (active + it) % GEMINI_SLOT_COUNT }
        val configured = rotated.mapNotNull { idx ->
            readGeminiSlot(idx)?.let { idx to it }
        }
        val healthy = configured.filter { getSlotHealth(it.first) == HEALTH_OK }
        val exhausted = configured.filter { getSlotHealth(it.first) == HEALTH_EXHAUSTED }
        val invalid = configured.filter { getSlotHealth(it.first) == HEALTH_INVALID }
        return (healthy + exhausted + invalid).distinctBy { it.second }
    }

    private fun syncLegacyGeminiKey() {
        val activeKey = readGeminiSlot(activeGeminiSlot)
            ?: (0 until GEMINI_SLOT_COUNT).firstNotNullOfOrNull { readGeminiSlot(it) }
        if (activeKey.isNullOrEmpty()) {
            remove(GEMINI_KEY)
        } else {
            write(GEMINI_KEY, activeKey)
        }
    }

    private fun getSlotHealth(slot: Int): Int = prefs.getInt(slotHealthPref(slot), HEALTH_OK)
    private fun getSlotCooldownUntil(slot: Int): Long = prefs.getLong(slotCooldownPref(slot), 0L)
    private fun setSlotHealth(slot: Int, status: Int) {
        val editor = prefs.edit().putInt(slotHealthPref(slot), status)
        if (status == HEALTH_EXHAUSTED) {
            editor.putLong(slotCooldownPref(slot), System.currentTimeMillis() + QUOTA_COOLDOWN_MS)
        } else {
            editor.remove(slotCooldownPref(slot))
        }
        editor.apply()
    }
    private fun clearSlotHealth(slot: Int) = prefs.edit().remove(slotHealthPref(slot)).remove(slotCooldownPref(slot)).apply()

    // --- Provider-Generic Accessors ---

    fun readProviderKey(provider: AiProvider): String? = when (provider) {
        AiProvider.GEMINI -> orderedGeminiSlotKeys().firstOrNull()?.second
        else -> read(keyName(provider))
    }

    fun writeProviderKey(provider: AiProvider, key: String) {
        if (provider == AiProvider.GEMINI) {
            // Put into current active slot if empty, otherwise replace active slot
            writeGeminiSlot(activeGeminiSlot, key)
        } else {
            write(keyName(provider), key)
        }
    }

    fun removeProviderKey(provider: AiProvider) {
        if (provider == AiProvider.GEMINI) {
            for (i in 0 until GEMINI_SLOT_COUNT) {
                remove(geminiSlotPref(i))
                clearSlotHealth(i)
            }
            remove(ACTIVE_GEMINI_SLOT)
            remove(GEMINI_KEY)
            remove(extraKeyName(provider))
        } else {
            remove(keyName(provider))
            remove(extraKeyName(provider))
        }
    }

    /** Extra/backup API keys (newline-separated, AES-GCM encrypted in Android Keystore). */
    fun extraProviderKeys(provider: AiProvider): List<String> = when (provider) {
        AiProvider.GEMINI -> orderedGeminiSlotKeys().drop(1).map { it.second }
        else -> read(extraKeyName(provider))
            ?.split('\n')
            ?.map { it.trim() }
            ?.filter { it.isNotEmpty() }
            .orEmpty()
    }

    fun addExtraProviderKey(provider: AiProvider, key: String) {
        val clean = key.trim()
        if (clean.isEmpty()) return
        if (provider == AiProvider.GEMINI) {
            val emptySlot = (0 until GEMINI_SLOT_COUNT).firstOrNull { readGeminiSlot(it).isNullOrEmpty() }
                ?: ((activeGeminiSlot + 1) % GEMINI_SLOT_COUNT)
            writeGeminiSlot(emptySlot, clean)
            return
        }
        val current = extraProviderKeys(provider).filterNot { it == clean }
        write(extraKeyName(provider), (current + clean).joinToString("\n"))
    }

    fun removeExtraProviderKey(provider: AiProvider, index: Int) {
        if (provider == AiProvider.GEMINI) {
            val extras = orderedGeminiSlotKeys().drop(1)
            extras.getOrNull(index)?.let { removeGeminiSlot(it.first) }
            return
        }
        val list = extraProviderKeys(provider).toMutableList()
        if (index in list.indices) {
            list.removeAt(index)
            if (list.isEmpty()) remove(extraKeyName(provider)) else write(extraKeyName(provider), list.joinToString("\n"))
        }
    }

    /** Primary key + any extra backup keys for failover / quota rotation. */
    fun allKeysForProvider(provider: AiProvider): List<String> = when (provider) {
        AiProvider.GEMINI -> orderedGeminiSlotKeys().map { it.second }
        else -> (listOfNotNull(readProviderKey(provider)?.trim()?.takeIf { it.isNotEmpty() }) + extraProviderKeys(provider)).distinct()
    }

    fun hasProviderKey(provider: AiProvider): Boolean = allKeysForProvider(provider).isNotEmpty()

    fun hasAnyKey(): Boolean = AiProvider.entries.any { hasProviderKey(it) }

    private fun maskKey(key: String): String =
        if (key.length > 8) "${key.take(4)}••••${key.takeLast(4)}" else "••••"

    private fun encrypt(plain: String): String {
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, secretKey())
        val sealed = cipher.iv + cipher.doFinal(plain.toByteArray(Charsets.UTF_8))
        return Base64.getEncoder().encodeToString(sealed)
    }

    private fun decrypt(stored: String): String {
        val sealed = Base64.getDecoder().decode(stored)
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(
            Cipher.DECRYPT_MODE,
            secretKey(),
            GCMParameterSpec(TAG_BITS, sealed, 0, IV_BYTES),
        )
        val plain = cipher.doFinal(sealed, IV_BYTES, sealed.size - IV_BYTES)
        return String(plain, Charsets.UTF_8)
    }

    private fun secretKey(): SecretKey {
        val store = KeyStore.getInstance(KEYSTORE).apply { load(null) }
        (store.getEntry(ALIAS, null) as? KeyStore.SecretKeyEntry)?.let { return it.secretKey }
        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, KEYSTORE)
        generator.init(
            KeyGenParameterSpec.Builder(
                ALIAS,
                KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT,
            )
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                .build(),
        )
        return generator.generateKey()
    }

    companion object {
        const val GEMINI_SLOT_COUNT = 5
        const val GEMINI_KEY = "gemini_api_key"
        const val OPENAI_KEY = "openai_api_key"
        const val CLAUDE_KEY = "claude_api_key"
        const val CUSTOM_KEY = "custom_api_key"
        private const val ACTIVE_GEMINI_SLOT = "active_gemini_slot"

        private const val HEALTH_OK = 0
        private const val HEALTH_EXHAUSTED = 1
        private const val HEALTH_INVALID = 2

        private const val QUOTA_COOLDOWN_MS = 15 * 60_000L

        private fun geminiSlotPref(slot: Int) = "gemini_slot_$slot"
        private fun slotHealthPref(slot: Int) = "gemini_slot_health_$slot"
        private fun slotCooldownPref(slot: Int) = "gemini_slot_cooldown_$slot"

        fun keyName(provider: AiProvider): String = when (provider) {
            AiProvider.GEMINI -> GEMINI_KEY
            AiProvider.OPENAI -> OPENAI_KEY
            AiProvider.CLAUDE -> CLAUDE_KEY
            AiProvider.CUSTOM -> CUSTOM_KEY
        }

        fun extraKeyName(provider: AiProvider): String = "${keyName(provider)}_extras"

        private const val KEYSTORE = "AndroidKeyStore"
        private const val ALIAS = "shilex_vault"
        private const val TRANSFORMATION = "AES/GCM/NoPadding"
        private const val IV_BYTES = 12
        private const val TAG_BITS = 128
    }
}
