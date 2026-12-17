package com.example.domain

import kotlin.math.abs

const val MAX_BROKER_DIFF_PERCENT = 0.1
const val PRICE_MISMATCH_WARNING_ARABIC = "⚠️ فرق السعر كبير! تحقق من المزامنة"

data class PriceAccuracyResult(
    val appPrice: Double,
    val brokerPrice: Double?,
    val diffPercent: Double,
    val isBlocked: Boolean,
    val warningMessage: String?
)

/**
 * Forces price accuracy by blocking signals whenever the difference between
 * the app feed price and the broker/MT5 reference price exceeds 0.1%.
 */
fun evaluatePriceAccuracy(
    appPrice: Double,
    brokerPrice: Double?
): PriceAccuracyResult {
    if (appPrice <= 0.0 || brokerPrice == null || brokerPrice <= 0.0 ||
        appPrice.isNaN() || brokerPrice.isNaN()
    ) {
        return PriceAccuracyResult(
            appPrice = appPrice,
            brokerPrice = brokerPrice,
            diffPercent = 0.0,
            isBlocked = false,
            warningMessage = null
        )
    }

    val diffPercent = (abs(appPrice - brokerPrice) / brokerPrice) * 100.0
    val isBlocked = diffPercent > MAX_BROKER_DIFF_PERCENT
    return PriceAccuracyResult(
        appPrice = appPrice,
        brokerPrice = brokerPrice,
        diffPercent = diffPercent,
        isBlocked = isBlocked,
        warningMessage = if (isBlocked) PRICE_MISMATCH_WARNING_ARABIC else null
    )
}
