package com.example.attendance

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters

// Runs one sync in the background (periodic work or a retry).
// Gets the repository straight from the app's container.
class SyncWorker(appContext: Context, params: WorkerParameters) :
    CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val syncRepository = (applicationContext as AttendanceApp).container.syncRepository
        return syncRepository.sync().fold(
            onSuccess = { Result.success() },
            onFailure = { Result.retry() }
        )
    }
}
