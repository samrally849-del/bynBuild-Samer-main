package com.example.domain

import com.example.central.CentralDecision
import com.example.data.audio.BeastVoiceTone
import com.example.data.audio.normalizeArabicVoiceText
import com.example.model.GatekeeperStatus
import com.example.model.MarketSentimentLevel
import com.example.model.SignalDirection
import com.example.model.SignalResult

const val HONEST_CHOPPY_REFUSAL_ARABIC = "لا، السوق متذبذب، لا تتداول"
const val HONEST_WRONG_DECISION_ARABIC = "لا، هذا قرار خاطئ، أنا أعارضك"

enum class RobotEmotionState(
    val arabicLabel: String
) {
    ANGRY_RED("غاضب • معترض"),
    HAPPY_GREEN("سعيد • متوافق"),
    CALM_BLUE("هادئ • يراقب")
}

data class HonestTradeAssessment(
    val isApproved: Boolean,
    val isChoppyMarket: Boolean,
    val isAgainstTrend: Boolean,
    val emotion: RobotEmotionState,
    val voiceTone: BeastVoiceTone,
    val spokenVerdictArabic: String
)

object BrutalHonestyEngine {

    fun isChoppyMarket(signal: SignalResult?, sentiment: MarketSentimentLevel? = null): Boolean {
        if (sentiment == MarketSentimentLevel.CHOPPY) return true
        if (signal == null) return false
        if (signal.hiveMind?.hasConflict == true) return true
        return signal.direction == SignalDirection.NEUTRAL ||
            signal.indicators.adx14 < 15.0
    }

    fun isBadOrBlockedSetup(signal: SignalResult?, sentiment: MarketSentimentLevel? = null): Boolean {
        if (signal == null) return true
        if (signal.isWeekendClosed) return true
        if (signal.insideCandle?.passesCandleControlGate == false) return true
        if (signal.hiveMind?.decision == CentralDecision.WAIT) return true
        if (isChoppyMarket(signal, sentiment)) return true
        if (signal.isBlockedByGatekeepers || signal.gatekeeperStatus == GatekeeperStatus.BLOCKED) return true
        return false
    }

    /**
     * Evaluates an attempted trade (either directional BUY/SELL or signal-based) with brutal honesty.
     * Never says "Yes" to choppy, blocked, or against-trend setups.
     */
    fun evaluateTradeDecision(
        signal: SignalResult?,
        requestedDirection: SignalDirection? = null,
        sentiment: MarketSentimentLevel? = null,
        hasDangerNews: Boolean = false
    ): HonestTradeAssessment {
        if (signal == null) {
            return HonestTradeAssessment(
                isApproved = false,
                isChoppyMarket = false,
                isAgainstTrend = false,
                emotion = RobotEmotionState.CALM_BLUE,
                voiceTone = BeastVoiceTone.CALM,
                spokenVerdictArabic = "بيست ينتظر وصول بيانات السوق أولاً قبل إعطاء أي موافقة."
            )
        }

        if (signal.isWeekendClosed) {
            return HonestTradeAssessment(
                isApproved = false,
                isChoppyMarket = false,
                isAgainstTrend = false,
                emotion = RobotEmotionState.ANGRY_RED,
                voiceTone = BeastVoiceTone.FIRM_SERIOUS,
                spokenVerdictArabic = "$HONEST_WRONG_DECISION_ARABIC — السوق مغلق حالياً في عطلة نهاية الأسبوع."
            )
        }

        if (hasDangerNews) {
            return HonestTradeAssessment(
                isApproved = false,
                isChoppyMarket = false,
                isAgainstTrend = false,
                emotion = RobotEmotionState.ANGRY_RED,
                voiceTone = BeastVoiceTone.FIRM_SERIOUS,
                spokenVerdictArabic = "$HONEST_WRONG_DECISION_ARABIC — هناك خبر خطير قادم الآن، التداول مخاطرة مرفوضة."
            )
        }

        val insideCandle = signal.insideCandle
        if (insideCandle != null && !insideCandle.passesCandleControlGate) {
            return HonestTradeAssessment(
                isApproved = false,
                isChoppyMarket = false,
                isAgainstTrend = false,
                emotion = RobotEmotionState.ANGRY_RED,
                voiceTone = BeastVoiceTone.FIRM_SERIOUS,
                spokenVerdictArabic = "$HONEST_WRONG_DECISION_ARABIC — نقاط التحكم في الشمعة ${insideCandle.candleScore}/100 (الحد الأدنى الصارم > 80 للتداول)."
            )
        }

        val hive = signal.hiveMind
        if (hive != null && hive.decision == CentralDecision.WAIT) {
            return HonestTradeAssessment(
                isApproved = false,
                isChoppyMarket = hive.hasConflict,
                isAgainstTrend = false,
                emotion = RobotEmotionState.ANGRY_RED,
                voiceTone = BeastVoiceTone.FIRM_SERIOUS,
                spokenVerdictArabic = if (hive.hasConflict) {
                    "$HONEST_CHOPPY_REFUSAL_ARABIC — يوجد تضارب في تصويت العقل الجمعي (${hive.buyVotes} شراء مقابل ${hive.sellVotes} بيع)."
                } else {
                    "$HONEST_WRONG_DECISION_ARABIC — قرار العقل الجمعي هو WAIT (${hive.agreeingCount}/10 بثقة ${hive.confidencePercent}%)."
                }
            )
        }

        if (isChoppyMarket(signal, sentiment)) {
            return HonestTradeAssessment(
                isApproved = false,
                isChoppyMarket = true,
                isAgainstTrend = false,
                emotion = RobotEmotionState.ANGRY_RED,
                voiceTone = BeastVoiceTone.FIRM_SERIOUS,
                spokenVerdictArabic = "$HONEST_CHOPPY_REFUSAL_ARABIC — مؤشر الاتجاه ضعيف (ADX ${signal.indicators.adx14.toInt()}) والسوق غير واضح."
            )
        }

        val targetDir = requestedDirection ?: signal.direction
        val trendBullish = signal.currentPrice >= signal.indicators.ema50M15 &&
            signal.indicators.ema20 >= signal.indicators.ema50
        val trendBearish = signal.currentPrice <= signal.indicators.ema50M15 &&
            signal.indicators.ema20 <= signal.indicators.ema50

        val againstSignal = targetDir != SignalDirection.NEUTRAL &&
            signal.direction != SignalDirection.NEUTRAL &&
            targetDir != signal.direction
        val againstEmaTrend = (targetDir == SignalDirection.BULLISH && trendBearish) ||
            (targetDir == SignalDirection.BEARISH && trendBullish)

        if (againstSignal || againstEmaTrend) {
            val trendWord = if (signal.direction == SignalDirection.BEARISH || trendBearish) "هابط" else "صاعد"
            return HonestTradeAssessment(
                isApproved = false,
                isChoppyMarket = false,
                isAgainstTrend = true,
                emotion = RobotEmotionState.ANGRY_RED,
                voiceTone = BeastVoiceTone.FIRM_SERIOUS,
                spokenVerdictArabic = "$HONEST_WRONG_DECISION_ARABIC — الاتجاه العام $trendWord، والدخول عكس الترند خسارة متوقعة."
            )
        }

        val totalFilters = signal.safetyFilters.size.coerceAtLeast(5)
        val minRequiredFilters = if (totalFilters >= 8) 5 else 3
        if (signal.isBlockedByGatekeepers || signal.safetyPassedCount < minRequiredFilters) {
            return HonestTradeAssessment(
                isApproved = false,
                isChoppyMarket = false,
                isAgainstTrend = false,
                emotion = RobotEmotionState.ANGRY_RED,
                voiceTone = BeastVoiceTone.FIRM_SERIOUS,
                spokenVerdictArabic = "$HONEST_WRONG_DECISION_ARABIC — الفلاتر غير مكتملة (${signal.safetyPassedCount}/$totalFilters) ولن أوافق على صفقة ضعيفة."
            )
        }

        val actionWord = if (targetDir == SignalDirection.BULLISH) "شراء" else "بيع"
        return HonestTradeAssessment(
            isApproved = true,
            isChoppyMarket = false,
            isAgainstTrend = false,
            emotion = RobotEmotionState.HAPPY_GREEN,
            voiceTone = BeastVoiceTone.CHEERFUL,
            spokenVerdictArabic = "ممتاز يا ملك! صفقة $actionWord على ${signal.instrument.arabicName} متوافقة مع الاتجاه والفلاتر (${signal.safetyPassedCount}/$totalFilters) بنسبة ثقة ${signal.confidencePercent}%."
        )
    }

    /**
     * Determines the live facial expression (Angry Red, Happy Green, Calm Blue) for the 3 robot faces.
     */
    fun resolveRobotEmotion(
        signal: SignalResult?,
        sentiment: MarketSentimentLevel,
        hasUserMistakeOrOpposition: Boolean,
        hasDangerNews: Boolean,
        isWaitingOrIdle: Boolean
    ): RobotEmotionState {
        if (hasUserMistakeOrOpposition ||
            hasDangerNews ||
            signal?.insideCandle?.passesCandleControlGate == false ||
            signal?.hiveMind?.hasConflict == true ||
            isChoppyMarket(signal, sentiment)
        ) {
            return RobotEmotionState.ANGRY_RED
        }
        if (signal != null && signal.isBlockedByGatekeepers && !signal.isWeekendClosed) {
            return RobotEmotionState.ANGRY_RED
        }
        if (isWaitingOrIdle || signal == null || signal.isWeekendClosed || signal.hiveMind?.decision == CentralDecision.WAIT) {
            return RobotEmotionState.CALM_BLUE
        }
        if (!signal.isBlockedByGatekeepers &&
            signal.direction != SignalDirection.NEUTRAL &&
            signal.confidencePercent >= 68
        ) {
            return RobotEmotionState.HAPPY_GREEN
        }
        return RobotEmotionState.CALM_BLUE
    }

    fun resolveVoiceToneForText(text: String): BeastVoiceTone {
        if (text.isBlank()) return BeastVoiceTone.CALM
        val norm = normalizeArabicVoiceText(text)
        return when {
            norm.contains("لا تقلق يا ملك") ||
                norm.contains("السوق فيه ربح وخساره") ||
                norm.contains("المهم اننا نتعلم") -> BeastVoiceTone.CALM

            norm.contains("اعارضك") ||
                norm.contains("قرار خاطئ") ||
                norm.contains("لا تتداول") ||
                norm.contains("متذبذب") ||
                norm.contains("خطير") ||
                norm.contains("انت متوتر") ||
                norm.contains("خسرت 5") ||
                norm.contains("اعتذر") ||
                norm.contains("wrong decision") ||
                norm.contains("do not trade") ||
                norm.contains("oppose") -> BeastVoiceTone.FIRM_SERIOUS

            norm.contains("اهلا بك يا ملك") ||
                norm.contains("نكته") ||
                norm.contains("زهقان") ||
                norm.contains("اضحك") ||
                norm.contains("بأحسن حال") ||
                norm.contains("باحسن حال") ||
                norm.contains("لوني المفضل") ||
                norm.contains("ممتاز") ||
                norm.contains("تم التاكيد") ||
                norm.contains("صفقه نظيفه") ||
                norm.contains("حاضر يا ملك") ||
                norm.contains("رابحة") ||
                norm.contains("cheerful") ||
                norm.contains("approved") -> BeastVoiceTone.CHEERFUL

            else -> BeastVoiceTone.CALM
        }
    }
}
