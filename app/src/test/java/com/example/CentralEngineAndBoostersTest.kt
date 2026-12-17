package com.example

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.central.CentralDecision
import com.example.central.CentralEngine
import com.example.data.local.AppSettings
import com.example.data.local.BotTradeDatabase
import com.example.data.local.BotTradeRepository
import com.example.data.local.CentralEngineDatabase
import com.example.data.local.CentralEngineRepository
import com.example.data.remote.BotSignalBackendService
import com.example.data.remote.DerivApiClient
import com.example.data.remote.MarketDataRepository
import com.example.data.remote.YahooChartData
import com.example.data.remote.YahooChartResponse
import com.example.data.remote.YahooChartResult
import com.example.data.remote.YahooFinanceApi
import com.example.data.remote.YahooIndicators
import com.example.data.remote.YahooQuote
import com.example.domain.BotBrainContext
import com.example.domain.TechnicalIndicatorEngine
import com.example.model.Candle
import com.example.model.InstrumentCatalog
import com.example.model.MarketDataProvider
import com.example.model.SignalDirection
import com.example.model.Timeframe
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import kotlin.math.max
import kotlin.math.min

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class CentralEngineAndBoostersTest {

    private lateinit var centralDb: CentralEngineDatabase
    private lateinit var botTradeDb: BotTradeDatabase
    private lateinit var centralRepository: CentralEngineRepository
    private val indicatorEngine = TechnicalIndicatorEngine()
    private val gold = InstrumentCatalog.all.first { it.symbol == "XAU/USD" }

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        centralDb = Room.inMemoryDatabaseBuilder(context, CentralEngineDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        botTradeDb = Room.inMemoryDatabaseBuilder(context, BotTradeDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        centralRepository = CentralEngineRepository(centralDb.centralEngineDao())
    }

    @After
    fun tearDown() {
        centralDb.close()
        botTradeDb.close()
    }

    @Test
    fun `four confidence boosters add exact deltas and reach 98 percent when all align`() {
        // 1. Construct candles with:
        //    - Liquidity sweep below prior swing low + bearish origin + strong displacement Order Block
        //    - Last 3 candles with increasing volume & strong bullish closes
        //    - Moderate ATR volatility (stable pulse +5%)
        val baseCandles = mutableListOf<Candle>()
        var bp = 3800.0
        for (i in 0 until 45) {
            val step = if (i % 2 == 0) 1.1 else -0.6
            val open = bp
            val close = bp + step
            baseCandles += Candle(
                datetime = "12:%02d".format(i % 60),
                open = open,
                high = max(open, close) + 0.5,
                low = min(open, close) - 0.5,
                close = close,
                volume = 900.0
            )
            bp = close
        }

        // Sweep bar below prior low that closes back above it
        val priorLow = baseCandles.takeLast(12).minOf { it.low }
        baseCandles += Candle(
            datetime = "12:50",
            open = priorLow + 0.4,
            high = priorLow + 1.1,
            low = priorLow - 1.8, // sweeps liquidity below prior low
            close = priorLow + 0.6, // closes back above priorLow
            volume = 1100.0
        )
        // Bearish origin candle followed by strong bullish displacement Order Block candle
        val obOriginOpen = baseCandles.last().close + 0.2
        val obOriginClose = obOriginOpen - 0.9
        baseCandles += Candle(
            datetime = "12:52",
            open = obOriginOpen,
            high = obOriginOpen + 0.3,
            low = obOriginClose - 0.2,
            close = obOriginClose,
            volume = 1150.0
        )
        // 3 strong bullish momentum candles with strictly increasing volume
        val c1Open = obOriginClose + 0.1
        val c1Close = obOriginOpen + 2.1
        baseCandles += Candle("12:54", c1Open, c1Close + 0.3, c1Open - 0.2, c1Close, 1400.0)
        val c2Open = c1Close
        val c2Close = c2Open + 1.7
        baseCandles += Candle("12:56", c2Open, c2Close + 0.3, c2Open - 0.15, c2Close, 1800.0)
        val c3Open = c2Close
        val c3Close = c3Open + 1.9
        baseCandles += Candle("12:58", c3Open, c3Close + 0.25, c3Open - 0.15, c3Close, 2300.0)

        // Aligned bullish 5m, 15m, and 1h series with healthy RSI (~56, < 60 overbought)
        val alignedBull = mutableListOf<Candle>()
        var ap = 3780.0
        for (i in 0 until 40) {
            val step = if (i % 2 == 0) 1.4 else -0.8
            val open = ap
            val close = ap + step
            alignedBull += Candle(
                datetime = "13:%02d".format(i % 60),
                open = open,
                high = max(open, close) + 0.6,
                low = min(open, close) - 0.5,
                close = close,
                volume = 1200.0
            )
            ap = close
        }
        val mtfMap = mapOf(
            Timeframe.M5 to alignedBull,
            Timeframe.M15 to alignedBull,
            Timeframe.H1 to alignedBull
        )

        val liqEval = indicatorEngine.evaluateInstitutionalLiquidityConfirmation(baseCandles, SignalDirection.BULLISH)
        assertTrue(liqEval.confirmed)
        assertEquals(15, liqEval.delta)

        val tfAlign = indicatorEngine.evaluateTimeframeAlignment5m15m1h(
            direction = SignalDirection.BULLISH,
            primaryTimeframe = Timeframe.M15,
            primaryCandles = baseCandles,
            multiTimeframeCandles = mtfMap
        )
        assertEquals(20, tfAlign.delta)
        assertEquals(3, tfAlign.alignedCount)

        val momEval = indicatorEngine.evaluateMomentumConfirmation3Candles(baseCandles, SignalDirection.BULLISH)
        assertTrue(momEval.confirmed)
        assertEquals(10, momEval.delta)

        val pulseEval = indicatorEngine.evaluateMarketPulseVolatility(baseCandles, 2.2, baseCandles.last().close, gold.category)
        assertEquals(5, pulseEval.delta)

        val result = indicatorEngine.analyze(
            instrument = gold,
            timeframe = Timeframe.M15,
            candles = baseCandles,
            utcHourOverride = 14,
            botContext = BotBrainContext(multiTimeframeCandles = mtfMap)
        )

        assertEquals(SignalDirection.BULLISH, result.direction)
        assertEquals(15, result.confidenceBreakdown.institutionalLiquidityDelta)
        assertEquals(20, result.confidenceBreakdown.timeframeAlignmentDelta)
        assertEquals(10, result.confidenceBreakdown.momentumDelta)
        assertEquals(5, result.confidenceBreakdown.marketPulseDelta)
        assertEquals(98, result.confidencePercent)
        assertEquals(8, result.safetyFilters.size)
        assertEquals(8, result.safetyPassedCount)
    }

    @Test
    fun `conflicting timeframes subtract 10 percent and extreme market pulse subtracts 15 percent`() {
        val bearSeries = (0 until 40).map { i ->
            val p = 3900.0 - i * 1.2
            Candle("10:%02d".format(i), p + 0.3, p + 0.6, p - 1.3, p - 0.9, 1000.0)
        }
        val bullSeries = (0 until 40).map { i ->
            val p = 3800.0 + i * 1.2
            Candle("10:%02d".format(i), p - 0.3, p + 1.3, p - 0.6, p + 0.9, 1000.0)
        }

        val conflict = indicatorEngine.evaluateTimeframeAlignment5m15m1h(
            direction = SignalDirection.BULLISH,
            primaryTimeframe = Timeframe.M15,
            primaryCandles = bullSeries,
            multiTimeframeCandles = mapOf(
                Timeframe.M5 to bearSeries,
                Timeframe.M15 to bullSeries,
                Timeframe.H1 to bullSeries
            )
        )
        assertEquals(-10, conflict.delta)

        val wildCandles = (0 until 20).map { i ->
            val p = 3800.0 + i * 2.0
            Candle("11:%02d".format(i), p, p + 65.0, p - 65.0, p + 1.0, 2000.0)
        }
        val extremePulse = indicatorEngine.evaluateMarketPulseVolatility(
            candles = wildCandles,
            atr14 = 95.0,
            currentPrice = 3840.0,
            category = gold.category
        )
        assertEquals(-15, extremePulse.delta)
    }

    @Test
    fun `sqlite central engine persists candles analyses and evolves 8 filter weights after wins and losses`() = runBlocking {
        // Gentle bullish multi-tf data
        val bullCandles = (0 until 60).map { i ->
            val p = 3800.0 + i * 0.8
            Candle("14:%02d".format(i % 60), p - 0.3, p + 1.1, p - 0.5, p + 0.7, 1000.0 + i * 20.0)
        }
        val stubApi = object : YahooFinanceApi {
            override suspend fun getChart(
                symbol: String,
                interval: String,
                range: String,
                includePrePost: Boolean,
                userAgent: String
            ): YahooChartResponse {
                val closes = bullCandles.map { it.close }
                val baseTs = 1_700_000_000L
                val timestamps = closes.indices.map { baseTs + (it * 3600L) }
                val opens = closes.mapIndexed { idx, c -> if (idx == 0) c - 0.3 else closes[idx - 1] }
                val highs = closes.mapIndexed { idx, c -> max(opens[idx], c) + 0.6 }
                val lows = closes.mapIndexed { idx, c -> min(opens[idx], c) - 0.5 }
                val vols = bullCandles.map { it.volume }
                return YahooChartResponse(
                    chart = YahooChartData(
                        result = listOf(
                            YahooChartResult(
                                timestamp = timestamps,
                                indicators = YahooIndicators(
                                    quote = listOf(
                                        YahooQuote(open = opens, high = highs, low = lows, close = closes, volume = vols)
                                    )
                                )
                            )
                        )
                    )
                )
            }
        }

        val marketRepo = MarketDataRepository(yahooFinanceApi = stubApi)
        val backend = BotSignalBackendService(marketRepo, indicatorEngine)
        val botTradeRepo = BotTradeRepository(botTradeDb.botTradeDao())
        val centralEngine = CentralEngine(
            botSignalBackendService = backend,
            centralRepository = centralRepository,
            derivApiClient = DerivApiClient(),
            botTradeRepository = botTradeRepo,
            indicatorEngine = indicatorEngine
        )

        // Update Security Layer state (Layer 6)
        centralEngine.updateSecurityLayerState(
            faceIdEnrolled = true,
            voiceprintEnrolled = true,
            aes256Active = true,
            isVaultUnlocked = true,
            isVaultConfigured = true,
            flagSecureEnabled = false,
            isDeviceIntegritySafe = true
        )
        assertTrue(centralEngine.snapshot.value.securityStatus.canExecuteLiveTrades)

        // Run Full Live Cycle (Layers 1 -> 2 -> 3)
        val cycleRes = centralEngine.runFullLiveCycle(
            instrument = gold,
            timeframe = Timeframe.M15,
            settings = AppSettings(dataProvider = MarketDataProvider.FREE_LIVE, preferFreeLiveFeed = true),
            allowAutoExecute = false
        )
        assertTrue(cycleRes.isSuccess)
        val pipeline = cycleRes.getOrThrow()
        assertEquals(8, pipeline.signal.safetyFilters.size)
        assertTrue(pipeline.decision == CentralDecision.BUY || pipeline.decision == CentralDecision.WAIT)

        // Verify SQLite cached candles & analysis snapshot persisted
        val cachedM15 = centralRepository.loadCachedCandles(gold.symbol, Timeframe.M15.shortLabel)
        assertTrue(cachedM15.isNotEmpty())
        assertNotNull(centralEngine.snapshot.value.latestSignal)

        // Layer 5 Learning: Win boosts passed filters above 1.00; Loss decays approving filters & boosts catching filters
        val initialWeights = centralRepository.ensureDefaultFilterWeights()
        assertEquals(8, initialWeights.size)
        assertTrue(initialWeights.all { it.weight == 1.0 })

        val winEvolved = centralEngine.recordTradeOutcomeAndLearn(
            isWin = true,
            symbol = gold.symbol,
            filterResults = pipeline.signal.safetyFilters,
            pnlUsd = 18.5
        )
        val filter1AfterWin = winEvolved.first { it.filterId == 1 }
        assertTrue(filter1AfterWin.weight > 1.0)
        assertEquals(1, filter1AfterWin.winsCount)

        // Simulate a loss where filter #4 caught/failed while filter #1 passed
        val mixedFilters = pipeline.signal.safetyFilters.map { f ->
            if (f.id == 4) f.copy(passed = false) else f.copy(passed = true)
        }
        val lossEvolved = centralEngine.recordTradeOutcomeAndLearn(
            isWin = false,
            symbol = gold.symbol,
            filterResults = mixedFilters,
            pnlUsd = -8.0
        )
        assertTrue(lossEvolved.first { it.filterId == 1 }.weight < filter1AfterWin.weight)
        assertTrue(lossEvolved.first { it.filterId == 4 }.weight > 1.0)

        // Security lock prevents live execution even if auto-execution enabled
        centralEngine.updateSecurityLayerState(
            faceIdEnrolled = true,
            voiceprintEnrolled = false,
            aes256Active = true,
            isVaultUnlocked = false,
            isVaultConfigured = true,
            flagSecureEnabled = true,
            isDeviceIntegritySafe = true
        )
        assertFalse(centralEngine.snapshot.value.securityStatus.canExecuteLiveTrades)
        val blockedExec = centralEngine.executeDecisionOnDeriv(
            decision = CentralDecision.BUY,
            signal = pipeline.signal,
            settings = AppSettings(derivApiToken = "dummy-token")
        )
        assertFalse(blockedExec.executed)
        assertTrue(blockedExec.statusArabic.contains("طبقة الأمان"))
    }
}
