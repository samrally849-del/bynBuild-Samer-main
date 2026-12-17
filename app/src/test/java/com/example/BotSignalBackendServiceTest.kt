package com.example

import com.example.data.remote.BotSignalBackendService
import com.example.data.remote.MarketDataRepository
import com.example.data.remote.YahooChartData
import com.example.data.remote.YahooChartResponse
import com.example.data.remote.YahooChartResult
import com.example.data.remote.YahooFinanceApi
import com.example.data.remote.YahooIndicators
import com.example.data.remote.YahooQuote
import com.example.domain.TechnicalIndicatorEngine
import com.example.model.InstrumentCatalog
import com.example.model.MarketDataProvider
import com.example.model.SignalDirection
import com.example.model.SignalQuality
import com.example.model.Timeframe
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.max
import kotlin.math.min

class BotSignalBackendServiceTest {

    private val gold = InstrumentCatalog.all.first { it.symbol == "XAU/USD" }

    private fun buildStubYahooApi(
        intervalSeriesProvider: (String) -> List<Double>
    ): YahooFinanceApi = object : YahooFinanceApi {
        override suspend fun getChart(
            symbol: String,
            interval: String,
            range: String,
            includePrePost: Boolean,
            userAgent: String
        ): YahooChartResponse {
            val closes = intervalSeriesProvider(interval)
            val baseTs = 1_700_000_000L
            val timestamps = closes.indices.map { baseTs + (it * 3600L) }
            val opens = closes.mapIndexed { idx, c -> if (idx == 0) c - 0.3 else closes[idx - 1] }
            val highs = closes.mapIndexed { idx, c -> max(opens[idx], c) + 0.6 }
            val lows = closes.mapIndexed { idx, c -> min(opens[idx], c) - 0.5 }
            val vols = closes.map { 1500.0 }
            return YahooChartResponse(
                chart = YahooChartData(
                    result = listOf(
                        YahooChartResult(
                            timestamp = timestamps,
                            indicators = YahooIndicators(
                                quote = listOf(
                                    YahooQuote(
                                        open = opens,
                                        high = highs,
                                        low = lows,
                                        close = closes,
                                        volume = vols
                                    )
                                )
                            )
                        )
                    )
                )
            )
        }
    }

    @Test
    fun `backend live analysis integrates daily whale bias multi-tf consensus and seven safety filters`() = runBlocking {
        // Gentle bullish H1 series (net +0.1/bar so RSI ~60 < 70, MACD > signal, Structure strong_up)
        val gentleBull = ArrayList<Double>(61)
        var p = 3800.0
        for (i in 0 until 61) {
            p += if (i % 2 == 0) 0.6 else -0.4
            gentleBull.add(p)
        }
        // Oversold pullbacks on 5m / 15m -> RSI < 40; strong bullish on 1d -> daily whale bias bullish
        val pullback = (0 until 40).map { i -> 3850.0 - i * 1.1 }
        val dailyUp = (0 until 40).map { i -> 3700.0 + i * 2.5 }

        val fakeApi = buildStubYahooApi { interval ->
            when (interval) {
                "1d" -> dailyUp
                "5m", "15m" -> pullback
                else -> gentleBull
            }
        }
        val repo = MarketDataRepository(yahooFinanceApi = fakeApi)
        val engine = TechnicalIndicatorEngine()
        val backend = BotSignalBackendService(repo, engine)

        val result = backend.analyzeLiveSignal(
            instrument = gold,
            timeframe = Timeframe.H1,
            provider = MarketDataProvider.FREE_LIVE,
            twelveDataApiKey = "",
            derivAppId = "",
            derivApiToken = "",
            preferFreeFeed = true,
            targetRiskReward = 2.4,
            atrStopMultiplier = 1.5
        )

        assertTrue(result.isSuccess)
        val analysis = result.getOrThrow()
        assertEquals(SignalDirection.BULLISH, analysis.signal.direction)
        assertTrue(analysis.signal.confidencePercent >= 85)
        assertEquals(SignalQuality.HIGH_PROBABILITY, analysis.signal.quality)
        assertEquals(8, analysis.signal.safetyFilters.size)
        assertTrue(analysis.signal.safetyFilters.first { it.id == 5 }.passed) // R:R >= 1:1.5
        assertTrue(analysis.signal.indicators.adx14 >= 0.0)
    }

    @Test
    fun `backend learning weight punishes symbol after three losses and forces neutral safety wait`() = runBlocking {
        val gentleBull = ArrayList<Double>(60)
        var p = 3800.0
        for (i in 0 until 60) {
            p += if (i % 2 == 0) 0.6 else -0.4
            gentleBull.add(p)
        }
        val repo = MarketDataRepository(yahooFinanceApi = buildStubYahooApi { gentleBull })
        val engine = TechnicalIndicatorEngine()
        val backend = BotSignalBackendService(repo, engine)

        repeat(3) {
            backend.recordTradeOutcome(gold.symbol, isWin = false)
        }

        val punishedResult = backend.analyzeLiveSignal(
            instrument = gold,
            timeframe = Timeframe.H1,
            provider = MarketDataProvider.FREE_LIVE,
            twelveDataApiKey = "",
            derivAppId = "",
            derivApiToken = "",
            preferFreeFeed = true,
            targetRiskReward = 2.4,
            atrStopMultiplier = 1.5
        ).getOrThrow()

        assertEquals(SignalDirection.NEUTRAL, punishedResult.signal.direction)
        assertEquals(SignalQuality.WAIT_RANGE, punishedResult.signal.quality)
        assertEquals(8, punishedResult.signal.safetyFilters.size)
    }
}
