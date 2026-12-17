package com.example

import com.example.background.BackgroundMarketMonitorEngine
import com.example.data.audio.BeastVoiceCommand
import com.example.data.audio.BeastVoiceTone
import com.example.data.audio.parseBeastVoiceCommand
import com.example.data.remote.BackendSignalAnalysis
import com.example.domain.BeastCompanionEngine
import com.example.domain.COMPANION_STRESS_COMFORT_ARABIC
import com.example.domain.CompanionTopic
import com.example.domain.InternalChatIntent
import com.example.domain.parseInternalChatQuery
import com.example.model.Candle
import com.example.model.GatekeeperStatus
import com.example.model.IndicatorSnapshot
import com.example.model.InstrumentCatalog
import com.example.model.PivotLevels
import com.example.model.SafetyFilterResult
import com.example.model.SignalDirection
import com.example.model.SignalQuality
import com.example.model.SignalResult
import com.example.model.Timeframe
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BeastCompanionAndBackgroundTest {

    @Test
    fun parsesCasualChatJokesAndEmotionalSupportAndReturnsToTradingCleanly() {
        // 1. Casual conversation
        val casualChat = parseInternalChatQuery("كيف حالك يا بيست؟")
        assertTrue(casualChat is InternalChatIntent.SocialCompanion)
        assertEquals(CompanionTopic.CASUAL_GREETING, (casualChat as InternalChatIntent.SocialCompanion).topic)

        val colorIntent = BeastCompanionEngine.detectCompanionIntent("What is your favorite color?")
        assertNotNull(colorIntent)
        val colorReply = BeastCompanionEngine.buildCompanionReply(colorIntent!!)
        assertEquals(BeastVoiceTone.CHEERFUL, colorReply.voiceTone)

        // 2. Humor & boredom
        val jokeIntent = parseInternalChatQuery("أنا زهقان، احكي لي نكتة")
        assertTrue(jokeIntent is InternalChatIntent.SocialCompanion)
        assertEquals(CompanionTopic.JOKE_HUMOR, (jokeIntent as InternalChatIntent.SocialCompanion).topic)
        val jokeReply = BeastCompanionEngine.buildCompanionReply(
            BeastCompanionEngine.detectCompanionIntent("Tell me a joke")!!
        )
        assertEquals(BeastVoiceTone.CHEERFUL, jokeReply.voiceTone)
        assertTrue(jokeReply.text.isNotBlank())

        // 3. Emotional support (stress & lost trade)
        val stressIntent = BeastCompanionEngine.detectCompanionIntent("أنا متوتر وخسرت صفقة")
        assertNotNull(stressIntent)
        assertEquals(CompanionTopic.EMOTIONAL_SUPPORT, stressIntent!!.topic)
        val supportReply = BeastCompanionEngine.buildCompanionReply(stressIntent)
        assertTrue(supportReply.text.contains(COMPANION_STRESS_COMFORT_ARABIC))
        assertEquals(BeastVoiceTone.CALM, supportReply.voiceTone)

        // 4. Preserves Help and switches back to trading mode on request
        assertEquals(InternalChatIntent.ShowHelp, parseInternalChatQuery("مرحبا مساعدة"))
        assertEquals(
            InternalChatIntent.AnalyzeSignal("XAU/USD", Timeframe.M15),
            parseInternalChatQuery("حلل الذهب 15 دقيقة")
        )
        assertEquals(
            InternalChatIntent.AnalyzeSignal("XAU/USD", Timeframe.M15),
            parseInternalChatQuery("Analyze Gold")
        )
    }

    @Test
    fun parsesCompanionVoiceCommandsWithoutBreakingExistingVoiceRoutes() {
        val voiceJoke = parseBeastVoiceCommand("أحكي لي نكتة")
        assertTrue(voiceJoke is BeastVoiceCommand.SocialCompanionVoice)
        assertEquals(CompanionTopic.JOKE_HUMOR, (voiceJoke as BeastVoiceCommand.SocialCompanionVoice).topic)

        val voiceComfort = parseBeastVoiceCommand("خسرت صفقة اليوم")
        assertTrue(voiceComfort is BeastVoiceCommand.SocialCompanionVoice)
        assertEquals(CompanionTopic.EMOTIONAL_SUPPORT, (voiceComfort as BeastVoiceCommand.SocialCompanionVoice).topic)

        val voiceCasual = parseBeastVoiceCommand("أخبارك يا بيست")
        assertTrue(voiceCasual is BeastVoiceCommand.SocialCompanionVoice)

        // Still opens News & simulates trades normally when asked explicitly
        assertEquals(BeastVoiceCommand.OpenNews, parseBeastVoiceCommand("افتح الأخبار"))
        assertEquals(BeastVoiceCommand.SimulateTrade, parseBeastVoiceCommand("محاكاة صفقة"))
        assertEquals(BeastVoiceCommand.AnalyzePair("XAU/USD", null), parseBeastVoiceCommand("حلل الذهب"))
    }

    @Test
    fun backgroundMonitorEmitsGoldSignalAndWhaleAlertsWithCooldownDeduplication() {
        val filters = (1..5).map { id ->
            SafetyFilterResult(id = id, nameArabic = "فلتر $id", passed = true, detailArabic = "ناجح")
        }
        val signal = SignalResult(
            instrument = InstrumentCatalog.findBySymbol("XAU/USD"),
            timeframe = Timeframe.M15,
            sourceBadge = "بيانات مباشرة",
            timestampDisplay = "15:00",
            currentPrice = 3080.0,
            bidPrice = 3079.8,
            askPrice = 3080.2,
            spreadValue = 0.4,
            priceChangePercent = 0.85,
            direction = SignalDirection.BULLISH,
            confidencePercent = 84,
            quality = SignalQuality.HIGH_PROBABILITY,
            summaryArabic = "شراء مؤكد",
            strongForecastArabic = "صعود قوي",
            invalidationArabic = "إلغاء أسفل الدعم",
            pendingOrderTypeArabic = "أمر شراء",
            entryPrice = 3080.0,
            stopLoss = 3065.0,
            takeProfit = 3116.0,
            breakevenTriggerPrice = 3098.0,
            riskRewardRatio = 2.4,
            safetyFilters = filters,
            safetyPassedCount = 5,
            gatekeeperStatus = GatekeeperStatus.CLEAN_PASS,
            isWeekendClosed = false,
            indicators = IndicatorSnapshot(
                rsi14 = 61.0,
                ema20 = 3072.0,
                ema50 = 3058.0,
                ema200 = 3030.0,
                macdLine = 4.5,
                macdSignal = 2.9,
                macdHistogram = 1.6,
                atr14 = 10.0,
                adx14 = 28.0,
                plusDi = 27.0,
                minusDi = 12.0,
                adxLabelArabic = "ترند واضح",
                fearGreedScore = 64,
                fearGreedLabelArabic = "طمع",
                channelPositionPercent = 74.0,
                pivots = PivotLevels(3075.0, 3095.0, 3055.0, 3115.0, 3035.0),
                ema20Series = listOf(3070.0, 3072.0),
                ema50Series = listOf(3055.0, 3058.0),
                whaleDetected = true,
                ema50M15 = 3062.0,
                isM15Ema50Aligned = true
            )
        )
        val candles = listOf(
            Candle("2026-12-16 14:45", 3070.0, 3074.0, 3069.0, 3073.0, 100.0),
            Candle("2026-12-16 15:00", 3073.0, 3085.0, 3072.5, 3080.0, 500.0)
        )
        val analysis = BackendSignalAnalysis(signal = signal, candles = candles)

        val now = 1_000_000L
        val firstRunAlerts = BackgroundMarketMonitorEngine.evaluateAnalysisForAlerts(
            analysis = analysis,
            lastAlertTimestampMs = emptyMap(),
            nowMs = now
        )
        assertEquals(2, firstRunAlerts.size)
        assertTrue(firstRunAlerts.any { it.notificationTitle.contains("حوت اشترى الآن") })
        assertTrue(firstRunAlerts.any { it.notificationTitle.contains("إشارة جديدة على الذهب") })

        // Immediately re-evaluating inside cooldown window suppresses duplicate alerts
        val cooldownMap = firstRunAlerts.associate { it.dedupKey to now }
        val suppressedAlerts = BackgroundMarketMonitorEngine.evaluateAnalysisForAlerts(
            analysis = analysis,
            lastAlertTimestampMs = cooldownMap,
            nowMs = now + 60_000L
        )
        assertTrue(suppressedAlerts.isEmpty())

        // After cooldown expires, alerts fire again
        val afterCooldownAlerts = BackgroundMarketMonitorEngine.evaluateAnalysisForAlerts(
            analysis = analysis,
            lastAlertTimestampMs = cooldownMap,
            nowMs = now + BackgroundMarketMonitorEngine.DEFAULT_ALERT_COOLDOWN_MS + 1_000L
        )
        assertEquals(2, afterCooldownAlerts.size)
        assertNull(BeastCompanionEngine.detectCompanionIntent("حلل الذهب 15 دقيقة"))
    }
}
