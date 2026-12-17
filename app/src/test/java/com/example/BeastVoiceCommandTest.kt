package com.example

import android.speech.tts.Voice
import com.example.data.audio.BEAST_GREETING_ARABIC
import com.example.data.audio.BeastVoiceCommand
import com.example.data.audio.BeastVoiceTone
import com.example.data.audio.CommandCenterAudioEngine
import com.example.data.audio.GeminiTtsRepository
import com.example.data.audio.VoiceDescriptor
import com.example.data.audio.buildBeastDetailedWhyExplanation
import com.example.data.audio.buildBeastVoiceSignalSummary
import com.example.data.audio.parseBeastVoiceCommand
import com.example.model.ExternalTtsProvider
import com.example.model.GeminiVoiceCatalog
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
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BeastVoiceCommandTest {

    @Test
    fun parsesAllRequiredArabicHandsFreeVoiceCommands() {
        assertEquals(BeastVoiceCommand.OpenSettings, parseBeastVoiceCommand("افتح الإعدادات"))
        assertEquals(BeastVoiceCommand.OpenSettings, parseBeastVoiceCommand("افتح الاعدادات يا بيست"))
        assertEquals(BeastVoiceCommand.OpenScanner, parseBeastVoiceCommand("افتح الماسح"))
        assertEquals(BeastVoiceCommand.OpenNews, parseBeastVoiceCommand("افتح الأخبار"))
        assertEquals(BeastVoiceCommand.OpenThroneRoom, parseBeastVoiceCommand("افتح قاعة العرش"))
        assertEquals(BeastVoiceCommand.OpenHolographicDesk, parseBeastVoiceCommand("افتح مكتب ستارك"))
        assertEquals(BeastVoiceCommand.AnalyzePair("XAU/USD", null), parseBeastVoiceCommand("حلل الذهب"))
        assertEquals(
            BeastVoiceCommand.AnalyzePair("XAU/USD", Timeframe.M15),
            parseBeastVoiceCommand("اعطيني تحليل الذهب 15 دقيقة")
        )
        assertEquals(
            BeastVoiceCommand.AnalyzePair("EUR/USD", Timeframe.M5),
            parseBeastVoiceCommand("تحليل اليورو 5 دقائق")
        )
        assertEquals(BeastVoiceCommand.ScrollDown, parseBeastVoiceCommand("انزل لتحت"))
        assertEquals(BeastVoiceCommand.ExplainWhy, parseBeastVoiceCommand("لماذا؟"))
        assertEquals(BeastVoiceCommand.SimulateTrade, parseBeastVoiceCommand("محاكاة صفقة"))
    }

    @Test
    fun beastGreetingDetailedWhyAndBlockedGatekeeperSuppressionWorkCorrectly() {
        assertEquals(
            "أهلاً بك! أنا بيست، مساعدك الذكي. كيف أقدر أساعدك اليوم؟",
            BEAST_GREETING_ARABIC
        )

        val filters = (1..5).map { id ->
            SafetyFilterResult(id = id, nameArabic = "فلتر $id", passed = id <= 3, detailArabic = "فحص")
        }

        val mediumRiskSignal = SignalResult(
            instrument = InstrumentCatalog.findBySymbol("XAU/USD"),
            timeframe = Timeframe.H1,
            sourceBadge = "بيانات مباشرة",
            timestampDisplay = "12:00",
            currentPrice = 3050.0,
            bidPrice = 3049.85,
            askPrice = 3050.15,
            spreadValue = 0.30,
            priceChangePercent = 0.45,
            direction = SignalDirection.BULLISH,
            confidencePercent = 91,
            quality = SignalQuality.HIGH_PROBABILITY,
            summaryArabic = "السوق صاعد",
            strongForecastArabic = "صعود",
            invalidationArabic = "إلغاء",
            pendingOrderTypeArabic = "أمر شراء معلق",
            entryPrice = 3050.0,
            stopLoss = 3040.0,
            takeProfit = 3074.0,
            breakevenTriggerPrice = 3068.0,
            riskRewardRatio = 2.4,
            isMt5Synced = false,
            safetyFilters = filters,
            safetyPassedCount = 3,
            gatekeeperStatus = GatekeeperStatus.MEDIUM_RISK,
            isWeekendClosed = false,
            indicators = IndicatorSnapshot(
                rsi14 = 61.5,
                ema20 = 3044.0,
                ema50 = 3032.0,
                ema200 = 3010.0,
                macdLine = 4.2,
                macdSignal = 2.8,
                macdHistogram = 1.4,
                atr14 = 8.5,
                adx14 = 29.4,
                plusDi = 28.0,
                minusDi = 14.0,
                adxLabelArabic = "ترند واضح",
                fearGreedScore = 62,
                fearGreedLabelArabic = "طمع",
                channelPositionPercent = 72.0,
                pivots = PivotLevels(3045.0, 3060.0, 3030.0, 3075.0, 3015.0),
                ema20Series = listOf(3040.0, 3044.0),
                ema50Series = listOf(3030.0, 3032.0),
                ema50M15 = 3036.0,
                isM15Ema50Aligned = true
            )
        )

        val explanation = buildBeastDetailedWhyExplanation(mediumRiskSignal)
        assertTrue(explanation.contains("بيست"))
        assertTrue(explanation.contains("XAU/USD"))
        assertTrue(explanation.contains("EMA 50"))
        assertTrue(explanation.contains("ADX"))
        assertTrue(explanation.contains("RSI"))
        assertTrue(explanation.contains("3/5"))

        val voiceSummary = buildBeastVoiceSignalSummary(mediumRiskSignal)
        assertTrue(voiceSummary.contains("الذهب"))
        assertTrue(voiceSummary.contains("91"))
        assertTrue(voiceSummary.contains("مخاطرة متوسطة"))

        val warningSignal = mediumRiskSignal.copy(
            safetyPassedCount = 4,
            gatekeeperStatus = GatekeeperStatus.WARNING
        )
        val warningVoice = buildBeastVoiceSignalSummary(warningSignal)
        assertTrue(warningVoice.contains("4 من 5"))

        val blockedSignal = mediumRiskSignal.copy(
            safetyPassedCount = 2,
            gatekeeperStatus = GatekeeperStatus.BLOCKED,
            isWeekendClosed = false
        )
        val blockedExplanation = buildBeastDetailedWhyExplanation(blockedSignal)
        assertTrue(blockedExplanation.contains("الفلاتر غير مكتملة"))
        assertFalse(blockedExplanation.contains("EMA 50"))

        val blockedVoice = buildBeastVoiceSignalSummary(blockedSignal)
        assertTrue(blockedVoice.contains("الفلاتر غير مكتملة"))
        assertFalse(blockedVoice.contains("إشارة شراء"))
    }

    @Test
    fun humanVoiceSelectionPrioritizesNeuralArabicTuningAndExternalProviders() {
        assertEquals(0.9f, CommandCenterAudioEngine.NATURAL_SPEECH_RATE)
        assertEquals(1.0f, CommandCenterAudioEngine.NATURAL_SPEECH_PITCH)

        val candidates = listOf(
            VoiceDescriptor("en-US-Neural", "en-US", Voice.QUALITY_VERY_HIGH, false),
            VoiceDescriptor("ar-SA-espeak", "ar-SA", Voice.QUALITY_NORMAL, false),
            VoiceDescriptor("ar-SA-standard", "ar-SA", Voice.QUALITY_HIGH, false),
            VoiceDescriptor("ar-EG-Natural-Voice", "ar-EG", Voice.QUALITY_VERY_HIGH, true),
            VoiceDescriptor("ar-SA-x-saa-neural", "ar-SA", Voice.QUALITY_VERY_HIGH, true)
        )

        val bestSa = CommandCenterAudioEngine.selectBestArabicVoiceDescriptor(candidates, "ar-SA")
        assertEquals("ar-SA-x-saa-neural", bestSa?.name)

        val bestEg = CommandCenterAudioEngine.selectBestArabicVoiceDescriptor(candidates, "ar-EG")
        assertEquals("ar-EG-Natural-Voice", bestEg?.name)

        assertEquals(null, CommandCenterAudioEngine.resolveExternalProvider(ExternalTtsProvider.AUTO, ""))
        assertEquals(
            ExternalTtsProvider.GOOGLE_CLOUD,
            CommandCenterAudioEngine.resolveExternalProvider(ExternalTtsProvider.AUTO, "AIzaSyDemoKey123")
        )
        assertEquals(
            ExternalTtsProvider.ELEVENLABS,
            CommandCenterAudioEngine.resolveExternalProvider(ExternalTtsProvider.AUTO, "sk_elevenlabs_demo")
        )

        val cleaned = CommandCenterAudioEngine.preprocessArabicForNaturalSpeech("🚀 إشارة BUY على XAU/USD • الثقة: 91%")
        assertTrue(cleaned.contains("الذهب"))
        assertTrue(cleaned.contains("شراء"))
        assertFalse(cleaned.contains("🚀"))
    }

    @Test
    fun parsesFlexibleEnglishAndArabicNluIntentsWithContextAndFallback() {
        // Eagle Eye NLU
        assertEquals(
            BeastVoiceCommand.ToggleEagleEye(enable = true),
            parseBeastVoiceCommand("I want to see the eagle eye")
        )
        assertEquals(
            BeastVoiceCommand.ToggleEagleEye(enable = true),
            parseBeastVoiceCommand("turn on Eagle Eye")
        )
        assertEquals(
            BeastVoiceCommand.ToggleEagleEye(enable = false),
            parseBeastVoiceCommand("اطفي عين الصقر")
        )

        // Flexible scroll NLU
        assertEquals(BeastVoiceCommand.ScrollDown, parseBeastVoiceCommand("go down"))
        assertEquals(BeastVoiceCommand.ScrollDown, parseBeastVoiceCommand("scroll down a bit"))
        assertEquals(BeastVoiceCommand.ScrollDown, parseBeastVoiceCommand("show me more"))
        assertEquals(BeastVoiceCommand.ScrollUp, parseBeastVoiceCommand("scroll up"))

        // Ordinal & relative page navigation
        assertEquals(
            BeastVoiceCommand.GoToPage(2),
            parseBeastVoiceCommand("take me to the second page")
        )
        assertEquals(
            BeastVoiceCommand.GoToPage(2),
            parseBeastVoiceCommand("وديني الصفحة الثانية")
        )
        assertEquals(BeastVoiceCommand.NextPage, parseBeastVoiceCommand("next tab please"))
        assertEquals(BeastVoiceCommand.PreviousPage, parseBeastVoiceCommand("previous page"))

        // Flexible settings & chat & bot
        assertEquals(BeastVoiceCommand.OpenSettings, parseBeastVoiceCommand("can you open settings"))
        assertEquals(BeastVoiceCommand.OpenChat, parseBeastVoiceCommand("open the chat"))
        assertEquals(BeastVoiceCommand.OpenMultiAgentBot, parseBeastVoiceCommand("open the trading bot"))

        // Context-aware follow-up questions & timeframe switching
        val ctx = com.example.data.audio.BeastConversationContext(
            lastSymbol = "XAU/USD",
            lastTimeframe = Timeframe.M15
        )
        assertEquals(
            BeastVoiceCommand.FollowUpQuestion(
                topic = com.example.data.audio.BeastFollowUpTopic.TARGET,
                symbolOverride = "XAU/USD"
            ),
            parseBeastVoiceCommand("what about the target?", ctx)
        )
        assertEquals(
            BeastVoiceCommand.FollowUpQuestion(
                topic = com.example.data.audio.BeastFollowUpTopic.STOP_LOSS,
                symbolOverride = "XAU/USD"
            ),
            parseBeastVoiceCommand("كم وقف الخسارة؟", ctx)
        )
        assertEquals(
            BeastVoiceCommand.AnalyzePair("XAU/USD", Timeframe.H1),
            parseBeastVoiceCommand("what about 1 hour", ctx)
        )

        // Clarification fallback prompt + picking option 1 or 2
        val fallback = com.example.data.audio.buildBeastFallbackSuggestion("افتح شيء غريب", ctx)
        assertTrue(fallback.promptArabic.startsWith("لم أفهم قصدك، هل تقصد"))
        val ctxWithOptions = ctx.copy(
            pendingOptionOne = fallback.optionOneCommand,
            pendingOptionTwo = fallback.optionTwoCommand
        )
        assertEquals(fallback.optionOneCommand, parseBeastVoiceCommand("الأول", ctxWithOptions))
        assertEquals(fallback.optionTwoCommand, parseBeastVoiceCommand("second", ctxWithOptions))
    }

    @Test
    fun parsesSpatialAwarenessRelativeNavigationOracleAnd3CommandMemory() {
        // Spatial & No-Stuck navigation commands
        assertEquals(BeastVoiceCommand.GoMainPage, parseBeastVoiceCommand("take me back to the main page"))
        assertEquals(BeastVoiceCommand.GoMainPage, parseBeastVoiceCommand("ارجع للرئيسية"))
        assertEquals(BeastVoiceCommand.GoBack, parseBeastVoiceCommand("return"))
        assertEquals(BeastVoiceCommand.GoBack, parseBeastVoiceCommand("go back"))
        assertEquals(BeastVoiceCommand.WhereAmI, parseBeastVoiceCommand("where am I?"))
        assertEquals(BeastVoiceCommand.WhereAmI, parseBeastVoiceCommand("وين أنا؟"))
        assertEquals(BeastVoiceCommand.RecallMemory, parseBeastVoiceCommand("what did I ask?"))
        assertEquals(BeastVoiceCommand.NextPage, parseBeastVoiceCommand("go to the page next to it"))
        assertEquals(BeastVoiceCommand.PreviousPage, parseBeastVoiceCommand("go to the previous page"))
        assertEquals(BeastVoiceCommand.OpenSettings, parseBeastVoiceCommand("take me to settings"))
        assertEquals(BeastVoiceCommand.OpenOracle, parseBeastVoiceCommand("open the oracle heatmap"))
        assertEquals(BeastVoiceCommand.OpenOracle, parseBeastVoiceCommand("افتح البصيرة"))
        assertEquals(BeastVoiceCommand.OpenKineticMemory, parseBeastVoiceCommand("check kinetic memory"))
        assertEquals(BeastVoiceCommand.OpenKineticMemory, parseBeastVoiceCommand("الذاكرة الحركية"))

        // Conversational memory retains last 3 commands and resolves follow-ups
        var memoryCtx = com.example.data.audio.BeastConversationContext(
            currentRoute = "settings",
            currentScreenLabelArabic = "الإعدادات"
        )
        memoryCtx = memoryCtx
            .withRecordedCommand("analyze gold", "تحليل الذهب", symbol = "XAU/USD", timeframe = Timeframe.M15)
            .withRecordedCommand("open oracle", "فتح البصيرة", route = "the_oracle")
            .withRecordedCommand("next tab", "الصفحة التالية", route = "signal_engine")

        assertEquals(3, memoryCtx.recentCommands.size)
        assertEquals("XAU/USD", memoryCtx.resolveContextSymbol())
        assertEquals(Timeframe.M15, memoryCtx.resolveContextTimeframe())
        assertEquals(
            BeastVoiceCommand.FollowUpQuestion(
                topic = com.example.data.audio.BeastFollowUpTopic.TARGET,
                symbolOverride = "XAU/USD"
            ),
            parseBeastVoiceCommand("what about the target?", memoryCtx)
        )

        // Adding a 4th command trims memory strictly to 3 entries
        memoryCtx = memoryCtx.withRecordedCommand("open settings", "فتح الإعدادات", route = "settings")
        assertEquals(3, memoryCtx.recentCommands.size)
        assertEquals("open settings", memoryCtx.recentCommands.first().rawTranscript)
    }

    @Test
    fun antiEchoMatchingAndCooldownPreventSelfTriggerLoop() {
        assertEquals(2_000L, CommandCenterAudioEngine.POST_SPEECH_MIC_COOLDOWN_MS)
        val now = 100_000L
        val spokenPhrase = com.example.data.audio.normalizeArabicVoiceText(
            "بيست تحت أمرك، جاري فتح الإعدادات"
        )
        val recent = listOf(spokenPhrase to (now - 1_500L))

        assertTrue(CommandCenterAudioEngine.isLikelyEchoMatch("بيست تحت أمرك جاري فتح الإعدادات", recent, now))
        assertTrue(CommandCenterAudioEngine.isLikelyEchoMatch("جاري فتح الإعدادات", recent, now))
        assertFalse(CommandCenterAudioEngine.isLikelyEchoMatch("حلل الذهب 15 دقيقة", recent, now))

        // Expired after 20 seconds memory window
        val expired = listOf(spokenPhrase to (now - 25_000L))
        assertFalse(CommandCenterAudioEngine.isLikelyEchoMatch("جاري فتح الإعدادات", expired, now))
    }

    @Test
    fun parsesDeepAiAndAutonomousVoiceIntents() {
        assertEquals(
            BeastVoiceCommand.WhyPriceLevel(3800.0, "Why 3800?"),
            parseBeastVoiceCommand("Why 3800?")
        )
        assertEquals(
            BeastVoiceCommand.WhyPriceLevel(3800.0, "لماذا 3800؟"),
            parseBeastVoiceCommand("لماذا 3800؟")
        )
        assertEquals(
            BeastVoiceCommand.TakeCareOfEverything,
            parseBeastVoiceCommand("Beast, take care of everything")
        )
        assertEquals(
            BeastVoiceCommand.TakeCareOfEverything,
            parseBeastVoiceCommand("بيست اهتم بكل شيء")
        )
        assertEquals(
            BeastVoiceCommand.ShowLearningLessons,
            parseBeastVoiceCommand("دروس الخسائر")
        )
        assertEquals(
            BeastVoiceCommand.ShowLearningLessons,
            parseBeastVoiceCommand("what are my mistakes")
        )
    }

    @Test
    fun geminiTtsVoiceLibraryAndWavHelpersWorkCorrectly() {
        val voiceIds = GeminiVoiceCatalog.voices.map { it.id }
        assertTrue(voiceIds.containsAll(listOf("Kore", "Puck", "Charon")))
        assertEquals("Charon", GeminiVoiceCatalog.DEFAULT_VOICE_ID)
        assertEquals("Kore", GeminiVoiceCatalog.findById("kore").id)
        assertEquals("Charon", GeminiVoiceCatalog.findById("nonexistent").id)

        assertEquals("ar-XA", GeminiTtsRepository.resolveGeminiLanguageCode("ar-SA"))
        assertEquals("ar-EG", GeminiTtsRepository.resolveGeminiLanguageCode("ar-EG"))

        assertTrue(
            GeminiTtsRepository.resolveSpeechStyleForTone(BeastVoiceTone.FIRM_SERIOUS)
                .contains("firm", ignoreCase = true)
        )
        assertTrue(
            GeminiTtsRepository.resolveSpeechStyleForTone(BeastVoiceTone.CHEERFUL)
                .contains("cheerful", ignoreCase = true)
        )

        val pcmSample = ByteArray(100) { 0x22 }
        assertFalse(GeminiTtsRepository.hasRiffWavHeader(pcmSample))
        val wavBytes = GeminiTtsRepository.wrapPcm16Mono24kToWav(pcmSample)
        assertEquals(144, wavBytes.size)
        assertTrue(GeminiTtsRepository.hasRiffWavHeader(wavBytes))

        assertEquals(
            null,
            CommandCenterAudioEngine.resolveExternalProvider(ExternalTtsProvider.GEMINI_TTS, "AIzaSyAnyKey")
        )
    }
}
