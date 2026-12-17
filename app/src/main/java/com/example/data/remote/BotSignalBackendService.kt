package com.example.data.remote

import com.example.domain.BotBrainContext
import com.example.domain.TechnicalIndicatorEngine
import com.example.model.Candle
import com.example.model.MarketDataProvider
import com.example.model.SignalResult
import com.example.model.Timeframe
import com.example.model.TradingInstrument
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.max
import kotlin.math.min

data class BackendSignalAnalysis(
    val signal: SignalResult,
    val candles: List<Candle>,
    val reversalWarningsCount: Int = 0,
    val brokerReferencePrice: Double? = null,
    val multiTimeframeCandles: Map<Timeframe, List<Candle>> = emptyMap()
)

/**
 * Backend signal orchestration service executing the full expert analysis pipeline
 * under the hood (primary candles + 1D whale bias + multi-timeframe alignment + 8 weighted filters).
 */
class BotSignalBackendService(
    private val marketDataRepository: MarketDataRepository,
    private val indicatorEngine: TechnicalIndicatorEngine
) {
    private data class CachedTimeframeCandles(
        val fetchedAtMs: Long,
        val candles: List<Candle>
    )

    private data class BotWeightState(
        val weight: Double = 1.0,
        val wins: Int = 0,
        val losses: Int = 0
    ) {
        val isPunished: Boolean
            get() = weight < 0.5 || (losses >= 3 && wins == 0)
    }

    private val multiTfCache = ConcurrentHashMap<String, CachedTimeframeCandles>()
    private val botWeights = ConcurrentHashMap<String, BotWeightState>()

    suspend fun analyzeLiveSignal(
        instrument: TradingInstrument,
        timeframe: Timeframe,
        provider: MarketDataProvider,
        twelveDataApiKey: String,
        derivAppId: String,
        derivApiToken: String,
        preferFreeFeed: Boolean,
        targetRiskReward: Double,
        atrStopMultiplier: Double,
        filterWeights: Map<Int, Double> = emptyMap()
    ): Result<BackendSignalAnalysis> = withContext(Dispatchers.IO) {
        val primaryResult = marketDataRepository.fetchCandles(
            instrument = instrument,
            timeframe = timeframe,
            provider = provider,
            twelveDataApiKey = twelveDataApiKey,
            derivAppId = derivAppId,
            derivApiToken = derivApiToken,
            preferFreeFeed = preferFreeFeed
        )

        val payload = primaryResult.getOrElse { err ->
            return@withContext Result.failure(err)
        }

        // Cache primary candles immediately for matching multi-TF bucket
        multiTfCache["${instrument.symbol}_${timeframe.shortLabel}"] = CachedTimeframeCandles(
            fetchedAtMs = System.currentTimeMillis(),
            candles = payload.candles
        )

        // Fetch 1D whale bias + multi-dimensional timeframe context silently in background
        val multiTfMap = fetchMultiTimeframeContextSafely(
            instrument = instrument,
            primaryTimeframe = timeframe,
            primaryCandles = payload.candles,
            provider = provider,
            derivAppId = derivAppId,
            derivApiToken = derivApiToken
        )

        val weightState = botWeights[instrument.symbol] ?: BotWeightState()
        val botContext = BotBrainContext(
            dailyCandles = multiTfMap[Timeframe.D1].orEmpty(),
            multiTimeframeCandles = multiTfMap,
            botWeight = weightState.weight,
            isBotPunished = weightState.isPunished,
            filterWeights = filterWeights
        )

        val analysis = withContext(Dispatchers.Default) {
            val signal = indicatorEngine.analyze(
                instrument = instrument,
                timeframe = timeframe,
                candles = payload.candles,
                sourceBadge = payload.sourceBadge,
                targetRiskReward = targetRiskReward,
                atrStopMultiplier = atrStopMultiplier,
                botContext = botContext
            )
            val reversalWarnings = indicatorEngine.checkReversalWarning(
                candles = payload.candles,
                direction = signal.direction
            )
            BackendSignalAnalysis(
                signal = signal,
                candles = payload.candles,
                reversalWarningsCount = reversalWarnings,
                brokerReferencePrice = payload.brokerReferencePrice,
                multiTimeframeCandles = multiTfMap
            )
        }

        Result.success(analysis)
    }

    suspend fun analyzeManualSignal(
        instrument: TradingInstrument,
        timeframe: Timeframe,
        manualPrice: Double,
        optionalHigh: Double?,
        optionalLow: Double?,
        optionalPrevClose: Double?,
        baseCandles: List<Candle>,
        provider: MarketDataProvider,
        derivAppId: String,
        derivApiToken: String,
        targetRiskReward: Double,
        atrStopMultiplier: Double,
        filterWeights: Map<Int, Double> = emptyMap()
    ): BackendSignalAnalysis = withContext(Dispatchers.IO) {
        val multiTfMap = if (baseCandles.size >= 30) {
            fetchMultiTimeframeContextSafely(
                instrument = instrument,
                primaryTimeframe = timeframe,
                primaryCandles = baseCandles,
                provider = provider,
                derivAppId = derivAppId,
                derivApiToken = derivApiToken
            )
        } else {
            emptyMap()
        }

        val weightState = botWeights[instrument.symbol] ?: BotWeightState()
        val botContext = BotBrainContext(
            dailyCandles = multiTfMap[Timeframe.D1].orEmpty(),
            multiTimeframeCandles = multiTfMap,
            botWeight = weightState.weight,
            isBotPunished = weightState.isPunished,
            filterWeights = filterWeights
        )

        withContext(Dispatchers.Default) {
            val result = indicatorEngine.analyzeManualPrice(
                instrument = instrument,
                timeframe = timeframe,
                manualPrice = manualPrice,
                optionalHigh = optionalHigh,
                optionalLow = optionalLow,
                optionalPrevClose = optionalPrevClose,
                baseCandles = baseCandles,
                targetRiskReward = targetRiskReward,
                atrStopMultiplier = atrStopMultiplier,
                botContext = botContext
            )
            val displayCandles = if (baseCandles.size >= 30) {
                baseCandles.dropLast(1) + baseCandles.last().copy(close = manualPrice)
            } else {
                emptyList()
            }
            BackendSignalAnalysis(
                signal = result,
                candles = displayCandles,
                reversalWarningsCount = 0,
                multiTimeframeCandles = multiTfMap
            )
        }
    }

    fun recordTradeOutcome(symbol: String, isWin: Boolean) {
        botWeights.compute(symbol) { _, existing ->
            val cur = existing ?: BotWeightState()
            if (isWin) {
                cur.copy(
                    weight = min(2.0, cur.weight + 0.1),
                    wins = cur.wins + 1
                )
            } else {
                cur.copy(
                    weight = max(0.3, cur.weight - 0.2),
                    losses = cur.losses + 1
                )
            }
        }
    }

    private suspend fun fetchMultiTimeframeContextSafely(
        instrument: TradingInstrument,
        primaryTimeframe: Timeframe,
        primaryCandles: List<Candle>,
        provider: MarketDataProvider,
        derivAppId: String,
        derivApiToken: String
    ): Map<Timeframe, List<Candle>> {
        val targetTfs = listOf(Timeframe.M5, Timeframe.M15, Timeframe.H1, Timeframe.H4, Timeframe.D1)
        val now = System.currentTimeMillis()
        val resultMap = LinkedHashMap<Timeframe, List<Candle>>()
        val missingTfs = ArrayList<Timeframe>()

        for (tf in targetTfs) {
            if (tf == primaryTimeframe) {
                resultMap[tf] = primaryCandles
            } else {
                val cached = multiTfCache["${instrument.symbol}_${tf.shortLabel}"]
                if (cached != null && (now - cached.fetchedAtMs) < CONTEXT_CACHE_TTL_MS) {
                    resultMap[tf] = cached.candles
                } else {
                    missingTfs.add(tf)
                }
            }
        }

        if (missingTfs.isEmpty()) return resultMap

        // Bound multi-timeframe background enrichment so primary signal remains instantaneous
        val fetched = withTimeoutOrNull(3_500L) {
            coroutineScope {
                missingTfs.map { tf ->
                    async {
                        try {
                            // Use free feed for background MTF when TwelveData is selected to protect API rate credits
                            val useFree = (provider == MarketDataProvider.FREE_LIVE)
                            val res = marketDataRepository.fetchCandles(
                                instrument = instrument,
                                timeframe = tf,
                                provider = provider,
                                twelveDataApiKey = "",
                                derivAppId = derivAppId,
                                derivApiToken = derivApiToken,
                                preferFreeFeed = useFree
                            )
                            val candles = res.getOrNull()?.candles
                            if (!candles.isNullOrEmpty()) {
                                multiTfCache["${instrument.symbol}_${tf.shortLabel}"] =
                                    CachedTimeframeCandles(System.currentTimeMillis(), candles)
                                tf to candles
                            } else {
                                null
                            }
                        } catch (ce: CancellationException) {
                            throw ce
                        } catch (_: Exception) {
                            null
                        }
                    }
                }.awaitAll().filterNotNull()
            }
        }.orEmpty()

        fetched.forEach { (tf, candles) ->
            resultMap[tf] = candles
        }
        return resultMap
    }

    private companion object {
        const val CONTEXT_CACHE_TTL_MS = 45_000L
    }
}
