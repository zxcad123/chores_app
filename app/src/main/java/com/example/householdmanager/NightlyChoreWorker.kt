package com.example.householdmanager

import android.content.Context
import androidx.work.Worker
import androidx.work.WorkerParameters

class NightlyChoreWorker(
    appContext: Context,
    params: WorkerParameters
) : Worker(appContext, params) {

    override fun doWork(): Result {
        return try {
            HouseholdDbHelper(applicationContext).syncHouseholdState()
            Result.success()
        } catch (error: Exception) {
            Result.retry()
        }
    }
}