package com.example.domain

import com.example.central.CentralDecision
import com.example.central.HiveAgentId
import com.example.central.HiveAgentVote
import com.example.central.HiveMindReport
import com.example.central.HiveVote
import com.example.data.local.AnalysisSnapshotEntity
import com.example.data.local.FilterWeightEntity
import com.example.model.Candle
import com.example.model.CandlePressure
import com.example.model.InsideCandleAnalysis
import com.example.model.InstrumentCategory
import com.example.model.NewsShieldState
import com.example.model.NewsShieldStatus
import com.example.model.SignalDirection
import com.example.model.SignalResult
import com.example.model.Timeframe
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone
import kotlin.math.max
import kotlin.math.min

/**
 * العقل الجمعي (Hive Mind Engine) — مصدر القرار الوحيد للتطبيق:
 * يجمع أصوات 10 وكلاء متخصصين (BUY / SELL / WAIT):
 * - توافق 8/10 فأكثر (دون تعارض حاكم) => ثقة 98% (BUY / SELL)
 * - توافق 6/10 (دون تعارض) => ثقة 75% (WAIT)
 * - وجود تعارض بين الصعود والهبوط => WAIT
 * - بوابة التحكم في الشمعة: لا تنفيذ لـ BUY / SELL إلا إذا كانت نقاط الشمعة > 80
 */
class HiveMindEngine(
    private val indicatorEngine: TechnicalIndicatorEngine = TechnicalIndicatorEngine()
) {

    fun evaluate(
        signal: SignalResult,
        candles: List<Candle>,
        insideCandle: InsideCandleAnalysis? = signal.insideCandle,
        newsShield: NewsShieldState? = null,
        recentAnalyses: List<AnalysisSnapshotEntity> = emptyList(),
        filterWeights: List<FilterWeightEntity> = emptyList(),
        utcHourOverride: Int? = null,
        enforceCandleControlGate: Boolean = true
    ): HiveMindReport {
        val effectiveInside = insideCandle ?: if (candles.isNotEmpty()) {
            InsideCandleEngine.analyze(candles = candles, timeframe = signal.timeframe)
        } else {
            null
        }
        val ind = signal.indicators
        val price = signal.currentPrice

        // 1. Trend Agent (EMA 200 + ADX)
        val trendVote = evaluateTrendAgent(
            price = price,
            ema20 = ind.ema20,
            ema50 = ind.ema50,
            ema200 = ind.ema200,
            adx14 = ind.adx14,
            plusDi = ind.plusDi,
            minusDi = ind.minusDi
        )

        // 2. Momentum Agent (RSI + MACD)
        val momentumVote = evaluateMomentumAgent(
            rsi14 = ind.rsi14,
            macdLine = ind.macdLine,
            macdSignal = ind.macdSignal,
            macdHistogram = ind.macdHistogram
        )

        // 3. Whale Agent (Hidden Liquidity)
        val whaleVote = evaluateWhaleAgent(
            candles = candles,
            whaleFlag = ind.whaleDetected,
            insideCandle = effectiveInside
        )

        // 4. Candle Agent (Patterns + Inside Candle)
        val candleVote = evaluateCandleAgent(
            candles = candles,
            insideCandle = effectiveInside
        )

        // 6. Liquidity Agent (Order Blocks + Institutional Sweep)
        val liquidityVote = evaluateLiquidityAgent(
            candles = candles,
            signal = signal
        )

        // 9. Crowd Agent (Sentiment)
        val crowdVote = evaluateCrowdAgent(
            candles = candles,
            fearGreedScore = ind.fearGreedScore,
            channelPosPercent = ind.channelPositionPercent
        )

        // 10. Memory Agent (Historical Patterns + SQLite Memory)
        val memoryVote = evaluateMemoryAgent(
            symbol = signal.instrument.symbol,
            candles = candles,
            recentAnalyses = recentAnalyses,
            filterWeights = filterWeights
        )

        // Directional core bias from the 7 analytical agents to allow non-directional gate agents
        // (News, Session, Risk) to confirm or veto (WAIT).
        val coreVotes = listOf(
            trendVote.vote,
            momentumVote.vote,
            whaleVote.vote,
            candleVote.vote,
            liquidityVote.vote,
            crowdVote.vote,
            memoryVote.vote
        )
        val coreBuys = coreVotes.count { it == HiveVote.BUY }
        val coreSells = coreVotes.count { it == HiveVote.SELL }
        val coreBias = when {
            coreBuys > coreSells && coreBuys >= 3 -> HiveVote.BUY
            coreSells > coreBuys && coreSells >= 3 -> HiveVote.SELL
            signal.direction == SignalDirection.BULLISH && coreBuys >= coreSells -> HiveVote.BUY
            signal.direction == SignalDirection.BEARISH && coreSells >= coreBuys -> HiveVote.SELL
            else -> HiveVote.WAIT
        }

        // 5. News Agent (Economic Calendar)
        val newsVote = evaluateNewsAgent(
            newsShield = newsShield,
            coreBias = coreBias
        )

        // 7. Session Agent (London / NY)
        val sessionVote = evaluateSessionAgent(
            category = signal.instrument.category,
            utcHourOverride = utcHourOverride,
            coreBias = coreBias
        )

        // 8. Risk Agent (R:R + Candle Score safety)
        val riskVote = evaluateRiskAgent(
            riskRewardRatio = signal.riskRewardRatio,
            insideCandle = effectiveInside,
            coreBias = coreBias
        )

        val allTenVotes = listOf(
            trendVote,
            momentumVote,
            whaleVote,
            candleVote,
            newsVote,
            liquidityVote,
            sessionVote,
            riskVote,
            crowdVote,
            memoryVote
        )

        return resolveConsensusFromVotes(
            symbol = signal.instrument.symbol,
            votes = allTenVotes,
            insideCandle = effectiveInside,
            enforceCandleControlGate = enforceCandleControlGate
        )
    }

    fun resolveConsensusFromVotes(
        symbol: String = "XAU/USD",
        votes: List<HiveAgentVote>,
        insideCandle: InsideCandleAnalysis? = null,
        enforceCandleControlGate: Boolean = true
    ): HiveMindReport {
        val total = votes.size.coerceAtLeast(10)
        val buyVotes = votes.count { it.vote == HiveVote.BUY }
        val sellVotes = votes.count { it.vote == HiveVote.SELL }
        val waitVotes = votes.count { it.vote == HiveVote.WAIT }

        val maxDirectional = max(buyVotes, sellVotes)
        val minDirectional = min(buyVotes, sellVotes)
        val majorityDirection = when {
            buyVotes > sellVotes -> CentralDecision.BUY
            sellVotes > buyVotes -> CentralDecision.SELL
            else -> CentralDecision.WAIT
        }

        // Conflict when both BUY and SELL appear without an >= 8/10 supermajority, or when tied
        val hasConflict = (buyVotes > 0 && sellVotes > 0 && maxDirectional < 8) ||
            (buyVotes > 0 && buyVotes == sellVotes)

        val rawDecision: CentralDecision
        val rawConfidence: Int

        when {
            hasConflict -> {
                rawDecision = CentralDecision.WAIT
                rawConfidence = ((maxDirectional * 8) - (minDirectional * 6)).coerceIn(20, 62)
            }
            maxDirectional >= 8 -> {
                rawDecision = majorityDirection
                rawConfidence = 98
            }
            maxDirectional == 7 -> {
                rawDecision = CentralDecision.WAIT
                rawConfidence = 82
            }
            maxDirectional == 6 -> {
                rawDecision = CentralDecision.WAIT
                rawConfidence = 75
            }
            else -> {
                rawDecision = CentralDecision.WAIT
                rawConfidence = (maxDirectional * 10 + 10).coerceIn(15, 65)
            }
        }

        val candleScore = insideCandle?.candleScore ?: 0
        val candleControlBlocked = enforceCandleControlGate &&
            insideCandle != null &&
            candleScore <= 80 &&
            (rawDecision == CentralDecision.BUY || rawDecision == CentralDecision.SELL)

        val finalDecision = if (candleControlBlocked) CentralDecision.WAIT else rawDecision
        val effectiveConfidence = if (candleControlBlocked) {
            min(rawConfidence, 78)
        } else {
            rawConfidence
        }

        val reasonArabic = when {
            hasConflict ->
                "العقل الجمعي: تعارض بين الوكلاء ($buyVotes شراء مقابل $sellVotes بيع و$waitVotes انتظار) — القرار الحاسم: WAIT"
            candleControlBlocked ->
                "العقل الجمعي: توافق $maxDirectional/$total (${rawDecision.name} $rawConfidence%) لكن نقاط الشمعة ($candleScore/100) ≤ 80 — ممنوع التداول (WAIT)"
            finalDecision == CentralDecision.BUY ->
                "العقل الجمعي: توافق قوي $buyVotes/$total على الشراء (BUY) بنسبة ثقة $effectiveConfidence%" +
                    if (insideCandle != null) " • نقاط الشمعة $candleScore/100 ✅" else ""
            finalDecision == CentralDecision.SELL ->
                "العقل الجمعي: توافق قوي $sellVotes/$total على البيع (SELL) بنسبة ثقة $effectiveConfidence%" +
                    if (insideCandle != null) " • نقاط الشمعة $candleScore/100 ✅" else ""
            maxDirectional == 6 ->
                "العقل الجمعي: توافق 6/$total فقط — الثقة 75% (القرار: WAIT لحين اكتمال 8/10)"
            maxDirectional == 7 ->
                "العقل الجمعي: توافق 7/$total — الثقة 82% (القرار: WAIT بانتظار صوت إضافي لبلوغ 8/10)"
            else ->
                "العقل الجمعي: لا يوجد إجماع كافٍ ($buyVotes شراء • $sellVotes بيع • $waitVotes انتظار) — القرار: WAIT"
        }

        return HiveMindReport(
            symbol = symbol,
            votes = votes,
            buyVotes = buyVotes,
            sellVotes = sellVotes,
            waitVotes = waitVotes,
            agreeingCount = maxDirectional,
            totalAgents = total,
            hasConflict = hasConflict,
            rawConsensusConfidencePercent = rawConfidence,
            confidencePercent = effectiveConfidence,
            rawMajorityDecision = rawDecision,
            decision = finalDecision,
            candleScore = candleScore,
            candleGateBlocked = candleControlBlocked,
            decisionReasonArabic = reasonArabic
        )
    }

    private fun evaluateTrendAgent(
        price: Double,
        ema20: Double,
        ema50: Double,
        ema200: Double,
        adx14: Double,
        plusDi: Double,
        minusDi: Double
    ): HiveAgentVote {
        return when {
            adx14 < 15.0 -> HiveAgentVote(
                agent = HiveAgentId.TREND,
                vote = HiveVote.WAIT,
                reasonArabic = "ADX ضعيف (${adx14.toInt()}) — سوق عرضي"
            )
            price > ema200 && (ema20 >= ema50 || plusDi > minusDi) -> HiveAgentVote(
                agent = HiveAgentId.TREND,
                vote = HiveVote.BUY,
                reasonArabic = "السعر أعلى EMA 200 مع ADX ${adx14.toInt()} صاعد"
            )
            price < ema200 && (ema20 <= ema50 || minusDi > plusDi) -> HiveAgentVote(
                agent = HiveAgentId.TREND,
                vote = HiveVote.SELL,
                reasonArabic = "السعر أسفل EMA 200 مع ADX ${adx14.toInt()} هابط"
            )
            else -> HiveAgentVote(
                agent = HiveAgentId.TREND,
                vote = HiveVote.WAIT,
                reasonArabic = "تداخل حول EMA 200 بدون اتجاه صافٍ"
            )
        }
    }

    private fun evaluateMomentumAgent(
        rsi14: Double,
        macdLine: Double,
        macdSignal: Double,
        macdHistogram: Double
    ): HiveAgentVote {
        return when {
            macdLine > macdSignal && macdHistogram >= 0.0 && rsi14 in 46.0..79.0 -> HiveAgentVote(
                agent = HiveAgentId.MOMENTUM,
                vote = HiveVote.BUY,
                reasonArabic = "RSI ${rsi14.toInt()} وMACD إيجابي"
            )
            macdLine < macdSignal && macdHistogram <= 0.0 && rsi14 in 21.0..54.0 -> HiveAgentVote(
                agent = HiveAgentId.MOMENTUM,
                vote = HiveVote.SELL,
                reasonArabic = "RSI ${rsi14.toInt()} وMACD سلبي"
            )
            rsi14 < 30.0 && macdHistogram >= 0.0 -> HiveAgentVote(
                agent = HiveAgentId.MOMENTUM,
                vote = HiveVote.BUY,
                reasonArabic = "تشبع بيعي (RSI ${rsi14.toInt()}) مع ارتداد MACD"
            )
            rsi14 > 70.0 && macdHistogram <= 0.0 -> HiveAgentVote(
                agent = HiveAgentId.MOMENTUM,
                vote = HiveVote.SELL,
                reasonArabic = "تشبع شرائي (RSI ${rsi14.toInt()}) مع ضعف MACD"
            )
            else -> HiveAgentVote(
                agent = HiveAgentId.MOMENTUM,
                vote = HiveVote.WAIT,
                reasonArabic = "تباين بين RSI (${rsi14.toInt()}) وMACD"
            )
        }
    }

    private fun evaluateWhaleAgent(
        candles: List<Candle>,
        whaleFlag: Boolean,
        insideCandle: InsideCandleAnalysis?
    ): HiveAgentVote {
        val liveWhale = indicatorEngine.detectLiveWhale(candles)
        val last = candles.lastOrNull()
        val insideWhaleBull = insideCandle != null &&
            insideCandle.isWhaleActivity &&
            (insideCandle.nextCandlePrediction == SignalDirection.BULLISH ||
                insideCandle.pressure == CandlePressure.BUYING_PRESSURE ||
                (last != null && last.close > last.open))
        val insideWhaleBear = insideCandle != null &&
            insideCandle.isWhaleActivity &&
            (insideCandle.nextCandlePrediction == SignalDirection.BEARISH ||
                insideCandle.pressure == CandlePressure.SELLING_PRESSURE ||
                (last != null && last.close < last.open))

        return when {
            liveWhale > 0 || insideWhaleBull -> HiveAgentVote(
                agent = HiveAgentId.WHALE,
                vote = HiveVote.BUY,
                reasonArabic = "سيولة حيتان شرائية مخفية (${String.format(Locale.US, "%.1f", insideCandle?.volumeRatio ?: 2.0)}x)"
            )
            liveWhale < 0 || insideWhaleBear -> HiveAgentVote(
                agent = HiveAgentId.WHALE,
                vote = HiveVote.SELL,
                reasonArabic = "سيولة حيتان بيعية مخفية (${String.format(Locale.US, "%.1f", insideCandle?.volumeRatio ?: 2.0)}x)"
            )
            whaleFlag -> HiveAgentVote(
                agent = HiveAgentId.WHALE,
                vote = if (last != null && last.close >= last.open) HiveVote.BUY else HiveVote.SELL,
                reasonArabic = "رصد سيولة مؤسسية مفاجئة"
            )
            else -> HiveAgentVote(
                agent = HiveAgentId.WHALE,
                vote = HiveVote.WAIT,
                reasonArabic = "لا توجد بصمة حيتان قوية (> 2x)"
            )
        }
    }

    private fun evaluateCandleAgent(
        candles: List<Candle>,
        insideCandle: InsideCandleAnalysis?
    ): HiveAgentVote {
        val patternBias = indicatorEngine.detectCandlestickSignal(candles)
        val last = candles.lastOrNull()
        val insidePred = insideCandle?.nextCandlePrediction ?: SignalDirection.NEUTRAL
        val pressure = insideCandle?.pressure ?: CandlePressure.BALANCED

        return when {
            insidePred == SignalDirection.BULLISH ||
                pressure == CandlePressure.BUYING_PRESSURE ||
                patternBias > 0 ||
                (insideCandle != null && insideCandle.bodyPercent >= 60.0 && last != null && last.close > last.open) -> HiveAgentVote(
                agent = HiveAgentId.CANDLE,
                vote = HiveVote.BUY,
                reasonArabic = "نمط وتشريح شمعة صاعد (توقع: صعود)"
            )
            insidePred == SignalDirection.BEARISH ||
                pressure == CandlePressure.SELLING_PRESSURE ||
                patternBias < 0 ||
                (insideCandle != null && insideCandle.bodyPercent >= 60.0 && last != null && last.close < last.open) -> HiveAgentVote(
                agent = HiveAgentId.CANDLE,
                vote = HiveVote.SELL,
                reasonArabic = "نمط وتشريح شمعة هابط (توقع: هبوط)"
            )
            else -> HiveAgentVote(
                agent = HiveAgentId.CANDLE,
                vote = HiveVote.WAIT,
                reasonArabic = "شمعة متوازنة بدون ضغط حاسم"
            )
        }
    }

    private fun evaluateNewsAgent(
        newsShield: NewsShieldState?,
        coreBias: HiveVote
    ): HiveAgentVote {
        val status = newsShield?.status ?: NewsShieldStatus.SAFE
        return when (status) {
            NewsShieldStatus.LOCKED_IMMINENT -> HiveAgentVote(
                agent = HiveAgentId.NEWS,
                vote = HiveVote.WAIT,
                reasonArabic = "حظر إخباري: خبر عالي التأثير خلال ±15 دقيقة"
            )
            NewsShieldStatus.WARNING_UPCOMING -> HiveAgentVote(
                agent = HiveAgentId.NEWS,
                vote = HiveVote.WAIT,
                reasonArabic = "تنبيه أخبار اقتصادية وشيكة — تريث"
            )
            NewsShieldStatus.SAFE, NewsShieldStatus.UNAVAILABLE -> {
                if (coreBias == HiveVote.WAIT) {
                    HiveAgentVote(
                        agent = HiveAgentId.NEWS,
                        vote = HiveVote.WAIT,
                        reasonArabic = "المفكرة الاقتصادية آمنة بانتظار اتجاه"
                    )
                } else {
                    HiveAgentVote(
                        agent = HiveAgentId.NEWS,
                        vote = coreBias,
                        reasonArabic = "المفكرة الاقتصادية آمنة — لا عوائق إخبارية"
                    )
                }
            }
        }
    }

    private fun evaluateLiquidityAgent(
        candles: List<Candle>,
        signal: SignalResult
    ): HiveAgentVote {
        val bullOb = indicatorEngine.evaluateInstitutionalLiquidityConfirmation(candles, SignalDirection.BULLISH)
        val bearOb = indicatorEngine.evaluateInstitutionalLiquidityConfirmation(candles, SignalDirection.BEARISH)

        return when {
            bullOb.confirmed && !bearOb.confirmed -> HiveAgentVote(
                agent = HiveAgentId.LIQUIDITY,
                vote = HiveVote.BUY,
                reasonArabic = "Order Block شرائي + سحب سيولة سفلية"
            )
            bearOb.confirmed && !bullOb.confirmed -> HiveAgentVote(
                agent = HiveAgentId.LIQUIDITY,
                vote = HiveVote.SELL,
                reasonArabic = "Order Block بيعي + سحب سيولة علوية"
            )
            signal.confidenceBreakdown.institutionalLiquidityDetected -> HiveAgentVote(
                agent = HiveAgentId.LIQUIDITY,
                vote = if (signal.direction == SignalDirection.BEARISH) HiveVote.SELL else HiveVote.BUY,
                reasonArabic = "تأكيد بلوك أوامر مؤسسي"
            )
            else -> HiveAgentVote(
                agent = HiveAgentId.LIQUIDITY,
                vote = HiveVote.WAIT,
                reasonArabic = "لم يكتمل Order Block وسحب السيولة معاً"
            )
        }
    }

    private fun evaluateSessionAgent(
        category: InstrumentCategory,
        utcHourOverride: Int?,
        coreBias: HiveVote
    ): HiveAgentVote {
        val utcHour = utcHourOverride ?: Calendar.getInstance(TimeZone.getTimeZone("UTC")).get(Calendar.HOUR_OF_DAY)
        val londonOpen = utcHour in 7..15
        val nyOpen = utcHour in 12..20
        val sessionActive = londonOpen || nyOpen || category == InstrumentCategory.CRYPTO

        return when {
            !sessionActive -> HiveAgentVote(
                agent = HiveAgentId.SESSION,
                vote = HiveVote.WAIT,
                reasonArabic = "خارج ذروة لندن/نيويورك ($utcHour GMT)"
            )
            coreBias == HiveVote.WAIT -> HiveAgentVote(
                agent = HiveAgentId.SESSION,
                vote = HiveVote.WAIT,
                reasonArabic = "الجلسة نشطة لكن الاتجاه غير محسوم"
            )
            else -> {
                val label = when {
                    londonOpen && nyOpen -> "تداخل لندن ونيويورك"
                    londonOpen -> "جلسة لندن نشطة"
                    nyOpen -> "جلسة نيويورك نشطة"
                    else -> "سيولة رقمية مستمرة 24/7"
                }
                HiveAgentVote(
                    agent = HiveAgentId.SESSION,
                    vote = coreBias,
                    reasonArabic = "$label — السيولة تدعم الدخول"
                )
            }
        }
    }

    private fun evaluateRiskAgent(
        riskRewardRatio: Double,
        insideCandle: InsideCandleAnalysis?,
        coreBias: HiveVote
    ): HiveAgentVote {
        val rrOk = riskRewardRatio >= 1.5
        val scoreOk = insideCandle == null || insideCandle.candleScore > 80
        return when {
            !rrOk -> HiveAgentVote(
                agent = HiveAgentId.RISK,
                vote = HiveVote.WAIT,
                reasonArabic = "العائد للمخاطرة (${String.format(Locale.US, "1:%.1f", riskRewardRatio)}) أقل من 1:1.5"
            )
            !scoreOk -> HiveAgentVote(
                agent = HiveAgentId.RISK,
                vote = HiveVote.WAIT,
                reasonArabic = "التحكم في الشمعة: النقاط ${insideCandle?.candleScore}/100 ≤ 80"
            )
            coreBias == HiveVote.WAIT -> HiveAgentVote(
                agent = HiveAgentId.RISK,
                vote = HiveVote.WAIT,
                reasonArabic = "R:R آمن (${String.format(Locale.US, "1:%.1f", riskRewardRatio)}) بانتظار اتجاه"
            )
            else -> HiveAgentVote(
                agent = HiveAgentId.RISK,
                vote = coreBias,
                reasonArabic = "R:R ${String.format(Locale.US, "1:%.1f", riskRewardRatio)} + نقاط الشمعة ${insideCandle?.candleScore ?: 85}/100"
            )
        }
    }

    private fun evaluateCrowdAgent(
        candles: List<Candle>,
        fearGreedScore: Int,
        channelPosPercent: Double
    ): HiveAgentVote {
        val crowd = indicatorEngine.detectCrowdBehavior(candles)
        return when {
            crowd == "extreme_fear" || fearGreedScore <= 28 -> HiveAgentVote(
                agent = HiveAgentId.CROWD,
                vote = HiveVote.BUY,
                reasonArabic = "خوف متطرف للقطيع ($fearGreedScore) — فرصة شراء عكسية"
            )
            crowd == "extreme_greed" || fearGreedScore >= 82 -> HiveAgentVote(
                agent = HiveAgentId.CROWD,
                vote = HiveVote.SELL,
                reasonArabic = "طمع متطرف للقطيع ($fearGreedScore) — خطر انعكاس بيعي"
            )
            fearGreedScore in 52..78 && channelPosPercent >= 52.0 -> HiveAgentVote(
                agent = HiveAgentId.CROWD,
                vote = HiveVote.BUY,
                reasonArabic = "تفاؤل منضبط ($fearGreedScore) يدعم الصعود"
            )
            fearGreedScore in 29..48 && channelPosPercent <= 48.0 -> HiveAgentVote(
                agent = HiveAgentId.CROWD,
                vote = HiveVote.SELL,
                reasonArabic = "ضغط بيعي متزن ($fearGreedScore) يدعم الهبوط"
            )
            else -> HiveAgentVote(
                agent = HiveAgentId.CROWD,
                vote = HiveVote.WAIT,
                reasonArabic = "معنويات متعادلة ($fearGreedScore)"
            )
        }
    }

    private fun evaluateMemoryAgent(
        symbol: String,
        candles: List<Candle>,
        recentAnalyses: List<AnalysisSnapshotEntity>,
        filterWeights: List<FilterWeightEntity>
    ): HiveAgentVote {
        val avgWeight = if (filterWeights.isNotEmpty()) filterWeights.map { it.weight }.average() else 1.0
        if (avgWeight < 0.72) {
            return HiveAgentVote(
                agent = HiveAgentId.MEMORY,
                vote = HiveVote.WAIT,
                reasonArabic = "ذاكرة التعلم تطلب الحذر (متوسط الوزن ${String.format(Locale.US, "%.2f", avgWeight)})"
            )
        }

        val cycle = indicatorEngine.detectMarketCycle(candles)
        val structure = indicatorEngine.detectAdvancedStructure(candles)
        val symbolSnapshots = recentAnalyses.filter { it.symbol.equals(symbol, ignoreCase = true) }.take(5)
        val histBuy = symbolSnapshots.count { it.decision == CentralDecision.BUY.name }
        val histSell = symbolSnapshots.count { it.decision == CentralDecision.SELL.name }

        return when {
            structure == "strong_up" || structure == "up" || cycle == "accumulation" || cycle == "markup" || histBuy >= 2 ->
                HiveAgentVote(
                    agent = HiveAgentId.MEMORY,
                    vote = HiveVote.BUY,
                    reasonArabic = "الأنماط التاريخية والذاكرة تدعم الصعود ($cycle)"
                )
            structure == "strong_down" || structure == "down" || cycle == "distribution" || cycle == "markdown" || histSell >= 2 ->
                HiveAgentVote(
                    agent = HiveAgentId.MEMORY,
                    vote = HiveVote.SELL,
                    reasonArabic = "الأنماط التاريخية والذاكرة تدعم الهبوط ($cycle)"
                )
            else -> HiveAgentVote(
                agent = HiveAgentId.MEMORY,
                vote = HiveVote.WAIT,
                reasonArabic = "لا يوجد تطابق تاريخي قوي في الذاكرة بعد"
            )
        }
    }
}
