package com.example.data.ai

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Log
import com.example.model.ChartAnalysisReport
import com.example.model.SignalDirection
import com.google.firebase.Firebase
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import org.json.JSONObject
import kotlin.math.max

private const val TAG = "ChartAiRepository"

class ChartAiRepository(private val context: Context) {

    private val chartSchema = Schema.obj(
        properties = mapOf(
            "direction" to Schema.enumeration(
                values = listOf("BULLISH", "BEARISH", "NEUTRAL"),
                description = "Overall directional bias seen on the chart"
            ),
            "confidencePercent" to Schema.integer(
                description = "Confidence percentage from 40 to 95"
            ),
            "detectedPairOrAsset" to Schema.string(
                description = "Detected symbol or asset name on the chart, or غير محدد if unclear"
            ),
            "detectedTimeframe" to Schema.string(
                description = "Detected chart timeframe, e.g. 15m, 1h, 4h, 1d"
            ),
            "patternName" to Schema.string(
                description = "Arabic name of the dominant price action or candlestick pattern"
            ),
            "supportLevels" to Schema.string(
                description = "Key support price zones in Arabic/numbers"
            ),
            "resistanceLevels" to Schema.string(
                description = "Key resistance price zones in Arabic/numbers"
            ),
            "entrySuggestion" to Schema.string(
                description = "Suggested entry level or zone"
            ),
            "stopLossSuggestion" to Schema.string(
                description = "Suggested invalidation / stop loss level"
            ),
            "takeProfitSuggestion" to Schema.string(
                description = "Suggested take profit target level"
            ),
            "summaryArabic" to Schema.string(
                description = "Clear, concise Arabic technical analysis explanation of the chart"
            )
        )
    )

    private val model by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.8-flash",
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = chartSchema
            }
        )
    }

    suspend fun analyzeChartImage(
        imageUri: Uri,
        pairHint: String,
        timeframeHint: String
    ): Result<ChartAnalysisReport> {
        return try {
            val bitmap = withContext(Dispatchers.IO) {
                decodeScaledBitmap(imageUri, maxDim = 1440)
            } ?: return Result.failure(IllegalStateException("تعذر قراءة صورة الشارت المختارة."))

            val promptText = buildString {
                append("أنت محلل فني محترف لأسواق الفوركس والمعادن (الذهب والفضة). ")
                append("حلل صورة الشارت المرفقة بدقة من حيث الاتجاه العام، هيكل السوق، الشموع اليابانية، مناطق العرض والطلب، الدعوم والمقاومات، ومستويات الدخول ووقف الخسارة والهدف. ")
                if (pairHint.isNotBlank()) {
                    append("تلميح الزوج من المستخدم: $pairHint. ")
                }
                if (timeframeHint.isNotBlank()) {
                    append("تلميح الفريم الزمني من المستخدم: $timeframeHint. ")
                }
                append("أعد جميع النصوص التفسيرية باللغة العربية الواضحة والاحترافية، والتزم بصيغة JSON المطلوبة.")
            }

            val response = withTimeout(60_000L) {
                model.generateContent(
                    content {
                        image(bitmap)
                        text(promptText)
                    }
                )
            }

            val jsonString = response.text
                ?: return Result.failure(IllegalStateException("أعاد النموذج استجابة فارغة."))

            val json = JSONObject(jsonString)
            val directionStr = json.optString("direction", "NEUTRAL")
            val direction = when (directionStr.uppercase()) {
                "BULLISH" -> SignalDirection.BULLISH
                "BEARISH" -> SignalDirection.BEARISH
                else -> SignalDirection.NEUTRAL
            }

            Result.success(
                ChartAnalysisReport(
                    direction = direction,
                    confidencePercent = json.optInt("confidencePercent", 65).coerceIn(1, 99),
                    detectedPairOrAsset = json.optString("detectedPairOrAsset", "غير محدد"),
                    detectedTimeframe = json.optString("detectedTimeframe", timeframeHint.ifBlank { "غير محدد" }),
                    patternName = json.optString("patternName", "تحليل حركة السعر"),
                    supportLevels = json.optString("supportLevels", "غير محددة بوضوح"),
                    resistanceLevels = json.optString("resistanceLevels", "غير محددة بوضوح"),
                    entrySuggestion = json.optString("entrySuggestion", "حسب تأكيد الإغلاق"),
                    stopLossSuggestion = json.optString("stopLossSuggestion", "خلف أقرب قمة/قاع"),
                    takeProfitSuggestion = json.optString("takeProfitSuggestion", "عند أقرب منطقة سيولة"),
                    summaryArabic = json.optString("summaryArabic", "")
                )
            )
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Chart analysis timed out", e)
            Result.failure(IllegalStateException("انتهت مهلة تحليل الشارت (60 ثانية). أعد المحاولة."))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Firebase AI chart analysis failed", e)
            Result.failure(
                IllegalStateException(e.localizedMessage ?: "تعذر تحليل صورة الشارت عبر الذكاء الاصطناعي.")
            )
        }
    }

    private fun decodeScaledBitmap(uri: Uri, maxDim: Int): Bitmap? {
        val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        context.contentResolver.openInputStream(uri)?.use { stream ->
            BitmapFactory.decodeStream(stream, null, boundsOpts)
        }
        val origMax = max(boundsOpts.outWidth, boundsOpts.outHeight)
        var sampleSize = 1
        while (origMax / sampleSize > maxDim) {
            sampleSize *= 2
        }
        val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
        return context.contentResolver.openInputStream(uri)?.use { stream ->
            BitmapFactory.decodeStream(stream, null, decodeOpts)
        }
    }
}
