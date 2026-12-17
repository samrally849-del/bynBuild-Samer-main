package com.example.data.remote

import com.example.model.AdvancedNewsImpact
import com.example.model.Candle
import com.example.model.EconomicNewsEvent
import com.example.model.InstrumentCatalog
import com.example.model.NewsImpact
import com.example.model.NewsPairExpectedMove
import com.example.model.NewsReactionBar
import com.example.model.NewsShieldState
import com.example.model.NewsShieldStatus
import com.example.model.TradingInstrument
import com.example.model.formatPrice
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import java.util.concurrent.TimeUnit
import kotlin.math.abs
import kotlin.math.max

class NewsRepository(
    private val okHttpClient: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .build()
) {
    @Volatile
    private var cachedEvents: List<EconomicNewsEvent> = emptyList()

    @Volatile
    private var lastFetchMillis: Long = 0L

    private val cacheTtlMillis = 30 * 60 * 1000L

    suspend fun evaluateNewsShield(
        instrument: TradingInstrument,
        shieldEnabled: Boolean
    ): NewsShieldState {
        val eventsResult = fetchWeeklyCalendar()
        val now = System.currentTimeMillis()
        val affectedCurrencies = extractCurrencies(instrument.symbol)

        return eventsResult.fold(
            onSuccess = { allEvents ->
                val upcomingAll = allEvents
                    .filter { it.timestampMillis >= now - 15 * 60 * 1000L }
                    .sortedBy { it.timestampMillis }
                    .take(25)

                val relevantUpcoming = upcomingAll.filter { event ->
                    event.currency in affectedCurrencies &&
                        event.impact == NewsImpact.HIGH &&
                        event.timestampMillis <= now + 24 * 60 * 60 * 1000L
                }

                val imminentEvent = relevantUpcoming.firstOrNull { event ->
                    abs(event.timestampMillis - now) <= 15 * 60 * 1000L
                }

                val soonEvent = relevantUpcoming.firstOrNull { event ->
                    event.timestampMillis in now..(now + 90 * 60 * 1000L)
                }

                when {
                    imminentEvent != null && shieldEnabled -> NewsShieldState(
                        status = NewsShieldStatus.LOCKED_IMMINENT,
                        headlineArabic = "درع الأخبار مُفعّل — توقف مؤقت",
                        detailArabic = "خبر عالي التأثير (${imminentEvent.currency}: ${imminentEvent.title}) خلال ±15 دقيقة.",
                        upcomingEvents = upcomingAll,
                        affectedEvents = relevantUpcoming
                    )
                    soonEvent != null -> {
                        val minsLeft = ((soonEvent.timestampMillis - now) / 60_000L).coerceAtLeast(1L)
                        NewsShieldState(
                            status = NewsShieldStatus.WARNING_UPCOMING,
                            headlineArabic = "تنبيه خبر مرتقب بعد $minsLeft دقيقة",
                            detailArabic = "${soonEvent.currency}: ${soonEvent.title} (تأثير قوي)",
                            upcomingEvents = upcomingAll,
                            affectedEvents = relevantUpcoming
                        )
                    }
                    else -> NewsShieldState(
                        status = NewsShieldStatus.SAFE,
                        headlineArabic = "فلتر الأخبار آمن",
                        detailArabic = "لا توجد أخبار عالية التأثير على ${instrument.symbol} خلال الـ 24 ساعة القادمة.",
                        upcomingEvents = upcomingAll,
                        affectedEvents = relevantUpcoming
                    )
                }
            },
            onFailure = {
                NewsShieldState(
                    status = NewsShieldStatus.UNAVAILABLE,
                    headlineArabic = "فلتر الأخبار غير متاح مؤقتاً",
                    detailArabic = "تعذر الاتصال بمفكرة الأخبار الاقتصادية، يعمل المحرك بالتحليل الفني المباشر.",
                    upcomingEvents = emptyList(),
                    affectedEvents = emptyList()
                )
            }
        )
    }

    suspend fun getUpcomingEvents(): List<EconomicNewsEvent> {
        val now = System.currentTimeMillis()
        return fetchWeeklyCalendar().getOrDefault(emptyList())
            .filter { it.timestampMillis >= now - 60 * 60 * 1000L }
            .sortedBy { it.timestampMillis }
            .take(30)
    }

    private suspend fun fetchWeeklyCalendar(): Result<List<EconomicNewsEvent>> = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        if (cachedEvents.isNotEmpty() && (now - lastFetchMillis) < cacheTtlMillis) {
            return@withContext Result.success(cachedEvents)
        }

        try {
            val request = Request.Builder()
                .url("https://nfs.faireconomy.media/ff_calendar_thisweek.json")
                .header("User-Agent", "Mozilla/5.0 (Android 14; Mobile)")
                .build()

            okHttpClient.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    if (cachedEvents.isNotEmpty()) return@withContext Result.success(cachedEvents)
                    return@withContext Result.failure(IllegalStateException("HTTP ${response.code}"))
                }

                val body = response.body?.string().orEmpty().trim()
                if (!body.startsWith("[")) {
                    // Rate limited HTML page returned by Fair Economy
                    if (cachedEvents.isNotEmpty()) return@withContext Result.success(cachedEvents)
                    return@withContext Result.failure(IllegalStateException("تم تقييد طلبات المفكرة مؤقتاً"))
                }

                val array = JSONArray(body)
                val parsed = ArrayList<EconomicNewsEvent>(array.length())
                val displayFmt = SimpleDateFormat("EEE HH:mm", Locale("ar")).apply {
                    timeZone = TimeZone.getDefault()
                }

                for (i in 0 until array.length()) {
                    val obj = array.optJSONObject(i) ?: continue
                    val title = obj.optString("title").trim()
                    val currency = obj.optString("country").trim().uppercase(Locale.US)
                    val dateStr = obj.optString("date").trim()
                    val impactRaw = obj.optString("impact").trim().lowercase(Locale.US)
                    val forecast = obj.optString("forecast").trim().ifEmpty { "—" }
                    val previous = obj.optString("previous").trim().ifEmpty { "—" }

                    val ts = parseIsoDate(dateStr) ?: continue
                    val impact = when (impactRaw) {
                        "high" -> NewsImpact.HIGH
                        "medium" -> NewsImpact.MEDIUM
                        else -> NewsImpact.LOW
                    }
                    parsed.add(
                        EconomicNewsEvent(
                            title = title,
                            currency = currency,
                            impact = impact,
                            timeLabel = displayFmt.format(Date(ts)),
                            timestampMillis = ts,
                            forecast = forecast,
                            previous = previous
                        )
                    )
                }

                cachedEvents = parsed
                lastFetchMillis = now
                Result.success(parsed)
            }
        } catch (e: Exception) {
            if (cachedEvents.isNotEmpty()) {
                Result.success(cachedEvents)
            } else {
                Result.failure(e)
            }
        }
    }

    private fun parseIsoDate(raw: String): Long? {
        if (raw.isEmpty()) return null
        val patterns = listOf(
            "yyyy-MM-dd'T'HH:mm:ssXXX",
            "yyyy-MM-dd'T'HH:mm:ssZ",
            "yyyy-MM-dd'T'HH:mm:ss.SSSXXX",
            "yyyy-MM-dd'T'HH:mm:ss'Z'"
        )
        for (pattern in patterns) {
            try {
                val fmt = SimpleDateFormat(pattern, Locale.US)
                val date = fmt.parse(raw)
                if (date != null) return date.time
            } catch (_: Exception) {
            }
        }
        return null
    }

    private fun extractCurrencies(symbol: String): Set<String> {
        val parts = symbol.uppercase(Locale.US).split("/")
        val set = mutableSetOf<String>()
        if (parts.size == 2) {
            set.add(parts[0])
            set.add(parts[1])
            // Metals & crypto react strongly to USD news
            if (parts[0] in listOf("XAU", "XAG", "XPT", "BTC", "ETH", "SOL", "BNB", "XRP", "DOGE", "ADA")) {
                set.add("USD")
            }
        } else {
            // Indices like US30, NAS100, SPX500
            set.add("USD")
        }
        return set
    }

    fun buildAdvancedNewsImpact(
        newsState: NewsShieldState,
        selectedInstrument: TradingInstrument,
        candles: List<Candle>,
        atr14: Double
    ): AdvancedNewsImpact {
        val affectedCurrencies = extractCurrencies(selectedInstrument.symbol)
        val featured = newsState.upcomingEvents.firstOrNull {
            it.currency in affectedCurrencies && it.impact == NewsImpact.HIGH
        } ?: newsState.upcomingEvents.firstOrNull {
            it.impact == NewsImpact.HIGH
        } ?: newsState.upcomingEvents.firstOrNull()

        val (minMult, maxMult) = when (featured?.impact) {
            NewsImpact.HIGH -> 1.45 to 2.55
            NewsImpact.MEDIUM -> 0.95 to 1.60
            NewsImpact.LOW, null -> 0.55 to 1.00
        }

        val currentPrice = candles.lastOrNull()?.close ?: 1.0
        val effectiveAtr = max(atr14, currentPrice * 0.0012)
        val relativeVolRatio = (effectiveAtr / max(currentPrice, 1e-6)).coerceIn(0.0008, 0.025)

        // Base volatility factor scaled by the selected instrument's live ATR ratio
        val volScale = (relativeVolRatio / 0.0028).coerceIn(0.65, 2.2)

        val targetSymbols = buildList {
            add(selectedInstrument.symbol)
            listOf("XAU/USD", "XAG/USD", "EUR/USD", "GBP/USD", "USD/JPY").forEach { sym ->
                if (!contains(sym)) add(sym)
            }
        }.take(5)

        val expectedMoves = targetSymbols.map { sym ->
            val inst = InstrumentCatalog.findBySymbol(sym)
            val baseSingleBarMove = if (sym == selectedInstrument.symbol) {
                effectiveAtr
            } else {
                when (sym) {
                    "XAU/USD" -> 6.20 * volScale
                    "XAG/USD" -> 0.165 * volScale
                    "EUR/USD" -> 0.0022 * volScale
                    "GBP/USD" -> 0.0028 * volScale
                    "USD/JPY" -> 0.34 * volScale
                    else -> inst.pipSize * 18.0 * volScale
                }
            }
            val minMove = baseSingleBarMove * minMult
            val maxMove = baseSingleBarMove * maxMult
            val prefix = if (sym in listOf("XAU/USD", "XAG/USD", "XPT/USD", "BTC/USD", "ETH/USD")) "$" else ""
            NewsPairExpectedMove(
                symbol = sym.replace("/", ""),
                minMoveText = "$prefix${formatPrice(minMove, inst.decimals)}",
                maxMoveText = "$prefix${formatPrice(maxMove, inst.decimals)}"
            )
        }

        // Reaction history from the highest-impulse candles in the live feed (chronological order)
        val reactionBars = if (candles.isNotEmpty()) {
            val topImpulseIndices = candles.indices
                .sortedByDescending { idx -> abs(candles[idx].close - candles[idx].open) }
                .take(8)
                .sorted()
            topImpulseIndices.map { idx ->
                val c = candles[idx]
                val delta = c.close - c.open
                val mag = abs(delta)
                val label = c.datetime.substringAfter(' ', c.datetime).take(5)
                val sign = if (delta >= 0.0) "+" else "-"
                NewsReactionBar(
                    label = label,
                    moveMagnitude = mag,
                    formattedValue = "$sign${formatPrice(mag, selectedInstrument.decimals)}",
                    isPositive = delta >= 0.0
                )
            }
        } else {
            emptyList()
        }

        return AdvancedNewsImpact(
            featuredEvent = featured,
            expectedMoves = expectedMoves,
            reactionHistory = reactionBars
        )
    }
}
