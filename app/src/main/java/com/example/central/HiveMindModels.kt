package com.example.central

/**
 * الوكلاء العشرة المتخصصون في العقل الجمعي (Hive Mind - 10 Specialized Agents).
 */
enum class HiveAgentId(
    val orderIndex: Int,
    val englishTitle: String,
    val arabicTitle: String,
    val specialtyArabic: String
) {
    TREND(1, "Trend Agent", "وكيل الاتجاه", "EMA 200 + ADX"),
    MOMENTUM(2, "Momentum Agent", "وكيل الزخم", "RSI + MACD"),
    WHALE(3, "Whale Agent", "وكيل الحيتان", "السيولة المخفية"),
    CANDLE(4, "Candle Agent", "وكيل الشموع", "الأنماط + تشريح الشمعة"),
    NEWS(5, "News Agent", "وكيل الأخبار", "المفكرة الاقتصادية"),
    LIQUIDITY(6, "Liquidity Agent", "وكيل السيولة", "Order Blocks"),
    SESSION(7, "Session Agent", "وكيل الجلسات", "لندن / نيويورك"),
    RISK(8, "Risk Agent", "وكيل المخاطر", "R:R + التحكم بالشمعة"),
    CROWD(9, "Crowd Agent", "وكيل القطيع", "معنويات السوق"),
    MEMORY(10, "Memory Agent", "وكيل الذاكرة", "الأنماط التاريخية + SQLite")
}

enum class HiveVote(val arabicLabel: String) {
    BUY("شراء"),
    SELL("بيع"),
    WAIT("انتظار")
}

data class HiveAgentVote(
    val agent: HiveAgentId,
    val vote: HiveVote,
    val reasonArabic: String,
    val scoreWeight: Double = 1.0
)

data class HiveMindReport(
    val symbol: String = "XAU/USD",
    val votes: List<HiveAgentVote> = emptyList(),
    val buyVotes: Int = 0,
    val sellVotes: Int = 0,
    val waitVotes: Int = 0,
    val agreeingCount: Int = 0,
    val totalAgents: Int = 10,
    val hasConflict: Boolean = false,
    val rawConsensusConfidencePercent: Int = 0,
    val confidencePercent: Int = 0,
    val rawMajorityDecision: CentralDecision = CentralDecision.WAIT,
    val decision: CentralDecision = CentralDecision.WAIT,
    val candleScore: Int = 0,
    val candleGateBlocked: Boolean = false,
    val decisionReasonArabic: String = "العقل الجمعي في وضع المراقبة (WAIT).",
    val evaluatedAtMillis: Long = System.currentTimeMillis()
) {
    val isSoleTruthBuyOrSell: Boolean
        get() = decision == CentralDecision.BUY || decision == CentralDecision.SELL
}
