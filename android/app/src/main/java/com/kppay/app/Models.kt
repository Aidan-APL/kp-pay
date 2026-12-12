package com.kppay.app

import kotlinx.serialization.Serializable
import java.time.YearMonth
import java.util.UUID

/** Bills, Food, Personal or Other. */
@Serializable
enum class PayCategory(val label: String) {
    BILLS("Bills"),
    FOOD("Food"),
    PERSONAL("Personal"),
    OTHER("Other"),
}

/**
 * An outgoing payment. Either repeats every pay period from [start]
 * (until [end], if set) or happens once, in the [start] pay period.
 * Pay periods are named by the month they start in, as "yyyy-MM".
 */
@Serializable
data class Payment(
    val id: String = UUID.randomUUID().toString(),
    val name: String,
    val amount: Double,
    val category: PayCategory,
    val repeatsMonthly: Boolean,
    val start: String,
    val end: String? = null,
    /** Day of the month it comes out (1–31). */
    val dayOfMonth: Int = 1,
    /** When it was added, in milliseconds since 1970. */
    val addedOn: Long = System.currentTimeMillis(),
) {
    val startPeriod: YearMonth get() = YearMonth.parse(start)
    val endPeriod: YearMonth? get() = end?.let { YearMonth.parse(it) }

    fun appliesTo(period: YearMonth): Boolean {
        if (!repeatsMonthly) return period == startPeriod
        if (period < startPeriod) return false
        val last = endPeriod
        return last == null || period <= last
    }
}

/** Take-home salary for one pay period, or for every pay period from [period] on. */
@Serializable
data class SalaryEntry(
    val id: String = UUID.randomUUID().toString(),
    val period: String,
    val amount: Double,
    val everyMonthFromHere: Boolean,
)

@Serializable
data class AppSettings(
    // Reminders
    val billReminders: Boolean = false,
    val remindDayBefore: Boolean = true,
    val remindHour: Int = 8,
    val remindMinute: Int = 0,
    val minReminderAmount: Double = 50.0,
    val paydayReminder: Boolean = false,
    // Backup
    val weeklyBackup: Boolean = false,
    val lastBackup: Long? = null,
    val backupFolderUri: String? = null,
    val backupFolderName: String? = null,
)

/** Everything KP Pay saves. Also the format of a backup file. */
@Serializable
data class KPPayData(
    val payments: List<Payment> = emptyList(),
    val salaries: List<SalaryEntry> = emptyList(),
    val payday: Int? = null,
    val settings: AppSettings? = null,
)

fun YearMonth.key(): String = toString() // "2026-11"
