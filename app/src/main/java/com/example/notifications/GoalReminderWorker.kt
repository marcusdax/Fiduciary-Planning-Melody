package com.example.notifications

import android.annotation.SuppressLint
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import com.example.MainActivity
import com.example.R
import com.example.data.demo.DemoGoalsDataSource
import com.example.data.firestore.GoalsRepository
import com.example.domain.engine.Formatters
import com.example.domain.model.FinancialGoal
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import java.time.LocalDate

class GoalReminderWorker(
    appContext: Context,
    workerParams: WorkerParameters
) : CoroutineWorker(appContext, workerParams) {

    companion object {
        const val KEY_FORCE_NOTIFY = "force_notify"
        const val KEY_IS_DEMO = "is_demo"
        const val KEY_NOTIFIED_COUNT = "notified_count"
        private const val PREFS_NAME = "goal_reminder_prefs"
    }

    @SuppressLint("MissingPermission")
    override suspend fun doWork(): Result {
        val user = Firebase.auth.currentUser
        val isDemo = inputData.getBoolean(KEY_IS_DEMO, false)
        if (user == null && !isDemo) return Result.success()

        if (!GoalReminderScheduler.hasNotificationPermission(applicationContext)) {
            return Result.success()
        }

        GoalReminderScheduler.ensureNotificationChannel(applicationContext)

        val ownerId = user?.uid ?: DemoGoalsDataSource.DEMO_USER_ID
        val goalsResult = if (user != null) {
            GoalsRepository(applicationContext).fetchGoalsOnce(user.uid)
        } else {
            DemoGoalsDataSource.fetchGoalsOnce(DemoGoalsDataSource.DEMO_USER_ID)
        }
        val goals = goalsResult.getOrElse {
            return if (runAttemptCount < 3) Result.retry() else Result.failure()
        }

        val today = LocalDate.now()
        val approachingGoals = goals.filter { it.isDeadlineApproaching(today) }
        if (approachingGoals.isEmpty()) {
            return Result.success(workDataOf(KEY_NOTIFIED_COUNT to 0))
        }

        val forceNotify = inputData.getBoolean(KEY_FORCE_NOTIFY, false)
        val prefs = applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val todayKey = today.toString()
        val notificationManager = NotificationManagerCompat.from(applicationContext)

        var notifiedCount = 0
        approachingGoals.forEach { goal ->
            val dedupKey = "sent_${ownerId}_${goal.id}"
            val alreadySentToday = prefs.getString(dedupKey, null) == todayKey
            if (forceNotify || !alreadySentToday) {
                postGoalNotification(notificationManager, goal, today)
                prefs.edit().putString(dedupKey, todayKey).apply()
                notifiedCount++
            }
        }

        return Result.success(workDataOf(KEY_NOTIFIED_COUNT to notifiedCount))
    }

    @SuppressLint("MissingPermission")
    private fun postGoalNotification(
        notificationManager: NotificationManagerCompat,
        goal: FinancialGoal,
        today: LocalDate
    ) {
        val daysLeft = goal.daysRemaining(today).coerceAtLeast(0L)
        val dayLabel = when (daysLeft) {
            0L -> "today"
            1L -> "in 1 day"
            else -> "in $daysLeft days"
        }
        val title = "Goal deadline approaching: ${goal.name}"
        val summary = "Target ${goal.formattedTargetDate()} ($dayLabel) · ${Formatters.money(goal.remainingAmount)} left to fund"
        val bigText = "$summary. Currently ${Formatters.money(goal.currentAmount)} of ${Formatters.money(goal.targetAmount)} (${Formatters.pct(goal.progressPercent, 0)} funded)."

        val tapIntent = Intent(applicationContext, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pendingIntent = PendingIntent.getActivity(
            applicationContext,
            goal.id.hashCode(),
            tapIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(
            applicationContext,
            GoalReminderScheduler.CHANNEL_ID
        )
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(title)
            .setContentText(summary)
            .setStyle(NotificationCompat.BigTextStyle().bigText(bigText))
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
            .build()

        notificationManager.notify(goal.id.hashCode(), notification)
    }
}
