package com.example.data.remote

import com.example.model.Candle
import com.example.model.CurrencyStrengthDashboard
import com.example.model.CurrencyStrengthItem
import com.example.model.MarketDataProvider
import com.example.model.SmartPairOpportunity
import com.example.model.Timeframe
import com.example.model.TradingInstrument
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.HttpException
import retrofit2.Retrofit
import retrofit2.converter.moshi.MoshiConverterFactory
import java.io.IOException
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import java.util.concurrent.TimeUnit
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

data class MarketCandlesPayload(
    val candles: List<Candle>,
    val sourceBadge: String,
    val brokerReferencePrice: Double? = null
)

class MarketDataRepository(
    private val twelveDataApi: TwelveDataApi = createTwelveDataApi(),
    private val yahooFinanceApi: YahooFinanceApi = createYahooFinanceApi(),
    private val derivApiClient: DerivApiClient = DerivApiClient()
) {
    /**
     * Priority cascade for broker-accurate spot pricing:
     * 1) Deriv WebSocket (closest to MT5 broker pricing) -> badge "Live Price from: Deriv"
     * 2) TwelveData REST API (when Deriv fails & key provided) -> badge "Live Price from: TwelveData"
     * 3) Free Live feed fallback (only when both broker sources fail or preferFreeFeed = true)
     */
    suspend fun fetchCandles(
        instrument: TradingInstrument,
        timeframe: Timeframe,
        provider: MarketDataProvider = MarketDataProvider.DERIV,
        twelveDataApiKey: String = "",
        derivAppId: String = "",
        derivApiToken: String = "",
        preferFreeFeed: Boolean = false
    ): Result<MarketCandlesPayload> {
        if (preferFreeFeed) {
            return fetchFromYahooLive(instrument, timeframe)
        }

        val trimmedTdKey = twelveDataApiKey.trim()
        val effectiveDerivAppId = derivAppId.trim().ifEmpty { "1089" }

        // 1. Always try Deriv first for highest MT5-matching spot accuracy
        val derivResult = derivApiClient.fetchCandles(
            instrument = instrument,
            timeframe = timeframe,
            appId = effectiveDerivAppId,
            apiToken = derivApiToken
        )
        if (derivResult.isSuccess) {
            return derivResult
        }

        // 2. If Deriv fails, try TwelveData next
        if (trimmedTdKey.isNotEmpty()) {
            val tdResult = fetchFromTwelveData(instrument, timeframe, trimmedTdKey)
            if (tdResult.isSuccess) {
                return tdResult
            }
            if (provider == MarketDataProvider.TWELVEDATA) {
                return tdResult
            }
        }

        // 3. Fallback to Free Live feed with optional spot reference check if available
        val yahooRes = fetchFromYahooLive(instrument, timeframe)
        if (yahooRes.isSuccess) {
            val payload = yahooRes.getOrThrow()
            val spotRef = derivApiClient.fetchLatestSpotClose(
                instrument = instrument,
                appId = effectiveDerivAppId,
                apiToken = derivApiToken
            )
            return Result.success(payload.copy(brokerReferencePrice = spotRef))
        }

        return derivResult.exceptionOrNull()?.let { Result.failure(it) } ?: yahooRes
    }

    suspend fun testDerivConnection(appId: String, apiToken: String): Result<String> {
        return derivApiClient.testConnection(appId = appId, apiToken = apiToken)
    }

    /**
     * Fetches live 48-hour 1H curves across the 7 USD major pairs to compute:
     * 1) Ranked 8 currencies (JPY, CHF, CAD, USD, GBP, EUR, NZD, AUD)
     * 2) 48H Strength Flow history lines
     * 3) Smart Pairs combining strongest vs weakest currencies with trend agreement
     */
    suspend fun fetchCurrencyStrengthDashboard(): Result<CurrencyStrengthDashboard> = coroutineScope {
        val pairs = listOf(
            "EUR" to ("EURUSD=X" to true),
            "GBP" to ("GBPUSD=X" to true),
            "JPY" to ("USDJPY=X" to false),
            "CHF" to ("USDCHF=X" to false),
            "CAD" to ("USDCAD=X" to false),
            "AUD" to ("AUDUSD=X" to true),
            "NZD" to ("NZDUSD=X" to true)
        )

        val arabicNames = mapOf(
            "USD" to "الدولار الأمريكي",
            "EUR" to "اليورو الأوروبي",
            "GBP" to "الجنيه الإسترليني",
            "JPY" to "الين الياباني",
            "CHF" to "الفرنك السويسري",
            "CAD" to "الدولار الكندي",
            "AUD" to "الدولار الأسترالي",
            "NZD" to "الدولار النيوزيلندي"
        )

        try {
            val deferred = pairs.map { (currency, info) ->
                async {
                    val (yahooTicker, isBaseCurrency) = info
                    val resp = yahooFinanceApi.getChart(
                        symbol = yahooTicker,
                        interval = "1h",
                        range = "5d"
                    )
                    val closes = resp.chart?.result?.firstOrNull()
                        ?.indicators?.quote?.firstOrNull()
                        ?.close?.filterNotNull().orEmpty()
                    if (closes.size >= 12) {
                        val window = closes.takeLast(min(48, closes.size))
                        val base = window.first().coerceAtLeast(1e-8)
                        val seriesPct = window.map { close ->
                            val raw = ((close - base) / base) * 100.0
                            if (isBaseCurrency) raw else -raw
                        }
                        currency to seriesPct
                    } else {
                        null
                    }
                }
            }

            val results = deferred.awaitAll().filterNotNull()
            if (results.size < 4) {
                return@coroutineScope Result.failure(IllegalStateException("تعذر حساب قوة العملات حالياً."))
            }

            val minLen = results.minOf { it.second.size }
            val trimmed = results.associate { (ccy, series) -> ccy to series.takeLast(minLen) }

            // Compute USD series as inverse mean across all other currencies at each hour
            val usdSeries = (0 until minLen).map { t ->
                val meanOther = trimmed.values.map { it[t] }.average()
                -meanOther
            }

            // Re-center every currency relative to the basket at each bar
            val basketSeries = mutableMapOf("USD" to usdSeries)
            trimmed.forEach { (ccy, series) ->
                basketSeries[ccy] = series.indices.map { t -> series[t] + usdSeries[t] }
            }

            // Current % change over last 24h (or available window)
            val lookback = min(24, minLen - 1).coerceAtLeast(1)
            val currentScores = basketSeries.mapValues { (_, series) ->
                series.last() - series[series.size - 1 - lookback]
            }

            val maxAbs = max(currentScores.values.maxOfOrNull { abs(it) } ?: 0.5, 0.15)
            val ranked = currentScores.entries
                .sortedByDescending { it.value }
                .map { (code, pct) ->
                    CurrencyStrengthItem(
                        currency = code,
                        arabicName = arabicNames[code] ?: code,
                        percentChange = pct,
                        normalizedScore = (pct / maxAbs).coerceIn(-1.0, 1.0),
                        historySeries = basketSeries[code].orEmpty()
                    )
                }

            // Smart Pairs: pair strongest currencies with weakest currencies
            val tradablePairs = setOf(
                "EUR/USD", "GBP/USD", "USD/JPY", "USD/CHF", "USD/CAD", "AUD/USD", "NZD/USD",
                "EUR/JPY", "GBP/JPY", "EUR/GBP", "AUD/JPY", "CHF/JPY", "EUR/AUD", "EUR/CHF",
                "GBP/AUD", "GBP/CAD", "AUD/CHF", "NZD/JPY", "CAD/JPY"
            )

            val smartPairs = buildList<SmartPairOpportunity> {
                val topStrong = ranked.take(3)
                val topWeak = ranked.reversed().take(3)
                for (strong in topStrong) {
                    for (weak in topWeak) {
                        if (strong.currency == weak.currency) continue
                        val direct = "${strong.currency}/${weak.currency}"
                        val inverse = "${weak.currency}/${strong.currency}"
                        val chosenSymbol = when {
                            direct in tradablePairs -> direct
                            inverse in tradablePairs -> inverse
                            else -> null
                        } ?: continue

                        if (any { it.pairSymbol == chosenSymbol }) continue

                        val gap = abs(strong.percentChange - weak.percentChange)
                        // Check momentum agreement in the last 3 hours of flow
                        val sHist = strong.historySeries
                        val wHist = weak.historySeries
                        val recentStrongRising = sHist.size >= 4 && sHist.last() > sHist[sHist.size - 4]
                        val recentWeakFalling = wHist.size >= 4 && wHist.last() < wHist[wHist.size - 4]
                        val aiAgrees = recentStrongRising && recentWeakFalling && gap >= 0.25

                        add(
                            SmartPairOpportunity(
                                pairSymbol = chosenSymbol,
                                summaryArabic = "${strong.currency} قوي / ${weak.currency} ضعيف • فارق ${
                                    String.format(Locale.US, "%.2f%%", gap)
                                }",
                                gapPercent = gap,
                                aiAgrees = aiAgrees
                            )
                        )
                    }
                }
            }.sortedByDescending { it.gapPercent }.take(4)

            Result.success(CurrencyStrengthDashboard(ranking = ranked, smartPairs = smartPairs))
        } catch (e: Exception) {
            Result.failure(IllegalStateException("تعذر جلب بيانات قوة العملات الحية."))
        }
    }

    private fun resolveTwelveDataSymbol(symbol: String): String {
        return when (symbol.uppercase(Locale.US)) {
            "US30" -> "DJI"
            "NAS100" -> "IXIC"
            "SPX500" -> "SPX"
            else -> symbol
        }
    }

    private suspend fun fetchFromTwelveData(
        instrument: TradingInstrument,
        timeframe: Timeframe,
        apiKey: String
    ): Result<MarketCandlesPayload> {
        return try {
            val response = twelveDataApi.getTimeSeries(
                symbol = resolveTwelveDataSymbol(instrument.symbol),
                interval = timeframe.twelveDataInterval,
                outputSize = 200,
                order = "asc",
                apiKey = apiKey
            )
            if (response.status == "error" || response.values.isNullOrEmpty()) {
                val msg = mapTwelveDataError(response.code, response.message)
                Result.failure(IllegalStateException(msg))
            } else {
                val candles = response.values.mapNotNull { dto ->
                    val open = dto.open?.toDoubleOrNull() ?: return@mapNotNull null
                    val high = dto.high?.toDoubleOrNull() ?: return@mapNotNull null
                    val low = dto.low?.toDoubleOrNull() ?: return@mapNotNull null
                    val close = dto.close?.toDoubleOrNull() ?: return@mapNotNull null
                    val volume = dto.volume?.toDoubleOrNull() ?: 0.0
                    Candle(
                        datetime = dto.datetime.orEmpty(),
                        open = open,
                        high = high,
                        low = low,
                        close = close,
                        volume = volume
                    )
                }
                if (candles.size < 30) {
                    Result.failure(
                        IllegalStateException(
                            "بيانات الشموع المتاحة على هذا الفريم (${candles.size} شمعة) غير كافية للتحليل."
                        )
                    )
                } else {
                    Result.success(MarketCandlesPayload(candles = candles, sourceBadge = "Live Price from: TwelveData"))
                }
            }
        } catch (e: HttpException) {
            Result.failure(
                IllegalStateException("خطأ من خادم TwelveData (${e.code()}): تحقق من المفتاح أو الخطة.")
            )
        } catch (e: IOException) {
            Result.failure(
                IllegalStateException("تعذر الاتصال بالإنترنت أو بخادم TwelveData. تأكد من اتصالك وأعد المحاولة.")
            )
        } catch (e: Exception) {
            Result.failure(
                IllegalStateException(e.localizedMessage ?: "حدث خطأ غير متوقع أثناء جلب الأسعار.")
            )
        }
    }

    private suspend fun fetchFromYahooLive(
        instrument: TradingInstrument,
        timeframe: Timeframe
    ): Result<MarketCandlesPayload> {
        val (yahooInterval, yahooRange, resampleFactor) = when (timeframe) {
            Timeframe.M1 -> Triple("1m", "1d", 1)
            Timeframe.M5 -> Triple("5m", "5d", 1)
            Timeframe.M15 -> Triple("15m", "5d", 1)
            Timeframe.M30 -> Triple("30m", "1mo", 1)
            Timeframe.M45 -> Triple("15m", "1mo", 3)
            Timeframe.H1 -> Triple("1h", "1mo", 1)
            Timeframe.H2 -> Triple("1h", "2mo", 2)
            Timeframe.H4 -> Triple("1h", "3mo", 4)
            Timeframe.H8 -> Triple("1h", "6mo", 8)
            Timeframe.D1 -> Triple("1d", "1y", 1)
            Timeframe.W1 -> Triple("1wk", "5y", 1)
            Timeframe.MN1 -> Triple("1mo", "max", 1)
        }

        return try {
            val response = yahooFinanceApi.getChart(
                symbol = instrument.yahooSymbol,
                interval = yahooInterval,
                range = yahooRange
            )
            val result = response.chart?.result?.firstOrNull()
            val error = response.chart?.error
            if (result == null) {
                return Result.failure(
                    IllegalStateException(
                        error?.description ?: "تعذر جلب البيانات المباشرة لرمز ${instrument.symbol}."
                    )
                )
            }
            val timestamps = result.timestamp.orEmpty()
            val quote = result.indicators?.quote?.firstOrNull()
                ?: return Result.failure(IllegalStateException("بيانات الأسعار فارغة حالياً."))

            val opens = quote.open.orEmpty()
            val highs = quote.high.orEmpty()
            val lows = quote.low.orEmpty()
            val closes = quote.close.orEmpty()
            val volumes = quote.volume.orEmpty()

            val sdf = SimpleDateFormat("HH:mm", Locale.US).apply {
                timeZone = TimeZone.getDefault()
            }
            val dateSdf = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply {
                timeZone = TimeZone.getDefault()
            }

            val rawCandles = ArrayList<Candle>(timestamps.size)
            for (i in timestamps.indices) {
                val o = opens.getOrNull(i) ?: continue
                val h = highs.getOrNull(i) ?: continue
                val l = lows.getOrNull(i) ?: continue
                val c = closes.getOrNull(i) ?: continue
                val v = volumes.getOrNull(i) ?: 0.0
                val dt = Date(timestamps[i] * 1000L)
                val label = if (timeframe in listOf(Timeframe.D1, Timeframe.W1, Timeframe.MN1)) {
                    dateSdf.format(dt)
                } else {
                    sdf.format(dt)
                }
                rawCandles.add(Candle(datetime = label, open = o, high = h, low = l, close = c, volume = v))
            }

            val candles = if (resampleFactor > 1) {
                rawCandles.chunked(resampleFactor).map { group ->
                    var high = Double.MIN_VALUE
                    var low = Double.MAX_VALUE
                    var vol = 0.0
                    group.forEach { bar ->
                        high = max(high, bar.high)
                        low = min(low, bar.low)
                        vol += bar.volume
                    }
                    Candle(
                        datetime = group.last().datetime,
                        open = group.first().open,
                        high = high,
                        low = low,
                        close = group.last().close,
                        volume = vol
                    )
                }
            } else {
                rawCandles
            }.takeLast(200)

            if (candles.size < 30) {
                Result.failure(
                    IllegalStateException(
                        "عدد الشموع المتاحة لهذا الفريم (${candles.size}) غير كافٍ للتحليل. جرب فريماً آخر أو أضف مفتاح TwelveData."
                    )
                )
            } else {
                Result.success(MarketCandlesPayload(candles = candles, sourceBadge = "بيانات مباشرة"))
            }
        } catch (e: HttpException) {
            Result.failure(IllegalStateException("تعذر جلب البيانات الحية (${e.code()}). أعد المحاولة أو أدخل مفتاح TwelveData."))
        } catch (e: IOException) {
            Result.failure(IllegalStateException("لا يوجد اتصال بالإنترنت لجلب بيانات السوق المباشرة."))
        } catch (e: Exception) {
            Result.failure(IllegalStateException(e.localizedMessage ?: "حدث خطأ أثناء جلب بيانات السوق."))
        }
    }

    suspend fun testApiKey(apiKey: String): Result<String> {
        val trimmedKey = apiKey.trim()
        if (trimmedKey.isEmpty()) {
            return Result.failure(IllegalArgumentException("يرجى إدخال مفتاح TwelveData API أولاً."))
        }
        return try {
            val response = twelveDataApi.getTimeSeries(
                symbol = "XAU/USD",
                interval = "1h",
                outputSize = 5,
                order = "asc",
                apiKey = trimmedKey
            )
            if (response.status == "error" || response.values.isNullOrEmpty()) {
                Result.failure(IllegalStateException(mapTwelveDataError(response.code, response.message)))
            } else {
                val latest = response.values.lastOrNull()?.close.orEmpty()
                Result.success("تم ربط TwelveData بنجاح! آخر سعر للذهب XAU/USD: $latest")
            }
        } catch (e: IOException) {
            Result.failure(IllegalStateException("تعذر الوصول إلى TwelveData. تحقق من اتصال الإنترنت."))
        } catch (e: Exception) {
            Result.failure(IllegalStateException(e.localizedMessage ?: "فشل اختبار الاتصال."))
        }
    }

    private fun mapTwelveDataError(code: Int?, rawMessage: String?): String {
        val msg = rawMessage.orEmpty()
        return when {
            code == 401 || msg.contains("apikey", ignoreCase = true) ->
                "مفتاح TwelveData API غير صالح أو منتهي الصلاحية. راجعه في الإعدادات."
            code == 429 || msg.contains("credits", ignoreCase = true) || msg.contains("limit", ignoreCase = true) ->
                "تم تجاوز حد الطلبات المسموح به في الدقيقة على مفتاح TwelveData. انتظر دقيقة وأعد المحاولة."
            msg.isNotBlank() -> "رد TwelveData: $msg"
            else -> "لم يرجع TwelveData بيانات لهذا الزوج."
        }
    }

    companion object {
        private fun createOkHttpClient(): OkHttpClient {
            val logging = HttpLoggingInterceptor().apply {
                level = HttpLoggingInterceptor.Level.BASIC
            }
            return OkHttpClient.Builder()
                .connectTimeout(20, TimeUnit.SECONDS)
                .readTimeout(25, TimeUnit.SECONDS)
                .addInterceptor { chain ->
                    val req = chain.request().newBuilder()
                        .header("User-Agent", "Mozilla/5.0 (Android 14; Mobile) AppleWebKit/537.36")
                        .build()
                    chain.proceed(req)
                }
                .addInterceptor(logging)
                .build()
        }

        private fun createMoshi(): Moshi {
            return Moshi.Builder()
                .addLast(KotlinJsonAdapterFactory())
                .build()
        }

        private fun createTwelveDataApi(): TwelveDataApi {
            return Retrofit.Builder()
                .baseUrl("https://api.twelvedata.com/")
                .client(createOkHttpClient())
                .addConverterFactory(MoshiConverterFactory.create(createMoshi()))
                .build()
                .create(TwelveDataApi::class.java)
        }

        private fun createYahooFinanceApi(): YahooFinanceApi {
            return Retrofit.Builder()
                .baseUrl("https://query1.finance.yahoo.com/")
                .client(createOkHttpClient())
                .addConverterFactory(MoshiConverterFactory.create(createMoshi()))
                .build()
                .create(YahooFinanceApi::class.java)
        }
    }
}
