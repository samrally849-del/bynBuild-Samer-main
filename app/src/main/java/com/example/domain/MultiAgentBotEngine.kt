package com.example.domain

import com.example.model.Candle
import com.example.model.Timeframe
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

data class BotSymbolOption(
    val derivSymbol: String,
    val displayName: String,
    val arabicSubtitle: String,
    val decimals: Int
)

object BotSymbolCatalog {
    val options: List<BotSymbolOption> = listOf(
        BotSymbolOption("R_100", "Volatility 100", "مؤشر التقلب 100 (24/7)", 2),
        BotSymbolOption("R_75", "Volatility 75", "مؤشر التقلب 75 (24/7)", 4),
        BotSymbolOption("R_50", "Volatility 50", "مؤشر التقلب 50 (24/7)", 4),
        BotSymbolOption("1HZ100V", "Volatility 100 (1s)", "التقلب السريع 100 (1s)", 2),
        BotSymbolOption("frxEURUSD", "EUR/USD", "اليورو / الدولار", 5),
        BotSymbolOption("frxGBPUSD", "GBP/USD", "الباوند / الدولار", 5),
        BotSymbolOption("frxXAUUSD", "XAU/USD", "الذهب / الدولار", 2),
        BotSymbolOption("cryBTCUSD", "BTC/USD", "بيتكوين / دولار (24/7)", 2)
    )

    fun find(derivSymbol: String): BotSymbolOption {
        return options.firstOrNull { it.derivSymbol.equals(derivSymbol.trim(), ignoreCase = true) }
            ?: options.first()
    }
}

data class AgentFilterCheck(
    val nameArabic: String,
    val passed: Boolean,
    val detailArabic: String
)

data class AgentSignalDecision(
    val contractType: String?, // "CALL", "PUT", or null
    val shouldExecute: Boolean,
    val currentPrice: Double,
    val filters: List<AgentFilterCheck>,
    val summaryArabic: String
)

class MultiAgentBotEngine(
    private val indicatorEngine: TechnicalIndicatorEngine = TechnicalIndicatorEngine()
) {

    /**
     * Agent 1 (The Scalper - 5m):
     * 1. Fast Momentum (EMA9 vs EMA21 + MACD histogram + RSI impulse)
     * 2. Strong Candle (body >= 42% of range in trade direction)
     * 3. Fake-Out Filter (holds above EMA20 / 3-bar low for CALL, below EMA20 / 3-bar high for PUT)
     */
    fun evaluateScalper5m(candles: List<Candle>): AgentSignalDecision {
        require(candles.size >= 30) { "عدد شموع 5 دقائق غير كافٍ (${candles.size})." }

        val closes = candles.map { it.close }
        val last = candles.last()
        val currentPrice = last.close
        val ema9 = indicatorEngine.calculateEmaSeries(closes, 9).last()
        val ema20 = indicatorEngine.calculateEmaSeries(closes, 20).last()
        val ema21 = indicatorEngine.calculateEmaSeries(closes, 21).last()
        val rsi14 = indicatorEngine.computeBotRsi(closes, 14)
        val macd = indicatorEngine.calculateMacd(closes)
        val atr14 = max(indicatorEngine.computeBotAtr(candles, 14), currentPrice * 0.0003)

        val bullMomentum = ema9 > ema21 && macd.histogram >= 0.0 && rsi14 in 45.0..78.0
        val bearMomentum = ema9 < ema21 && macd.histogram <= 0.0 && rsi14 in 22.0..55.0
        val candidateType: String? = when {
            bullMomentum -> "CALL"
            bearMomentum -> "PUT"
            ema9 >= ema21 && last.close > last.open -> "CALL"
            ema9 < ema21 && last.close < last.open -> "PUT"
            else -> null
        }

        val momentumPassed = (candidateType == "CALL" && bullMomentum) ||
            (candidateType == "PUT" && bearMomentum)

        val range = max(last.high - last.low, atr14 * 0.1)
        val body = abs(last.close - last.open)
        val bodyRatio = body / range
        val strongCandlePassed = when (candidateType) {
            "CALL" -> last.close > last.open && bodyRatio >= 0.42
            "PUT" -> last.close < last.open && bodyRatio >= 0.42
            else -> false
        }

        val recentPrior = candles.dropLast(1).takeLast(3)
        val prev3High = recentPrior.maxOfOrNull { it.high } ?: last.high
        val prev3Low = recentPrior.minOfOrNull { it.low } ?: last.low
        val fakeOutPassed = when (candidateType) {
            "CALL" -> currentPrice > ema20 || currentPrice >= prev3Low
            "PUT" -> currentPrice < ema20 || currentPrice <= prev3High
            else -> false
        }

        val allAligned = candidateType != null && momentumPassed && strongCandlePassed && fakeOutPassed
        val filters = listOf(
            AgentFilterCheck(
                nameArabic = "الزخم السريع (Fast Momentum 5m)",
                passed = momentumPassed,
                detailArabic = "RSI ${rsi14.toInt()} • EMA9 ${if (ema9 > ema21) ">" else "<"} EMA21"
            ),
            AgentFilterCheck(
                nameArabic = "شمعة قوية (Strong Candle)",
                passed = strongCandlePassed,
                detailArabic = "جسم الشمعة ${(bodyRatio * 100).toInt()}%"
            ),
            AgentFilterCheck(
                nameArabic = "مانع الاختراق الكاذب (Fake-Out)",
                passed = fakeOutPassed,
                detailArabic = if (fakeOutPassed) "اختراق نظيف" else "اشتباه اختراق كاذب"
            )
        )

        val summary = if (allAligned) {
            "إشارة ${candidateType} مؤكدة على 5m (تطابق 3/3 فلاتر السكالبر)"
        } else {
            "انتظار اكتمال فلاتر السكالبر (${filters.count { it.passed }}/3)"
        }

        return AgentSignalDecision(
            contractType = if (allAligned) candidateType else null,
            shouldExecute = allAligned,
            currentPrice = currentPrice,
            filters = filters,
            summaryArabic = summary
        )
    }

    /**
     * Agent 2 (The Swing Trader - 15m):
     * 1. EMA 200 Trend (price above EMA200 for CALL, below for PUT)
     * 2. ADX Filter (ADX >= 18 and directional DI alignment)
     * 3. Stop-Hunt Filter (no excessive rejection wick against signal)
     */
    fun evaluateSwing15m(candles: List<Candle>): AgentSignalDecision {
        require(candles.size >= 30) { "عدد شموع 15 دقيقة غير كافٍ (${candles.size})." }

        val closes = candles.map { it.close }
        val last = candles.last()
        val currentPrice = last.close
        val ema200 = indicatorEngine.calculateEmaSeries(closes, min(200, closes.size)).last()
        val adx = indicatorEngine.computeBotAdx(candles, 14)
        val atr14 = max(indicatorEngine.computeBotAtr(candles, 14), currentPrice * 0.0005)

        val candidateType: String? = when {
            currentPrice > ema200 -> "CALL"
            currentPrice < ema200 -> "PUT"
            else -> null
        }

        val ema200Passed = candidateType != null && (
            (candidateType == "CALL" && currentPrice > ema200) ||
                (candidateType == "PUT" && currentPrice < ema200)
            )

        val adxPassed = when (candidateType) {
            "CALL" -> adx.adx >= 18.0 && adx.plusDi >= adx.minusDi
            "PUT" -> adx.adx >= 18.0 && adx.minusDi >= adx.plusDi
            else -> false
        }

        val body = max(abs(last.close - last.open), atr14 * 0.08)
        val upperWick = max(0.0, last.high - max(last.open, last.close))
        val lowerWick = max(0.0, min(last.open, last.close) - last.low)
        val maxAllowedWick = max(body * 2.2, atr14 * 0.85)
        val stopHuntPassed = when (candidateType) {
            "CALL" -> upperWick <= maxAllowedWick
            "PUT" -> lowerWick <= maxAllowedWick
            else -> false
        }

        val allAligned = candidateType != null && ema200Passed && adxPassed && stopHuntPassed
        val filters = listOf(
            AgentFilterCheck(
                nameArabic = "اتجاه EMA 200 (15m)",
                passed = ema200Passed,
                detailArabic = if (currentPrice > ema200) "السعر أعلى EMA200" else "السعر أسفل EMA200"
            ),
            AgentFilterCheck(
                nameArabic = "قوة الاتجاه ADX ≥ 18",
                passed = adxPassed,
                detailArabic = "ADX ${String.format(java.util.Locale.US, "%.1f", adx.adx)}"
            ),
            AgentFilterCheck(
                nameArabic = "فلتر صائد السيولة (Stop-Hunt)",
                passed = stopHuntPassed,
                detailArabic = if (stopHuntPassed) "بدون ذيل رفض حاد" else "ذيل صيد سيولة"
            )
        )

        val summary = if (allAligned) {
            "إشارة ${candidateType} مؤكدة على 15m (تطابق 3/3 فلاتر السوينغ)"
        } else {
            "انتظار اكتمال فلاتر السوينغ (${filters.count { it.passed }}/3)"
        }

        return AgentSignalDecision(
            contractType = if (allAligned) candidateType else null,
            shouldExecute = allAligned,
            currentPrice = currentPrice,
            filters = filters,
            summaryArabic = summary
        )
    }

    fun timeframeFor(agentType: com.example.data.local.BotAgentType): Timeframe {
        return when (agentType) {
            com.example.data.local.BotAgentType.SCALPER -> Timeframe.M5
            com.example.data.local.BotAgentType.SWING -> Timeframe.M15
        }
    }
}
