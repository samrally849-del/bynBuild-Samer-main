package com.example.background

import com.example.data.remote.BackendSignalAnalysis
import com.example.model.SignalDirection
import com.example.model.formatPrice
import kotlin.math.abs

data class BackgroundAlertEvent(
    val dedupKey: String,
    val notificationTitle: String,
    val notificationBody: String,
    val telegramMessage: String,
    val isWhaleAlert: Boolean
)

/**
 * Pure decision engine evaluating live market analyses in the background to emit
 * deduplicated push notification & Telegram alert payloads for new signals and whale surges.
 */
object BackgroundMarketMonitorEngine {

    const val DEFAULT_ALERT_COOLDOWN_MS = 15 * 60_000L

    fun evaluateAnalysisForAlerts(
        analysis: BackendSignalAnalysis,
        lastAlertTimestampMs: Map<String, Long>,
        nowMs: Long = System.currentTimeMillis(),
        cooldownMs: Long = DEFAULT_ALERT_COOLDOWN_MS
    ): List<BackgroundAlertEvent> {
        val signal = analysis.signal
        if (signal.isWeekendClosed) return emptyList()

        val events = mutableListOf<BackgroundAlertEvent>()
        val shortAsset = signal.instrument.arabicName.substringBefore('/').trim()
        val d = signal.instrument.decimals
        val currentFormatted = formatPrice(signal.currentPrice, d)

        // 1. Whale Spike Detection (Institutional liquidity surge)
        val candles = analysis.candles
        val avgRange = if (candles.size >= 10) {
            candles.takeLast(20).map { abs(it.high - it.low) }.average().coerceAtLeast(1e-9)
        } else {
            1e-9
        }
        val latestCandle = candles.lastOrNull()
        val latestRangeRatio = if (latestCandle != null) {
            abs(latestCandle.high - latestCandle.low) / avgRange
        } else {
            1.0
        }
        val whaleTriggered = signal.indicators.whaleDetected || latestRangeRatio >= 2.25

        if (whaleTriggered) {
            val isBullishWhale = latestCandle?.let { it.close >= it.open }
                ?: (signal.direction != SignalDirection.BEARISH)
            val whaleAction = if (isBullishWhale) "حوت اشترى الآن" else "حوت باع الآن"
            val dedupKey = "WHALE_${signal.instrument.symbol}_${if (isBullishWhale) "BUY" else "SELL"}"
            val lastSent = lastAlertTimestampMs[dedupKey] ?: 0L
            if (nowMs - lastSent >= cooldownMs) {
                val title = "$whaleAction • $shortAsset"
                val body = "تم رصد سيولة مؤسسية مفاجئة على ${signal.instrument.symbol} عند السعر $currentFormatted"
                val telegramMsg = buildString {
                    appendLine("🐋 $whaleAction — $shortAsset (${signal.instrument.symbol})")
                    appendLine("💵 السعر الحالي: $currentFormatted")
                    appendLine("⏱️ الفريم: ${signal.timeframe.arabicLabel}")
                    append("🛡️ مراقبة بيست التلقائية 24/7")
                }
                events.add(
                    BackgroundAlertEvent(
                        dedupKey = dedupKey,
                        notificationTitle = title,
                        notificationBody = body,
                        telegramMessage = telegramMsg,
                        isWhaleAlert = true
                    )
                )
            }
        }

        // 2. Clean/Passing Signal Detection
        if (!signal.isBlockedByGatekeepers &&
            signal.direction != SignalDirection.NEUTRAL &&
            signal.confidencePercent >= 62
        ) {
            val dedupKey = "SIGNAL_${signal.instrument.symbol}_${signal.timeframe.shortLabel}_${signal.direction.name}"
            val lastSent = lastAlertTimestampMs[dedupKey] ?: 0L
            if (nowMs - lastSent >= cooldownMs) {
                val dirLabel = if (signal.direction == SignalDirection.BULLISH) "شراء 🟢" else "بيع 🔴"
                val entryStr = formatPrice(signal.entryPrice, d)
                val slStr = formatPrice(signal.stopLoss, d)
                val tpStr = formatPrice(signal.takeProfit, d)

                val title = "إشارة جديدة على $shortAsset"
                val body = "$dirLabel (${signal.confidencePercent}%) • دخول $entryStr • وقف $slStr • هدف $tpStr"
                val telegramMsg = buildString {
                    appendLine("⚡ إشارة جديدة على $shortAsset (${signal.instrument.symbol})")
                    appendLine("📊 الاتجاه: $dirLabel • الثقة: ${signal.confidencePercent}% • الفريم: ${signal.timeframe.shortLabel}")
                    appendLine("🎯 الدخول: $entryStr")
                    appendLine("🛑 الوقف: $slStr")
                    appendLine("💰 الهدف: $tpStr")
                    val totalFilters = signal.safetyFilters.size.coerceAtLeast(5)
                    append("🛡️ الفلاتر: ${signal.safetyPassedCount}/$totalFilters")
                }
                events.add(
                    BackgroundAlertEvent(
                        dedupKey = dedupKey,
                        notificationTitle = title,
                        notificationBody = body,
                        telegramMessage = telegramMsg,
                        isWhaleAlert = false
                    )
                )
            }
        }

        return events
    }
}
