package com.example.domain

import com.example.model.Candle
import com.example.model.CandlePressure
import com.example.model.CandleTimeMomentum
import com.example.model.InsideCandleAnalysis
import com.example.model.SignalDirection
import com.example.model.Timeframe
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * تشريح الشمعة من الداخل (Inside Candle Analysis):
 * 1. Anatomy: Body / Upper Wick / Lower Wick percentages (>60% lower = Buying Pressure, >60% upper = Selling Pressure)
 * 2. Volume: Current candle volume vs last 20 candles average (>2x = Whale Activity)
 * 3. Time: Formation speed + body ratio (fast large body = Strong Momentum, slow small body = Indecision)
 * 4. Prediction: Next candle BULLISH / BEARISH / NEUTRAL forecast
 * 5. Control: Candle Score (0-100); only trade if Candle Score > 80
 */
object InsideCandleEngine {

    fun analyze(
        candles: List<Candle>,
        timeframe: Timeframe,
        elapsedSecondsOverride: Double? = null,
        nowEpochMillis: Long = System.currentTimeMillis()
    ): InsideCandleAnalysis {
        if (candles.isEmpty()) {
            return InsideCandleAnalysis()
        }

        val current = candles.last()
        val prior20 = if (candles.size > 1) {
            candles.dropLast(1).takeLast(20)
        } else {
            candles
        }

        // 1. Candle Anatomy
        val totalRange = max(0.0, current.high - current.low)
        val body = abs(current.close - current.open)
        val upperWick = max(0.0, current.high - max(current.open, current.close))
        val lowerWick = max(0.0, min(current.open, current.close) - current.low)

        val bodyPercent: Double
        val upperWickPercent: Double
        val lowerWickPercent: Double
        if (totalRange > 1e-12) {
            bodyPercent = ((body / totalRange) * 100.0).coerceIn(0.0, 100.0)
            upperWickPercent = ((upperWick / totalRange) * 100.0).coerceIn(0.0, 100.0)
            lowerWickPercent = ((lowerWick / totalRange) * 100.0).coerceIn(0.0, 100.0)
        } else {
            bodyPercent = 0.0
            upperWickPercent = 0.0
            lowerWickPercent = 0.0
        }

        val pressure = when {
            lowerWickPercent > 60.0 -> CandlePressure.BUYING_PRESSURE
            upperWickPercent > 60.0 -> CandlePressure.SELLING_PRESSURE
            else -> CandlePressure.BALANCED
        }

        // 2. Candle Volume vs 20-candle Average
        val hasPositivePriorVolume = prior20.any { it.volume > 0.0 }
        val avg20Volume: Double
        val currentVol: Double
        val volumeRatio: Double

        if (hasPositivePriorVolume) {
            avg20Volume = prior20.map { it.volume }
                .filter { it > 0.0 }
                .ifEmpty { listOf(1.0) }
                .average()
                .coerceAtLeast(1e-6)
            currentVol = current.volume.coerceAtLeast(0.0)
            volumeRatio = currentVol / avg20Volume
        } else if (current.volume > 0.0) {
            avg20Volume = current.volume
            currentVol = current.volume
            volumeRatio = 1.0
        } else {
            // Range-proxy fallback when feed omits tick volume
            val avgRange = prior20.map { max(0.0, it.high - it.low) }
                .filter { it > 0.0 }
                .ifEmpty { listOf(max(totalRange, 1e-6)) }
                .average()
                .coerceAtLeast(1e-6)
            avg20Volume = 0.0
            currentVol = 0.0
            volumeRatio = totalRange / avgRange
        }
        val isWhaleActivity = volumeRatio > 2.0

        // 3. Candle Time & Momentum
        val tfSeconds = timeframe.seconds.coerceAtLeast(60)
        val avgPriorRange = prior20.map { max(0.0, it.high - it.low) }
            .filter { it > 0.0 }
            .ifEmpty { listOf(max(totalRange, 1e-6)) }
            .average()
            .coerceAtLeast(1e-6)

        val (elapsedSec, timeRatio) = resolveElapsedTimeAndRatio(
            currentCandle = current,
            timeframeSeconds = tfSeconds,
            bodyPercent = bodyPercent,
            rangeToAvg = totalRange / avgPriorRange,
            elapsedSecondsOverride = elapsedSecondsOverride,
            nowEpochMillis = nowEpochMillis
        )

        val isFastFormation = timeRatio <= 0.55
        val isSlowFormation = timeRatio >= 0.65
        val timeMomentum = when {
            isFastFormation && bodyPercent >= 45.0 -> CandleTimeMomentum.STRONG_MOMENTUM
            timeRatio <= 0.40 && pressure == CandlePressure.BUYING_PRESSURE &&
                current.close >= current.open && bodyPercent >= 20.0 -> CandleTimeMomentum.STRONG_MOMENTUM
            isSlowFormation && bodyPercent < 30.0 -> CandleTimeMomentum.INDECISION
            bodyPercent < 18.0 && pressure == CandlePressure.BALANCED -> CandleTimeMomentum.INDECISION
            bodyPercent < 35.0 || timeRatio >= 0.75 -> CandleTimeMomentum.WEAK_MOMENTUM
            else -> CandleTimeMomentum.MODERATE
        }

        // 4. Next Candle Prediction
        val isHighVolume = volumeRatio >= 1.5
        val hasBuyingForce = pressure == CandlePressure.BUYING_PRESSURE ||
            (current.close > current.open && bodyPercent >= 60.0 && lowerWickPercent >= upperWickPercent)
        val hasSellingForce = pressure == CandlePressure.SELLING_PRESSURE ||
            (current.close < current.open && bodyPercent >= 60.0 && upperWickPercent >= lowerWickPercent)

        val isStrongMomentum = timeMomentum == CandleTimeMomentum.STRONG_MOMENTUM
        val isWeakMomentum = timeMomentum == CandleTimeMomentum.WEAK_MOMENTUM ||
            timeMomentum == CandleTimeMomentum.INDECISION

        val nextPrediction = when {
            pressure == CandlePressure.BUYING_PRESSURE && isHighVolume && isStrongMomentum ->
                SignalDirection.BULLISH
            pressure == CandlePressure.SELLING_PRESSURE && isHighVolume && isWeakMomentum ->
                SignalDirection.BEARISH
            hasBuyingForce && isHighVolume && isStrongMomentum && current.close >= current.open ->
                SignalDirection.BULLISH
            hasSellingForce && isHighVolume && (isWeakMomentum || current.close <= current.open) ->
                SignalDirection.BEARISH
            else -> SignalDirection.NEUTRAL
        }

        val predictionHeadline = when (nextPrediction) {
            SignalDirection.BULLISH ->
                if (pressure == CandlePressure.BUYING_PRESSURE) {
                    "توقع الشمعة القادمة: صاعدة (BULLISH) • ضغط شرائي + سيولة عالية + زخم سريع"
                } else {
                    "توقع الشمعة القادمة: صاعدة (BULLISH) • جسم صاعد قوي + سيولة عالية + زخم سريع"
                }
            SignalDirection.BEARISH ->
                if (pressure == CandlePressure.SELLING_PRESSURE) {
                    "توقع الشمعة القادمة: هابطة (BEARISH) • ضغط بيعي + سيولة عالية + ضعف زخم الصعود"
                } else {
                    "توقع الشمعة القادمة: هابطة (BEARISH) • ضغط بيعي مرتفع"
                }
            SignalDirection.NEUTRAL ->
                "توقع الشمعة القادمة: محايدة (NEUTRAL) • تريث حتى يكتمل التشريح"
        }

        // 5. Candle Score (0..100) & Trade Control Filter (> 80 required to trade)
        val anatomyScore = when {
            bodyPercent >= 65.0 -> 35
            pressure == CandlePressure.BUYING_PRESSURE || pressure == CandlePressure.SELLING_PRESSURE -> 32
            bodyPercent >= 50.0 -> 28
            bodyPercent >= 32.0 -> 18
            else -> 8
        }

        val volumeScore = when {
            volumeRatio > 2.0 -> 30
            volumeRatio >= 1.5 -> 24
            volumeRatio >= 1.15 -> 16
            volumeRatio >= 0.85 -> 10
            else -> 4
        }

        val timeScore = when (timeMomentum) {
            CandleTimeMomentum.STRONG_MOMENTUM -> 25
            CandleTimeMomentum.MODERATE -> 15
            CandleTimeMomentum.WEAK_MOMENTUM -> 8
            CandleTimeMomentum.INDECISION -> 3
        }

        val clarityScore = when {
            nextPrediction != SignalDirection.NEUTRAL &&
                (bodyPercent >= 25.0 || isWhaleActivity) -> 10
            bodyPercent >= 20.0 -> 6
            else -> 0
        }

        val candleScore = (anatomyScore + volumeScore + timeScore + clarityScore).coerceIn(0, 100)
        val passesGate = candleScore > 80

        val whaleTag = if (isWhaleActivity) " • 🐋 نشاط حيتان (${formatDecimal(volumeRatio)}x)" else ""
        val gateTag = if (passesGate) "مسموح بالتداول (> 80 ✅)" else "محظور التداول (≤ 80 ⛔)"
        val summary = "تشريح الشمعة ($candleScore/100 • $gateTag): " +
            "الجسم ${bodyPercent.roundToInt()}% | العلوي ${upperWickPercent.roundToInt()}% | السفلي ${lowerWickPercent.roundToInt()}%" +
            "$whaleTag • ${timeMomentum.arabicLabel} • $predictionHeadline"

        return InsideCandleAnalysis(
            bodyPercent = roundOne(bodyPercent),
            upperWickPercent = roundOne(upperWickPercent),
            lowerWickPercent = roundOne(lowerWickPercent),
            pressure = pressure,
            currentVolume = currentVol,
            average20Volume = avg20Volume,
            volumeRatio = roundTwo(volumeRatio),
            isWhaleActivity = isWhaleActivity,
            elapsedSeconds = roundOne(elapsedSec),
            timeframeSeconds = tfSeconds,
            timeRatio = roundTwo(timeRatio),
            timeMomentum = timeMomentum,
            nextCandlePrediction = nextPrediction,
            predictionHeadlineArabic = predictionHeadline,
            candleScore = candleScore,
            passesCandleControlGate = passesGate,
            summaryArabic = summary
        )
    }

    private fun resolveElapsedTimeAndRatio(
        currentCandle: Candle,
        timeframeSeconds: Int,
        bodyPercent: Double,
        rangeToAvg: Double,
        elapsedSecondsOverride: Double?,
        nowEpochMillis: Long
    ): Pair<Double, Double> {
        if (elapsedSecondsOverride != null) {
            val clampedElapsed = elapsedSecondsOverride.coerceIn(1.0, timeframeSeconds.toDouble())
            val ratio = (clampedElapsed / timeframeSeconds.toDouble()).coerceIn(0.02, 1.0)
            return clampedElapsed to ratio
        }

        // Check if candle datetime parses to a live current bar within [0..tfSeconds]
        val parsedStartSec = parseCandleEpochSeconds(currentCandle.datetime)
        if (parsedStartSec != null) {
            val diffSec = (nowEpochMillis / 1000L) - parsedStartSec
            if (diffSec in 1L..timeframeSeconds.toLong()) {
                val ratio = (diffSec.toDouble() / timeframeSeconds.toDouble()).coerceIn(0.02, 1.0)
                return diffSec.toDouble() to ratio
            }
        }

        // Fallback for historical closed candles: derive formation velocity from expansion & body dominance
        val estimatedRatio = when {
            bodyPercent >= 62.0 && rangeToAvg >= 1.15 -> 0.36
            bodyPercent >= 48.0 && rangeToAvg >= 0.95 -> 0.50
            bodyPercent < 28.0 -> 0.82
            else -> 0.60
        }
        return (timeframeSeconds * estimatedRatio) to estimatedRatio
    }

    private fun parseCandleEpochSeconds(raw: String): Long? {
        val clean = raw.trim()
        if (clean.length < 16) return null
        val patterns = listOf("yyyy-MM-dd HH:mm:ss", "yyyy-MM-dd'T'HH:mm:ss", "yyyy-MM-dd HH:mm")
        for (pattern in patterns) {
            val parsed = runCatching {
                SimpleDateFormat(pattern, Locale.US).apply {
                    timeZone = TimeZone.getTimeZone("UTC")
                }.parse(clean)
            }.getOrNull()
            if (parsed != null) return parsed.time / 1000L
        }
        return null
    }

    private fun roundOne(v: Double): Double = (v * 10.0).roundToInt() / 10.0
    private fun roundTwo(v: Double): Double = (v * 100.0).roundToInt() / 100.0
    private fun formatDecimal(v: Double): String = String.format(Locale.US, "%.1f", v)
}
