package com.example.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.domain.BeastApologyRecord
import com.example.domain.BeastSovereignEngine
import com.example.domain.EvolutionState
import com.example.domain.SubconsciousMemoryEntry
import com.example.domain.SubconsciousMemoryType
import com.example.domain.TradingLesson
import com.example.model.InternalChatMessage
import com.example.model.KineticPatternRecord
import com.example.model.MonitoredOpenTrade
import com.example.model.ProphecyEntry
import com.example.model.ProphecyStatus
import com.example.model.SignalDirection
import com.example.model.TimeLockState
import com.example.model.VaultEntry
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import org.json.JSONArray
import org.json.JSONObject
import java.security.MessageDigest

private val Context.sciFiPlatformDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "samer_scifi_state"
)

data class SciFiPersistedState(
    val prophecies: List<ProphecyEntry> = emptyList(),
    val monitoredTrades: List<MonitoredOpenTrade> = emptyList(),
    val vaultEntries: List<VaultEntry> = emptyList(),
    val kineticPatterns: List<KineticPatternRecord> = emptyList(),
    val chatMessages: List<InternalChatMessage> = emptyList(),
    val hasVaultPin: Boolean = false,
    val winCount: Int = 0,
    val lossCount: Int = 0,
    val timeLockState: TimeLockState = TimeLockState(),
    val autonomousModeEnabled: Boolean = false,
    val autonomousHaltedUntilMillis: Long = 0L,
    val autonomousDailyLossNotifiedDay: String = "",
    val tradingLessons: List<TradingLesson> = emptyList(),
    val subconsciousMemories: List<SubconsciousMemoryEntry> = emptyList(),
    val apologies: List<BeastApologyRecord> = emptyList(),
    val evolutionState: EvolutionState = EvolutionState()
)

class SciFiPlatformRepository(private val context: Context) {

    private object Keys {
        val PROPHECIES_JSON = stringPreferencesKey("prophecies_json")
        val MONITORED_TRADES_JSON = stringPreferencesKey("monitored_trades_json")
        val VAULT_ENTRIES_JSON = stringPreferencesKey("vault_entries_json")
        val KINETIC_PATTERNS_JSON = stringPreferencesKey("kinetic_patterns_json")
        val CHAT_MESSAGES_JSON = stringPreferencesKey("chat_messages_json")
        val VAULT_PIN_HASH = stringPreferencesKey("vault_pin_hash")
        val WIN_COUNT = intPreferencesKey("win_count")
        val LOSS_COUNT = intPreferencesKey("loss_count")
        val CONSECUTIVE_LOSSES = intPreferencesKey("consecutive_losses")
        val LOCKED_UNTIL_MILLIS = longPreferencesKey("locked_until_millis")
        val AUTONOMOUS_MODE_ENABLED = booleanPreferencesKey("autonomous_mode_enabled")
        val AUTONOMOUS_HALTED_UNTIL_MILLIS = longPreferencesKey("autonomous_halted_until_millis")
        val AUTONOMOUS_DAILY_LOSS_NOTIFIED_DAY = stringPreferencesKey("autonomous_daily_loss_notified_day")
        val TRADING_LESSONS_JSON = stringPreferencesKey("trading_lessons_json")
        val SUBCONSCIOUS_MEMORY_JSON = stringPreferencesKey("subconscious_memory_json")
        val APOLOGIES_JSON = stringPreferencesKey("apologies_json")
        val EVOLUTION_STATE_JSON = stringPreferencesKey("evolution_state_json")
    }

    val stateFlow: Flow<SciFiPersistedState> = context.sciFiPlatformDataStore.data.map { prefs ->
        val now = System.currentTimeMillis()
        SciFiPersistedState(
            prophecies = decodeProphecies(prefs[Keys.PROPHECIES_JSON]),
            monitoredTrades = decodeMonitoredTrades(prefs[Keys.MONITORED_TRADES_JSON]),
            vaultEntries = decodeVaultEntries(prefs[Keys.VAULT_ENTRIES_JSON]),
            kineticPatterns = decodeKineticPatterns(prefs[Keys.KINETIC_PATTERNS_JSON]),
            chatMessages = decodeChatMessages(prefs[Keys.CHAT_MESSAGES_JSON]),
            hasVaultPin = !prefs[Keys.VAULT_PIN_HASH].isNullOrBlank(),
            winCount = prefs[Keys.WIN_COUNT] ?: 0,
            lossCount = prefs[Keys.LOSS_COUNT] ?: 0,
            timeLockState = TimeLockState(
                consecutiveLosses = prefs[Keys.CONSECUTIVE_LOSSES] ?: 0,
                lockedUntilMillis = prefs[Keys.LOCKED_UNTIL_MILLIS] ?: 0L
            ),
            autonomousModeEnabled = prefs[Keys.AUTONOMOUS_MODE_ENABLED] ?: false,
            autonomousHaltedUntilMillis = prefs[Keys.AUTONOMOUS_HALTED_UNTIL_MILLIS] ?: 0L,
            autonomousDailyLossNotifiedDay = prefs[Keys.AUTONOMOUS_DAILY_LOSS_NOTIFIED_DAY].orEmpty(),
            tradingLessons = decodeTradingLessons(prefs[Keys.TRADING_LESSONS_JSON]),
            subconsciousMemories = BeastSovereignEngine.pruneOlderThan30Days(
                decodeSubconsciousMemories(prefs[Keys.SUBCONSCIOUS_MEMORY_JSON]),
                nowMillis = now
            ),
            apologies = decodeApologies(prefs[Keys.APOLOGIES_JSON]),
            evolutionState = decodeEvolutionState(prefs[Keys.EVOLUTION_STATE_JSON])
        )
    }

    suspend fun saveProphecies(list: List<ProphecyEntry>) {
        val capped = list.take(100)
        context.sciFiPlatformDataStore.edit { prefs ->
            prefs[Keys.PROPHECIES_JSON] = encodeProphecies(capped)
        }
    }

    suspend fun saveMonitoredTrades(list: List<MonitoredOpenTrade>) {
        context.sciFiPlatformDataStore.edit { prefs ->
            prefs[Keys.MONITORED_TRADES_JSON] = encodeMonitoredTrades(list)
        }
    }

    suspend fun saveVaultEntries(list: List<VaultEntry>) {
        context.sciFiPlatformDataStore.edit { prefs ->
            prefs[Keys.VAULT_ENTRIES_JSON] = encodeVaultEntries(list)
        }
    }

    suspend fun saveKineticPatterns(list: List<KineticPatternRecord>) {
        val capped = list.take(60)
        context.sciFiPlatformDataStore.edit { prefs ->
            prefs[Keys.KINETIC_PATTERNS_JSON] = encodeKineticPatterns(capped)
        }
    }

    suspend fun saveChatMessages(list: List<InternalChatMessage>) {
        val capped = list.takeLast(MAX_CHAT_HISTORY)
        context.sciFiPlatformDataStore.edit { prefs ->
            prefs[Keys.CHAT_MESSAGES_JSON] = encodeChatMessages(capped)
        }
    }

    suspend fun setVaultPin(pin: String) {
        val clean = pin.trim()
        if (clean.length < 4) return
        context.sciFiPlatformDataStore.edit { prefs ->
            prefs[Keys.VAULT_PIN_HASH] = hashPin(clean)
        }
    }

    suspend fun verifyVaultPin(pin: String): Boolean {
        val storedHash = context.sciFiPlatformDataStore.data.first()[Keys.VAULT_PIN_HASH] ?: return false
        return storedHash == hashPin(pin.trim())
    }

    suspend fun recordTradeOutcome(isWin: Boolean, nowMillis: Long = System.currentTimeMillis()): TimeLockState {
        var resultState = TimeLockState()
        context.sciFiPlatformDataStore.edit { prefs ->
            val prevWins = prefs[Keys.WIN_COUNT] ?: 0
            val prevLosses = prefs[Keys.LOSS_COUNT] ?: 0
            val prevConsecutive = prefs[Keys.CONSECUTIVE_LOSSES] ?: 0
            val prevLockedUntil = prefs[Keys.LOCKED_UNTIL_MILLIS] ?: 0L

            if (isWin) {
                prefs[Keys.WIN_COUNT] = prevWins + 1
                prefs[Keys.CONSECUTIVE_LOSSES] = 0
                resultState = TimeLockState(consecutiveLosses = 0, lockedUntilMillis = prevLockedUntil)
            } else {
                val nextConsecutive = prevConsecutive + 1
                val nextLock = if (nextConsecutive >= 3) {
                    nowMillis + TWENTY_FOUR_HOURS_MS
                } else {
                    prevLockedUntil
                }
                prefs[Keys.LOSS_COUNT] = prevLosses + 1
                prefs[Keys.CONSECUTIVE_LOSSES] = nextConsecutive
                prefs[Keys.LOCKED_UNTIL_MILLIS] = nextLock
                resultState = TimeLockState(consecutiveLosses = nextConsecutive, lockedUntilMillis = nextLock)
            }
        }
        return resultState
    }

    suspend fun resetExpiredTimeLock(nowMillis: Long = System.currentTimeMillis()) {
        context.sciFiPlatformDataStore.edit { prefs ->
            val lockedUntil = prefs[Keys.LOCKED_UNTIL_MILLIS] ?: 0L
            if (lockedUntil in 1L..nowMillis) {
                prefs[Keys.LOCKED_UNTIL_MILLIS] = 0L
                prefs[Keys.CONSECUTIVE_LOSSES] = 0
            }
            val autonomousHalt = prefs[Keys.AUTONOMOUS_HALTED_UNTIL_MILLIS] ?: 0L
            if (autonomousHalt in 1L..nowMillis) {
                prefs[Keys.AUTONOMOUS_HALTED_UNTIL_MILLIS] = 0L
            }
        }
    }

    suspend fun setAutonomousModeEnabled(enabled: Boolean) {
        context.sciFiPlatformDataStore.edit { prefs ->
            prefs[Keys.AUTONOMOUS_MODE_ENABLED] = enabled
        }
    }

    suspend fun saveAutonomousHalt(haltedUntilMillis: Long, notifiedDayKey: String) {
        context.sciFiPlatformDataStore.edit { prefs ->
            prefs[Keys.AUTONOMOUS_HALTED_UNTIL_MILLIS] = haltedUntilMillis
            if (notifiedDayKey.isNotBlank()) {
                prefs[Keys.AUTONOMOUS_DAILY_LOSS_NOTIFIED_DAY] = notifiedDayKey
            }
        }
    }

    suspend fun clearAutonomousHalt() {
        context.sciFiPlatformDataStore.edit { prefs ->
            prefs[Keys.AUTONOMOUS_HALTED_UNTIL_MILLIS] = 0L
        }
    }

    suspend fun prependTradingLesson(lesson: TradingLesson) {
        context.sciFiPlatformDataStore.edit { prefs ->
            val current = decodeTradingLessons(prefs[Keys.TRADING_LESSONS_JSON])
            val updated = (listOf(lesson) + current.filterNot { it.id == lesson.id }).take(25)
            prefs[Keys.TRADING_LESSONS_JSON] = encodeTradingLessons(updated)
        }
    }

    suspend fun clearTradingLessons() {
        context.sciFiPlatformDataStore.edit { prefs ->
            prefs[Keys.TRADING_LESSONS_JSON] = "[]"
        }
    }

    suspend fun appendSubconsciousMemory(
        entry: SubconsciousMemoryEntry,
        nowMillis: Long = System.currentTimeMillis()
    ) {
        context.sciFiPlatformDataStore.edit { prefs ->
            val current = decodeSubconsciousMemories(prefs[Keys.SUBCONSCIOUS_MEMORY_JSON])
            val updated = BeastSovereignEngine.appendSubconsciousMemory(current, entry, nowMillis)
            prefs[Keys.SUBCONSCIOUS_MEMORY_JSON] = encodeSubconsciousMemories(updated)
        }
    }

    suspend fun prependApology(record: BeastApologyRecord) {
        context.sciFiPlatformDataStore.edit { prefs ->
            val current = decodeApologies(prefs[Keys.APOLOGIES_JSON])
            val updated = (listOf(record) + current.filterNot { it.id == record.id }).take(30)
            prefs[Keys.APOLOGIES_JSON] = encodeApologies(updated)
        }
    }

    suspend fun evolveFromCompletedTrade(
        isWin: Boolean,
        timeframeLabel: String,
        adxAtEntry: Double? = null,
        confidenceAtEntry: Int? = null
    ): EvolutionState {
        var nextState = EvolutionState()
        context.sciFiPlatformDataStore.edit { prefs ->
            val current = decodeEvolutionState(prefs[Keys.EVOLUTION_STATE_JSON])
            nextState = BeastSovereignEngine.evolveStrategyAfterTrade(
                current = current,
                isWin = isWin,
                timeframeLabel = timeframeLabel,
                adxAtEntry = adxAtEntry,
                confidenceAtEntry = confidenceAtEntry
            )
            prefs[Keys.EVOLUTION_STATE_JSON] = encodeEvolutionState(nextState)
        }
        return nextState
    }

    private fun hashPin(pin: String): String {
        val digest = MessageDigest.getInstance("SHA-256")
            .digest(("BEAST_VAULT_SALT_V1:$pin").toByteArray(Charsets.UTF_8))
        return digest.joinToString("") { "%02x".format(it) }
    }

    private fun encodeProphecies(list: List<ProphecyEntry>): String {
        val arr = JSONArray()
        list.forEach { p ->
            arr.put(
                JSONObject().apply {
                    put("id", p.id)
                    put("symbol", p.symbol)
                    put("timeframeLabel", p.timeframeLabel)
                    put("direction", p.direction.name)
                    put("confidencePercent", p.confidencePercent)
                    put("entryPrice", p.entryPrice)
                    put("takeProfit", p.takeProfit)
                    put("stopLoss", p.stopLoss)
                    put("decimals", p.decimals)
                    put("timestampDisplay", p.timestampDisplay)
                    put("status", p.status.name)
                }
            )
        }
        return arr.toString()
    }

    private fun decodeProphecies(raw: String?): List<ProphecyEntry> {
        if (raw.isNullOrBlank()) return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    add(
                        ProphecyEntry(
                            id = obj.optLong("id"),
                            symbol = obj.optString("symbol"),
                            timeframeLabel = obj.optString("timeframeLabel"),
                            direction = enumValueOr(obj.optString("direction"), SignalDirection.NEUTRAL),
                            confidencePercent = obj.optInt("confidencePercent"),
                            entryPrice = obj.optDouble("entryPrice"),
                            takeProfit = obj.optDouble("takeProfit"),
                            stopLoss = obj.optDouble("stopLoss"),
                            decimals = obj.optInt("decimals", 2),
                            timestampDisplay = obj.optString("timestampDisplay"),
                            status = enumValueOr(obj.optString("status"), ProphecyStatus.PENDING)
                        )
                    )
                }
            }
        }.getOrDefault(emptyList())
    }

    private fun encodeMonitoredTrades(list: List<MonitoredOpenTrade>): String {
        val arr = JSONArray()
        list.forEach { t ->
            arr.put(
                JSONObject().apply {
                    put("id", t.id)
                    put("symbol", t.symbol)
                    put("direction", t.direction.name)
                    put("entryPrice", t.entryPrice)
                    if (t.stopLoss != null) put("stopLoss", t.stopLoss) else put("stopLoss", JSONObject.NULL)
                    put("lotSize", t.lotSize)
                    put("isReversingAgainstUser", t.isReversingAgainstUser)
                    put("alertReasonArabic", t.alertReasonArabic)
                }
            )
        }
        return arr.toString()
    }

    private fun decodeMonitoredTrades(raw: String?): List<MonitoredOpenTrade> {
        if (raw.isNullOrBlank()) return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val slVal = if (obj.isNull("stopLoss")) null else obj.optDouble("stopLoss")
                    add(
                        MonitoredOpenTrade(
                            id = obj.optLong("id"),
                            symbol = obj.optString("symbol"),
                            direction = enumValueOr(obj.optString("direction"), SignalDirection.BULLISH),
                            entryPrice = obj.optDouble("entryPrice"),
                            stopLoss = slVal,
                            lotSize = obj.optDouble("lotSize", 0.01),
                            isReversingAgainstUser = obj.optBoolean("isReversingAgainstUser", false),
                            alertReasonArabic = obj.optString("alertReasonArabic")
                        )
                    )
                }
            }
        }.getOrDefault(emptyList())
    }

    private fun encodeVaultEntries(list: List<VaultEntry>): String {
        val arr = JSONArray()
        list.forEach { v ->
            arr.put(
                JSONObject().apply {
                    put("id", v.id)
                    put("title", v.title)
                    put("symbol", v.symbol)
                    put("direction", v.direction.name)
                    put("entryPrice", v.entryPrice)
                    put("exitPrice", v.exitPrice)
                    put("profitUsd", v.profitUsd)
                    put("note", v.note)
                    put("savedDateLabel", v.savedDateLabel)
                }
            )
        }
        return arr.toString()
    }

    private fun decodeVaultEntries(raw: String?): List<VaultEntry> {
        if (raw.isNullOrBlank()) return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    add(
                        VaultEntry(
                            id = obj.optLong("id"),
                            title = obj.optString("title"),
                            symbol = obj.optString("symbol"),
                            direction = enumValueOr(obj.optString("direction"), SignalDirection.BULLISH),
                            entryPrice = obj.optDouble("entryPrice"),
                            exitPrice = obj.optDouble("exitPrice"),
                            profitUsd = obj.optDouble("profitUsd"),
                            note = obj.optString("note"),
                            savedDateLabel = obj.optString("savedDateLabel")
                        )
                    )
                }
            }
        }.getOrDefault(emptyList())
    }

    private fun encodeKineticPatterns(list: List<KineticPatternRecord>): String {
        val arr = JSONArray()
        list.forEach { r ->
            val vecArr = JSONArray()
            r.signatureVector.forEach { vecArr.put(it) }
            arr.put(
                JSONObject().apply {
                    put("id", r.id)
                    put("symbol", r.symbol)
                    put("timeframeLabel", r.timeframeLabel)
                    put("dateLabel", r.dateLabel)
                    put("signatureVector", vecArr)
                    put("pipMove", r.pipMove)
                    put("isBullishMove", r.isBullishMove)
                }
            )
        }
        return arr.toString()
    }

    private fun decodeKineticPatterns(raw: String?): List<KineticPatternRecord> {
        if (raw.isNullOrBlank()) return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val vecJson = obj.optJSONArray("signatureVector") ?: JSONArray()
                    val vec = buildList {
                        for (j in 0 until vecJson.length()) {
                            add(vecJson.optDouble(j, 0.0))
                        }
                    }
                    add(
                        KineticPatternRecord(
                            id = obj.optString("id"),
                            symbol = obj.optString("symbol"),
                            timeframeLabel = obj.optString("timeframeLabel"),
                            dateLabel = obj.optString("dateLabel"),
                            signatureVector = vec,
                            pipMove = obj.optInt("pipMove", 0),
                            isBullishMove = obj.optBoolean("isBullishMove", true)
                        )
                    )
                }
            }
        }.getOrDefault(emptyList())
    }

    private fun encodeChatMessages(list: List<InternalChatMessage>): String {
        val arr = JSONArray()
        list.takeLast(MAX_CHAT_HISTORY).forEach { m ->
            arr.put(
                JSONObject().apply {
                    put("id", m.id)
                    put("isUser", m.isUser)
                    put("text", m.text)
                    put("timestampDisplay", m.timestampDisplay)
                    if (m.symbol != null) put("symbol", m.symbol)
                    if (m.timeframeLabel != null) put("timeframeLabel", m.timeframeLabel)
                    if (m.signalDirection != null) put("signalDirection", m.signalDirection.name)
                    if (m.confidencePercent != null) put("confidencePercent", m.confidencePercent)
                    if (m.entryPrice != null) put("entryPrice", m.entryPrice)
                    if (m.stopLoss != null) put("stopLoss", m.stopLoss)
                    if (m.takeProfit != null) put("takeProfit", m.takeProfit)
                    if (m.safetyPassedCount != null) put("safetyPassedCount", m.safetyPassedCount)
                    if (m.reasonText != null) put("reasonText", m.reasonText)
                }
            )
        }
        return arr.toString()
    }

    private fun decodeChatMessages(raw: String?): List<InternalChatMessage> {
        if (raw.isNullOrBlank()) return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val dirRaw = obj.optString("signalDirection", "")
                    val dir = if (dirRaw.isNotBlank()) enumValueOr(dirRaw, SignalDirection.NEUTRAL) else null
                    add(
                        InternalChatMessage(
                            id = obj.optLong("id"),
                            isUser = obj.optBoolean("isUser", false),
                            text = obj.optString("text"),
                            timestampDisplay = obj.optString("timestampDisplay"),
                            symbol = obj.optString("symbol", "").ifBlank { null },
                            timeframeLabel = obj.optString("timeframeLabel", "").ifBlank { null },
                            signalDirection = dir,
                            confidencePercent = if (obj.has("confidencePercent")) obj.optInt("confidencePercent") else null,
                            entryPrice = obj.optString("entryPrice", "").ifBlank { null },
                            stopLoss = obj.optString("stopLoss", "").ifBlank { null },
                            takeProfit = obj.optString("takeProfit", "").ifBlank { null },
                            safetyPassedCount = if (obj.has("safetyPassedCount")) obj.optInt("safetyPassedCount") else null,
                            reasonText = obj.optString("reasonText", "").ifBlank { null }
                        )
                    )
                }
            }.takeLast(MAX_CHAT_HISTORY)
        }.getOrDefault(emptyList())
    }

    private fun encodeTradingLessons(list: List<TradingLesson>): String {
        val arr = JSONArray()
        list.take(25).forEach { l ->
            arr.put(
                JSONObject().apply {
                    put("id", l.id)
                    put("symbol", l.symbol)
                    put("contractType", l.contractType)
                    put("pnlUsd", l.pnlUsd)
                    put("category", l.category)
                    put("lessonArabic", l.lessonArabic)
                    put("lessonEnglish", l.lessonEnglish)
                    put("timestampLabel", l.timestampLabel)
                }
            )
        }
        return arr.toString()
    }

    private fun decodeTradingLessons(raw: String?): List<TradingLesson> {
        if (raw.isNullOrBlank()) return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    add(
                        TradingLesson(
                            id = obj.optLong("id"),
                            symbol = obj.optString("symbol"),
                            contractType = obj.optString("contractType"),
                            pnlUsd = obj.optDouble("pnlUsd", 0.0),
                            category = obj.optString("category"),
                            lessonArabic = obj.optString("lessonArabic"),
                            lessonEnglish = obj.optString("lessonEnglish"),
                            timestampLabel = obj.optString("timestampLabel")
                        )
                    )
                }
            }.take(25)
        }.getOrDefault(emptyList())
    }

    private fun encodeSubconsciousMemories(list: List<SubconsciousMemoryEntry>): String {
        val arr = JSONArray()
        list.forEach { m ->
            arr.put(
                JSONObject().apply {
                    put("id", m.id)
                    put("type", m.type.name)
                    if (m.symbol != null) put("symbol", m.symbol)
                    put("title", m.title)
                    put("content", m.content)
                    put("timestampMillis", m.timestampMillis)
                    put("timestampDisplay", m.timestampDisplay)
                }
            )
        }
        return arr.toString()
    }

    private fun decodeSubconsciousMemories(raw: String?): List<SubconsciousMemoryEntry> {
        if (raw.isNullOrBlank()) return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    add(
                        SubconsciousMemoryEntry(
                            id = obj.optLong("id"),
                            type = enumValueOr(obj.optString("type"), SubconsciousMemoryType.CONVERSATION),
                            symbol = obj.optString("symbol", "").ifBlank { null },
                            title = obj.optString("title"),
                            content = obj.optString("content"),
                            timestampMillis = obj.optLong("timestampMillis"),
                            timestampDisplay = obj.optString("timestampDisplay")
                        )
                    )
                }
            }
        }.getOrDefault(emptyList())
    }

    private fun encodeApologies(list: List<BeastApologyRecord>): String {
        val arr = JSONArray()
        list.take(30).forEach { a ->
            arr.put(
                JSONObject().apply {
                    put("id", a.id)
                    put("symbol", a.symbol)
                    put("reasonCategory", a.reasonCategory)
                    put("apologyArabic", a.apologyArabic)
                    put("apologyEnglish", a.apologyEnglish)
                    put("lessonArabic", a.lessonArabic)
                    put("timestampDisplay", a.timestampDisplay)
                }
            )
        }
        return arr.toString()
    }

    private fun decodeApologies(raw: String?): List<BeastApologyRecord> {
        if (raw.isNullOrBlank()) return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    add(
                        BeastApologyRecord(
                            id = obj.optLong("id"),
                            symbol = obj.optString("symbol"),
                            reasonCategory = obj.optString("reasonCategory"),
                            apologyArabic = obj.optString("apologyArabic"),
                            apologyEnglish = obj.optString("apologyEnglish"),
                            lessonArabic = obj.optString("lessonArabic"),
                            timestampDisplay = obj.optString("timestampDisplay")
                        )
                    )
                }
            }.take(30)
        }.getOrDefault(emptyList())
    }

    private fun encodeEvolutionState(state: EvolutionState): String {
        return JSONObject().apply {
            put("totalEvaluatedTrades", state.totalEvaluatedTrades)
            put("wins", state.wins)
            put("losses", state.losses)
            put("winRatePercent", state.winRatePercent)
            put("minConfidenceThreshold", state.minConfidenceThreshold)
            put("minAdxThreshold", state.minAdxThreshold)
            put("preferredTimeframeLabel", state.preferredTimeframeLabel)
            put("riskMultiplier", state.riskMultiplier)
            put("fiveMinWins", state.fiveMinWins)
            put("fiveMinTotal", state.fiveMinTotal)
            put("fifteenMinWins", state.fifteenMinWins)
            put("fifteenMinTotal", state.fifteenMinTotal)
            put("generationLevel", state.generationLevel)
            put("lastAdjustmentArabic", state.lastAdjustmentArabic)
        }.toString()
    }

    private fun decodeEvolutionState(raw: String?): EvolutionState {
        if (raw.isNullOrBlank()) return EvolutionState()
        return runCatching {
            val obj = JSONObject(raw)
            EvolutionState(
                totalEvaluatedTrades = obj.optInt("totalEvaluatedTrades", 0),
                wins = obj.optInt("wins", 0),
                losses = obj.optInt("losses", 0),
                winRatePercent = obj.optInt("winRatePercent", 0),
                minConfidenceThreshold = obj.optInt("minConfidenceThreshold", 72),
                minAdxThreshold = obj.optDouble("minAdxThreshold", 16.0),
                preferredTimeframeLabel = obj.optString("preferredTimeframeLabel", "15m"),
                riskMultiplier = obj.optDouble("riskMultiplier", 1.0),
                fiveMinWins = obj.optInt("fiveMinWins", 0),
                fiveMinTotal = obj.optInt("fiveMinTotal", 0),
                fifteenMinWins = obj.optInt("fifteenMinWins", 0),
                fifteenMinTotal = obj.optInt("fifteenMinTotal", 0),
                generationLevel = obj.optInt("generationLevel", 1),
                lastAdjustmentArabic = obj.optString(
                    "lastAdjustmentArabic",
                    "الاستراتيجية في نقطة التوازن الابتدائية (ثقة ≥ 72% • ADX ≥ 16.0)."
                )
            )
        }.getOrDefault(EvolutionState())
    }

    private inline fun <reified T : Enum<T>> enumValueOr(name: String, fallback: T): T {
        return runCatching { enumValueOf<T>(name) }.getOrDefault(fallback)
    }

    companion object {
        const val TWENTY_FOUR_HOURS_MS = 24L * 60L * 60L * 1000L
        const val MAX_CHAT_HISTORY = 200
    }
}
