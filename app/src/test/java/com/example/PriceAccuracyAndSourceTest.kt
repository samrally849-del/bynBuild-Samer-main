package com.example

import com.example.data.remote.DerivApiClient
import com.example.data.remote.MarketCandlesPayload
import com.example.data.remote.MarketDataRepository
import com.example.data.remote.TwelveDataApi
import com.example.data.remote.TwelveDataCandleDto
import com.example.data.remote.TwelveDataTimeSeriesResponse
import com.example.data.remote.YahooChartResponse
import com.example.data.remote.YahooFinanceApi
import com.example.domain.MAX_BROKER_DIFF_PERCENT
import com.example.domain.PRICE_MISMATCH_WARNING_ARABIC
import com.example.domain.TechnicalIndicatorEngine
import com.example.domain.evaluatePriceAccuracy
import com.example.model.Candle
import com.example.model.InstrumentCatalog
import com.example.model.MarketDataProvider
import com.example.model.Timeframe
import com.example.model.TradingInstrument
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

class PriceAccuracyAndSourceTest {

    private val engine = TechnicalIndicatorEngine()
    private val gold = InstrumentCatalog.all.first { it.symbol == "XAU/USD" }

    private fun sampleCandles(basePrice: Double = 3781.65, count: Int = 60): List<Candle> {
        return (0 until count).map { i ->
            val close = basePrice - (count - 1 - i) * 0.4
            Candle(
                datetime = "12:%02d".format(i % 60),
                open = close - 0.3,
                high = close + 0.8,
                low = close - 0.8,
                close = close,
                volume = 1200.0
            )
        }
    }

    @Test
    fun `blocks signal when gold price discrepancy matches 3806_60 vs 3781_65`() {
        val result = evaluatePriceAccuracy(appPrice = 3806.60, brokerPrice = 3781.65)
        assertTrue(result.isBlocked)
        assertTrue(result.diffPercent > MAX_BROKER_DIFF_PERCENT)
        assertEquals(PRICE_MISMATCH_WARNING_ARABIC, result.warningMessage)
        assertEquals("⚠️ فرق السعر كبير! تحقق من المزامنة", result.warningMessage)
    }

    @Test
    fun `allows signal when price difference is within 0_1 percent threshold`() {
        val result = evaluatePriceAccuracy(appPrice = 3781.80, brokerPrice = 3781.65)
        assertFalse(result.isBlocked)
        assertTrue(result.diffPercent <= MAX_BROKER_DIFF_PERCENT)
        assertNull(result.warningMessage)
    }

    @Test
    fun `mt5 price sync recalculates entry sl and tp to match broker price and clears guard`() {
        val candles = sampleCandles(basePrice = 3806.60, count = 80)
        val original = engine.analyze(gold, Timeframe.M15, candles, targetRiskReward = 2.4)
        val preSyncGuard = evaluatePriceAccuracy(original.currentPrice, 3781.65)
        assertTrue(preSyncGuard.isBlocked)

        val originalSlDistance = abs(original.entryPrice - original.stopLoss)
        val originalTpDistance = abs(original.takeProfit - original.entryPrice)

        val synced = engine.syncWithBrokerPrice(original, 3781.65)
        assertEquals(3781.65, synced.currentPrice, 0.001)
        assertEquals(3781.65, synced.entryPrice, 0.001)
        assertEquals(originalSlDistance, abs(synced.entryPrice - synced.stopLoss), 0.05)
        assertEquals(originalTpDistance, abs(synced.takeProfit - synced.entryPrice), 0.05)
        assertTrue(synced.isMt5Synced)
        assertTrue(synced.sourceBadge.contains("MT5"))

        val postSyncGuard = evaluatePriceAccuracy(synced.currentPrice, 3781.65)
        assertFalse(postSyncGuard.isBlocked)
        assertEquals(0.0, postSyncGuard.diffPercent, 0.0001)
    }

    @Test
    fun `market data repository tries deriv first then falls back to twelvedata`() = runBlocking {
        val derivCandles = sampleCandles(basePrice = 3781.65, count = 40)
        val tdCandlesDto = sampleCandles(basePrice = 3782.10, count = 40).map {
            TwelveDataCandleDto(
                datetime = it.datetime,
                open = it.open.toString(),
                high = it.high.toString(),
                low = it.low.toString(),
                close = it.close.toString(),
                volume = it.volume.toString()
            )
        }

        var twelveDataCalled = false
        val stubTwelveDataApi = object : TwelveDataApi {
            override suspend fun getTimeSeries(
                symbol: String,
                interval: String,
                outputSize: Int,
                order: String,
                apiKey: String
            ): TwelveDataTimeSeriesResponse {
                twelveDataCalled = true
                return TwelveDataTimeSeriesResponse(
                    values = tdCandlesDto,
                    status = "ok"
                )
            }
        }
        val unusedYahooApi = object : YahooFinanceApi {
            override suspend fun getChart(
                symbol: String,
                interval: String,
                range: String,
                includePrePost: Boolean,
                userAgent: String
            ): YahooChartResponse = throw AssertionError("Yahoo should not be called when Deriv/TwelveData succeed")
        }

        // Case 1: Deriv succeeds -> must return Deriv badge and NOT call TwelveData
        val derivSuccessRepo = MarketDataRepository(
            twelveDataApi = stubTwelveDataApi,
            yahooFinanceApi = unusedYahooApi,
            derivApiClient = object : DerivApiClient() {
                override suspend fun fetchCandles(
                    instrument: TradingInstrument,
                    timeframe: Timeframe,
                    appId: String,
                    apiToken: String
                ): Result<MarketCandlesPayload> = Result.success(
                    MarketCandlesPayload(candles = derivCandles, sourceBadge = "Live Price from: Deriv")
                )
            }
        )
        val derivPayload = derivSuccessRepo.fetchCandles(
            instrument = gold,
            timeframe = Timeframe.M15,
            provider = MarketDataProvider.TWELVEDATA,
            twelveDataApiKey = "demo-td-key",
            derivAppId = "1089",
            preferFreeFeed = false
        ).getOrThrow()
        assertEquals("Live Price from: Deriv", derivPayload.sourceBadge)
        assertFalse(twelveDataCalled)

        // Case 2: Deriv fails -> must fall back to TwelveData and return TwelveData badge
        val derivFailRepo = MarketDataRepository(
            twelveDataApi = stubTwelveDataApi,
            yahooFinanceApi = unusedYahooApi,
            derivApiClient = object : DerivApiClient() {
                override suspend fun fetchCandles(
                    instrument: TradingInstrument,
                    timeframe: Timeframe,
                    appId: String,
                    apiToken: String
                ): Result<MarketCandlesPayload> = Result.failure(IllegalStateException("Deriv down"))
            }
        )
        val tdPayload = derivFailRepo.fetchCandles(
            instrument = gold,
            timeframe = Timeframe.M15,
            provider = MarketDataProvider.DERIV,
            twelveDataApiKey = "demo-td-key",
            derivAppId = "1089",
            preferFreeFeed = false
        ).getOrThrow()
        assertEquals("Live Price from: TwelveData", tdPayload.sourceBadge)
        assertTrue(twelveDataCalled)
    }
}
