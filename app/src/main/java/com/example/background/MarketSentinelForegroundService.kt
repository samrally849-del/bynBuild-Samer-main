package com.example.background

import android.app.NotificationManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.app.ServiceCompat
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class MarketSentinelForegroundService : Service() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var monitorJob: Job? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            stopMonitorLoop()
            ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
            stopSelf()
            return START_NOT_STICKY
        }

        val initialNotification = BeastNotificationHelper.buildSentinelOngoingNotification(
            context = applicationContext,
            statusText = "المراقبة الفورية نشطة على الذهب والعملات والحيتان..."
        )

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            ServiceCompat.startForeground(
                this,
                SENTINEL_NOTIFICATION_ID,
                initialNotification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC
            )
        } else {
            startForeground(SENTINEL_NOTIFICATION_ID, initialNotification)
        }

        startMonitorLoop()
        return START_STICKY
    }

    private fun startMonitorLoop() {
        if (monitorJob?.isActive == true) return
        monitorJob = serviceScope.launch {
            while (isActive) {
                try {
                    val summary = BackgroundMonitorCoordinator.runScanCycle(applicationContext)
                    val timeStr = SimpleDateFormat("HH:mm", Locale.US).format(Date())
                    val updated = BeastNotificationHelper.buildSentinelOngoingNotification(
                        context = applicationContext,
                        statusText = "${summary.statusSummaryArabic} • آخر فحص $timeStr"
                    )
                    val nm = getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
                    nm?.notify(SENTINEL_NOTIFICATION_ID, updated)
                } catch (ce: CancellationException) {
                    throw ce
                } catch (_: Exception) {
                    // Wait for next cycle cleanly
                }
                delay(POLL_INTERVAL_MS)
            }
        }
    }

    private fun stopMonitorLoop() {
        monitorJob?.cancel()
        monitorJob = null
    }

    override fun onDestroy() {
        stopMonitorLoop()
        serviceScope.cancel()
        super.onDestroy()
    }

    companion object {
        const val ACTION_STOP = "com.example.background.ACTION_STOP_SENTINEL"
        const val SENTINEL_NOTIFICATION_ID = 9001
        private const val POLL_INTERVAL_MS = 60_000L
    }
}
