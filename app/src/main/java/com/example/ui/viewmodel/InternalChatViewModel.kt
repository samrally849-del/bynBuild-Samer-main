package com.example.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.ai.BeastCompanionAiRepository
import com.example.data.audio.buildBeastDetailedWhyExplanation
import com.example.data.local.AppSettings
import com.example.data.local.SciFiPlatformRepository
import com.example.data.local.SettingsRepository
import com.example.data.remote.BotSignalBackendService
import com.example.domain.AutonomousAgentEngine
import com.example.domain.BeastCompanionEngine
import com.example.domain.BeastSovereignEngine
import com.example.domain.COMPANION_STRESS_COMFORT_ARABIC
import com.example.domain.CompanionIntent
import com.example.domain.CompanionTopic
import com.example.domain.InternalChatIntent
import com.example.domain.SciFiAnalyticsEngine
import com.example.domain.SubconsciousMemoryEntry
import com.example.domain.SubconsciousMemoryType
import com.example.domain.appendChatMessageCapped
import com.example.domain.buildInternalChatHelpReply
import com.example.domain.formatChatSignalReply
import com.example.domain.parseInternalChatQuery
import com.example.model.DarkPoolLiquidityZone
import com.example.model.InstrumentCatalog
import com.example.model.InternalChatMessage
import com.example.model.SignalResult
import com.example.model.Timeframe
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class InternalChatViewModel(
    private val botSignalBackendService: BotSignalBackendService,
    private val settingsRepository: SettingsRepository,
    private val sciFiRepository: SciFiPlatformRepository,
    private val companionAiRepository: BeastCompanionAiRepository? = null
) : ViewModel() {

    private val _messages = MutableStateFlow<List<InternalChatMessage>>(emptyList())
    val messages: StateFlow<List<InternalChatMessage>> = _messages.asStateFlow()

    private val _isAnalyzing = MutableStateFlow(false)
    val isAnalyzing: StateFlow<Boolean> = _isAnalyzing.asStateFlow()

    private val _latestAssistantMessage = MutableStateFlow<InternalChatMessage?>(null)
    val latestAssistantMessage: StateFlow<InternalChatMessage?> = _latestAssistantMessage.asStateFlow()

    private var currentSettings = AppSettings()
    private var initializedFromStorage = false
    private var lastAnalyzedSignal: SignalResult? = null
    private var lastDarkPoolZones: List<DarkPoolLiquidityZone> = emptyList()
    private val sciFiAnalyticsEngine = SciFiAnalyticsEngine()

    init {
        viewModelScope.launch {
            settingsRepository.settingsFlow
                .distinctUntilChanged()
                .collect { settings ->
                    currentSettings = settings
                }
        }
        viewModelScope.launch {
            sciFiRepository.stateFlow
                .distinctUntilChanged()
                .collect { persisted ->
                    if (persisted.chatMessages.isNotEmpty()) {
                        _messages.value = persisted.chatMessages.takeLast(SciFiPlatformRepository.MAX_CHAT_HISTORY)
                        initializedFromStorage = true
                    } else if (!initializedFromStorage) {
                        initializedFromStorage = true
                        val welcome = buildInternalChatHelpReply(timestampDisplay = currentTimeLabel())
                        _messages.value = listOf(welcome)
                        sciFiRepository.saveChatMessages(_messages.value)
                    }
                }
        }
    }

    fun sendMessage(
        rawText: String,
        fallbackSymbol: String = "XAU/USD",
        fallbackTimeframe: Timeframe = Timeframe.M15,
        onAnalyzedPair: ((String, Timeframe) -> Unit)? = null
    ) {
        val cleanText = rawText.trim()
        if (cleanText.isEmpty()) return

        val userMsg = InternalChatMessage(
            id = System.currentTimeMillis(),
            isUser = true,
            text = cleanText,
            timestampDisplay = currentTimeLabel()
        )
        appendAndSave(userMsg)

        when (val intent = parseInternalChatQuery(cleanText, fallbackSymbol, fallbackTimeframe)) {
            is InternalChatIntent.AnalyzeSignal -> {
                onAnalyzedPair?.invoke(intent.symbol, intent.timeframe)
                runInternalAnalysis(intent.symbol, intent.timeframe)
            }
            is InternalChatIntent.WhyPriceLevel -> {
                answerPriceWhyFollowUp(intent.price, fallbackSymbol, fallbackTimeframe)
            }
            is InternalChatIntent.RecallSubconsciousMemory -> {
                viewModelScope.launch {
                    val memories = sciFiRepository.stateFlow.first().subconsciousMemories
                    val replyBody = BeastSovereignEngine.formatSubconsciousRecallReply(
                        query = intent.query,
                        entries = memories
                    )
                    val reply = InternalChatMessage(
                        id = System.currentTimeMillis() + 1L,
                        isUser = false,
                        text = replyBody,
                        timestampDisplay = currentTimeLabel()
                    )
                    appendAndSave(reply)
                    _latestAssistantMessage.value = reply
                }
            }
            is InternalChatIntent.SocialCompanion -> {
                handleSocialCompanionTurn(intent.topic, intent.rawQuery)
            }
            InternalChatIntent.ExplainWhy -> {
                val active = lastAnalyzedSignal
                val replyText = if (active != null) {
                    buildBeastDetailedWhyExplanation(active)
                } else {
                    "أرسل أولاً أمر تحليل (مثل: «حلل الذهب 15 دقيقة») ثم اسأل عن سبب المستويات أو الأهداف."
                }
                val reply = InternalChatMessage(
                    id = System.currentTimeMillis() + 1L,
                    isUser = false,
                    text = replyText,
                    timestampDisplay = currentTimeLabel()
                )
                appendAndSave(reply)
                _latestAssistantMessage.value = reply
            }
            InternalChatIntent.ShowLessons -> {
                viewModelScope.launch {
                    val lessons = sciFiRepository.stateFlow.first().tradingLessons
                    val body = if (lessons.isEmpty()) {
                        "لا توجد خسائر مسجلة لتحليلها بعد — التزم دائماً بفلتر الأخبار وإدارة المخاطر (5%)."
                    } else {
                        buildString {
                            appendLine("🎓 دروس بيست المستفادة من الصفقات السابقة:")
                            lessons.take(4).forEachIndexed { idx, l ->
                                appendLine("${idx + 1}. [${l.symbol}] ${l.lessonArabic}")
                            }
                        }.trim()
                    }
                    val reply = InternalChatMessage(
                        id = System.currentTimeMillis() + 1L,
                        isUser = false,
                        text = body,
                        timestampDisplay = currentTimeLabel()
                    )
                    appendAndSave(reply)
                    _latestAssistantMessage.value = reply
                }
            }
            InternalChatIntent.ShowHelp -> {
                val reply = buildInternalChatHelpReply(
                    timestampDisplay = currentTimeLabel(),
                    id = System.currentTimeMillis() + 1L
                )
                appendAndSave(reply)
                _latestAssistantMessage.value = reply
            }
            is InternalChatIntent.Unrecognized -> {
                val reply = InternalChatMessage(
                    id = System.currentTimeMillis() + 1L,
                    isUser = false,
                    text = intent.suggestionArabic,
                    timestampDisplay = currentTimeLabel()
                )
                appendAndSave(reply)
                _latestAssistantMessage.value = reply
            }
        }
    }

    fun recordSupremeCommanderExchange(userText: String, replyText: String) {
        val clean = userText.trim()
        if (clean.isEmpty()) return
        val now = System.currentTimeMillis()
        val timeStr = currentTimeLabel()
        val userMsg = InternalChatMessage(
            id = now,
            isUser = true,
            text = clean,
            timestampDisplay = timeStr
        )
        appendAndSave(userMsg)
        val replyMsg = InternalChatMessage(
            id = now + 1L,
            isUser = false,
            text = replyText,
            timestampDisplay = timeStr
        )
        appendAndSave(replyMsg)
        _latestAssistantMessage.value = replyMsg
    }

    private fun handleSocialCompanionTurn(topic: CompanionTopic, rawQuery: String) {
        val isArabic = rawQuery.any { it in '\u0600'..'\u06FF' }
        // Instant empathetic rule + curated humor/stories for core triggers; real Gemini AI for open casual chat
        if (topic != CompanionTopic.GENERAL_SOCIAL) {
            val localCompanion = BeastCompanionEngine.buildCompanionReply(
                CompanionIntent(topic = topic, rawQuery = rawQuery, isArabic = isArabic)
            )
            val reply = InternalChatMessage(
                id = System.currentTimeMillis() + 1L,
                isUser = false,
                text = localCompanion.text,
                timestampDisplay = currentTimeLabel()
            )
            appendAndSave(reply)
            _latestAssistantMessage.value = reply
            return
        }

        val aiRepo = companionAiRepository
        if (aiRepo == null) {
            val reply = InternalChatMessage(
                id = System.currentTimeMillis() + 1L,
                isUser = false,
                text = BeastCompanionEngine.buildCompanionReply(
                    CompanionIntent(topic = CompanionTopic.CASUAL_GREETING, rawQuery = rawQuery, isArabic = isArabic)
                ).text,
                timestampDisplay = currentTimeLabel()
            )
            appendAndSave(reply)
            _latestAssistantMessage.value = reply
            return
        }

        viewModelScope.launch {
            _isAnalyzing.value = true
            val streamingId = System.currentTimeMillis() + 1L
            val timeStr = currentTimeLabel()
            val recentContext = _messages.value
                .dropLast(1)
                .takeLast(4)
                .map { it.isUser to it.text }
            var addedStreamingBubble = false

            try {
                val res = aiRepo.streamCompanionReply(
                    userMessage = rawQuery,
                    recentHistory = recentContext,
                    onPartialText = { partial ->
                        if (partial.isNotBlank()) {
                            _isAnalyzing.value = false
                            val partialMsg = InternalChatMessage(
                                id = streamingId,
                                isUser = false,
                                text = partial,
                                timestampDisplay = timeStr
                            )
                            if (!addedStreamingBubble) {
                                addedStreamingBubble = true
                                _messages.value = appendChatMessageCapped(
                                    current = _messages.value,
                                    newMessage = partialMsg,
                                    maxCount = SciFiPlatformRepository.MAX_CHAT_HISTORY
                                )
                            } else {
                                _messages.value = _messages.value.map {
                                    if (it.id == streamingId) partialMsg else it
                                }
                            }
                        }
                    }
                )
                res.fold(
                    onSuccess = { fullText ->
                        val finalText = if (
                            (rawQuery.contains("متوتر") || rawQuery.contains("خسرت") ||
                                rawQuery.contains("stressed", ignoreCase = true) ||
                                rawQuery.contains("lost", ignoreCase = true)) &&
                            !fullText.contains(COMPANION_STRESS_COMFORT_ARABIC)
                        ) {
                            "$COMPANION_STRESS_COMFORT_ARABIC. $fullText"
                        } else {
                            fullText
                        }
                        val finalMsg = InternalChatMessage(
                            id = streamingId,
                            isUser = false,
                            text = finalText,
                            timestampDisplay = timeStr
                        )
                        if (addedStreamingBubble) {
                            val updated = _messages.value.map {
                                if (it.id == streamingId) finalMsg else it
                            }
                            _messages.value = updated
                            persistAndMemorize(finalMsg, updated)
                        } else {
                            appendAndSave(finalMsg)
                        }
                        _latestAssistantMessage.value = finalMsg
                    },
                    onFailure = { err ->
                        val errorMsg = InternalChatMessage(
                            id = streamingId,
                            isUser = false,
                            text = "⚠️ تعذر الوصول لمحادثة بيست الذكية: ${err.localizedMessage ?: "تحقق من اتصال الإنترنت."}",
                            timestampDisplay = timeStr
                        )
                        if (addedStreamingBubble) {
                            val updated = _messages.value.map {
                                if (it.id == streamingId) errorMsg else it
                            }
                            _messages.value = updated
                            persistAndMemorize(errorMsg, updated)
                        } else {
                            appendAndSave(errorMsg)
                        }
                        _latestAssistantMessage.value = errorMsg
                    }
                )
            } finally {
                _isAnalyzing.value = false
            }
        }
    }

    fun clearHistory() {
        viewModelScope.launch {
            val welcome = buildInternalChatHelpReply(timestampDisplay = currentTimeLabel())
            _messages.value = listOf(welcome)
            sciFiRepository.saveChatMessages(_messages.value)
        }
    }

    private fun answerPriceWhyFollowUp(price: Double, fallbackSymbol: String, fallbackTimeframe: Timeframe) {
        viewModelScope.launch {
            if (lastAnalyzedSignal == null) {
                _isAnalyzing.value = true
                try {
                    val inst = InstrumentCatalog.findBySymbol(fallbackSymbol)
                    val s = currentSettings
                    val res = botSignalBackendService.analyzeLiveSignal(
                        instrument = inst,
                        timeframe = fallbackTimeframe,
                        provider = s.dataProvider,
                        twelveDataApiKey = s.twelveDataApiKey,
                        derivAppId = s.derivAppId,
                        derivApiToken = s.derivApiToken,
                        preferFreeFeed = s.preferFreeLiveFeed,
                        targetRiskReward = s.targetRiskReward.toDouble(),
                        atrStopMultiplier = s.atrStopMultiplier.toDouble()
                    )
                    res.getOrNull()?.let { analysis ->
                        lastAnalyzedSignal = analysis.signal
                        lastDarkPoolZones = sciFiAnalyticsEngine.detectDarkPoolLiquidityZones(
                            analysis.candles,
                            analysis.signal.currentPrice
                        )
                    }
                } finally {
                    _isAnalyzing.value = false
                }
            }
            val explanation = AutonomousAgentEngine.explainPriceLevel(
                queryPrice = price,
                signal = lastAnalyzedSignal,
                darkPoolZones = lastDarkPoolZones
            )
            val reply = InternalChatMessage(
                id = System.currentTimeMillis() + 1L,
                isUser = false,
                text = "🔍 $explanation",
                timestampDisplay = currentTimeLabel(),
                symbol = lastAnalyzedSignal?.instrument?.symbol
            )
            appendAndSave(reply)
            _latestAssistantMessage.value = reply
        }
    }

    private fun runInternalAnalysis(symbol: String, timeframe: Timeframe) {
        viewModelScope.launch {
            _isAnalyzing.value = true
            try {
                val instrument = InstrumentCatalog.findBySymbol(symbol)
                val s = currentSettings
                val result = botSignalBackendService.analyzeLiveSignal(
                    instrument = instrument,
                    timeframe = timeframe,
                    provider = s.dataProvider,
                    twelveDataApiKey = s.twelveDataApiKey,
                    derivAppId = s.derivAppId,
                    derivApiToken = s.derivApiToken,
                    preferFreeFeed = s.preferFreeLiveFeed,
                    targetRiskReward = s.targetRiskReward.toDouble(),
                    atrStopMultiplier = s.atrStopMultiplier.toDouble()
                )
                val reply = result.fold(
                    onSuccess = { analysis ->
                        lastAnalyzedSignal = analysis.signal
                        lastDarkPoolZones = sciFiAnalyticsEngine.detectDarkPoolLiquidityZones(
                            analysis.candles,
                            analysis.signal.currentPrice
                        )
                        formatChatSignalReply(
                            signal = analysis.signal,
                            timestampDisplay = currentTimeLabel(),
                            id = System.currentTimeMillis() + 1L
                        )
                    },
                    onFailure = { err ->
                        InternalChatMessage(
                            id = System.currentTimeMillis() + 1L,
                            isUser = false,
                            text = "⚠️ تعذر جلب بيانات السوق لـ $symbol (${timeframe.arabicLabel}): ${err.localizedMessage ?: "يرجى المحاولة مرة أخرى."}",
                            timestampDisplay = currentTimeLabel()
                        )
                    }
                )
                appendAndSave(reply)
                _latestAssistantMessage.value = reply
            } finally {
                _isAnalyzing.value = false
            }
        }
    }

    private fun appendAndSave(msg: InternalChatMessage) {
        val updated = appendChatMessageCapped(
            current = _messages.value,
            newMessage = msg,
            maxCount = SciFiPlatformRepository.MAX_CHAT_HISTORY
        )
        _messages.value = updated
        persistAndMemorize(msg, updated)
    }

    private fun persistAndMemorize(msg: InternalChatMessage, updatedList: List<InternalChatMessage>) {
        viewModelScope.launch {
            sciFiRepository.saveChatMessages(updatedList)
            val now = System.currentTimeMillis()
            val memType = if (msg.signalDirection != null) SubconsciousMemoryType.SIGNAL else SubconsciousMemoryType.CONVERSATION
            val roleLabel = if (msg.isUser) "سؤال الملك" else "رد بيست"
            sciFiRepository.appendSubconsciousMemory(
                SubconsciousMemoryEntry(
                    id = now + if (msg.isUser) 0L else 1L,
                    type = memType,
                    symbol = msg.symbol,
                    title = roleLabel,
                    content = msg.text.take(240),
                    timestampMillis = now,
                    timestampDisplay = SimpleDateFormat("MM/dd HH:mm", Locale.US).format(Date(now))
                ),
                nowMillis = now
            )
        }
    }

    private fun currentTimeLabel(): String {
        return SimpleDateFormat("HH:mm", Locale.US).format(Date())
    }

    class Factory(
        private val botSignalBackendService: BotSignalBackendService,
        private val settingsRepository: SettingsRepository,
        private val sciFiRepository: SciFiPlatformRepository,
        private val companionAiRepository: BeastCompanionAiRepository? = null
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return InternalChatViewModel(
                botSignalBackendService = botSignalBackendService,
                settingsRepository = settingsRepository,
                sciFiRepository = sciFiRepository,
                companionAiRepository = companionAiRepository
            ) as T
        }
    }
}
