package com.megatsakti.gigaphonebridge

import android.content.Context
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import androidx.work.OneTimeWorkRequestBuilder
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.TimeUnit

class BridgeUploadWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {
    override suspend fun doWork(): Result = withContext(Dispatchers.IO) {
        val token = try {
            DeviceTokenStore(applicationContext).getToken()
        } catch (_: Exception) {
            return@withContext Result.failure()
        }
        if (token.isNullOrBlank()) return@withContext Result.failure()

        val dao = BridgeDatabase.get(applicationContext).pendingMutationDao()
        val pending = dao.getPending()
        for (mutation in pending) {
            val status = try {
                upload(mutation, token)
            } catch (_: Exception) {
                return@withContext Result.retry()
            }
            if (status in 200..299) {
                dao.delete(mutation.mutationId)
            } else if (status >= 500 || status == 408 || status == 429) {
                return@withContext Result.retry()
            } else {
                return@withContext Result.failure()
            }
        }
        Result.success()
    }

    private fun upload(mutation: PendingMutation, token: String): Int {
        val connection = URL(BuildConfig.BRIDGE_API_URL).openConnection() as HttpURLConnection
        try {
            connection.requestMethod = "POST"
            connection.connectTimeout = 15_000
            connection.readTimeout = 15_000
            connection.doOutput = true
            connection.setRequestProperty("Authorization", "Bearer $token")
            connection.setRequestProperty("Content-Type", "application/json; charset=utf-8")
            val payload = JSONObject()
                .put("mutationId", mutation.mutationId)
                .put("accountId", mutation.accountId)
                .put("amount", mutation.amount)
                .put("direction", mutation.direction)
                .put("transactionAt", mutation.transactionAt)
                .put("description", mutation.description)
                .put("needsReview", mutation.needsReview)
                .put("status", mutation.status)
                .put("idempotencyKey", mutation.idempotencyKey)
            connection.outputStream.use { stream ->
                stream.write(payload.toString().toByteArray(Charsets.UTF_8))
            }
            val status = connection.responseCode
            if (status in 200..299) {
                connection.inputStream.close()
            } else {
                connection.errorStream?.close()
            }
            return status
        } finally {
            connection.disconnect()
        }
    }

    companion object {
        private const val PERIODIC_WORK_NAME = "seabank-bridge-pending-retry"
        private fun networkConstraints() = Constraints.Builder()
            .setRequiredNetworkType(NetworkType.CONNECTED)
            .build()

        fun enqueueUpload(context: Context, mutationId: String) {
            val request = OneTimeWorkRequestBuilder<BridgeUploadWorker>()
                .setConstraints(networkConstraints())
                .setBackoffCriteria(
                    androidx.work.BackoffPolicy.EXPONENTIAL,
                    30,
                    TimeUnit.SECONDS
                )
                .build()
            WorkManager.getInstance(context).enqueueUniqueWork(
                "seabank-bridge-$mutationId",
                ExistingWorkPolicy.KEEP,
                request
            )
        }

        fun enqueuePending(context: Context) {
            enqueueUpload(context, "pending-all")
        }

        fun schedulePeriodic(context: Context) {
            val request = PeriodicWorkRequestBuilder<BridgeUploadWorker>(15, TimeUnit.MINUTES)
                .setConstraints(networkConstraints())
                .build()
            WorkManager.getInstance(context).enqueueUniquePeriodicWork(
                PERIODIC_WORK_NAME,
                ExistingPeriodicWorkPolicy.KEEP,
                request
            )
        }
    }
}
