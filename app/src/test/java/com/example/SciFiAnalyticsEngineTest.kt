package com.example

import com.example.domain.SciFiAnalyticsEngine
import com.example.model.Candle
import com.example.model.EconomicNewsEvent
import com.example.model.GatekeeperStatus
import com.example.model.IndicatorSnapshot
import com.example.model.InstrumentCatalog
import com.example.model.MonitoredOpenTrade
import com.example.model.NewsImpact
import com.example.model.PivotLevels
import com.example.model.ProphecyEntry
import com.example.model.ProphecyStatus
import com.example.model.SignalDirection
import com.example.model.SignalQuality
import com.example.model.SignalResult
import com.example.model.Timeframe
import com.example.model.TwinEmotionalState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.max
import kotlin.math.min

class SciFiAnalyticsEngineTest {

    private val engine = SciFiAnalyticsEngine()
    private val gold = InstrumentCatalog.findBySymbol("XAU/USD")

    private fun makeCandles(count: Int = 40, step: Double = 1.6, spikeIndex: Int = -1): List<Candle> {
        val list = ArrayList<Candle>(count)
        var p = 3000.0
        for (i in 0 until count) {
            val delta = if (i == spikeIndex) step * 5.0 else step
            val open = p
            val close = open + delta
            val wick = if (i == spikeIndex) 5.5 else 0.7
            list.add(
                Candle(
                    datetime = "2026-12-06 10:${String.format("%02d", i % 60)}:00",
                    open = open,
                    high = max(open, close) + wick,
                    low = min(open, close) - wick,
                    close = close,
                    volume = if (i == spikeIndex) 9200.0 else 1400.0
                )
            )
            p = close
        }
        return list
    }

    private fun makeSignal(
        direction: SignalDirection = SignalDirection.BULLISH,
        price: Double = 3100.0,
        confidence: Int = 84,
        rsi: Double = 62.0,
        ema20: Double = 3090.0,
        macdHist: Double = 1.4
    ): SignalResult {
        val ind = IndicatorSnapshot(
            rsi14 = rsi,
            ema20 = ema20,
            ema50 = 3070.0,
            ema200 = 3040.0,
            macdLine = 2.5,
            macdSignal = 1.1,
            macdHistogram = macdHist,
            atr14 = 12.0,
            adx14 = 29.0,
            plusDi = 28.0,
            minusDi = 14.0,
            adxLabelArabic = "اتجاه قوي",
            fearGreedScore = 60,
            fearGreedLabelArabic = "تفاؤل",
            channelPositionPercent = 70.0,
            pivots = PivotLevels(3095.0, 3110.0, 3080.0, 3125.0, 3065.0),
            ema20Series = listOf(3085.0, 3090.0),
            ema50Series = listOf(3065.0, 3070.0),
            whaleDetected = true
        )
        return SignalResult(
            instrument = gold,
            timeframe = Timeframe.H1,
            sourceBadge = "LIVE",
            timestampDisplay = "12:00",
            currentPrice = price,
            bidPrice = price - 0.1,
            askPrice = price + 0.1,
            spreadValue = 0.2,
            priceChangePercent = 0.45,
            direction = direction,
            confidencePercent = confidence,
            quality = SignalQuality.HIGH_PROBABILITY,
            summaryArabic = "اختبار",
            strongForecastArabic = "صعود",
            invalidationArabic = "كسر الدعم",
            pendingOrderTypeArabic = "أمر فوري",
            entryPrice = price,
            stopLoss = if (direction == SignalDirection.BULLISH) price - 15.0 else price + 15.0,
            takeProfit = if (direction == SignalDirection.BULLISH) price + 35.0 else price - 35.0,
            breakevenTriggerPrice = price + 10.0,
            riskRewardRatio = 2.3,
            safetyPassedCount = 5,
            gatekeeperStatus = GatekeeperStatus.CLEAN_PASS,
            isWeekendClosed = false,
            indicators = ind
        )
    }

    @Test
    fun `buildHeatmapTile and buildWhaleLiquidityNodes score bullish and bearish candles accurately`() {
        val bullTile = engine.buildHeatmapTile(gold, makeCandles(35, step = 2.0))!!
        assertEquals(SignalDirection.BULLISH, bullTile.direction)
        assertTrue(bullTile.strengthScore > 20)

        val bearTile = engine.buildHeatmapTile(InstrumentCatalog.findBySymbol("EUR/USD"), makeCandles(35, step = -1.8))!!
        assertEquals(SignalDirection.BEARISH, bearTile.direction)
        assertTrue(bearTile.strengthScore < -20)

        val signal = makeSignal()
        val nodes = engine.buildWhaleLiquidityNodes(signal, makeCandles(30, spikeIndex = 25), listOf(bullTile, bearTile))
        assertTrue(nodes.size >= 2)
        assertTrue(nodes.any { it.symbol == "XAU/USD" })
    }

    @Test
    fun `evaluateMonitoredTradeReversal detects signal reversal and stop loss break`() {
        val openBuy = MonitoredOpenTrade(
            id = 1L,
            symbol = "XAU/USD",
            direction = SignalDirection.BULLISH,
            entryPrice = 3110.0,
            stopLoss = 3095.0,
            lotSize = 0.05
        )
        val bearishSignal = makeSignal(
            direction = SignalDirection.BEARISH,
            price = 3090.0,
            confidence = 78,
            rsi = 38.0,
            ema20 = 3102.0,
            macdHist = -1.2
        )
        val flagged = engine.evaluateMonitoredTradeReversal(openBuy, bearishSignal)
        assertTrue(flagged.isReversingAgainstUser)

        val safeBuySignal = makeSignal(direction = SignalDirection.BULLISH, price = 3120.0, confidence = 85)
        val safe = engine.evaluateMonitoredTradeReversal(openBuy, safeBuySignal)
        assertFalse(safe.isReversingAgainstUser)
    }

    @Test
    fun `evaluateProphecyWithLivePrice resolves CORRECT and MISSED statuses`() {
        val bullProp = ProphecyEntry(
            id = 10L,
            symbol = "XAU/USD",
            timeframeLabel = "1h",
            direction = SignalDirection.BULLISH,
            confidencePercent = 86,
            entryPrice = 3100.0,
            takeProfit = 3130.0,
            stopLoss = 3085.0,
            decimals = 2,
            timestampDisplay = "10:00",
            status = ProphecyStatus.PENDING
        )
        assertEquals(ProphecyStatus.CORRECT, engine.evaluateProphecyWithLivePrice(bullProp, 3135.0).status)
        assertEquals(ProphecyStatus.MISSED, engine.evaluateProphecyWithLivePrice(bullProp, 3080.0).status)
        assertEquals(ProphecyStatus.PENDING, engine.evaluateProphecyWithLivePrice(bullProp, 3105.0).status)
    }

    @Test
    fun `scanNewsForDanger catches Fed War Crash keywords and issues Beast voice warning`() {
        val manualAlert = engine.scanNewsForDanger(emptyList(), "Breaking: Fed calls emergency rate meeting amid War fears")
        assertTrue(manualAlert.hasDanger)
        assertEquals("بيست يحذرك: هناك خبر خطير الآن، لا تتداول!", manualAlert.voiceWarningArabic)

        val calEvent = EconomicNewsEvent(
            title = "US CPI Inflation & Fed Speech",
            currency = "USD",
            impact = NewsImpact.HIGH,
            timeLabel = "15:30",
            timestampMillis = System.currentTimeMillis() + 3600_000L,
            forecast = "3.1%",
            previous = "3.0%"
        )
        val calAlert = engine.scanNewsForDanger(listOf(calEvent), "")
        assertTrue(calAlert.hasDanger)

        val calmAlert = engine.scanNewsForDanger(emptyList(), "Quiet European bank holiday")
        assertFalse(calmAlert.hasDanger)
    }

    @Test
    fun `calculateDreamProjection digitalTwin oracle and darkPoolZones produce consistent outputs`() {
        val dream = engine.calculateDreamProjection(
            startingBalanceUsd = 1000.0,
            winRatePercent = 68.0,
            riskPercent = 1.5,
            riskReward = 2.2
        )
        assertEquals(13, dream.curvePoints.size)
        assertTrue(dream.oneYearBalanceUsd > 1000.0)
        assertTrue(dream.monthlyGrowthPercent > 0.0)

        val twinEmotional = engine.buildDigitalTwinProfile(winCount = 2, lossCount = 4, consecutiveLosses = 2, riskPercent = 2.0)
        assertEquals(TwinEmotionalState.EMOTIONAL, twinEmotional.emotionalState)

        val twinDisciplined = engine.buildDigitalTwinProfile(winCount = 8, lossCount = 2, consecutiveLosses = 0, riskPercent = 1.0)
        assertEquals(TwinEmotionalState.DISCIPLINED, twinDisciplined.emotionalState)

        val oracle = engine.buildOracleScenario(makeSignal(direction = SignalDirection.BULLISH, confidence = 82))
        assertEquals(100, oracle.upProbabilityPercent + oracle.downProbabilityPercent + oracle.choppyProbabilityPercent)
        assertTrue(oracle.choppyProbabilityPercent > 0)
        assertTrue(oracle.upProbabilityPercent > oracle.downProbabilityPercent)

        val zones = engine.detectDarkPoolLiquidityZones(makeCandles(35, step = 1.2, spikeIndex = 28), 3050.0)
        assertTrue(zones.isNotEmpty())
    }

    @Test
    fun `buildRoyalDecree and buildBeastThroneWisdom return personalized throne outputs`() {
        val goldenBuySignal = makeSignal(direction = SignalDirection.BULLISH, confidence = 90)
        val decree = engine.buildRoyalDecree(goldenBuySignal)
        assertTrue(decree.isActive)
        assertEquals("مرسوم ملكي: الحيتان تشتري الآن، استعد للهجوم", decree.headlineArabic)

        val lockWisdom = engine.buildBeastThroneWisdom(
            winCount = 2,
            lossCount = 3,
            consecutiveLosses = 3,
            isTimeLocked = true,
            riskPercent = 1.0,
            monitoredTrades = emptyList(),
            prophecies = emptyList(),
            latestSignal = goldenBuySignal
        )
        assertTrue(lockWisdom.adviceArabic.contains("3 خسائر متتالية"))

        val winWisdom = engine.buildBeastThroneWisdom(
            winCount = 5,
            lossCount = 1,
            consecutiveLosses = 0,
            isTimeLocked = false,
            riskPercent = 1.0,
            monitoredTrades = emptyList(),
            prophecies = emptyList(),
            latestSignal = goldenBuySignal
        )
        assertTrue(winWisdom.adviceArabic.contains("5 صفقات رابحة"))

        val blockedSignal = goldenBuySignal.copy(
            safetyPassedCount = 2,
            gatekeeperStatus = GatekeeperStatus.BLOCKED,
            isWeekendClosed = false
        )
        val blockedDecree = engine.buildRoyalDecree(blockedSignal)
        assertFalse(blockedDecree.isActive)
        assertTrue(blockedDecree.headlineArabic.contains("الفلاتر غير مكتملة"))
    }

    @Test
    fun `multiDimPrediction kineticMemory and smartMoneyPulse compute real quantitative outputs`() {
        val candles = makeCandles(count = 45, step = 1.8, spikeIndex = 43)
        val signal = makeSignal(direction = SignalDirection.BULLISH, price = 3090.0, rsi = 66.0, ema20 = 3070.0)

        val multi = engine.buildMultiDimensionalPrediction(signal, candles)
        assertTrue(multi.expectedCandles in 2..28)
        assertTrue(multi.expectedMinutes >= 60)
        assertTrue(multi.pullbackProbabilityPercent in 12..89)
        assertTrue(multi.etaDisplayArabic.contains("شموع"))

        val snapshot = engine.captureHistoricalKineticSnapshot(candles, gold, "1h")
        assertTrue(snapshot != null && snapshot.pipMove >= 1)

        val match = engine.findKineticMemoryMatch(candles, gold, listOfNotNull(snapshot))
        assertTrue(match.similarityPercent in 54..98)
        assertTrue(match.pipMove >= 1)
        assertTrue(match.summaryMessageArabic.contains("هذا النمط مشابه لتاريخ"))
        assertTrue(match.summaryMessageArabic.contains("نقطة (pip)"))

        val bullPulse = engine.calculateSmartMoneyPulse(signal, candles)
        assertTrue(bullPulse.pulseScore in 55..97)
        assertEquals(100, bullPulse.buyingPressurePercent + bullPulse.sellingPressurePercent)

        val bearCandles = makeCandles(count = 30, step = -2.2, spikeIndex = 28)
        val bearSignal = makeSignal(direction = SignalDirection.BEARISH, price = 2920.0, rsi = 35.0, ema20 = 2945.0, macdHist = -2.0)
        val bearPulse = engine.calculateSmartMoneyPulse(bearSignal, bearCandles)
        assertTrue(bearPulse.pulseScore in 4..48)
    }
}
