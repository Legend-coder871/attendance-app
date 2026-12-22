package com.example.attendance

import android.app.Application
import androidx.work.Constraints
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import com.example.attendance.data.AppContainer
import java.util.concurrent.TimeUnit

// The app's entry point. Created once, before any screen.
class AttendanceApp : Application() {

    // One place that holds everything the screens need (database, API, ...).
    val container: AppContainer = AppContainer(this)

    override fun onCreate() {
        super.onCreate()

        // Sync every 15 minutes, but only while the device has a network
        // connection. KEEP: if this schedule is already enqueued, leave it.
        val constraints = Constraints.Builder()
            .setRequiredNetworkType(NetworkType.CONNECTED)
            .build()
        val request = PeriodicWorkRequestBuilder<SyncWorker>(15, TimeUnit.MINUTES)
            .setConstraints(constraints)
            .build()
        WorkManager.getInstance(this).enqueueUniquePeriodicWork(
            "auto_sync",
            ExistingPeriodicWorkPolicy.KEEP,
            request
        )
    }
}
