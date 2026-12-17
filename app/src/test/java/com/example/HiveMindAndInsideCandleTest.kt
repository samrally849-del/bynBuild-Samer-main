package com.example

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.central.CentralDecision
import com.example.central.CentralEngine
import com.example.central.HiveAgentId
import com.example.central.HiveAgentVote
import com.example.central.HiveVote
import com.example.data.audio.BeastVoiceCommand
import com.example.data.audio.parseBeastVoiceCommand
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
import com.example.domain.BrutalHonestyEngine
import com.example.domain.HiveMindEngine
import com.example.domain.InsideCandleEngine
import com.example.domain.RobotEmotionState
import com.example.domain.TechnicalIndicatorEngine
import com.example.model.Candle
import com.example.model.CandlePressure
import com.example.model.CandleTimeMomentum
import com.example.model.InsideCandleAnalysis
import com.example.model.InstrumentCatalog
import com.example.model.MarketDataProvider
import com.example.model.MarketSentimentLevel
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
class HiveMindAndInsideCandleTest {

    private lateinit var centralDb: CentralEngineDatabase
    private lateinit var botTradeDb: BotTradeDatabase
    private lateinit var centralRepository: CentralEngineRepository
    private val indicatorEngine = TechnicalIndicatorEngine()
    private val hiveMindEngine = HiveMindEngine(indicatorEngine)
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

    private fun buildPrior20Candles(volume: Double = 1000.0): List<Candle> {
        return (0 until 20).map { i ->
            val base = 3800.0 + i * 0.5
            Candle(
                datetime = "12:%02d".format(i),
                open = base,
                high = base + 1.5,
                low = base - 1.0,
                close = base + 0.8,
                volume = volume
            )
        }
    }

    @Test
    fun `inside candle detects buying pressure when lower wick exceeds 60 percent and whale volume above 2x`() {
        val prior = buildPrior20Candles(volume = 1000.0)
        // Total range = 10.0 (low 3810 -> high 3820). Lower wick = 7.0 (70% > 60%), body = 2.5 (25%), upper = 0.5 (5%).
        // Volume = 2500.0 (2.5x > 2.0x avg20 = Whale Activity)
        // Fast formation (elapsed 180s on H1 = 0.05 <= 0.40) + buying pressure -> STRONG_MOMENTUM -> BULLISH prediction
        val buyingHammer = Candle(
            datetime = "12:25",
            open = 3817.0,
            high = 3820.0,
            low = 3810.0,
            close = 3819.5,
            volume = 2500.0
        )

        val analysis = InsideCandleEngine.analyze(
            candles = prior + buyingHammer,
            timeframe = Timeframe.H1,
            elapsedSecondsOverride = 180.0
        )

        assertEquals(70.0, analysis.lowerWickPercent, 0.2)
        assertEquals(25.0, analysis.bodyPercent, 0.2)
        assertEquals(5.0, analysis.upperWickPercent, 0.2)
        assertEquals(CandlePressure.BUYING_PRESSURE, analysis.pressure)
        assertTrue(analysis.volumeRatio > 2.0)
        assertTrue(analysis.isWhaleActivity)
        assertEquals(CandleTimeMomentum.STRONG_MOMENTUM, analysis.timeMomentum)
        assertEquals(SignalDirection.BULLISH, analysis.nextCandlePrediction)
        assertTrue("Expected candleScore > 80 but was ${analysis.candleScore}", analysis.candleScore > 80)
        assertTrue(analysis.passesCandleControlGate)
    }

    @Test
    fun `inside candle detects selling pressure above 60 percent upper wick and bearish prediction on weak momentum`() {
        val prior = buildPrior20Candles(volume = 1000.0)
        // Total range = 10.0 (3810..3820). Upper wick = 7.5 (75% > 60%), body = 1.8 (18%), lower = 0.7 (7%).
        // Slow formation (3000s / 3600s = 0.83) -> INDECISION / WEAK_MOMENTUM + High volume (2.2x) -> BEARISH
        val shootingStar = Candle(
            datetime = "12:30",
            open = 3812.5,
            high = 3820.0,
            low = 3810.0,
            close = 3810.7,
            volume = 2200.0
        )

        val analysis = InsideCandleEngine.analyze(
            candles = prior + shootingStar,
            timeframe = Timeframe.H1,
            elapsedSecondsOverride = 3000.0
        )

        assertEquals(75.0, analysis.upperWickPercent, 0.2)
        assertEquals(CandlePressure.SELLING_PRESSURE, analysis.pressure)
        assertEquals(CandleTimeMomentum.INDECISION, analysis.timeMomentum)
        assertEquals(SignalDirection.BEARISH, analysis.nextCandlePrediction)
    }

    @Test
    fun `inside candle blocks trade when candle score is 80 or below`() {
        val prior = buildPrior20Candles(volume = 1200.0)
        // Small indecisive candle, low volume, slow time -> low candleScore <= 80
        val weakIndecision = Candle(
            datetime = "12:35",
            open = 3810.0,
            high = 3812.5,
            low = 3808.5,
            close = 3810.4,
            volume = 650.0
        )

        val analysis = InsideCandleEngine.analyze(
            candles = prior + weakIndecision,
            timeframe = Timeframe.H1,
            elapsedSecondsOverride = 3200.0
        )

        assertEquals(CandleTimeMomentum.INDECISION, analysis.timeMomentum)
        assertFalse(analysis.isWhaleActivity)
        assertTrue("Expected score <= 80, got ${analysis.candleScore}", analysis.candleScore <= 80)
        assertFalse(analysis.passesCandleControlGate)
    }

    @Test
    fun `hive mind voting rules produce 98 percent on 8_10, 75 percent WAIT on 6_10, WAIT on conflict, and WAIT when candleScore le 80`() {
        val allAgents = HiveAgentId.entries
        val strongInsideCandle = InsideCandleAnalysis(
            candleScore = 92,
            passesCandleControlGate = true
        )
        val weakInsideCandle = InsideCandleAnalysis(
            candleScore = 62,
            passesCandleControlGate = false
        )

        // 1. 8/10 BUY + 2 WAIT with Candle Score 92 (> 80) -> BUY 98%
        val eightBuyVotes = allAgents.mapIndexed { idx, id ->
            HiveAgentVote(
                agent = id,
                vote = if (idx < 8) HiveVote.BUY else HiveVote.WAIT,
                reasonArabic = "اختبار"
            )
        }
        val consensus8 = hiveMindEngine.resolveConsensusFromVotes(
            symbol = "XAU/USD",
            votes = eightBuyVotes,
            insideCandle = strongInsideCandle
        )
        assertEquals(CentralDecision.BUY, consensus8.decision)
        assertEquals(98, consensus8.confidencePercent)
        assertFalse(consensus8.hasConflict)
        assertFalse(consensus8.candleGateBlocked)

        // 2. 6/10 SELL + 4 WAIT -> confidence = 75%, decision = WAIT
        val sixSellVotes = allAgents.mapIndexed { idx, id ->
            HiveAgentVote(
                agent = id,
                vote = if (idx < 6) HiveVote.SELL else HiveVote.WAIT,
                reasonArabic = "اختبار"
            )
        }
        val consensus6 = hiveMindEngine.resolveConsensusFromVotes(
            symbol = "XAU/USD",
            votes = sixSellVotes,
            insideCandle = strongInsideCandle
        )
        assertEquals(CentralDecision.WAIT, consensus6.decision)
        assertEquals(75, consensus6.confidencePercent)
        assertFalse(consensus6.hasConflict)

        // 3. Conflict (6 BUY + 3 SELL + 1 WAIT) -> hasConflict = true, decision = WAIT
        val conflictVotes = allAgents.mapIndexed { idx, id ->
            val v = when {
                idx < 6 -> HiveVote.BUY
                idx < 9 -> HiveVote.SELL
                else -> HiveVote.WAIT
            }
            HiveAgentVote(agent = id, vote = v, reasonArabic = "تعارض")
        }
        val conflictReport = hiveMindEngine.resolveConsensusFromVotes(
            symbol = "XAU/USD",
            votes = conflictVotes,
            insideCandle = strongInsideCandle
        )
        assertTrue(conflictReport.hasConflict)
        assertEquals(CentralDecision.WAIT, conflictReport.decision)

        // 4. 8/10 BUY but Candle Score <= 80 -> candleGateBlocked = true, decision = WAIT
        val candleBlockedReport = hiveMindEngine.resolveConsensusFromVotes(
            symbol = "XAU/USD",
            votes = eightBuyVotes,
            insideCandle = weakInsideCandle
        )
        assertTrue(candleBlockedReport.candleGateBlocked)
        assertEquals(CentralDecision.WAIT, candleBlockedReport.decision)
    }

    @Test
    fun `central engine persists hive mind decision to sqlite v2 and blocks deriv execution on low candle score`() = runBlocking {
        val candles = (0 until 50).map { i ->
            val p = 3800.0 + i * 0.6
            Candle("14:%02d".format(i % 60), p - 0.1, p + 1.2, p - 1.1, p + 0.15, 1000.0)
        }
        val stubApi = object : YahooFinanceApi {
            override suspend fun getChart(
                symbol: String,
                interval: String,
                range: String,
                includePrePost: Boolean,
                userAgent: String
            ): YahooChartResponse {
                val baseTs = 1_700_000_000L
                val timestamps = candles.indices.map { baseTs + (it * 3600L) }
                return YahooChartResponse(
                    chart = YahooChartData(
                        result = listOf(
                            YahooChartResult(
                                timestamp = timestamps,
                                indicators = YahooIndicators(
                                    quote = listOf(
                                        YahooQuote(
                                            open = candles.map { it.open },
                                            high = candles.map { max(it.open, it.close) + 1.1 },
                                            low = candles.map { min(it.open, it.close) - 1.1 },
                                            close = candles.map { it.close },
                                            volume = candles.map { it.volume }
                                        )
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

        val cycle = centralEngine.runFullLiveCycle(
            instrument = gold,
            timeframe = Timeframe.H1,
            settings = AppSettings(dataProvider = MarketDataProvider.FREE_LIVE, preferFreeLiveFeed = true),
            allowAutoExecute = true,
            elapsedSecondsOverride = 3100.0 // slow indecisive candle -> score <= 80
        ).getOrThrow()

        assertNotNull(cycle.hiveMindReport)
        assertNotNull(cycle.insideCandleAnalysis)
        assertEquals(10, cycle.hiveMindReport!!.votes.size)
        assertEquals(CentralDecision.WAIT, cycle.decision)
        assertEquals(SignalDirection.NEUTRAL, cycle.signal.direction)

        // Verify Room v2 HiveMindDecisionEntity persistence
        val recentDecisions = centralRepository.getRecentHiveMindDecisionsOnce(5)
        assertTrue(recentDecisions.isNotEmpty())
        assertEquals("XAU/USD", recentDecisions.first().symbol)

        // BrutalHonestyEngine must also oppose trade when candle score <= 80 or HiveMind is WAIT
        val honestVerdict = BrutalHonestyEngine.evaluateTradeDecision(
            signal = cycle.signal,
            requestedDirection = SignalDirection.BULLISH,
            sentiment = MarketSentimentLevel.EXPLOSIVE
        )
        assertFalse(honestVerdict.isApproved)
        assertEquals(RobotEmotionState.ANGRY_RED, honestVerdict.emotion)
    }

    @Test
    fun `voice command parser recognizes hive mind and inside candle queries in arabic and english`() {
        assertEquals(BeastVoiceCommand.QueryHiveMind, parseBeastVoiceCommand("ما هو قرار العقل الجمعي؟"))
        assertEquals(BeastVoiceCommand.QueryHiveMind, parseBeastVoiceCommand("Hive Mind status"))
        assertEquals(BeastVoiceCommand.QueryInsideCandle, parseBeastVoiceCommand("اعطيني تشريح الشمعة"))
        assertEquals(BeastVoiceCommand.QueryInsideCandle, parseBeastVoiceCommand("Inside candle score"))
    }
}
