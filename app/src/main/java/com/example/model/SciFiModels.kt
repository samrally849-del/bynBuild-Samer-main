package com.example.model

enum class ProphecyStatus(val arabicLabel: String) {
    PENDING("قيد المتابعة ⏳"),
    CORRECT("نبوءة صحيحة ✅"),
    MISSED("لم تتحقق ❌")
}

data class ProphecyEntry(
    val id: Long,
    val symbol: String,
    val timeframeLabel: String,
    val direction: SignalDirection,
    val confidencePercent: Int,
    val entryPrice: Double,
    val takeProfit: Double,
    val stopLoss: Double,
    val decimals: Int,
    val timestampDisplay: String,
    val status: ProphecyStatus = ProphecyStatus.PENDING
)

data class MonitoredOpenTrade(
    val id: Long,
    val symbol: String,
    val direction: SignalDirection,
    val entryPrice: Double,
    val stopLoss: Double? = null,
    val lotSize: Double = 0.01,
    val isReversingAgainstUser: Boolean = false,
    val alertReasonArabic: String = ""
)

data class VaultEntry(
    val id: Long,
    val title: String,
    val symbol: String,
    val direction: SignalDirection,
    val entryPrice: Double,
    val exitPrice: Double,
    val profitUsd: Double,
    val note: String,
    val savedDateLabel: String
)

data class WhaleLiquidityNode3D(
    val id: String,
    val symbol: String,
    val label: String,
    val x: Float, // -1..1
    val y: Float, // -1..1
    val z: Float, // -1..1
    val intensity: Float, // 0..1
    val volumeUsdMillions: Double,
    val isBullishPool: Boolean
)

data class HeatmapTile(
    val symbol: String,
    val arabicName: String,
    val price: Double,
    val decimals: Int,
    val changePct: Double,
    val direction: SignalDirection,
    val strengthScore: Int, // -100..+100
    val signalLabelArabic: String,
    val gatekeeperPassedCount: Int = 8,
    val isMediumRisk: Boolean = false
)

data class NewsHunterAlert(
    val hasDanger: Boolean,
    val matchedKeyword: String?,
    val headline: String,
    val source: String,
    val severityArabic: String,
    val voiceWarningArabic: String,
    val informantVoiceWarningArabic: String = "يا ملك، هناك خبر خطير قادم، لا تتداول!"
)

data class DreamProjectionPoint(
    val monthIndex: Int,
    val label: String,
    val balanceUsd: Double
)

data class DreamProjectionResult(
    val startingBalanceUsd: Double,
    val oneYearBalanceUsd: Double,
    val winRatePercent: Double,
    val monthlyGrowthPercent: Double,
    val curvePoints: List<DreamProjectionPoint>,
    val summaryArabic: String
)

enum class TwinEmotionalState(val arabicLabel: String) {
    DISCIPLINED("منضبط ومستقر 🟢"),
    CAUTIOUS("متوتر قليلاً — التزم بالخطة 🟡"),
    EMOTIONAL("تداول عاطفي خطير 🔴")
}

data class DigitalTwinProfile(
    val emotionalState: TwinEmotionalState,
    val emotionalRiskScore: Int, // 0..100
    val winCount: Int,
    val lossCount: Int,
    val consecutiveLosses: Int,
    val warningArabic: String,
    val coachingTipArabic: String,
    val vocalStressScore: Int = 0,
    val isStressInterventionActive: Boolean = false,
    val stressStopMessageArabic: String = ""
)

data class OracleScenario(
    val upProbabilityPercent: Int,
    val upTargetPrice: Double,
    val downProbabilityPercent: Int,
    val downTargetPrice: Double,
    val choppyProbabilityPercent: Int = 12,
    val choppyLowPrice: Double = 0.0,
    val choppyHighPrice: Double = 0.0,
    val currentPrice: Double,
    val decimals: Int,
    val symbol: String,
    val summaryArabic: String
)

data class DarkPoolLiquidityZone(
    val priceLow: Double,
    val priceHigh: Double,
    val centerPrice: Double,
    val strength: Float, // 0..1
    val isBullishSupport: Boolean,
    val label: String
)

data class TimeLockState(
    val consecutiveLosses: Int = 0,
    val lockedUntilMillis: Long = 0L
) {
    fun isLocked(nowMillis: Long = System.currentTimeMillis()): Boolean = lockedUntilMillis > nowMillis

    fun remainingMillis(nowMillis: Long = System.currentTimeMillis()): Long =
        (lockedUntilMillis - nowMillis).coerceAtLeast(0L)
}

data class RoyalDecreeState(
    val isActive: Boolean,
    val headlineArabic: String,
    val subDetailArabic: String,
    val symbol: String,
    val confidencePercent: Int,
    val isBullish: Boolean,
    val whaleDetected: Boolean
)

data class ThroneWisdom(
    val titleArabic: String,
    val adviceArabic: String,
    val focusTagArabic: String
)

data class MultiDimensionalPrediction(
    val symbol: String,
    val targetPrice: Double,
    val decimals: Int,
    val expectedCandles: Int,
    val expectedMinutes: Int,
    val etaDisplayArabic: String,
    val pullbackProbabilityPercent: Int,
    val pullbackZonePrice: Double,
    val pullbackDetailArabic: String
)

data class KineticPatternRecord(
    val id: String,
    val symbol: String,
    val timeframeLabel: String,
    val dateLabel: String,
    val signatureVector: List<Double>,
    val pipMove: Int,
    val isBullishMove: Boolean
)

data class KineticMemoryMatch(
    val matchedDate: String,
    val similarityPercent: Int,
    val pipMove: Int,
    val isBullishMove: Boolean,
    val summaryMessageArabic: String,
    val isFromStoredMemory: Boolean
)

data class SmartMoneyPulse(
    val pulseScore: Int, // 0..100
    val buyingPressurePercent: Int,
    val sellingPressurePercent: Int,
    val labelArabic: String,
    val detailArabic: String
)

data class InternalChatMessage(
    val id: Long,
    val isUser: Boolean,
    val text: String,
    val timestampDisplay: String,
    val symbol: String? = null,
    val timeframeLabel: String? = null,
    val signalDirection: SignalDirection? = null,
    val confidencePercent: Int? = null,
    val entryPrice: String? = null,
    val stopLoss: String? = null,
    val takeProfit: String? = null,
    val safetyPassedCount: Int? = null,
    val reasonText: String? = null,
    val isBlocked: Boolean = false,
    val isWeekendClosed: Boolean = false,
    val isMediumRisk: Boolean = false
)
