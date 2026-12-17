package com.example.central

import com.example.data.local.AnalysisSnapshotEntity
import com.example.data.local.FilterWeightEntity
import com.example.model.Candle
import com.example.model.ConfidenceBoosterBreakdown
import com.example.model.InsideCandleAnalysis
import com.example.model.SafetyFilterResult
import com.example.model.SignalResult
import com.example.model.Timeframe

enum class CentralDecision(val arabicTitle: String) {
    BUY("شراء (BUY)"),
    SELL("بيع (SELL)"),
    WAIT("انتظار (WAIT)")
}

data class CentralSecurityStatus(
    val faceIdEnrolled: Boolean = false,
    val voiceprintEnrolled: Boolean = false,
    val aes256Active: Boolean = true,
    val isVaultUnlocked: Boolean = true,
    val isVaultConfigured: Boolean = false,
    val flagSecureEnabled: Boolean = false,
    val isDeviceIntegritySafe: Boolean = true
) {
    val canExecuteLiveTrades: Boolean
        get() = isDeviceIntegritySafe && (!isVaultConfigured || isVaultUnlocked)

    val summaryArabic: String
        get() = buildString {
            append(if (faceIdEnrolled) "FaceID ✅" else "FaceID ⏳")
            append(" • ")
            append(if (voiceprintEnrolled) "صوت ✅" else "صوت ⏳")
            append(" • ")
            append(if (aes256Active) "AES-256 ✅" else "AES-256 ⚠️")
            append(" • ")
            append(if (flagSecureEnabled) "FLAG_SECURE 🔒" else "لقطات مفتوحة 🔓")
        }
}

data class CentralExecutionOutcome(
    val executed: Boolean,
    val contractId: String? = null,
    val statusArabic: String,
    val entrySpot: Double = 0.0,
    val stakeUsd: Double = 0.0
)

data class CentralPipelineResult(
    val signal: SignalResult,
    val candles: List<Candle>,
    val decision: CentralDecision,
    val weightedConfidencePercent: Int,
    val brokerReferencePrice: Double? = null,
    val reversalWarningsCount: Int = 0,
    val executionOutcome: CentralExecutionOutcome? = null,
    val insideCandleAnalysis: InsideCandleAnalysis? = null,
    val hiveMindReport: HiveMindReport? = null
)

data class CentralEngineSnapshot(
    val isRunningCycle: Boolean = false,
    val activeSymbol: String = "XAU/USD",
    val activeTimeframe: Timeframe = Timeframe.H1,
    // Layer 1: Data Layer
    val dataSourceBadge: String = "DERIV",
    val lastDataFetchMillis: Long = 0L,
    val storedCandlesCount: Int = 0,
    val multiTimeframeReadyCount: Int = 0,
    // Layer 2: Analysis Layer + Inside Candle Analysis
    val latestSignal: SignalResult? = null,
    val candles: List<Candle> = emptyList(),
    val confidenceBreakdown: ConfidenceBoosterBreakdown? = null,
    val insideCandleAnalysis: InsideCandleAnalysis? = null,
    val analysisStoredCount: Int = 0,
    val recentAnalyses: List<AnalysisSnapshotEntity> = emptyList(),
    // Layer 3: Decision Layer (Hive Mind = Sole Source of Truth)
    val hiveMindReport: HiveMindReport? = null,
    val decision: CentralDecision = CentralDecision.WAIT,
    val passedFiltersCount: Int = 0,
    val totalFiltersCount: Int = 8,
    val weightedConfidencePercent: Int = 0,
    val filterEvaluations: List<SafetyFilterResult> = emptyList(),
    val decisionSummaryArabic: String = "العقل الجمعي والمحرك المركزي جاهزان لفحص السوق واتخاذ القرار.",
    // Layer 4: Execution Layer
    val autoExecutionEnabled: Boolean = false,
    val lastExecutionOutcome: CentralExecutionOutcome? = null,
    val totalExecutedCount: Int = 0,
    // Layer 5: Learning Layer
    val filterWeights: List<FilterWeightEntity> = emptyList(),
    val totalLearnedTrades: Int = 0,
    val averageFilterWeight: Double = 1.0,
    val lastLearningSummaryArabic: String = "طبقة التعلم: الأوزان الافتراضية (1.00) نشطة ومخزنة في SQLite.",
    // Layer 6: Security Layer
    val securityStatus: CentralSecurityStatus = CentralSecurityStatus()
)
