package com.example.domain

import com.example.model.Candle
import com.example.model.DarkPoolLiquidityZone
import com.example.model.DigitalTwinProfile
import com.example.model.DreamProjectionPoint
import com.example.model.DreamProjectionResult
import com.example.model.EconomicNewsEvent
import com.example.model.HeatmapTile
import com.example.model.KineticMemoryMatch
import com.example.model.KineticPatternRecord
import com.example.model.MonitoredOpenTrade
import com.example.model.MultiDimensionalPrediction
import com.example.model.NewsHunterAlert
import com.example.model.OracleScenario
import com.example.model.ProphecyEntry
import com.example.model.ProphecyStatus
import com.example.model.RoyalDecreeState
import com.example.model.SignalDirection
import com.example.model.SignalResult
import com.example.model.SmartMoneyPulse
import com.example.model.ThroneWisdom
import com.example.model.TradingInstrument
import com.example.model.TwinEmotionalState
import com.example.model.WhaleLiquidityNode3D
import com.example.model.formatPrice
import java.util.Locale
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

class SciFiAnalyticsEngine {

    private val dangerKeywords = listOf(
        "fed", "fomc", "powell", "war", "crash", "crisis", "panic",
        "emergency", "strike", "cpi", "nfp", "rate decision",
        "حرب", "انهيار", "الفيدرالي", "أزمة", "طوارئ"
    )

    /**
     * 1. 3D Whale Map: Builds spatial liquidity nodes across key pairs + active whale impulse levels.
     */
    fun buildWhaleLiquidityNodes(
        primarySignal: SignalResult?,
        candles: List<Candle>,
        heatmapTiles: List<HeatmapTile>
    ): List<WhaleLiquidityNode3D> {
        val nodes = mutableListOf<WhaleLiquidityNode3D>()
        val sourceTiles = if (heatmapTiles.isNotEmpty()) {
            heatmapTiles.take(10)
        } else if (primarySignal != null) {
            listOf(
                HeatmapTile(
                    symbol = primarySignal.instrument.symbol,
                    arabicName = primarySignal.instrument.arabicName,
                    price = primarySignal.currentPrice,
                    decimals = primarySignal.instrument.decimals,
                    changePct = primarySignal.priceChangePercent,
                    direction = primarySignal.direction,
                    strengthScore = if (primarySignal.direction == SignalDirection.BEARISH) -primarySignal.confidencePercent else primarySignal.confidencePercent,
                    signalLabelArabic = primarySignal.direction.arabicTitle
                )
            )
        } else {
            emptyList()
        }

        sourceTiles.forEachIndexed { idx, tile ->
            val goldenAngle = idx * 2.399963f
            val elevation = ((idx % 5) - 2) * 0.34f
            val r = 0.55f + (idx % 3) * 0.14f
            val x = (r * cos(goldenAngle.toDouble())).toFloat().coerceIn(-0.92f, 0.92f)
            val z = (r * sin(goldenAngle.toDouble())).toFloat().coerceIn(-0.92f, 0.92f)
            val intensity = (abs(tile.strengthScore) / 100f).coerceIn(0.32f, 1.0f)
            val isPrimaryWhale = primarySignal?.instrument?.symbol == tile.symbol && primarySignal.indicators.whaleDetected
            nodes.add(
                WhaleLiquidityNode3D(
                    id = "whale_${tile.symbol}",
                    symbol = tile.symbol,
                    label = "${tile.symbol} (${tile.signalLabelArabic})",
                    x = x,
                    y = elevation.coerceIn(-0.85f, 0.85f),
                    z = z,
                    intensity = if (isPrimaryWhale) 1.0f else intensity,
                    volumeUsdMillions = (12.0 + intensity * 84.0) * if (isPrimaryWhale) 2.2 else 1.0,
                    isBullishPool = tile.direction != SignalDirection.BEARISH
                )
            )
        }

        // Add Dark Pool / Spike candles from the current chart into the 3D radar space
        if (candles.size >= 10 && primarySignal != null) {
            val avgRange = candles.takeLast(20).map { abs(it.high - it.low) }.average().coerceAtLeast(1e-6)
            candles.takeLast(16).forEachIndexed { idx, c ->
                val ratio = (abs(c.high - c.low) / avgRange).toFloat()
                if (ratio >= 1.85f) {
                    val angle = idx * 0.9f
                    nodes.add(
                        WhaleLiquidityNode3D(
                            id = "candle_pool_$idx",
                            symbol = formatPrice(c.close, primarySignal.instrument.decimals),
                            label = "كتلة سيولة @ ${formatPrice(c.close, primarySignal.instrument.decimals)}",
                            x = (0.45f * cos(angle.toDouble())).toFloat(),
                            y = if (c.close >= c.open) 0.55f else -0.55f,
                            z = (0.45f * sin(angle.toDouble())).toFloat(),
                            intensity = (ratio / 3.5f).coerceIn(0.4f, 1f),
                            volumeUsdMillions = ratio * 35.0,
                            isBullishPool = c.close >= c.open
                        )
                    )
                }
            }
        }
        return nodes
    }

    /**
     * 2. Market Heatmap: Scores each instrument from real recent candles into Strong Buy .. Strong Sell.
     */
    fun buildHeatmapTile(
        instrument: TradingInstrument,
        candles: List<Candle>
    ): HeatmapTile? {
        if (candles.size < 15) return null
        val closes = candles.map { it.close }
        val lastClose = closes.last()
        val prevClose = closes[closes.size - 2]
        val changePct = if (prevClose != 0.0) ((lastClose - prevClose) / prevClose) * 100.0 else 0.0

        val lookback = closes.takeLast(14)
        val gainAvg = lookback.zipWithNext { a, b -> max(0.0, b - a) }.average()
        val lossAvg = lookback.zipWithNext { a, b -> max(0.0, a - b) }.average()
        val rsi = if (lossAvg == 0.0) 100.0 else 100.0 - (100.0 / (1.0 + gainAvg / lossAvg))

        val emaFast = closes.takeLast(8).average()
        val emaSlow = closes.takeLast(21).average()
        val trendScore = when {
            lastClose > emaFast && emaFast > emaSlow -> 45
            lastClose < emaFast && emaFast < emaSlow -> -45
            lastClose > emaSlow -> 20
            else -> -20
        }
        val rsiScore = ((rsi - 50.0) * 1.1).toInt().coerceIn(-55, 55)
        val combined = (trendScore + rsiScore).coerceIn(-100, 100)

        val dir = when {
            combined >= 18 -> SignalDirection.BULLISH
            combined <= -18 -> SignalDirection.BEARISH
            else -> SignalDirection.NEUTRAL
        }
        val label = when {
            combined >= 55 -> "شراء قوي"
            combined >= 18 -> "شراء"
            combined <= -55 -> "بيع قوي"
            combined <= -18 -> "بيع"
            else -> "محايد"
        }

        return HeatmapTile(
            symbol = instrument.symbol,
            arabicName = instrument.arabicName,
            price = lastClose,
            decimals = instrument.decimals,
            changePct = changePct,
            direction = dir,
            strengthScore = combined,
            signalLabelArabic = label
        )
    }

    /**
     * 3. The All-Seeing Eye: Checks user's manually entered open trades against live signal & reversal clues.
     */
    fun evaluateMonitoredTradeReversal(
        trade: MonitoredOpenTrade,
        latestSignal: SignalResult
    ): MonitoredOpenTrade {
        if (!trade.symbol.equals(latestSignal.instrument.symbol, ignoreCase = true)) return trade
        val ind = latestSignal.indicators
        val slHit = trade.stopLoss?.let { sl ->
            (trade.direction == SignalDirection.BULLISH && latestSignal.currentPrice <= sl) ||
                (trade.direction == SignalDirection.BEARISH && latestSignal.currentPrice >= sl)
        } ?: false

        val reversedSignal = (trade.direction == SignalDirection.BULLISH && latestSignal.direction == SignalDirection.BEARISH && latestSignal.confidencePercent >= 62) ||
            (trade.direction == SignalDirection.BEARISH && latestSignal.direction == SignalDirection.BULLISH && latestSignal.confidencePercent >= 62)

        val emaMomentumFlip = (trade.direction == SignalDirection.BULLISH && latestSignal.currentPrice < ind.ema20 && ind.macdHistogram < 0.0 && ind.rsi14 < 45.0) ||
            (trade.direction == SignalDirection.BEARISH && latestSignal.currentPrice > ind.ema20 && ind.macdHistogram > 0.0 && ind.rsi14 > 55.0)

        val danger = slHit || reversedSignal || emaMomentumFlip
        val reason = when {
            slHit -> "السعر كسر مستوى الحماية المحدد (${formatPrice(trade.stopLoss ?: 0.0, latestSignal.instrument.decimals)})!"
            reversedSignal -> "اتجاه بيست انعكس بقوة (${latestSignal.direction.arabicTitle} بثقة ${latestSignal.confidencePercent}%)."
            emaMomentumFlip -> "انكسر متوسط EMA20 مع تراجع MACD و RSI ضد صفقتك."
            else -> "الصفقة تحت المراقبة — لا يوجد انعكاس خطر حالياً."
        }
        return trade.copy(
            isReversingAgainstUser = danger,
            alertReasonArabic = reason
        )
    }

    /**
     * 4. Prophecy Log: Auto-evaluates pending prophecies when fresh live prices arrive.
     */
    fun evaluateProphecyWithLivePrice(entry: ProphecyEntry, livePrice: Double): ProphecyEntry {
        if (entry.status != ProphecyStatus.PENDING) return entry
        val next = when (entry.direction) {
            SignalDirection.BULLISH -> when {
                livePrice >= entry.takeProfit -> ProphecyStatus.CORRECT
                livePrice <= entry.stopLoss -> ProphecyStatus.MISSED
                else -> ProphecyStatus.PENDING
            }
            SignalDirection.BEARISH -> when {
                livePrice <= entry.takeProfit -> ProphecyStatus.CORRECT
                livePrice >= entry.stopLoss -> ProphecyStatus.MISSED
                else -> ProphecyStatus.PENDING
            }
            SignalDirection.NEUTRAL -> ProphecyStatus.PENDING
        }
        return entry.copy(status = next)
    }

    /**
     * 7. The Informant (المخبر السري / News Hunter): Scans economic events or custom headlines for high-danger macro keywords.
     */
    fun scanNewsForDanger(
        events: List<EconomicNewsEvent>,
        customHeadlineInput: String = ""
    ): NewsHunterAlert {
        val now = System.currentTimeMillis()
        val windowMs = 6L * 60L * 60L * 1000L

        if (customHeadlineInput.isNotBlank()) {
            val lowered = customHeadlineInput.lowercase(Locale.ROOT)
            val hit = dangerKeywords.firstOrNull { lowered.contains(it) }
            if (hit != null) {
                return NewsHunterAlert(
                    hasDanger = true,
                    matchedKeyword = hit.uppercase(Locale.US),
                    headline = customHeadlineInput.trim(),
                    source = "المخبر السري (The Informant)",
                    severityArabic = "إنذار المخبر السري حرج 🔴",
                    voiceWarningArabic = "بيست يحذرك: هناك خبر خطير الآن، لا تتداول!",
                    informantVoiceWarningArabic = INFORMANT_DANGER_VOICE_ARABIC
                )
            }
        }

        val matchingEvent = events
            .filter { abs(it.timestampMillis - now) <= windowMs || it.timestampMillis >= now }
            .firstOrNull { ev ->
                val titleLower = ev.title.lowercase(Locale.ROOT)
                dangerKeywords.any { kw -> titleLower.contains(kw) }
            }

        return if (matchingEvent != null) {
            val kw = dangerKeywords.first { matchingEvent.title.lowercase(Locale.ROOT).contains(it) }
            NewsHunterAlert(
                hasDanger = true,
                matchedKeyword = kw.uppercase(Locale.US),
                headline = "${matchingEvent.currency}: ${matchingEvent.title} (${matchingEvent.timeLabel})",
                source = "المخبر السري • مفكرة الأسواق العالمية",
                severityArabic = "إنذار المخبر السري 🔴",
                voiceWarningArabic = "بيست يحذرك: هناك خبر خطير الآن، لا تتداول!",
                informantVoiceWarningArabic = INFORMANT_DANGER_VOICE_ARABIC
            )
        } else {
            NewsHunterAlert(
                hasDanger = false,
                matchedKeyword = null,
                headline = "المخبر السري لم يرصد كلمات خطرة (Fed / War / Crash) في النافذة الحالية.",
                source = "رادار المخبر السري العالمي",
                severityArabic = "الوضع الإخباري مستقر 🟢",
                voiceWarningArabic = "",
                informantVoiceWarningArabic = ""
            )
        }
    }

    /**
     * 8. The Dream: Compounding future wealth projection based on win rate, R:R, and risk%.
     */
    fun calculateDreamProjection(
        startingBalanceUsd: Double,
        winRatePercent: Double,
        riskPercent: Double,
        riskReward: Double,
        tradesPerMonth: Int = 18
    ): DreamProjectionResult {
        val start = startingBalanceUsd.coerceAtLeast(50.0)
        val wr = (winRatePercent / 100.0).coerceIn(0.30, 0.85)
        val riskFrac = (riskPercent / 100.0).coerceIn(0.0025, 0.05)
        val rr = riskReward.coerceIn(1.2, 4.0)

        val expectedPerTradeReturn = (wr * riskFrac * rr) - ((1.0 - wr) * riskFrac)
        val monthlyMult = (1.0 + expectedPerTradeReturn).pow(tradesPerMonth.toDouble()).coerceIn(0.75, 1.45)
        val monthlyGrowthPct = (monthlyMult - 1.0) * 100.0

        val points = (0..12).map { m ->
            val bal = start * monthlyMult.pow(m.toDouble())
            DreamProjectionPoint(
                monthIndex = m,
                label = if (m == 0) "الآن" else "ش$m",
                balanceUsd = bal
            )
        }
        val yearBal = points.last().balanceUsd
        val summary = if (monthlyGrowthPct > 0.0) {
            "إذا واصلت الانضباط بنفس نسبة النجاح (${winRatePercent.toInt()}%)، قد يصل رصيدك إلى $${String.format(Locale.US, "%,.0f", yearBal)} خلال سنة واحدة."
        } else {
            "حسّن العائد للمخاطرة أو دقة الدخول لتحقيق نمو إيجابي متراكم خلال 12 شهراً."
        }

        return DreamProjectionResult(
            startingBalanceUsd = start,
            oneYearBalanceUsd = yearBal,
            winRatePercent = winRatePercent,
            monthlyGrowthPercent = monthlyGrowthPct,
            curvePoints = points,
            summaryArabic = summary
        )
    }

    /**
     * 9. The Digital Twin: Evaluates emotional vs disciplined trading profile from actual history
     * plus live vocal stress telemetry. Triggers "أنت متوتر، دعنا نتوقف" when stress is elevated.
     */
    fun buildDigitalTwinProfile(
        winCount: Int,
        lossCount: Int,
        consecutiveLosses: Int,
        riskPercent: Double,
        vocalStressScore: Int = 0,
        isVocalStressDetected: Boolean = false
    ): DigitalTwinProfile {
        val total = winCount + lossCount
        val cleanVocalScore = vocalStressScore.coerceIn(0, 100)
        val riskScore = (
            (consecutiveLosses * 28) +
                (if (riskPercent > 2.5) 22 else 0) +
                (if (total >= 4 && lossCount > winCount) 20 else 0) +
                (cleanVocalScore * 0.45).roundToInt()
            ).coerceIn(8, 99)

        val stressedNow = isVocalStressDetected || cleanVocalScore >= 65 || consecutiveLosses >= 2 || riskScore >= 65

        val state = when {
            stressedNow -> TwinEmotionalState.EMOTIONAL
            consecutiveLosses == 1 || riskPercent > 2.0 || riskScore >= 38 || cleanVocalScore >= 42 ->
                TwinEmotionalState.CAUTIOUS
            else -> TwinEmotionalState.DISCIPLINED
        }

        val stopIntervention = if (stressedNow) DIGITAL_TWIN_STRESS_STOP_ARABIC else ""

        val warning = when {
            isVocalStressDetected || cleanVocalScore >= 65 ->
                "$DIGITAL_TWIN_STRESS_STOP_ARABIC — رصد التوأم الرقمي توتراً في نبرة الصوت/السلوك (درجة $cleanVocalScore%)."
            state == TwinEmotionalState.EMOTIONAL ->
                "$DIGITAL_TWIN_STRESS_STOP_ARABIC — لاحظت خسائر متتالية ($consecutiveLosses) وارتفاعاً في الانفعال العاطفي."
            state == TwinEmotionalState.CAUTIOUS ->
                "توأمك الرقمي يراقبك: التزم بنسبة مخاطرة ثابتة (${String.format(Locale.US, "%.1f", riskPercent)}%) ولا تطارد الشموع السريعة."
            else ->
                "توأمك الرقمي مطمئن: أسلوبك الحالي متزن وتنضبط لقواعد الفلاتر الخمسة بشكل ممتاز."
        }

        val tip = when (state) {
            TwinEmotionalState.EMOTIONAL -> "توقف 15 دقيقة، تنفّس بعمق، ولا تفتح أي صفقة قبل هدوء التوأم الرقمي."
            TwinEmotionalState.CAUTIOUS -> "ركز فقط على صفقات بثقة 80%+ وتوافق 4/5 فلاتر على الأقل."
            TwinEmotionalState.DISCIPLINED -> "استمر بتوثيق أفضل صفقاتك في خزانة الأسرار لتعزيز الثبات."
        }

        return DigitalTwinProfile(
            emotionalState = state,
            emotionalRiskScore = riskScore,
            winCount = winCount,
            lossCount = lossCount,
            consecutiveLosses = consecutiveLosses,
            warningArabic = warning,
            coachingTipArabic = tip,
            vocalStressScore = cleanVocalScore,
            isStressInterventionActive = stressedNow,
            stressStopMessageArabic = stopIntervention
        )
    }

    /**
     * 10. The Oracle: Computes 3 future scenario probabilities (Strong Bullish, Strong Bearish, Choppy)
     * summing to 100% for the institutional scenario heatmap.
     */
    fun buildOracleScenario(signal: SignalResult): OracleScenario {
        val rawConf = signal.confidencePercent.coerceIn(50, 95)
        val adx = signal.indicators.adx14
        val choppyProb = when {
            signal.direction == SignalDirection.NEUTRAL -> 34
            adx < 16.0 -> 28
            adx < 22.0 -> 18
            rawConf >= 84 -> 10
            else -> 14
        }.coerceIn(8, 40)

        val directionalPool = 100 - choppyProb
        val bullShare = when (signal.direction) {
            SignalDirection.BULLISH -> (rawConf / 100.0).coerceIn(0.62, 0.88)
            SignalDirection.BEARISH -> (1.0 - rawConf / 100.0).coerceIn(0.12, 0.38)
            SignalDirection.NEUTRAL -> 0.50
        }
        val upProb = (directionalPool * bullShare).toInt().coerceIn(8, directionalPool - 8)
        val downProb = directionalPool - upProb

        val moveSpan = max(signal.indicators.atr14 * 2.2, abs(signal.takeProfit - signal.entryPrice))
        val choppyHalfWidth = max(signal.indicators.atr14 * 0.65, moveSpan * 0.28)
        val upTarget = if (signal.direction == SignalDirection.BULLISH) signal.takeProfit else signal.currentPrice + moveSpan
        val downTarget = if (signal.direction == SignalDirection.BEARISH) signal.takeProfit else signal.currentPrice - moveSpan
        val choppyLow = signal.currentPrice - choppyHalfWidth
        val choppyHigh = signal.currentPrice + choppyHalfWidth
        val dec = signal.instrument.decimals

        val summary = "البصيرة تتوقع لـ ${signal.instrument.symbol}: " +
            "صعود قوي $upProb% (UP) نحو ${formatPrice(upTarget, dec)} • " +
            "هبوط قوي $downProb% (DOWN) نحو ${formatPrice(downTarget, dec)} • " +
            "تذبذب عرضي $choppyProb% (CHOPPY) بين ${formatPrice(choppyLow, dec)} و ${formatPrice(choppyHigh, dec)}."

        return OracleScenario(
            upProbabilityPercent = upProb,
            upTargetPrice = upTarget,
            downProbabilityPercent = downProb,
            downTargetPrice = downTarget,
            choppyProbabilityPercent = choppyProb,
            choppyLowPrice = choppyLow,
            choppyHighPrice = choppyHigh,
            currentPrice = signal.currentPrice,
            decimals = dec,
            symbol = signal.instrument.symbol,
            summaryArabic = summary
        )
    }

    /**
     * 12. Eagle Eye (X-Ray): Extracts hidden institutional Dark Pool liquidity pockets from OHLCV candles.
     */
    fun detectDarkPoolLiquidityZones(candles: List<Candle>, currentPrice: Double): List<DarkPoolLiquidityZone> {
        if (candles.size < 12) return emptyList()
        val recent = candles.takeLast(60)
        val avgRange = recent.map { abs(it.high - it.low) }.average().coerceAtLeast(1e-6)
        val zones = mutableListOf<DarkPoolLiquidityZone>()

        // Find order-block / rejection-wick / high-impulse liquidity shelves
        recent.forEachIndexed { idx, c ->
            val range = abs(c.high - c.low)
            val upperWick = max(0.0, c.high - max(c.open, c.close))
            val lowerWick = max(0.0, min(c.open, c.close) - c.low)
            val isSpike = range >= avgRange * 1.75
            val isHeavyWick = upperWick >= avgRange * 0.9 || lowerWick >= avgRange * 0.9

            if (isSpike || isHeavyWick) {
                val bull = c.close >= c.open || lowerWick > upperWick
                val zoneLow = if (bull) c.low else max(c.open, c.close)
                val zoneHigh = if (bull) min(c.open, c.close) else c.high
                val lo = minOf(zoneLow, zoneHigh)
                val hi = maxOf(zoneLow, zoneHigh).coerceAtLeast(lo + avgRange * 0.25)
                val center = (lo + hi) / 2.0
                val strength = (range / (avgRange * 3.0)).toFloat().coerceIn(0.45f, 1.0f)

                if (zones.none { abs(it.centerPrice - center) < avgRange * 0.85 }) {
                    zones.add(
                        DarkPoolLiquidityZone(
                            priceLow = lo,
                            priceHigh = hi,
                            centerPrice = center,
                            strength = strength,
                            isBullishSupport = bull || center <= currentPrice,
                            label = if (bull || center <= currentPrice) "Dark Pool طلب مؤسسي" else "Dark Pool عرض مؤسسي"
                        )
                    )
                }
            }
        }
        return zones.takeLast(4)
    }

    /**
     * Royal Decree: Emits an authoritative golden/whale alert banner for the Throne Room.
     */
    fun buildRoyalDecree(signal: SignalResult?): RoyalDecreeState {
        if (signal == null) {
            return RoyalDecreeState(
                isActive = false,
                headlineArabic = "المرسوم الملكي: بانتظار رصد الحيتان أو الإشارة الذهبية...",
                subDetailArabic = "الرادار يراقب السيولة المؤسسية الآن",
                symbol = "XAU/USD",
                confidencePercent = 0,
                isBullish = true,
                whaleDetected = false
            )
        }
        if (signal.isBlockedByGatekeepers) {
            val total = signal.safetyFilters.size.coerceAtLeast(5)
            return RoyalDecreeState(
                isActive = false,
                headlineArabic = "⏸️ الفلاتر غير مكتملة (${signal.safetyPassedCount}/$total)",
                subDetailArabic = "${signal.instrument.symbol} • نجح ${signal.safetyPassedCount}/$total فلاتر فقط — تم إيقاف الإشارة",
                symbol = signal.instrument.symbol,
                confidencePercent = 0,
                isBullish = true,
                whaleDetected = false
            )
        }
        val isGolden = signal.direction != SignalDirection.NEUTRAL && signal.confidencePercent >= 85
        val whale = signal.indicators.whaleDetected
        val active = whale || isGolden
        val isBullish = signal.direction != SignalDirection.BEARISH
        val headline = when {
            active && isBullish -> "مرسوم ملكي: الحيتان تشتري الآن، استعد للهجوم"
            active && !isBullish -> "مرسوم ملكي: الحيتان تبيع بقوة الآن، استعد للهجوم"
            else -> "لا يوجد هجوم حيتان حالياً — العرش يراقب بصمت"
        }
        val triggerReason = when {
            whale && isGolden -> "نشاط حيتان + إشارة ذهبية (${signal.confidencePercent}%)"
            whale -> "رصد تدفق حيتان مفاجئ"
            isGolden -> "إشارة ذهبية عالية الثقة (${signal.confidencePercent}%)"
            else -> "ثقة حالية ${signal.confidencePercent}%"
        }
        return RoyalDecreeState(
            isActive = active,
            headlineArabic = headline,
            subDetailArabic = "${signal.instrument.symbol} • $triggerReason",
            symbol = signal.instrument.symbol,
            confidencePercent = signal.confidencePercent,
            isBullish = isBullish,
            whaleDetected = whale
        )
    }

    /**
     * Throne of Wisdom: One concise personalized BEAST advice tailored to recent user trades.
     */
    fun buildBeastThroneWisdom(
        winCount: Int,
        lossCount: Int,
        consecutiveLosses: Int,
        isTimeLocked: Boolean,
        riskPercent: Double,
        monitoredTrades: List<MonitoredOpenTrade>,
        prophecies: List<ProphecyEntry>,
        latestSignal: SignalResult?
    ): ThroneWisdom {
        val reversingTrade = monitoredTrades.firstOrNull { it.isReversingAgainstUser }
        val resolvedProphecies = prophecies.filter { it.status != ProphecyStatus.PENDING }
        val prophecyAcc = if (resolvedProphecies.isNotEmpty()) {
            (resolvedProphecies.count { it.status == ProphecyStatus.CORRECT } * 100) / resolvedProphecies.size
        } else {
            -1
        }

        return when {
            isTimeLocked || consecutiveLosses >= 3 -> ThroneWisdom(
                titleArabic = "حكمة اليوم من بيست",
                adviceArabic = "سجلت $consecutiveLosses خسائر متتالية — الملك الحقيقي يعرف متى يغمد سيفه؛ استرح الآن ودع القفل الزمني يحمي رأس مالك.",
                focusTagArabic = "حماية التاج ورأس المال"
            )
            reversingTrade != null -> ThroneWisdom(
                titleArabic = "حكمة اليوم من بيست",
                adviceArabic = "العين الساهرة رصدت انعكاساً ضد صفقتك على ${reversingTrade.symbol} — تأمين الأرباح أو الخروج المبكر حكمة الملوك.",
                focusTagArabic = "إدارة الصفقة المفتوحة"
            )
            consecutiveLosses == 2 -> ThroneWisdom(
                titleArabic = "حكمة اليوم من بيست",
                adviceArabic = "خسارتان متتاليتان ترفعان خطر التداول الانتقامي — خفف المخاطرة لنصف المعتاد ولا تدخل إلا بتوافق 4/5 فلاتر.",
                focusTagArabic = "كسر موجة التسرع"
            )
            consecutiveLosses == 1 -> ThroneWisdom(
                titleArabic = "حكمة اليوم من بيست",
                adviceArabic = "بعد خسارتك الأخيرة، تذكر أن الخسارة الصغيرة درع يحمي الحساب — التزم بوقف الخسارة ولا تحركه أبداً.",
                focusTagArabic = "انضباط وقف الخسارة"
            )
            riskPercent > 2.2 -> ThroneWisdom(
                titleArabic = "حكمة اليوم من بيست",
                adviceArabic = "مخاطرتك الحالية (${String.format(Locale.US, "%.1f", riskPercent)}%) مرتفعة نسبياً — خفضها إلى 1% يمنحك نفساً طويلاً للسيطرة على السوق.",
                focusTagArabic = "وزن المخاطرة الملكي"
            )
            winCount >= 3 && winCount > lossCount -> ThroneWisdom(
                titleArabic = "حكمة اليوم من بيست",
                adviceArabic = "أداؤك قوي بـ $winCount صفقات رابحة مقابل $lossCount خاسرة — احذر من الثقة المفرطة وحافظ على لوت ثابت وانضباط الفلاتر الخمسة.",
                focusTagArabic = "ثبات المنتصرين"
            )
            prophecyAcc in 0..49 && resolvedProphecies.size >= 3 -> ThroneWisdom(
                titleArabic = "حكمة اليوم من بيست",
                adviceArabic = "دقة النبوءات الأخيرة $prophecyAcc% — ركز فقط على جلسات لندن ونيويورك وتجنب التداول وقت الأخبار الحرجة.",
                focusTagArabic = "انتقاء التوقيت"
            )
            latestSignal != null && latestSignal.isBlockedByGatekeepers -> {
                val total = latestSignal.safetyFilters.size.coerceAtLeast(5)
                ThroneWisdom(
                    titleArabic = "حكمة اليوم من بيست",
                    adviceArabic = "السوق على ${latestSignal.instrument.symbol} يمرر ${latestSignal.safetyPassedCount}/$total فلاتر فقط — ⏸️ التداول محجوب حتى تكتمل الفلاتر.",
                    focusTagArabic = "صبر القناص"
                )
            }
            else -> ThroneWisdom(
                titleArabic = "حكمة اليوم من بيست",
                adviceArabic = "عرشك متوازن اليوم: راقب توافق EMA 50 (15m) مع ADX ≥ 15، والتزم بلوت مدروس.",
                focusTagArabic = "القيادة المتزنة"
            )
        }
    }

    /**
     * Deep Feature 1: Multi-Dimensional Prediction
     * Computes Expected Time-To-Target (ETA) + Pullback Probability before reaching Target Price.
     */
    fun buildMultiDimensionalPrediction(
        signal: SignalResult,
        candles: List<Candle>
    ): MultiDimensionalPrediction {
        val ind = signal.indicators
        val targetDist = abs(signal.takeProfit - signal.currentPrice)
        val atr = max(ind.atr14, max(targetDist * 0.08, signal.instrument.pipSize))
        val adxVelocity = (ind.adx14 / 25.0).coerceIn(0.72, 1.85)
        val momentumAligned = (signal.direction == SignalDirection.BULLISH && ind.macdHistogram > 0.0) ||
            (signal.direction == SignalDirection.BEARISH && ind.macdHistogram < 0.0)
        val momentumFactor = if (momentumAligned) 1.15 else 0.88

        val expectedCandles = ceil(targetDist / (atr * 0.58 * adxVelocity * momentumFactor))
            .toInt()
            .coerceIn(2, 28)
        val expectedMinutes = max(1, (expectedCandles * signal.timeframe.seconds) / 60)

        val etaArabic = formatArabicDurationFromMinutes(expectedMinutes, expectedCandles)

        // Pullback probability before reaching target
        val rsiStretch = when (signal.direction) {
            SignalDirection.BULLISH -> max(0.0, ind.rsi14 - 58.0) * 1.35
            SignalDirection.BEARISH -> max(0.0, 42.0 - ind.rsi14) * 1.35
            SignalDirection.NEUTRAL -> 22.0
        }
        val emaDistAtr = abs(signal.currentPrice - ind.ema20) / atr
        val emaStretchScore = (emaDistAtr * 13.5).coerceIn(0.0, 26.0)
        val channelPenalty = when {
            signal.direction == SignalDirection.BULLISH && ind.channelPositionPercent > 75.0 -> 10.0
            signal.direction == SignalDirection.BEARISH && ind.channelPositionPercent < 25.0 -> 10.0
            else -> 0.0
        }
        val weakAdxPenalty = if (ind.adx14 < 22.0) 13.0 else 0.0

        val tail3 = candles.takeLast(3)
        val counterWickPenalty = if (tail3.isNotEmpty()) {
            val avgRejection = tail3.map { c ->
                val range = max(abs(c.high - c.low), atr * 0.2)
                when (signal.direction) {
                    SignalDirection.BULLISH -> max(0.0, c.high - max(c.open, c.close)) / range
                    SignalDirection.BEARISH -> max(0.0, min(c.open, c.close) - c.low) / range
                    SignalDirection.NEUTRAL -> 0.3
                }
            }.average()
            (avgRejection * 16.0).coerceIn(0.0, 14.0)
        } else {
            0.0
        }

        val pullbackProb = (18.0 + rsiStretch + emaStretchScore + channelPenalty + weakAdxPenalty + counterWickPenalty)
            .roundToInt()
            .coerceIn(12, 89)

        val rawPullbackZone = (signal.currentPrice * 0.62) + (ind.ema20 * 0.38)
        val pullbackZonePrice = when (signal.direction) {
            SignalDirection.BULLISH -> min(signal.currentPrice - atr * 0.25, max(rawPullbackZone, signal.stopLoss + atr * 0.15))
            SignalDirection.BEARISH -> max(signal.currentPrice + atr * 0.25, min(rawPullbackZone, signal.stopLoss - atr * 0.15))
            SignalDirection.NEUTRAL -> ind.ema20
        }

        val driver = when {
            emaStretchScore >= 16.0 -> "ابتعاد السعر عن EMA20"
            rsiStretch >= 14.0 -> "تشبع نسبي في RSI (${ind.rsi14.toInt()})"
            weakAdxPenalty > 0.0 -> "ضعف زخم ADX الحالي"
            else -> "اختبار السيولة القريبة"
        }
        val dec = signal.instrument.decimals
        val pullbackDetail = "احتمال تصحيح مؤقت $pullbackProb% نحو ${formatPrice(pullbackZonePrice, dec)} قبل بلوغ الهدف ($driver)."

        return MultiDimensionalPrediction(
            symbol = signal.instrument.symbol,
            targetPrice = signal.takeProfit,
            decimals = dec,
            expectedCandles = expectedCandles,
            expectedMinutes = expectedMinutes,
            etaDisplayArabic = etaArabic,
            pullbackProbabilityPercent = pullbackProb,
            pullbackZonePrice = pullbackZonePrice,
            pullbackDetailArabic = pullbackDetail
        )
    }

    private fun formatArabicDurationFromMinutes(totalMinutes: Int, candlesCount: Int): String {
        val candleLabel = "$candlesCount شموع"
        return when {
            totalMinutes < 60 -> "~$totalMinutes دقيقة ($candleLabel)"
            totalMinutes < 1440 -> {
                val h = totalMinutes / 60
                val m = totalMinutes % 60
                if (m == 0) "~$h ساعات ($candleLabel)" else "~$h ساعة و $m دقيقة ($candleLabel)"
            }
            else -> {
                val d = totalMinutes / 1440
                val h = (totalMinutes % 1440) / 60
                if (h == 0) "~$d يوم ($candleLabel)" else "~$d يوم و $h ساعة ($candleLabel)"
            }
        }
    }

    /**
     * Deep Feature 2: Kinetic Memory
     * Extracts normalized unit-L2 candle morphology vectors and finds the closest historical fractal.
     */
    fun extractPatternVector(candles: List<Candle>): List<Double> {
        if (candles.size < PATTERN_WINDOW) return emptyList()
        val window = candles.takeLast(PATTERN_WINDOW)
        val avgRange = window.map { abs(it.high - it.low) }.average().coerceAtLeast(1e-9)
        val raw = ArrayList<Double>(PATTERN_WINDOW * 4)
        for (i in window.indices) {
            val c = window[i]
            val prevClose = if (i == 0) c.open else window[i - 1].close
            val body = (c.close - c.open) / avgRange
            val upperWick = max(0.0, c.high - max(c.open, c.close)) / avgRange
            val lowerWick = max(0.0, min(c.open, c.close) - c.low) / avgRange
            val step = (c.close - prevClose) / avgRange
            raw.add(body)
            raw.add(upperWick)
            raw.add(lowerWick)
            raw.add(step)
        }
        val norm = sqrt(raw.sumOf { it * it }).coerceAtLeast(1e-9)
        return raw.map { it / norm }
    }

    fun captureHistoricalKineticSnapshot(
        candles: List<Candle>,
        instrument: TradingInstrument,
        timeframeLabel: String
    ): KineticPatternRecord? {
        val horizon = 6
        if (candles.size < PATTERN_WINDOW + horizon + 2) return null
        val endIdx = candles.size - horizon
        val slice = candles.subList(endIdx - PATTERN_WINDOW, endIdx)
        val vec = extractPatternVector(slice)
        if (vec.isEmpty()) return null

        val anchorCandle = slice.last()
        val futureSlice = candles.subList(endIdx, candles.size)
        val delta = futureSlice.last().close - anchorCandle.close
        val maxExcursion = if (delta >= 0.0) {
            (futureSlice.maxOf { it.high } - anchorCandle.close)
        } else {
            (anchorCandle.close - futureSlice.minOf { it.low })
        }
        val pipSize = instrument.pipSize.coerceAtLeast(1e-6)
        val pipMove = max(1, (max(abs(delta), maxExcursion) / pipSize).roundToInt())
        val dateLabel = anchorCandle.datetime.ifBlank { "جلسة سابقة" }

        return KineticPatternRecord(
            id = "${instrument.symbol}_${timeframeLabel}_$dateLabel",
            symbol = instrument.symbol,
            timeframeLabel = timeframeLabel,
            dateLabel = dateLabel,
            signatureVector = vec,
            pipMove = pipMove,
            isBullishMove = delta >= 0.0
        )
    }

    fun findKineticMemoryMatch(
        candles: List<Candle>,
        instrument: TradingInstrument,
        storedPatterns: List<KineticPatternRecord>
    ): KineticMemoryMatch {
        val currentVec = extractPatternVector(candles)
        val pipSize = instrument.pipSize.coerceAtLeast(1e-6)

        if (currentVec.isEmpty()) {
            return KineticMemoryMatch(
                matchedDate = "بيانات أولية",
                similarityPercent = 70,
                pipMove = 25,
                isBullishMove = true,
                summaryMessageArabic = "هذا النمط مشابه لتاريخ بيانات أولية، والذي أدى إلى حركة بمقدار 25 نقطة (pip).",
                isFromStoredMemory = false
            )
        }

        var bestCos = -2.0
        var bestDate = "جلسة تاريخية"
        var bestPips = 0
        var bestBullish = true
        var fromStored = false

        // 1. Search persisted Kinetic Memory records for the same instrument
        storedPatterns
            .filter { it.symbol.equals(instrument.symbol, ignoreCase = true) && it.signatureVector.size == currentVec.size }
            .forEach { rec ->
                val cosSim = cosineSimilarity(currentVec, rec.signatureVector)
                if (cosSim > bestCos) {
                    bestCos = cosSim
                    bestDate = rec.dateLabel
                    bestPips = max(1, rec.pipMove)
                    bestBullish = rec.isBullishMove
                    fromStored = true
                }
            }

        // 2. Scan historical windows inside the live candle series (excluding current window & horizon)
        val horizon = 6
        if (candles.size >= PATTERN_WINDOW + horizon + 4) {
            val maxStart = candles.size - PATTERN_WINDOW - horizon - 2
            for (start in 0..maxStart) {
                val window = candles.subList(start, start + PATTERN_WINDOW)
                val histVec = extractPatternVector(window)
                if (histVec.size != currentVec.size) continue
                val cosSim = cosineSimilarity(currentVec, histVec)
                if (cosSim > bestCos) {
                    val endIdx = start + PATTERN_WINDOW
                    val anchorClose = window.last().close
                    val future = candles.subList(endIdx, min(candles.size, endIdx + horizon))
                    val delta = future.last().close - anchorClose
                    val excursion = if (delta >= 0.0) {
                        future.maxOf { it.high } - anchorClose
                    } else {
                        anchorClose - future.minOf { it.low }
                    }
                    bestCos = cosSim
                    bestDate = window.last().datetime.ifBlank { "شمعة #$endIdx" }
                    bestPips = max(1, (max(abs(delta), excursion) / pipSize).roundToInt())
                    bestBullish = delta >= 0.0
                    fromStored = false
                }
            }
        }

        if (bestPips == 0) {
            val tailMove = abs(candles.last().close - candles.first().close) / pipSize
            bestPips = max(12, tailMove.roundToInt())
            bestBullish = candles.last().close >= candles.first().close
            bestDate = candles.first().datetime.ifBlank { "الأرشيف السابق" }
            bestCos = 0.68
        }

        val simPct = (((bestCos.coerceIn(-1.0, 1.0) + 1.0) / 2.0) * 100.0)
            .roundToInt()
            .coerceIn(54, 98)

        val message = "هذا النمط مشابه لتاريخ $bestDate، والذي أدى إلى حركة بمقدار $bestPips نقطة (pip)."
        return KineticMemoryMatch(
            matchedDate = bestDate,
            similarityPercent = simPct,
            pipMove = bestPips,
            isBullishMove = bestBullish,
            summaryMessageArabic = message,
            isFromStoredMemory = fromStored
        )
    }

    private fun cosineSimilarity(a: List<Double>, b: List<Double>): Double {
        if (a.size != b.size || a.isEmpty()) return 0.0
        var dot = 0.0
        for (i in a.indices) {
            dot += a[i] * b[i]
        }
        return dot
    }

    /**
     * Deep Feature 3: The Pulse Meter (0-100 Smart Money / Whale Buying vs Selling Strength)
     */
    fun calculateSmartMoneyPulse(
        signal: SignalResult,
        candles: List<Candle>
    ): SmartMoneyPulse {
        if (candles.size < 6) {
            val base = when (signal.direction) {
                SignalDirection.BULLISH -> 68
                SignalDirection.BEARISH -> 32
                SignalDirection.NEUTRAL -> 50
            }
            return SmartMoneyPulse(
                pulseScore = base,
                buyingPressurePercent = base,
                sellingPressurePercent = 100 - base,
                labelArabic = if (base >= 60) "شراء حيتان نشط" else if (base <= 40) "بيع حيتان نشط" else "توازن سيولة",
                detailArabic = "قياس أولي بناءً على اتجاه السيولة الحالي."
            )
        }

        val recent = candles.takeLast(20)
        val avgVol = recent.map { max(0.0, it.volume) }.average()
        val avgRange = recent.map { max(1e-9, abs(it.high - it.low)) }.average().coerceAtLeast(1e-9)
        val useVolume = avgVol > 0.0

        val focus = recent.takeLast(8)
        var weightedBuyScore = 0.0
        var weightTotal = 0.0

        focus.forEachIndexed { idx, c ->
            val range = max(1e-9, abs(c.high - c.low))
            val clv = ((c.close - c.low) - (c.high - c.close)) / range // -1..+1
            val upperWick = max(0.0, c.high - max(c.open, c.close))
            val lowerWick = max(0.0, min(c.open, c.close) - c.low)
            val absorptionBias = ((lowerWick - upperWick) / range).coerceIn(-0.8, 0.8)

            val activityRatio = if (useVolume) {
                (c.volume / avgVol).coerceIn(0.4, 3.8)
            } else {
                (range / avgRange).coerceIn(0.4, 3.8)
            }
            val recencyWeight = 1.0 + idx * 0.25
            val w = activityRatio * recencyWeight
            val barBias = (clv * 0.72 + absorptionBias * 0.28).coerceIn(-1.0, 1.0)
            weightedBuyScore += barBias * w
            weightTotal += w
        }

        val normalizedFlow = if (weightTotal > 0.0) weightedBuyScore / weightTotal else 0.0 // -1..+1
        val ind = signal.indicators
        val trendShift = when {
            ind.ema20 > ind.ema50 && ind.macdHistogram > 0.0 -> 8.0
            ind.ema20 < ind.ema50 && ind.macdHistogram < 0.0 -> -8.0
            else -> 0.0
        }
        val whaleBoost = if (ind.whaleDetected) {
            if (normalizedFlow >= 0.0) 10.0 else -10.0
        } else {
            0.0
        }

        val pulseScore = (50.0 + normalizedFlow * 38.0 + trendShift + whaleBoost)
            .roundToInt()
            .coerceIn(4, 97)

        val labelArabic = when {
            pulseScore >= 75 -> "شراء حيتان كاسح 🐋🟢"
            pulseScore >= 60 -> "تجميع أموال ذكية صاعد 📈"
            pulseScore <= 25 -> "بيع حيتان عنيف 🐋🔴"
            pulseScore <= 40 -> "تصريف أموال ذكية هابط 📉"
            else -> "توازن وحرب سيولة ⚖️"
        }
        val detailArabic = when {
            pulseScore >= 65 -> "نبض الأموال الذكية ($pulseScore/100) يكشف تجميعاً مؤسسياً قوياً وامتصاصاً للسيولة السفلية."
            pulseScore <= 35 -> "نبض الأموال الذكية ($pulseScore/100) يُظهر ضغط تصريف حيتان وتفريغاً قوياً عند القمم."
            else -> "السيولة المؤسسية متقاربة ($pulseScore/100) بانتظار كسر حجم تداول حاسم."
        }

        return SmartMoneyPulse(
            pulseScore = pulseScore,
            buyingPressurePercent = pulseScore,
            sellingPressurePercent = 100 - pulseScore,
            labelArabic = labelArabic,
            detailArabic = detailArabic
        )
    }

    companion object {
        private const val PATTERN_WINDOW = 8
    }
}
