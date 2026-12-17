package com.example

import com.example.data.local.BotAgentType
import com.example.domain.BotSymbolCatalog
import com.example.domain.MultiAgentBotEngine
import com.example.model.Candle
import com.example.model.Timeframe
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.max
import kotlin.math.min

class MultiAgentBotEngineTest {

    private val engine = MultiAgentBotEngine()

    private fun buildImpulseCandles(
        count: Int,
        startPrice: Double,
        bullish: Boolean
    ): List<Candle> {
        val list = mutableListOf<Candle>()
        var price = startPrice
        val dir = if (bullish) 1.0 else -1.0
        for (i in 0 until count) {
            // Mix balanced pullbacks so RSI stays around ~60 (CALL) or ~40 (PUT)
            val delta = when {
                i >= count - 2 -> dir * 1.2
                i % 2 == 1 -> -dir * 0.85
                else -> dir * 1.25
            }
            val open = price
            val close = open + delta
            val high = max(open, close) + 0.35
            val low = min(open, close) - 0.35
            list += Candle(
                datetime = "2026-12-10 10:%02d:00".format(i % 60),
                open = open,
                high = high,
                low = low,
                close = close,
                volume = 1200.0 + i * 10.0
            )
            price = close
        }
        return list
    }

    @Test
    fun `scalper 5m executes CALL and PUT when all 3 filters align and blocks weak candle`() {
        val bullCandles = buildImpulseCandles(count = 50, startPrice = 1000.0, bullish = true)
        val callDecision = engine.evaluateScalper5m(bullCandles)
        assertTrue(callDecision.shouldExecute)
        assertEquals("CALL", callDecision.contractType)
        assertEquals(3, callDecision.filters.size)
        assertTrue(callDecision.filters.all { it.passed })

        val lastBull = bullCandles.last()
        val weakDoji = lastBull.copy(
            open = lastBull.close - 0.05,
            close = lastBull.close + 0.02,
            high = lastBull.close + 4.5,
            low = lastBull.close - 4.5
        )
        val blockedDoji = engine.evaluateScalper5m(bullCandles.dropLast(1) + weakDoji)
        assertFalse(blockedDoji.shouldExecute)
        assertNull(blockedDoji.contractType)
        assertFalse(blockedDoji.filters[1].passed) // Strong Candle fails

        val bearCandles = buildImpulseCandles(count = 50, startPrice = 1200.0, bullish = false)
        val putDecision = engine.evaluateScalper5m(bearCandles)
        assertTrue(putDecision.shouldExecute)
        assertEquals("PUT", putDecision.contractType)
        assertTrue(putDecision.filters.all { it.passed })
    }

    @Test
    fun `scalper 5m fake-out filter blocks breakdown below ema20 and prev3Low`() {
        val base = buildImpulseCandles(count = 46, startPrice = 1000.0, bullish = true).toMutableList()
        var p = base.last().close
        // Push 3 bars sharply up so EMA20 & prev3Low sit well above the final bar
        for (i in 0 until 3) {
            val open = p
            val close = p + 12.0
            base += Candle("11:0$i", open, close + 0.3, open - 0.2, close, 1500.0)
            p = close
        }
        // Final bar gaps far below prev3Low and EMA20
        val fakeLowOpen = p - 40.0
        val fakeLowClose = p - 37.0
        base += Candle("11:05", fakeLowOpen, fakeLowClose + 0.2, fakeLowOpen - 0.2, fakeLowClose, 1500.0)

        val decision = engine.evaluateScalper5m(base)
        assertFalse(decision.shouldExecute)
        assertFalse(decision.filters[2].passed) // Fake-out fails
    }

    @Test
    fun `swing 15m executes CALL and PUT when EMA200 ADX and stop-hunt align`() {
        val bullTrend = (0 until 60).map { i ->
            val open = 2000.0 + i * 2.0
            val close = open + 1.6
            Candle(
                datetime = "2026-12-10 12:%02d:00".format(i % 60),
                open = open,
                high = close + 0.4,
                low = open - 0.4,
                close = close,
                volume = 1400.0
            )
        }
        val callDecision = engine.evaluateSwing15m(bullTrend)
        assertTrue(callDecision.shouldExecute)
        assertEquals("CALL", callDecision.contractType)
        assertEquals(3, callDecision.filters.size)
        assertTrue(callDecision.filters.all { it.passed })

        val bearTrend = (0 until 60).map { i ->
            val open = 2400.0 - i * 2.0
            val close = open - 1.6
            Candle(
                datetime = "2026-12-10 13:%02d:00".format(i % 60),
                open = open,
                high = open + 0.4,
                low = close - 0.4,
                close = close,
                volume = 1400.0
            )
        }
        val putDecision = engine.evaluateSwing15m(bearTrend)
        assertTrue(putDecision.shouldExecute)
        assertEquals("PUT", putDecision.contractType)
        assertTrue(putDecision.filters.all { it.passed })
    }

    @Test
    fun `swing 15m blocks excessive stop-hunt wick and sideways low-ADX range`() {
        val bullTrend = (0 until 60).map { i ->
            val open = 2000.0 + i * 2.0
            val close = open + 1.6
            Candle("12:%02d".format(i % 60), open, close + 0.4, open - 0.4, close, 1000.0)
        }
        val last = bullTrend.last()
        val stopHuntWickCandle = last.copy(high = last.close + 25.0)
        val stopHuntBlocked = engine.evaluateSwing15m(bullTrend.dropLast(1) + stopHuntWickCandle)
        assertFalse(stopHuntBlocked.shouldExecute)
        assertFalse(stopHuntBlocked.filters[2].passed) // Stop-hunt wick rejected

        val sideways = (0 until 60).map { i ->
            val base = 2000.0 + if (i % 2 == 0) 1.0 else -1.0
            Candle("14:%02d".format(i % 60), base, base + 1.2, base - 1.2, base + if (i % 2 == 0) 0.6 else -0.6, 800.0)
        }
        val lowAdxBlocked = engine.evaluateSwing15m(sideways)
        assertFalse(lowAdxBlocked.shouldExecute)
        assertFalse(lowAdxBlocked.filters[1].passed) // ADX < 18 rejected
    }

    @Test
    fun `symbol catalog and agent timeframes map correctly`() {
        assertEquals("R_100", BotSymbolCatalog.find("R_100").derivSymbol)
        assertEquals("frxXAUUSD", BotSymbolCatalog.find("frxXAUUSD").derivSymbol)
        assertEquals(Timeframe.M5, engine.timeframeFor(BotAgentType.SCALPER))
        assertEquals(Timeframe.M15, engine.timeframeFor(BotAgentType.SWING))
    }
}
