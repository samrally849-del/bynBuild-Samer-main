package com.example.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.central.CentralDecision
import com.example.central.CentralEngine
import com.example.central.CentralEngineSnapshot
import com.example.data.local.AppSettings
import com.example.data.local.BotAgentType
import com.example.data.local.BotTradeEntity
import com.example.data.local.BotTradeRepository
import com.example.data.local.BotTradeStatus
import com.example.data.local.SciFiPersistedState
import com.example.data.local.SciFiPlatformRepository
import com.example.data.local.SettingsRepository
import com.example.data.remote.DerivAccountInfo
import com.example.data.remote.DerivApiClient
import com.example.data.remote.NewsRepository
import com.example.data.remote.TelegramRepository
import com.example.domain.AgentFilterCheck
import com.example.domain.AgentNegotiationProposal
import com.example.domain.AutonomousAgentEngine
import com.example.domain.BeastSovereignEngine
import com.example.domain.BotSymbolCatalog
import com.example.domain.CommanderDispatchPlan
import com.example.domain.DailyLossGuardState
import com.example.domain.EvolutionState
import com.example.domain.HONEST_WRONG_DECISION_ARABIC
import com.example.domain.MultiAgentBotEngine
import com.example.domain.NIGHT_VISION_WATCHMAN_ARABIC
import com.example.domain.NegotiationAction
import com.example.domain.NightVisionState
import com.example.domain.PROFIT_LOCK_80_AUTO_ARABIC
import com.example.domain.PROFIT_LOCK_ASK_HALF_ARABIC
import com.example.domain.PredictiveForecast
import com.example.domain.SubconsciousMemoryEntry
import com.example.domain.SubconsciousMemoryType
import com.example.domain.TELEGRAM_DAILY_LOSS_5_PERCENT_ALERT
import com.example.domain.TradingLesson
import com.example.domain.TriAgentRole
import com.example.domain.TriAgentStatusSnapshot
import com.example.domain.WinStreakScalingState
import com.example.model.InstrumentCatalog
import com.example.model.NewsShieldStatus
import com.example.model.SimulatedTrade
import com.example.model.SimulatedTradeStatus
import com.example.model.Timeframe
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.util.Locale

enum class AgentStatus(val arabicLabel: String) {
    STOPPED("متوقف"),
    SCANNING("يفحص السوق..."),
    IN_TRADE("صفقة مفتوحة ⚡"),
    ERROR("تنبيه / خطأ")
}

data class AgentRuntimeState(
    val agentType: BotAgentType,
    val isRunning: Boolean = false,
    val status: AgentStatus = AgentStatus.STOPPED,
    val lastPrice: Double? = null,
    val lastFilters: List<AgentFilterCheck> = emptyList(),
    val statusDetailArabic: String = "جاهز للتشغيل على Deriv WebSocket",
    val activeContractId: String? = null
)

data class AgentStats(
    val totalTrades: Int = 0,
    val wins: Int = 0,
    val losses: Int = 0,
    val openTrades: Int = 0,
    val netPnlUsd: Double = 0.0
)

data class DailyProfitSummary(
    val netPnlUsd: Double,
    val wins: Int,
    val losses: Int,
    val openTrades: Int,
    val settledCount: Int
) {
    fun toArabicReport(): String {
        val rounded = String.format(Locale.US, "%.2f", kotlin.math.abs(netPnlUsd))
        return when {
            settledCount == 0 && openTrades == 0 ->
                "لم نسجل صفقات مغلقة اليوم بعد يا ملك؛ الأرباح الحالية صفر دولار، والوكلاء جاهزون عند أمرك."
            settledCount == 0 && openTrades > 0 ->
                "لا توجد صفقات مغلقة اليوم بعد يا ملك، لكن لديك $openTrades صفقة مفتوحة قيد المتابعة الآن، والعائم الحالي ${if (netPnlUsd >= 0) "+" else "-"}$rounded دولار."
            netPnlUsd > 0.0 ->
                "أرباحنا اليوم يا ملك ممتازة! حققنا صافي ربح +$rounded دولار من $wins صفقة رابحة و$losses خاسرة${if (openTrades > 0) "، مع $openTrades صفقة مفتوحة" else ""}."
            netPnlUsd < 0.0 ->
                "صافي نتيجة اليوم حتى الآن خسارة -$rounded دولار ($wins ربح مقابل $losses خسارة)${if (openTrades > 0) "، ولدينا $openTrades صفقة مفتوحة" else ""}. بيست يضبط المخاطر لحماية رأس المال."
            else ->
                "نتيجة اليوم متعادلة عند 0.00 دولار ($wins ربح و$losses خسارة)."
        }
    }
}

fun computeDailyProfitSummary(
    trades: List<BotTradeEntity>,
    simulatedTrade: SimulatedTrade? = null,
    nowMillis: Long = System.currentTimeMillis(),
    timeZone: java.util.TimeZone = java.util.TimeZone.getDefault()
): DailyProfitSummary {
    val cal = java.util.Calendar.getInstance(timeZone).apply {
        timeInMillis = nowMillis
        set(java.util.Calendar.HOUR_OF_DAY, 0)
        set(java.util.Calendar.MINUTE, 0)
        set(java.util.Calendar.SECOND, 0)
        set(java.util.Calendar.MILLISECOND, 0)
    }
    val startOfDayMillis = cal.timeInMillis

    val todayTrades = trades.filter { trade ->
        val refTime = trade.closedAtMillis ?: trade.openedAtMillis
        refTime >= startOfDayMillis && trade.status != BotTradeStatus.ERROR.name
    }

    var wins = todayTrades.count { it.status == BotTradeStatus.WIN.name }
    var losses = todayTrades.count { it.status == BotTradeStatus.LOSS.name }
    var openCount = todayTrades.count { it.status == BotTradeStatus.OPEN.name }
    var netPnl = todayTrades
        .filter { it.status == BotTradeStatus.WIN.name || it.status == BotTradeStatus.LOSS.name }
        .sumOf { it.pnlUsd }

    if (simulatedTrade != null) {
        when (simulatedTrade.status) {
            SimulatedTradeStatus.HIT_TARGET -> {
                wins += 1
                netPnl += simulatedTrade.pnlUsd
            }
            SimulatedTradeStatus.HIT_STOP_LOSS -> {
                losses += 1
                netPnl += simulatedTrade.pnlUsd
            }
            SimulatedTradeStatus.OPEN -> {
                openCount += 1
                netPnl += simulatedTrade.pnlUsd
            }
        }
    }

    return DailyProfitSummary(
        netPnlUsd = netPnl,
        wins = wins,
        losses = losses,
        openTrades = openCount,
        settledCount = wins + losses
    )
}

class MultiAgentBotViewModel(
    private val derivApiClient: DerivApiClient,
    private val botEngine: MultiAgentBotEngine,
    private val tradeRepository: BotTradeRepository,
    private val settingsRepository: SettingsRepository,
    private val telegramRepository: TelegramRepository,
    private val sciFiRepository: SciFiPlatformRepository? = null,
    private val newsRepository: NewsRepository = NewsRepository(),
    private val centralEngine: CentralEngine? = null
) : ViewModel() {

    val centralEngineSnapshot: StateFlow<CentralEngineSnapshot>? = centralEngine?.snapshot

    fun toggleCentralAutoExecution(enabled: Boolean) {
        centralEngine?.setAutoExecutionEnabled(enabled)
    }

    fun runCentralCycleOnce(symbol: String? = null, timeframe: Timeframe = Timeframe.M15) {
        val engine = centralEngine ?: return
        viewModelScope.launch {
            val settings = settingsRepository.settingsFlow.first()
            val targetSymbol = symbol ?: BotSymbolCatalog.find(settings.botDerivSymbol).displayName
            val inst = InstrumentCatalog.findBySymbol(targetSymbol)
            engine.runFullLiveCycle(
                instrument = inst,
                timeframe = timeframe,
                settings = settings,
                allowAutoExecute = true
            )
        }
    }

    val allTrades: StateFlow<List<BotTradeEntity>> = tradeRepository.allTrades
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000L),
            initialValue = emptyList()
        )

    val settingsFlow: StateFlow<AppSettings> = settingsRepository.settingsFlow
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000L),
            initialValue = AppSettings()
        )

    private val persistedSciFiFlow: StateFlow<SciFiPersistedState> =
        (sciFiRepository?.stateFlow ?: MutableStateFlow(SciFiPersistedState()))
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5_000L),
                initialValue = SciFiPersistedState()
            )

    val scalperStats: StateFlow<AgentStats> = allTrades
        .map { computeStats(it, BotAgentType.SCALPER) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000L), AgentStats())

    val swingStats: StateFlow<AgentStats> = allTrades
        .map { computeStats(it, BotAgentType.SWING) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000L), AgentStats())

    private val _scalperState = MutableStateFlow(AgentRuntimeState(BotAgentType.SCALPER))
    val scalperState: StateFlow<AgentRuntimeState> = _scalperState.asStateFlow()

    private val _swingState = MutableStateFlow(AgentRuntimeState(BotAgentType.SWING))
    val swingState: StateFlow<AgentRuntimeState> = _swingState.asStateFlow()

    private val _accountInfo = MutableStateFlow<DerivAccountInfo?>(null)
    val accountInfo: StateFlow<DerivAccountInfo?> = _accountInfo.asStateFlow()

    private val _accountMessage = MutableStateFlow<String?>(null)
    val accountMessage: StateFlow<String?> = _accountMessage.asStateFlow()

    private val _autonomousStatusArabic = MutableStateFlow("الوكيل المستقل متوقف (Demo أولاً عند التفعيل)")
    val autonomousStatusArabic: StateFlow<String> = _autonomousStatusArabic.asStateFlow()

    private val _autonomousFilters = MutableStateFlow<List<AgentFilterCheck>>(emptyList())
    val autonomousFilters: StateFlow<List<AgentFilterCheck>> = _autonomousFilters.asStateFlow()

    private val _managedTradeNote = MutableStateFlow<String?>(null)
    val managedTradeNote: StateFlow<String?> = _managedTradeNote.asStateFlow()

    private val _analystAgentState = MutableStateFlow(
        TriAgentStatusSnapshot(
            role = TriAgentRole.ANALYST_A,
            statusLabelArabic = "جاهز للمراقبة",
            detailArabic = "يراقب السوق ويولّد الإشارات"
        )
    )
    val analystAgentState: StateFlow<TriAgentStatusSnapshot> = _analystAgentState.asStateFlow()

    private val _executorAgentState = MutableStateFlow(
        TriAgentStatusSnapshot(
            role = TriAgentRole.EXECUTOR_B,
            statusLabelArabic = "جاهز للتنفيذ",
            detailArabic = "ينتظر تأكيد الوكيل A والتفاوض"
        )
    )
    val executorAgentState: StateFlow<TriAgentStatusSnapshot> = _executorAgentState.asStateFlow()

    private val _guardianAgentState = MutableStateFlow(
        TriAgentStatusSnapshot(
            role = TriAgentRole.GUARDIAN_C,
            isActive = true,
            statusLabelArabic = "حماية نشطة",
            detailArabic = "يراقب الصفقات المفتوحة (Break-Even + إغلاق الانعكاس)"
        )
    )
    val guardianAgentState: StateFlow<TriAgentStatusSnapshot> = _guardianAgentState.asStateFlow()

    private val _predictiveForecast = MutableStateFlow<PredictiveForecast?>(null)
    val predictiveForecast: StateFlow<PredictiveForecast?> = _predictiveForecast.asStateFlow()

    private val _negotiationProposal = MutableStateFlow<AgentNegotiationProposal?>(null)
    val negotiationProposal: StateFlow<AgentNegotiationProposal?> = _negotiationProposal.asStateFlow()

    private val _waitingFor85Plus = MutableStateFlow(false)
    val waitingFor85Plus: StateFlow<Boolean> = _waitingFor85Plus.asStateFlow()

    private val _negotiationStatusMessage = MutableStateFlow<String?>(
        "التفاوض التلقائي: يسألك عند ثقة 70%–84% وينفذ مباشرة عند 85%+"
    )
    val negotiationStatusMessage: StateFlow<String?> = _negotiationStatusMessage.asStateFlow()

    val autonomousEnabled: StateFlow<Boolean> = persistedSciFiFlow
        .map { it.autonomousModeEnabled }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000L), false)

    val tradingLessons: StateFlow<List<TradingLesson>> = persistedSciFiFlow
        .map { it.tradingLessons }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000L), emptyList())

    val evolutionState: StateFlow<EvolutionState> = persistedSciFiFlow
        .map { it.evolutionState }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000L), EvolutionState())

    private val _nightVisionOverride = MutableStateFlow<Boolean?>(null)
    private val _nightVisionState = MutableStateFlow(
        BeastSovereignEngine.evaluateNightVision(currentUtcHour())
    )
    val nightVisionState: StateFlow<NightVisionState> = _nightVisionState.asStateFlow()

    private val _pendingProfitLockHalfTrade = MutableStateFlow<BotTradeEntity?>(null)
    val pendingProfitLockHalfTrade: StateFlow<BotTradeEntity?> = _pendingProfitLockHalfTrade.asStateFlow()

    private val _profitLockNote = MutableStateFlow<String?>(null)
    val profitLockNote: StateFlow<String?> = _profitLockNote.asStateFlow()

    val dailyLossGuard: StateFlow<DailyLossGuardState> = combine(
        allTrades,
        settingsFlow,
        _accountInfo,
        persistedSciFiFlow
    ) { trades, settings, acct, persisted ->
        val effectiveBalance = acct?.balance?.takeIf { it > 0.0 }
            ?: settings.accountBalanceUsd.toDouble().coerceAtLeast(10.0)
        AutonomousAgentEngine.evaluateDailyLossGuard(
            trades = trades,
            accountBalanceUsd = effectiveBalance,
            nowMillis = System.currentTimeMillis(),
            existingHaltedUntilMillis = persisted.autonomousHaltedUntilMillis
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000L), DailyLossGuardState())

    val winStreakScaling: StateFlow<WinStreakScalingState> = combine(
        allTrades,
        settingsFlow
    ) { trades, settings ->
        AutonomousAgentEngine.evaluateWinStreakScaling(
            trades = trades,
            baseScalperStakeUsd = settings.scalperStakeUsd.toDouble(),
            baseSwingStakeUsd = settings.swingStakeUsd.toDouble()
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000L), WinStreakScalingState())

    private var scalperJob: Job? = null
    private var swingJob: Job? = null
    private var autonomousJob: Job? = null
    private val monitorJobs = mutableMapOf<Long, Job>()
    private val breakEvenActivatedContracts = mutableSetOf<String>()
    private val promptedHalfProfitContracts = mutableSetOf<String>()

    init {
        viewModelScope.launch {
            persistedSciFiFlow.collect { persisted ->
                if (persisted.autonomousModeEnabled && autonomousJob?.isActive != true) {
                    val now = System.currentTimeMillis()
                    if (persisted.autonomousHaltedUntilMillis <= now) {
                        startAutonomousLoop()
                    } else {
                        _autonomousStatusArabic.value = TELEGRAM_DAILY_LOSS_5_PERCENT_ALERT
                    }
                } else if (!persisted.autonomousModeEnabled && autonomousJob?.isActive == true) {
                    autonomousJob?.cancel()
                    autonomousJob = null
                }
            }
        }
    }

    private fun computeStats(list: List<BotTradeEntity>, agentType: BotAgentType): AgentStats {
        val subset = list.filter { it.agentType == agentType.name && it.status != BotTradeStatus.ERROR.name }
        val wins = subset.count { it.status == BotTradeStatus.WIN.name }
        val losses = subset.count { it.status == BotTradeStatus.LOSS.name }
        val open = subset.count { it.status == BotTradeStatus.OPEN.name }
        val pnl = subset.sumOf { it.pnlUsd }
        return AgentStats(
            totalTrades = subset.size,
            wins = wins,
            losses = losses,
            openTrades = open,
            netPnlUsd = pnl
        )
    }

    fun selectBotSymbol(derivSymbol: String) {
        viewModelScope.launch {
            val current = settingsRepository.settingsFlow.first()
            settingsRepository.saveBotTradeSettings(
                accountMode = current.derivAccountMode,
                scalperStakeUsd = current.scalperStakeUsd,
                swingStakeUsd = current.swingStakeUsd,
                botDerivSymbol = derivSymbol
            )
        }
    }

    fun toggleDemoLiveMode(isLive: Boolean) {
        viewModelScope.launch {
            val current = settingsRepository.settingsFlow.first()
            settingsRepository.saveBotTradeSettings(
                accountMode = if (isLive) "LIVE" else "DEMO",
                scalperStakeUsd = current.scalperStakeUsd,
                swingStakeUsd = current.swingStakeUsd,
                botDerivSymbol = current.botDerivSymbol
            )
            _accountInfo.value = null
            _accountMessage.value = if (isLive) "تم التبديل إلى الوضع الحقيقي (LIVE)" else "تم التبديل إلى الوضع التجريبي (DEMO)"
        }
    }

    fun toggleAutonomousMode(enable: Boolean, forceDemoFirst: Boolean = true) {
        viewModelScope.launch {
            if (enable) {
                val settings = settingsRepository.settingsFlow.first()
                if (forceDemoFirst && settings.derivAccountMode != "DEMO") {
                    settingsRepository.saveBotTradeSettings(
                        accountMode = "DEMO",
                        scalperStakeUsd = settings.scalperStakeUsd,
                        swingStakeUsd = settings.swingStakeUsd,
                        botDerivSymbol = settings.botDerivSymbol
                    )
                }
                val guard = evaluateAndEnforceDailyLossGuard(settings)
                if (guard.isHalted) {
                    _autonomousStatusArabic.value = TELEGRAM_DAILY_LOSS_5_PERCENT_ALERT
                    sciFiRepository?.setAutonomousModeEnabled(false)
                    return@launch
                }
                sciFiRepository?.setAutonomousModeEnabled(true)
                _autonomousStatusArabic.value = "🤖 الوكيل المستقل مفعّل (Demo أولاً) — مراقبة 24/7"
                startAutonomousLoop()
            } else {
                sciFiRepository?.setAutonomousModeEnabled(false)
                autonomousJob?.cancel()
                autonomousJob = null
                _autonomousStatusArabic.value = "تم إيقاف الوكيل المستقل يدوياً"
            }
        }
    }

    fun clearAutonomousLossHalt() {
        viewModelScope.launch {
            sciFiRepository?.clearAutonomousHalt()
            _autonomousStatusArabic.value = "تم فك قفل الحماية اليومية — جاهز لإعادة التفعيل"
        }
    }

    fun scanTriAgentsOnce() {
        viewModelScope.launch {
            runAutonomousCycle()
        }
    }

    fun replyNegotiationProceed() {
        val proposal = _negotiationProposal.value ?: return
        viewModelScope.launch {
            if (_nightVisionState.value.signalsSuppressed ||
                proposal.confidencePercent < 70 ||
                proposal.filterSummary.contains("❌")
            ) {
                _negotiationProposal.value = null
                _negotiationStatusMessage.value =
                    "$HONEST_WRONG_DECISION_ARABIC — الفلاتر أو السيولة غير آمنة (${proposal.confidencePercent}%)."
                _autonomousStatusArabic.value = HONEST_WRONG_DECISION_ARABIC
                _executorAgentState.value = _executorAgentState.value.copy(
                    isActive = false,
                    statusLabelArabic = "رفض صريح ❌",
                    detailArabic = HONEST_WRONG_DECISION_ARABIC
                )
                return@launch
            }
            _negotiationProposal.value = null
            _waitingFor85Plus.value = false
            _negotiationStatusMessage.value =
                "تمت الموافقة (${proposal.confidencePercent}%) — الوكيل B ينفّذ ${proposal.contractType} على ${proposal.symbol}"
            val settings = settingsRepository.settingsFlow.first()
            if (settings.derivApiToken.isBlank()) {
                _executorAgentState.value = _executorAgentState.value.copy(
                    isActive = false,
                    statusLabelArabic = "مطلوب Token",
                    detailArabic = "أدخل Deriv API Token في الإعدادات لتنفيذ ${proposal.contractType}"
                )
                _autonomousStatusArabic.value = "تمت موافقتك (${proposal.confidencePercent}%) — أدخل Deriv Token للتنفيذ."
                return@launch
            }
            val symbolOption = BotSymbolCatalog.find(proposal.derivSymbol)
            executeTradeViaExecutorB(
                settings = settings,
                symbolOption = symbolOption,
                contractType = proposal.contractType,
                confidencePercent = proposal.confidencePercent,
                stakeUsd = proposal.stakeUsd,
                fallbackEntryPrice = proposal.currentPrice,
                filterSummary = proposal.filterSummary,
                isAutonomous = true
            )
        }
    }

    fun replyNegotiationWait() {
        _negotiationProposal.value = null
        _waitingFor85Plus.value = true
        _negotiationStatusMessage.value =
            "⏳ تم تفعيل وضع الانتظار: سينتظر الوكيل حتى تصل نسبة الثقة إلى 85%+ قبل التنفيذ."
        _executorAgentState.value = _executorAgentState.value.copy(
            isActive = false,
            statusLabelArabic = "ينتظر 85%+",
            detailArabic = "مجمّد بناءً على اختيارك — لن ينفّذ إلا عند 85%+"
        )
        _autonomousStatusArabic.value = "الوكيل التفاوضي في وضع الانتظار حتى ثقة 85%+"
    }

    fun resetNegotiationThreshold() {
        _waitingFor85Plus.value = false
        _negotiationStatusMessage.value =
            "التفاوض التلقائي: يسألك عند ثقة 70%–84% وينفذ مباشرة عند 85%+"
    }

    fun clearTradingLessons() {
        viewModelScope.launch {
            sciFiRepository?.clearTradingLessons()
        }
    }

    fun setNightVisionOverride(forceActive: Boolean?) {
        _nightVisionOverride.value = forceActive
        _nightVisionState.value = BeastSovereignEngine.evaluateNightVision(
            utcHour = currentUtcHour(),
            isWatchmanOverrideEnabled = forceActive
        )
        if (_nightVisionState.value.signalsSuppressed) {
            _autonomousStatusArabic.value = "🌙 الرؤية الليلية: $NIGHT_VISION_WATCHMAN_ARABIC"
        }
    }

    fun confirmDerivHalfClose() {
        val trade = _pendingProfitLockHalfTrade.value ?: return
        _pendingProfitLockHalfTrade.value = null
        viewModelScope.launch {
            val settings = settingsRepository.settingsFlow.first()
            val sold = derivApiClient.sellContract(
                appId = settings.derivAppId,
                apiToken = settings.derivApiToken,
                contractId = trade.contractId
            ).getOrNull()
            if (sold != null) {
                val exitPnl = sold.soldFor - trade.stakeUsd
                val note = "🔒 قفل الأرباح (50%+): تم تأمين الأرباح المبكرة بأمر الملك"
                _profitLockNote.value = note
                _managedTradeNote.value = note
                val agentType = runCatching { BotAgentType.valueOf(trade.agentType) }.getOrDefault(BotAgentType.SWING)
                finalizeSettledTrade(
                    trade = trade,
                    settings = settings,
                    agentType = agentType,
                    isWin = exitPnl >= 0.0,
                    profit = exitPnl,
                    entrySpot = trade.entryPrice,
                    exitSpot = trade.entryPrice,
                    reasonNote = note
                )
            } else {
                breakEvenActivatedContracts.add(trade.contractId)
                _profitLockNote.value = "🛡️ تم تأمين نقطة الدخول (Break-Even) للعقد ${trade.contractId}"
            }
        }
    }

    fun dismissDerivHalfClose() {
        _pendingProfitLockHalfTrade.value = null
        _profitLockNote.value = "تم الإبقاء على الصفقة مفتوحة — بيست يراقب هدف 80% تلقائياً"
    }

    private fun currentUtcHour(): Int {
        val cal = java.util.Calendar.getInstance(java.util.TimeZone.getTimeZone("UTC"))
        return cal.get(java.util.Calendar.HOUR_OF_DAY)
    }

    fun verifyDerivAccount() {
        viewModelScope.launch {
            val settings = settingsRepository.settingsFlow.first()
            _accountMessage.value = "جاري التحقق من حساب Deriv..."
            val res = derivApiClient.authorizeAccount(
                appId = settings.derivAppId,
                apiToken = settings.derivApiToken
            )
            res.fold(
                onSuccess = { info ->
                    _accountInfo.value = info
                    val typeLabel = if (info.isVirtual) "DEMO" else "LIVE"
                    _accountMessage.value = "متصل: ${info.loginId} ($typeLabel) • الرصيد: ${String.format(Locale.US, "%.2f", info.balance)} ${info.currency}"
                },
                onFailure = { err ->
                    _accountInfo.value = null
                    _accountMessage.value = err.localizedMessage ?: "تعذر التحقق من توكن Deriv."
                }
            )
        }
    }

    fun startBothAgents() {
        startAgent(BotAgentType.SCALPER)
        startAgent(BotAgentType.SWING)
    }

    fun stopBothAgents() {
        stopAgent(BotAgentType.SCALPER)
        stopAgent(BotAgentType.SWING)
    }

    fun dispatchAgentDirective(plan: CommanderDispatchPlan) {
        if (plan.targetRoles.contains(TriAgentRole.ANALYST_A)) {
            _analystAgentState.value = _analystAgentState.value.copy(
                isActive = true,
                statusLabelArabic = "ينفذ أمر القائد ⚡",
                detailArabic = "أمر بيست: ${plan.instructionArabic}"
            )
        }
        if (plan.targetRoles.contains(TriAgentRole.EXECUTOR_B)) {
            _executorAgentState.value = _executorAgentState.value.copy(
                isActive = true,
                statusLabelArabic = "ينفذ أمر القائد ⚡",
                detailArabic = "أمر بيست: ${plan.instructionArabic}"
            )
        }
        if (plan.targetRoles.contains(TriAgentRole.GUARDIAN_C)) {
            _guardianAgentState.value = _guardianAgentState.value.copy(
                isActive = true,
                statusLabelArabic = "ينفذ أمر القائد 🛡️",
                detailArabic = "أمر بيست: ${plan.instructionArabic}"
            )
        }
        _autonomousStatusArabic.value = "👑 بيست ← ${plan.targetRolesSummaryArabic}: ${plan.executionActionLabelArabic}"
    }

    fun startAllAgentsByCommand(): String {
        val now = System.currentTimeMillis()
        val persisted = persistedSciFiFlow.value
        if (persisted.autonomousHaltedUntilMillis > now) {
            return TELEGRAM_DAILY_LOSS_5_PERCENT_ALERT
        }
        startBothAgents()
        toggleAutonomousMode(enable = true, forceDemoFirst = false)
        _analystAgentState.value = _analystAgentState.value.copy(
            isActive = true,
            statusLabelArabic = "نشط بأمر القائد ⚡",
            detailArabic = "المحلل يمسح الفريمات 5m و15m الآن"
        )
        _executorAgentState.value = _executorAgentState.value.copy(
            isActive = true,
            statusLabelArabic = "جاهز للتنفيذ ⚡",
            detailArabic = "المنفذ تلقّى أمر القائد ومستعد لفتح الصفقات"
        )
        _guardianAgentState.value = _guardianAgentState.value.copy(
            isActive = true,
            statusLabelArabic = "حماية نشطة 🛡️",
            detailArabic = "الحارس يراقب المخاطر والأرباح 24/7"
        )
        return "تم تشغيل الوكلاء يا ملك! المحلل والمنفذ والحارس نشطون الآن ويراقبون السوق."
    }

    fun stopAllAgentsByCommand(): String {
        stopBothAgents()
        toggleAutonomousMode(enable = false, forceDemoFirst = false)
        _analystAgentState.value = _analystAgentState.value.copy(
            isActive = false,
            statusLabelArabic = "متوقف بأمرك",
            detailArabic = "تم إيقاف الفحص مؤقتاً بأمر القائد"
        )
        _executorAgentState.value = _executorAgentState.value.copy(
            isActive = false,
            statusLabelArabic = "متوقف",
            detailArabic = "بانتظار أمر التشغيل الجديد"
        )
        _guardianAgentState.value = _guardianAgentState.value.copy(
            isActive = false,
            statusLabelArabic = "وضع السكون",
            detailArabic = "تم إيقاف الوكلاء مؤقتاً"
        )
        return "تم إيقاف الوكلاء يا ملك، وجميع البوتات في وضع السكون الآن."
    }

    fun buildTodayProfitSummaryArabic(simulatedTrade: SimulatedTrade? = null): String {
        return computeDailyProfitSummary(
            trades = allTrades.value,
            simulatedTrade = simulatedTrade
        ).toArabicReport()
    }

    fun closeAllOpenTradesByCommand(onResult: (String) -> Unit) {
        viewModelScope.launch {
            val openTrades = allTrades.value.filter { it.status == BotTradeStatus.OPEN.name && it.contractId.isNotBlank() }
            if (openTrades.isEmpty()) {
                onResult("تم فحص المحفظة يا ملك، لا توجد صفقات Deriv مفتوحة حالياً.")
                return@launch
            }
            val settings = settingsRepository.settingsFlow.first()
            var closedCount = 0
            var totalRealized = 0.0
            openTrades.forEach { trade ->
                val sold = derivApiClient.sellContract(
                    appId = settings.derivAppId,
                    apiToken = settings.derivApiToken,
                    contractId = trade.contractId
                ).getOrNull()
                if (sold != null) {
                    val exitPnl = sold.soldFor - trade.stakeUsd
                    totalRealized += exitPnl
                    closedCount++
                    val agentType = runCatching { BotAgentType.valueOf(trade.agentType) }.getOrDefault(BotAgentType.SWING)
                    monitorJobs.remove(trade.id)?.cancel()
                    finalizeSettledTrade(
                        trade = trade,
                        settings = settings,
                        agentType = agentType,
                        isWin = exitPnl >= 0.0,
                        profit = exitPnl,
                        entrySpot = trade.entryPrice,
                        exitSpot = trade.entryPrice,
                        reasonNote = "🔒 إغلاق فوري بأمر القائد الأعلى"
                    )
                }
            }
            val reply = if (closedCount > 0) {
                val sign = if (totalRealized >= 0) "+" else ""
                "حاضر يا ملك، أغلقت $closedCount صفقة مفتوحة على Deriv بصافي $sign$${String.format(Locale.US, "%.2f", totalRealized)}."
            } else {
                "تعذر إغلاق العقود المفتوحة حالياً — تأكد من صلاحية Deriv Token أو حالة العقد."
            }
            onResult(reply)
        }
    }

    fun startAgent(agentType: BotAgentType) {
        viewModelScope.launch {
            val settings = settingsRepository.settingsFlow.first()
            val guard = evaluateAndEnforceDailyLossGuard(settings)
            if (guard.isHalted) {
                updateAgentState(agentType) {
                    it.copy(
                        isRunning = false,
                        status = AgentStatus.ERROR,
                        statusDetailArabic = TELEGRAM_DAILY_LOSS_5_PERCENT_ALERT
                    )
                }
                return@launch
            }
            launchAgentLoop(agentType)
        }
    }

    private fun launchAgentLoop(agentType: BotAgentType) {
        if (agentType == BotAgentType.SCALPER) {
            if (scalperJob?.isActive == true) return
            updateAgentState(agentType) {
                it.copy(
                    isRunning = true,
                    status = AgentStatus.SCANNING,
                    statusDetailArabic = "بدء الفحص التلقائي على فريم 5 دقائق..."
                )
            }
            scalperJob = viewModelScope.launch {
                while (isActive) {
                    executeAgentCycle(BotAgentType.SCALPER)
                    delay(12_000L) // High-frequency 5m Scalper scan loop
                }
            }
        } else {
            if (swingJob?.isActive == true) return
            updateAgentState(agentType) {
                it.copy(
                    isRunning = true,
                    status = AgentStatus.SCANNING,
                    statusDetailArabic = "بدء الفحص التلقائي على فريم 15 دقيقة..."
                )
            }
            swingJob = viewModelScope.launch {
                while (isActive) {
                    executeAgentCycle(BotAgentType.SWING)
                    delay(25_000L) // Lower-frequency 15m Swing scan loop
                }
            }
        }
    }

    fun stopAgent(agentType: BotAgentType) {
        if (agentType == BotAgentType.SCALPER) {
            scalperJob?.cancel()
            scalperJob = null
        } else {
            swingJob?.cancel()
            swingJob = null
        }
        updateAgentState(agentType) {
            it.copy(
                isRunning = false,
                status = AgentStatus.STOPPED,
                statusDetailArabic = "تم إيقاف الوكيل يدوياً"
            )
        }
    }

    fun scanAgentOnce(agentType: BotAgentType) {
        viewModelScope.launch {
            executeAgentCycle(agentType)
        }
    }

    fun clearTradeHistory() {
        viewModelScope.launch {
            tradeRepository.clearAll()
        }
    }

    private fun startAutonomousLoop() {
        if (autonomousJob?.isActive == true) return
        autonomousJob = viewModelScope.launch {
            while (isActive) {
                runAutonomousCycle()
                delay(18_000L)
            }
        }
    }

    private suspend fun runAutonomousCycle() {
        val settings = settingsRepository.settingsFlow.first()
        val guard = evaluateAndEnforceDailyLossGuard(settings)
        if (guard.isHalted) {
            _autonomousStatusArabic.value = TELEGRAM_DAILY_LOSS_5_PERCENT_ALERT
            _analystAgentState.value = _analystAgentState.value.copy(isActive = false, statusLabelArabic = "متوقف (حد 5%)")
            _executorAgentState.value = _executorAgentState.value.copy(isActive = false, statusLabelArabic = "متوقف (حد 5%)")
            sciFiRepository?.setAutonomousModeEnabled(false)
            autonomousJob?.cancel()
            autonomousJob = null
            return
        }

        // If either agent already holds an open contract, Guardian C watches actively and skips opening duplicates
        val openContract = _scalperState.value.activeContractId ?: _swingState.value.activeContractId
        if (openContract != null) {
            _autonomousStatusArabic.value = "🛡️ الوكيل C (الحارس) يراقب الصفقة المفتوحة (Break-Even & عكس الاتجاه)"
            _guardianAgentState.value = _guardianAgentState.value.copy(
                isActive = true,
                statusLabelArabic = "يراقب عقداً مفتوحاً",
                activeContractId = openContract,
                detailArabic = "متابعة نقطة التعادل وإغلاق الانعكاس المبكر لعقد $openContract"
            )
            return
        }

        val symbolOption = BotSymbolCatalog.find(settings.botDerivSymbol)
        val instrument = InstrumentCatalog.findBySymbol(symbolOption.displayName)
        val newsShield = runCatching {
            newsRepository.evaluateNewsShield(instrument = instrument, shieldEnabled = settings.newsShieldEnabled)
        }.getOrNull()

        _analystAgentState.value = _analystAgentState.value.copy(
            isActive = true,
            statusLabelArabic = "يفحص السوق...",
            detailArabic = "الوكيل A يحلل ${symbolOption.displayName} (5m + 15m) والأنماط التاريخية"
        )

        val c5Res = derivApiClient.fetchCandlesByDerivSymbol(
            derivSymbol = symbolOption.derivSymbol,
            displaySymbol = symbolOption.displayName,
            timeframe = Timeframe.M5,
            appId = settings.derivAppId,
            apiToken = settings.derivApiToken
        )
        val c15Res = derivApiClient.fetchCandlesByDerivSymbol(
            derivSymbol = symbolOption.derivSymbol,
            displaySymbol = symbolOption.displayName,
            timeframe = Timeframe.M15,
            appId = settings.derivAppId,
            apiToken = settings.derivApiToken
        )

        val candles5 = c5Res.getOrNull()?.candles.orEmpty()
        val candles15 = c15Res.getOrNull()?.candles.orEmpty()
        if (candles5.size < 30 || candles15.size < 30) {
            _autonomousStatusArabic.value = "⏳ انتظار اكتمال شموع ${symbolOption.displayName} للفحص المستقل..."
            _analystAgentState.value = _analystAgentState.value.copy(
                isActive = true,
                statusLabelArabic = "بانتظار البيانات",
                detailArabic = "جاري استكمال شموع ${symbolOption.displayName}..."
            )
            return
        }

        val nightVision = BeastSovereignEngine.evaluateNightVision(
            utcHour = currentUtcHour(),
            candles = candles15,
            isWatchmanOverrideEnabled = _nightVisionOverride.value
        )
        _nightVisionState.value = nightVision
        if (nightVision.signalsSuppressed) {
            val watchmanText = "🌙 الرؤية الليلية (وضع الحارس): $NIGHT_VISION_WATCHMAN_ARABIC"
            _autonomousStatusArabic.value = watchmanText
            _analystAgentState.value = _analystAgentState.value.copy(
                isActive = true,
                statusLabelArabic = "وضع الحارس الليلي 🌙",
                confidencePercent = 0,
                detailArabic = watchmanText
            )
            _executorAgentState.value = _executorAgentState.value.copy(
                isActive = false,
                statusLabelArabic = "متوقف ليلاً",
                detailArabic = NIGHT_VISION_WATCHMAN_ARABIC
            )
            return
        }

        val forecast = AutonomousAgentEngine.predictNextMoveFromPatterns(
            symbol = symbolOption.displayName,
            candles = candles15,
            decimals = symbolOption.decimals
        )
        _predictiveForecast.value = forecast

        val baseDecision = AutonomousAgentEngine.evaluateAutonomousConfluence(
            candles5m = candles5,
            candles15m = candles15,
            newsShield = newsShield,
            evolutionState = persistedSciFiFlow.value.evolutionState
        )
        val hiveReport = centralEngine?.evaluateHiveMindForExternalCandles(
            instrument = instrument,
            timeframe = Timeframe.M15,
            candles = candles15,
            newsShield = newsShield
        )
        val effectiveContractType = if (hiveReport != null) {
            when (hiveReport.decision) {
                CentralDecision.BUY -> "CALL"
                CentralDecision.SELL -> "PUT"
                CentralDecision.WAIT -> null
            }
        } else {
            baseDecision.contractType
        }
        val effectiveConfidence = hiveReport?.confidencePercent ?: baseDecision.confidencePercent
        val effectiveSummaryArabic = hiveReport?.decisionReasonArabic ?: baseDecision.summaryArabic

        _autonomousFilters.value = baseDecision.filters
        _autonomousStatusArabic.value = effectiveSummaryArabic
        _analystAgentState.value = _analystAgentState.value.copy(
            isActive = true,
            statusLabelArabic = if (effectiveContractType != null) "العقل الجمعي: $effectiveContractType" else "العقل الجمعي: انتظار",
            confidencePercent = effectiveConfidence,
            detailArabic = "$effectiveSummaryArabic • ${forecast.headlineArabic}"
        )

        val streak = AutonomousAgentEngine.evaluateWinStreakScaling(
            trades = allTrades.value,
            baseScalperStakeUsd = settings.scalperStakeUsd.toDouble(),
            baseSwingStakeUsd = settings.swingStakeUsd.toDouble()
        )
        val dynamicStake = streak.effectiveSwingStakeUsd

        val gate = AutonomousAgentEngine.evaluateNegotiationGate(
            symbol = symbolOption.displayName,
            derivSymbol = symbolOption.derivSymbol,
            contractType = effectiveContractType,
            confidencePercent = effectiveConfidence,
            waitingFor85Plus = _waitingFor85Plus.value,
            stakeUsd = dynamicStake,
            currentPrice = baseDecision.currentPrice,
            predictionSummaryArabic = forecast.headlineArabic,
            filters = baseDecision.filters
        )

        when (gate.action) {
            NegotiationAction.EXECUTE_NOW -> {
                _negotiationProposal.value = null
                _negotiationStatusMessage.value = gate.statusMessageArabic
                val contractType = effectiveContractType ?: return
                if (settings.derivApiToken.isBlank()) {
                    _autonomousStatusArabic.value = "إشارة $effectiveConfidence% جاهزة ($contractType) — أدخل Deriv Token للتنفيذ."
                    _executorAgentState.value = _executorAgentState.value.copy(
                        isActive = false,
                        statusLabelArabic = "بانتظار Token",
                        detailArabic = "تأكيد $effectiveConfidence% جاهز للتنفيذ عند إدخال Deriv Token"
                    )
                    return
                }
                val filterSummary = baseDecision.filters.joinToString(" | ") { "${it.nameArabic}: ${if (it.passed) "✅" else "❌"}" }
                executeTradeViaExecutorB(
                    settings = settings,
                    symbolOption = symbolOption,
                    contractType = contractType,
                    confidencePercent = effectiveConfidence,
                    stakeUsd = dynamicStake,
                    fallbackEntryPrice = baseDecision.currentPrice,
                    filterSummary = filterSummary,
                    isAutonomous = true
                )
            }
            NegotiationAction.ASK_USER_CONFIRMATION -> {
                _negotiationProposal.value = gate.proposal
                _negotiationStatusMessage.value = "${gate.proposal?.promptArabic} (${gate.proposal?.promptEnglish})"
                _autonomousStatusArabic.value = gate.proposal?.promptArabic ?: gate.statusMessageArabic
                _executorAgentState.value = _executorAgentState.value.copy(
                    isActive = false,
                    statusLabelArabic = "بانتظار ردك",
                    confidencePercent = effectiveConfidence,
                    detailArabic = "الوكيل التفاوضي: ${gate.proposal?.promptArabic}"
                )
            }
            NegotiationAction.WAIT_FOR_85_PLUS -> {
                _negotiationProposal.value = null
                _negotiationStatusMessage.value = gate.statusMessageArabic
                _autonomousStatusArabic.value = gate.statusMessageArabic
                _executorAgentState.value = _executorAgentState.value.copy(
                    isActive = false,
                    statusLabelArabic = "ينتظر 85%+",
                    confidencePercent = effectiveConfidence,
                    detailArabic = gate.statusMessageArabic
                )
            }
            NegotiationAction.NO_SIGNAL -> {
                _negotiationProposal.value = null
                _negotiationStatusMessage.value = effectiveSummaryArabic
                _executorAgentState.value = _executorAgentState.value.copy(
                    isActive = false,
                    statusLabelArabic = if (hiveReport?.candleGateBlocked == true) "محظور (الشمعة≤80)" else if (_waitingFor85Plus.value) "ينتظر 85%+" else "في الانتظار",
                    confidencePercent = effectiveConfidence,
                    detailArabic = effectiveSummaryArabic
                )
            }
        }
    }

    private suspend fun executeTradeViaExecutorB(
        settings: AppSettings,
        symbolOption: com.example.domain.BotSymbolOption,
        contractType: String,
        confidencePercent: Int,
        stakeUsd: Double,
        fallbackEntryPrice: Double,
        filterSummary: String,
        isAutonomous: Boolean
    ) {
        val expectedDemo = settings.derivAccountMode != "LIVE"
        _executorAgentState.value = _executorAgentState.value.copy(
            isActive = true,
            statusLabelArabic = "ينفذ $contractType...",
            confidencePercent = confidencePercent,
            detailArabic = "الوكيل B يفتح صفقة $contractType على ${symbolOption.displayName}"
        )

        val openRes = derivApiClient.placeBinaryOptionTrade(
            appId = settings.derivAppId,
            apiToken = settings.derivApiToken,
            expectedDemoMode = expectedDemo,
            derivSymbol = symbolOption.derivSymbol,
            contractType = contractType,
            stakeUsd = stakeUsd,
            durationMinutes = BotAgentType.SWING.durationMinutes
        )

        openRes.fold(
            onSuccess = { opened ->
                val tradeRow = BotTradeEntity(
                    agentType = BotAgentType.SWING.name,
                    accountMode = if (opened.isVirtual) "DEMO" else "LIVE",
                    symbol = symbolOption.displayName,
                    derivSymbol = symbolOption.derivSymbol,
                    timeframe = "AUTO-15m",
                    contractType = contractType,
                    stakeUsd = opened.buyPrice,
                    payoutUsd = opened.payout,
                    entryPrice = if (opened.entrySpot > 0.0) opened.entrySpot else fallbackEntryPrice,
                    status = BotTradeStatus.OPEN.name,
                    contractId = opened.contractId,
                    filterSummary = filterSummary
                )
                val rowId = tradeRepository.insert(tradeRow)
                val savedTrade = tradeRow.copy(id = rowId)
                updateAgentState(BotAgentType.SWING) {
                    it.copy(
                        status = AgentStatus.IN_TRADE,
                        activeContractId = opened.contractId,
                        statusDetailArabic = "🤖 فتح تلقائي $contractType ($${String.format(Locale.US, "%.2f", opened.buyPrice)})"
                    )
                }
                _executorAgentState.value = _executorAgentState.value.copy(
                    isActive = true,
                    statusLabelArabic = "تم التنفيذ ⚡",
                    activeContractId = opened.contractId,
                    detailArabic = "فتح $contractType ($${String.format(Locale.US, "%.2f", opened.buyPrice)}) • عقد ${opened.contractId}"
                )
                _guardianAgentState.value = _guardianAgentState.value.copy(
                    isActive = true,
                    statusLabelArabic = "حماية العقد ⚡",
                    activeContractId = opened.contractId,
                    detailArabic = "الوكيل C يراقب عقد ${opened.contractId} لتفعيل Break-Even أو إغلاق الانعكاس"
                )
                _autonomousStatusArabic.value = "⚡ الوكيل B فتح $contractType على ${symbolOption.displayName} ($${String.format(Locale.US, "%.2f", opened.buyPrice)})"
                sendTradeOpenedTelegram(settings, savedTrade, isAutonomous = isAutonomous)
                startContractMonitor(savedTrade, settings, BotAgentType.SWING)
            },
            onFailure = { err ->
                val errMsg = err.localizedMessage ?: "تعذر تنفيذ الصفقة عبر الوكيل B."
                _autonomousStatusArabic.value = errMsg
                _executorAgentState.value = _executorAgentState.value.copy(
                    isActive = false,
                    statusLabelArabic = "تعذر التنفيذ",
                    detailArabic = errMsg
                )
            }
        )
    }

    private suspend fun executeAgentCycle(agentType: BotAgentType) {
        val settings = settingsRepository.settingsFlow.first()
        val guard = evaluateAndEnforceDailyLossGuard(settings)
        if (guard.isHalted) {
            stopBothAgents()
            updateAgentState(agentType) {
                it.copy(
                    isRunning = false,
                    status = AgentStatus.ERROR,
                    statusDetailArabic = TELEGRAM_DAILY_LOSS_5_PERCENT_ALERT
                )
            }
            return
        }

        val currentState = if (agentType == BotAgentType.SCALPER) _scalperState.value else _swingState.value
        if (currentState.activeContractId != null) {
            updateAgentState(agentType) {
                it.copy(
                    status = AgentStatus.IN_TRADE,
                    statusDetailArabic = "صفقة مفتوحة قيد المتابعة (${currentState.activeContractId})"
                )
            }
            return
        }

        val symbolOption = BotSymbolCatalog.find(settings.botDerivSymbol)
        val tf = if (agentType == BotAgentType.SCALPER) Timeframe.M5 else Timeframe.M15

        updateAgentState(agentType) {
            it.copy(
                status = AgentStatus.SCANNING,
                statusDetailArabic = "جلب شموع ${symbolOption.displayName} (${tf.shortLabel}) من Deriv..."
            )
        }

        val candlesResult = derivApiClient.fetchCandlesByDerivSymbol(
            derivSymbol = symbolOption.derivSymbol,
            displaySymbol = symbolOption.displayName,
            timeframe = tf,
            appId = settings.derivAppId,
            apiToken = settings.derivApiToken
        )

        candlesResult.fold(
            onSuccess = { payload ->
                val nightVision = BeastSovereignEngine.evaluateNightVision(
                    utcHour = currentUtcHour(),
                    candles = payload.candles,
                    isWatchmanOverrideEnabled = _nightVisionOverride.value
                )
                _nightVisionState.value = nightVision
                if (nightVision.signalsSuppressed) {
                    updateAgentState(agentType) {
                        it.copy(
                            lastPrice = payload.candles.lastOrNull()?.close,
                            status = AgentStatus.SCANNING,
                            statusDetailArabic = "🌙 وضع الحارس الليلي: $NIGHT_VISION_WATCHMAN_ARABIC"
                        )
                    }
                    return
                }
                val baseDecision = try {
                    if (agentType == BotAgentType.SCALPER) {
                        botEngine.evaluateScalper5m(payload.candles)
                    } else {
                        botEngine.evaluateSwing15m(payload.candles)
                    }
                } catch (e: Exception) {
                    updateAgentState(agentType) {
                        it.copy(
                            status = AgentStatus.ERROR,
                            statusDetailArabic = e.localizedMessage ?: "تعذر تحليل الشموع."
                        )
                    }
                    return
                }

                val instrument = InstrumentCatalog.findBySymbol(symbolOption.displayName)
                val currentNews = runCatching {
                    newsRepository.evaluateNewsShield(instrument = instrument, shieldEnabled = settings.newsShieldEnabled)
                }.getOrNull()
                val hiveReport = centralEngine?.evaluateHiveMindForExternalCandles(
                    instrument = instrument,
                    timeframe = tf,
                    candles = payload.candles,
                    newsShield = currentNews
                )
                val decision = if (hiveReport != null) {
                    val hiveContract = when (hiveReport.decision) {
                        CentralDecision.BUY -> "CALL"
                        CentralDecision.SELL -> "PUT"
                        CentralDecision.WAIT -> null
                    }
                    baseDecision.copy(
                        contractType = hiveContract,
                        shouldExecute = hiveContract != null && !hiveReport.candleGateBlocked,
                        summaryArabic = hiveReport.decisionReasonArabic
                    )
                } else {
                    baseDecision
                }

                updateAgentState(agentType) {
                    it.copy(
                        lastPrice = decision.currentPrice,
                        lastFilters = decision.filters,
                        status = if (decision.shouldExecute) AgentStatus.IN_TRADE else AgentStatus.SCANNING,
                        statusDetailArabic = decision.summaryArabic
                    )
                }

                val contractType = decision.contractType
                if (decision.shouldExecute && contractType != null) {
                    if (settings.derivApiToken.isBlank()) {
                        updateAgentState(agentType) {
                            it.copy(
                                status = AgentStatus.ERROR,
                                statusDetailArabic = "إشارة $contractType جاهزة، لكن يرجى إدخال Deriv API Token في الإعدادات للتنفيذ الفعلي."
                            )
                        }
                        return
                    }

                    val baseStake = if (agentType == BotAgentType.SCALPER) {
                        settings.scalperStakeUsd.toDouble()
                    } else {
                        settings.swingStakeUsd.toDouble()
                    }
                    val consecutiveWins = AutonomousAgentEngine.calculateConsecutiveWins(allTrades.value)
                    val stake = AutonomousAgentEngine.computeDynamicStake(baseStake, consecutiveWins)
                    val expectedDemo = settings.derivAccountMode != "LIVE"
                    val filterSummary = decision.filters.joinToString(" | ") { "${it.nameArabic}: ✅" }

                    val openRes = derivApiClient.placeBinaryOptionTrade(
                        appId = settings.derivAppId,
                        apiToken = settings.derivApiToken,
                        expectedDemoMode = expectedDemo,
                        derivSymbol = symbolOption.derivSymbol,
                        contractType = contractType,
                        stakeUsd = stake,
                        durationMinutes = agentType.durationMinutes
                    )

                    openRes.fold(
                        onSuccess = { opened ->
                            val tradeRow = BotTradeEntity(
                                agentType = agentType.name,
                                accountMode = if (opened.isVirtual) "DEMO" else "LIVE",
                                symbol = symbolOption.displayName,
                                derivSymbol = symbolOption.derivSymbol,
                                timeframe = agentType.timeframeLabel,
                                contractType = contractType,
                                stakeUsd = opened.buyPrice,
                                payoutUsd = opened.payout,
                                entryPrice = if (opened.entrySpot > 0.0) opened.entrySpot else decision.currentPrice,
                                status = BotTradeStatus.OPEN.name,
                                contractId = opened.contractId,
                                filterSummary = filterSummary
                            )
                            val rowId = tradeRepository.insert(tradeRow)
                            val savedTrade = tradeRow.copy(id = rowId)

                            updateAgentState(agentType) {
                                it.copy(
                                    status = AgentStatus.IN_TRADE,
                                    activeContractId = opened.contractId,
                                    statusDetailArabic = "تم فتح $contractType ($${String.format(Locale.US, "%.2f", opened.buyPrice)}) • عقد ${opened.contractId}"
                                )
                            }

                            // Notify Telegram on OPEN
                            sendTradeOpenedTelegram(settings, savedTrade, isAutonomous = false)

                            // Monitor contract until settled (with Break-Even & Early Reversal protection)
                            startContractMonitor(savedTrade, settings, agentType)
                        },
                        onFailure = { err ->
                            val errMsg = err.localizedMessage ?: "فشل فتح الصفقة على Deriv"
                            updateAgentState(agentType) {
                                it.copy(
                                    status = AgentStatus.ERROR,
                                    statusDetailArabic = errMsg
                                )
                            }
                        }
                    )
                }
            },
            onFailure = { err ->
                updateAgentState(agentType) {
                    it.copy(
                        status = AgentStatus.ERROR,
                        statusDetailArabic = err.localizedMessage ?: "تعذر جلب البيانات من Deriv"
                    )
                }
            }
        )
    }

    private fun startContractMonitor(
        trade: BotTradeEntity,
        settings: AppSettings,
        agentType: BotAgentType
    ) {
        monitorJobs[trade.id]?.cancel()
        monitorJobs[trade.id] = viewModelScope.launch {
            try {
                val maxAttempts = (agentType.durationMinutes * 12) + 24
                val tf = if (agentType == BotAgentType.SCALPER) Timeframe.M5 else Timeframe.M15
                repeat(maxAttempts) { tickIdx ->
                    delay(5_000L)
                    val outcomeRes = derivApiClient.fetchOpenContractStatus(
                        appId = settings.derivAppId,
                        apiToken = settings.derivApiToken,
                        contractId = trade.contractId
                    )
                    val outcome = outcomeRes.getOrNull() ?: return@repeat
                    if (outcome.isSold) {
                        finalizeSettledTrade(
                            trade = trade,
                            settings = settings,
                            agentType = agentType,
                            isWin = outcome.status.equals("won", ignoreCase = true) || outcome.profit >= 0.0,
                            profit = outcome.profit,
                            entrySpot = outcome.entrySpot,
                            exitSpot = outcome.exitSpot,
                            reasonNote = null
                        )
                        return@launch
                    }

                    // Active Autonomous Trade Management every ~15s (every 3rd poll)
                    if (tickIdx % 3 == 2 && outcome.currentSpot > 0.0) {
                        val latestCandles = derivApiClient.fetchCandlesByDerivSymbol(
                            derivSymbol = trade.derivSymbol,
                            displaySymbol = trade.symbol,
                            timeframe = tf,
                            appId = settings.derivAppId,
                            apiToken = settings.derivApiToken
                        ).getOrNull()?.candles.orEmpty()

                        if (latestCandles.size >= 6) {
                            val alreadyBe = breakEvenActivatedContracts.contains(trade.contractId)
                            val alreadyPrompted50 = promptedHalfProfitContracts.contains(trade.contractId)
                            val mgmt = AutonomousAgentEngine.evaluateOpenTradeManagement(
                                contractType = trade.contractType,
                                entryPrice = if (outcome.entrySpot > 0.0) outcome.entrySpot else trade.entryPrice,
                                currentSpot = outcome.currentSpot,
                                latestCandles = latestCandles,
                                alreadyMovedToBreakEven = alreadyBe,
                                alreadyPromptedHalf50 = alreadyPrompted50
                            )
                            if (mgmt.profitLockEvaluation.shouldAutoClose80 && outcome.isValidToSell) {
                                val sold = derivApiClient.sellContract(
                                    appId = settings.derivAppId,
                                    apiToken = settings.derivApiToken,
                                    contractId = trade.contractId
                                ).getOrNull()
                                if (sold != null) {
                                    val exitPnl = sold.soldFor - trade.stakeUsd
                                    _profitLockNote.value = "🔒 $PROFIT_LOCK_80_AUTO_ARABIC"
                                    _managedTradeNote.value = "🔒 $PROFIT_LOCK_80_AUTO_ARABIC"
                                    _pendingProfitLockHalfTrade.value = null
                                    _guardianAgentState.value = _guardianAgentState.value.copy(
                                        isActive = true,
                                        statusLabelArabic = "قفل أرباح 80% ⚡",
                                        activeContractId = null,
                                        detailArabic = PROFIT_LOCK_80_AUTO_ARABIC
                                    )
                                    finalizeSettledTrade(
                                        trade = trade,
                                        settings = settings,
                                        agentType = agentType,
                                        isWin = exitPnl >= 0.0,
                                        profit = exitPnl,
                                        entrySpot = outcome.entrySpot,
                                        exitSpot = outcome.currentSpot,
                                        reasonNote = PROFIT_LOCK_80_AUTO_ARABIC,
                                        candlesForLesson = latestCandles
                                    )
                                    return@launch
                                }
                            }
                            if (mgmt.profitLockEvaluation.shouldPromptHalfClose) {
                                promptedHalfProfitContracts.add(trade.contractId)
                                _pendingProfitLockHalfTrade.value = trade
                                _profitLockNote.value = PROFIT_LOCK_ASK_HALF_ARABIC
                            }
                            if (mgmt.shouldMoveToBreakEven) {
                                breakEvenActivatedContracts.add(trade.contractId)
                                val note = "🛡️ تم نقل وقف الخسارة إلى نقطة الدخول (Break-Even) للعقد ${trade.contractId}"
                                _managedTradeNote.value = note
                                _guardianAgentState.value = _guardianAgentState.value.copy(
                                    isActive = true,
                                    statusLabelArabic = "Break-Even نشط 🛡️",
                                    activeContractId = trade.contractId,
                                    detailArabic = note
                                )
                                updateAgentState(agentType) {
                                    it.copy(statusDetailArabic = note)
                                }
                            }
                            if (mgmt.shouldCloseEarly && outcome.isValidToSell) {
                                val sold = derivApiClient.sellContract(
                                    appId = settings.derivAppId,
                                    apiToken = settings.derivApiToken,
                                    contractId = trade.contractId
                                ).getOrNull()
                                if (sold != null) {
                                    val exitPnl = sold.soldFor - trade.stakeUsd
                                    _managedTradeNote.value = "⚡ ${mgmt.reversalReasonArabic}"
                                    _pendingProfitLockHalfTrade.value = null
                                    _guardianAgentState.value = _guardianAgentState.value.copy(
                                        isActive = true,
                                        statusLabelArabic = "إغلاق انعكاس مبكر ⚡",
                                        activeContractId = null,
                                        detailArabic = mgmt.reversalReasonArabic
                                    )
                                    finalizeSettledTrade(
                                        trade = trade,
                                        settings = settings,
                                        agentType = agentType,
                                        isWin = exitPnl >= 0.0,
                                        profit = exitPnl,
                                        entrySpot = outcome.entrySpot,
                                        exitSpot = outcome.currentSpot,
                                        reasonNote = mgmt.reversalReasonArabic,
                                        candlesForLesson = latestCandles
                                    )
                                    return@launch
                                }
                            }
                        }
                    }
                }
                // Release active lock if contract check timed out
                updateAgentState(agentType) {
                    it.copy(
                        activeContractId = null,
                        status = if (it.isRunning) AgentStatus.SCANNING else AgentStatus.STOPPED
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } finally {
                breakEvenActivatedContracts.remove(trade.contractId)
                promptedHalfProfitContracts.remove(trade.contractId)
                if (_pendingProfitLockHalfTrade.value?.contractId == trade.contractId) {
                    _pendingProfitLockHalfTrade.value = null
                }
                monitorJobs.remove(trade.id)
            }
        }
    }

    private suspend fun finalizeSettledTrade(
        trade: BotTradeEntity,
        settings: AppSettings,
        agentType: BotAgentType,
        isWin: Boolean,
        profit: Double,
        entrySpot: Double,
        exitSpot: Double,
        reasonNote: String?,
        candlesForLesson: List<com.example.model.Candle> = emptyList()
    ) {
        val updated = trade.copy(
            status = if (isWin) BotTradeStatus.WIN.name else BotTradeStatus.LOSS.name,
            pnlUsd = profit,
            entryPrice = if (entrySpot > 0.0) entrySpot else trade.entryPrice,
            exitPrice = exitSpot,
            closedAtMillis = System.currentTimeMillis()
        )
        tradeRepository.update(updated)
        _guardianAgentState.value = _guardianAgentState.value.copy(
            isActive = true,
            statusLabelArabic = "حماية نشطة",
            activeContractId = null,
            detailArabic = reasonNote ?: if (isWin) {
                "أُغلق العقد ${trade.contractId} بربح +$${String.format(Locale.US, "%.2f", profit)}"
            } else {
                "أُغلق العقد ${trade.contractId} بخسارة $${String.format(Locale.US, "%.2f", profit)} — تم استخلاص درس تعليمي"
            }
        )
        updateAgentState(agentType) {
            it.copy(
                activeContractId = null,
                status = if (it.isRunning) AgentStatus.SCANNING else AgentStatus.STOPPED,
                statusDetailArabic = reasonNote ?: if (isWin) {
                    "أغلقت الصفقة بربح +$${String.format(Locale.US, "%.2f", profit)}"
                } else {
                    "أغلقت الصفقة بخسارة $${String.format(Locale.US, "%.2f", profit)}"
                }
            )
        }
        sendTradeClosedTelegram(settings, updated, reasonNote)

        // 4. Evolution: learn & adjust thresholds + SQLite 8-filter weights after EVERY closed trade
        sciFiRepository?.evolveFromCompletedTrade(
            isWin = isWin,
            timeframeLabel = trade.timeframe
        )
        centralEngine?.recordTradeOutcomeAndLearn(
            isWin = isWin,
            symbol = trade.symbol,
            pnlUsd = profit
        )

        if (!isWin) {
            val tf = if (agentType == BotAgentType.SCALPER) Timeframe.M5 else Timeframe.M15
            val candles = if (candlesForLesson.isNotEmpty()) {
                candlesForLesson
            } else {
                derivApiClient.fetchCandlesByDerivSymbol(
                    derivSymbol = trade.derivSymbol,
                    displaySymbol = trade.symbol,
                    timeframe = tf,
                    appId = settings.derivAppId,
                    apiToken = settings.derivApiToken
                ).getOrNull()?.candles.orEmpty()
            }
            val inst = InstrumentCatalog.findBySymbol(trade.symbol)
            val newsShield = runCatching {
                newsRepository.evaluateNewsShield(inst, settings.newsShieldEnabled)
            }.getOrNull()
            val lesson = AutonomousAgentEngine.analyzeLossLesson(
                symbol = trade.symbol,
                contractType = trade.contractType,
                pnlUsd = profit,
                entryPrice = updated.entryPrice,
                candles = candles,
                newsShield = newsShield,
                filterSummary = trade.filterSummary
            )
            val apology = BeastSovereignEngine.createMistakeApology(trade.symbol, lesson)
            sciFiRepository?.prependTradingLesson(lesson)
            sciFiRepository?.prependApology(apology)
            sciFiRepository?.appendSubconsciousMemory(
                SubconsciousMemoryEntry(
                    id = apology.id,
                    type = SubconsciousMemoryType.APOLOGY,
                    symbol = trade.symbol,
                    title = "اعتذار وتعلّم من بوت ${trade.symbol}",
                    content = apology.apologyArabic,
                    timestampMillis = apology.id,
                    timestampDisplay = apology.timestampDisplay
                )
            )
        }

        // Check 5% Daily Loss Circuit Breaker immediately after trade settlement
        evaluateAndEnforceDailyLossGuard(settings)
    }

    private suspend fun evaluateAndEnforceDailyLossGuard(settings: AppSettings): DailyLossGuardState {
        val persisted = sciFiRepository?.stateFlow?.first() ?: SciFiPersistedState()
        val effectiveBalance = _accountInfo.value?.balance?.takeIf { it > 0.0 }
            ?: settings.accountBalanceUsd.toDouble().coerceAtLeast(10.0)
        val trades = tradeRepository.allTrades.first()
        val now = System.currentTimeMillis()
        val guard = AutonomousAgentEngine.evaluateDailyLossGuard(
            trades = trades,
            accountBalanceUsd = effectiveBalance,
            nowMillis = now,
            existingHaltedUntilMillis = persisted.autonomousHaltedUntilMillis
        )
        if (guard.isHalted) {
            if (persisted.autonomousHaltedUntilMillis <= now || persisted.autonomousDailyLossNotifiedDay != guard.dayKeyUtc) {
                sciFiRepository?.saveAutonomousHalt(guard.haltedUntilMillis, guard.dayKeyUtc)
                if (settings.telegramBotToken.isNotBlank() && settings.telegramChatId.isNotBlank()) {
                    telegramRepository.sendBotNotification(
                        settings.telegramBotToken,
                        settings.telegramChatId,
                        TELEGRAM_DAILY_LOSS_5_PERCENT_ALERT
                    )
                }
            }
            stopBothAgents()
            sciFiRepository?.setAutonomousModeEnabled(false)
            autonomousJob?.cancel()
            autonomousJob = null
            _autonomousStatusArabic.value = TELEGRAM_DAILY_LOSS_5_PERCENT_ALERT
        }
        return guard
    }

    private suspend fun sendTradeOpenedTelegram(
        settings: AppSettings,
        trade: BotTradeEntity,
        isAutonomous: Boolean
    ) {
        if (settings.telegramBotToken.isBlank() || settings.telegramChatId.isBlank()) return
        val agentTitle = when {
            isAutonomous -> "الوكيل المستقل BEAST (24/7)"
            trade.agentType == BotAgentType.SCALPER.name -> "الوكيل 1 • السكالبر (5m)"
            else -> "الوكيل 2 • متداول السوينغ (15m)"
        }
        val dirEmoji = if (trade.contractType == "CALL") "🟢 CALL (صعود)" else "🔴 PUT (هبوط)"
        val text = buildString {
            appendLine("🤖 فتح صفقة جديدة — بوت Deriv")
            appendLine("⚡ الوكيل: $agentTitle")
            appendLine("📌 الزوج: ${trade.symbol} (${trade.timeframe}) • الوضع: ${trade.accountMode}")
            appendLine("📊 النوع: $dirEmoji")
            appendLine("💵 المبلغ: $${String.format(Locale.US, "%.2f", trade.stakeUsd)} • العائد المتوقع: $${String.format(Locale.US, "%.2f", trade.payoutUsd)}")
            appendLine("🎯 سعر الدخول: ${trade.entryPrice}")
            append("🆔 رقم العقد: ${trade.contractId}")
        }
        telegramRepository.sendBotNotification(settings.telegramBotToken, settings.telegramChatId, text)
    }

    private suspend fun sendTradeClosedTelegram(
        settings: AppSettings,
        trade: BotTradeEntity,
        reasonNote: String? = null
    ) {
        if (settings.telegramBotToken.isBlank() || settings.telegramChatId.isBlank()) return
        val agentTitle = if (trade.agentType == BotAgentType.SCALPER.name) {
            "الوكيل 1 • السكالبر (5m)"
        } else {
            "الوكيل 2 • متداول السوينغ (15m)"
        }
        val isWin = trade.status == BotTradeStatus.WIN.name
        val header = if (isWin) "✅ إغلاق صفقة رابحة!" else "❌ إغلاق صفقة خاسرة"
        val pnlStr = "${if (trade.pnlUsd >= 0) "+" else ""}$${String.format(Locale.US, "%.2f", trade.pnlUsd)}"
        val text = buildString {
            appendLine("$header — بوت Deriv")
            appendLine("⚡ الوكيل: $agentTitle")
            appendLine("📌 الزوج: ${trade.symbol} • النوع: ${trade.contractType} (${trade.accountMode})")
            appendLine("💰 صافي الربح/الخسارة (P/L): $pnlStr")
            appendLine("🏁 سعر الإغلاق: ${trade.exitPrice ?: trade.entryPrice}")
            if (!reasonNote.isNullOrBlank()) {
                appendLine("🛡️ ملاحظة الإدارة: $reasonNote")
            }
            append("🆔 رقم العقد: ${trade.contractId}")
        }
        telegramRepository.sendBotNotification(settings.telegramBotToken, settings.telegramChatId, text)
    }

    private fun updateAgentState(
        agentType: BotAgentType,
        transform: (AgentRuntimeState) -> AgentRuntimeState
    ) {
        if (agentType == BotAgentType.SCALPER) {
            _scalperState.value = transform(_scalperState.value)
        } else {
            _swingState.value = transform(_swingState.value)
        }
    }

    override fun onCleared() {
        scalperJob?.cancel()
        swingJob?.cancel()
        autonomousJob?.cancel()
        monitorJobs.values.forEach { it.cancel() }
        super.onCleared()
    }

    class Factory(
        private val derivApiClient: DerivApiClient,
        private val botEngine: MultiAgentBotEngine,
        private val tradeRepository: BotTradeRepository,
        private val settingsRepository: SettingsRepository,
        private val telegramRepository: TelegramRepository,
        private val sciFiRepository: SciFiPlatformRepository? = null,
        private val newsRepository: NewsRepository = NewsRepository(),
        private val centralEngine: CentralEngine? = null
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return MultiAgentBotViewModel(
                derivApiClient = derivApiClient,
                botEngine = botEngine,
                tradeRepository = tradeRepository,
                settingsRepository = settingsRepository,
                telegramRepository = telegramRepository,
                sciFiRepository = sciFiRepository,
                newsRepository = newsRepository,
                centralEngine = centralEngine
            ) as T
        }
    }
}

