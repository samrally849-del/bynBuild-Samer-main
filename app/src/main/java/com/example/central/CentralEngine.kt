package com.example.central

import com.example.data.local.AnalysisSnapshotEntity
import com.example.data.local.AppSettings
import com.example.data.local.BotAgentType
import com.example.data.local.BotTradeEntity
import com.example.data.local.BotTradeRepository
import com.example.data.local.BotTradeStatus
import com.example.data.local.CentralEngineRepository
import com.example.data.local.FilterWeightEntity
import com.example.data.local.HiveMindDecisionEntity
import com.example.data.remote.BackendSignalAnalysis
import com.example.data.remote.BotSignalBackendService
import com.example.data.remote.DerivApiClient
import com.example.domain.BotSymbolCatalog
import com.example.domain.HiveMindEngine
import com.example.domain.InsideCandleEngine
import com.example.domain.TechnicalIndicatorEngine
import com.example.model.Candle
import com.example.model.GatekeeperStatus
import com.example.model.InsideCandleAnalysis
import com.example.model.NewsShieldState
import com.example.model.SafetyFilterResult
import com.example.model.SignalDirection
import com.example.model.SignalQuality
import com.example.model.SignalResult
import com.example.model.Timeframe
import com.example.model.TradingInstrument
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.Locale
import kotlin.math.roundToInt

/**
 * المحرك المركزي (Central Engine) + العقل الجمعي (Hive Mind) + تشريح الشمعة:
 * العمود الفقري ومصدر القرار الوحيد للتطبيق:
 * 1. Data Layer (Deriv / TwelveData -> SQLite)
 * 2. Analysis Layer (Indicators + Inside Candle Analysis + 4 Boosters -> SQLite)
 * 3. Decision Layer (10-Agent Hive Mind Consensus + Candle Score > 80 -> BUY / SELL / WAIT)
 * 4. Execution Layer (Auto Deriv Execution ONLY when Hive Mind decides BUY/SELL & Candle Score > 80)
 * 5. Learning Layer (Post-trade SQLite filter weight evolution)
 * 6. Security Layer (Face ID, Voiceprint, AES-256, FLAG_SECURE status & gating)
 */
class CentralEngine(
    private val botSignalBackendService: BotSignalBackendService,
    private val centralRepository: CentralEngineRepository,
    private val derivApiClient: DerivApiClient,
    private val botTradeRepository: BotTradeRepository,
    private val indicatorEngine: TechnicalIndicatorEngine,
    private val hiveMindEngine: HiveMindEngine = HiveMindEngine(indicatorEngine)
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val _snapshot = MutableStateFlow(CentralEngineSnapshot())
    val snapshot: StateFlow<CentralEngineSnapshot> = _snapshot.asStateFlow()

    init {
        scope.launch {
            centralRepository.ensureDefaultFilterWeights()
            combine(
                centralRepository.totalCandlesCount,
                centralRepository.analysisCount,
                centralRepository.filterWeights,
                centralRepository.recentAnalyses
            ) { candleCount, analysisCount, weights, recent ->
                Triple(candleCount to analysisCount, weights, recent)
            }.collectLatest { (counts, weights, recent) ->
                val avgWeight = if (weights.isNotEmpty()) {
                    weights.map { it.weight }.average()
                } else 1.0
                val learnedTrades = weights.maxOfOrNull { it.winsCount + it.lossesCount } ?: 0
                _snapshot.update { cur ->
                    cur.copy(
                        storedCandlesCount = counts.first,
                        analysisStoredCount = counts.second,
                        filterWeights = weights,
                        recentAnalyses = recent,
                        averageFilterWeight = ((avgWeight * 100.0).roundToInt()) / 100.0,
                        totalLearnedTrades = maxOf(cur.totalLearnedTrades, learnedTrades)
                    )
                }
            }
        }
    }

    /**
     * Executes Layers 1 -> 2 -> Hive Mind Decision (-> 4 if auto-execution enabled) sequentially and persists state in SQLite.
     */
    suspend fun runFullLiveCycle(
        instrument: TradingInstrument,
        timeframe: Timeframe,
        settings: AppSettings,
        allowAutoExecute: Boolean = false,
        newsShield: NewsShieldState? = null,
        utcHourOverride: Int? = null,
        elapsedSecondsOverride: Double? = null
    ): Result<CentralPipelineResult> {
        _snapshot.update {
            it.copy(
                isRunningCycle = true,
                activeSymbol = instrument.symbol,
                activeTimeframe = timeframe
            )
        }

        return try {
            val weightEntities = centralRepository.ensureDefaultFilterWeights()
            val weightMap = weightEntities.associate { it.filterId to it.weight }
            val recentAnalyses = centralRepository.getRecentAnalysesOnce(25)

            val backendRes = botSignalBackendService.analyzeLiveSignal(
                instrument = instrument,
                timeframe = timeframe,
                provider = settings.dataProvider,
                twelveDataApiKey = settings.twelveDataApiKey,
                derivAppId = settings.derivAppId,
                derivApiToken = settings.derivApiToken,
                preferFreeFeed = settings.preferFreeLiveFeed,
                targetRiskReward = settings.targetRiskReward.toDouble(),
                atrStopMultiplier = settings.atrStopMultiplier.toDouble(),
                filterWeights = weightMap
            )

            val analysis: BackendSignalAnalysis = backendRes.getOrElse { err ->
                _snapshot.update {
                    it.copy(
                        isRunningCycle = false,
                        decisionSummaryArabic = "تعذر تحديث طبقة البيانات: ${err.localizedMessage ?: "خطأ شبكة"}"
                    )
                }
                return Result.failure(err)
            }

            centralRepository.saveCandles(instrument.symbol, timeframe.shortLabel, analysis.candles)
            analysis.multiTimeframeCandles.forEach { (tf, tfCandles) ->
                if (tfCandles.isNotEmpty()) {
                    centralRepository.saveCandles(instrument.symbol, tf.shortLabel, tfCandles)
                }
            }

            val insideCandle = InsideCandleEngine.analyze(
                candles = analysis.candles,
                timeframe = timeframe,
                elapsedSecondsOverride = elapsedSecondsOverride
            )
            val hiveReport = hiveMindEngine.evaluate(
                signal = analysis.signal,
                candles = analysis.candles,
                insideCandle = insideCandle,
                newsShield = newsShield,
                recentAnalyses = recentAnalyses,
                filterWeights = weightEntities,
                utcHourOverride = utcHourOverride,
                enforceCandleControlGate = true
            )

            val sovereignSignal = applyHiveMindAsSoleTruth(
                signal = analysis.signal,
                insideCandle = insideCandle,
                hiveReport = hiveReport
            )
            val decision = hiveReport.decision
            val decisionReason = hiveReport.decisionReasonArabic

            persistAnalysisSnapshot(sovereignSignal, decision, decisionReason)
            persistHiveMindDecision(timeframe.shortLabel, hiveReport)

            val executionOutcome = if (allowAutoExecute &&
                _snapshot.value.autoExecutionEnabled &&
                (decision == CentralDecision.BUY || decision == CentralDecision.SELL)
            ) {
                executeDecisionOnDeriv(
                    decision = decision,
                    signal = sovereignSignal,
                    settings = settings
                )
            } else {
                null
            }

            val multiTfReady = listOf(Timeframe.M5, Timeframe.M15, Timeframe.H1)
                .count { tf -> (analysis.multiTimeframeCandles[tf]?.size ?: 0) >= 10 || tf == timeframe }

            _snapshot.update { cur ->
                cur.copy(
                    isRunningCycle = false,
                    activeSymbol = instrument.symbol,
                    activeTimeframe = timeframe,
                    dataSourceBadge = sovereignSignal.sourceBadge,
                    lastDataFetchMillis = System.currentTimeMillis(),
                    multiTimeframeReadyCount = multiTfReady,
                    latestSignal = sovereignSignal,
                    candles = analysis.candles,
                    confidenceBreakdown = sovereignSignal.confidenceBreakdown,
                    insideCandleAnalysis = insideCandle,
                    hiveMindReport = hiveReport,
                    decision = decision,
                    passedFiltersCount = sovereignSignal.safetyPassedCount,
                    totalFiltersCount = sovereignSignal.safetyFilters.size.coerceAtLeast(8),
                    weightedConfidencePercent = sovereignSignal.confidencePercent,
                    filterEvaluations = sovereignSignal.safetyFilters,
                    decisionSummaryArabic = decisionReason,
                    lastExecutionOutcome = executionOutcome ?: cur.lastExecutionOutcome,
                    totalExecutedCount = cur.totalExecutedCount + if (executionOutcome?.executed == true) 1 else 0
                )
            }

            Result.success(
                CentralPipelineResult(
                    signal = sovereignSignal,
                    candles = analysis.candles,
                    decision = decision,
                    weightedConfidencePercent = sovereignSignal.confidencePercent,
                    brokerReferencePrice = analysis.brokerReferencePrice,
                    reversalWarningsCount = analysis.reversalWarningsCount,
                    executionOutcome = executionOutcome,
                    insideCandleAnalysis = insideCandle,
                    hiveMindReport = hiveReport
                )
            )
        } catch (t: Throwable) {
            _snapshot.update { it.copy(isRunningCycle = false) }
            if (t is kotlinx.coroutines.CancellationException) throw t
            Result.failure(t)
        }
    }

    /**
     * Manual Price Analysis routed cleanly through the Central Engine & Hive Mind pipeline (Sole Truth + SQLite).
     */
    suspend fun runManualPriceCycle(
        instrument: TradingInstrument,
        timeframe: Timeframe,
        manualPrice: Double,
        optionalHigh: Double?,
        optionalLow: Double?,
        optionalPrevClose: Double?,
        baseCandles: List<Candle>,
        settings: AppSettings,
        newsShield: NewsShieldState? = null,
        utcHourOverride: Int? = null,
        elapsedSecondsOverride: Double? = null
    ): CentralPipelineResult {
        val effectiveBase = if (baseCandles.size >= 30) {
            baseCandles
        } else {
            centralRepository.loadCachedCandles(instrument.symbol, timeframe.shortLabel)
        }
        val weightEntities = centralRepository.ensureDefaultFilterWeights()
        val weightMap = weightEntities.associate { it.filterId to it.weight }
        val recentAnalyses = centralRepository.getRecentAnalysesOnce(25)

        val analysis = botSignalBackendService.analyzeManualSignal(
            instrument = instrument,
            timeframe = timeframe,
            manualPrice = manualPrice,
            optionalHigh = optionalHigh,
            optionalLow = optionalLow,
            optionalPrevClose = optionalPrevClose,
            baseCandles = effectiveBase,
            provider = settings.dataProvider,
            derivAppId = settings.derivAppId,
            derivApiToken = settings.derivApiToken,
            targetRiskReward = settings.targetRiskReward.toDouble(),
            atrStopMultiplier = settings.atrStopMultiplier.toDouble(),
            filterWeights = weightMap
        )

        val insideCandle = if (analysis.candles.isNotEmpty()) {
            InsideCandleEngine.analyze(
                candles = analysis.candles,
                timeframe = timeframe,
                elapsedSecondsOverride = elapsedSecondsOverride
            )
        } else {
            analysis.signal.insideCandle
        }

        val hiveReport = hiveMindEngine.evaluate(
            signal = analysis.signal,
            candles = analysis.candles,
            insideCandle = insideCandle,
            newsShield = newsShield,
            recentAnalyses = recentAnalyses,
            filterWeights = weightEntities,
            utcHourOverride = utcHourOverride,
            enforceCandleControlGate = true
        )

        val sovereignSignal = applyHiveMindAsSoleTruth(
            signal = analysis.signal,
            insideCandle = insideCandle,
            hiveReport = hiveReport
        )
        val decision = hiveReport.decision
        val decisionReason = hiveReport.decisionReasonArabic

        persistAnalysisSnapshot(sovereignSignal, decision, decisionReason)
        persistHiveMindDecision(timeframe.shortLabel, hiveReport)

        _snapshot.update { cur ->
            cur.copy(
                activeSymbol = instrument.symbol,
                activeTimeframe = timeframe,
                dataSourceBadge = sovereignSignal.sourceBadge,
                lastDataFetchMillis = System.currentTimeMillis(),
                latestSignal = sovereignSignal,
                candles = analysis.candles,
                confidenceBreakdown = sovereignSignal.confidenceBreakdown,
                insideCandleAnalysis = insideCandle,
                hiveMindReport = hiveReport,
                decision = decision,
                passedFiltersCount = sovereignSignal.safetyPassedCount,
                totalFiltersCount = sovereignSignal.safetyFilters.size.coerceAtLeast(8),
                weightedConfidencePercent = sovereignSignal.confidencePercent,
                filterEvaluations = sovereignSignal.safetyFilters,
                decisionSummaryArabic = decisionReason
            )
        }

        return CentralPipelineResult(
            signal = sovereignSignal,
            candles = analysis.candles,
            decision = decision,
            weightedConfidencePercent = sovereignSignal.confidencePercent,
            reversalWarningsCount = analysis.reversalWarningsCount,
            insideCandleAnalysis = insideCandle,
            hiveMindReport = hiveReport
        )
    }

    /**
     * Evaluates external candle batches (such as Multi-Agent Deriv Bots) using Hive Mind + Inside Candle Control
     * so all trading bots strictly obey the Hive Mind as sole source of truth.
     */
    suspend fun evaluateHiveMindForExternalCandles(
        instrument: TradingInstrument,
        timeframe: Timeframe,
        candles: List<Candle>,
        newsShield: NewsShieldState? = null
    ): HiveMindReport {
        val weightEntities = centralRepository.ensureDefaultFilterWeights()
        val weightMap = weightEntities.associate { it.filterId to it.weight }
        val recentAnalyses = centralRepository.getRecentAnalysesOnce(25)

        val signal = indicatorEngine.analyze(
            instrument = instrument,
            timeframe = timeframe,
            candles = candles,
            sourceBadge = "DERIV-BOT",
            botContext = com.example.domain.BotBrainContext(filterWeights = weightMap)
        )
        val insideCandle = InsideCandleEngine.analyze(candles = candles, timeframe = timeframe)
        val report = hiveMindEngine.evaluate(
            signal = signal,
            candles = candles,
            insideCandle = insideCandle,
            newsShield = newsShield,
            recentAnalyses = recentAnalyses,
            filterWeights = weightEntities,
            enforceCandleControlGate = true
        )
        persistHiveMindDecision(timeframe.shortLabel, report)
        return report
    }

    /**
     * Layer 3 pure decision logic (BUY / SELL / WAIT):
     * Hive Mind is the ONLY source of truth when attached; otherwise resolves safely via 8 filters + Candle Score > 80.
     */
    fun resolveDecision(
        signal: SignalResult,
        filterWeights: Map<Int, Double> = emptyMap()
    ): CentralDecision {
        signal.hiveMind?.let { return it.decision }
        signal.insideCandle?.let { if (!it.passesCandleControlGate) return CentralDecision.WAIT }

        if (signal.isWeekendClosed || signal.isBlockedByGatekeepers) return CentralDecision.WAIT
        if (signal.direction == SignalDirection.NEUTRAL) return CentralDecision.WAIT

        val totalWeight = signal.safetyFilters.sumOf { filterWeights[it.id] ?: 1.0 }.coerceAtLeast(1.0)
        val passedWeight = signal.safetyFilters.filter { it.passed }.sumOf { filterWeights[it.id] ?: 1.0 }
        val weightedPassRatio = passedWeight / totalWeight

        if (weightedPassRatio < 0.58 || signal.confidencePercent < 62) {
            return CentralDecision.WAIT
        }
        return when (signal.direction) {
            SignalDirection.BULLISH -> CentralDecision.BUY
            SignalDirection.BEARISH -> CentralDecision.SELL
            SignalDirection.NEUTRAL -> CentralDecision.WAIT
        }
    }

    /**
     * Applies Hive Mind verdict & Inside Candle Analysis to SignalResult so there is a single source of truth
     * across SignalEngineScreen, AgentRoomScreen, Beast Voice, and Execution.
     */
    fun applyHiveMindAsSoleTruth(
        signal: SignalResult,
        insideCandle: InsideCandleAnalysis?,
        hiveReport: HiveMindReport
    ): SignalResult {
        val sovereignDirection = when (hiveReport.decision) {
            CentralDecision.BUY -> SignalDirection.BULLISH
            CentralDecision.SELL -> SignalDirection.BEARISH
            CentralDecision.WAIT -> SignalDirection.NEUTRAL
        }
        val sovereignGateStatus = when {
            hiveReport.decision == CentralDecision.WAIT -> GatekeeperStatus.BLOCKED
            signal.gatekeeperStatus == GatekeeperStatus.BLOCKED -> GatekeeperStatus.CLEAN_PASS
            else -> signal.gatekeeperStatus
        }
        val sovereignQuality = when {
            hiveReport.decision == CentralDecision.WAIT -> SignalQuality.WAIT_RANGE
            hiveReport.confidencePercent >= 85 -> SignalQuality.HIGH_PROBABILITY
            else -> SignalQuality.MODERATE
        }
        val updatedBreakdown = signal.confidenceBreakdown.copy(
            finalConfidencePercent = hiveReport.confidencePercent
        )
        return signal.copy(
            direction = sovereignDirection,
            confidencePercent = hiveReport.confidencePercent,
            quality = sovereignQuality,
            gatekeeperStatus = sovereignGateStatus,
            summaryArabic = hiveReport.decisionReasonArabic,
            strongForecastArabic = insideCandle?.predictionHeadlineArabic ?: signal.strongForecastArabic,
            confidenceBreakdown = updatedBreakdown,
            insideCandle = insideCandle ?: signal.insideCandle,
            hiveMind = hiveReport
        )
    }

    /**
     * Layer 4: Executes BUY/SELL automatically on Deriv ONLY when Hive Mind decides BUY/SELL,
     * Candle Score > 80, Security Layer permits, and Deriv Token is present.
     */
    suspend fun executeDecisionOnDeriv(
        decision: CentralDecision,
        signal: SignalResult,
        settings: AppSettings
    ): CentralExecutionOutcome {
        val security = _snapshot.value.securityStatus
        if (!security.canExecuteLiveTrades) {
            return CentralExecutionOutcome(
                executed = false,
                statusArabic = "🔒 طبقة الأمان تمنع التنفيذ (أكمل التحقق البيومتري أولاً)"
            )
        }

        val hiveDecision = signal.hiveMind?.decision ?: decision
        if (hiveDecision == CentralDecision.WAIT || decision == CentralDecision.WAIT) {
            return CentralExecutionOutcome(
                executed = false,
                statusArabic = signal.hiveMind?.decisionReasonArabic ?: "قرار العقل الجمعي WAIT — لا يوجد تنفيذ حالياً"
            )
        }

        val inside = signal.insideCandle ?: _snapshot.value.insideCandleAnalysis
        if (inside != null && !inside.passesCandleControlGate) {
            return CentralExecutionOutcome(
                executed = false,
                statusArabic = "⛔ حظر التحكم في الشمعة: النقاط ${inside.candleScore}/100 (يجب أن تكون > 80 للتداول)"
            )
        }

        if (settings.derivApiToken.isBlank()) {
            return CentralExecutionOutcome(
                executed = false,
                statusArabic = "القرار ${hiveDecision.arabicTitle} جاهز (${signal.confidencePercent}%) — أدخل Deriv Token للتنفيذ الآلي."
            )
        }

        val derivSymbol = signal.instrument.derivSymbol
            ?: BotSymbolCatalog.find(settings.botDerivSymbol).derivSymbol
        val contractType = if (hiveDecision == CentralDecision.BUY) "CALL" else "PUT"
        val stakeUsd = settings.swingStakeUsd.toDouble().coerceAtLeast(1.0)
        val expectedDemo = settings.derivAccountMode != "LIVE"

        val result = derivApiClient.placeBinaryOptionTrade(
            appId = settings.derivAppId,
            apiToken = settings.derivApiToken,
            expectedDemoMode = expectedDemo,
            derivSymbol = derivSymbol,
            contractType = contractType,
            stakeUsd = stakeUsd,
            durationMinutes = BotAgentType.SWING.durationMinutes
        )

        return result.fold(
            onSuccess = { opened ->
                val filterSummary = signal.safetyFilters.joinToString(" | ") {
                    "${it.nameArabic}: ${if (it.passed) "✅" else "❌"}"
                }
                botTradeRepository.insert(
                    BotTradeEntity(
                        agentType = BotAgentType.SWING.name,
                        accountMode = if (opened.isVirtual) "DEMO" else "LIVE",
                        symbol = signal.instrument.symbol,
                        derivSymbol = derivSymbol,
                        timeframe = signal.timeframe.shortLabel,
                        contractType = contractType,
                        stakeUsd = opened.buyPrice,
                        payoutUsd = opened.payout,
                        entryPrice = if (opened.entrySpot > 0.0) opened.entrySpot else signal.currentPrice,
                        status = BotTradeStatus.OPEN.name,
                        contractId = opened.contractId,
                        filterSummary = filterSummary
                    )
                )
                CentralExecutionOutcome(
                    executed = true,
                    contractId = opened.contractId,
                    statusArabic = "✅ تنفيذ آلي ${hiveDecision.arabicTitle} عبر العقل الجمعي على Deriv (عقد ${opened.contractId})",
                    entrySpot = opened.entrySpot,
                    stakeUsd = opened.buyPrice
                )
            },
            onFailure = { err ->
                CentralExecutionOutcome(
                    executed = false,
                    statusArabic = "تعذر التنفيذ الآلي: ${err.localizedMessage ?: "فشل الطلب"}"
                )
            }
        )
    }

    /**
     * Layer 5: Self-Learning Layer — updates the 8 filter weights in SQLite after every trade outcome.
     */
    suspend fun recordTradeOutcomeAndLearn(
        isWin: Boolean,
        symbol: String,
        filterResults: List<SafetyFilterResult> = _snapshot.value.filterEvaluations,
        pnlUsd: Double = 0.0
    ): List<FilterWeightEntity> {
        botSignalBackendService.recordTradeOutcome(symbol = symbol, isWin = isWin)
        val updatedWeights = centralRepository.evolveFilterWeightsAfterTrade(
            isWin = isWin,
            filterResults = filterResults
        )
        val outcomeLabel = if (isWin) "ربح ✅" else "خسارة ❌"
        val pnlStr = String.format(Locale.US, "%.2f", pnlUsd)
        val avg = updatedWeights.map { it.weight }.average()
        val msg = "تعلّم المحرك من صفقة $symbol ($outcomeLabel • $pnlStr$) — متوسط وزن الفلاتر: ${String.format(Locale.US, "%.2f", avg)}"
        _snapshot.update { cur ->
            cur.copy(
                filterWeights = updatedWeights,
                totalLearnedTrades = cur.totalLearnedTrades + 1,
                averageFilterWeight = ((avg * 100.0).roundToInt()) / 100.0,
                lastLearningSummaryArabic = msg
            )
        }
        return updatedWeights
    }

    /**
     * Layer 6: Security Layer synchronization from FortressSecurityViewModel & Settings.
     */
    fun updateSecurityLayerState(
        faceIdEnrolled: Boolean,
        voiceprintEnrolled: Boolean,
        aes256Active: Boolean,
        isVaultUnlocked: Boolean,
        isVaultConfigured: Boolean,
        flagSecureEnabled: Boolean,
        isDeviceIntegritySafe: Boolean
    ) {
        _snapshot.update { cur ->
            cur.copy(
                securityStatus = CentralSecurityStatus(
                    faceIdEnrolled = faceIdEnrolled,
                    voiceprintEnrolled = voiceprintEnrolled,
                    aes256Active = aes256Active,
                    isVaultUnlocked = isVaultUnlocked,
                    isVaultConfigured = isVaultConfigured,
                    flagSecureEnabled = flagSecureEnabled,
                    isDeviceIntegritySafe = isDeviceIntegritySafe
                )
            )
        }
    }

    fun setAutoExecutionEnabled(enabled: Boolean) {
        _snapshot.update { cur ->
            cur.copy(
                autoExecutionEnabled = enabled,
                lastExecutionOutcome = CentralExecutionOutcome(
                    executed = false,
                    statusArabic = if (enabled) "التنفيذ التلقائي عبر Deriv مُفعّل (بقيادة العقل الجمعي)" else "التنفيذ التلقائي متوقف (مراقبة فقط)"
                )
            )
        }
    }

    fun syncSignalFromExternalUpdate(
        signal: SignalResult,
        candles: List<Candle>,
        newsShield: NewsShieldState? = null
    ) {
        val currentSnapshot = _snapshot.value
        val insideCandle = signal.insideCandle ?: if (candles.isNotEmpty()) {
            InsideCandleEngine.analyze(candles = candles, timeframe = signal.timeframe)
        } else {
            currentSnapshot.insideCandleAnalysis
        }
        val hiveReport = signal.hiveMind ?: hiveMindEngine.evaluate(
            signal = signal,
            candles = candles,
            insideCandle = insideCandle,
            newsShield = newsShield,
            recentAnalyses = currentSnapshot.recentAnalyses,
            filterWeights = currentSnapshot.filterWeights,
            enforceCandleControlGate = true
        )
        val sovereignSignal = applyHiveMindAsSoleTruth(signal, insideCandle, hiveReport)
        val decision = hiveReport.decision
        val reason = hiveReport.decisionReasonArabic

        _snapshot.update { cur ->
            cur.copy(
                activeSymbol = sovereignSignal.instrument.symbol,
                activeTimeframe = sovereignSignal.timeframe,
                dataSourceBadge = sovereignSignal.sourceBadge,
                latestSignal = sovereignSignal,
                candles = candles,
                confidenceBreakdown = sovereignSignal.confidenceBreakdown,
                insideCandleAnalysis = insideCandle,
                hiveMindReport = hiveReport,
                decision = decision,
                passedFiltersCount = sovereignSignal.safetyPassedCount,
                totalFiltersCount = sovereignSignal.safetyFilters.size.coerceAtLeast(8),
                weightedConfidencePercent = sovereignSignal.confidencePercent,
                filterEvaluations = sovereignSignal.safetyFilters,
                decisionSummaryArabic = reason
            )
        }
    }

    fun buildArabicCommanderBriefing(): String {
        val s = _snapshot.value
        val sig = s.latestSignal
        val hive = s.hiveMindReport
        val candle = s.insideCandleAnalysis
        return if (sig == null || hive == null) {
            "العقل الجمعي والمحرك المركزي جاهزان يا ملك: 10 وكلاء متخصصين وتشريح الشمعة متصلان بـ SQLite والأمان."
        } else {
            val candleInfo = candle?.let { "ونقاط الشمعة ${it.candleScore}/100 (${it.nextCandlePrediction.arabicTitle})" } ?: ""
            "تقرير العقل الجمعي على ${sig.instrument.arabicName} (${sig.timeframe.arabicLabel}): " +
                "القرار الحاسم هو ${hive.decision.arabicTitle} بتصويت ${hive.agreeingCount}/${hive.totalAgents} وثقة ${hive.confidencePercent}% $candleInfo."
        }
    }

    private suspend fun persistAnalysisSnapshot(
        signal: SignalResult,
        decision: CentralDecision,
        decisionReason: String
    ) {
        val ind = signal.indicators
        val bd = signal.confidenceBreakdown
        centralRepository.saveAnalysisSnapshot(
            AnalysisSnapshotEntity(
                symbol = signal.instrument.symbol,
                timeframe = signal.timeframe.shortLabel,
                sourceBadge = signal.sourceBadge,
                currentPrice = signal.currentPrice,
                rsi14 = ind.rsi14,
                macdLine = ind.macdLine,
                macdSignal = ind.macdSignal,
                macdHistogram = ind.macdHistogram,
                adx14 = ind.adx14,
                ema20 = ind.ema20,
                ema50 = ind.ema50,
                ema200 = ind.ema200,
                atr14 = ind.atr14,
                whaleDetected = ind.whaleDetected,
                institutionalLiquidityDelta = bd.institutionalLiquidityDelta,
                timeframeAlignmentDelta = bd.timeframeAlignmentDelta,
                momentumDelta = bd.momentumDelta,
                marketPulseDelta = bd.marketPulseDelta,
                passedFiltersCount = signal.safetyPassedCount,
                totalFiltersCount = signal.safetyFilters.size.coerceAtLeast(8),
                weightedConfidencePercent = signal.confidencePercent,
                decision = decision.name,
                decisionReasonArabic = decisionReason
            )
        )
    }

    private suspend fun persistHiveMindDecision(
        timeframe: String,
        report: HiveMindReport
    ) {
        centralRepository.saveHiveMindDecision(
            HiveMindDecisionEntity(
                symbol = report.symbol,
                timeframe = timeframe,
                buyVotes = report.buyVotes,
                sellVotes = report.sellVotes,
                waitVotes = report.waitVotes,
                hasConflict = report.hasConflict,
                confidencePercent = report.confidencePercent,
                candleScore = report.candleScore,
                candleGateBlocked = report.candleGateBlocked,
                decision = report.decision.name,
                reasonArabic = report.decisionReasonArabic
            )
        )
    }
}
