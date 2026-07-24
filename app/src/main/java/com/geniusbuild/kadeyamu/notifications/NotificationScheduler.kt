package com.geniusbuild.kadeyamu.notifications

import android.content.Context
import androidx.work.Data
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import com.geniusbuild.kadeyamu.data.model.GroceryList
import java.util.Calendar
import java.util.concurrent.TimeUnit

object NotificationScheduler {

    fun scheduleReminder(context: Context, list: GroceryList, timeSlot: String) {
        val workManager = WorkManager.getInstance(context)

        // Cancel existing work for this list if any
        workManager.cancelAllWorkByTag(list.listId)

        val initialDelay = calculateDelay(list.targetDate, timeSlot)
        if (initialDelay <= 0) return // Already past or invalid

        val inputData = Data.Builder()
            .putString("listId", list.listId)
            .putString("shopName", list.shopName)
            .build()

        val workRequest = OneTimeWorkRequestBuilder<NotificationWorker>()
            .setInitialDelay(initialDelay, TimeUnit.MILLISECONDS)
            .setInputData(inputData)
            .addTag(list.listId)
            .build()

        workManager.enqueue(workRequest)
    }

    fun cancelReminder(context: Context, listId: String) {
        WorkManager.getInstance(context).cancelAllWorkByTag(listId)
    }

    private fun calculateDelay(targetDate: Long, timeSlot: String): Long {
        val calendar = Calendar.getInstance()
        calendar.timeInMillis = targetDate

        val hour = when (timeSlot) {
            "Morning" -> 8
            "Afternoon" -> 12
            "Evening" -> 17
            "Night" -> 21
            else -> 8
        }

        calendar.set(Calendar.HOUR_OF_DAY, hour)
        calendar.set(Calendar.MINUTE, 0)
        calendar.set(Calendar.SECOND, 0)

        val now = System.currentTimeMillis()
        return calendar.timeInMillis - now
    }
}
