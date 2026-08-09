package com.sadaqayejariyah.app.data.sync

import android.content.Context
import android.util.Log
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.sadaqayejariyah.app.data.remote.ApiResult
import com.sadaqayejariyah.app.data.remote.ApiService
import com.sadaqayejariyah.app.data.remote.dto.BatchSubmissionItemDto
import com.sadaqayejariyah.app.data.remote.dto.BatchSubmissionRequestDto
import com.sadaqayejariyah.app.data.remote.safeApiCall
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject

/**
 * Flushes the offline outbox: reads every [PendingSubmissionEntity], POSTs them in one call to
 * `/api/sync/submissions/batch`, deletes accepted rows, and leaves rejected ones in place with
 * their reason attached so a future UI pass can surface "this didn't sync, here's why".
 */
@HiltWorker
class SubmissionSyncWorker @AssistedInject constructor(
    @Assisted context: Context,
    @Assisted params: WorkerParameters,
    private val apiService: ApiService,
    private val pendingSubmissionDao: PendingSubmissionDao,
) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        val pending = pendingSubmissionDao.getAll()
        if (pending.isEmpty()) return Result.success()

        val request = BatchSubmissionRequestDto(
            submissions = pending.map {
                BatchSubmissionItemDto(
                    competitionId = it.competitionServerId,
                    epochDayLocal = it.epochDayLocal,
                    count = it.count,
                    clientSubmissionId = it.clientSubmissionId,
                )
            }
        )

        return when (val result = safeApiCall { apiService.syncSubmissionsBatch(request) }) {
            is ApiResult.Success -> {
                val byClientId = pending.associateBy { it.clientSubmissionId }
                result.data.results.forEach { item ->
                    val row = byClientId[item.clientSubmissionId] ?: return@forEach
                    if (item.status == "accepted") {
                        pendingSubmissionDao.delete(row.competitionId, row.userId, row.epochDayLocal)
                    } else {
                        Log.w(TAG, "Submission rejected for competition=${row.competitionServerId} day=${row.epochDayLocal}: ${item.reason}")
                        pendingSubmissionDao.markRejected(row.competitionId, row.userId, row.epochDayLocal, item.reason ?: "Rejected by server")
                    }
                }
                Result.success()
            }
            is ApiResult.NetworkError -> Result.retry()
            is ApiResult.KnownError -> {
                Log.w(TAG, "Batch sync failed: ${result.code} ${result.message}")
                Result.retry()
            }
            is ApiResult.UnknownError -> Result.retry()
        }
    }

    companion object {
        private const val TAG = "SubmissionSyncWorker"
        const val UNIQUE_PERIODIC_NAME = "submission_sync_periodic"
        const val UNIQUE_ONE_TIME_NAME = "submission_sync_one_time"
    }
}
