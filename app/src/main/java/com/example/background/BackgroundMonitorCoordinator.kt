package com.example.background

import android.content.Context
import android.util.Log
import com.example.data.local.AppSettings
import com.example.data.local.SettingsRepository
import com.example.data.remote.BotSignalBackendService
import com.example.data.remote.DerivApiClient
import com.example.data.remote.MarketDataRepository
import com.example.data.remote.NewsRepository
import com.example.data.remote.TelegramRepository
import com.example.domain.TechnicalIndicatorEngine
import com.example.model.InstrumentCatalog
import com.example.model.Timeframe
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.first

private const val TAG = "BackgroundMonitorCoord"
private const val PREFS_NAME = "beast_bg_monitor_prefs"

data class BackgroundScanSummary(
    val scannedSymbols: Int,
    val notificationsShown: Int,
    val telegramAlertsSent: Int,
    val statusSummaryArabic: String
)

object BackgroundMonitorCoordinator {

    suspend fun runScanCycle(context: Context): BackgroundScanSummary {
        val appContext = context.applicationContext
        val settingsRepo = SettingsRepository(appContext)
        val settings = settingsRepo.settingsFlow.first()

        if (!settings.backgroundMonitorEnabled && !settings.sentinel24x7ServiceEnabled) {
            return BackgroundScanSummary(
                scannedSymbols = 0,
                notificationsShown = 0,
                telegramAlertsSent = 0,
                statusSummaryArabic = "المراقبة الخلفية متوقفة حالياً"
            )
        }

        val derivApiClient = DerivApiClient()
        val marketDataRepo = MarketDataRepository(derivApiClient = derivApiClient)
        val indicatorEngine = TechnicalIndicatorEngine()
        val signalService = BotSignalBackendService(
            marketDataRepository = marketDataRepo,
            indicatorEngine = indicatorEngine
        )
        val telegramRepo = TelegramRepository()
        val newsRepo = NewsRepository()

        val prefs = appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val cooldownMap = loadCooldownMap(prefs)
        val nowMs = System.currentTimeMillis()

        val watchedSymbols = listOf(settings.defaultSymbol, "XAU/USD").distinct()
        val timeframe = Timeframe.fromShortLabel(settings.defaultTimeframe)

        var notificationsShown = 0
        var telegramSent = 0
        var scannedCount = 0

        // Check high-impact global news first if News Shield is active
        runCatching {
            val newsEvents = newsRepo.getUpcomingEvents()
            val dangerEvent = newsEvents.firstOrNull { ev ->
                ev.impact == com.example.model.NewsImpact.HIGH &&
                    kotlin.math.abs(ev.timestampMillis - nowMs) <= 60 * 60_000L
            }
            if (dangerEvent != null) {
                val key = "NEWS_${dangerEvent.title.take(32)}"
                val lastSent = cooldownMap[key] ?: 0L
                if (nowMs - lastSent >= 45 * 60_000L) {
                    val title = "تنبيه خبر عالي التأثير (${dangerEvent.currency})"
                    val body = "${dangerEvent.title} — ${dangerEvent.timeLabel}"
                    if (settings.pushNotificationsEnabled) {
                        val shown = BeastNotificationHelper.showMarketAlertNotification(
                            context = appContext,
                            title = title,
                            body = body,
                            notificationId = key.hashCode()
                        )
                        if (shown) notificationsShown++
                    }
                    if (settings.backgroundTelegramAlertsEnabled &&
                        settings.telegramBotToken.isNotBlank() &&
                        settings.telegramChatId.isNotBlank()
                    ) {
                        val res = telegramRepo.sendBotNotification(
                            botToken = settings.telegramBotToken,
                            chatId = settings.telegramChatId,
                            message = "📰 $title\n$body"
                        )
                        if (res.isSuccess) telegramSent++
                    }
                    prefs.edit().putLong(key, nowMs).apply()
                }
            }
        }

        for (symbol in watchedSymbols) {
            try {
                val instrument = InstrumentCatalog.findBySymbol(symbol)
                val analysisRes = signalService.analyzeLiveSignal(
                    instrument = instrument,
                    timeframe = timeframe,
                    provider = settings.dataProvider,
                    twelveDataApiKey = settings.twelveDataApiKey,
                    derivAppId = settings.derivAppId,
                    derivApiToken = settings.derivApiToken,
                    preferFreeFeed = settings.preferFreeLiveFeed,
                    targetRiskReward = settings.targetRiskReward.toDouble(),
                    atrStopMultiplier = settings.atrStopMultiplier.toDouble()
                )
                val analysis = analysisRes.getOrNull() ?: continue
                scannedCount++

                val alerts = BackgroundMarketMonitorEngine.evaluateAnalysisForAlerts(
                    analysis = analysis,
                    lastAlertTimestampMs = cooldownMap,
                    nowMs = nowMs
                )

                for (alert in alerts) {
                    if (settings.pushNotificationsEnabled) {
                        val shown = BeastNotificationHelper.showMarketAlertNotification(
                            context = appContext,
                            title = alert.notificationTitle,
                            body = alert.notificationBody,
                            notificationId = alert.dedupKey.hashCode()
                        )
                        if (shown) notificationsShown++
                    }
                    if (settings.backgroundTelegramAlertsEnabled &&
                        settings.telegramBotToken.isNotBlank() &&
                        settings.telegramChatId.isNotBlank()
                    ) {
                        val tgRes = telegramRepo.sendBotNotification(
                            botToken = settings.telegramBotToken,
                            chatId = settings.telegramChatId,
                            message = alert.telegramMessage
                        )
                        if (tgRes.isSuccess) telegramSent++
                    }
                    prefs.edit().putLong(alert.dedupKey, nowMs).apply()
                }
            } catch (ce: CancellationException) {
                throw ce
            } catch (e: Exception) {
                Log.w(TAG, "Background scan skipped for $symbol: ${e.localizedMessage}")
            }
        }

        return BackgroundScanSummary(
            scannedSymbols = scannedCount,
            notificationsShown = notificationsShown,
            telegramAlertsSent = telegramSent,
            statusSummaryArabic = "تم فحص $scannedCount أزواج (${watchedSymbols.joinToString("، ")})"
        )
    }

    suspend fun sendInstantTestPushAndTelegram(
        context: Context,
        settings: AppSettings
    ): Result<String> {
        val appContext = context.applicationContext
        val pushShown = BeastNotificationHelper.showMarketAlertNotification(
            context = appContext,
            title = "إشارة جديدة على الذهب",
            body = "تنبيه تجريبي: حوت اشترى الآن • بيست يراقب السوق 24/7 حتى مع قفل الهاتف.",
            notificationId = 77_001
        )

        var telegramStatus = ""
        if (settings.telegramBotToken.isNotBlank() && settings.telegramChatId.isNotBlank()) {
            val res = TelegramRepository().sendBotNotification(
                botToken = settings.telegramBotToken,
                chatId = settings.telegramChatId,
                message = "⚡ تنبيه تجريبي 24/7 من بيست:\n📌 إشارة جديدة على الذهب • حوت اشترى الآن 🐋"
            )
            telegramStatus = res.fold(
                onSuccess = { " + تم إرسال رسالة تيليجرام بنجاح!" },
                onFailure = { err -> " (تيليجرام: ${err.localizedMessage ?: "تعذر الإرسال"})" }
            )
        } else {
            telegramStatus = " (أدخل بيانات Telegram Bot لتجربة إشعار تيليجرام أيضاً)"
        }

        return if (pushShown) {
            Result.success("تم إظهار إشعار الهاتف بنجاح!$telegramStatus")
        } else {
            Result.failure(
                IllegalStateException("يرجى السماح بصلاحية الإشعارات للهاتف لعرض تنبيهات شاشة القفل.$telegramStatus")
            )
        }
    }

    private fun loadCooldownMap(prefs: android.content.SharedPreferences): Map<String, Long> {
        val out = HashMap<String, Long>()
        for ((k, v) in prefs.all) {
            if (v is Long) {
                out[k] = v
            }
        }
        return out
    }
}
