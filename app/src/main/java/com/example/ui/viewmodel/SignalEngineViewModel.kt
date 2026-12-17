package com.example.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.central.CentralEngine
import com.example.central.CentralEngineSnapshot
import com.example.data.local.AppSettings
import com.example.data.local.SettingsRepository
import com.example.data.remote.BotSignalBackendService
import com.example.data.remote.MarketDataRepository
import com.example.data.remote.NewsRepository
import com.example.data.remote.TelegramRepository
import com.example.domain.BeastSovereignEngine
import com.example.domain.BrutalHonestyEngine
import com.example.domain.HonestTradeAssessment
import com.example.domain.NIGHT_VISION_WATCHMAN_ARABIC
import com.example.domain.NightVisionState
import com.example.model.GatekeeperStatus
import com.example.domain.PriceAccuracyResult
import com.example.domain.TechnicalIndicatorEngine
import com.example.domain.evaluatePriceAccuracy
import com.example.model.Candle
import com.example.model.CurrencyStrengthDashboard
import com.example.model.InstrumentCatalog
import com.example.model.InstrumentCategory
import com.example.model.MarketDataProvider
import com.example.model.MarketSentimentLevel
import com.example.model.NewsShieldState
import com.example.model.NewsShieldStatus
import com.example.model.SignalDirection
import com.example.model.SignalResult
import com.example.model.SimulatedTrade
import com.example.model.SimulatedTradeStatus
import com.example.model.Timeframe
import com.example.model.TradingInstrument
import com.example.model.TradingSessionInfo
import com.example.model.formatPrice
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import kotlin.math.max

enum class SignalInputMode(val arabicLabel: String) {
    LIVE_MARKET("السوق المباشر"),
    MANUAL_PRICE("إدخال السعر يدوياً")
}

enum class IndicatorDisplayMode(val arabicLabel: String) {
    ALL("كل المؤشرات"),
    RSI_ONLY("RSI فقط")
}

sealed interface SignalUiState {
    data object Loading : SignalUiState
    data class Success(
        val signal: SignalResult,
        val candles: List<Candle>,
        val recommendedLotSize: Double
    ) : SignalUiState
    data class Error(val message: String) : SignalUiState
}

sealed interface CurrencyStrengthState {
    data object Idle : CurrencyStrengthState
    data object Loading : CurrencyStrengthState
    data class Ready(val dashboard: CurrencyStrengthDashboard) : CurrencyStrengthState
    data class Error(val message: String) : CurrencyStrengthState
}

class SignalEngineViewModel(
    private val marketDataRepository: MarketDataRepository,
    private val newsRepository: NewsRepository,
    private val telegramRepository: TelegramRepository,
    private val indicatorEngine: TechnicalIndicatorEngine,
    private val settingsRepository: SettingsRepository,
    private val botSignalBackendService: BotSignalBackendService = BotSignalBackendService(
        marketDataRepository = marketDataRepository,
        indicatorEngine = indicatorEngine
    ),
    private val centralEngine: CentralEngine? = null
) : ViewModel() {

    val centralEngineSnapshot: StateFlow<CentralEngineSnapshot>? = centralEngine?.snapshot

    fun toggleCentralAutoExecution(enabled: Boolean) {
        centralEngine?.setAutoExecutionEnabled(enabled)
    }

    private val _inputMode = MutableStateFlow(SignalInputMode.LIVE_MARKET)
    val inputMode: StateFlow<SignalInputMode> = _inputMode.asStateFlow()

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _selectedCategory = MutableStateFlow(InstrumentCategory.ALL)
    val selectedCategory: StateFlow<InstrumentCategory> = _selectedCategory.asStateFlow()

    private val _selectedInstrument = MutableStateFlow(InstrumentCatalog.all.first())
    val selectedInstrument: StateFlow<TradingInstrument> = _selectedInstrument.asStateFlow()

    private val _selectedTimeframe = MutableStateFlow(Timeframe.H1)
    val selectedTimeframe: StateFlow<Timeframe> = _selectedTimeframe.asStateFlow()

    private val _mt5SyncInput = MutableStateFlow("")
    val mt5SyncInput: StateFlow<String> = _mt5SyncInput.asStateFlow()

    // Manual price entry fields
    private val _manualPriceInput = MutableStateFlow("")
    val manualPriceInput: StateFlow<String> = _manualPriceInput.asStateFlow()

    private val _manualHighInput = MutableStateFlow("")
    val manualHighInput: StateFlow<String> = _manualHighInput.asStateFlow()

    private val _manualLowInput = MutableStateFlow("")
    val manualLowInput: StateFlow<String> = _manualLowInput.asStateFlow()

    private val _manualPrevCloseInput = MutableStateFlow("")
    val manualPrevCloseInput: StateFlow<String> = _manualPrevCloseInput.asStateFlow()

    private val _newsShieldState = MutableStateFlow(
        NewsShieldState(
            status = NewsShieldStatus.SAFE,
            headlineArabic = "فلتر الأخبار آمن",
            detailArabic = "جاري فحص المفكرة الاقتصادية المباشرة..."
        )
    )
    val newsShieldState: StateFlow<NewsShieldState> = _newsShieldState.asStateFlow()

    private val _currencyStrengthState = MutableStateFlow<CurrencyStrengthState>(CurrencyStrengthState.Idle)
    val currencyStrengthState: StateFlow<CurrencyStrengthState> = _currencyStrengthState.asStateFlow()

    private val _telegramFeedback = MutableStateFlow<String?>(null)
    val telegramFeedback: StateFlow<String?> = _telegramFeedback.asStateFlow()

    private val _sendingTelegram = MutableStateFlow(false)
    val sendingTelegram: StateFlow<Boolean> = _sendingTelegram.asStateFlow()

    private val _settingsState = MutableStateFlow(AppSettings())
    val settingsState: StateFlow<AppSettings> = _settingsState.asStateFlow()

    val filteredInstruments: StateFlow<List<TradingInstrument>> = combine(
        _searchQuery,
        _selectedCategory
    ) { query, category ->
        val q = query.trim().lowercase()
        InstrumentCatalog.all.filter { item ->
            val matchesCategory = category == InstrumentCategory.ALL || item.category == category
            val matchesQuery = q.isEmpty() ||
                item.symbol.lowercase().contains(q) ||
                item.arabicName.lowercase().contains(q)
            matchesCategory && matchesQuery
        }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = InstrumentCatalog.all
    )

    private val _signalState = MutableStateFlow<SignalUiState>(SignalUiState.Loading)
    val signalState: StateFlow<SignalUiState> = _signalState.asStateFlow()

    private val _autoStreamEnabled = MutableStateFlow(true)
    val autoStreamEnabled: StateFlow<Boolean> = _autoStreamEnabled.asStateFlow()

    private val _candleCountdownText = MutableStateFlow("00:00:00")
    val candleCountdownText: StateFlow<String> = _candleCountdownText.asStateFlow()

    private val _lastTickClockText = MutableStateFlow("")
    val lastTickClockText: StateFlow<String> = _lastTickClockText.asStateFlow()

    private val _marketSentiment = MutableStateFlow(MarketSentimentLevel.CALM)
    val marketSentiment: StateFlow<MarketSentimentLevel> = _marketSentiment.asStateFlow()

    private val _shockEffectEventId = MutableStateFlow(0)
    val shockEffectEventId: StateFlow<Int> = _shockEffectEventId.asStateFlow()

    private val _simulatedTrade = MutableStateFlow<SimulatedTrade?>(null)
    val simulatedTrade: StateFlow<SimulatedTrade?> = _simulatedTrade.asStateFlow()

    private val _isSoundEnabled = MutableStateFlow(true)
    val isSoundEnabled: StateFlow<Boolean> = _isSoundEnabled.asStateFlow()

    private val _priceAccuracyStatus = MutableStateFlow<PriceAccuracyResult?>(null)
    val priceAccuracyStatus: StateFlow<PriceAccuracyResult?> = _priceAccuracyStatus.asStateFlow()

    private val _nightVisionOverride = MutableStateFlow<Boolean?>(null)
    private val _nightVisionState = MutableStateFlow(
        BeastSovereignEngine.evaluateNightVision(currentUtcHour())
    )
    val nightVisionState: StateFlow<NightVisionState> = _nightVisionState.asStateFlow()

    private val _honestyOppositionEvent = MutableStateFlow<Pair<Long, HonestTradeAssessment>?>(null)
    val honestyOppositionEvent: StateFlow<Pair<Long, HonestTradeAssessment>?> = _honestyOppositionEvent.asStateFlow()

    private val _indicatorDisplayMode = MutableStateFlow(IndicatorDisplayMode.ALL)
    val indicatorDisplayMode: StateFlow<IndicatorDisplayMode> = _indicatorDisplayMode.asStateFlow()

    fun setIndicatorDisplayMode(mode: IndicatorDisplayMode) {
        _indicatorDisplayMode.value = mode
    }

    fun dismissHonestyOpposition() {
        _honestyOppositionEvent.value = null
    }

    private var defaultsApplied = false
    private var fetchJob: Job? = null
    private var newsJob: Job? = null
    private var cachedSymbol: String = ""
    private var cachedTimeframe: Timeframe? = null
    private var cachedCandles: List<Candle> = emptyList()
    private var lastShockSignature: String = ""
    private val brokerReferencePrices = mutableMapOf<String, Double>()
    private var latestFeedBrokerReferencePrice: Double? = null

    init {
        viewModelScope.launch {
            settingsRepository.settingsFlow
                .distinctUntilChanged()
                .collect { settings ->
                    _settingsState.value = settings
                    if (!defaultsApplied) {
                        defaultsApplied = true
                        _selectedInstrument.value = InstrumentCatalog.findBySymbol(settings.defaultSymbol)
                        _selectedTimeframe.value = Timeframe.fromShortLabel(settings.defaultTimeframe)
                    }
                    if (_inputMode.value == SignalInputMode.LIVE_MARKET) {
                        refreshSignal()
                    }
                    refreshNewsShield()
                }
        }
        loadCurrencyStrength()
        startLiveCountdownAndStream()
    }

    fun toggleAutoStream() {
        _autoStreamEnabled.value = !_autoStreamEnabled.value
    }

    fun toggleSound() {
        _isSoundEnabled.value = !_isSoundEnabled.value
    }

    fun openSimulatedTrade() {
        tryOpenHonestSimulatedTrade(requestedDirection = null, hasDangerNews = false)
    }

    fun tryOpenHonestSimulatedTrade(
        requestedDirection: SignalDirection? = null,
        hasDangerNews: Boolean = false
    ): HonestTradeAssessment {
        val currentSuccess = _signalState.value as? SignalUiState.Success
        val sig = currentSuccess?.signal
        val assessment = BrutalHonestyEngine.evaluateTradeDecision(
            signal = sig,
            requestedDirection = requestedDirection,
            sentiment = _marketSentiment.value,
            hasDangerNews = hasDangerNews
        )
        _honestyOppositionEvent.value = System.currentTimeMillis() to assessment
        if (!assessment.isApproved || currentSuccess == null || sig == null) {
            return assessment
        }

        val effectiveDir = when (val req = requestedDirection ?: sig.direction) {
            SignalDirection.NEUTRAL -> if (sig.takeProfit >= sig.entryPrice) SignalDirection.BULLISH else SignalDirection.BEARISH
            else -> req
        }
        val entry = sig.currentPrice
        val riskDist = kotlin.math.abs(sig.entryPrice - sig.stopLoss).coerceAtLeast(sig.instrument.pipSize * 4.0)
        val rewardDist = kotlin.math.abs(sig.takeProfit - sig.entryPrice).coerceAtLeast(riskDist * 1.5)
        val sl = if (effectiveDir == SignalDirection.BULLISH) entry - riskDist else entry + riskDist
        val tp = if (effectiveDir == SignalDirection.BULLISH) entry + rewardDist else entry - rewardDist

        _simulatedTrade.value = SimulatedTrade(
            id = System.currentTimeMillis(),
            symbol = sig.instrument.symbol,
            decimals = sig.instrument.decimals,
            direction = effectiveDir,
            entryPrice = entry,
            currentPrice = entry,
            stopLoss = sl,
            takeProfit = tp,
            lotSize = currentSuccess.recommendedLotSize.coerceAtLeast(0.01),
            pnlUsd = 0.0,
            status = SimulatedTradeStatus.OPEN
        )
        return assessment
    }

    fun closeSimulatedTrade() {
        _simulatedTrade.value = null
    }

    fun closeHalfSimulatedTrade() {
        val current = _simulatedTrade.value ?: return
        if (current.status != SimulatedTradeStatus.OPEN || current.halfClosed) return
        val halfPnl = current.pnlUsd * 0.5
        val remainingLot = (current.lotSize * 0.5).coerceAtLeast(0.01)
        val breakEvenSl = when (current.direction) {
            SignalDirection.BULLISH -> max(current.stopLoss, current.entryPrice)
            SignalDirection.BEARISH -> kotlin.math.min(current.stopLoss, current.entryPrice)
            SignalDirection.NEUTRAL -> current.stopLoss
        }
        _simulatedTrade.value = current.copy(
            lotSize = remainingLot,
            stopLoss = breakEvenSl,
            pnlUsd = current.realizedPartialPnlUsd + halfPnl + (current.pnlUsd - current.realizedPartialPnlUsd) * 0.5,
            realizedPartialPnlUsd = current.realizedPartialPnlUsd + halfPnl,
            halfClosed = true,
            promptedHalfClose = true
        )
    }

    fun dismissHalfClosePrompt() {
        val current = _simulatedTrade.value ?: return
        if (current.status != SimulatedTradeStatus.OPEN) return
        _simulatedTrade.value = current.copy(promptedHalfClose = true)
    }

    fun setNightVisionOverride(forceActive: Boolean?) {
        _nightVisionOverride.value = forceActive
        _nightVisionState.value = BeastSovereignEngine.evaluateNightVision(
            utcHour = currentUtcHour(),
            candles = cachedCandles,
            isWatchmanOverrideEnabled = forceActive
        )
        if (!_nightVisionState.value.signalsSuppressed && _inputMode.value == SignalInputMode.LIVE_MARKET) {
            refreshSignal(bypassNewsShield = false, silent = false)
        }
    }

    fun refreshSimulatedTradeTick() {
        val trade = _simulatedTrade.value ?: return
        if (trade.status != SimulatedTradeStatus.OPEN) return
        val instrument = InstrumentCatalog.findBySymbol(trade.symbol)
        val settings = _settingsState.value
        viewModelScope.launch {
            val res = marketDataRepository.fetchCandles(
                instrument = instrument,
                timeframe = _selectedTimeframe.value,
                provider = settings.dataProvider,
                twelveDataApiKey = settings.twelveDataApiKey,
                derivAppId = settings.derivAppId,
                derivApiToken = settings.derivApiToken,
                preferFreeFeed = settings.preferFreeLiveFeed
            )
            res.getOrNull()?.candles?.lastOrNull()?.close?.let { latestClose ->
                updateSimulatedTradePrice(latestClose, instrument)
            }
        }
    }

    private fun updateSimulatedTradePrice(newPrice: Double, instrument: TradingInstrument) {
        val current = _simulatedTrade.value ?: return
        if (current.status != SimulatedTradeStatus.OPEN) return
        if (!current.symbol.equals(instrument.symbol, ignoreCase = true)) return

        val updated = evaluateSimulatedTradeTick(
            trade = current,
            newPrice = newPrice,
            instrument = instrument,
            enableProfitLock80AutoClose = true
        )
        _simulatedTrade.value = updated
        if (updated.status != SimulatedTradeStatus.OPEN) {
            val won = updated.status == SimulatedTradeStatus.HIT_TARGET
            botSignalBackendService.recordTradeOutcome(
                symbol = updated.symbol,
                isWin = won
            )
            if (centralEngine != null) {
                val activeFilters = (_signalState.value as? SignalUiState.Success)?.signal?.safetyFilters.orEmpty()
                viewModelScope.launch {
                    centralEngine.recordTradeOutcomeAndLearn(
                        isWin = won,
                        symbol = updated.symbol,
                        filterResults = activeFilters,
                        pnlUsd = updated.pnlUsd
                    )
                }
            }
        }
    }

    private fun recomputePriceAccuracy(signal: SignalResult, overrideBrokerPrice: Double? = null) {
        val typedMt5 = parseLocalizedDouble(_mt5SyncInput.value)?.takeIf { it > 0.0 }
        val effectiveBrokerPrice = overrideBrokerPrice
            ?: typedMt5
            ?: brokerReferencePrices[signal.instrument.symbol]
            ?: latestFeedBrokerReferencePrice
        _priceAccuracyStatus.value = evaluatePriceAccuracy(
            appPrice = signal.currentPrice,
            brokerPrice = effectiveBrokerPrice
        )
    }

    private fun onSignalUpdated(
        signal: SignalResult,
        candles: List<Candle>,
        recommendedLot: Double,
        isSilent: Boolean,
        brokerRefOverride: Double? = null,
        bypassNightVision: Boolean = false
    ) {
        val nvState = BeastSovereignEngine.evaluateNightVision(
            utcHour = currentUtcHour(),
            candles = candles,
            isWatchmanOverrideEnabled = _nightVisionOverride.value
        )
        _nightVisionState.value = nvState

        centralEngine?.syncSignalFromExternalUpdate(signal, candles, _newsShieldState.value)
        val syncedSignal = centralEngine?.snapshot?.value?.latestSignal
            ?.takeIf { it.instrument.symbol == signal.instrument.symbol && it.timeframe == signal.timeframe }
            ?: signal
        val effectiveSignal = if (nvState.signalsSuppressed && !bypassNightVision) {
            syncedSignal.copy(
                direction = SignalDirection.NEUTRAL,
                gatekeeperStatus = GatekeeperStatus.BLOCKED,
                summaryArabic = "🌙 الرؤية الليلية (وضع الحارس): $NIGHT_VISION_WATCHMAN_ARABIC",
                strongForecastArabic = "جلسة هادئة (${nvState.sessionLabelArabic}) — بيست يراقب السوق بصمت."
            )
        } else {
            syncedSignal
        }

        recomputePriceAccuracy(effectiveSignal, overrideBrokerPrice = brokerRefOverride)
        _signalState.value = SignalUiState.Success(
            signal = effectiveSignal,
            candles = candles,
            recommendedLotSize = recommendedLot
        )
        _marketSentiment.value = computeMarketSentiment(effectiveSignal)

        val signature = "${effectiveSignal.instrument.symbol}_${effectiveSignal.timeframe.shortLabel}_${effectiveSignal.direction.name}_${effectiveSignal.confidencePercent}"
        val blocked = (_priceAccuracyStatus.value?.isBlocked == true) || effectiveSignal.isBlockedByGatekeepers
        if (!blocked && effectiveSignal.confidencePercent >= 90 && effectiveSignal.direction != SignalDirection.NEUTRAL) {
            if (!isSilent || signature != lastShockSignature) {
                lastShockSignature = signature
                _shockEffectEventId.value += 1
            }
        } else {
            lastShockSignature = ""
        }

        if (!blocked) {
            updateSimulatedTradePrice(effectiveSignal.currentPrice, effectiveSignal.instrument)
        }
        refreshAdvancedNewsImpact(effectiveSignal, candles)
    }

    private fun startLiveCountdownAndStream() {
        val clockFormat = SimpleDateFormat("HH:mm:ss", Locale.US)
        viewModelScope.launch {
            while (isActive) {
                val tfSec = _selectedTimeframe.value.seconds.toLong().coerceAtLeast(60L)
                val nowSec = System.currentTimeMillis() / 1000L
                val remSec = (tfSec - (nowSec % tfSec)).coerceAtLeast(1L)
                val hrs = remSec / 3600L
                val mins = (remSec % 3600L) / 60L
                val secs = remSec % 60L
                _candleCountdownText.value = if (hrs >= 24L) {
                    val days = hrs / 24L
                    String.format(Locale.US, "%dd %02d:%02d", days, hrs % 24L, mins)
                } else {
                    String.format(Locale.US, "%02d:%02d:%02d", hrs, mins, secs)
                }
                delay(1_000L)
            }
        }

        viewModelScope.launch {
            while (isActive) {
                val s = _settingsState.value
                val intervalMs = when {
                    s.preferFreeLiveFeed || s.dataProvider == MarketDataProvider.FREE_LIVE -> 8_000L
                    s.dataProvider == MarketDataProvider.DERIV -> 6_000L
                    else -> 28_000L
                }
                delay(intervalMs)
                if (_autoStreamEnabled.value &&
                    _inputMode.value == SignalInputMode.LIVE_MARKET &&
                    _signalState.value is SignalUiState.Success &&
                    _newsShieldState.value.status != NewsShieldStatus.LOCKED_IMMINENT
                ) {
                    _lastTickClockText.value = clockFormat.format(Date())
                    refreshSignal(bypassNewsShield = false, silent = true)
                }
            }
        }
    }

    fun onInputModeChanged(mode: SignalInputMode) {
        if (_inputMode.value == mode) return
        _inputMode.value = mode
        if (mode == SignalInputMode.LIVE_MARKET) {
            refreshSignal()
        } else {
            val latestPrice = cachedCandles.lastOrNull()?.close
            if (_manualPriceInput.value.isBlank() && latestPrice != null) {
                _manualPriceInput.value = formatPrice(latestPrice, _selectedInstrument.value.decimals)
            }
        }
    }

    fun onSearchQueryChanged(query: String) {
        _searchQuery.value = query
    }

    fun onCategorySelected(category: InstrumentCategory) {
        _selectedCategory.value = category
    }

    fun onInstrumentSelected(instrument: TradingInstrument) {
        _selectedInstrument.value = instrument
        latestFeedBrokerReferencePrice = null
        _mt5SyncInput.value = brokerReferencePrices[instrument.symbol]
            ?.let { formatPrice(it, instrument.decimals) }
            .orEmpty()
        refreshNewsShield()
        if (_inputMode.value == SignalInputMode.LIVE_MARKET) {
            refreshSignal()
        } else if (_manualPriceInput.value.isNotBlank()) {
            analyzeManualPrice()
        }
    }

    fun selectPairBySymbol(symbol: String) {
        val instrument = InstrumentCatalog.findBySymbol(symbol)
        onInstrumentSelected(instrument)
    }

    fun onTimeframeSelected(timeframe: Timeframe) {
        _selectedTimeframe.value = timeframe
        if (_inputMode.value == SignalInputMode.LIVE_MARKET) {
            refreshSignal()
        } else if (_manualPriceInput.value.isNotBlank()) {
            analyzeManualPrice()
        }
    }

    fun analyzeByVoice(symbol: String?, timeframe: Timeframe?) {
        if (!symbol.isNullOrBlank()) {
            val inst = InstrumentCatalog.findBySymbol(symbol)
            _selectedInstrument.value = inst
            latestFeedBrokerReferencePrice = null
            _mt5SyncInput.value = brokerReferencePrices[inst.symbol]
                ?.let { formatPrice(it, inst.decimals) }
                .orEmpty()
        }
        if (timeframe != null) {
            _selectedTimeframe.value = timeframe
        }
        _inputMode.value = SignalInputMode.LIVE_MARKET
        refreshNewsShield()
        refreshSignal(bypassNewsShield = true, silent = false)
    }

    fun onMt5SyncInputChanged(value: String) {
        _mt5SyncInput.value = value
        val currentSuccess = _signalState.value as? SignalUiState.Success ?: return
        recomputePriceAccuracy(currentSuccess.signal)
    }

    fun applyMt5SyncPrice(customPriceText: String? = null) {
        val rawText = customPriceText ?: _mt5SyncInput.value
        val parsed = parseLocalizedDouble(rawText) ?: return
        if (parsed <= 0.0) return

        val inst = _selectedInstrument.value
        brokerReferencePrices[inst.symbol] = parsed
        latestFeedBrokerReferencePrice = parsed
        _mt5SyncInput.value = formatPrice(parsed, inst.decimals)

        val currentSuccess = _signalState.value as? SignalUiState.Success
        if (currentSuccess != null) {
            val synced = indicatorEngine.syncWithBrokerPrice(currentSuccess.signal, parsed)
            val lot = computeLot(synced)
            onSignalUpdated(synced, currentSuccess.candles, lot, isSilent = false, brokerRefOverride = parsed)
        } else {
            // If no signal is loaded yet, generate from manual price directly
            _manualPriceInput.value = rawText
            analyzeManualPrice()
        }
    }

    fun onManualPriceChanged(value: String) {
        _manualPriceInput.value = value
    }

    fun onManualHighChanged(value: String) {
        _manualHighInput.value = value
    }

    fun onManualLowChanged(value: String) {
        _manualLowInput.value = value
    }

    fun onManualPrevCloseChanged(value: String) {
        _manualPrevCloseInput.value = value
    }

    fun refreshNewsShield() {
        newsJob?.cancel()
        val instrument = _selectedInstrument.value
        val shieldEnabled = _settingsState.value.newsShieldEnabled
        newsJob = viewModelScope.launch {
            val baseState = newsRepository.evaluateNewsShield(
                instrument = instrument,
                shieldEnabled = shieldEnabled
            )
            val currentSuccess = _signalState.value as? SignalUiState.Success
            val atr = currentSuccess?.signal?.indicators?.atr14 ?: 0.0
            val candles = currentSuccess?.candles ?: cachedCandles
            val advanced = newsRepository.buildAdvancedNewsImpact(
                newsState = baseState,
                selectedInstrument = instrument,
                candles = candles,
                atr14 = atr
            )
            _newsShieldState.value = baseState.copy(advancedImpact = advanced)
        }
    }

    private fun refreshAdvancedNewsImpact(signal: SignalResult, candles: List<Candle>) {
        val currentNews = _newsShieldState.value
        val advanced = newsRepository.buildAdvancedNewsImpact(
            newsState = currentNews,
            selectedInstrument = signal.instrument,
            candles = candles,
            atr14 = signal.indicators.atr14
        )
        _newsShieldState.value = currentNews.copy(advancedImpact = advanced)
    }

    fun loadCurrencyStrength() {
        viewModelScope.launch {
            _currencyStrengthState.value = CurrencyStrengthState.Loading
            val res = marketDataRepository.fetchCurrencyStrengthDashboard()
            _currencyStrengthState.value = res.fold(
                onSuccess = { CurrencyStrengthState.Ready(it) },
                onFailure = { CurrencyStrengthState.Error(it.localizedMessage ?: "تعذر تحميل قوة العملات.") }
            )
        }
    }

    fun sendCurrentSignalToTelegram() {
        if (_nightVisionState.value.signalsSuppressed) {
            _telegramFeedback.value = "🌙 وضع الحارس الليلي: $NIGHT_VISION_WATCHMAN_ARABIC"
            return
        }
        val currentSuccess = _signalState.value as? SignalUiState.Success ?: return
        if (currentSuccess.signal.isBlockedByGatekeepers) {
            _telegramFeedback.value = if (currentSuccess.signal.isWeekendClosed) {
                "🏖️ السوق مغلق (عطلة نهاية الأسبوع) — ⏸️ السوق مغلق أو الفلاتر غير مكتملة"
            } else {
                "⏸️ السوق مغلق أو الفلاتر غير مكتملة"
            }
            return
        }
        val settings = _settingsState.value
        viewModelScope.launch {
            _sendingTelegram.value = true
            _telegramFeedback.value = null
            val res = telegramRepository.sendSignalAlert(
                botToken = settings.telegramBotToken,
                chatId = settings.telegramChatId,
                signal = currentSuccess.signal,
                recommendedLotSize = currentSuccess.recommendedLotSize
            )
            _sendingTelegram.value = false
            _telegramFeedback.value = res.fold(
                onSuccess = { it },
                onFailure = { it.localizedMessage ?: "فشل الإرسال لتيليجرام." }
            )
        }
    }

    fun clearTelegramFeedback() {
        _telegramFeedback.value = null
    }

    fun analyzeManualPrice() {
        val price = parseLocalizedDouble(_manualPriceInput.value)
        if (price == null || price <= 0.0) {
            _signalState.value = SignalUiState.Error("يرجى إدخال سعر صحيح أكبر من صفر (مثال: 3874.06).")
            return
        }
        val optHigh = parseLocalizedDouble(_manualHighInput.value)
        val optLow = parseLocalizedDouble(_manualLowInput.value)
        val optPrev = parseLocalizedDouble(_manualPrevCloseInput.value)

        val instrument = _selectedInstrument.value
        val timeframe = _selectedTimeframe.value
        val settings = _settingsState.value

        fetchJob?.cancel()
        fetchJob = viewModelScope.launch {
            _signalState.value = SignalUiState.Loading
            try {
                val baseCandles = if (
                    cachedSymbol == instrument.symbol &&
                    cachedTimeframe == timeframe &&
                    cachedCandles.size >= 30
                ) {
                    cachedCandles
                } else {
                    val fetched = marketDataRepository.fetchCandles(
                        instrument = instrument,
                        timeframe = timeframe,
                        provider = settings.dataProvider,
                        twelveDataApiKey = settings.twelveDataApiKey,
                        derivAppId = settings.derivAppId,
                        derivApiToken = settings.derivApiToken,
                        preferFreeFeed = settings.preferFreeLiveFeed
                    ).getOrNull()?.candles.orEmpty()
                    if (fetched.size >= 30) {
                        cachedSymbol = instrument.symbol
                        cachedTimeframe = timeframe
                        cachedCandles = fetched
                    }
                    fetched
                }

                val pipelineSignalAndCandles = if (centralEngine != null) {
                    val centralRes = centralEngine.runManualPriceCycle(
                        instrument = instrument,
                        timeframe = timeframe,
                        manualPrice = price,
                        optionalHigh = optHigh,
                        optionalLow = optLow,
                        optionalPrevClose = optPrev,
                        baseCandles = baseCandles,
                        settings = settings,
                        newsShield = _newsShieldState.value
                    )
                    centralRes.signal to centralRes.candles
                } else {
                    val analysis = botSignalBackendService.analyzeManualSignal(
                        instrument = instrument,
                        timeframe = timeframe,
                        manualPrice = price,
                        optionalHigh = optHigh,
                        optionalLow = optLow,
                        optionalPrevClose = optPrev,
                        baseCandles = baseCandles,
                        provider = settings.dataProvider,
                        derivAppId = settings.derivAppId,
                        derivApiToken = settings.derivApiToken,
                        targetRiskReward = settings.targetRiskReward.toDouble(),
                        atrStopMultiplier = settings.atrStopMultiplier.toDouble()
                    )
                    analysis.signal to analysis.candles
                }
                onSignalUpdated(
                    signal = pipelineSignalAndCandles.first,
                    candles = pipelineSignalAndCandles.second,
                    recommendedLot = computeLot(pipelineSignalAndCandles.first),
                    isSilent = false
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _signalState.value = SignalUiState.Error(
                    e.localizedMessage ?: "تعذر تحليل السعر المدخل."
                )
            }
        }
    }

    fun refreshSignal(
        bypassNewsShield: Boolean = false,
        silent: Boolean = false,
        bypassNightVision: Boolean = false
    ) {
        if (!silent) {
            fetchJob?.cancel()
        } else if (fetchJob?.isActive == true) {
            return
        }
        val instrument = _selectedInstrument.value
        val timeframe = _selectedTimeframe.value
        val settings = _settingsState.value

        fetchJob = viewModelScope.launch {
            if (!silent) {
                _signalState.value = SignalUiState.Loading
            }
            try {
                if (!bypassNewsShield && _newsShieldState.value.status == NewsShieldStatus.LOCKED_IMMINENT) {
                    if (!silent) {
                        _signalState.value = SignalUiState.Error(
                            "درع الأخبار مُفعّل: يوجد خبر اقتصادي عالي التأثير خلال ±15 دقيقة على ${instrument.symbol}. يمكنك التجاوز يدوياً أو الانتظار لاستقرار السيولة."
                        )
                    }
                    return@launch
                }

                if (centralEngine != null) {
                    val centralResult = centralEngine.runFullLiveCycle(
                        instrument = instrument,
                        timeframe = timeframe,
                        settings = settings,
                        allowAutoExecute = false,
                        newsShield = _newsShieldState.value
                    )
                    centralResult.fold(
                        onSuccess = { res ->
                            cachedSymbol = instrument.symbol
                            cachedTimeframe = timeframe
                            cachedCandles = res.candles
                            latestFeedBrokerReferencePrice = res.brokerReferencePrice
                            _lastTickClockText.value = SimpleDateFormat("HH:mm:ss", Locale.US).format(Date())
                            onSignalUpdated(
                                signal = res.signal,
                                candles = res.candles,
                                recommendedLot = computeLot(res.signal),
                                isSilent = silent,
                                bypassNightVision = bypassNightVision
                            )
                        },
                        onFailure = { err ->
                            if (!silent) {
                                _signalState.value = SignalUiState.Error(
                                    err.localizedMessage ?: "تعذر جلب بيانات السوق."
                                )
                            }
                        }
                    )
                } else {
                    val backendResult = botSignalBackendService.analyzeLiveSignal(
                        instrument = instrument,
                        timeframe = timeframe,
                        provider = settings.dataProvider,
                        twelveDataApiKey = settings.twelveDataApiKey,
                        derivAppId = settings.derivAppId,
                        derivApiToken = settings.derivApiToken,
                        preferFreeFeed = settings.preferFreeLiveFeed,
                        targetRiskReward = settings.targetRiskReward.toDouble(),
                        atrStopMultiplier = settings.atrStopMultiplier.toDouble()
                    )
                    backendResult.fold(
                        onSuccess = { analysis ->
                            cachedSymbol = instrument.symbol
                            cachedTimeframe = timeframe
                            cachedCandles = analysis.candles
                            latestFeedBrokerReferencePrice = analysis.brokerReferencePrice
                            _lastTickClockText.value = SimpleDateFormat("HH:mm:ss", Locale.US).format(Date())
                            onSignalUpdated(
                                signal = analysis.signal,
                                candles = analysis.candles,
                                recommendedLot = computeLot(analysis.signal),
                                isSilent = silent,
                                bypassNightVision = bypassNightVision
                            )
                        },
                        onFailure = { err ->
                            if (!silent) {
                                _signalState.value = SignalUiState.Error(
                                    err.localizedMessage ?: "تعذر جلب بيانات السوق."
                                )
                            }
                        }
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                if (!silent) {
                    _signalState.value = SignalUiState.Error(
                        e.localizedMessage ?: "حدث خطأ أثناء معالجة الإشارة."
                    )
                }
            }
        }
    }

    fun getCurrentTradingSessions(): Pair<Int, List<TradingSessionInfo>> {
        val hourUtc = currentUtcHour()
        val sessions = listOf(
            TradingSessionInfo("سيدني", 21, 6, hourUtc >= 21 || hourUtc < 6),
            TradingSessionInfo("طوكيو", 0, 9, hourUtc in 0..8),
            TradingSessionInfo("لندن", 7, 16, hourUtc in 7..15),
            TradingSessionInfo("نيويورك", 12, 21, hourUtc in 12..20)
        )
        return hourUtc to sessions
    }

    private fun currentUtcHour(): Int {
        val cal = Calendar.getInstance(TimeZone.getTimeZone("UTC"))
        return cal.get(Calendar.HOUR_OF_DAY)
    }

    fun getHourlyVolatilityProfile(candles: List<Candle>): List<Pair<String, Double>> {
        if (candles.isEmpty()) return emptyList()
        return candles.takeLast(18).map { candle ->
            val label = candle.datetime.substringAfter(' ', candle.datetime).take(5)
            label to max(0.0, candle.high - candle.low)
        }
    }

    private fun computeLot(signal: SignalResult): Double {
        val s = _settingsState.value
        return indicatorEngine.calculateRecommendedLotSize(
            accountBalanceUsd = s.accountBalanceUsd.toDouble(),
            riskPercent = s.riskPercent.toDouble(),
            entryPrice = signal.entryPrice,
            stopLoss = signal.stopLoss,
            instrument = signal.instrument
        )
    }

    private fun parseLocalizedDouble(raw: String): Double? {
        val normalized = raw.trim()
            .replace('٠', '0').replace('١', '1').replace('٢', '2')
            .replace('٣', '3').replace('٤', '4').replace('٥', '5')
            .replace('٦', '6').replace('٧', '7').replace('٨', '8')
            .replace('٩', '9')
            .replace('٫', '.')
            .replace(',', '.')
        if (normalized.isEmpty()) return null
        return normalized.toDoubleOrNull()
    }

    class Factory(
        private val marketDataRepository: MarketDataRepository,
        private val newsRepository: NewsRepository,
        private val telegramRepository: TelegramRepository,
        private val indicatorEngine: TechnicalIndicatorEngine,
        private val settingsRepository: SettingsRepository,
        private val botSignalBackendService: BotSignalBackendService? = null,
        private val centralEngine: CentralEngine? = null
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return SignalEngineViewModel(
                marketDataRepository = marketDataRepository,
                newsRepository = newsRepository,
                telegramRepository = telegramRepository,
                indicatorEngine = indicatorEngine,
                settingsRepository = settingsRepository,
                botSignalBackendService = botSignalBackendService ?: BotSignalBackendService(
                    marketDataRepository = marketDataRepository,
                    indicatorEngine = indicatorEngine
                ),
                centralEngine = centralEngine
            ) as T
        }
    }
}

fun computeMarketSentiment(signal: SignalResult): MarketSentimentLevel {
    val ind = signal.indicators
    val atrRatio = if (signal.currentPrice > 0.0) ind.atr14 / signal.currentPrice else 0.0
    return when {
        ind.whaleDetected ||
            signal.confidencePercent >= 88 ||
            ind.adx14 >= 35.0 ||
            atrRatio >= 0.008 ||
            ind.fearGreedScore !in 20..80 -> MarketSentimentLevel.EXPLOSIVE
        signal.direction == SignalDirection.NEUTRAL ||
            ind.adx14 < 15.0 ||
            signal.safetyPassedCount <= 2 -> MarketSentimentLevel.CHOPPY
        else -> MarketSentimentLevel.CALM
    }
}

fun evaluateSimulatedTradeTick(
    trade: SimulatedTrade,
    newPrice: Double,
    instrument: TradingInstrument,
    enableProfitLock80AutoClose: Boolean = false
): SimulatedTrade {
    if (trade.status != SimulatedTradeStatus.OPEN) return trade

    val totalTargetDist = kotlin.math.abs(trade.takeProfit - trade.entryPrice).coerceAtLeast(instrument.pipSize * 4.0)
    val favorableDist = if (trade.direction == SignalDirection.BEARISH) {
        trade.entryPrice - newPrice
    } else {
        newPrice - trade.entryPrice
    }
    val progressRatio = favorableDist / totalTargetDist
    val profitLock = BeastSovereignEngine.evaluateProfitLock(
        progressRatio = progressRatio,
        alreadyPrompted50 = trade.promptedHalfClose,
        alreadyHalfClosed = trade.halfClosed,
        alreadyAutoClosed80 = trade.closedAt80Auto
    )

    val autoClosed80Now = enableProfitLock80AutoClose && profitLock.shouldAutoClose80
    val nextStatus = when {
        autoClosed80Now -> SimulatedTradeStatus.HIT_TARGET
        trade.direction == SignalDirection.BULLISH -> when {
            newPrice >= trade.takeProfit -> SimulatedTradeStatus.HIT_TARGET
            newPrice <= trade.stopLoss -> SimulatedTradeStatus.HIT_STOP_LOSS
            else -> SimulatedTradeStatus.OPEN
        }
        trade.direction == SignalDirection.BEARISH -> when {
            newPrice <= trade.takeProfit -> SimulatedTradeStatus.HIT_TARGET
            newPrice >= trade.stopLoss -> SimulatedTradeStatus.HIT_STOP_LOSS
            else -> SimulatedTradeStatus.OPEN
        }
        else -> SimulatedTradeStatus.OPEN
    }

    val effectivePrice = when {
        autoClosed80Now -> newPrice
        nextStatus == SimulatedTradeStatus.HIT_TARGET -> trade.takeProfit
        nextStatus == SimulatedTradeStatus.HIT_STOP_LOSS -> trade.stopLoss
        else -> newPrice
    }

    val signedDiff = if (trade.direction == SignalDirection.BEARISH) {
        trade.entryPrice - effectivePrice
    } else {
        effectivePrice - trade.entryPrice
    }

    val openLegPnl = when {
        instrument.symbol.endsWith("/JPY") -> (signedDiff / instrument.pipSize) * 6.8 * trade.lotSize
        instrument.category.name == "CRYPTO" || instrument.category.name == "INDICES" -> signedDiff * trade.lotSize
        else -> signedDiff * instrument.contractSize * trade.lotSize
    }
    val totalPnlUsd = trade.realizedPartialPnlUsd + openLegPnl

    val adjustedStopLoss = if (nextStatus == SimulatedTradeStatus.OPEN && favorableDist >= totalTargetDist * 0.5) {
        when (trade.direction) {
            SignalDirection.BULLISH -> kotlin.math.max(trade.stopLoss, trade.entryPrice)
            SignalDirection.BEARISH -> kotlin.math.min(trade.stopLoss, trade.entryPrice)
            SignalDirection.NEUTRAL -> trade.stopLoss
        }
    } else {
        trade.stopLoss
    }

    return trade.copy(
        currentPrice = effectivePrice,
        stopLoss = adjustedStopLoss,
        pnlUsd = totalPnlUsd,
        status = nextStatus,
        progressToTargetPercent = profitLock.progressPercent.coerceIn(0, 100),
        closedAt80Auto = trade.closedAt80Auto || autoClosed80Now
    )
}
