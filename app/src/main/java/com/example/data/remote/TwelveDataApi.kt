package com.example.data.remote

import com.squareup.moshi.Json
import com.squareup.moshi.JsonClass
import retrofit2.http.GET
import retrofit2.http.Query

@JsonClass(generateAdapter = true)
data class TwelveDataMetaDto(
    @Json(name = "symbol") val symbol: String? = null,
    @Json(name = "interval") val interval: String? = null,
    @Json(name = "currency_base") val currencyBase: String? = null,
    @Json(name = "currency_quote") val currencyQuote: String? = null
)

@JsonClass(generateAdapter = true)
data class TwelveDataCandleDto(
    @Json(name = "datetime") val datetime: String? = null,
    @Json(name = "open") val open: String? = null,
    @Json(name = "high") val high: String? = null,
    @Json(name = "low") val low: String? = null,
    @Json(name = "close") val close: String? = null,
    @Json(name = "volume") val volume: String? = null
)

@JsonClass(generateAdapter = true)
data class TwelveDataTimeSeriesResponse(
    @Json(name = "meta") val meta: TwelveDataMetaDto? = null,
    @Json(name = "values") val values: List<TwelveDataCandleDto>? = null,
    @Json(name = "status") val status: String? = null,
    @Json(name = "code") val code: Int? = null,
    @Json(name = "message") val message: String? = null
)

interface TwelveDataApi {
    @GET("time_series")
    suspend fun getTimeSeries(
        @Query("symbol") symbol: String,
        @Query("interval") interval: String,
        @Query("outputsize") outputSize: Int = 200,
        @Query("order") order: String = "asc",
        @Query("apikey") apiKey: String
    ): TwelveDataTimeSeriesResponse
}
