package com.example.domain

import com.example.model.Candle
import com.example.model.ConfidenceBoosterBreakdown
import com.example.model.GatekeeperStatus
import com.example.model.IndicatorSnapshot
import com.example.model.InsideCandleAnalysis
import com.example.model.InstrumentCategory
import com.example.model.PivotLevels
import com.example.model.SafetyFilterResult
import com.example.model.SignalDirection
import com.example.model.SignalQuality
import com.example.model.SignalResult
import com.example.model.Timeframe
import com.example.model.TradingInstrument
import com.example.model.formatPrice
import java.util.Calendar
import java.util.TimeZone
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

data class BotBrainContext(
    val dailyCandles: List<Candle> = emptyList(),
    val multiTimeframeCandles: Map<Timeframe, List<Candle>> = emptyMap(),
    val botWeight: Double = 1.0,
    val isBotPunished: Boolean = false,
    val filterWeights: Map<Int, Double> = emptyMap()
)

class TechnicalIndicatorEngine {

    fun isUtcWeekendNow(isWeekendOverride: Boolean? = null): Boolean {
        // Weekend Filter removed: signals allowed 24/7 including Saturday & Sunday (especially Crypto)
        return false
    }

    fun analyze(
        instrument: TradingInstrument,
        timeframe: Timeframe,
        candles: List<Candle>,
        sourceBadge: String = "TWELVEDATA",
        targetRiskReward: Double = 2.4,
        atrStopMultiplier: Double = 1.5,
        utcHourOverride: Int? = null,
        isWeekendOverride: Boolean? = null,
        botContext: BotBrainContext = BotBrainContext()
    ): SignalResult {
        require(candles.size >= 30) {
            "عدد الشموع المستلمة (${candles.size}) غير كافٍ لحساب المؤشرات الفنية بدقة."
        }

        val closes = candles.map { it.close }
        val highs = candles.map { it.high }
        val lows = candles.map { it.low }

        val ema20Series = calculateEmaSeries(closes, 20)
        val ema50Series = calculateEmaSeries(closes, 50)
        val ema200Series = calculateEmaSeries(closes, min(200, closes.size))

        val currentClose = closes.last()
        val prevClose = closes[closes.lastIndex - 1]
        val changePct = if (prevClose != 0.0) ((currentClose - prevClose) / prevClose) * 100.0 else 0.0

        val ema20 = ema20Series.last()
        val ema50 = ema50Series.last()
        val ema200 = ema200Series.last()

        // Exact bot.py core indicators
        val rsi14 = computeBotRsi(closes, 14)
        val macd = calculateMacd(closes)
        val rawAtr14 = computeBotAtr(candles, 14)
        val atr14 = if (rawAtr14 > 0.0) rawAtr14 else currentClose * 0.0005
        val adx = computeBotAdx(candles, 14)

        val recentWindow = min(20, candles.size)
        val recentHigh = highs.takeLast(recentWindow).maxOrNull() ?: currentClose
        val recentLow = lows.takeLast(recentWindow).minOrNull() ?: currentClose
        val channelSpan = max(recentHigh - recentLow, atr14 * 0.5)
        val channelPositionPct = (((currentClose - recentLow) / channelSpan) * 100.0).coerceIn(0.0, 100.0)

        val pivots = computePivots(recentHigh, recentLow, prevClose)

        // Under-the-hood bot.py expert detectors (strictly internal backend logic)
        val advStructure = detectAdvancedStructure(candles)
        val candlestickBias = detectCandlestickSignal(candles)
        val whaleDailyBias = computeWhaleDailyBias(botContext.dailyCandles)
        val marketCycle = detectMarketCycle(candles)
        val crowdBehavior = detectCrowdBehavior(candles)
        val liveWhale = detectLiveWhale(candles)
        val multiTfBias = computeMultiDimensionalConsensus(botContext.multiTimeframeCandles)
        val isShortTf = timeframe in setOf(Timeframe.M1, Timeframe.M5, Timeframe.M15)
        val killCandleDetected = isShortTf && detectKillCandle(candles)

        val m15Candles = if (timeframe == Timeframe.M15) {
            candles
        } else {
            botContext.multiTimeframeCandles[Timeframe.M15].orEmpty()
        }
        val (m15LastClose, ema50M15) = if (m15Candles.size >= 10) {
            val m15Closes = m15Candles.map { it.close }
            val m15EmaSeries = calculateEmaSeries(m15Closes, min(50, m15Closes.size))
            m15Closes.last() to m15EmaSeries.last()
        } else {
            currentClose to ema50
        }

        val direction: SignalDirection
        var baseConfidence: Int

        if (botContext.isBotPunished || killCandleDetected) {
            direction = SignalDirection.NEUTRAL
            baseConfidence = 45
        } else {
            var buyCount = 0.0
            var sellCount = 0.0

            // 1. RSI (< 30 => +2 buy, > 70 => +2 sell)
            if (rsi14 < 30.0) buyCount += 2.0
            else if (rsi14 > 70.0) sellCount += 2.0

            // 2. MACD crossover
            if (macd.line > macd.signal) buyCount += 2.0
            else if (macd.line < macd.signal) sellCount += 2.0

            // 3. Advanced Market Structure
            when (advStructure) {
                "strong_up", "up" -> buyCount += 2.0
                "strong_down", "down" -> sellCount += 2.0
            }

            // 4. Candlestick Patterns
            if (candlestickBias > 0) buyCount += 2.0
            else if (candlestickBias < 0) sellCount += 2.0

            // 5. Daily Whale Bias (1D EMA20 + RSI)
            if (whaleDailyBias > 0) buyCount += 1.0
            else if (whaleDailyBias < 0) sellCount += 1.0

            // 6. Market Cycle (Accumulation / Distribution)
            when (marketCycle) {
                "accumulation" -> buyCount += 2.0
                "distribution" -> sellCount += 2.0
            }

            // 7. Crowd Contrarian Behavior
            when (crowdBehavior) {
                "extreme_greed" -> sellCount += 2.0
                "extreme_fear" -> buyCount += 2.0
            }

            // 8. Bot Weight (applied before live whale & multi-TF per bot.py)
            if (botContext.botWeight != 1.0) {
                buyCount *= botContext.botWeight
                sellCount *= botContext.botWeight
            }

            // 9. Live Whale 5x Spike
            if (liveWhale > 0) buyCount += 3.0
            else if (liveWhale < 0) sellCount += 3.0

            // 10. Multi-Dimensional Multi-TF RSI Consensus (>= 60%)
            if (multiTfBias > 0) buyCount += 2.0
            else if (multiTfBias < 0) sellCount += 2.0

            // Relaxed Trend Tie-Breaker: EMA 50 on 15m timeframe
            if (buyCount == sellCount) {
                if (m15LastClose > ema50M15) buyCount += 1.0
                else if (m15LastClose < ema50M15) sellCount += 1.0
            }

            if (buyCount > sellCount) {
                direction = SignalDirection.BULLISH
                val total = buyCount + sellCount
                baseConfidence = min(90, ((max(buyCount, sellCount) / (total + 0.01)) * 90.0).roundToInt().coerceAtLeast(35))
            } else if (sellCount > buyCount) {
                direction = SignalDirection.BEARISH
                val total = buyCount + sellCount
                baseConfidence = min(90, ((max(buyCount, sellCount) / (total + 0.01)) * 90.0).roundToInt().coerceAtLeast(35))
            } else {
                direction = SignalDirection.NEUTRAL
                baseConfidence = 50
            }
        }

        // 4 Institutional & Structural Confidence Boosters (98% max cap)
        val liquidityEval = evaluateInstitutionalLiquidityConfirmation(candles, direction)
        val mtfAlignEval = evaluateTimeframeAlignment5m15m1h(
            direction = direction,
            primaryTimeframe = timeframe,
            primaryCandles = candles,
            multiTimeframeCandles = botContext.multiTimeframeCandles
        )
        val momentumEval = evaluateMomentumConfirmation3Candles(candles, direction)
        val pulseEval = evaluateMarketPulseVolatility(
            candles = candles,
            atr14 = atr14,
            currentPrice = currentClose,
            category = instrument.category
        )

        val confidence: Int
        val quality: SignalQuality
        if (direction == SignalDirection.NEUTRAL) {
            confidence = baseConfidence
            quality = SignalQuality.WAIT_RANGE
        } else {
            val rawBoosted = baseConfidence +
                liquidityEval.delta +
                mtfAlignEval.delta +
                momentumEval.delta +
                pulseEval.delta
            confidence = rawBoosted.coerceIn(10, 98)
            quality = if (confidence >= 85) SignalQuality.HIGH_PROBABILITY else SignalQuality.MODERATE
        }

        val initialBreakdown = ConfidenceBoosterBreakdown(
            baseIndicatorConfidence = baseConfidence,
            institutionalLiquidityDelta = liquidityEval.delta,
            institutionalLiquidityDetected = liquidityEval.confirmed,
            institutionalLiquidityDetailArabic = liquidityEval.detailArabic,
            timeframeAlignmentDelta = mtfAlignEval.delta,
            timeframeAlignmentLabelArabic = mtfAlignEval.detailArabic,
            alignedTimeframesCount = mtfAlignEval.alignedCount,
            momentumDelta = momentumEval.delta,
            momentumConfirmed = momentumEval.confirmed,
            momentumDetailArabic = momentumEval.detailArabic,
            marketPulseDelta = pulseEval.delta,
            marketPulseLabelArabic = pulseEval.detailArabic,
            weightedFilterAdjustmentDelta = 0,
            finalConfidencePercent = confidence
        )

        val clampedRR = targetRiskReward.coerceIn(1.2, 4.0)
        val risk = max(atr14 * atrStopMultiplier.coerceIn(1.0, 3.0), currentClose * 0.0005)

        val entryPrice = currentClose
        val stopLoss: Double
        val takeProfit: Double
        val pendingOrderTypeArabic: String

        when (direction) {
            SignalDirection.BEARISH -> {
                pendingOrderTypeArabic = "أمر بيع معلق (Sell Limit)"
                stopLoss = entryPrice + risk
                takeProfit = entryPrice - (risk * clampedRR)
            }
            SignalDirection.BULLISH -> {
                pendingOrderTypeArabic = "أمر شراء معلق (Buy Limit)"
                stopLoss = entryPrice - risk
                takeProfit = entryPrice + (risk * clampedRR)
            }
            SignalDirection.NEUTRAL -> {
                pendingOrderTypeArabic = "نقطة مراقبة الاختراق"
                stopLoss = entryPrice - risk
                takeProfit = entryPrice + (risk * clampedRR)
            }
        }

        // Market sentiment Fear & Greed composite index (0..100)
        val emaSpreadNorm = ((ema20 - ema50) / atr14).coerceIn(-3.0, 3.0)
        val emaScore = ((emaSpreadNorm + 3.0) / 6.0) * 100.0
        val fgRaw = (rsi14 * 0.45) + (channelPositionPct * 0.30) + (emaScore * 0.25)
        val fearGreedScore = fgRaw.roundToInt().coerceIn(5, 95)

        val timestampRaw = candles.last().datetime
        val timestampDisplay = timestampRaw.substringAfter(' ', timestampRaw)

        val isM15Ema50Aligned = when (direction) {
            SignalDirection.BULLISH -> m15LastClose > ema50M15
            SignalDirection.BEARISH -> m15LastClose < ema50M15
            SignalDirection.NEUTRAL -> false
        }

        return buildSignalResult(
            instrument = instrument,
            timeframe = timeframe,
            sourceBadge = sourceBadge,
            timestampDisplay = timestampDisplay,
            currentPrice = currentClose,
            changePct = changePct,
            direction = direction,
            confidence = confidence,
            quality = quality,
            pendingOrderTypeArabic = pendingOrderTypeArabic,
            entryPrice = entryPrice,
            stopLoss = stopLoss,
            takeProfit = takeProfit,
            isMt5Synced = false,
            candles = candles,
            h1Candles = botContext.multiTimeframeCandles[Timeframe.H1].orEmpty(),
            utcHourOverride = utcHourOverride,
            isWeekendOverride = false,
            confidenceBreakdown = initialBreakdown,
            filterWeights = botContext.filterWeights,
            indicators = IndicatorSnapshot(
                rsi14 = rsi14,
                ema20 = ema20,
                ema50 = ema50,
                ema200 = ema200,
                macdLine = macd.line,
                macdSignal = macd.signal,
                macdHistogram = macd.histogram,
                atr14 = atr14,
                adx14 = adx.adx,
                plusDi = adx.plusDi,
                minusDi = adx.minusDi,
                adxLabelArabic = adxStatusLabel(adx.adx),
                fearGreedScore = fearGreedScore,
                fearGreedLabelArabic = fearGreedStatusLabel(fearGreedScore),
                channelPositionPercent = channelPositionPct,
                pivots = pivots,
                ema20Series = ema20Series,
                ema50Series = ema50Series,
                whaleDetected = (liveWhale != 0),
                ema50M15 = ema50M15,
                isM15Ema50Aligned = isM15Ema50Aligned
            )
        )
    }

    /**
     * Evaluates a user-typed manual price.
     */
    fun analyzeManualPrice(
        instrument: TradingInstrument,
        timeframe: Timeframe,
        manualPrice: Double,
        optionalHigh: Double? = null,
        optionalLow: Double? = null,
        optionalPrevClose: Double? = null,
        baseCandles: List<Candle> = emptyList(),
        targetRiskReward: Double = 2.4,
        atrStopMultiplier: Double = 1.5,
        utcHourOverride: Int? = null,
        isWeekendOverride: Boolean? = null,
        botContext: BotBrainContext = BotBrainContext()
    ): SignalResult {
        require(manualPrice > 0.0) { "يجب أن يكون السعر المدخل أكبر من صفر." }

        if (baseCandles.size >= 30) {
            val last = baseCandles.last()
            val updatedLast = last.copy(
                datetime = "سعر يدوي",
                high = max(max(last.high, manualPrice), optionalHigh ?: manualPrice),
                low = min(min(last.low, manualPrice), optionalLow ?: manualPrice),
                close = manualPrice
            )
            val combined = baseCandles.dropLast(1) + updatedLast
            return analyze(
                instrument = instrument,
                timeframe = timeframe,
                candles = combined,
                sourceBadge = "سعر يدوي + السوق",
                targetRiskReward = targetRiskReward,
                atrStopMultiplier = atrStopMultiplier,
                utcHourOverride = utcHourOverride,
                isWeekendOverride = isWeekendOverride,
                botContext = botContext
            )
        }

        val defaultVolatilityPct = when (instrument.symbol) {
            "XAU/USD" -> 0.0045
            "XAG/USD" -> 0.0070
            "XPT/USD" -> 0.0055
            "BTC/USD", "ETH/USD", "SOL/USD", "BNB/USD" -> 0.014
            else -> 0.0030
        }
        val estimatedSpan = manualPrice * defaultVolatilityPct
        val high = max(manualPrice, optionalHigh ?: (manualPrice + estimatedSpan))
        val low = min(manualPrice, optionalLow ?: (manualPrice - estimatedSpan))
        val span = max(high - low, manualPrice * 0.0008)
        val prevClose = optionalPrevClose ?: ((high + low) / 2.0)

        val pivots = computePivots(high, low, prevClose)
        val channelPos = (((manualPrice - low) / span) * 100.0).coerceIn(0.0, 100.0)
        val changePct = if (prevClose != 0.0) ((manualPrice - prevClose) / prevClose) * 100.0 else 0.0

        val whaleDailyBias = computeWhaleDailyBias(botContext.dailyCandles)
        val multiTfBias = computeMultiDimensionalConsensus(botContext.multiTimeframeCandles)

        var buyCount = 0.0
        var sellCount = 0.0
        if (manualPrice > pivots.pivot) buyCount += 2.0 else if (manualPrice < pivots.pivot) sellCount += 2.0
        if (manualPrice > prevClose) buyCount += 2.0 else if (manualPrice < prevClose) sellCount += 2.0
        when {
            channelPos >= 65.0 -> buyCount += 2.0
            channelPos <= 35.0 -> sellCount += 2.0
            channelPos >= 54.0 -> buyCount += 1.0
            channelPos <= 46.0 -> sellCount += 1.0
        }
        if (whaleDailyBias > 0) buyCount += 1.0 else if (whaleDailyBias < 0) sellCount += 1.0
        if (botContext.botWeight != 1.0) {
            buyCount *= botContext.botWeight
            sellCount *= botContext.botWeight
        }
        if (multiTfBias > 0) buyCount += 2.0 else if (multiTfBias < 0) sellCount += 2.0

        val direction: SignalDirection
        val confidence: Int
        val quality: SignalQuality
        if (botContext.isBotPunished || buyCount == sellCount) {
            direction = SignalDirection.NEUTRAL
            confidence = if (botContext.isBotPunished) 45 else 50
            quality = SignalQuality.WAIT_RANGE
        } else {
            direction = if (buyCount > sellCount) SignalDirection.BULLISH else SignalDirection.BEARISH
            val total = buyCount + sellCount
            confidence = min(95, ((max(buyCount, sellCount) / (total + 0.01)) * 100.0).toInt())
            quality = if (confidence >= 85) SignalQuality.HIGH_PROBABILITY else SignalQuality.MODERATE
        }

        val netBiasRatio = if ((buyCount + sellCount) > 0.0) {
            (buyCount - sellCount) / (buyCount + sellCount)
        } else {
            0.0
        }
        val score = netBiasRatio * 78.0
        val absScore = abs(score)

        val atrApprox = span * 0.65
        val stopDist = atrApprox * atrStopMultiplier.coerceIn(1.0, 3.0)
        val clampedRR = targetRiskReward.coerceIn(1.2, 4.0)

        val entryPrice: Double
        val stopLoss: Double
        val takeProfit: Double
        val orderType: String

        when (direction) {
            SignalDirection.BULLISH -> {
                orderType = "أمر شراء معلق (Buy Limit)"
                entryPrice = (manualPrice + pivots.pivot) / 2.0
                stopLoss = min(entryPrice - stopDist, low - atrApprox * 0.2)
                val risk = max(entryPrice - stopLoss, atrApprox * 0.5)
                takeProfit = entryPrice + (risk * clampedRR)
            }
            SignalDirection.BEARISH -> {
                orderType = "أمر بيع معلق (Sell Limit)"
                entryPrice = (manualPrice + pivots.pivot) / 2.0
                stopLoss = max(entryPrice + stopDist, high + atrApprox * 0.2)
                val risk = max(stopLoss - entryPrice, atrApprox * 0.5)
                takeProfit = entryPrice - (risk * clampedRR)
            }
            SignalDirection.NEUTRAL -> {
                orderType = "نقطة مراقبة الاختراق"
                entryPrice = manualPrice
                stopLoss = manualPrice - stopDist
                takeProfit = manualPrice + (stopDist * clampedRR)
            }
        }

        val syntheticRsi = (50.0 + (score / 78.0) * 24.0).coerceIn(20.0, 80.0)
        val syntheticAdx = (16.0 + (absScore / 78.0) * 24.0).coerceIn(14.0, 42.0)
        val fearGreedScore = ((syntheticRsi * 0.6) + (channelPos * 0.4)).roundToInt().coerceIn(10, 90)

        val m15ManualCandles = botContext.multiTimeframeCandles[Timeframe.M15].orEmpty()
        val (m15ManualClose, ema50M15Manual) = if (m15ManualCandles.size >= 10) {
            val c = m15ManualCandles.map { it.close }
            c.last() to calculateEmaSeries(c, min(50, c.size)).last()
        } else {
            manualPrice to prevClose
        }
        val m15ManualAligned = when (direction) {
            SignalDirection.BULLISH -> m15ManualClose > ema50M15Manual
            SignalDirection.BEARISH -> m15ManualClose < ema50M15Manual
            SignalDirection.NEUTRAL -> false
        }

        return buildSignalResult(
            instrument = instrument,
            timeframe = timeframe,
            sourceBadge = "سعر يدوي",
            timestampDisplay = "حساب فوري",
            currentPrice = manualPrice,
            changePct = changePct,
            direction = direction,
            confidence = confidence,
            quality = quality,
            pendingOrderTypeArabic = orderType,
            entryPrice = entryPrice,
            stopLoss = stopLoss,
            takeProfit = takeProfit,
            isMt5Synced = false,
            h1Candles = botContext.multiTimeframeCandles[Timeframe.H1].orEmpty(),
            utcHourOverride = utcHourOverride,
            isWeekendOverride = false,
            indicators = IndicatorSnapshot(
                rsi14 = syntheticRsi,
                ema20 = pivots.pivot,
                ema50 = prevClose,
                ema200 = (high + low) / 2.0,
                macdLine = manualPrice - pivots.pivot,
                macdSignal = 0.0,
                macdHistogram = manualPrice - prevClose,
                atr14 = atrApprox,
                adx14 = syntheticAdx,
                plusDi = if (direction == SignalDirection.BULLISH) 28.0 else 16.0,
                minusDi = if (direction == SignalDirection.BEARISH) 28.0 else 16.0,
                adxLabelArabic = adxStatusLabel(syntheticAdx),
                fearGreedScore = fearGreedScore,
                fearGreedLabelArabic = fearGreedStatusLabel(fearGreedScore),
                channelPositionPercent = channelPos,
                pivots = pivots,
                ema20Series = emptyList(),
                ema50Series = emptyList(),
                ema50M15 = ema50M15Manual,
                isM15Ema50Aligned = m15ManualAligned
            )
        )
    }

    /**
     * Shifts Entry, SL, and TP to match the user's MT5 / Broker price while preserving exact
     * ATR risk distance and R:R ratio.
     */
    fun syncWithBrokerPrice(original: SignalResult, brokerPrice: Double): SignalResult {
        require(brokerPrice > 0.0) { "السعر المدخل يجب أن يكون أكبر من صفر." }
        val risk = abs(original.entryPrice - original.stopLoss).coerceAtLeast(original.instrument.pipSize * 2)
        val reward = abs(original.takeProfit - original.entryPrice)

        val newEntry = brokerPrice
        val newSl: Double
        val newTp: Double
        when (original.direction) {
            SignalDirection.BEARISH -> {
                newSl = brokerPrice + risk
                newTp = brokerPrice - reward
            }
            SignalDirection.BULLISH, SignalDirection.NEUTRAL -> {
                newSl = brokerPrice - risk
                newTp = brokerPrice + reward
            }
        }

        return buildSignalResult(
            instrument = original.instrument,
            timeframe = original.timeframe,
            sourceBadge = "MT5 مُزامَن • Live Price from: MT5",
            timestampDisplay = original.timestampDisplay,
            currentPrice = brokerPrice,
            changePct = original.priceChangePercent,
            direction = original.direction,
            confidence = original.confidencePercent,
            quality = original.quality,
            pendingOrderTypeArabic = original.pendingOrderTypeArabic,
            entryPrice = newEntry,
            stopLoss = newSl,
            takeProfit = newTp,
            isMt5Synced = true,
            indicators = original.indicators,
            isWeekendOverride = original.isWeekendClosed,
            existingFilters = original.safetyFilters,
            confidenceBreakdown = original.confidenceBreakdown,
            existingInsideCandle = original.insideCandle
        )
    }

    fun calculateRecommendedLotSize(
        accountBalanceUsd: Double,
        riskPercent: Double,
        entryPrice: Double,
        stopLoss: Double,
        instrument: TradingInstrument
    ): Double {
        if (accountBalanceUsd <= 0.0 || riskPercent <= 0.0) return 0.01
        val riskUsd = accountBalanceUsd * (riskPercent / 100.0)
        val slDistance = abs(entryPrice - stopLoss).coerceAtLeast(instrument.pipSize)
        val rawLot = when {
            instrument.symbol.endsWith("/JPY") -> {
                // Approx $6.5-$9 per pip per standard lot depending on JPY rate
                val pips = slDistance / instrument.pipSize
                riskUsd / max(pips * 6.8, 1.0)
            }
            instrument.category.name == "CRYPTO" || instrument.category.name == "INDICES" -> {
                riskUsd / max(slDistance, 1.0)
            }
            else -> {
                // Metals & USD-quoted pairs
                riskUsd / max(slDistance * instrument.contractSize, 1.0)
            }
        }
        return (((rawLot * 100.0).roundToInt()) / 100.0).coerceIn(0.01, 50.0)
    }

    private fun buildSignalResult(
        instrument: TradingInstrument,
        timeframe: Timeframe,
        sourceBadge: String,
        timestampDisplay: String,
        currentPrice: Double,
        changePct: Double,
        direction: SignalDirection,
        confidence: Int,
        quality: SignalQuality,
        pendingOrderTypeArabic: String,
        entryPrice: Double,
        stopLoss: Double,
        takeProfit: Double,
        isMt5Synced: Boolean,
        indicators: IndicatorSnapshot,
        candles: List<Candle> = emptyList(),
        h1Candles: List<Candle> = emptyList(),
        utcHourOverride: Int? = null,
        isWeekendOverride: Boolean? = null,
        existingFilters: List<SafetyFilterResult>? = null,
        confidenceBreakdown: ConfidenceBoosterBreakdown = ConfidenceBoosterBreakdown(
            baseIndicatorConfidence = confidence,
            finalConfidencePercent = confidence
        ),
        filterWeights: Map<Int, Double> = emptyMap(),
        existingInsideCandle: InsideCandleAnalysis? = null
    ): SignalResult {
        val decimals = instrument.decimals
        val spread = instrument.typicalSpread
        val halfSpread = spread / 2.0
        val bid = currentPrice - halfSpread
        val ask = currentPrice + halfSpread

        val actualRisk = abs(entryPrice - stopLoss).coerceAtLeast(1e-8)
        val actualReward = abs(takeProfit - entryPrice)
        val actualRR = ((actualReward / actualRisk) * 10.0).roundToInt() / 10.0

        // Weekend filter removed completely — signals remain active 24/7
        val effectiveWeekendClosed = false

        val filters = existingFilters?.takeIf { it.size == 5 || it.size == 8 } ?: evaluateEightGatekeeperFilters(
            direction = direction,
            actualRR = actualRR,
            indicators = indicators,
            candles = candles,
            currentPrice = currentPrice,
            h1Candles = h1Candles,
            utcHourOverride = utcHourOverride,
            isWeekendOverride = isWeekendOverride,
            breakdown = confidenceBreakdown
        )
        val totalCount = filters.size.coerceAtLeast(5)
        val passedCount = filters.count { it.passed }
        val gatekeeperStatus = if (totalCount >= 8) {
            when {
                passedCount >= 7 -> GatekeeperStatus.CLEAN_PASS
                passedCount == 6 -> GatekeeperStatus.WARNING
                passedCount == 5 -> GatekeeperStatus.MEDIUM_RISK
                else -> GatekeeperStatus.BLOCKED
            }
        } else {
            when {
                passedCount >= 5 -> GatekeeperStatus.CLEAN_PASS
                passedCount == 4 -> GatekeeperStatus.WARNING
                passedCount == 3 -> GatekeeperStatus.MEDIUM_RISK
                else -> GatekeeperStatus.BLOCKED
            }
        }

        // Apply learned filter weights delta when non-default SQLite weights are active
        val weightDelta = if (filterWeights.isNotEmpty() && direction != SignalDirection.NEUTRAL) {
            val totalWeight = filters.sumOf { filterWeights[it.id] ?: 1.0 }.coerceAtLeast(1.0)
            val passedWeight = filters.filter { it.passed }.sumOf { filterWeights[it.id] ?: 1.0 }
            val weightedRatio = passedWeight / totalWeight
            val unweightedRatio = passedCount.toDouble() / totalCount.toDouble()
            ((weightedRatio - unweightedRatio) * 30.0).roundToInt().coerceIn(-8, 8)
        } else {
            0
        }
        val finalConfidence = if (direction == SignalDirection.NEUTRAL) {
            confidence
        } else {
            (confidence + weightDelta).coerceIn(10, 98)
        }
        val finalQuality = when {
            direction == SignalDirection.NEUTRAL -> SignalQuality.WAIT_RANGE
            finalConfidence >= 85 -> SignalQuality.HIGH_PROBABILITY
            else -> SignalQuality.MODERATE
        }
        val finalBreakdown = confidenceBreakdown.copy(
            weightedFilterAdjustmentDelta = weightDelta,
            finalConfidencePercent = finalConfidence
        )

        val tpText = formatPrice(takeProfit, decimals)
        val slText = formatPrice(stopLoss, decimals)

        val baseSummaryArabic = when (direction) {
            SignalDirection.BULLISH ->
                "السوق صاعد: الزخم إيجابي أعلى المتوسطات، والهدف المتوقع $tpText."
            SignalDirection.BEARISH ->
                "السوق هابط: الزخم سلبي تحت الضغط البيعي، والهدف المتوقع $tpText."
            SignalDirection.NEUTRAL ->
                "السوق في نطاق عرضي: المؤشرات متعادلة، يفضل انتظار كسر واضح لمستويات السيولة."
        }
        val summaryArabic = when (gatekeeperStatus) {
            GatekeeperStatus.BLOCKED -> "⏸️ الفلاتر غير مكتملة ($passedCount/$totalCount)"
            GatekeeperStatus.MEDIUM_RISK -> "⚠️ مخاطرة متوسطة (Medium Risk • $passedCount/$totalCount) • $baseSummaryArabic"
            GatekeeperStatus.WARNING -> "⚠️ تنبيه ($passedCount/$totalCount فلاتر ناجحة) • $baseSummaryArabic"
            GatekeeperStatus.CLEAN_PASS -> baseSummaryArabic
        }

        val strongForecastArabic = if (gatekeeperStatus == GatekeeperStatus.BLOCKED) {
            "⏸️ الفلاتر غير مكتملة ($passedCount/$totalCount)"
        } else {
            when (direction) {
                SignalDirection.BULLISH -> "التوقع القوي: الشموع الـ 3 القادمة صاعدة إلى $tpText."
                SignalDirection.BEARISH -> "التوقع القوي: الشموع الـ 3 القادمة هابطة إلى $tpText."
                SignalDirection.NEUTRAL -> "التوقع القوي: تذبذب محصور قرب ${formatPrice(entryPrice, decimals)} بانتظار اختراق."
            }
        }

        val invalidationArabic = "إذا كسر السعر $slText، فهذا التوقع ملغى."

        val breakevenTrigger = when (direction) {
            SignalDirection.BEARISH -> entryPrice - (actualReward * 0.75)
            else -> entryPrice + (actualReward * 0.75)
        }

        val computedInsideCandle = existingInsideCandle ?: if (candles.isNotEmpty()) {
            InsideCandleEngine.analyze(candles = candles, timeframe = timeframe)
        } else {
            null
        }

        return SignalResult(
            instrument = instrument,
            timeframe = timeframe,
            sourceBadge = sourceBadge,
            timestampDisplay = timestampDisplay,
            currentPrice = currentPrice,
            bidPrice = bid,
            askPrice = ask,
            spreadValue = spread,
            priceChangePercent = changePct,
            direction = direction,
            confidencePercent = finalConfidence,
            quality = finalQuality,
            summaryArabic = summaryArabic,
            strongForecastArabic = strongForecastArabic,
            invalidationArabic = invalidationArabic,
            pendingOrderTypeArabic = pendingOrderTypeArabic,
            entryPrice = entryPrice,
            stopLoss = stopLoss,
            takeProfit = takeProfit,
            breakevenTriggerPrice = breakevenTrigger,
            riskRewardRatio = actualRR,
            isMt5Synced = isMt5Synced,
            safetyFilters = filters,
            safetyPassedCount = passedCount,
            gatekeeperStatus = gatekeeperStatus,
            isWeekendClosed = effectiveWeekendClosed,
            indicators = indicators,
            confidenceBreakdown = finalBreakdown,
            insideCandle = computedInsideCandle
        )
    }

    /**
     * Evaluates the 5 relaxed core filters:
     * 1. Fake-out Scanner
     * 2. Stop Hunt / Wick Filter
     * 3. Bullish / Bearish Candle (relaxed — no Engulfing required)
     * 4. Session (London / NY)
     * 5. R:R >= 1:1.5
     */
    fun evaluateFiveCoreFilters(
        direction: SignalDirection,
        actualRR: Double,
        indicators: IndicatorSnapshot,
        candles: List<Candle>,
        currentPrice: Double,
        utcHourOverride: Int? = null
    ): List<SafetyFilterResult> {
        val last = candles.lastOrNull()
        val prev = if (candles.size >= 2) candles[candles.lastIndex - 1] else null
        val atr = max(indicators.atr14, currentPrice * 0.0005)

        // 1. Fake-out Scanner
        val fakeOutPassed = if (candles.size >= 5) {
            val recent = candles.takeLast(5)
            val prev3High = recent.dropLast(1).maxOf { it.high }
            val prev3Low = recent.dropLast(1).minOf { it.low }
            when (direction) {
                SignalDirection.BULLISH -> currentPrice > indicators.ema20 || currentPrice >= prev3Low
                SignalDirection.BEARISH -> currentPrice < indicators.ema20 || currentPrice <= prev3High
                SignalDirection.NEUTRAL -> false
            }
        } else {
            direction != SignalDirection.NEUTRAL
        }

        // 2. Stop Hunt / Wick Filter
        val stopHuntPassed = if (last != null) {
            val body = abs(last.close - last.open).coerceAtLeast(atr * 0.08)
            val upperWick = max(0.0, last.high - max(last.open, last.close))
            val lowerWick = max(0.0, min(last.open, last.close) - last.low)
            val maxAllowed = max(body * 2.5, atr * 0.85)
            when (direction) {
                SignalDirection.BULLISH -> upperWick <= maxAllowed
                SignalDirection.BEARISH -> lowerWick <= maxAllowed
                SignalDirection.NEUTRAL -> upperWick <= maxAllowed && lowerWick <= maxAllowed
            }
        } else {
            true
        }

        // 3. Relaxed Candle Filter: bullish/bearish last candle even without Engulfing
        val isEngulfing = if (last != null && prev != null) {
            when (direction) {
                SignalDirection.BULLISH -> last.close > last.open && prev.close < prev.open &&
                    last.close >= prev.open && last.open <= prev.close
                SignalDirection.BEARISH -> last.close < last.open && prev.close > prev.open &&
                    last.close <= prev.open && last.open >= prev.close
                SignalDirection.NEUTRAL -> false
            }
        } else {
            false
        }
        val candlePassed = when {
            direction == SignalDirection.NEUTRAL -> false
            last != null -> when (direction) {
                SignalDirection.BULLISH -> last.close > last.open
                SignalDirection.BEARISH -> last.close < last.open
                SignalDirection.NEUTRAL -> false
            }
            else -> when (direction) {
                SignalDirection.BULLISH -> currentPrice > indicators.ema50
                SignalDirection.BEARISH -> currentPrice < indicators.ema50
                SignalDirection.NEUTRAL -> false
            }
        }
        val candleDetail = when {
            !candlePassed -> "شمعة معاكسة للاتجاه"
            isEngulfing -> "ابتلاع قوي"
            direction == SignalDirection.BULLISH -> "شمعة صاعدة"
            else -> "شمعة هابطة"
        }

        // 4. Session (London 07-15 UTC / NY 12-20 UTC)
        val utcHour = utcHourOverride ?: Calendar.getInstance(TimeZone.getTimeZone("UTC")).get(Calendar.HOUR_OF_DAY)
        val londonOpen = utcHour in 7..15
        val nyOpen = utcHour in 12..20
        val sessionPassed = londonOpen || nyOpen
        val sessionDetail = when {
            londonOpen && nyOpen -> "تداخل لندن ونيويورك"
            londonOpen -> "جلسة لندن نشطة"
            nyOpen -> "جلسة نيويورك نشطة"
            else -> "خارج ذروة لندن/نيويورك ($utcHour GMT)"
        }

        // 5. R:R >= 1:1.5
        val rrPassed = actualRR >= 1.5

        return listOf(
            SafetyFilterResult(
                id = 1,
                nameArabic = "ماسح الاختراق الكاذب",
                passed = fakeOutPassed,
                detailArabic = if (fakeOutPassed) "اختراق نظيف" else "اشتباه اختراق كاذب"
            ),
            SafetyFilterResult(
                id = 2,
                nameArabic = "صائد السيولة (الذيل)",
                passed = stopHuntPassed,
                detailArabic = if (stopHuntPassed) "بدون ذيل سحب" else "ذيل رفض حاد"
            ),
            SafetyFilterResult(
                id = 3,
                nameArabic = "شمعة الاتجاه",
                passed = candlePassed,
                detailArabic = candleDetail
            ),
            SafetyFilterResult(
                id = 4,
                nameArabic = "جلسة لندن / نيويورك",
                passed = sessionPassed,
                detailArabic = sessionDetail
            ),
            SafetyFilterResult(
                id = 5,
                nameArabic = "العائد للمخاطرة ≥ 1:1.5",
                passed = rrPassed,
                detailArabic = String.format(java.util.Locale.US, "1:%.1f", actualRR)
            )
        )
    }

    fun evaluateEightGatekeeperFilters(
        direction: SignalDirection,
        actualRR: Double,
        indicators: IndicatorSnapshot,
        candles: List<Candle>,
        currentPrice: Double,
        h1Candles: List<Candle> = emptyList(),
        utcHourOverride: Int? = null,
        isWeekendOverride: Boolean? = null,
        breakdown: ConfidenceBoosterBreakdown? = null
    ): List<SafetyFilterResult> {
        val coreFive = evaluateFiveCoreFilters(
            direction = direction,
            actualRR = actualRR,
            indicators = indicators,
            candles = candles,
            currentPrice = currentPrice,
            utcHourOverride = utcHourOverride
        )

        val liquidityEval = if (breakdown == null) {
            evaluateInstitutionalLiquidityConfirmation(candles, direction)
        } else null

        val liquidityConfirmed = breakdown?.institutionalLiquidityDetected ?: liquidityEval?.confirmed ?: false
        val structureAligned = when (direction) {
            SignalDirection.BULLISH -> currentPrice >= indicators.ema50
            SignalDirection.BEARISH -> currentPrice <= indicators.ema50
            SignalDirection.NEUTRAL -> false
        }
        val filter6Passed = direction != SignalDirection.NEUTRAL &&
            (liquidityConfirmed || indicators.whaleDetected || structureAligned)
        val filter6Detail = when {
            liquidityConfirmed -> "سحب سيولة + بلوك أوامر (+15%)"
            indicators.whaleDetected -> "نشاط حيتان مؤكد"
            structureAligned -> "توافق مع هيكل EMA50"
            else -> "غياب السيولة المؤسسية"
        }

        val mtfDelta = breakdown?.timeframeAlignmentDelta ?: 0
        val h1TrendAligned = if (h1Candles.size >= 20 && direction != SignalDirection.NEUTRAL) {
            val h1Closes = h1Candles.map { it.close }
            val h1Ema20 = calculateEmaSeries(h1Closes, 20).last()
            when (direction) {
                SignalDirection.BULLISH -> h1Closes.last() >= h1Ema20
                SignalDirection.BEARISH -> h1Closes.last() <= h1Ema20
                SignalDirection.NEUTRAL -> false
            }
        } else {
            true
        }
        val filter7Passed = direction != SignalDirection.NEUTRAL && mtfDelta >= 0 && h1TrendAligned
        val filter7Detail = when {
            mtfDelta > 0 -> "توافق كامل 5m/15m/1h (+20%)"
            mtfDelta < 0 || !h1TrendAligned -> "تعارض الفريمات (-10%)"
            else -> "توافق اتجاه الفريم النشط"
        }

        val momentumConfirmed = breakdown?.momentumConfirmed
            ?: evaluateMomentumConfirmation3Candles(candles, direction).confirmed
        val pulseDelta = breakdown?.marketPulseDelta
            ?: evaluateMarketPulseVolatility(candles, indicators.atr14, currentPrice, InstrumentCategory.METALS).delta
        val filter8Passed = direction != SignalDirection.NEUTRAL && (momentumConfirmed || pulseDelta >= 0)
        val filter8Detail = when {
            pulseDelta < 0 -> "تقلب متطرف (-15%)"
            momentumConfirmed && pulseDelta > 0 -> "زخم 3 شموع + نبض مستقر (+15%)"
            momentumConfirmed -> "زخم 3 شموع قوي (+10%)"
            pulseDelta > 0 -> "نبض سوق مستقر (+5%)"
            else -> "زخم أو نبض غير حاسم"
        }

        return coreFive + listOf(
            SafetyFilterResult(
                id = 6,
                nameArabic = "السيولة المؤسسية وبلوك الأوامر",
                passed = filter6Passed,
                detailArabic = filter6Detail
            ),
            SafetyFilterResult(
                id = 7,
                nameArabic = "توافق الفريمات (5m / 15m / 1h)",
                passed = filter7Passed,
                detailArabic = filter7Detail
            ),
            SafetyFilterResult(
                id = 8,
                nameArabic = "زخم 3 شموع ونبض السوق",
                passed = filter8Passed,
                detailArabic = filter8Detail
            )
        )
    }

    fun evaluateSevenSafetyFilters(
        direction: SignalDirection,
        actualRR: Double,
        indicators: IndicatorSnapshot,
        candles: List<Candle>,
        currentPrice: Double,
        utcHourOverride: Int? = null,
        isWeekendOverride: Boolean? = null
    ): List<SafetyFilterResult> = evaluateEightGatekeeperFilters(
        direction = direction,
        actualRR = actualRR,
        indicators = indicators,
        candles = candles,
        currentPrice = currentPrice,
        utcHourOverride = utcHourOverride,
        isWeekendOverride = isWeekendOverride
    )

    // =========================================================================
    // 4 New 98%-Target Institutional & Structural Confidence Boosters
    // =========================================================================

    data class BoosterEvaluation(
        val confirmed: Boolean,
        val delta: Int,
        val detailArabic: String,
        val alignedCount: Int = 0
    )

    /**
     * 1. Institutional Liquidity Confirmation (+15%):
     * Detects a liquidity sweep below/above prior swing extreme followed by an order-block displacement.
     */
    fun evaluateInstitutionalLiquidityConfirmation(
        candles: List<Candle>,
        direction: SignalDirection
    ): BoosterEvaluation {
        if (candles.size < 14 || direction == SignalDirection.NEUTRAL) {
            return BoosterEvaluation(
                confirmed = false,
                delta = 0,
                detailArabic = "لا يوجد سحب سيولة + بلوك أوامر مؤكد"
            )
        }
        val window = candles.takeLast(min(24, candles.size))
        val splitIdx = (window.size - 6).coerceAtLeast(4)
        val priorSwings = window.subList(0, splitIdx)
        val recentSlice = window.subList(splitIdx, window.size)

        val priorLow = priorSwings.minOf { it.low }
        val priorHigh = priorSwings.maxOf { it.high }
        val avgRange = window.map { max(it.high - it.low, 1e-8) }.average().coerceAtLeast(1e-8)

        val sweepDetected = when (direction) {
            SignalDirection.BULLISH -> recentSlice.any { c ->
                val range = max(c.high - c.low, 1e-8)
                val lowerWick = min(c.open, c.close) - c.low
                (c.low < priorLow && c.close > priorLow) || (lowerWick > range * 0.45 && c.close >= c.open)
            }
            SignalDirection.BEARISH -> recentSlice.any { c ->
                val range = max(c.high - c.low, 1e-8)
                val upperWick = c.high - max(c.open, c.close)
                (c.high > priorHigh && c.close < priorHigh) || (upperWick > range * 0.45 && c.close <= c.open)
            }
            SignalDirection.NEUTRAL -> false
        }

        // Order Block: opposing origin candle immediately followed by strong displacement candle in signal direction
        var orderBlockFound = false
        for (i in 0 until window.size - 1) {
            val origin = window[i]
            val displacement = window[i + 1]
            val dispBody = abs(displacement.close - displacement.open)
            val isStrongDisp = dispBody >= avgRange * 1.15
            when (direction) {
                SignalDirection.BULLISH -> {
                    val isBearishOrigin = origin.close <= origin.open
                    val isBullDisp = displacement.close > displacement.open && displacement.close > origin.high
                    if (isBearishOrigin && isBullDisp && isStrongDisp) {
                        orderBlockFound = true
                        break
                    }
                }
                SignalDirection.BEARISH -> {
                    val isBullishOrigin = origin.close >= origin.open
                    val isBearDisp = displacement.close < displacement.open && displacement.close < origin.low
                    if (isBullishOrigin && isBearDisp && isStrongDisp) {
                        orderBlockFound = true
                        break
                    }
                }
                SignalDirection.NEUTRAL -> Unit
            }
        }

        return if (sweepDetected && orderBlockFound) {
            BoosterEvaluation(
                confirmed = true,
                delta = 15,
                detailArabic = "تأكيد سحب سيولة + Order Block مؤسسي (+15%)"
            )
        } else {
            BoosterEvaluation(
                confirmed = false,
                delta = 0,
                detailArabic = "سحب السيولة وكتلة الأوامر غير مكتملين معاً"
            )
        }
    }

    /**
     * 2. Timeframe Alignment (5m, 15m, 1h):
     * All 3 aligned => +20%. Conflicting => -10%. Incomplete => 0%.
     */
    fun evaluateTimeframeAlignment5m15m1h(
        direction: SignalDirection,
        primaryTimeframe: Timeframe,
        primaryCandles: List<Candle>,
        multiTimeframeCandles: Map<Timeframe, List<Candle>>
    ): BoosterEvaluation {
        if (direction == SignalDirection.NEUTRAL) {
            return BoosterEvaluation(false, 0, "الاتجاه محايد", 0)
        }
        val targetTfs = listOf(Timeframe.M5, Timeframe.M15, Timeframe.H1)
        val biases = ArrayList<SignalDirection>(3)
        for (tf in targetTfs) {
            val tfCandles = multiTimeframeCandles[tf]
                ?: if (tf == primaryTimeframe) primaryCandles else emptyList()
            if (tfCandles.size < 10) continue
            val closes = tfCandles.map { it.close }
            val lastClose = closes.last()
            val ema20 = calculateEmaSeries(closes, min(20, closes.size)).last()
            val ema50 = calculateEmaSeries(closes, min(50, closes.size)).last()
            val rsi = computeBotRsi(closes, 14)
            val tfDir = when {
                (lastClose > ema20 && ema20 >= ema50) || (lastClose > ema50 && rsi > 52.0) -> SignalDirection.BULLISH
                (lastClose < ema20 && ema20 <= ema50) || (lastClose < ema50 && rsi < 48.0) -> SignalDirection.BEARISH
                else -> SignalDirection.NEUTRAL
            }
            biases.add(tfDir)
        }

        if (biases.size < 2) {
            return BoosterEvaluation(
                confirmed = false,
                delta = 0,
                detailArabic = "بيانات 5m/15m/1h غير مكتملة بعد",
                alignedCount = biases.count { it == direction }
            )
        }

        val alignedCount = biases.count { it == direction }
        val hasConflict = biases.any { it != SignalDirection.NEUTRAL && it != direction }

        return when {
            biases.size == 3 && alignedCount == 3 -> BoosterEvaluation(
                confirmed = true,
                delta = 20,
                detailArabic = "توافق 5m و 15m و 1h بالكامل (+20%)",
                alignedCount = 3
            )
            hasConflict -> BoosterEvaluation(
                confirmed = false,
                delta = -10,
                detailArabic = "تعارض بين فريمات 5m / 15m / 1h (-10%)",
                alignedCount = alignedCount
            )
            else -> BoosterEvaluation(
                confirmed = false,
                delta = 0,
                detailArabic = "توافق جزئي ($alignedCount/${biases.size})",
                alignedCount = alignedCount
            )
        }
    }

    /**
     * 3. Momentum Confirmation (+10%):
     * Last 3 candles have rising volume AND strong directional closes.
     */
    fun evaluateMomentumConfirmation3Candles(
        candles: List<Candle>,
        direction: SignalDirection
    ): BoosterEvaluation {
        if (candles.size < 3 || direction == SignalDirection.NEUTRAL) {
            return BoosterEvaluation(false, 0, "زخم 3 شموع غير مؤكد")
        }
        val last3 = candles.takeLast(3)
        val c0 = last3[0]
        val c1 = last3[1]
        val c2 = last3[2]

        val strongCloses = last3.all { c ->
            val range = max(c.high - c.low, 1e-8)
            val body = abs(c.close - c.open)
            val strongBody = body >= range * 0.45
            when (direction) {
                SignalDirection.BULLISH -> c.close > c.open && strongBody
                SignalDirection.BEARISH -> c.close < c.open && strongBody
                SignalDirection.NEUTRAL -> false
            }
        }
        val progressiveCloses = when (direction) {
            SignalDirection.BULLISH -> c0.close < c1.close && c1.close < c2.close
            SignalDirection.BEARISH -> c0.close > c1.close && c1.close > c2.close
            SignalDirection.NEUTRAL -> false
        }
        val hasVolume = last3.any { it.volume > 0.0 }
        val volumeIncreasing = if (hasVolume) {
            c0.volume < c1.volume && c1.volume < c2.volume
        } else {
            val b0 = abs(c0.close - c0.open)
            val b1 = abs(c1.close - c1.open)
            val b2 = abs(c2.close - c2.open)
            b1 >= b0 * 0.9 && b2 > b1
        }

        return if (strongCloses && progressiveCloses && volumeIncreasing) {
            BoosterEvaluation(
                confirmed = true,
                delta = 10,
                detailArabic = "تزايد السيولة وإغلاق قوي لآخر 3 شموع (+10%)"
            )
        } else {
            BoosterEvaluation(
                confirmed = false,
                delta = 0,
                detailArabic = "زخم 3 شموع لم يكتمل (حجم أو قوة إغلاق)"
            )
        }
    }

    /**
     * 4. Market Pulse (Volatility):
     * Stable volatility => +5%. Extreme volatility => -15%.
     */
    fun evaluateMarketPulseVolatility(
        candles: List<Candle>,
        atr14: Double,
        currentPrice: Double,
        category: InstrumentCategory = InstrumentCategory.METALS
    ): BoosterEvaluation {
        if (candles.size < 5 || currentPrice <= 0.0 || atr14 <= 0.0) {
            return BoosterEvaluation(false, 0, "نبض السوق غير كافٍ للقياس")
        }
        val isHighBeta = category == InstrumentCategory.CRYPTO || category == InstrumentCategory.INDICES
        val atrPct = atr14 / currentPrice
        val lastRange = max(candles.last().high - candles.last().low, 0.0)
        val rangeToAtr = lastRange / atr14

        val extremeAtrLimit = if (isHighBeta) 0.030 else 0.012
        val stableMaxAtr = if (isHighBeta) 0.024 else 0.0095
        val stableMinAtr = if (isHighBeta) 0.0004 else 0.0001
        val isWhaleSpike = detectLiveWhale(candles) != 0

        return when {
            atrPct > extremeAtrLimit || (!isWhaleSpike && rangeToAtr > 2.35) -> BoosterEvaluation(
                confirmed = false,
                delta = -15,
                detailArabic = "نبض متطرف: تقلب حاد يرفع المخاطرة (-15%)"
            )
            atrPct in stableMinAtr..stableMaxAtr && rangeToAtr <= 1.75 -> BoosterEvaluation(
                confirmed = true,
                delta = 5,
                detailArabic = "نبض السوق مستقر ومتوازن (+5%)"
            )
            else -> BoosterEvaluation(
                confirmed = false,
                delta = 0,
                detailArabic = "نبض السوق معتدل (0%)"
            )
        }
    }

    private fun computePivots(high: Double, low: Double, close: Double): PivotLevels {
        val pp = (high + low + close) / 3.0
        val r1 = (2.0 * pp) - low
        val s1 = (2.0 * pp) - high
        val r2 = pp + (high - low)
        val s2 = pp - (high - low)
        return PivotLevels(pivot = pp, r1 = r1, s1 = s1, r2 = r2, s2 = s2)
    }

    private fun adxStatusLabel(adx: Double): String = when {
        adx >= 40.0 -> "ترند قوي جداً"
        adx >= 25.0 -> "ترند واضح"
        adx >= 15.0 -> "بداية اتجاه (ADX ≥ 15)"
        else -> "عرضي"
    }

    private fun fearGreedStatusLabel(score: Int): String = when {
        score >= 75 -> "طمع شديد"
        score >= 58 -> "طمع"
        score >= 42 -> "محايد"
        score >= 25 -> "خوف"
        else -> "خوف شديد"
    }

    fun calculateEmaSeries(values: List<Double>, period: Int): List<Double> {
        if (values.isEmpty()) return emptyList()
        val p = max(1, period)
        val k = 2.0 / (p + 1.0)
        val result = ArrayList<Double>(values.size)
        var ema = values.first()
        result.add(ema)
        for (i in 1 until values.size) {
            ema = (values[i] * k) + (ema * (1.0 - k))
            result.add(ema)
        }
        return result
    }

    fun calculateRsi(closes: List<Double>, period: Int = 14): Double {
        if (closes.size <= period) return 50.0
        var gainSum = 0.0
        var lossSum = 0.0
        for (i in 1..period) {
            val diff = closes[i] - closes[i - 1]
            if (diff >= 0) gainSum += diff else lossSum += -diff
        }
        var avgGain = gainSum / period
        var avgLoss = lossSum / period
        for (i in (period + 1) until closes.size) {
            val diff = closes[i] - closes[i - 1]
            val gain = if (diff > 0) diff else 0.0
            val loss = if (diff < 0) -diff else 0.0
            avgGain = ((avgGain * (period - 1)) + gain) / period
            avgLoss = ((avgLoss * (period - 1)) + loss) / period
        }
        if (avgLoss == 0.0) return 100.0
        val rs = avgGain / avgLoss
        return 100.0 - (100.0 / (1.0 + rs))
    }

    data class MacdValue(
        val line: Double,
        val signal: Double,
        val histogram: Double,
        val histogramRising: Boolean
    )

    fun calculateMacd(closes: List<Double>): MacdValue {
        val ema12 = calculateEmaSeries(closes, 12)
        val ema26 = calculateEmaSeries(closes, 26)
        val macdLineSeries = ema12.indices.map { idx -> ema12[idx] - ema26[idx] }
        val signalSeries = calculateEmaSeries(macdLineSeries, 9)
        val histSeries = macdLineSeries.indices.map { idx -> macdLineSeries[idx] - signalSeries[idx] }
        val lastHist = histSeries.last()
        val prevHist = if (histSeries.size >= 2) histSeries[histSeries.lastIndex - 1] else lastHist
        return MacdValue(
            line = macdLineSeries.last(),
            signal = signalSeries.last(),
            histogram = lastHist,
            histogramRising = lastHist > prevHist
        )
    }

    fun calculateAtr(candles: List<Candle>, period: Int = 14): Double {
        if (candles.size < 2) return 0.0
        val trs = ArrayList<Double>(candles.size - 1)
        for (i in 1 until candles.size) {
            val cur = candles[i]
            val prevClose = candles[i - 1].close
            val tr = max(
                cur.high - cur.low,
                max(abs(cur.high - prevClose), abs(cur.low - prevClose))
            )
            trs.add(tr)
        }
        val p = min(period, trs.size)
        var atr = trs.take(p).average()
        for (i in p until trs.size) {
            atr = ((atr * (p - 1)) + trs[i]) / p
        }
        return atr
    }

    data class AdxResult(
        val adx: Double,
        val plusDi: Double,
        val minusDi: Double
    )

    fun calculateAdx(candles: List<Candle>, period: Int = 14): AdxResult {
        if (candles.size < period + 2) return AdxResult(20.0, 20.0, 20.0)
        val trList = ArrayList<Double>(candles.size - 1)
        val plusDmList = ArrayList<Double>(candles.size - 1)
        val minusDmList = ArrayList<Double>(candles.size - 1)

        for (i in 1 until candles.size) {
            val cur = candles[i]
            val prev = candles[i - 1]
            val upMove = cur.high - prev.high
            val downMove = prev.low - cur.low

            val plusDm = if (upMove > downMove && upMove > 0.0) upMove else 0.0
            val minusDm = if (downMove > upMove && downMove > 0.0) downMove else 0.0
            val tr = max(
                cur.high - cur.low,
                max(abs(cur.high - prev.close), abs(cur.low - prev.close))
            )
            trList.add(tr)
            plusDmList.add(plusDm)
            minusDmList.add(minusDm)
        }

        if (trList.size <= period) return AdxResult(20.0, 20.0, 20.0)

        var smoothedTr = trList.take(period).sum()
        var smoothedPlusDm = plusDmList.take(period).sum()
        var smoothedMinusDm = minusDmList.take(period).sum()

        val dxValues = ArrayList<Double>()
        var lastPlusDi = 0.0
        var lastMinusDi = 0.0

        for (i in period until trList.size) {
            smoothedTr = smoothedTr - (smoothedTr / period) + trList[i]
            smoothedPlusDm = smoothedPlusDm - (smoothedPlusDm / period) + plusDmList[i]
            smoothedMinusDm = smoothedMinusDm - (smoothedMinusDm / period) + minusDmList[i]

            if (smoothedTr > 1e-10) {
                lastPlusDi = (smoothedPlusDm / smoothedTr) * 100.0
                lastMinusDi = (smoothedMinusDm / smoothedTr) * 100.0
                val diSum = lastPlusDi + lastMinusDi
                val dx = if (diSum > 1e-10) (abs(lastPlusDi - lastMinusDi) / diSum) * 100.0 else 0.0
                dxValues.add(dx)
            }
        }

        if (dxValues.isEmpty()) return AdxResult(20.0, lastPlusDi, lastMinusDi)
        val initCount = min(period, dxValues.size)
        var adx = dxValues.take(initCount).average()
        for (i in initCount until dxValues.size) {
            adx = ((adx * (period - 1)) + dxValues[i]) / period
        }
        return AdxResult(
            adx = adx.coerceIn(0.0, 99.0),
            plusDi = lastPlusDi.coerceIn(0.0, 99.0),
            minusDi = lastMinusDi.coerceIn(0.0, 99.0)
        )
    }

    // =========================================================================
    // Exact bot.py Indicator Implementations & Under-the-Hood Brain Detectors
    // =========================================================================

    fun computeBotRsi(closes: List<Double>, period: Int = 14): Double {
        if (closes.size <= period) return 50.0
        val gains = ArrayList<Double>(closes.size - 1)
        val losses = ArrayList<Double>(closes.size - 1)
        for (i in 1 until closes.size) {
            val d = closes[i] - closes[i - 1]
            gains.add(max(d, 0.0))
            losses.add(max(-d, 0.0))
        }
        if (gains.size < period) return 50.0
        val ag = gains.takeLast(period).sum() / period
        val al = losses.takeLast(period).sum() / period
        return if (al == 0.0) 100.0 else 100.0 - (100.0 / (1.0 + (ag / al)))
    }

    fun computeBotAtr(candles: List<Candle>, period: Int = 14): Double {
        if (candles.size < 2) return 0.0
        val trs = ArrayList<Double>(candles.size - 1)
        for (i in 1 until candles.size) {
            val cur = candles[i]
            val prevClose = candles[i - 1].close
            val tr = max(
                cur.high - cur.low,
                max(abs(cur.high - prevClose), abs(cur.low - prevClose))
            )
            trs.add(tr)
        }
        return if (trs.size >= period) trs.takeLast(period).sum() / period else 0.0
    }

    fun computeBotAdx(candles: List<Candle>, period: Int = 14): AdxResult {
        if (candles.size < period + 1) return AdxResult(0.0, 0.0, 0.0)
        val plusDm = ArrayList<Double>(candles.size - 1)
        val minusDm = ArrayList<Double>(candles.size - 1)
        val trs = ArrayList<Double>(candles.size - 1)

        for (i in 1 until candles.size) {
            val cur = candles[i]
            val prev = candles[i - 1]
            val upMove = cur.high - prev.high
            val downMove = prev.low - cur.low
            plusDm.add(if (upMove > downMove && upMove > 0.0) upMove else 0.0)
            minusDm.add(if (downMove > upMove && downMove > 0.0) downMove else 0.0)
            trs.add(
                max(
                    cur.high - cur.low,
                    max(abs(cur.high - prev.close), abs(cur.low - prev.close))
                )
            )
        }
        if (trs.size < period) return AdxResult(0.0, 0.0, 0.0)
        val atr = trs.takeLast(period).sum() / period
        if (atr == 0.0) return AdxResult(0.0, 0.0, 0.0)
        val plusDi = ((plusDm.takeLast(period).sum() / period) / atr) * 100.0
        val minusDi = ((minusDm.takeLast(period).sum() / period) / atr) * 100.0
        val diSum = plusDi + minusDi
        val adx = if (diSum > 0.0) (abs(plusDi - minusDi) / diSum) * 100.0 else 0.0
        return AdxResult(
            adx = adx.coerceIn(0.0, 100.0),
            plusDi = plusDi.coerceIn(0.0, 100.0),
            minusDi = minusDi.coerceIn(0.0, 100.0)
        )
    }

    fun detectAdvancedStructure(candles: List<Candle>): String {
        if (candles.size < 30) return "neutral"
        val last30 = candles.takeLast(30)
        val highs = last30.map { it.high }
        val lows = last30.map { it.low }
        val hh = highs[29] > highs[20] && highs[20] > highs[10]
        val hl = lows[29] > lows[20] && lows[20] > lows[10]
        val lh = highs[29] < highs[20] && highs[20] < highs[10]
        val ll = lows[29] < lows[20] && lows[20] < lows[10]
        return when {
            hh && hl -> "strong_up"
            lh && ll -> "strong_down"
            hh && !hl -> "up"
            ll && !lh -> "down"
            else -> "neutral"
        }
    }

    fun detectCandlestickSignal(candles: List<Candle>): Int {
        if (candles.size < 3) return 0
        val last = candles.last()
        val prev = candles[candles.lastIndex - 1]
        val o = last.open
        val h = last.high
        val l = last.low
        val c = last.close
        val po = prev.open
        val pc = prev.close

        val body = abs(c - o)
        val upper = h - max(o, c)
        val lower = min(o, c) - l

        val hammer = lower > body * 2.0 && upper < body * 0.5 && c > o
        val shootingStar = upper > body * 2.0 && lower < body * 0.5 && c < o
        val bullishEngulfing = c > o && po > pc && c > po && o < pc
        val bearishEngulfing = c < o && pc > po && c < po && o > pc

        return when {
            hammer || bullishEngulfing -> 1
            shootingStar || bearishEngulfing -> -1
            else -> 0
        }
    }

    fun computeWhaleDailyBias(dailyCandles: List<Candle>): Int {
        if (dailyCandles.size < 5) return 0
        val closes = dailyCandles.map { it.close }
        val rsi = computeBotRsi(closes, 14)
        val e20 = if (closes.size >= 20) calculateEmaSeries(closes, 20).last() else closes.last()
        val lastClose = closes.last()
        return when {
            lastClose > e20 && rsi > 50.0 -> 1
            lastClose < e20 && rsi < 50.0 -> -1
            else -> 0
        }
    }

    fun detectMarketCycle(candles: List<Candle>): String {
        if (candles.size < 100) return "neutral"
        val last100 = candles.takeLast(100)
        val closes = last100.map { it.close }
        val highs = last100.map { it.high }
        val lows = last100.map { it.low }

        val recentHigh = highs.takeLast(20).max()
        val recentLow = lows.takeLast(20).min()
        val prevHigh = highs.subList(40, 80).max()
        val prevLow = lows.subList(40, 80).min()
        val current = closes.last()

        return when {
            recentHigh > prevHigh && current > prevHigh -> "markup"
            recentLow < prevLow && current < prevLow -> "markdown"
            prevLow > 0.0 && abs(recentLow - prevLow) / prevLow < 0.02 && current > recentLow -> "accumulation"
            prevHigh > 0.0 && abs(recentHigh - prevHigh) / prevHigh < 0.02 && current < recentHigh -> "distribution"
            else -> "neutral"
        }
    }

    fun detectCrowdBehavior(candles: List<Candle>): String {
        if (candles.size < 30) return "neutral"
        val last30 = candles.takeLast(30)
        val upCount = last30.count { it.close > it.open }
        val downCount = last30.count { it.close < it.open }
        val baseClose = last30[20].close
        if (baseClose == 0.0) return "neutral"
        val momentum = ((last30.last().close - baseClose) / baseClose) * 100.0
        return when {
            upCount > 22 && momentum > 2.0 -> "extreme_greed"
            downCount > 22 && momentum < -2.0 -> "extreme_fear"
            else -> "neutral"
        }
    }

    fun detectLiveWhale(candles: List<Candle>): Int {
        if (candles.size < 20) return 0
        val last20 = candles.takeLast(20)
        val avgSize = last20.map { it.high - it.low }.average()
        if (avgSize <= 0.0) return 0
        val last = candles.last()
        val lastSize = last.high - last.low
        if (lastSize > avgSize * 5.0) {
            return if (last.close > last.open) 1 else -1
        }
        return 0
    }

    fun computeMultiDimensionalConsensus(multiTimeframeCandles: Map<Timeframe, List<Candle>>): Int {
        if (multiTimeframeCandles.isEmpty()) return 0
        val targetTfs = listOf(Timeframe.M5, Timeframe.M15, Timeframe.H1, Timeframe.H4, Timeframe.D1)
        var buyCount = 0
        var sellCount = 0
        var total = 0
        for (tf in targetTfs) {
            val tfCandles = multiTimeframeCandles[tf]
            if (tfCandles.isNullOrEmpty()) continue
            val rsi = computeBotRsi(tfCandles.map { it.close }, 14)
            if (rsi < 40.0) buyCount++
            else if (rsi > 60.0) sellCount++
            total++
        }
        if (total == 0) return 0
        val buyConf = (buyCount * 100) / total
        val sellConf = (sellCount * 100) / total
        return when {
            buyCount > sellCount && buyConf >= 60 -> 1
            sellCount > buyCount && sellConf >= 60 -> -1
            else -> 0
        }
    }

    fun detectKillCandle(candles: List<Candle>): Boolean {
        if (candles.size < 3) return false
        val last = candles.last()
        val size = last.high - last.low
        val prior = candles.takeLast(10).dropLast(1)
        if (prior.isEmpty()) return false
        val avgSize = prior.map { it.high - it.low }.average()
        return avgSize > 0.0 && size > avgSize * 3.0
    }

    fun checkReversalWarning(candles: List<Candle>, direction: SignalDirection): Int {
        if (candles.size < 10 || direction == SignalDirection.NEUTRAL) return 0
        val closes = candles.map { it.close }
        val price = closes.last()
        val last = candles.last()
        val prev = candles[candles.lastIndex - 1]
        val lastBody = abs(last.close - last.open)
        val prevBody = abs(prev.close - prev.open)
        val isBullishCandle = last.close > last.open

        var warningCount = 0

        if (direction == SignalDirection.BULLISH && !isBullishCandle && lastBody > prevBody * 2.0) {
            warningCount++
        }
        if (direction == SignalDirection.BEARISH && isBullishCandle && lastBody > prevBody * 2.0) {
            warningCount++
        }

        val recent20 = candles.takeLast(min(20, candles.size)).dropLast(1)
        if (recent20.isNotEmpty()) {
            val support = recent20.minOf { it.low }
            val resistance = recent20.maxOf { it.high }
            if (direction == SignalDirection.BULLISH && price < support * 0.999) warningCount++
            if (direction == SignalDirection.BEARISH && price > resistance * 1.001) warningCount++
        }

        val rsi = computeBotRsi(closes, 14)
        if (direction == SignalDirection.BULLISH && rsi > 55.0) warningCount++
        if (direction == SignalDirection.BEARISH && rsi < 45.0) warningCount++

        val md = calculateMacd(closes)
        if (direction == SignalDirection.BULLISH && md.line < md.signal) warningCount++
        if (direction == SignalDirection.BEARISH && md.line > md.signal) warningCount++

        if (detectKillCandle(candles)) {
            if (direction == SignalDirection.BULLISH && !isBullishCandle) warningCount++
            if (direction == SignalDirection.BEARISH && isBullishCandle) warningCount++
        }

        return warningCount
    }
}
