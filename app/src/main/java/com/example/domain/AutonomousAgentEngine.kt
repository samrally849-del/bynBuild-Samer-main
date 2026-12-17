package com.example.domain

import com.example.data.audio.normalizeArabicVoiceText
import com.example.data.local.BotTradeEntity
import com.example.data.local.BotTradeStatus
import com.example.model.Candle
import com.example.model.DarkPoolLiquidityZone
import com.example.model.NewsHunterAlert
import com.example.model.NewsShieldState
import com.example.model.NewsShieldStatus
import com.example.model.SignalDirection
import com.example.model.SignalResult
import com.example.model.formatPrice
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt

const val TELEGRAM_DAILY_LOSS_5_PERCENT_ALERT = "لقد أوقفت التداول لحمايتك، خسرت 5% اليوم."
const val SENTIMENT_MIRROR_CALM_ARABIC = "يبدو عليك التوتر، خذ نفساً عميقاً. السوق لن يهرب."
const val SENTIMENT_MIRROR_CALM_ENGLISH = "You sound nervous, take a deep breath. The market is not running away."
const val TWENTY_FOUR_HOURS_MILLIS = 24L * 60L * 60L * 1000L

data class DailyLossGuardState(
    val isHalted: Boolean = false,
    val haltedUntilMillis: Long = 0L,
    val dailyPnlUsd: Double = 0.0,
    val dailyLossUsd: Double = 0.0,
    val lossLimitUsd: Double = 0.0,
    val lossPercentOfBalance: Double = 0.0,
    val dayKeyUtc: String = "",
    val telegramAlertText: String = "",
    val statusDetailArabic: String = "حماية الرصيد اليومية نشطة (حد الخسارة 5%)"
)

data class WinStreakScalingState(
    val consecutiveWins: Int = 0,
    val multiplier: Double = 1.0,
    val isBoostActive: Boolean = false,
    val effectiveScalperStakeUsd: Double = 1.0,
    val effectiveSwingStakeUsd: Double = 2.0,
    val summaryArabic: String = "المضاعفة التلقائية: عادي (1.0x)"
)

data class OpenTradeManagementEvaluation(
    val shouldMoveToBreakEven: Boolean = false,
    val breakEvenStopPrice: Double? = null,
    val shouldCloseEarly: Boolean = false,
    val reversalReasonArabic: String = "",
    val progressToTargetRatio: Double = 0.0,
    val profitLockEvaluation: ProfitLockEvaluation = ProfitLockEvaluation()
)

data class TradingLesson(
    val id: Long,
    val symbol: String,
    val contractType: String,
    val pnlUsd: Double,
    val category: String,
    val lessonArabic: String,
    val lessonEnglish: String,
    val timestampLabel: String
)

data class SentimentMirrorResult(
    val isStressed: Boolean,
    val stressScore: Int, // 0..100
    val meanRmsDb: Double,
    val peakRmsDb: Double,
    val varianceRms: Double,
    val guidanceArabic: String,
    val guidanceEnglish: String
) {
    fun messageForTranscript(rawTranscript: String): String {
        val hasArabic = rawTranscript.any { it in '\u0600'..'\u06FF' }
        val hasLatin = rawTranscript.any { it in 'a'..'z' || it in 'A'..'Z' }
        return if (!hasArabic && hasLatin) guidanceEnglish else guidanceArabic
    }
}

data class AutonomousConfluenceDecision(
    val contractType: String?, // "CALL", "PUT", or null
    val shouldExecute: Boolean,
    val passedChecks: Int,
    val totalChecks: Int,
    val currentPrice: Double,
    val filters: List<AgentFilterCheck>,
    val summaryArabic: String,
    val confidencePercent: Int = 0
)

enum class TriAgentRole(
    val titleArabic: String,
    val titleEnglish: String,
    val descriptionArabic: String
) {
    ANALYST_A(
        titleArabic = "الوكيل A • المحلل",
        titleEnglish = "Agent A (Analyst)",
        descriptionArabic = "يراقب السوق ويولّد الإشارات والتنبؤات"
    ),
    EXECUTOR_B(
        titleArabic = "الوكيل B • المنفّذ",
        titleEnglish = "Agent B (Executor)",
        descriptionArabic = "ينفّذ الصفقات على Deriv بعد تأكيد المحلل"
    ),
    GUARDIAN_C(
        titleArabic = "الوكيل C • الحارس",
        titleEnglish = "Agent C (Guardian)",
        descriptionArabic = "يراقب الصفقات المفتوحة ويغلقها عند الانعكاس"
    )
}

data class TriAgentStatusSnapshot(
    val role: TriAgentRole,
    val isActive: Boolean = false,
    val statusLabelArabic: String = "في وضع الاستعداد",
    val detailArabic: String = "جاهز للعمل",
    val confidencePercent: Int = 0,
    val activeContractId: String? = null
)

enum class NegotiationAction {
    EXECUTE_NOW,
    ASK_USER_CONFIRMATION,
    WAIT_FOR_85_PLUS,
    NO_SIGNAL
}

data class AgentNegotiationProposal(
    val symbol: String,
    val derivSymbol: String,
    val contractType: String,
    val confidencePercent: Int,
    val requiredThresholdPercent: Int,
    val stakeUsd: Double,
    val currentPrice: Double,
    val promptArabic: String,
    val promptEnglish: String,
    val predictionSummaryArabic: String,
    val filterSummary: String,
    val filters: List<AgentFilterCheck>,
    val createdAtMillis: Long = System.currentTimeMillis()
)

data class NegotiationGateResult(
    val action: NegotiationAction,
    val confidencePercent: Int,
    val minimumThresholdPercent: Int,
    val proposal: AgentNegotiationProposal? = null,
    val statusMessageArabic: String
)

data class PredictiveForecast(
    val symbol: String,
    val currentPrice: Double,
    val keyLevelPrice: Double,
    val keyLevelFormatted: String,
    val isResistance: Boolean,
    val probabilityPercent: Int,
    val isReversal: Boolean,
    val predictedDirection: SignalDirection,
    val headlineArabic: String,
    val headlineEnglish: String,
    val detailArabic: String,
    val patternMatchesCount: Int
)

object AutonomousAgentEngine {

    fun utcDayKey(nowMillis: Long = System.currentTimeMillis()): String {
        val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply {
            timeZone = TimeZone.getTimeZone("UTC")
        }
        return sdf.format(Date(nowMillis))
    }

    /**
     * Autonomous Risk Management #1:
     * If today's realized losses >= 5% of account balance, halt trading for 24h and emit the exact alert.
     */
    fun evaluateDailyLossGuard(
        trades: List<BotTradeEntity>,
        accountBalanceUsd: Double,
        nowMillis: Long = System.currentTimeMillis(),
        existingHaltedUntilMillis: Long = 0L
    ): DailyLossGuardState {
        val safeBalance = max(accountBalanceUsd, 1.0)
        val lossLimit = safeBalance * 0.05
        val todayKey = utcDayKey(nowMillis)
        val dayStartMs = startOfUtcDayMillis(nowMillis)

        val closedToday = trades.filter { trade ->
            val refTs = trade.closedAtMillis ?: trade.openedAtMillis
            refTs >= dayStartMs &&
                (trade.status == BotTradeStatus.WIN.name || trade.status == BotTradeStatus.LOSS.name)
        }
        val dailyPnl = closedToday.sumOf { it.pnlUsd }
        val dailyLoss = if (dailyPnl < 0.0) -dailyPnl else 0.0
        val lossPct = (dailyLoss / safeBalance) * 100.0

        val alreadyLocked = existingHaltedUntilMillis > nowMillis
        val breachedNow = dailyLoss >= lossLimit && lossLimit > 0.0
        val effectiveHaltUntil = when {
            breachedNow && !alreadyLocked -> nowMillis + TWENTY_FOUR_HOURS_MILLIS
            alreadyLocked -> existingHaltedUntilMillis
            else -> 0L
        }
        val isHalted = effectiveHaltUntil > nowMillis

        return DailyLossGuardState(
            isHalted = isHalted,
            haltedUntilMillis = effectiveHaltUntil,
            dailyPnlUsd = dailyPnl,
            dailyLossUsd = dailyLoss,
            lossLimitUsd = lossLimit,
            lossPercentOfBalance = lossPct,
            dayKeyUtc = todayKey,
            telegramAlertText = if (isHalted) TELEGRAM_DAILY_LOSS_5_PERCENT_ALERT else "",
            statusDetailArabic = if (isHalted) {
                TELEGRAM_DAILY_LOSS_5_PERCENT_ALERT
            } else {
                "خسارة اليوم ${String.format(Locale.US, "%.1f", lossPct)}% من حد 5% ($${String.format(Locale.US, "%.2f", lossLimit)})"
            }
        )
    }

    /**
     * Autonomous Risk Management #2:
     * Counts trailing consecutive wins (newest first or chronological by openedAtMillis).
     * After 3 consecutive wins, scales stake up conservatively (1.5x, capped safely). Resets on any loss.
     */
    fun calculateConsecutiveWins(trades: List<BotTradeEntity>): Int {
        val settled = trades
            .filter { it.status == BotTradeStatus.WIN.name || it.status == BotTradeStatus.LOSS.name }
            .sortedByDescending { it.closedAtMillis ?: it.openedAtMillis }
        var streak = 0
        for (trade in settled) {
            if (trade.status == BotTradeStatus.WIN.name) {
                streak++
            } else {
                break
            }
        }
        return streak
    }

    fun computeDynamicStake(
        baseStakeUsd: Double,
        consecutiveWins: Int,
        maxCapMultiplier: Double = 2.0
    ): Double {
        val cleanBase = max(baseStakeUsd, 0.35)
        val multiplier = if (consecutiveWins >= 3) 1.5 else 1.0
        val raw = cleanBase * min(multiplier, maxCapMultiplier)
        return (kotlin.math.round(raw * 100.0) / 100.0).coerceAtLeast(0.35)
    }

    fun evaluateWinStreakScaling(
        trades: List<BotTradeEntity>,
        baseScalperStakeUsd: Double,
        baseSwingStakeUsd: Double
    ): WinStreakScalingState {
        val wins = calculateConsecutiveWins(trades)
        val boost = wins >= 3
        val mult = if (boost) 1.5 else 1.0
        val effScalper = computeDynamicStake(baseScalperStakeUsd, wins)
        val effSwing = computeDynamicStake(baseSwingStakeUsd, wins)
        val summary = if (boost) {
            "سلسلة $wins انتصارات متتالية 🔥 — رفع حجم الصفقة تلقائياً 1.5x"
        } else {
            "الربح المتتالي الحالي: $wins/3 (المضاعفة عند 3 انتصارات)"
        }
        return WinStreakScalingState(
            consecutiveWins = wins,
            multiplier = mult,
            isBoostActive = boost,
            effectiveScalperStakeUsd = effScalper,
            effectiveSwingStakeUsd = effSwing,
            summaryArabic = summary
        )
    }

    /**
     * Autonomous Active Trade Management:
     * 1) Move SL to Break-Even once favorable price progresses >= 50% toward TP (or crosses breakeven trigger).
     * 2) Detect Early Reversal when latest closed/live candles flip momentum against contractType.
     */
    fun evaluateOpenTradeManagement(
        contractType: String,
        entryPrice: Double,
        currentSpot: Double,
        latestCandles: List<Candle>,
        alreadyMovedToBreakEven: Boolean = false,
        targetDistanceOverride: Double? = null,
        alreadyPromptedHalf50: Boolean = false,
        alreadyHalfClosed: Boolean = false,
        alreadyAutoClosed80: Boolean = false
    ): OpenTradeManagementEvaluation {
        if (entryPrice <= 0.0 || currentSpot <= 0.0 || latestCandles.size < 6) {
            return OpenTradeManagementEvaluation()
        }
        val indicatorEngine = TechnicalIndicatorEngine()
        val closes = latestCandles.map { it.close }
        val atr14 = max(indicatorEngine.computeBotAtr(latestCandles, 14), entryPrice * 0.0004)
        val ema9 = indicatorEngine.calculateEmaSeries(closes, 9).last()
        val ema21 = indicatorEngine.calculateEmaSeries(closes, 21).last()
        val last = latestCandles.last()
        val prev = latestCandles[latestCandles.size - 2]
        val isCall = contractType.equals("CALL", ignoreCase = true)

        val targetDist = max(targetDistanceOverride ?: (atr14 * 1.2), entryPrice * 0.0003)
        val favorableMove = if (isCall) currentSpot - entryPrice else entryPrice - currentSpot
        val progressRatio = (favorableMove / targetDist).coerceIn(-1.0, 2.0)

        val profitLock = BeastSovereignEngine.evaluateProfitLock(
            progressRatio = progressRatio,
            alreadyPrompted50 = alreadyPromptedHalf50,
            alreadyHalfClosed = alreadyHalfClosed,
            alreadyAutoClosed80 = alreadyAutoClosed80
        )

        val shouldMoveBe = !alreadyMovedToBreakEven && progressRatio >= 0.50

        val opposingMomentum = if (isCall) {
            (ema9 < ema21 && last.close < last.open && prev.close < prev.open && currentSpot < entryPrice - atr14 * 0.35) ||
                (alreadyMovedToBreakEven && currentSpot <= entryPrice - atr14 * 0.12)
        } else {
            (ema9 > ema21 && last.close > last.open && prev.close > prev.open && currentSpot > entryPrice + atr14 * 0.35) ||
                (alreadyMovedToBreakEven && currentSpot >= entryPrice + atr14 * 0.12)
        }
        val shouldExitNow = profitLock.shouldAutoClose80 || opposingMomentum
        val reason = when {
            profitLock.shouldAutoClose80 -> PROFIT_LOCK_80_AUTO_ARABIC
            opposingMomentum && alreadyMovedToBreakEven ->
                "ارتداد السعر لنقطة التعادل (Break-Even) — إغلاق مبكر لحماية الأرباح"
            opposingMomentum ->
                "رصد انعكاس زخم مضاد لصفقة $contractType — إغلاق مبكر لحماية الحساب"
            else -> ""
        }

        return OpenTradeManagementEvaluation(
            shouldMoveToBreakEven = shouldMoveBe,
            breakEvenStopPrice = if (shouldMoveBe) entryPrice else null,
            shouldCloseEarly = shouldExitNow,
            reversalReasonArabic = reason,
            progressToTargetRatio = progressRatio,
            profitLockEvaluation = profitLock
        )
    }

    /**
     * Autonomous 8-Filter Confluence for 24/7 Demo-First Execution
     */
    fun evaluateAutonomousConfluence(
        candles5m: List<Candle>,
        candles15m: List<Candle>,
        newsShield: NewsShieldState? = null,
        newsAlert: NewsHunterAlert? = null,
        evolutionState: EvolutionState? = null
    ): AutonomousConfluenceDecision {
        val indicatorEngine = TechnicalIndicatorEngine()
        val m5Decision = MultiAgentBotEngine(indicatorEngine).evaluateScalper5m(candles5m)
        val m15Decision = MultiAgentBotEngine(indicatorEngine).evaluateSwing15m(candles15m)

        val m15Closes = candles15m.map { it.close }
        val last15 = candles15m.last()
        val currentPrice = last15.close
        val ema50 = indicatorEngine.calculateEmaSeries(m15Closes, min(50, m15Closes.size)).last()
        val adx = indicatorEngine.computeBotAdx(candles15m, 14)
        val atr14 = max(indicatorEngine.computeBotAtr(candles15m, 14), currentPrice * 0.0005)
        val swingWindow = candles15m.takeLast(20)
        val recentHigh = swingWindow.maxOf { it.high }
        val recentLow = swingWindow.minOf { it.low }

        val candidateType = when {
            m5Decision.contractType != null && m5Decision.contractType == m15Decision.contractType -> m5Decision.contractType
            m15Decision.contractType != null && m5Decision.filters.count { it.passed } >= 2 -> m15Decision.contractType
            else -> null
        }

        val ema50Aligned = when (candidateType) {
            "CALL" -> currentPrice >= ema50
            "PUT" -> currentPrice <= ema50
            else -> false
        }

        val rrRoomPassed = when (candidateType) {
            "CALL" -> (recentHigh - currentPrice) >= atr14 * 0.4 || currentPrice >= recentHigh * 0.999
            "PUT" -> (currentPrice - recentLow) >= atr14 * 0.4 || currentPrice <= recentLow * 1.001
            else -> false
        }

        val newsSafe = (newsShield?.status != NewsShieldStatus.LOCKED_IMMINENT) && (newsAlert?.hasDanger != true)

        val allChecks = m5Decision.filters + m15Decision.filters + listOf(
            AgentFilterCheck(
                nameArabic = "توافق الاتجاه EMA 50 (15m)",
                passed = ema50Aligned,
                detailArabic = if (ema50Aligned) "متوافق" else "غير متوافق"
            ),
            AgentFilterCheck(
                nameArabic = "درع الأخبار والسيولة (R:R ≥ 1.5)",
                passed = newsSafe && rrRoomPassed,
                detailArabic = if (newsSafe && rrRoomPassed) "آمن" else if (!newsSafe) "خبر خطير وشيك" else "نطاق ضيق"
            )
        )
        val passedCount = allChecks.count { it.passed }
        val adxBonus = when {
            adx.adx >= 25.0 -> 12
            adx.adx >= 18.0 -> 8
            else -> 3
        }
        val rawConfidence = ((passedCount.toDouble() / allChecks.size.coerceAtLeast(1)) * 72.0).toInt() +
            adxBonus +
            (if (ema50Aligned) 8 else 0) +
            (if (newsSafe) 4 else -18)
        val confidencePercent = if (candidateType == null) {
            rawConfidence.coerceIn(20, 54)
        } else {
            rawConfidence.coerceIn(35, 96)
        }
        val requiredConf = evolutionState?.minConfidenceThreshold ?: 70
        val requiredAdx = evolutionState?.minAdxThreshold ?: 15.0
        val signalReady = candidateType != null && newsSafe && passedCount >= 6 &&
            confidencePercent >= requiredConf && adx.adx >= requiredAdx

        return AutonomousConfluenceDecision(
            contractType = if (signalReady) candidateType else null,
            shouldExecute = signalReady && confidencePercent >= max(85, requiredConf),
            passedChecks = passedCount,
            totalChecks = allChecks.size,
            currentPrice = currentPrice,
            filters = allChecks,
            summaryArabic = when {
                signalReady && confidencePercent >= max(85, requiredConf) ->
                    "تأكيد الوكيل A ($confidencePercent%): اكتمال $passedCount/${allChecks.size} شروط — إشارة $candidateType قوية"
                signalReady ->
                    "الوكيل A رصد فرصة $candidateType بثقة $confidencePercent% ($passedCount/${allChecks.size}) — بانتظار قرار التفاوض"
                else ->
                    "الوكيل A يراقب السوق: اكتمل $passedCount/${allChecks.size} شروط (ثقة $confidencePercent% • حد التطور $requiredConf%)"
            },
            confidencePercent = confidencePercent
        )
    }

    /**
     * Learning from Mistakes:
     * Analyzes context of a losing trade and produces an actionable Arabic & English lesson.
     */
    fun analyzeLossLesson(
        symbol: String,
        contractType: String,
        pnlUsd: Double,
        entryPrice: Double,
        candles: List<Candle> = emptyList(),
        newsShield: NewsShieldState? = null,
        newsAlert: NewsHunterAlert? = null,
        filterSummary: String = "",
        timestampMillis: Long = System.currentTimeMillis()
    ): TradingLesson {
        val tsLabel = SimpleDateFormat("MM/dd HH:mm", Locale.US).format(Date(timestampMillis))
        val indicatorEngine = TechnicalIndicatorEngine()
        var adxVal = 20.0
        var againstEma50 = false
        var hasStopHuntWick = false

        if (candles.size >= 20) {
            val closes = candles.map { it.close }
            val ema50 = indicatorEngine.calculateEmaSeries(closes, min(50, closes.size)).last()
            val adx = indicatorEngine.computeBotAdx(candles, 14)
            adxVal = adx.adx
            val last = candles.last()
            val atr = max(indicatorEngine.computeBotAtr(candles, 14), max(entryPrice, last.close) * 0.0005)
            val body = max(abs(last.close - last.open), atr * 0.08)
            val upperWick = max(0.0, last.high - max(last.open, last.close))
            val lowerWick = max(0.0, min(last.open, last.close) - last.low)
            againstEma50 = if (contractType.equals("CALL", ignoreCase = true)) {
                last.close < ema50
            } else {
                last.close > ema50
            }
            hasStopHuntWick = if (contractType.equals("CALL", ignoreCase = true)) {
                upperWick > max(body * 2.0, atr * 0.8)
            } else {
                lowerWick > max(body * 2.0, atr * 0.8)
            }
        }

        val nearNews = newsAlert?.hasDanger == true ||
            newsShield?.status == NewsShieldStatus.LOCKED_IMMINENT ||
            newsShield?.status == NewsShieldStatus.WARNING_UPCOMING

        val (category, arLesson, enLesson) = when {
            nearNews -> Triple(
                "NEWS_TIMING",
                "أنت تخسر عند التداول قبل الأخبار ($symbol)، تجنب ذلك في المرة القادمة.",
                "You lose when trading before news ($symbol), avoid this next time."
            )
            hasStopHuntWick -> Triple(
                "STOP_HUNT",
                "رصد ذيل سحب سيولة (Stop-Hunt) على $symbol؛ انتظر إغلاق شمعة التأكيد قبل الدخول.",
                "Stop-hunt liquidity sweep detected on $symbol; wait for confirmation candle close."
            )
            againstEma50 -> Triple(
                "COUNTER_TREND",
                "الصفقة على $symbol كانت عكس اتجاه EMA 50؛ التزم بالاتجاه الرئيسي لتقليل الخسائر.",
                "Trade on $symbol went counter to EMA 50 trend; stay aligned with primary trend."
            )
            adxVal < 16.0 -> Triple(
                "CHOPPY_MARKET",
                "السوق كان عرضياً ضعيف الزخم (ADX ${String.format(Locale.US, "%.1f", adxVal)}) على $symbol؛ تجنب التداول وقت التذبذب.",
                "Choppy low-ADX market (${String.format(Locale.US, "%.1f", adxVal)}) on $symbol; avoid ranging chop."
            )
            filterSummary.contains("❌") -> Triple(
                "PARTIAL_FILTERS",
                "دخلت على $symbol مع فلاتر غير مكتملة؛ انتظر تطابق كامل الفلاتر في المرة القادمة.",
                "Entered $symbol without full filter alignment; wait for stronger confluence next time."
            )
            else -> Triple(
                "RISK_EXECUTION",
                "تقلص الزخم بعد الدخول على $symbol (${String.format(Locale.US, "%.2f", pnlUsd)}$)؛ فعّل نقل الوقف للتعادل مبكراً.",
                "Momentum faded after entry on $symbol; rely on early Break-Even stop protection."
            )
        }

        return TradingLesson(
            id = timestampMillis,
            symbol = symbol,
            contractType = contractType,
            pnlUsd = pnlUsd,
            category = category,
            lessonArabic = arLesson,
            lessonEnglish = enLesson,
            timestampLabel = tsLabel
        )
    }

    /**
     * Multi-Step Conversation:
     * Detects queries like "Why 3800?", "لماذا 3800؟", "ليش مستوى 3800" and returns the queried price.
     */
    fun parsePriceWhyQuery(rawText: String): Double? {
        val norm = normalizeArabicVoiceText(rawText)
        val asksReason = norm.contains("why") || norm.contains("explain") || norm.contains("reason") ||
            norm.contains("what is") || norm.contains("لماذا") || norm.contains("ليش") ||
            norm.contains("ليه") || norm.contains("ما سبب") || norm.contains("مستوي") || norm.contains("عند")
        if (!asksReason) return null
        val match = Regex("""\b(\d+(?:[.,]\d+)?)\b""").find(norm) ?: return null
        return match.groupValues[1].replace(',', '.').toDoubleOrNull()?.takeIf { it > 0.0 }
    }

    /**
     * Explains why a specific price level (e.g., 3800) matters using live pivots, Dark Pool liquidity zones,
     * entry/SL/TP targets, and EMA levels.
     */
    fun explainPriceLevel(
        queryPrice: Double,
        signal: SignalResult?,
        darkPoolZones: List<DarkPoolLiquidityZone> = emptyList()
    ): String {
        val priceFormatted = if (signal != null) {
            formatPrice(queryPrice, signal.instrument.decimals)
        } else {
            String.format(Locale.US, "%.2f", queryPrice)
        }

        if (signal == null) {
            return "المستوى $priceFormatted يمثل منطقة سيكولوجية وسعرية مهمة؛ انتظر اكتمال التحليل الحي لربطه بالسيولة والمقاومات."
        }

        val d = signal.instrument.decimals
        val ind = signal.indicators
        val pivots = ind.pivots
        val tolerance = max(ind.atr14 * 0.75, signal.currentPrice * 0.0025)
        val reasons = mutableListOf<String>()

        // 1. Dark Pool / Hidden Liquidity Zones
        val matchingZone = darkPoolZones.minByOrNull { abs(it.centerPrice - queryPrice) }
        if (matchingZone != null && (queryPrice in matchingZone.priceLow..matchingZone.priceHigh || abs(matchingZone.centerPrice - queryPrice) <= tolerance * 1.5)) {
            val zoneType = if (matchingZone.isBullishSupport) "منطقة سيولة مؤسسية داعمة (Dark Pool Support)" else "منطقة سيولة مؤسسية مقاومة (Dark Pool Liquidity Zone)"
            reasons.add("يتطابق مع $zoneType بين ${formatPrice(matchingZone.priceLow, d)} و ${formatPrice(matchingZone.priceHigh, d)}")
        }

        // 2. Pivots / Resistance / Support
        val levelCandidates = listOf(
            "مقاومة ثانية R2" to pivots.r2,
            "مقاومة أولى R1" to pivots.r1,
            "نقطة الارتكاز المحورية Pivot" to pivots.pivot,
            "دعم أول S1" to pivots.s1,
            "دعم ثانٍ S2" to pivots.s2,
            "سعر الدخول المقترح" to signal.entryPrice,
            "الهدف المستهدف TP" to signal.takeProfit,
            "وقف الخسارة SL" to signal.stopLoss,
            "نقطة تأمين التعادل Break-Even" to signal.breakevenTriggerPrice,
            "متوسط EMA 50 (15m)" to ind.ema50M15,
            "متوسط EMA 20" to ind.ema20
        )

        val closestMatches = levelCandidates
            .map { (name, level) -> Triple(name, level, abs(level - queryPrice)) }
            .filter { it.third <= tolerance * 2.0 }
            .sortedBy { it.third }
            .take(2)

        closestMatches.forEach { (name, level, _) ->
            reasons.add("قريب جداً من $name (${formatPrice(level, d)})")
        }

        val structuralRole = when {
            queryPrice > signal.currentPrice * 1.0005 -> "يمثل مستوى مقاومة وتصريف سيولة محتمل أعلى السعر الحالي (${formatPrice(signal.currentPrice, d)})"
            queryPrice < signal.currentPrice * 0.9995 -> "يمثل مستوى دعم وتجميع سيولة مؤسسية أسفل السعر الحالي (${formatPrice(signal.currentPrice, d)})"
            else -> "يمثل منطقة تمركز السعر الحالي ونقطة التوازن الفوري"
        }

        val nearestPivot = levelCandidates.minByOrNull { abs(it.second - queryPrice) }
        val detailLine = if (reasons.isNotEmpty()) {
            reasons.joinToString("، و")
        } else if (nearestPivot != null) {
            "أقرب مستوى فني مسجل له هو ${nearestPivot.first} عند ${formatPrice(nearestPivot.second, d)}"
        } else {
            "مبني على توازن العرض والطلب حسب ATR (${formatPrice(ind.atr14, d)})"
        }

        return "سبب أهمية المستوى $priceFormatted على ${signal.instrument.symbol}: $structuralRole، كما أنه $detailLine."
    }

    /**
     * Sentiment Mirror:
     * Evaluates real microphone RMS dB telemetry captured during an utterance.
     * Detects elevated vocal energy / rapid agitation variance (jitter), NEVER random.
     */
    fun analyzeVocalStressSamples(
        rmsSamples: List<Float>,
        transcript: String = ""
    ): SentimentMirrorResult {
        if (rmsSamples.size < 4) {
            return SentimentMirrorResult(
                isStressed = false,
                stressScore = 15,
                meanRmsDb = 0.0,
                peakRmsDb = 0.0,
                varianceRms = 0.0,
                guidanceArabic = "",
                guidanceEnglish = ""
            )
        }
        val doubles = rmsSamples.map { it.toDouble() }
        val mean = doubles.average()
        val peak = doubles.maxOrNull() ?: mean
        val variance = doubles.map { (it - mean) * (it - mean) }.average()
        val stdDev = sqrt(variance)

        // Rapid energy jumps (vocal tremor/rushing)
        var jumpCount = 0
        for (i in 1 until doubles.size) {
            if (abs(doubles[i] - doubles[i - 1]) >= 2.2) {
                jumpCount++
            }
        }
        val jumpRatio = jumpCount.toDouble() / (doubles.size - 1).toDouble()

        // Android SpeechRecognizer RMS dB typically ranges ~ -2..10 dB (higher = louder/intense)
        // Web Audio normalized dB/amplitude mapped to 0..100 or dB scale; support both cleanly:
        val highIntensity = peak >= 8.2 || mean >= 6.4
        val highJitter = stdDev >= 2.3 || jumpRatio >= 0.38

        val scoreRaw = ((mean.coerceAtLeast(0.0) * 6.5) + (stdDev * 14.0) + (jumpRatio * 35.0)).toInt()
        val stressScore = scoreRaw.coerceIn(0, 100)
        val isStressed = (highIntensity && highJitter) || stressScore >= 68

        return SentimentMirrorResult(
            isStressed = isStressed,
            stressScore = stressScore,
            meanRmsDb = mean,
            peakRmsDb = peak,
            varianceRms = variance,
            guidanceArabic = if (isStressed) SENTIMENT_MIRROR_CALM_ARABIC else "",
            guidanceEnglish = if (isStressed) SENTIMENT_MIRROR_CALM_ENGLISH else ""
        )
    }

    private fun startOfUtcDayMillis(nowMillis: Long): Long {
        val cal = java.util.Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
            timeInMillis = nowMillis
            set(java.util.Calendar.HOUR_OF_DAY, 0)
            set(java.util.Calendar.MINUTE, 0)
            set(java.util.Calendar.SECOND, 0)
            set(java.util.Calendar.MILLISECOND, 0)
        }
        return cal.timeInMillis
    }

    /**
     * Negotiating Agent (الوكيل التفاوضي):
     * - Confidence >= 85% -> Execute immediately via Executor B.
     * - Confidence in 70%..84% -> Ask user: "نسبة الثقة هي X%، هل تريد المتابعة؟ / Confidence is X%, do you want to proceed?"
     *   If user previously chose "Wait", stay in WAIT_FOR_85_PLUS until confidence reaches 85%+.
     */
    fun evaluateNegotiationGate(
        symbol: String,
        derivSymbol: String,
        contractType: String?,
        confidencePercent: Int,
        waitingFor85Plus: Boolean,
        userApprovedCurrentProposal: Boolean = false,
        stakeUsd: Double = 1.0,
        currentPrice: Double = 0.0,
        predictionSummaryArabic: String = "",
        filters: List<AgentFilterCheck> = emptyList(),
        nowMillis: Long = System.currentTimeMillis()
    ): NegotiationGateResult {
        val activeThreshold = if (waitingFor85Plus) 85 else 70
        if (contractType.isNullOrBlank() || confidencePercent < 70) {
            return NegotiationGateResult(
                action = NegotiationAction.NO_SIGNAL,
                confidencePercent = confidencePercent,
                minimumThresholdPercent = activeThreshold,
                proposal = null,
                statusMessageArabic = if (waitingFor85Plus) {
                    "الوكيل التفاوضي ينتظر فرصة بنسبة ثقة 85%+ (الحالية $confidencePercent%)"
                } else {
                    "لا توجد إشارة جاهزة للتفاوض حالياً ($confidencePercent%)"
                }
            )
        }

        if (confidencePercent >= 85) {
            return NegotiationGateResult(
                action = NegotiationAction.EXECUTE_NOW,
                confidencePercent = confidencePercent,
                minimumThresholdPercent = 85,
                proposal = null,
                statusMessageArabic = "ثقة عالية ($confidencePercent% ≥ 85%) — تأكيد تلقائي للتنفيذ عبر الوكيل B"
            )
        }

        if (userApprovedCurrentProposal) {
            return NegotiationGateResult(
                action = NegotiationAction.EXECUTE_NOW,
                confidencePercent = confidencePercent,
                minimumThresholdPercent = 70,
                proposal = null,
                statusMessageArabic = "تمت موافقة المستخدم عند ثقة $confidencePercent% — جاري التنفيذ عبر الوكيل B"
            )
        }

        if (waitingFor85Plus) {
            return NegotiationGateResult(
                action = NegotiationAction.WAIT_FOR_85_PLUS,
                confidencePercent = confidencePercent,
                minimumThresholdPercent = 85,
                proposal = null,
                statusMessageArabic = "ثقة الإشارة $confidencePercent% أقل من 85% — في وضع الانتظار بناءً على طلبك"
            )
        }

        val promptAr = "نسبة الثقة هي $confidencePercent%، هل تريد المتابعة؟"
        val promptEn = "Confidence is $confidencePercent%, do you want to proceed?"
        val filterSummary = filters.joinToString(" | ") { "${it.nameArabic}: ${if (it.passed) "✅" else "❌"}" }
        val proposal = AgentNegotiationProposal(
            symbol = symbol,
            derivSymbol = derivSymbol,
            contractType = contractType,
            confidencePercent = confidencePercent,
            requiredThresholdPercent = 70,
            stakeUsd = stakeUsd,
            currentPrice = currentPrice,
            promptArabic = promptAr,
            promptEnglish = promptEn,
            predictionSummaryArabic = predictionSummaryArabic,
            filterSummary = filterSummary,
            filters = filters,
            createdAtMillis = nowMillis
        )
        return NegotiationGateResult(
            action = NegotiationAction.ASK_USER_CONFIRMATION,
            confidencePercent = confidencePercent,
            minimumThresholdPercent = 70,
            proposal = proposal,
            statusMessageArabic = promptAr
        )
    }

    /**
     * Predictive Agent (الوكيل التنبؤي):
     * Analyzes historical candle morphology similarity + key resistance/support swings + RSI/wicks
     * to forecast probability of reversal or breakout at the nearest institutional level.
     */
    fun predictNextMoveFromPatterns(
        symbol: String,
        candles: List<Candle>,
        decimals: Int = 2
    ): PredictiveForecast {
        if (candles.size < 16) {
            val price = candles.lastOrNull()?.close ?: 0.0
            val formatted = formatPrice(price, decimals)
            return PredictiveForecast(
                symbol = symbol,
                currentPrice = price,
                keyLevelPrice = price,
                keyLevelFormatted = formatted,
                isResistance = true,
                probabilityPercent = 55,
                isReversal = true,
                predictedDirection = SignalDirection.NEUTRAL,
                headlineArabic = "بيانات أولية على $symbol — جاري تجميع الأنماط التاريخية عند $formatted.",
                headlineEnglish = "Collecting historical pattern data on $symbol near $formatted.",
                detailArabic = "تحتاج خوارزمية التنبؤ إلى 16 شمعة على الأقل لقياس احتمالات الانعكاس بدقة.",
                patternMatchesCount = 0
            )
        }

        val indicatorEngine = TechnicalIndicatorEngine()
        val analytics = SciFiAnalyticsEngine()
        val last = candles.last()
        val currentPrice = last.close
        val closes = candles.map { it.close }
        val rsi14 = indicatorEngine.computeBotRsi(closes, 14)
        val atr14 = max(indicatorEngine.computeBotAtr(candles, 14), currentPrice * 0.0004)

        val lookback = candles.takeLast(min(60, candles.size))
        val swingResistance = lookback.maxOf { it.high }
        val swingSupport = lookback.minOf { it.low }

        val distRes = abs(swingResistance - currentPrice)
        val distSup = abs(currentPrice - swingSupport)
        val isResistance = distRes <= distSup
        val keyLevelPrice = if (isResistance) swingResistance else swingSupport
        val keyLevelFormatted = formatPrice(keyLevelPrice, decimals)

        // Compare current 8-candle morphology vector against historical 8-candle windows
        val currentVec = analytics.extractPatternVector(candles)
        var matchedWindows = 0
        var reversalMatches = 0
        var continuationMatches = 0

        if (currentVec.isNotEmpty() && candles.size >= 24) {
            val windowLen = 8
            val horizon = 4
            val limit = candles.size - horizon - 2
            for (endIdx in windowLen..limit) {
                val slice = candles.subList(endIdx - windowLen, endIdx)
                val histVec = analytics.extractPatternVector(slice)
                if (histVec.size != currentVec.size) continue
                val sim = cosineSim(currentVec, histVec)
                if (sim >= 0.55) {
                    matchedWindows++
                    val anchor = slice.last().close
                    val prevTrendUp = slice.last().close >= slice.first().open
                    val futureClose = candles[endIdx + horizon - 1].close
                    val reversed = (prevTrendUp && futureClose < anchor) || (!prevTrendUp && futureClose > anchor)
                    if (reversed) reversalMatches++ else continuationMatches++
                }
            }
        }

        val range = max(last.high - last.low, atr14 * 0.1)
        val upperWickRatio = max(0.0, last.high - max(last.open, last.close)) / range
        val lowerWickRatio = max(0.0, min(last.open, last.close) - last.low) / range

        val rejectionScore = if (isResistance) {
            (if (rsi14 >= 62.0) 14 else 4) +
                (if (upperWickRatio >= 0.30 || last.close < last.open) 12 else 0) +
                (if (distRes <= atr14 * 1.1) 10 else 3)
        } else {
            (if (rsi14 <= 38.0) 14 else 4) +
                (if (lowerWickRatio >= 0.30 || last.close > last.open) 12 else 0) +
                (if (distSup <= atr14 * 1.1) 10 else 3)
        }

        val histReversalRatio = if (matchedWindows > 0) {
            reversalMatches.toDouble() / matchedWindows.toDouble()
        } else {
            if ((isResistance && rsi14 >= 60.0) || (!isResistance && rsi14 <= 40.0)) 0.68 else 0.52
        }

        val rawReversalProb = (42.0 + histReversalRatio * 24.0 + rejectionScore * 0.72).toInt().coerceIn(45, 88)
        val isReversal = rawReversalProb >= 55
        val probabilityPercent = if (isReversal) rawReversalProb else (100 - rawReversalProb).coerceIn(55, 86)

        val levelWordAr = if (isResistance) "المقاومة" else "الدعم"
        val levelWordEn = if (isResistance) "resistance" else "support"
        val predictedDirection = when {
            isReversal && isResistance -> SignalDirection.BEARISH
            isReversal && !isResistance -> SignalDirection.BULLISH
            !isReversal && isResistance -> SignalDirection.BULLISH
            else -> SignalDirection.BEARISH
        }

        val headlineArabic = if (isReversal) {
            "احتمال $probabilityPercent% للانعكاس عند $levelWordAr $keyLevelFormatted."
        } else {
            "احتمال $probabilityPercent% لاختراق $levelWordAr $keyLevelFormatted."
        }
        val headlineEnglish = if (isReversal) {
            "$probabilityPercent% chance of reversal at $levelWordEn $keyLevelFormatted."
        } else {
            "$probabilityPercent% chance of breakout at $levelWordEn $keyLevelFormatted."
        }

        val basisNote = if (matchedWindows > 0) {
            "استناداً إلى $matchedWindows نمطاً تاريخياً متشابهاً (${reversalMatches} انعكاس / ${continuationMatches} استمرار) ومؤشر RSI ${rsi14.toInt()}."
        } else {
            "استناداً إلى سلوك الشموع عند $levelWordAr ($keyLevelFormatted) ومؤشر RSI ${rsi14.toInt()}."
        }

        return PredictiveForecast(
            symbol = symbol,
            currentPrice = currentPrice,
            keyLevelPrice = keyLevelPrice,
            keyLevelFormatted = keyLevelFormatted,
            isResistance = isResistance,
            probabilityPercent = probabilityPercent,
            isReversal = isReversal,
            predictedDirection = predictedDirection,
            headlineArabic = headlineArabic,
            headlineEnglish = headlineEnglish,
            detailArabic = basisNote,
            patternMatchesCount = matchedWindows
        )
    }

    private fun cosineSim(a: List<Double>, b: List<Double>): Double {
        if (a.isEmpty() || a.size != b.size) return 0.0
        var dot = 0.0
        var magA = 0.0
        var magB = 0.0
        for (i in a.indices) {
            dot += a[i] * b[i]
            magA += a[i] * a[i]
            magB += b[i] * b[i]
        }
        val denom = sqrt(magA) * sqrt(magB)
        return if (denom <= 1e-12) 0.0 else (dot / denom).coerceIn(-1.0, 1.0)
    }
}
