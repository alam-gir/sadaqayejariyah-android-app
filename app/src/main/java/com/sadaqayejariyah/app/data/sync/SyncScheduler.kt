package com.sadaqayejariyah.app.data.sync

import android.content.Context
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Central place to enqueue [SubmissionSyncWorker]. Called: immediately after every local
 * submission (expedited one-off), periodically (~15 min), and on the offline->online transition.
 */
@Singleton
class SyncScheduler @Inject constructor(
    @dagger.hilt.android.qualifiers.ApplicationContext private val context: Context,
) {
    private val workManager get() = WorkManager.getInstance(context)

    private val connectedConstraints = Constraints.Builder()
        .setRequiredNetworkType(NetworkType.CONNECTED)
        .build()

    /** Fire-and-forget push right after a local submission — naturally waits if offline. */
    fun requestImmediateSync() {
        val request = OneTimeWorkRequestBuilder<SubmissionSyncWorker>()
            .setConstraints(connectedConstraints)
            .setExpedited(androidx.work.OutOfQuotaPolicy.RUN_AS_NON_EXPEDITED_WORK_REQUEST)
            .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 30, TimeUnit.SECONDS)
            .build()
        workManager.enqueueUniqueWork(SubmissionSyncWorker.UNIQUE_ONE_TIME_NAME, ExistingWorkPolicy.REPLACE, request)
    }

    /** Same trigger as [requestImmediateSync] but used from the connectivity-regained listener. */
    fun requestSyncOnReconnect() = requestImmediateSync()

    fun schedulePeriodicSync() {
        val request = PeriodicWorkRequestBuilder<SubmissionSyncWorker>(15, TimeUnit.MINUTES)
            .setConstraints(connectedConstraints)
            .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 30, TimeUnit.SECONDS)
            .build()
        workManager.enqueueUniquePeriodicWork(
            SubmissionSyncWorker.UNIQUE_PERIODIC_NAME,
            ExistingPeriodicWorkPolicy.KEEP,
            request,
        )
    }
}
