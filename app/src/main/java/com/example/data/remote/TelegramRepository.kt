package com.example.data.remote

import com.example.model.SignalDirection
import com.example.model.SignalResult
import com.example.model.formatPrice
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.FormBody
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.util.Locale
import java.util.concurrent.TimeUnit

class TelegramRepository(
    private val okHttpClient: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .build()
) {
    suspend fun sendTestMessage(botToken: String, chatId: String): Result<String> {
        val cleanToken = botToken.trim()
        val cleanChatId = chatId.trim()
        if (cleanToken.isEmpty() || cleanChatId.isEmpty()) {
            return Result.failure(IllegalArgumentException("يرجى إدخال Bot Token و Chat ID أولاً."))
        }
        val text = "✅ تم ربط رادار الإشارات (Samer AI) بنجاح مع حسابك على Telegram."
        return sendRawMessage(cleanToken, cleanChatId, text)
    }

    suspend fun sendSignalAlert(
        botToken: String,
        chatId: String,
        signal: SignalResult,
        recommendedLotSize: Double
    ): Result<String> {
        if (signal.isBlockedByGatekeepers) {
            return Result.failure(
                IllegalStateException("⏸️ الفلاتر غير مكتملة (${signal.safetyPassedCount}/5) — تم إيقاف إرسال تيليجرام.")
            )
        }

        val cleanToken = botToken.trim()
        val cleanChatId = chatId.trim()
        if (cleanToken.isEmpty() || cleanChatId.isEmpty()) {
            return Result.failure(IllegalArgumentException("أدخل بيانات Telegram Bot في الإعدادات أولاً."))
        }

        val decimals = signal.instrument.decimals
        val dirEmoji = when (signal.direction) {
            SignalDirection.BULLISH -> "🟢 صاعد (شراء)"
            SignalDirection.BEARISH -> "🔴 هابط (بيع)"
            SignalDirection.NEUTRAL -> "🟡 محايد"
        }

        val message = buildString {
            appendLine("⚡ إشارة جديدة — رادار الإشارات")
            appendLine("📌 الزوج: ${signal.instrument.symbol} (${signal.timeframe.shortLabel})")
            appendLine("📊 الاتجاه: $dirEmoji • الثقة: ${signal.confidencePercent}%")
            appendLine("━━━━━━━━━━━━━━")
            appendLine("🎯 الدخول: ${formatPrice(signal.entryPrice, decimals)}")
            appendLine("🛑 وقف الخسارة: ${formatPrice(signal.stopLoss, decimals)}")
            appendLine("💰 الهدف: ${formatPrice(signal.takeProfit, decimals)}")
            appendLine("⚖️ العائد / المخاطرة: 1:${String.format(Locale.US, "%.1f", signal.riskRewardRatio)}")
            appendLine("📦 حجم اللوت المقترح: ${String.format(Locale.US, "%.2f", recommendedLotSize)}")
            appendLine("━━━━━━━━━━━━━━")
            appendLine(signal.strongForecastArabic)
            append(signal.invalidationArabic)
        }

        return sendRawMessage(cleanToken, cleanChatId, message)
    }

    suspend fun sendBotNotification(
        botToken: String,
        chatId: String,
        message: String
    ): Result<String> {
        val cleanToken = botToken.trim()
        val cleanChatId = chatId.trim()
        if (cleanToken.isEmpty() || cleanChatId.isEmpty()) {
            return Result.failure(IllegalArgumentException("Telegram Bot Token أو Chat ID غير مضبوط."))
        }
        return sendRawMessage(cleanToken, cleanChatId, message)
    }

    private suspend fun sendRawMessage(
        botToken: String,
        chatId: String,
        text: String
    ): Result<String> = withContext(Dispatchers.IO) {
        try {
            val formBody = FormBody.Builder()
                .add("chat_id", chatId)
                .add("text", text)
                .build()

            val request = Request.Builder()
                .url("https://api.telegram.org/bot$botToken/sendMessage")
                .post(formBody)
                .build()

            okHttpClient.newCall(request).execute().use { response ->
                val body = response.body?.string().orEmpty()
                if (response.isSuccessful) {
                    Result.success("تم الإرسال إلى Telegram بنجاح!")
                } else {
                    val desc = runCatching {
                        JSONObject(body).optString("description")
                    }.getOrNull().orEmpty()
                    Result.failure(
                        IllegalStateException(
                            if (desc.isNotBlank()) "خطأ Telegram: $desc" else "فشل الإرسال إلى Telegram (${response.code})."
                        )
                    )
                }
            }
        } catch (e: Exception) {
            Result.failure(IllegalStateException("تعذر الاتصال بخادم Telegram. تحقق من الإنترنت والرمز."))
        }
    }
}
