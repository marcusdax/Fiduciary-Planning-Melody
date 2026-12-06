package com.example.notifications

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.content.ContextCompat
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.workDataOf
import java.util.concurrent.TimeUnit

object GoalReminderScheduler {
    const val CHANNEL_ID = "goal_deadlines"
    private const val CHANNEL_NAME = "Financial Goal Reminders"
    private const val CHANNEL_DESC = "Local alerts when a financial goal's target date is approaching."
    private const val PERIODIC_WORK_NAME = "goal_deadline_periodic_check"
    private const val IMMEDIATE_WORK_NAME = "goal_deadline_immediate_check"

    fun ensureNotificationChannel(context: Context) {
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
            ?: return
        val existing = manager.getNotificationChannel(CHANNEL_ID)
        if (existing == null) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                CHANNEL_NAME,
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = CHANNEL_DESC
            }
            manager.createNotificationChannel(channel)
        }
    }

    fun hasNotificationPermission(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }

    fun schedulePeriodicReminders(context: Context) {
        val appContext = context.applicationContext
        ensureNotificationChannel(appContext)
        val request = PeriodicWorkRequestBuilder<GoalReminderWorker>(
            12L,
            TimeUnit.HOURS
        ).build()
        WorkManager.getInstance(appContext).enqueueUniquePeriodicWork(
            PERIODIC_WORK_NAME,
            ExistingPeriodicWorkPolicy.UPDATE,
            request
        )
    }

    fun triggerImmediateCheck(
        context: Context,
        forceNotify: Boolean = true,
        isDemo: Boolean = false
    ) {
        val appContext = context.applicationContext
        ensureNotificationChannel(appContext)
        val request = OneTimeWorkRequestBuilder<GoalReminderWorker>()
            .setInputData(
                workDataOf(
                    GoalReminderWorker.KEY_FORCE_NOTIFY to forceNotify,
                    GoalReminderWorker.KEY_IS_DEMO to isDemo
                )
            )
            .build()
        WorkManager.getInstance(appContext).enqueueUniqueWork(
            IMMEDIATE_WORK_NAME,
            ExistingWorkPolicy.REPLACE,
            request
        )
    }
}
