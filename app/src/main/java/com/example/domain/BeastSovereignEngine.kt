package com.example.domain

import com.example.data.audio.normalizeArabicVoiceText
import com.example.model.Candle
import com.example.model.SignalDirection
import com.example.model.SignalResult
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

const val BEAST_IDENTITY_NAME = "Beast"
const val BEAST_IDENTITY_ARABIC = "بيست"
const val KING_TITLE_ENGLISH = "The King"
const val KING_TITLE_ARABIC = "الملك"

const val SUBCONSCIOUS_RETENTION_MILLIS = 30L * 24L * 60L * 60L * 1000L
const val MAX_SUBCONSCIOUS_MEMORY_ENTRIES = 600

const val INTUITION_WARNING_ARABIC = "عندي إحساس أن السوق سينعكس، دعنا ننتظر."
const val INTUITION_WARNING_ENGLISH = "I have a feeling the market will reverse, let's wait."

const val NIGHT_VISION_WATCHMAN_ARABIC = "السوق نائم، أنا أراقب من أجلك"
const val INFORMANT_DANGER_VOICE_ARABIC = "يا ملك، هناك خبر خطير قادم، لا تتداول!"

const val PROFIT_LOCK_ASK_HALF_ARABIC =
    "يا ملك، وصلت الصفقة إلى 50% من الهدف — هل تريد إغلاق النصف وتأمين الأرباح؟"
const val PROFIT_LOCK_80_AUTO_ARABIC = "أخذت أرباحك، السوق لا يرحم"
const val DIGITAL_TWIN_STRESS_STOP_ARABIC = "أنت متوتر، دعنا نتوقف"

// 1. Self-Awareness (الوعي الذاتي)
data class BeastApologyRecord(
    val id: Long,
    val symbol: String,
    val reasonCategory: String,
    val apologyArabic: String,
    val apologyEnglish: String,
    val lessonArabic: String,
    val timestampDisplay: String
)

data class BeastSelfAwarenessProfile(
    val agentName: String = BEAST_IDENTITY_NAME,
    val agentArabicName: String = BEAST_IDENTITY_ARABIC,
    val userTitleArabic: String = KING_TITLE_ARABIC,
    val userTitleEnglish: String = KING_TITLE_ENGLISH,
    val identityGreetingArabic: String = "أنا بيست، في خدمتك يا ملك.",
    val mistakesCount: Int = 0,
    val lessonsLearnedCount: Int = 0,
    val latestApology: BeastApologyRecord? = null
)

// 2. Subconscious Memory (العقل الباطن - 30+ يوم)
enum class SubconsciousMemoryType(val arabicLabel: String) {
    CONVERSATION("محادثة"),
    SIGNAL("إشارة"),
    PREDICTION("تنبؤ"),
    APOLOGY("اعتذار وتعلّم")
}

data class SubconsciousMemoryEntry(
    val id: Long,
    val type: SubconsciousMemoryType,
    val symbol: String? = null,
    val title: String,
    val content: String,
    val timestampMillis: Long,
    val timestampDisplay: String
)

// 3. Intuition (الحدس)
data class IntuitionWarningState(
    val hasWarning: Boolean = false,
    val anomalyScore: Int = 0, // 0..100
    val reasonArabic: String = "",
    val messageArabic: String = "",
    val messageEnglish: String = ""
)

// 4. Evolution (التطور التلقائي من كل صفقة)
data class EvolutionState(
    val totalEvaluatedTrades: Int = 0,
    val wins: Int = 0,
    val losses: Int = 0,
    val winRatePercent: Int = 0,
    val minConfidenceThreshold: Int = 72,
    val minAdxThreshold: Double = 16.0,
    val preferredTimeframeLabel: String = "15m",
    val riskMultiplier: Double = 1.0,
    val fiveMinWins: Int = 0,
    val fiveMinTotal: Int = 0,
    val fifteenMinWins: Int = 0,
    val fifteenMinTotal: Int = 0,
    val generationLevel: Int = 1,
    val lastAdjustmentArabic: String = "الاستراتيجية في نقطة التوازن الابتدائية (ثقة ≥ 72% • ADX ≥ 16.0)."
)

// 5. Night Vision (الرؤية الليلية - وضع الحارس)
data class NightVisionState(
    val isWatchmanMode: Boolean = false,
    val utcHour: Int = 12,
    val sessionLabelArabic: String = "جلسة نشطة",
    val messageArabic: String = "",
    val signalsSuppressed: Boolean = false,
    val volatilityRatio: Double = 1.0
)

// 7. Profit Lock (قفل الأرباح 50% / 80%)
enum class ProfitLockStage {
    NONE,
    ASK_CLOSE_HALF_50,
    HALF_CLOSED_BE,
    AUTO_CLOSED_80
}

data class ProfitLockEvaluation(
    val stage: ProfitLockStage = ProfitLockStage.NONE,
    val progressPercent: Int = 0,
    val shouldPromptHalfClose: Boolean = false,
    val shouldAutoClose80: Boolean = false,
    val promptArabic: String = "",
    val autoCloseMessageArabic: String = ""
)

object BeastSovereignEngine {

    /**
     * 1. Self-Awareness: Beast explicitly addresses the user as "The King / يا ملك",
     * apologizes when a mistake/loss happens, and binds the concrete lesson learned.
     */
    fun createMistakeApology(
        symbol: String,
        lesson: TradingLesson,
        nowMillis: Long = System.currentTimeMillis()
    ): BeastApologyRecord {
        val tsLabel = SimpleDateFormat("MM/dd HH:mm", Locale.US).format(Date(nowMillis))
        val cleanSym = symbol.ifBlank { "السوق" }
        return BeastApologyRecord(
            id = nowMillis,
            symbol = cleanSym,
            reasonCategory = lesson.category,
            apologyArabic = "أنا بيست، أعتذر لك يا ملك عن الخطأ في $cleanSym. تعلّمت أن: ${lesson.lessonArabic}",
            apologyEnglish = "I am Beast, I apologize to you, The King, for the mistake on $cleanSym. Lesson learned: ${lesson.lessonEnglish}",
            lessonArabic = lesson.lessonArabic,
            timestampDisplay = tsLabel
        )
    }

    fun buildSelfAwarenessProfile(
        apologies: List<BeastApologyRecord>,
        lessons: List<TradingLesson>
    ): BeastSelfAwarenessProfile {
        val latest = apologies.firstOrNull()
        val greeting = if (latest != null) {
            "أنا بيست، حارس عرشك يا ملك — تعلّمت ${lessons.size} دروس لأحميك من الأخطاء السابقة."
        } else {
            "أنا بيست، المساعد السيادي لـ «الملك» — أتعلم من كل قرار وأعتذر فوراً إذا أخطأت."
        }
        return BeastSelfAwarenessProfile(
            agentName = BEAST_IDENTITY_NAME,
            agentArabicName = BEAST_IDENTITY_ARABIC,
            userTitleArabic = KING_TITLE_ARABIC,
            userTitleEnglish = KING_TITLE_ENGLISH,
            identityGreetingArabic = greeting,
            mistakesCount = apologies.size,
            lessonsLearnedCount = lessons.size,
            latestApology = latest
        )
    }

    /**
     * 2. Subconscious Memory: Retains conversations, signals, predictions, and apologies for >= 30 days.
     */
    fun pruneOlderThan30Days(
        entries: List<SubconsciousMemoryEntry>,
        nowMillis: Long = System.currentTimeMillis()
    ): List<SubconsciousMemoryEntry> {
        val cutoff = nowMillis - SUBCONSCIOUS_RETENTION_MILLIS
        return entries
            .filter { it.timestampMillis >= cutoff }
            .sortedByDescending { it.timestampMillis }
            .take(MAX_SUBCONSCIOUS_MEMORY_ENTRIES)
    }

    fun appendSubconsciousMemory(
        existing: List<SubconsciousMemoryEntry>,
        newEntry: SubconsciousMemoryEntry,
        nowMillis: Long = System.currentTimeMillis()
    ): List<SubconsciousMemoryEntry> {
        val merged = listOf(newEntry) + existing.filterNot { it.id == newEntry.id }
        return pruneOlderThan30Days(merged, nowMillis)
    }

    fun isSubconsciousRecallQuery(rawText: String): Boolean {
        val norm = normalizeArabicVoiceText(rawText)
        return norm.contains("عقل باطن") ||
            norm.contains("العقل الباطن") ||
            norm.contains("تتذكر") ||
            norm.contains("تذكر") ||
            norm.contains("ذاكر") ||
            norm.contains("سجل 30") ||
            norm.contains("قبل ايام") ||
            norm.contains("الشهر الماضي") ||
            norm.contains("الاسبوع الماضي") ||
            norm.contains("اشارات سابقه") ||
            norm.contains("تنبؤات سابقه") ||
            norm.contains("recall") ||
            norm.contains("subconscious") ||
            norm.contains("what did you predict") ||
            norm.contains("remember")
    }

    fun recallSubconsciousMemories(
        query: String,
        entries: List<SubconsciousMemoryEntry>,
        nowMillis: Long = System.currentTimeMillis(),
        limit: Int = 5
    ): List<SubconsciousMemoryEntry> {
        val active30Days = pruneOlderThan30Days(entries, nowMillis)
        if (active30Days.isEmpty()) return emptyList()

        val norm = normalizeArabicVoiceText(query)
        val filterType: SubconsciousMemoryType? = when {
            norm.contains("تنبؤ") || norm.contains("نبوء") || norm.contains("predict") || norm.contains("prophec") ->
                SubconsciousMemoryType.PREDICTION
            norm.contains("اشار") || norm.contains("تحليل") || norm.contains("signal") ->
                SubconsciousMemoryType.SIGNAL
            norm.contains("محادث") || norm.contains("كلام") || norm.contains("دردش") || norm.contains("chat") || norm.contains("convers") ->
                SubconsciousMemoryType.CONVERSATION
            norm.contains("خطا") || norm.contains("اعتذ") || norm.contains("apolog") ->
                SubconsciousMemoryType.APOLOGY
            else -> null
        }

        val tokens = norm.split(' ')
            .map { it.trim() }
            .filter {
                it.length >= 2 && it !in setOf(
                    "تذكر", "تتذكر", "ماذا", "عقل", "الباطن", "باست", "بيست", "اذكر", "لي",
                    "عن", "في", "من", "الي", "هل", "يا", "ملك", "recall", "remember", "memory", "subconscious"
                )
            }

        val typeFiltered = if (filterType != null) {
            active30Days.filter { it.type == filterType }.ifEmpty { active30Days }
        } else {
            active30Days
        }

        if (tokens.isEmpty()) {
            return typeFiltered.take(limit)
        }

        val scored = typeFiltered.map { entry ->
            val haystack = normalizeArabicVoiceText(
                "${entry.symbol.orEmpty()} ${entry.title} ${entry.content} ${entry.type.arabicLabel}"
            )
            val hits = tokens.count { tok -> haystack.contains(tok) }
            entry to hits
        }

        val matched = scored.filter { it.second > 0 }
            .sortedByDescending { it.second }
            .map { it.first }

        return if (matched.isNotEmpty()) matched.take(limit) else typeFiltered.take(limit)
    }

    fun formatSubconsciousRecallReply(
        query: String,
        entries: List<SubconsciousMemoryEntry>,
        nowMillis: Long = System.currentTimeMillis()
    ): String {
        val valid30 = pruneOlderThan30Days(entries, nowMillis)
        if (valid30.isEmpty()) {
            return "يا ملك، العقل الباطن لبيست جاهز الآن لحفظ جميع محادثاتك وإشاراتك وتنبؤاتك لمدة 30 يوماً كاملة؛ لم تُسجل ذكريات كافية بعد."
        }
        val matches = recallSubconsciousMemories(query, valid30, nowMillis, limit = 5)
        return buildString {
            appendLine("🧠 ذاكرة العقل الباطن لبيست (محفوظة لـ 30 يوماً • إجمالي ${valid30.size} سجل) — تحت أمرك يا ملك:")
            matches.forEachIndexed { idx, item ->
                val symPrefix = item.symbol?.let { "[$it] " } ?: ""
                appendLine("${idx + 1}. (${item.type.arabicLabel} • ${item.timestampDisplay}) $symPrefix${item.title}: ${item.content.take(120)}")
            }
        }.trim()
    }

    /**
     * 3. Intuition (الحدس): Detects unusual/anomalous market behavior even without a clear signal
     * (wick exhaustion spikes, spread shocks, momentum divergence, climax stalling).
     */
    fun evaluateMarketIntuition(
        candles: List<Candle>,
        spreadValue: Double = 0.0,
        typicalSpread: Double = 0.0,
        signal: SignalResult? = null
    ): IntuitionWarningState {
        if (candles.size < 12) return IntuitionWarningState()

        val recent = candles.takeLast(20)
        val baselineRanges = recent.dropLast(2).map { abs(it.high - it.low) }
        val avgRange = baselineRanges.average().coerceAtLeast(1e-6)
        val last = recent.last()
        val prev = recent[recent.size - 2]

        val lastRange = abs(last.high - last.low)
        val lastBody = abs(last.close - last.open).coerceAtLeast(avgRange * 0.04)
        val upperWick = max(0.0, last.high - max(last.open, last.close))
        val lowerWick = max(0.0, min(last.open, last.close) - last.low)
        val maxWick = max(upperWick, lowerWick)
        val wickToBody = maxWick / lastBody

        var score = 0
        val reasons = mutableListOf<String>()

        if (maxWick >= avgRange * 1.45 && wickToBody >= 2.2) {
            score += 36
            reasons.add("ذيل رفض حاد يكشف فخ سيولة")
        }
        if (lastRange >= avgRange * 2.25 && abs(last.close - last.open) < lastRange * 0.42) {
            score += 28
            reasons.add("تمدد سعري مفاجئ دون إغلاق حاسم")
        }
        if (typicalSpread > 0.0 && spreadValue >= typicalSpread * 2.4) {
            score += 24
            reasons.add("اتساع سبريد غير اعتيادي")
        }

        // Climax exhaustion vs opposite bar or RSI stretch
        val bullThenBearExhaustion = prev.close > prev.open &&
            last.close < last.open &&
            abs(prev.close - prev.open) >= avgRange * 1.15 &&
            last.close <= (prev.open + prev.close) * 0.55
        val bearThenBullExhaustion = prev.close < prev.open &&
            last.close > last.open &&
            abs(prev.close - prev.open) >= avgRange * 1.15 &&
            last.close >= (prev.open + prev.close) * 0.45
        if (bullThenBearExhaustion || bearThenBullExhaustion) {
            score += 32
            reasons.add("انقلاب مفاجئ بعد شمعة اندفاع")
        }

        val rsi = signal?.indicators?.rsi14
        if (rsi != null && ((rsi >= 72.0 && upperWick > lowerWick) || (rsi <= 28.0 && lowerWick > upperWick))) {
            score += 26
            reasons.add("تشبع حاد (${rsi.roundToInt()}) مع رفض ذيل")
        }

        val clampedScore = score.coerceIn(0, 100)
        val triggered = clampedScore >= 55

        return IntuitionWarningState(
            hasWarning = triggered,
            anomalyScore = clampedScore,
            reasonArabic = if (reasons.isNotEmpty()) reasons.joinToString(" + ") else "حركة السوق طبيعية حالياً",
            messageArabic = if (triggered) INTUITION_WARNING_ARABIC else "",
            messageEnglish = if (triggered) INTUITION_WARNING_ENGLISH else ""
        )
    }

    /**
     * 4. Evolution (التطور): Adapts strategy thresholds automatically on EVERY closed trade (win OR loss).
     */
    fun evolveStrategyAfterTrade(
        current: EvolutionState,
        isWin: Boolean,
        timeframeLabel: String,
        adxAtEntry: Double? = null,
        confidenceAtEntry: Int? = null
    ): EvolutionState {
        val nextTotal = current.totalEvaluatedTrades + 1
        val nextWins = current.wins + if (isWin) 1 else 0
        val nextLosses = current.losses + if (!isWin) 1 else 0
        val nextWr = ((nextWins.toDouble() / nextTotal.toDouble()) * 100.0).roundToInt().coerceIn(0, 100)

        val isFiveMin = timeframeLabel.contains("5", ignoreCase = true)
        val next5Total = current.fiveMinTotal + if (isFiveMin) 1 else 0
        val next5Wins = current.fiveMinWins + if (isFiveMin && isWin) 1 else 0
        val next15Total = current.fifteenMinTotal + if (!isFiveMin) 1 else 0
        val next15Wins = current.fifteenMinWins + if (!isFiveMin && isWin) 1 else 0

        val nextMinConf = if (isWin) {
            (current.minConfidenceThreshold - 1).coerceIn(66, 88)
        } else {
            val bump = if (confidenceAtEntry != null && confidenceAtEntry < current.minConfidenceThreshold + 4) 3 else 2
            (current.minConfidenceThreshold + bump).coerceIn(66, 88)
        }

        val nextMinAdx = if (isWin) {
            ((current.minAdxThreshold - 0.3) * 10.0).roundToInt() / 10.0
        } else {
            val bumpAdx = if (adxAtEntry != null && adxAtEntry < 18.0) 1.0 else 0.7
            ((current.minAdxThreshold + bumpAdx) * 10.0).roundToInt() / 10.0
        }.coerceIn(15.0, 24.0)

        val nextRiskMult = if (isWin) {
            ((current.riskMultiplier + 0.06) * 100.0).roundToInt() / 100.0
        } else {
            ((current.riskMultiplier - 0.12) * 100.0).roundToInt() / 100.0
        }.coerceIn(0.50, 1.50)

        val wr5 = if (next5Total >= 2) next5Wins.toDouble() / next5Total.toDouble() else -1.0
        val wr15 = if (next15Total >= 2) next15Wins.toDouble() / next15Total.toDouble() else -1.0
        val nextPrefTf = when {
            wr5 >= 0.0 && wr15 >= 0.0 -> if (wr5 > wr15 + 0.05) "5m" else "15m"
            wr5 >= 0.60 -> "5m"
            else -> "15m"
        }

        val nextGen = 1 + (nextTotal / 3)
        val note = if (isWin) {
            "تطوّر الجيل $nextGen بعد صفقة رابحة: رفع معامل اللوت إلى ${nextRiskMult}x وتثبيت حد الثقة $nextMinConf% (الفريم الأفضل: $nextPrefTf)."
        } else {
            "تطوّر الجيل $nextGen بعد خسارة: تشديد الثقة المطلوبة إلى $nextMinConf% ورفع ADX إلى ${String.format(Locale.US, "%.1f", nextMinAdx)} وخفض المخاطرة إلى ${nextRiskMult}x."
        }

        return EvolutionState(
            totalEvaluatedTrades = nextTotal,
            wins = nextWins,
            losses = nextLosses,
            winRatePercent = nextWr,
            minConfidenceThreshold = nextMinConf,
            minAdxThreshold = nextMinAdx,
            preferredTimeframeLabel = nextPrefTf,
            riskMultiplier = nextRiskMult,
            fiveMinWins = next5Wins,
            fiveMinTotal = next5Total,
            fifteenMinWins = next15Wins,
            fifteenMinTotal = next15Total,
            generationLevel = nextGen,
            lastAdjustmentArabic = note
        )
    }

    /**
     * 5. Night Vision (الرؤية الليلية): Quiet Sydney/Tokyo session (22:00 - 06:00 UTC) enters Watchman Mode,
     * halts/suppresses signal issuance, and displays/speaks "السوق نائم، أنا أراقب من أجلك".
     */
    fun evaluateNightVision(
        utcHour: Int,
        candles: List<Candle> = emptyList(),
        isWatchmanOverrideEnabled: Boolean? = null
    ): NightVisionState {
        val cleanHour = ((utcHour % 24) + 24) % 24
        val inSydneyTokyoWindow = cleanHour >= 22 || cleanHour < 6

        val volRatio = if (candles.size >= 16) {
            val base = candles.dropLast(4).takeLast(12).map { abs(it.high - it.low) }.average().coerceAtLeast(1e-6)
            val recent = candles.takeLast(4).map { abs(it.high - it.low) }.average()
            (recent / base).coerceIn(0.1, 3.0)
        } else {
            1.0
        }

        val quietVol = candles.size >= 16 && volRatio <= 0.65 && (cleanHour in 20..23 || cleanHour in 0..6)
        val watchman = when (isWatchmanOverrideEnabled) {
            true -> true
            false -> false
            null -> inSydneyTokyoWindow || quietVol
        }

        val sessionLabel = when {
            cleanHour >= 22 || cleanHour < 6 -> "جلسة سيدني / طوكيو الليلية"
            cleanHour in 7..12 -> "جلسة لندن"
            cleanHour in 13..20 -> "جلسة نيويورك"
            else -> "تبديل الجلسات الهادئ"
        }

        return NightVisionState(
            isWatchmanMode = watchman,
            utcHour = cleanHour,
            sessionLabelArabic = sessionLabel,
            messageArabic = if (watchman) NIGHT_VISION_WATCHMAN_ARABIC else "السيولة نشطة — بيست يقتنص الفرص الآن",
            signalsSuppressed = watchman,
            volatilityRatio = volRatio
        )
    }

    /**
     * 7. Profit Lock (قفل الأرباح):
     * - >= 50% target: ask user to close half & move SL to Break-Even
     * - >= 80% target: auto-close remaining position & announce "أخذت أرباحك، السوق لا يرحم"
     */
    fun evaluateProfitLock(
        progressRatio: Double,
        alreadyPrompted50: Boolean,
        alreadyHalfClosed: Boolean,
        alreadyAutoClosed80: Boolean
    ): ProfitLockEvaluation {
        val pct = (progressRatio * 100.0).roundToInt().coerceIn(-100, 200)
        return when {
            !alreadyAutoClosed80 && progressRatio >= 0.80 -> ProfitLockEvaluation(
                stage = ProfitLockStage.AUTO_CLOSED_80,
                progressPercent = pct,
                shouldPromptHalfClose = false,
                shouldAutoClose80 = true,
                promptArabic = "",
                autoCloseMessageArabic = PROFIT_LOCK_80_AUTO_ARABIC
            )
            !alreadyHalfClosed && !alreadyPrompted50 && progressRatio >= 0.50 -> ProfitLockEvaluation(
                stage = ProfitLockStage.ASK_CLOSE_HALF_50,
                progressPercent = pct,
                shouldPromptHalfClose = true,
                shouldAutoClose80 = false,
                promptArabic = PROFIT_LOCK_ASK_HALF_ARABIC,
                autoCloseMessageArabic = ""
            )
            alreadyHalfClosed -> ProfitLockEvaluation(
                stage = ProfitLockStage.HALF_CLOSED_BE,
                progressPercent = pct,
                shouldPromptHalfClose = false,
                shouldAutoClose80 = false
            )
            else -> ProfitLockEvaluation(
                stage = ProfitLockStage.NONE,
                progressPercent = pct,
                shouldPromptHalfClose = false,
                shouldAutoClose80 = false
            )
        }
    }
}
