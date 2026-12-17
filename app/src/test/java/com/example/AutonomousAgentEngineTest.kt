package com.example

import com.example.data.local.BotTradeEntity
import com.example.domain.AutonomousAgentEngine
import com.example.domain.NegotiationAction
import com.example.domain.SENTIMENT_MIRROR_CALM_ARABIC
import com.example.domain.SENTIMENT_MIRROR_CALM_ENGLISH
import com.example.domain.TELEGRAM_DAILY_LOSS_5_PERCENT_ALERT
import com.example.domain.TWENTY_FOUR_HOURS_MILLIS
import com.example.domain.TriAgentRole
import com.example.model.Candle
import com.example.model.DarkPoolLiquidityZone
import com.example.model.GatekeeperStatus
import com.example.model.IndicatorSnapshot
import com.example.model.InstrumentCatalog
import com.example.model.NewsHunterAlert
import com.example.model.PivotLevels
import com.example.model.SafetyFilterResult
import com.example.model.SignalDirection
import com.example.model.SignalQuality
import com.example.model.SignalResult
import com.example.model.Timeframe
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.max
import kotlin.math.min

class AutonomousAgentEngineTest {

    private fun makeTrade(
        id: Long,
        status: String,
        pnlUsd: Double,
        closedAtMillis: Long
    ) = BotTradeEntity(
        id = id,
        agentType = "SCALPER",
        accountMode = "DEMO",
        symbol = "XAU/USD",
        derivSymbol = "frxXAUUSD",
        timeframe = "5m",
        contractType = "CALL",
        stakeUsd = 1.0,
        payoutUsd = 1.95,
        entryPrice = 3780.0,
        exitPrice = 3785.0,
        pnlUsd = pnlUsd,
        status = status,
        contractId = "c-$id",
        filterSummary = "",
        openedAtMillis = closedAtMillis - 60_000L,
        closedAtMillis = closedAtMillis
    )

    private fun makeTrendCandles(count: Int = 40, start: Double = 3750.0, step: Double = 1.2): List<Candle> {
        val list = mutableListOf<Candle>()
        var p = start
        for (i in 0 until count) {
            val open = p
            val close = open + step
            list += Candle(
                datetime = "2026-12-14 10:%02d:00".format(i % 60),
                open = open,
                high = max(open, close) + 0.5,
                low = min(open, close) - 0.5,
                close = close,
                volume = 1200.0 + i * 10
            )
            p = close
        }
        return list
    }

    @Test
    fun `daily loss guard halts trading for 24h at 5 percent loss with exact Telegram alert`() {
        val now = 1_765_700_000_000L // fixed UTC timestamp
        val tradesUnderLimit = listOf(
            makeTrade(1, "LOSS", -4.0, now - 1000L)
        )
        val okGuard = AutonomousAgentEngine.evaluateDailyLossGuard(
            trades = tradesUnderLimit,
            accountBalanceUsd = 100.0,
            nowMillis = now
        )
        assertFalse(okGuard.isHalted)

        val tradesAtFivePercent = listOf(
            makeTrade(1, "LOSS", -3.0, now - 2000L),
            makeTrade(2, "LOSS", -2.5, now - 1000L)
        )
        val haltedGuard = AutonomousAgentEngine.evaluateDailyLossGuard(
            trades = tradesAtFivePercent,
            accountBalanceUsd = 100.0,
            nowMillis = now
        )
        assertTrue(haltedGuard.isHalted)
        assertEquals(TELEGRAM_DAILY_LOSS_5_PERCENT_ALERT, haltedGuard.telegramAlertText)
        assertEquals("لقد أوقفت التداول لحمايتك، خسرت 5% اليوم.", haltedGuard.telegramAlertText)
        assertEquals(now + TWENTY_FOUR_HOURS_MILLIS, haltedGuard.haltedUntilMillis)
    }

    @Test
    fun `win streak scaling multiplies stake by 1_5x after 3 wins and resets on loss`() {
        val now = 1_765_700_000_000L
        val threeWins = listOf(
            makeTrade(1, "WIN", 0.95, now - 3000L),
            makeTrade(2, "WIN", 0.95, now - 2000L),
            makeTrade(3, "WIN", 0.95, now - 1000L)
        )
        val boosted = AutonomousAgentEngine.evaluateWinStreakScaling(
            trades = threeWins,
            baseScalperStakeUsd = 2.0,
            baseSwingStakeUsd = 4.0
        )
        assertEquals(3, boosted.consecutiveWins)
        assertTrue(boosted.isBoostActive)
        assertEquals(1.5, boosted.multiplier, 0.001)
        assertEquals(3.0, boosted.effectiveScalperStakeUsd, 0.001)
        assertEquals(6.0, boosted.effectiveSwingStakeUsd, 0.001)

        val withRecentLoss = threeWins + makeTrade(4, "LOSS", -2.0, now)
        val reset = AutonomousAgentEngine.evaluateWinStreakScaling(
            trades = withRecentLoss,
            baseScalperStakeUsd = 2.0,
            baseSwingStakeUsd = 4.0
        )
        assertEquals(0, reset.consecutiveWins)
        assertFalse(reset.isBoostActive)
        assertEquals(1.0, reset.multiplier, 0.001)
        assertEquals(2.0, reset.effectiveScalperStakeUsd, 0.001)
    }

    @Test
    fun `open trade management triggers break-even at 50 percent progress and early reversal close`() {
        val bullCandles = makeTrendCandles(count = 40, start = 3750.0, step = 1.0)
        val beEval = AutonomousAgentEngine.evaluateOpenTradeManagement(
            contractType = "CALL",
            entryPrice = 3790.0,
            currentSpot = 3796.0,
            latestCandles = bullCandles,
            alreadyMovedToBreakEven = false,
            targetDistanceOverride = 10.0
        )
        assertTrue(beEval.shouldMoveToBreakEven)
        assertEquals(3790.0, beEval.breakEvenStopPrice!!, 0.001)
        assertFalse(beEval.shouldCloseEarly)

        val bearFlipCandles = makeTrendCandles(count = 40, start = 3820.0, step = -1.8)
        val reversalEval = AutonomousAgentEngine.evaluateOpenTradeManagement(
            contractType = "CALL",
            entryPrice = 3790.0,
            currentSpot = 3782.0,
            latestCandles = bearFlipCandles,
            alreadyMovedToBreakEven = true,
            targetDistanceOverride = 10.0
        )
        assertTrue(reversalEval.shouldCloseEarly)
        assertTrue(reversalEval.reversalReasonArabic.isNotBlank())
    }

    @Test
    fun `learning from mistakes classifies news timing loss into actionable lesson`() {
        val candles = makeTrendCandles(count = 30, start = 3780.0, step = 1.0)
        val newsLesson = AutonomousAgentEngine.analyzeLossLesson(
            symbol = "XAU/USD",
            contractType = "CALL",
            pnlUsd = -2.0,
            entryPrice = 3800.0,
            candles = candles,
            newsAlert = NewsHunterAlert(
                hasDanger = true,
                matchedKeyword = "NFP",
                headline = "NFP release",
                source = "Calendar",
                severityArabic = "خطر",
                voiceWarningArabic = ""
            )
        )
        assertEquals("NEWS_TIMING", newsLesson.category)
        assertTrue(newsLesson.lessonArabic.contains("قبل الأخبار"))
        assertTrue(newsLesson.lessonEnglish.contains("before news"))
    }

    @Test
    fun `why price level query explains 3800 using live pivots and Dark Pool zone`() {
        assertEquals(3800.0, AutonomousAgentEngine.parsePriceWhyQuery("Why 3800?")!!, 0.001)
        assertEquals(3800.0, AutonomousAgentEngine.parsePriceWhyQuery("لماذا 3800؟")!!, 0.001)

        val signal = SignalResult(
            instrument = InstrumentCatalog.findBySymbol("XAU/USD"),
            timeframe = Timeframe.H1,
            sourceBadge = "Deriv",
            timestampDisplay = "12:00",
            currentPrice = 3785.0,
            bidPrice = 3784.8,
            askPrice = 3785.2,
            spreadValue = 0.4,
            priceChangePercent = 0.3,
            direction = SignalDirection.BULLISH,
            confidencePercent = 85,
            quality = SignalQuality.HIGH_PROBABILITY,
            summaryArabic = "صاعد",
            strongForecastArabic = "صعود",
            invalidationArabic = "إلغاء",
            pendingOrderTypeArabic = "أمر شراء",
            entryPrice = 3785.0,
            stopLoss = 3772.0,
            takeProfit = 3800.0,
            breakevenTriggerPrice = 3793.0,
            riskRewardRatio = 2.0,
            isMt5Synced = false,
            safetyFilters = (1..5).map { SafetyFilterResult(it, "فلتر $it", true, "نعم") },
            safetyPassedCount = 5,
            gatekeeperStatus = GatekeeperStatus.CLEAN_PASS,
            isWeekendClosed = false,
            indicators = IndicatorSnapshot(
                rsi14 = 60.0,
                ema20 = 3780.0,
                ema50 = 3770.0,
                ema200 = 3740.0,
                macdLine = 2.1,
                macdSignal = 1.4,
                macdHistogram = 0.7,
                atr14 = 6.0,
                adx14 = 24.0,
                plusDi = 25.0,
                minusDi = 14.0,
                adxLabelArabic = "ترند",
                fearGreedScore = 60,
                fearGreedLabelArabic = "طمع",
                channelPositionPercent = 65.0,
                pivots = PivotLevels(3780.0, 3799.5, 3765.0, 3812.0, 3750.0),
                ema20Series = listOf(3778.0, 3780.0),
                ema50Series = listOf(3768.0, 3770.0),
                ema50M15 = 3776.0,
                isM15Ema50Aligned = true
            )
        )
        val darkPools = listOf(
            DarkPoolLiquidityZone(
                priceLow = 3798.0,
                priceHigh = 3803.0,
                centerPrice = 3800.5,
                strength = 0.92f,
                isBullishSupport = false,
                label = "حوت مقاومة 3800"
            )
        )
        val reply = AutonomousAgentEngine.explainPriceLevel(3800.0, signal, darkPools)
        assertTrue(reply.contains("3800.00"))
        assertTrue(reply.contains("Dark Pool"))
        assertTrue(reply.contains("TP") || reply.contains("R1"))
    }

    @Test
    fun `sentiment mirror detects vocal RMS stress and remains calm on steady voice`() {
        val calmSamples = listOf(3.2f, 3.5f, 3.4f, 3.8f, 3.6f, 3.3f)
        val calm = AutonomousAgentEngine.analyzeVocalStressSamples(calmSamples, "حلل الذهب")
        assertFalse(calm.isStressed)

        val stressedSamples = listOf(4.1f, 9.6f, 5.2f, 10.1f, 4.9f, 9.8f, 5.5f)
        val stressedAr = AutonomousAgentEngine.analyzeVocalStressSamples(stressedSamples, "افتح صفقة بسرعة")
        assertTrue(stressedAr.isStressed)
        assertEquals(SENTIMENT_MIRROR_CALM_ARABIC, stressedAr.messageForTranscript("افتح صفقة بسرعة"))

        val stressedEn = AutonomousAgentEngine.analyzeVocalStressSamples(stressedSamples, "open trade now!")
        assertTrue(stressedEn.isStressed)
        assertEquals(SENTIMENT_MIRROR_CALM_ENGLISH, stressedEn.messageForTranscript("open trade now!"))
    }

    @Test
    fun `negotiating agent prompts at 75 percent and waits for 85 percent when user selects Wait`() {
        val gate75 = AutonomousAgentEngine.evaluateNegotiationGate(
            symbol = "XAU/USD",
            derivSymbol = "frxXAUUSD",
            contractType = "CALL",
            confidencePercent = 75,
            waitingFor85Plus = false,
            stakeUsd = 5.0,
            currentPrice = 3795.0
        )
        assertEquals(NegotiationAction.ASK_USER_CONFIRMATION, gate75.action)
        assertEquals("نسبة الثقة هي 75%، هل تريد المتابعة؟", gate75.proposal?.promptArabic)
        assertEquals("Confidence is 75%, do you want to proceed?", gate75.proposal?.promptEnglish)

        // If user says Yes -> executes immediately
        val approved = AutonomousAgentEngine.evaluateNegotiationGate(
            symbol = "XAU/USD",
            derivSymbol = "frxXAUUSD",
            contractType = "CALL",
            confidencePercent = 75,
            waitingFor85Plus = false,
            userApprovedCurrentProposal = true
        )
        assertEquals(NegotiationAction.EXECUTE_NOW, approved.action)

        // If user chose Wait -> waits for 85%+
        val waitingAt78 = AutonomousAgentEngine.evaluateNegotiationGate(
            symbol = "XAU/USD",
            derivSymbol = "frxXAUUSD",
            contractType = "CALL",
            confidencePercent = 78,
            waitingFor85Plus = true
        )
        assertEquals(NegotiationAction.WAIT_FOR_85_PLUS, waitingAt78.action)
        assertEquals(85, waitingAt78.minimumThresholdPercent)

        val executesAt86 = AutonomousAgentEngine.evaluateNegotiationGate(
            symbol = "XAU/USD",
            derivSymbol = "frxXAUUSD",
            contractType = "CALL",
            confidencePercent = 86,
            waitingFor85Plus = true
        )
        assertEquals(NegotiationAction.EXECUTE_NOW, executesAt86.action)
    }

    @Test
    fun `predictive agent forecasts reversal probability near resistance and verifies tri-agent roles`() {
        assertEquals(3, TriAgentRole.entries.size)
        val candles = buildList {
            for (i in 0 until 32) {
                val base = 3750.0 + i * 1.5
                add(
                    Candle(
                        datetime = "2026-12-15 10:%02d:00".format(i % 60),
                        open = base,
                        high = min(3800.0, base + 2.2),
                        low = base - 1.2,
                        close = base + 1.1,
                        volume = 1500.0
                    )
                )
            }
            // Resistance rejection candle touching 3800.00
            add(
                Candle(
                    datetime = "2026-12-15 10:33:00",
                    open = 3797.5,
                    high = 3800.0,
                    low = 3795.0,
                    close = 3796.0,
                    volume = 2200.0
                )
            )
        }
        val forecast = AutonomousAgentEngine.predictNextMoveFromPatterns(
            symbol = "XAU/USD",
            candles = candles,
            decimals = 2
        )
        assertTrue(forecast.probabilityPercent in 55..88)
        assertTrue(forecast.isResistance)
        assertEquals("3800.00", forecast.keyLevelFormatted)
        assertTrue(forecast.headlineEnglish.contains("3800.00"))
        assertTrue(forecast.headlineArabic.contains("3800.00"))
    }
}
