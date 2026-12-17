package com.example

import com.example.data.audio.BeastVoiceCommand
import com.example.data.audio.BeastVoiceTone
import com.example.data.audio.buildBeastVoiceSignalSummary
import com.example.data.audio.parseBeastVoiceCommand
import com.example.domain.BrutalHonestyEngine
import com.example.domain.HONEST_CHOPPY_REFUSAL_ARABIC
import com.example.domain.HONEST_WRONG_DECISION_ARABIC
import com.example.domain.RobotEmotionState
import com.example.model.GatekeeperStatus
import com.example.model.IndicatorSnapshot
import com.example.model.InstrumentCatalog
import com.example.model.MarketSentimentLevel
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

class BrutalHonestyEngineTest {

    private fun sampleSignal(
        direction: SignalDirection = SignalDirection.BULLISH,
        adx14: Double = 28.0,
        passedFilters: Int = 5,
        confidence: Int = 84,
        gatekeeperStatus: GatekeeperStatus = GatekeeperStatus.CLEAN_PASS
    ): SignalResult {
        val currentPrice = 3050.0
        val ema20 = if (direction == SignalDirection.BEARISH) 3040.0 else 3060.0
        val ema50 = 3050.0
        val ema50M15 = if (direction == SignalDirection.BEARISH) 3062.0 else 3038.0
        val filters = (1..5).map { idx ->
            SafetyFilterResult(
                id = idx,
                nameArabic = "فلتر $idx",
                passed = idx <= passedFilters,
                detailArabic = "فحص"
            )
        }
        return SignalResult(
            instrument = InstrumentCatalog.findBySymbol("XAU/USD"),
            timeframe = Timeframe.M15,
            sourceBadge = "بيانات مباشرة",
            timestampDisplay = "14:00",
            currentPrice = currentPrice,
            bidPrice = currentPrice - 0.15,
            askPrice = currentPrice + 0.15,
            spreadValue = 0.30,
            priceChangePercent = 0.35,
            direction = direction,
            confidencePercent = confidence,
            quality = SignalQuality.HIGH_PROBABILITY,
            summaryArabic = "تحليل",
            strongForecastArabic = "توقع",
            invalidationArabic = "إلغاء",
            pendingOrderTypeArabic = "أمر",
            entryPrice = currentPrice,
            stopLoss = if (direction == SignalDirection.BEARISH) 3065.0 else 3035.0,
            takeProfit = if (direction == SignalDirection.BEARISH) 3015.0 else 3085.0,
            breakevenTriggerPrice = 3062.0,
            riskRewardRatio = 2.3,
            isMt5Synced = false,
            safetyFilters = filters,
            safetyPassedCount = passedFilters,
            gatekeeperStatus = gatekeeperStatus,
            isWeekendClosed = false,
            indicators = IndicatorSnapshot(
                rsi14 = 58.0,
                ema20 = ema20,
                ema50 = ema50,
                ema200 = 3010.0,
                macdLine = 2.4,
                macdSignal = 1.6,
                macdHistogram = 0.8,
                atr14 = 7.5,
                adx14 = adx14,
                plusDi = 26.0,
                minusDi = 14.0,
                adxLabelArabic = "ترند",
                fearGreedScore = 55,
                fearGreedLabelArabic = "متوازن",
                channelPositionPercent = 64.0,
                pivots = PivotLevels(3048.0, 3062.0, 3034.0, 3076.0, 3020.0),
                ema20Series = listOf(ema20, ema20),
                ema50Series = listOf(ema50, ema50),
                ema50M15 = ema50M15,
                isM15Ema50Aligned = true
            )
        )
    }

    @Test
    fun choppyMarketTriggersBrutalHonestRefusalAngryRedAndFirmVoice() {
        val choppy = sampleSignal(direction = SignalDirection.NEUTRAL, adx14 = 11.2, confidence = 45)
        val assessment = BrutalHonestyEngine.evaluateTradeDecision(
            signal = choppy,
            requestedDirection = SignalDirection.BULLISH,
            sentiment = MarketSentimentLevel.CHOPPY
        )

        assertFalse(assessment.isApproved)
        assertTrue(assessment.isChoppyMarket)
        assertEquals(RobotEmotionState.ANGRY_RED, assessment.emotion)
        assertEquals(BeastVoiceTone.FIRM_SERIOUS, assessment.voiceTone)
        assertTrue(assessment.spokenVerdictArabic.contains(HONEST_CHOPPY_REFUSAL_ARABIC))

        val voiceSummary = buildBeastVoiceSignalSummary(choppy)
        assertTrue(voiceSummary.contains(HONEST_CHOPPY_REFUSAL_ARABIC))
    }

    @Test
    fun againstTrendDecisionIsOpposedFirmlyWithAngryRedFace() {
        val bearishSignal = sampleSignal(direction = SignalDirection.BEARISH, adx14 = 30.0)
        val wrongBuyAttempt = BrutalHonestyEngine.evaluateTradeDecision(
            signal = bearishSignal,
            requestedDirection = SignalDirection.BULLISH,
            sentiment = MarketSentimentLevel.CALM
        )

        assertFalse(wrongBuyAttempt.isApproved)
        assertTrue(wrongBuyAttempt.isAgainstTrend)
        assertEquals(RobotEmotionState.ANGRY_RED, wrongBuyAttempt.emotion)
        assertEquals(BeastVoiceTone.FIRM_SERIOUS, wrongBuyAttempt.voiceTone)
        assertTrue(wrongBuyAttempt.spokenVerdictArabic.contains(HONEST_WRONG_DECISION_ARABIC))
    }

    @Test
    fun alignedGoodSetupTurnsRobotGreenHappyWithCheerfulVoiceTone() {
        val bullishSignal = sampleSignal(
            direction = SignalDirection.BULLISH,
            adx14 = 29.0,
            passedFilters = 5,
            confidence = 88
        )
        val goodBuy = BrutalHonestyEngine.evaluateTradeDecision(
            signal = bullishSignal,
            requestedDirection = SignalDirection.BULLISH,
            sentiment = MarketSentimentLevel.CALM
        )

        assertTrue(goodBuy.isApproved)
        assertEquals(RobotEmotionState.HAPPY_GREEN, goodBuy.emotion)
        assertEquals(BeastVoiceTone.CHEERFUL, goodBuy.voiceTone)

        val liveEmotion = BrutalHonestyEngine.resolveRobotEmotion(
            signal = bullishSignal,
            sentiment = MarketSentimentLevel.CALM,
            hasUserMistakeOrOpposition = false,
            hasDangerNews = false,
            isWaitingOrIdle = false
        )
        assertEquals(RobotEmotionState.HAPPY_GREEN, liveEmotion)
        assertTrue(BeastVoiceTone.CHEERFUL.speechPitch > BeastVoiceTone.FIRM_SERIOUS.speechPitch)
    }

    @Test
    fun waitingAndIdleStatesKeepRobotBlueAndCalm() {
        val waitingEmotion = BrutalHonestyEngine.resolveRobotEmotion(
            signal = null,
            sentiment = MarketSentimentLevel.CALM,
            hasUserMistakeOrOpposition = false,
            hasDangerNews = false,
            isWaitingOrIdle = true
        )
        assertEquals(RobotEmotionState.CALM_BLUE, waitingEmotion)
        assertEquals(
            BeastVoiceTone.CALM,
            BrutalHonestyEngine.resolveVoiceToneForText("جاري مراقبة السوق بهدوء.")
        )
        assertEquals(
            BeastVoiceTone.FIRM_SERIOUS,
            BrutalHonestyEngine.resolveVoiceToneForText(HONEST_WRONG_DECISION_ARABIC)
        )
        assertEquals(
            BeastVoiceTone.CHEERFUL,
            BrutalHonestyEngine.resolveVoiceToneForText("أهلاً بك يا ملك! الصفقة نظيفة.")
        )
    }

    @Test
    fun parsesDirectionalBuyAndSellVoiceCommandsWithoutBreakingAnalysis() {
        assertEquals(
            BeastVoiceCommand.OpenDirectionalTrade(SignalDirection.BULLISH, "XAU/USD"),
            parseBeastVoiceCommand("افتح صفقة شراء على الذهب")
        )
        assertEquals(
            BeastVoiceCommand.OpenDirectionalTrade(SignalDirection.BEARISH, null),
            parseBeastVoiceCommand("sell now")
        )
        assertEquals(
            BeastVoiceCommand.AnalyzePair("XAU/USD", null),
            parseBeastVoiceCommand("حلل الذهب")
        )
    }
}
