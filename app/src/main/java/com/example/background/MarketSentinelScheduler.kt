package com.example.background

import android.content.Context
import android.content.Intent
import androidx.core.content.ContextCompat
import androidx.work.Constraints
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import com.example.data.local.AppSettings
import java.util.concurrent.TimeUnit

object MarketSentinelScheduler {

    private const val PERIODIC_WORK_NAME = "beast_background_market_monitor"

    fun syncBackgroundExecution(context: Context, settings: AppSettings) {
        val appContext = context.applicationContext
        BeastNotificationHelper.ensureChannels(appContext)

        val workManager = WorkManager.getInstance(appContext)
        if (settings.backgroundMonitorEnabled) {
            val constraints = Constraints.Builder()
                .setRequiredNetworkType(NetworkType.CONNECTED)
                .build()

            val request = PeriodicWorkRequestBuilder<BackgroundMarketMonitorWorker>(
                15L,
                TimeUnit.MINUTES
            )
                .setConstraints(constraints)
                .build()

            workManager.enqueueUniquePeriodicWork(
                PERIODIC_WORK_NAME,
                ExistingPeriodicWorkPolicy.UPDATE,
                request
            )
        } else {
            workManager.cancelUniqueWork(PERIODIC_WORK_NAME)
        }

        if (settings.sentinel24x7ServiceEnabled) {
            runCatching {
                val startIntent = Intent(appContext, MarketSentinelForegroundService::class.java)
                ContextCompat.startForegroundService(appContext, startIntent)
            }
        } else {
            runCatching {
                val stopIntent = Intent(appContext, MarketSentinelForegroundService::class.java).apply {
                    action = MarketSentinelForegroundService.ACTION_STOP
                }
                appContext.stopService(stopIntent)
            }
        }
    }
}
