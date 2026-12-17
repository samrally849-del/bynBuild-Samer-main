package com.example.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.local.AppSettings
import com.example.data.local.SciFiPersistedState
import com.example.data.local.SciFiPlatformRepository
import com.example.data.local.SettingsRepository
import com.example.data.remote.MarketDataRepository
import com.example.data.remote.NewsRepository
import com.example.domain.AutonomousAgentEngine
import com.example.domain.BeastSelfAwarenessProfile
import com.example.domain.BeastSovereignEngine
import com.example.domain.BotBrainContext
import com.example.domain.DIGITAL_TWIN_STRESS_STOP_ARABIC
import com.example.domain.EvolutionState
import com.example.domain.INTUITION_WARNING_ARABIC
import com.example.domain.IntuitionWarningState
import com.example.domain.NIGHT_VISION_WATCHMAN_ARABIC
import com.example.domain.NightVisionState
import com.example.domain.PROFIT_LOCK_80_AUTO_ARABIC
import com.example.domain.PROFIT_LOCK_ASK_HALF_ARABIC
import com.example.domain.SciFiAnalyticsEngine
import com.example.domain.SubconsciousMemoryEntry
import com.example.domain.SubconsciousMemoryType
import com.example.domain.TechnicalIndicatorEngine
import com.example.model.Candle
import com.example.model.DarkPoolLiquidityZone
import com.example.model.DigitalTwinProfile
import com.example.model.DreamProjectionResult
import com.example.model.EconomicNewsEvent
import com.example.model.GatekeeperStatus
import com.example.model.HeatmapTile
import com.example.model.InstrumentCatalog
import com.example.model.KineticMemoryMatch
import com.example.model.MonitoredOpenTrade
import com.example.model.MultiDimensionalPrediction
import com.example.model.NewsHunterAlert
import com.example.model.OracleScenario
import com.example.model.ProphecyEntry
import com.example.model.ProphecyStatus
import com.example.model.RoyalDecreeState
import com.example.model.SignalDirection
import com.example.model.SignalResult
import com.example.model.SimulatedTrade
import com.example.model.SimulatedTradeStatus
import com.example.model.SmartMoneyPulse
import com.example.model.ThroneWisdom
import com.example.model.TimeLockState
import com.example.model.Timeframe
import com.example.model.VaultEntry
import com.example.model.WhaleLiquidityNode3D
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class FloorTickerFeed(
    val symbol: String,
    val arabicName: String,
    val price: Double,
    val decimals: Int,
    val changePct: Double,
    val candles: List<Candle>,
    val trendArabic: String
)

data class VoiceAlertEvent(
    val id: Long,
    val messageArabic: String
)

class SciFiViewModel(
    private val marketDataRepository: MarketDataRepository,
    private val newsRepository: NewsRepository,
    private val settingsRepository: SettingsRepository,
    private val sciFiRepository: SciFiPlatformRepository,
    private val analyticsEngine: SciFiAnalyticsEngine,
    private val indicatorEngine: TechnicalIndicatorEngine = TechnicalIndicatorEngine()
) : ViewModel() {

    private val _persistedState = MutableStateFlow(SciFiPersistedState())
    val persistedState: StateFlow<SciFiPersistedState> = _persistedState.asStateFlow()

    private val _appSettings = MutableStateFlow(AppSettings())
    val appSettings: StateFlow<AppSettings> = _appSettings.asStateFlow()

    private val _heatmapTiles = MutableStateFlow<List<HeatmapTile>>(emptyList())
    val heatmapTiles: StateFlow<List<HeatmapTile>> = _heatmapTiles.asStateFlow()

    private val _isHeatmapLoading = MutableStateFlow(false)
    val isHeatmapLoading: StateFlow<Boolean> = _isHeatmapLoading.asStateFlow()

    private val _isScannerWeekendClosed = MutableStateFlow(false)
    val isScannerWeekendClosed: StateFlow<Boolean> = _isScannerWeekendClosed.asStateFlow()

    private val _floorFeeds = MutableStateFlow<Map<String, FloorTickerFeed>>(emptyMap())
    val floorFeeds: StateFlow<Map<String, FloorTickerFeed>> = _floorFeeds.asStateFlow()

    private val _floorNews = MutableStateFlow<List<EconomicNewsEvent>>(emptyList())
    val floorNews: StateFlow<List<EconomicNewsEvent>> = _floorNews.asStateFlow()

    private val _isFloorLoading = MutableStateFlow(false)
    val isFloorLoading: StateFlow<Boolean> = _isFloorLoading.asStateFlow()

    private val _newsHunterAlert = MutableStateFlow(
        NewsHunterAlert(
            hasDanger = false,
            matchedKeyword = null,
            headline = "جاري فحص الأخبار العالمية...",
            source = "صياد الأخبار",
            severityArabic = "في وضع المراقبة",
            voiceWarningArabic = ""
        )
    )
    val newsHunterAlert: StateFlow<NewsHunterAlert> = _newsHunterAlert.asStateFlow()

    private val _newsHunterHeadlineInput = MutableStateFlow("")
    val newsHunterHeadlineInput: StateFlow<String> = _newsHunterHeadlineInput.asStateFlow()

    private val _whaleNodes = MutableStateFlow<List<WhaleLiquidityNode3D>>(emptyList())
    val whaleNodes: StateFlow<List<WhaleLiquidityNode3D>> = _whaleNodes.asStateFlow()

    private val _oracleScenario = MutableStateFlow<OracleScenario?>(null)
    val oracleScenario: StateFlow<OracleScenario?> = _oracleScenario.asStateFlow()

    private val _eagleEyeEnabled = MutableStateFlow(false)
    val eagleEyeEnabled: StateFlow<Boolean> = _eagleEyeEnabled.asStateFlow()

    private val _darkPoolZones = MutableStateFlow<List<DarkPoolLiquidityZone>>(emptyList())
    val darkPoolZones: StateFlow<List<DarkPoolLiquidityZone>> = _darkPoolZones.asStateFlow()

    // 3 Deep Market Power Features
    private val _multiDimPrediction = MutableStateFlow<MultiDimensionalPrediction?>(null)
    val multiDimPrediction: StateFlow<MultiDimensionalPrediction?> = _multiDimPrediction.asStateFlow()

    private val _kineticMemoryMatch = MutableStateFlow<KineticMemoryMatch?>(null)
    val kineticMemoryMatch: StateFlow<KineticMemoryMatch?> = _kineticMemoryMatch.asStateFlow()

    private val _smartMoneyPulse = MutableStateFlow<SmartMoneyPulse?>(null)
    val smartMoneyPulse: StateFlow<SmartMoneyPulse?> = _smartMoneyPulse.asStateFlow()

    // Vault auth states
    private val _isVaultUnlocked = MutableStateFlow(false)
    val isVaultUnlocked: StateFlow<Boolean> = _isVaultUnlocked.asStateFlow()

    private val _vaultError = MutableStateFlow<String?>(null)
    val vaultError: StateFlow<String?> = _vaultError.asStateFlow()

    // Dream parameters
    private val _dreamBalanceInput = MutableStateFlow(1000.0)
    val dreamBalanceInput: StateFlow<Double> = _dreamBalanceInput.asStateFlow()

    private val _dreamWinRateInput = MutableStateFlow(68.0)
    val dreamWinRateInput: StateFlow<Double> = _dreamWinRateInput.asStateFlow()

    private val _dreamRiskPercentInput = MutableStateFlow(1.5)
    val dreamRiskPercentInput: StateFlow<Double> = _dreamRiskPercentInput.asStateFlow()

    private val _dreamRiskRewardInput = MutableStateFlow(2.2)
    val dreamRiskRewardInput: StateFlow<Double> = _dreamRiskRewardInput.asStateFlow()

    // Live clock millis for 24h TimeLock countdown
    private val _nowMillis = MutableStateFlow(System.currentTimeMillis())
    val nowMillis: StateFlow<Long> = _nowMillis.asStateFlow()

    // Voice Alerts emitted once per trigger
    private val _voiceAlertEvent = MutableStateFlow<VoiceAlertEvent?>(null)
    val voiceAlertEvent: StateFlow<VoiceAlertEvent?> = _voiceAlertEvent.asStateFlow()

    // 8 Sovereign Beast Features state
    private val _intuitionWarning = MutableStateFlow(IntuitionWarningState())
    val intuitionWarning: StateFlow<IntuitionWarningState> = _intuitionWarning.asStateFlow()

    private val _nightVisionOverride = MutableStateFlow<Boolean?>(null)
    private val _nightVisionState = MutableStateFlow(
        BeastSovereignEngine.evaluateNightVision(currentUtcHour())
    )
    val nightVisionState: StateFlow<NightVisionState> = _nightVisionState.asStateFlow()

    private val _subconsciousRecallReply = MutableStateFlow("")
    val subconsciousRecallReply: StateFlow<String> = _subconsciousRecallReply.asStateFlow()

    private val _vocalStressScore = MutableStateFlow(0)
    private val _isVocalStressDetected = MutableStateFlow(false)

    val selfAwarenessProfile: StateFlow<BeastSelfAwarenessProfile> = _persistedState.map { persisted ->
        BeastSovereignEngine.buildSelfAwarenessProfile(
            apologies = persisted.apologies,
            lessons = persisted.tradingLessons
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = BeastSelfAwarenessProfile()
    )

    val evolutionState: StateFlow<EvolutionState> = _persistedState.map { persisted ->
        persisted.evolutionState
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = EvolutionState()
    )

    val subconsciousMemories: StateFlow<List<SubconsciousMemoryEntry>> = _persistedState.map { persisted ->
        BeastSovereignEngine.pruneOlderThan30Days(persisted.subconsciousMemories)
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = emptyList()
    )

    val dreamProjection: StateFlow<DreamProjectionResult> = combine(
        _dreamBalanceInput,
        _dreamWinRateInput,
        _dreamRiskPercentInput,
        _dreamRiskRewardInput
    ) { bal, wr, risk, rr ->
        analyticsEngine.calculateDreamProjection(
            startingBalanceUsd = bal,
            winRatePercent = wr,
            riskPercent = risk,
            riskReward = rr
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = analyticsEngine.calculateDreamProjection(1000.0, 68.0, 1.5, 2.2)
    )

    val digitalTwinProfile: StateFlow<DigitalTwinProfile> = combine(
        _persistedState,
        _appSettings,
        _vocalStressScore,
        _isVocalStressDetected
    ) { state, settings, vocalScore, vocalStressed ->
        analyticsEngine.buildDigitalTwinProfile(
            winCount = state.winCount,
            lossCount = state.lossCount,
            consecutiveLosses = state.timeLockState.consecutiveLosses,
            riskPercent = settings.riskPercent.toDouble(),
            vocalStressScore = vocalScore,
            isVocalStressDetected = vocalStressed
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = analyticsEngine.buildDigitalTwinProfile(0, 0, 0, 1.0)
    )

    private var lastRecordedSignalSignature = ""
    private var lastRecordedSubconsciousSig = ""
    private var lastHandledSimTradeId: Long = -1L
    private var lastPromptedHalfTradeId: Long = -1L
    private var lastAuto80TradeId: Long = -1L
    private var lastDangerNewsSignature = ""
    private var lastIntuitionWarningSignature = ""
    private var lastWatchmanAnnounced = false
    private var lastStressAnnounced = false
    private val _latestSignalFlow = MutableStateFlow<SignalResult?>(null)
    private var latestPrimarySignal: SignalResult? = null
    private var latestPrimaryCandles: List<Candle> = emptyList()
    private var dreamSeededFromSettings = false

    val royalDecree: StateFlow<RoyalDecreeState> = _latestSignalFlow.map { sig ->
        analyticsEngine.buildRoyalDecree(sig)
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = analyticsEngine.buildRoyalDecree(null)
    )

    val throneWisdom: StateFlow<ThroneWisdom> = combine(
        _persistedState,
        _appSettings,
        _nowMillis,
        _latestSignalFlow
    ) { persisted, settings, now, sig ->
        analyticsEngine.buildBeastThroneWisdom(
            winCount = persisted.winCount,
            lossCount = persisted.lossCount,
            consecutiveLosses = persisted.timeLockState.consecutiveLosses,
            isTimeLocked = persisted.timeLockState.isLocked(now),
            riskPercent = settings.riskPercent.toDouble(),
            monitoredTrades = persisted.monitoredTrades,
            prophecies = persisted.prophecies,
            latestSignal = sig
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = analyticsEngine.buildBeastThroneWisdom(
            winCount = 0,
            lossCount = 0,
            consecutiveLosses = 0,
            isTimeLocked = false,
            riskPercent = 1.0,
            monitoredTrades = emptyList(),
            prophecies = emptyList(),
            latestSignal = null
        )
    )

    init {
        viewModelScope.launch {
            sciFiRepository.stateFlow.collect { state ->
                _persistedState.value = state
            }
        }
        viewModelScope.launch {
            settingsRepository.settingsFlow.collect { settings ->
                _appSettings.value = settings
                if (!dreamSeededFromSettings) {
                    dreamSeededFromSettings = true
                    _dreamBalanceInput.value = settings.accountBalanceUsd.toDouble().coerceAtLeast(100.0)
                    _dreamRiskPercentInput.value = settings.riskPercent.toDouble().coerceIn(0.25, 5.0)
                    _dreamRiskRewardInput.value = settings.targetRiskReward.toDouble().coerceIn(1.2, 4.0)
                }
            }
        }
        viewModelScope.launch {
            while (isActive) {
                val now = System.currentTimeMillis()
                _nowMillis.value = now
                val lock = _persistedState.value.timeLockState
                if (lock.lockedUntilMillis in 1L..now) {
                    sciFiRepository.resetExpiredTimeLock(now)
                }
                delay(1_000L)
            }
        }
        refreshHeatmap()
        scanNewsHunter()
    }

    fun toggleEagleEye() {
        _eagleEyeEnabled.value = !_eagleEyeEnabled.value
    }

    fun setEagleEyeEnabled(enabled: Boolean) {
        _eagleEyeEnabled.value = enabled
    }

    fun onPrimarySignalUpdated(signal: SignalResult, candles: List<Candle>) {
        latestPrimarySignal = signal
        _latestSignalFlow.value = signal
        latestPrimaryCandles = candles

        // 10. The Oracle
        _oracleScenario.value = analyticsEngine.buildOracleScenario(signal)

        // 12. Eagle Eye Dark Pool zones
        _darkPoolZones.value = analyticsEngine.detectDarkPoolLiquidityZones(candles, signal.currentPrice)

        // 1. 3D Whale Map nodes
        _whaleNodes.value = analyticsEngine.buildWhaleLiquidityNodes(
            primarySignal = signal,
            candles = candles,
            heatmapTiles = _heatmapTiles.value
        )

        // Deep Feature 1: Multi-Dimensional Prediction (ETA + Pullback %)
        _multiDimPrediction.value = analyticsEngine.buildMultiDimensionalPrediction(signal, candles)

        // Deep Feature 3: Smart Money Pulse Meter (0-100)
        _smartMoneyPulse.value = analyticsEngine.calculateSmartMoneyPulse(signal, candles)

        // Deep Feature 2: Kinetic Memory (Historical Fractal Compare + Auto Snapshot Storage)
        val storedPatterns = _persistedState.value.kineticPatterns
        _kineticMemoryMatch.value = analyticsEngine.findKineticMemoryMatch(
            candles = candles,
            instrument = signal.instrument,
            storedPatterns = storedPatterns
        )
        val newSnapshot = analyticsEngine.captureHistoricalKineticSnapshot(
            candles = candles,
            instrument = signal.instrument,
            timeframeLabel = signal.timeframe.shortLabel
        )
        if (newSnapshot != null && storedPatterns.none { it.id == newSnapshot.id }) {
            val nextPatterns = (listOf(newSnapshot) + storedPatterns).take(60)
            viewModelScope.launch {
                sciFiRepository.saveKineticPatterns(nextPatterns)
            }
        }

        // 3. Sovereign Intuition (الحدس)
        val intuition = BeastSovereignEngine.evaluateMarketIntuition(
            candles = candles,
            spreadValue = signal.spreadValue,
            typicalSpread = signal.instrument.typicalSpread,
            signal = signal
        )
        _intuitionWarning.value = intuition
        val intuitionSig = "${signal.instrument.symbol}_${intuition.hasWarning}_${intuition.reasonArabic}"
        if (intuition.hasWarning && intuitionSig != lastIntuitionWarningSignature) {
            lastIntuitionWarningSignature = intuitionSig
            emitVoiceAlert(INTUITION_WARNING_ARABIC)
        } else if (!intuition.hasWarning) {
            lastIntuitionWarningSignature = ""
        }

        // 5. Night Vision Watchman Mode
        val nv = BeastSovereignEngine.evaluateNightVision(
            utcHour = currentUtcHour(),
            candles = candles,
            isWatchmanOverrideEnabled = _nightVisionOverride.value
        )
        _nightVisionState.value = nv
        if (nv.signalsSuppressed && !lastWatchmanAnnounced) {
            lastWatchmanAnnounced = true
            emitVoiceAlert(NIGHT_VISION_WATCHMAN_ARABIC)
        } else if (!nv.signalsSuppressed) {
            lastWatchmanAnnounced = false
        }

        // 2. Subconscious Memory (30-day persistence for Signals & Predictions)
        val subSig = "${signal.instrument.symbol}_${signal.timeframe.shortLabel}_${signal.direction.name}_${signal.confidencePercent}_${signal.isBlockedByGatekeepers}"
        if (!signal.isBlockedByGatekeepers && signal.direction != SignalDirection.NEUTRAL && subSig != lastRecordedSubconsciousSig) {
            lastRecordedSubconsciousSig = subSig
            val now = System.currentTimeMillis()
            val fmt = SimpleDateFormat("MM/dd HH:mm", Locale.US).format(Date(now))
            val oracle = _oracleScenario.value
            viewModelScope.launch {
                sciFiRepository.appendSubconsciousMemory(
                    SubconsciousMemoryEntry(
                        id = now,
                        type = SubconsciousMemoryType.SIGNAL,
                        symbol = signal.instrument.symbol,
                        title = "إشارة ${signal.direction.arabicTitle} (${signal.timeframe.shortLabel})",
                        content = "${signal.summaryArabic} • ثقة ${signal.confidencePercent}%",
                        timestampMillis = now,
                        timestampDisplay = fmt
                    ),
                    nowMillis = now
                )
                if (oracle != null) {
                    val dominantLabel = when {
                        oracle.upProbabilityPercent >= oracle.downProbabilityPercent &&
                            oracle.upProbabilityPercent >= oracle.choppyProbabilityPercent -> "صعود قوي"
                        oracle.downProbabilityPercent >= oracle.upProbabilityPercent &&
                            oracle.downProbabilityPercent >= oracle.choppyProbabilityPercent -> "هبوط قوي"
                        else -> "تذبذب جانبي"
                    }
                    sciFiRepository.appendSubconsciousMemory(
                        SubconsciousMemoryEntry(
                            id = now + 1L,
                            type = SubconsciousMemoryType.PREDICTION,
                            symbol = signal.instrument.symbol,
                            title = "تنبؤ البصيرة: $dominantLabel",
                            content = "صعود ${oracle.upProbabilityPercent}% • هبوط ${oracle.downProbabilityPercent}% • تذبذب ${oracle.choppyProbabilityPercent}%",
                            timestampMillis = now + 1L,
                            timestampDisplay = fmt
                        ),
                        nowMillis = now + 1L
                    )
                }
            }
        }

        // 4. Prophecy Log: append new actionable prediction (up to 100) & evaluate existing PENDING ones
        val prevProphecies = _persistedState.value.prophecies
        val updatedProphecies = prevProphecies.map { p ->
            if (p.symbol.equals(signal.instrument.symbol, ignoreCase = true)) {
                analyticsEngine.evaluateProphecyWithLivePrice(p, signal.currentPrice)
            } else {
                p
            }
        }.toMutableList()

        // 1. Self-Awareness: If a previously PENDING prophecy transitioned to MISSED, Beast apologizes to The King
        val newlyMissed = updatedProphecies.filter { next ->
            next.status == ProphecyStatus.MISSED &&
                prevProphecies.any { old -> old.id == next.id && old.status == ProphecyStatus.PENDING }
        }
        newlyMissed.forEach { missed ->
            val lesson = AutonomousAgentEngine.analyzeLossLesson(
                symbol = missed.symbol,
                contractType = if (missed.direction == SignalDirection.BEARISH) "PUT" else "CALL",
                pnlUsd = -10.0,
                entryPrice = missed.entryPrice,
                candles = candles,
                newsAlert = _newsHunterAlert.value
            )
            val apology = BeastSovereignEngine.createMistakeApology(missed.symbol, lesson)
            viewModelScope.launch {
                sciFiRepository.prependTradingLesson(lesson)
                sciFiRepository.prependApology(apology)
                sciFiRepository.appendSubconsciousMemory(
                    SubconsciousMemoryEntry(
                        id = apology.id,
                        type = SubconsciousMemoryType.APOLOGY,
                        symbol = missed.symbol,
                        title = "اعتذار وتعلّم من نبوءة ${missed.symbol}",
                        content = apology.apologyArabic,
                        timestampMillis = apology.id,
                        timestampDisplay = apology.timestampDisplay
                    )
                )
            }
            emitVoiceAlert(apology.apologyArabic)
        }

        val sigSignature = "${signal.instrument.symbol}_${signal.timeframe.shortLabel}_${signal.direction.name}_${signal.confidencePercent}"
        var prophecyChanged = updatedProphecies != prevProphecies
        if (!signal.isBlockedByGatekeepers && signal.direction != SignalDirection.NEUTRAL && sigSignature != lastRecordedSignalSignature) {
            lastRecordedSignalSignature = sigSignature
            val fmt = SimpleDateFormat("MM/dd HH:mm", Locale.US)
            val newEntry = ProphecyEntry(
                id = System.currentTimeMillis(),
                symbol = signal.instrument.symbol,
                timeframeLabel = signal.timeframe.shortLabel,
                direction = signal.direction,
                confidencePercent = signal.confidencePercent,
                entryPrice = signal.entryPrice,
                takeProfit = signal.takeProfit,
                stopLoss = signal.stopLoss,
                decimals = signal.instrument.decimals,
                timestampDisplay = fmt.format(Date()),
                status = ProphecyStatus.PENDING
            )
            updatedProphecies.add(0, newEntry)
            prophecyChanged = true
        }
        if (prophecyChanged) {
            viewModelScope.launch {
                sciFiRepository.saveProphecies(updatedProphecies.take(100))
            }
        }

        // 3. The All-Seeing Eye: inspect open trades for reversal against the user
        val currentTrades = _persistedState.value.monitoredTrades
        if (currentTrades.isNotEmpty()) {
            var triggeredReversal = false
            val evaluated = currentTrades.map { trade ->
                val next = analyticsEngine.evaluateMonitoredTradeReversal(trade, signal)
                if (!trade.isReversingAgainstUser && next.isReversingAgainstUser) {
                    triggeredReversal = true
                }
                next
            }
            if (evaluated != currentTrades) {
                viewModelScope.launch {
                    sciFiRepository.saveMonitoredTrades(evaluated)
                }
            }
            if (triggeredReversal) {
                emitVoiceAlert("بيست ينبهك: السوق بدأ يقلب ضدك، اخرج الآن!")
            }
        }
    }

    fun onSimulatedTradeUpdated(trade: SimulatedTrade?) {
        if (trade == null) return

        // 7. Profit Lock voice prompts while trade is still OPEN (50% target)
        if (trade.status == SimulatedTradeStatus.OPEN) {
            if (trade.progressToTargetPercent >= 50 &&
                !trade.promptedHalfClose &&
                !trade.halfClosed &&
                trade.id != lastPromptedHalfTradeId
            ) {
                lastPromptedHalfTradeId = trade.id
                emitVoiceAlert(PROFIT_LOCK_ASK_HALF_ARABIC)
            }
            return
        }

        if (trade.id == lastHandledSimTradeId) return
        lastHandledSimTradeId = trade.id

        val isWin = trade.status == SimulatedTradeStatus.HIT_TARGET
        recordCompletedTradeOutcome(isWin)

        if (trade.closedAt80Auto && trade.id != lastAuto80TradeId) {
            lastAuto80TradeId = trade.id
            emitVoiceAlert(PROFIT_LOCK_80_AUTO_ARABIC)
        }

        // 4. Evolution: adapt strategy automatically on EVERY trade (win or loss)
        val sig = latestPrimarySignal
        val tfLabel = sig?.timeframe?.shortLabel ?: "15m"
        viewModelScope.launch {
            sciFiRepository.evolveFromCompletedTrade(
                isWin = isWin,
                timeframeLabel = tfLabel,
                adxAtEntry = sig?.indicators?.adx14,
                confidenceAtEntry = sig?.confidencePercent
            )
        }

        if (!isWin) {
            val contractType = if (trade.direction == SignalDirection.BEARISH) "PUT" else "CALL"
            val lesson = AutonomousAgentEngine.analyzeLossLesson(
                symbol = trade.symbol,
                contractType = contractType,
                pnlUsd = trade.pnlUsd,
                entryPrice = trade.entryPrice,
                candles = latestPrimaryCandles,
                newsAlert = _newsHunterAlert.value
            )
            val apology = BeastSovereignEngine.createMistakeApology(trade.symbol, lesson)
            viewModelScope.launch {
                sciFiRepository.prependTradingLesson(lesson)
                sciFiRepository.prependApology(apology)
                sciFiRepository.appendSubconsciousMemory(
                    SubconsciousMemoryEntry(
                        id = apology.id,
                        type = SubconsciousMemoryType.APOLOGY,
                        symbol = trade.symbol,
                        title = "اعتذار وتعلّم من ${trade.symbol}",
                        content = apology.apologyArabic,
                        timestampMillis = apology.id,
                        timestampDisplay = apology.timestampDisplay
                    )
                )
            }
            emitVoiceAlert(apology.apologyArabic)
        }
    }

    fun searchSubconsciousMemory(query: String): String {
        val reply = BeastSovereignEngine.formatSubconsciousRecallReply(
            query = query,
            entries = _persistedState.value.subconsciousMemories
        )
        _subconsciousRecallReply.value = reply
        return reply
    }

    fun setNightVisionOverride(forceActive: Boolean?) {
        _nightVisionOverride.value = forceActive
        _nightVisionState.value = BeastSovereignEngine.evaluateNightVision(
            utcHour = currentUtcHour(),
            candles = latestPrimaryCandles,
            isWatchmanOverrideEnabled = forceActive
        )
    }

    fun updateVocalStressScore(score: Int, isStressed: Boolean) {
        _vocalStressScore.value = score.coerceIn(0, 100)
        _isVocalStressDetected.value = isStressed
        val clamped = score.coerceIn(0, 100)
        val shouldWarn = isStressed || clamped >= 68
        if (shouldWarn && !lastStressAnnounced) {
            lastStressAnnounced = true
            emitVoiceAlert(DIGITAL_TWIN_STRESS_STOP_ARABIC)
        } else if (!shouldWarn) {
            lastStressAnnounced = false
        }
    }

    private fun currentUtcHour(): Int {
        val cal = java.util.Calendar.getInstance(java.util.TimeZone.getTimeZone("UTC"))
        return cal.get(java.util.Calendar.HOUR_OF_DAY)
    }

    fun recordCompletedTradeOutcome(isWin: Boolean) {
        viewModelScope.launch {
            val nextLock = sciFiRepository.recordTradeOutcome(isWin)
            if (nextLock.isLocked()) {
                emitVoiceAlert("بيست يحميك: خذ استراحة، السوق لا يهرب")
            }
        }
    }

    fun addMonitoredTrade(
        symbol: String,
        direction: SignalDirection,
        entryPrice: Double,
        stopLoss: Double?,
        lotSize: Double
    ) {
        val newTrade = MonitoredOpenTrade(
            id = System.currentTimeMillis(),
            symbol = symbol,
            direction = direction,
            entryPrice = entryPrice,
            stopLoss = stopLoss,
            lotSize = lotSize.coerceAtLeast(0.01)
        )
        val evaluated = latestPrimarySignal?.let { sig ->
            analyticsEngine.evaluateMonitoredTradeReversal(newTrade, sig)
        } ?: newTrade

        if (evaluated.isReversingAgainstUser) {
            emitVoiceAlert("بيست ينبهك: السوق بدأ يقلب ضدك، اخرج الآن!")
        }

        val updated = listOf(evaluated) + _persistedState.value.monitoredTrades
        viewModelScope.launch {
            sciFiRepository.saveMonitoredTrades(updated.take(15))
        }
    }

    fun removeMonitoredTrade(id: Long) {
        val updated = _persistedState.value.monitoredTrades.filterNot { it.id == id }
        viewModelScope.launch {
            sciFiRepository.saveMonitoredTrades(updated)
        }
    }

    fun refreshHeatmap() {
        if (_isHeatmapLoading.value) return
        _isHeatmapLoading.value = true
        _isScannerWeekendClosed.value = false
        val settings = _appSettings.value
        val targetSymbols = listOf(
            "XAU/USD", "XAG/USD", "EUR/USD", "GBP/USD",
            "USD/JPY", "USD/CHF", "AUD/USD", "BTC/USD", "ETH/USD", "US30"
        )
        viewModelScope.launch {
            try {
                val tiles = coroutineScope {
                    targetSymbols.map { sym ->
                        async {
                            val inst = InstrumentCatalog.findBySymbol(sym)
                            val res = marketDataRepository.fetchCandles(
                                instrument = inst,
                                timeframe = Timeframe.H1,
                                provider = settings.dataProvider,
                                twelveDataApiKey = settings.twelveDataApiKey,
                                derivAppId = settings.derivAppId,
                                derivApiToken = settings.derivApiToken,
                                preferFreeFeed = settings.preferFreeLiveFeed
                            )
                            val candles = res.getOrNull()?.candles.orEmpty()
                            if (candles.size < 30) {
                                null
                            } else {
                                val evaluated = indicatorEngine.analyze(
                                    instrument = inst,
                                    timeframe = Timeframe.H1,
                                    candles = candles,
                                    targetRiskReward = settings.targetRiskReward.toDouble(),
                                    atrStopMultiplier = settings.atrStopMultiplier.toDouble(),
                                    botContext = BotBrainContext(
                                        multiTimeframeCandles = mapOf(Timeframe.H1 to candles)
                                    )
                                )
                                if (evaluated.isBlockedByGatekeepers) {
                                    null
                                } else {
                                    analyticsEngine.buildHeatmapTile(inst, candles)?.copy(
                                        gatekeeperPassedCount = evaluated.safetyPassedCount,
                                        isMediumRisk = evaluated.gatekeeperStatus == GatekeeperStatus.MEDIUM_RISK ||
                                            evaluated.gatekeeperStatus == GatekeeperStatus.WARNING
                                    )
                                }
                            }
                        }
                    }.awaitAll().filterNotNull()
                }
                _heatmapTiles.value = tiles
                if (tiles.isNotEmpty()) {
                    _whaleNodes.value = analyticsEngine.buildWhaleLiquidityNodes(
                        primarySignal = latestPrimarySignal,
                        candles = latestPrimaryCandles,
                        heatmapTiles = tiles
                    )
                }
            } finally {
                _isHeatmapLoading.value = false
            }
        }
    }

    fun refreshTradingFloor() {
        if (_isFloorLoading.value) return
        _isFloorLoading.value = true
        val settings = _appSettings.value
        val floorSymbols = listOf("XAU/USD", "EUR/USD", "BTC/USD")
        viewModelScope.launch {
            try {
                val feeds = coroutineScope {
                    val tickerJobs = floorSymbols.map { sym ->
                        async {
                            val inst = InstrumentCatalog.findBySymbol(sym)
                            val res = marketDataRepository.fetchCandles(
                                instrument = inst,
                                timeframe = Timeframe.M15,
                                provider = settings.dataProvider,
                                twelveDataApiKey = settings.twelveDataApiKey,
                                derivAppId = settings.derivAppId,
                                derivApiToken = settings.derivApiToken,
                                preferFreeFeed = settings.preferFreeLiveFeed
                            )
                            val candles = res.getOrNull()?.candles.orEmpty()
                            if (candles.size >= 2) {
                                val last = candles.last().close
                                val prev = candles[candles.size - 2].close
                                val chg = if (prev != 0.0) ((last - prev) / prev) * 100.0 else 0.0
                                val tile = analyticsEngine.buildHeatmapTile(inst, candles)
                                sym to FloorTickerFeed(
                                    symbol = inst.symbol,
                                    arabicName = inst.arabicName,
                                    price = last,
                                    decimals = inst.decimals,
                                    changePct = chg,
                                    candles = candles.takeLast(28),
                                    trendArabic = tile?.signalLabelArabic ?: "مستقر"
                                )
                            } else {
                                null
                            }
                        }
                    }
                    val newsJob = async { newsRepository.getUpcomingEvents() }
                    val mapResult = tickerJobs.awaitAll().filterNotNull().toMap()
                    val eventsResult = newsJob.await()
                    mapResult to eventsResult
                }
                if (feeds.first.isNotEmpty()) {
                    _floorFeeds.value = feeds.first
                }
                _floorNews.value = feeds.second
            } finally {
                _isFloorLoading.value = false
            }
        }
    }

    fun onNewsHunterInputChanged(value: String) {
        _newsHunterHeadlineInput.value = value
    }

    fun scanNewsHunter(customHeadline: String = _newsHunterHeadlineInput.value) {
        viewModelScope.launch {
            val events = newsRepository.getUpcomingEvents()
            _floorNews.value = events
            val alert = analyticsEngine.scanNewsForDanger(events, customHeadline)
            _newsHunterAlert.value = alert
            if (alert.hasDanger) {
                val sig = "${alert.matchedKeyword}_${alert.headline}"
                if (sig != lastDangerNewsSignature || customHeadline.isNotBlank()) {
                    lastDangerNewsSignature = sig
                    val spoken = alert.informantVoiceWarningArabic.ifBlank { alert.voiceWarningArabic }
                    emitVoiceAlert(spoken)
                }
            }
        }
    }

    // Vault methods
    fun createVaultPin(pin: String) {
        if (pin.trim().length < 4) {
            _vaultError.value = "يرجى إدخال رمز سري من 4 خانات على الأقل."
            return
        }
        viewModelScope.launch {
            sciFiRepository.setVaultPin(pin)
            _vaultError.value = null
            _isVaultUnlocked.value = true
        }
    }

    fun unlockVault(pin: String) {
        viewModelScope.launch {
            val ok = sciFiRepository.verifyVaultPin(pin)
            if (ok) {
                _vaultError.value = null
                _isVaultUnlocked.value = true
            } else {
                _vaultError.value = "الرمز السري غير صحيح. حاول مرة أخرى."
            }
        }
    }

    fun lockVault() {
        _isVaultUnlocked.value = false
        _vaultError.value = null
    }

    fun saveEntryToVault(
        title: String,
        symbol: String,
        direction: SignalDirection,
        entryPrice: Double,
        exitPrice: Double,
        profitUsd: Double,
        note: String
    ) {
        val fmt = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US)
        val entry = VaultEntry(
            id = System.currentTimeMillis(),
            title = title.ifBlank { "صفقة رابحة محفوظة" },
            symbol = symbol.ifBlank { "XAU/USD" },
            direction = direction,
            entryPrice = entryPrice,
            exitPrice = exitPrice,
            profitUsd = profitUsd,
            note = note,
            savedDateLabel = fmt.format(Date())
        )
        val next = listOf(entry) + _persistedState.value.vaultEntries
        viewModelScope.launch {
            sciFiRepository.saveVaultEntries(next.take(40))
        }
    }

    fun saveProphecyToVault(prophecy: ProphecyEntry) {
        val note = "نبوءة BEAST بنسبة ثقة ${prophecy.confidencePercent}% على فريم ${prophecy.timeframeLabel} (${prophecy.status.arabicLabel})"
        saveEntryToVault(
            title = "نبوءة ${prophecy.symbol}",
            symbol = prophecy.symbol,
            direction = prophecy.direction,
            entryPrice = prophecy.entryPrice,
            exitPrice = prophecy.takeProfit,
            profitUsd = 0.0,
            note = note
        )
    }

    fun deleteVaultEntry(id: Long) {
        val next = _persistedState.value.vaultEntries.filterNot { it.id == id }
        viewModelScope.launch {
            sciFiRepository.saveVaultEntries(next)
        }
    }

    // Dream controls
    fun updateDreamBalance(value: Double) {
        _dreamBalanceInput.value = value.coerceIn(50.0, 250_000.0)
    }

    fun updateDreamWinRate(value: Double) {
        _dreamWinRateInput.value = value.coerceIn(30.0, 88.0)
    }

    fun updateDreamRiskPercent(value: Double) {
        _dreamRiskPercentInput.value = value.coerceIn(0.25, 5.0)
    }

    fun updateDreamRiskReward(value: Double) {
        _dreamRiskRewardInput.value = value.coerceIn(1.2, 4.0)
    }

    fun getProphecyAccuracyPercent(): Int {
        val resolved = _persistedState.value.prophecies.filter { it.status != ProphecyStatus.PENDING }
        if (resolved.isEmpty()) return 0
        val wins = resolved.count { it.status == ProphecyStatus.CORRECT }
        return ((wins.toDouble() / resolved.size.toDouble()) * 100.0).toInt()
    }

    private fun emitVoiceAlert(message: String) {
        if (message.isBlank()) return
        _voiceAlertEvent.value = VoiceAlertEvent(
            id = System.currentTimeMillis(),
            messageArabic = message
        )
    }

    class Factory(
        private val marketDataRepository: MarketDataRepository,
        private val newsRepository: NewsRepository,
        private val settingsRepository: SettingsRepository,
        private val sciFiRepository: SciFiPlatformRepository,
        private val analyticsEngine: SciFiAnalyticsEngine
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return SciFiViewModel(
                marketDataRepository = marketDataRepository,
                newsRepository = newsRepository,
                settingsRepository = settingsRepository,
                sciFiRepository = sciFiRepository,
                analyticsEngine = analyticsEngine
            ) as T
        }
    }
}
