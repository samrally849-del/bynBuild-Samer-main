package com.example

import com.example.data.audio.BeastVoiceCommand
import com.example.data.audio.parseBeastVoiceCommand
import com.example.domain.BeastSovereignEngine
import com.example.domain.DIGITAL_TWIN_STRESS_STOP_ARABIC
import com.example.domain.EvolutionState
import com.example.domain.INFORMANT_DANGER_VOICE_ARABIC
import com.example.domain.INTUITION_WARNING_ARABIC
import com.example.domain.NIGHT_VISION_WATCHMAN_ARABIC
import com.example.domain.PROFIT_LOCK_80_AUTO_ARABIC
import com.example.domain.PROFIT_LOCK_ASK_HALF_ARABIC
import com.example.domain.ProfitLockStage
import com.example.domain.SUBCONSCIOUS_RETENTION_MILLIS
import com.example.domain.SciFiAnalyticsEngine
import com.example.domain.SubconsciousMemoryEntry
import com.example.domain.SubconsciousMemoryType
import com.example.domain.TradingLesson
import com.example.model.Candle
import com.example.model.InstrumentCatalog
import com.example.model.SignalDirection
import com.example.model.SimulatedTrade
import com.example.model.SimulatedTradeStatus
import com.example.model.TwinEmotionalState
import com.example.ui.viewmodel.evaluateSimulatedTradeTick
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BeastSovereignEngineTest {

    private val analyticsEngine = SciFiAnalyticsEngine()
    private val gold = InstrumentCatalog.findBySymbol("XAU/USD")

    @Test
    fun `night vision enters watchman mode during Sydney Tokyo window and honors manual override`() {
        val watchmanMidnight = BeastSovereignEngine.evaluateNightVision(utcHour = 2)
        assertTrue(watchmanMidnight.isWatchmanMode)
        assertTrue(watchmanMidnight.signalsSuppressed)
        assertEquals(NIGHT_VISION_WATCHMAN_ARABIC, watchmanMidnight.messageArabic)

        val watchmanLateNight = BeastSovereignEngine.evaluateNightVision(utcHour = 23)
        assertTrue(watchmanLateNight.isWatchmanMode)
        assertTrue(watchmanLateNight.signalsSuppressed)

        val overridden = BeastSovereignEngine.evaluateNightVision(
            utcHour = 2,
            isWatchmanOverrideEnabled = false
        )
        assertFalse(overridden.isWatchmanMode)
        assertFalse(overridden.signalsSuppressed)

        val londonSession = BeastSovereignEngine.evaluateNightVision(utcHour = 10)
        assertFalse(londonSession.isWatchmanMode)
        assertFalse(londonSession.signalsSuppressed)
    }

    @Test
    fun `self awareness addresses The King and creates mistake apology with lesson`() {
        val lesson = TradingLesson(
            id = 101L,
            symbol = "XAU/USD",
            contractType = "CALL",
            pnlUsd = -12.5,
            category = "NEWS_TIMING",
            lessonArabic = "تجنب الدخول قبل الأخبار القوية",
            lessonEnglish = "Avoid entering before high-impact news",
            timestampLabel = "12:00"
        )
        val apology = BeastSovereignEngine.createMistakeApology(
            symbol = "XAU/USD",
            lesson = lesson,
            nowMillis = 1_765_800_000_000L
        )
        assertTrue(apology.apologyArabic.contains("بيست"))
        assertTrue(apology.apologyArabic.contains("يا ملك"))
        assertTrue(apology.apologyArabic.contains("XAU/USD"))
        assertTrue(apology.apologyArabic.contains(lesson.lessonArabic))

        val profile = BeastSovereignEngine.buildSelfAwarenessProfile(
            apologies = listOf(apology),
            lessons = listOf(lesson)
        )
        assertEquals("Beast", profile.agentName)
        assertEquals("بيست", profile.agentArabicName)
        assertEquals("الملك", profile.userTitleArabic)
        assertEquals("The King", profile.userTitleEnglish)
        assertEquals(1, profile.mistakesCount)
        assertEquals(apology, profile.latestApology)
    }

    @Test
    fun `subconscious memory retains 30 day entries prunes older ones and answers recall queries`() {
        val now = 1_765_800_000_000L
        val validRecent = SubconsciousMemoryEntry(
            id = 1L,
            type = SubconsciousMemoryType.PREDICTION,
            symbol = "XAU/USD",
            title = "نبوءة الذهب عند 3800",
            content = "توقع انعكاس صاعد فوق 3800",
            timestampMillis = now - (10L * 24L * 60L * 60L * 1000L),
            timestampDisplay = "10d ago"
        )
        val expiredOld = SubconsciousMemoryEntry(
            id = 2L,
            type = SubconsciousMemoryType.SIGNAL,
            symbol = "EUR/USD",
            title = "إشارة قديمة",
            content = "يجب حذفها بعد 30 يوماً",
            timestampMillis = now - SUBCONSCIOUS_RETENTION_MILLIS - 60_000L,
            timestampDisplay = "31d ago"
        )

        val stored = BeastSovereignEngine.appendSubconsciousMemory(
            existing = listOf(expiredOld),
            newEntry = validRecent,
            nowMillis = now
        )
        assertEquals(1, stored.size)
        assertEquals(1L, stored.first().id)

        val reply = BeastSovereignEngine.formatSubconsciousRecallReply(
            query = "تتذكر تنبؤ الذهب 3800؟",
            entries = stored,
            nowMillis = now
        )
        assertTrue(reply.contains("3800"))
        assertTrue(reply.contains("30 يوماً"))
    }

    @Test
    fun `intuition detects abnormal exhaustion wick and warns user to wait`() {
        val candles = MutableList(19) { idx ->
            val base = 3000.0 + idx * 1.0
            Candle(
                datetime = "2026-12-16 10:%02d:00".format(idx),
                open = base,
                high = base + 1.4,
                low = base - 0.6,
                close = base + 0.9,
                volume = 1000.0
            )
        }
        // Sudden extreme exhaustion bar with huge upper wick and bearish reversal body after bullish bar
        candles += Candle(
            datetime = "2026-12-16 10:20:00",
            open = 3019.0,
            high = 3032.0,
            low = 3017.5,
            close = 3018.2,
            volume = 4800.0
        )

        val intuition = BeastSovereignEngine.evaluateMarketIntuition(
            candles = candles,
            spreadValue = 1.8,
            typicalSpread = 0.5
        )
        assertTrue(intuition.hasWarning)
        assertTrue(intuition.anomalyScore >= 55)
        assertEquals(INTUITION_WARNING_ARABIC, intuition.messageArabic)
    }

    @Test
    fun `evolution adapts confidence ADX and risk multiplier after losses and wins`() {
        val initial = EvolutionState()
        val afterLoss = BeastSovereignEngine.evolveStrategyAfterTrade(
            current = initial,
            isWin = false,
            timeframeLabel = "5m",
            adxAtEntry = 16.5,
            confidenceAtEntry = 73
        )
        assertEquals(1, afterLoss.totalEvaluatedTrades)
        assertEquals(1, afterLoss.losses)
        assertTrue(afterLoss.minConfidenceThreshold > initial.minConfidenceThreshold)
        assertTrue(afterLoss.minAdxThreshold > initial.minAdxThreshold)
        assertTrue(afterLoss.riskMultiplier < initial.riskMultiplier)

        val afterWin = BeastSovereignEngine.evolveStrategyAfterTrade(
            current = afterLoss,
            isWin = true,
            timeframeLabel = "15m",
            adxAtEntry = 25.0,
            confidenceAtEntry = 85
        )
        assertEquals(2, afterWin.totalEvaluatedTrades)
        assertEquals(1, afterWin.wins)
        assertEquals(50, afterWin.winRatePercent)
        assertTrue(afterWin.riskMultiplier > afterLoss.riskMultiplier)
    }

    @Test
    fun `profit lock prompts at 50 percent and auto closes at 80 percent target progress`() {
        val eval50 = BeastSovereignEngine.evaluateProfitLock(
            progressRatio = 0.54,
            alreadyPrompted50 = false,
            alreadyHalfClosed = false,
            alreadyAutoClosed80 = false
        )
        assertEquals(ProfitLockStage.ASK_CLOSE_HALF_50, eval50.stage)
        assertTrue(eval50.shouldPromptHalfClose)
        assertFalse(eval50.shouldAutoClose80)
        assertEquals(PROFIT_LOCK_ASK_HALF_ARABIC, eval50.promptArabic)

        val eval80 = BeastSovereignEngine.evaluateProfitLock(
            progressRatio = 0.82,
            alreadyPrompted50 = true,
            alreadyHalfClosed = false,
            alreadyAutoClosed80 = false
        )
        assertEquals(ProfitLockStage.AUTO_CLOSED_80, eval80.stage)
        assertTrue(eval80.shouldAutoClose80)
        assertEquals(PROFIT_LOCK_80_AUTO_ARABIC, eval80.autoCloseMessageArabic)

        val openTrade = SimulatedTrade(
            id = 77L,
            symbol = "XAU/USD",
            decimals = 2,
            direction = SignalDirection.BULLISH,
            entryPrice = 3800.0,
            currentPrice = 3800.0,
            stopLoss = 3780.0,
            takeProfit = 3820.0,
            lotSize = 0.10,
            pnlUsd = 0.0,
            status = SimulatedTradeStatus.OPEN
        )
        val atHalf = evaluateSimulatedTradeTick(openTrade, 3811.0, gold, enableProfitLock80AutoClose = true)
        assertEquals(SimulatedTradeStatus.OPEN, atHalf.status)
        assertTrue(atHalf.progressToTargetPercent in 50..60)
        assertEquals(3800.0, atHalf.stopLoss, 0.001) // Break-Even protection active

        val at80 = evaluateSimulatedTradeTick(atHalf, 3816.5, gold, enableProfitLock80AutoClose = true)
        assertEquals(SimulatedTradeStatus.HIT_TARGET, at80.status)
        assertTrue(at80.closedAt80Auto)
    }

    @Test
    fun `informant news alert digital twin stress stop and sovereign voice intents work cleanly`() {
        val danger = analyticsEngine.scanNewsForDanger(
            events = emptyList(),
            customHeadlineInput = "Emergency Fed announcement amid global Crash fears"
        )
        assertTrue(danger.hasDanger)
        assertEquals(INFORMANT_DANGER_VOICE_ARABIC, danger.informantVoiceWarningArabic)

        val stressedTwin = analyticsEngine.buildDigitalTwinProfile(
            winCount = 5,
            lossCount = 2,
            consecutiveLosses = 0,
            riskPercent = 1.0,
            vocalStressScore = 78,
            isVocalStressDetected = true
        )
        assertEquals(TwinEmotionalState.EMOTIONAL, stressedTwin.emotionalState)
        assertTrue(stressedTwin.isStressInterventionActive)
        assertEquals(DIGITAL_TWIN_STRESS_STOP_ARABIC, stressedTwin.stressStopMessageArabic)

        assertEquals(
            BeastVoiceCommand.ConfirmHalfProfitLock,
            parseBeastVoiceCommand("اغلق النصف")
        )
        assertEquals(
            BeastVoiceCommand.ConfirmHalfProfitLock,
            parseBeastVoiceCommand("close half")
        )
        val recallCmd = parseBeastVoiceCommand("تتذكر إشارات الأسبوع الماضي؟")
        assertTrue(recallCmd is BeastVoiceCommand.RecallSubconsciousMemory)
    }
}
