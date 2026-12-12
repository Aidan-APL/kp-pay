package com.kppay.app

import android.Manifest
import android.annotation.SuppressLint
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.Worker
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import java.time.Duration
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale
import java.util.concurrent.TimeUnit

/**
 * Bill and payday reminders. They're scheduled on the phone with WorkManager,
 * so they need no server or account.
 */
object Reminders {
    const val CHANNEL_ID = "reminders"
    private const val TAG = "kppay-reminder"
    private const val MAX_PENDING = 60

    private data class Planned(val fire: LocalDateTime, val id: Int, val title: String, val body: String)

    fun ensureChannel(context: Context) {
        val channel = NotificationChannel(CHANNEL_ID, "Reminders", NotificationManager.IMPORTANCE_DEFAULT).apply {
            description = "Bill and payday reminders"
        }
        context.getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
    }

    fun canNotify(context: Context): Boolean =
        Build.VERSION.SDK_INT < 33 ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
            PackageManager.PERMISSION_GRANTED

    /** Rebuilds all KP Pay reminders from the current payments and settings. */
    fun reschedule(context: Context, store: BudgetStore) {
        val work = WorkManager.getInstance(context)
        work.cancelAllWorkByTag(TAG)
        val now = LocalDateTime.now()
        for (plan in plan(store)) {
            val delay = Duration.between(now, plan.fire).toMillis()
            if (delay <= 0) continue
            val request = OneTimeWorkRequestBuilder<ReminderWorker>()
                .setInitialDelay(delay, TimeUnit.MILLISECONDS)
                .setInputData(workDataOf("id" to plan.id, "title" to plan.title, "body" to plan.body))
                .addTag(TAG)
                .build()
            work.enqueue(request)
        }
    }

    private fun plan(store: BudgetStore): List<Planned> {
        val s = store.settings
        val now = LocalDateTime.now()
        val first = store.currentPeriod()
        val periods = listOf(first, first.plusMonths(1), first.plusMonths(2))
        val out = mutableListOf<Planned>()
        val dayFormat = DateTimeFormatter.ofPattern("EEE d MMM", Locale.UK)

        if (s.billReminders) {
            // One notification per day, covering everything that comes out that day.
            val byDay = linkedMapOf<LocalDate, MutableList<Pair<Payment, java.time.YearMonth>>>()
            for (period in periods) {
                for (payment in store.payments(period)) {
                    if (payment.amount < s.minReminderAmount) continue
                    byDay.getOrPut(store.dateOf(payment, period)) { mutableListOf() } += payment to period
                }
            }
            for ((due, items) in byDay) {
                val remindDay = if (s.remindDayBefore) due.minusDays(1) else due
                val fire = remindDay.atTime(s.remindHour, s.remindMinute)
                if (!fire.isAfter(now)) continue
                val sorted = items.sortedByDescending { it.first.amount }
                val whenText = if (s.remindDayBefore) "tomorrow" else "today"
                val dayText = due.format(dayFormat)
                val title: String
                var body: String
                if (sorted.size == 1) {
                    val p = sorted[0].first
                    title = "${p.name} comes out $whenText"
                    body = "${money(p.amount)} on $dayText."
                } else {
                    title = "${sorted.size} payments come out $whenText"
                    val parts = sorted.map { "${it.first.name} ${money(it.first.amount)}" }
                    body = parts.dropLast(1).joinToString(", ") + " and " + parts.last() + " on $dayText."
                }
                val left = store.leftOver(sorted[0].second)
                if (left >= 0) body += " You’ll still have ${money(left)} left until payday."
                out += Planned(fire, ("bill" + fire).hashCode(), title, body)
            }
        }

        if (s.paydayReminder) {
            for (period in periods) {
                val fire = store.periodStart(period).atTime(s.remindHour, s.remindMinute)
                if (!fire.isAfter(now)) continue
                val salary = store.salary(period)
                val moneyText = if (salary > 0) "${money(salary)} should be in your account. " else ""
                out += Planned(
                    fire,
                    ("payday" + fire).hashCode(),
                    "It’s payday",
                    moneyText + "Your new pay period runs ${store.periodTitle(period)}.",
                )
            }
        }
        return out.sortedBy { it.fire }.take(MAX_PENDING)
    }
}

class ReminderWorker(context: Context, params: WorkerParameters) : Worker(context, params) {
    // Permission is checked by Reminders.canNotify before posting.
    @SuppressLint("MissingPermission")
    override fun doWork(): Result {
        val context = applicationContext
        if (!Reminders.canNotify(context)) return Result.success()
        Reminders.ensureChannel(context)
        val open = PendingIntent.getActivity(
            context,
            0,
            Intent(context, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val title = inputData.getString("title") ?: return Result.success()
        val body = inputData.getString("body") ?: ""
        val notification = NotificationCompat.Builder(context, Reminders.CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setContentIntent(open)
            .setAutoCancel(true)
            .build()
        try {
            NotificationManagerCompat.from(context).notify(inputData.getInt("id", 1), notification)
        } catch (e: SecurityException) {
            // Notifications were turned off after the reminder was set.
        }
        return Result.success()
    }
}
