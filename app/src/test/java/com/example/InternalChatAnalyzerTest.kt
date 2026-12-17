package com.example

import com.example.domain.InternalChatIntent
import com.example.domain.appendChatMessageCapped
import com.example.domain.formatChatSignalReply
import com.example.domain.parseInternalChatQuery
import com.example.model.GatekeeperStatus
import com.example.model.IndicatorSnapshot
import com.example.model.InstrumentCatalog
import com.example.model.InternalChatMessage
import com.example.model.PivotLevels
import com.example.model.SafetyFilterResult
import com.example.model.SignalDirection
import com.example.model.SignalQuality
import com.example.model.SignalResult
import com.example.model.Timeframe
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class InternalChatAnalyzerTest {

    @Test
    fun parsesGold15mAndEuro5mArabicCommandsInternally() {
        val goldIntent = parseInternalChatQuery("حلل الذهب 15 دقيقة")
        assertEquals(InternalChatIntent.AnalyzeSignal("XAU/USD", Timeframe.M15), goldIntent)

        val euroIntent = parseInternalChatQuery("حلل اليورو 5 دقائق")
        assertEquals(InternalChatIntent.AnalyzeSignal("EUR/USD", Timeframe.M5), euroIntent)

        val helpIntent = parseInternalChatQuery("مرحبا مساعدة")
        assertEquals(InternalChatIntent.ShowHelp, helpIntent)

        val whyLevelEn = parseInternalChatQuery("Why 3800?")
        assertEquals(InternalChatIntent.WhyPriceLevel(3800.0, "Why 3800?"), whyLevelEn)

        val whyLevelAr = parseInternalChatQuery("لماذا 3800؟")
        assertEquals(InternalChatIntent.WhyPriceLevel(3800.0, "لماذا 3800؟"), whyLevelAr)

        val lessonsIntent = parseInternalChatQuery("دروس الخسائر")
        assertEquals(InternalChatIntent.ShowLessons, lessonsIntent)
    }

    @Test
    fun formatsStructuredSignalReplyAndBlocksLevelsWhenGatekeepersFail() {
        val filters = (1..5).map { id ->
            SafetyFilterResult(id = id, nameArabic = "فلتر $id", passed = true, detailArabic = "فحص")
        }
        val cleanSignal = SignalResult(
            instrument = InstrumentCatalog.findBySymbol("XAU/USD"),
            timeframe = Timeframe.M15,
            sourceBadge = "بيانات مباشرة",
            timestampDisplay = "14:30",
            currentPrice = 3052.50,
            bidPrice = 3052.35,
            askPrice = 3052.65,
            spreadValue = 0.30,
            priceChangePercent = 0.62,
            direction = SignalDirection.BULLISH,
            confidencePercent = 88,
            quality = SignalQuality.HIGH_PROBABILITY,
            summaryArabic = "شراء مؤكد",
            strongForecastArabic = "صعود",
            invalidationArabic = "إلغاء",
            pendingOrderTypeArabic = "أمر شراء",
            entryPrice = 3052.50,
            stopLoss = 3042.00,
            takeProfit = 3077.70,
            breakevenTriggerPrice = 3070.00,
            riskRewardRatio = 2.4,
            isMt5Synced = false,
            safetyFilters = filters,
            safetyPassedCount = 5,
            gatekeeperStatus = GatekeeperStatus.CLEAN_PASS,
            isWeekendClosed = false,
            indicators = IndicatorSnapshot(
                rsi14 = 60.2,
                ema20 = 3048.0,
                ema50 = 3038.0,
                ema200 = 3015.0,
                macdLine = 3.8,
                macdSignal = 2.4,
                macdHistogram = 1.4,
                atr14 = 7.0,
                adx14 = 27.5,
                plusDi = 26.0,
                minusDi = 14.0,
                adxLabelArabic = "ترند واضح",
                fearGreedScore = 61,
                fearGreedLabelArabic = "طمع",
                channelPositionPercent = 70.0,
                pivots = PivotLevels(3049.0, 3063.0, 3035.0, 3078.0, 3020.0),
                ema20Series = listOf(3045.0, 3048.0),
                ema50Series = listOf(3035.0, 3038.0),
                ema50M15 = 3040.0,
                isM15Ema50Aligned = true
            )
        )

        val reply = formatChatSignalReply(cleanSignal, timestampDisplay = "14:30", id = 100L)
        assertEquals(SignalDirection.BULLISH, reply.signalDirection)
        assertEquals(88, reply.confidencePercent)
        assertEquals(5, reply.safetyPassedCount)
        assertFalse(reply.isBlocked)
        assertEquals("3052.50", reply.entryPrice)
        assertEquals("3042.00", reply.stopLoss)
        assertEquals("3077.70", reply.takeProfit)
        assertTrue(reply.text.contains("BUY"))
        assertTrue(reply.text.contains("88%"))
        assertTrue(reply.text.contains("5/5"))
        assertTrue(reply.text.contains("EMA 50"))

        val blockedSignal = cleanSignal.copy(
            safetyPassedCount = 2,
            gatekeeperStatus = GatekeeperStatus.BLOCKED,
            isWeekendClosed = false
        )
        val blockedReply = formatChatSignalReply(blockedSignal, timestampDisplay = "14:35", id = 101L)
        assertTrue(blockedReply.isBlocked)
        assertNull(blockedReply.signalDirection)
        assertNull(blockedReply.entryPrice)
        assertNull(blockedReply.stopLoss)
        assertNull(blockedReply.takeProfit)
        assertTrue(blockedReply.text.contains("الفلاتر غير مكتملة"))
        assertFalse(blockedReply.text.contains("BUY"))
    }

    @Test
    fun retainsStrictlyLastTenMessagesInChatHistory() {
        var history = emptyList<InternalChatMessage>()
        for (idx in 1..14) {
            history = appendChatMessageCapped(
                current = history,
                newMessage = InternalChatMessage(
                    id = idx.toLong(),
                    isUser = idx % 2 == 1,
                    text = "رسالة $idx",
                    timestampDisplay = "12:0$idx"
                )
            )
        }
        assertEquals(10, history.size)
        assertEquals(5L, history.first().id)
        assertEquals(14L, history.last().id)
    }
}
