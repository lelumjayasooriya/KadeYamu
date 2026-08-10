package com.geniusbuild.kadeyamu.notifications

import android.content.Context
import androidx.work.Data
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import com.geniusbuild.kadeyamu.data.model.GroceryList
import java.util.Calendar
import java.util.concurrent.TimeUnit

object NotificationScheduler {

    fun scheduleReminder(context: Context, list: GroceryList, hour: Int, minute: Int) {
        val workManager = WorkManager.getInstance(context)

        // Cancel existing work for this list if any
        workManager.cancelAllWorkByTag(list.listId)

        val targetDate = list.targetDate ?: return // No date set, nothing to remind about
        val initialDelay = calculateDelay(targetDate, hour, minute)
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

    // Every scheduled reminder belongs to the signed-in account's lists, so on account
    // deletion the whole queue is stale and can be dropped wholesale.
    fun cancelAll(context: Context) {
        WorkManager.getInstance(context).cancelAllWork()
    }

    private fun calculateDelay(targetDate: Long, hour: Int, minute: Int): Long {
        val calendar = Calendar.getInstance()
        calendar.timeInMillis = targetDate

        calendar.set(Calendar.HOUR_OF_DAY, hour)
        calendar.set(Calendar.MINUTE, minute)
        calendar.set(Calendar.SECOND, 0)

        val now = System.currentTimeMillis()
        return calendar.timeInMillis - now
    }
}
