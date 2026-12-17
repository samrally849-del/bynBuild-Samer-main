package com.example.background

import android.content.Context
import android.util.Log
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import kotlinx.coroutines.CancellationException

private const val TAG = "BgMarketMonitorWorker"

class BackgroundMarketMonitorWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        return try {
            val summary = BackgroundMonitorCoordinator.runScanCycle(applicationContext)
            Log.d(TAG, "Worker completed: ${summary.statusSummaryArabic}")
            Result.success()
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            Log.w(TAG, "Worker transient failure, retrying", e)
            Result.retry()
        }
    }
}
