package com.example.data.remote

import com.squareup.moshi.Json
import com.squareup.moshi.JsonClass
import retrofit2.http.GET
import retrofit2.http.Header
import retrofit2.http.Path
import retrofit2.http.Query

@JsonClass(generateAdapter = true)
data class YahooChartResponse(
    @Json(name = "chart") val chart: YahooChartData? = null
)

@JsonClass(generateAdapter = true)
data class YahooChartData(
    @Json(name = "result") val result: List<YahooChartResult>? = null,
    @Json(name = "error") val error: YahooChartError? = null
)

@JsonClass(generateAdapter = true)
data class YahooChartError(
    @Json(name = "code") val code: String? = null,
    @Json(name = "description") val description: String? = null
)

@JsonClass(generateAdapter = true)
data class YahooChartResult(
    @Json(name = "timestamp") val timestamp: List<Long>? = null,
    @Json(name = "indicators") val indicators: YahooIndicators? = null
)

@JsonClass(generateAdapter = true)
data class YahooIndicators(
    @Json(name = "quote") val quote: List<YahooQuote>? = null
)

@JsonClass(generateAdapter = true)
data class YahooQuote(
    @Json(name = "open") val open: List<Double?>? = null,
    @Json(name = "high") val high: List<Double?>? = null,
    @Json(name = "low") val low: List<Double?>? = null,
    @Json(name = "close") val close: List<Double?>? = null,
    @Json(name = "volume") val volume: List<Double?>? = null
)

interface YahooFinanceApi {
    @GET("v8/finance/chart/{symbol}")
    suspend fun getChart(
        @Path("symbol") symbol: String,
        @Query("interval") interval: String,
        @Query("range") range: String,
        @Query("includePrePost") includePrePost: Boolean = true,
        @Header("User-Agent") userAgent: String = "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 Chrome/120.0.0.0 Mobile Safari/537.36"
    ): YahooChartResponse
}
