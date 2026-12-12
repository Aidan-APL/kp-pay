package com.kppay.app

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.documentfile.provider.DocumentFile
import kotlinx.serialization.json.Json
import java.io.File
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.util.Locale
import java.util.UUID
import kotlin.math.min

val kpJson = Json {
    ignoreUnknownKeys = true
    encodeDefaults = true
    prettyPrint = true
}

/** Holds the salary, payments and settings, and saves them on the phone. */
class BudgetStore(private val context: Context) {
    var payments by mutableStateOf(listOf<Payment>())
        private set
    var salaries by mutableStateOf(listOf<SalaryEntry>())
        private set
    /** Day of the month you get paid. Each pay period runs from this day to the day before the next payday. */
    var payday by mutableStateOf(18)
        private set
    var settings by mutableStateOf(AppSettings())
        private set

    private val file = File(context.filesDir, "kppay.json")

    init {
        load()
    }

    // ---- Saving ----

    private fun load() {
        if (!file.exists()) return
        try {
            val data = kpJson.decodeFromString(KPPayData.serializer(), file.readText())
            payments = data.payments
            salaries = data.salaries
            payday = data.payday ?: 18
            settings = data.settings ?: AppSettings()
        } catch (e: Exception) {
            // Keep the defaults if the file can't be read.
        }
    }

    private fun save() {
        val data = KPPayData(payments, salaries, payday, settings)
        val tmp = File(context.filesDir, "kppay.json.tmp")
        tmp.writeText(kpJson.encodeToString(KPPayData.serializer(), data))
        tmp.renameTo(file)
        Reminders.reschedule(context, this)
    }

    /** Called whenever the app is opened. */
    fun appOpened() {
        Reminders.reschedule(context, this)
        backUpIfDue()
    }

    // ---- Pay periods ----
    // A pay period is named by the month it starts in: with payday on the
    // 18th, November 2026 means 18 Nov – 17 Dec.

    fun periodStart(period: YearMonth): LocalDate = period.atDay(min(payday, period.lengthOfMonth()))

    fun periodEnd(period: YearMonth): LocalDate = periodStart(period.plusMonths(1)).minusDays(1)

    fun periodTitle(period: YearMonth): String {
        val f = DateTimeFormatter.ofPattern("d MMM", Locale.UK)
        return "${periodStart(period).format(f)} – ${periodEnd(period).format(f)}"
    }

    fun currentPeriod(): YearMonth {
        val today = LocalDate.now()
        val thisMonth = YearMonth.from(today)
        return if (!today.isBefore(periodStart(thisMonth))) thisMonth else thisMonth.minusMonths(1)
    }

    fun daysUntilPayday(period: YearMonth): Long =
        java.time.temporal.ChronoUnit.DAYS.between(LocalDate.now(), periodStart(period.plusMonths(1)))

    /** The date a payment comes out within a pay period. */
    fun dateOf(payment: Payment, period: YearMonth): LocalDate {
        val month = if (payment.dayOfMonth >= payday) period else period.plusMonths(1)
        return month.atDay(min(payment.dayOfMonth, month.lengthOfMonth()))
    }

    // ---- Salary ----

    fun salary(period: YearMonth): Double {
        val key = period.key()
        salaries.lastOrNull { it.period == key && !it.everyMonthFromHere }?.let { return it.amount }
        return salaries
            .filter { it.everyMonthFromHere && YearMonth.parse(it.period) <= period }
            .maxByOrNull { YearMonth.parse(it.period) }
            ?.amount ?: 0.0
    }

    fun isOneOffSalary(period: YearMonth): Boolean =
        salaries.any { it.period == period.key() && !it.everyMonthFromHere }

    fun setSalary(amount: Double, period: YearMonth, everyMonth: Boolean) {
        val key = period.key()
        val list = salaries.filterNot { !it.everyMonthFromHere && it.period == key }.filterNot {
            everyMonth && it.everyMonthFromHere && YearMonth.parse(it.period) >= period
        }
        salaries = list + SalaryEntry(period = key, amount = amount, everyMonthFromHere = everyMonth)
        save()
    }

    fun changePayday(day: Int) {
        payday = day.coerceIn(1, 31)
        save()
    }

    // ---- Payments ----

    fun payments(period: YearMonth): List<Payment> = payments.filter { it.appliesTo(period) }

    fun payments(period: YearMonth, category: PayCategory): List<Payment> =
        payments(period)
            .filter { it.category == category }
            .sortedWith(compareBy({ dateOf(it, period) }, { it.name }))

    fun total(period: YearMonth): Double = payments(period).sumOf { it.amount }

    fun total(period: YearMonth, category: PayCategory): Double =
        payments(period, category).sumOf { it.amount }

    fun leftOver(period: YearMonth): Double = salary(period) - total(period)

    /** Payments in this pay period that haven't come out yet. */
    fun stillToCome(period: YearMonth): Double {
        val today = LocalDate.now()
        return payments(period).filter { dateOf(it, period).isAfter(today) }.sumOf { it.amount }
    }

    fun hasData(period: YearMonth): Boolean = salary(period) > 0 || payments(period).isNotEmpty()

    fun add(payment: Payment) {
        payments = payments + payment
        save()
    }

    /**
     * Saves an edit made while looking at [period]. Changes to a repeating payment
     * apply from that pay period on; earlier ones keep the old version.
     */
    fun update(old: Payment, edited: Payment, period: YearMonth) {
        val list = payments.filterNot { it.id == old.id }.toMutableList()
        if (old.repeatsMonthly) {
            val startedEarlier = period > old.startPeriod
            if (startedEarlier) {
                list += old.copy(end = period.minusMonths(1).key())
            }
            if (edited.repeatsMonthly) {
                list += edited.copy(
                    id = if (startedEarlier) UUID.randomUUID().toString() else old.id,
                    start = maxOf(period, old.startPeriod).key(),
                    end = old.end,
                )
            } else {
                // Changed for this pay period only: the repeating payment carries on afterwards.
                list += edited.copy(id = UUID.randomUUID().toString(), start = period.key(), end = null)
                val next = period.plusMonths(1)
                val oldEnd = old.endPeriod
                if (oldEnd == null || next <= oldEnd) {
                    list += old.copy(id = UUID.randomUUID().toString(), start = next.key())
                }
            }
        } else {
            list += edited.copy(start = if (edited.repeatsMonthly) old.start else period.key(), end = null)
        }
        payments = list
        save()
    }

    /** Skip a repeating payment for one pay period only. */
    fun skip(payment: Payment, period: YearMonth) {
        val list = payments.filterNot { it.id == payment.id }.toMutableList()
        if (period > payment.startPeriod) {
            list += payment.copy(end = period.minusMonths(1).key())
        }
        val next = period.plusMonths(1)
        val end = payment.endPeriod
        if (end == null || next <= end) {
            list += payment.copy(id = UUID.randomUUID().toString(), start = next.key())
        }
        payments = list
        save()
    }

    /** Stop a repeating payment from [period] onwards. */
    fun stop(payment: Payment, period: YearMonth) {
        payments = if (period > payment.startPeriod) {
            payments.map { if (it.id == payment.id) it.copy(end = period.minusMonths(1).key()) else it }
        } else {
            payments.filterNot { it.id == payment.id }
        }
        save()
    }

    fun delete(payment: Payment) {
        payments = payments.filterNot { it.id == payment.id }
        save()
    }

    // ---- Settings ----

    fun updateSettings(change: (AppSettings) -> AppSettings) {
        settings = change(settings)
        save()
    }

    // ---- Backup ----
    // Backups are JSON files in a folder the user picks once (for example
    // Google Drive or Downloads). Android remembers access to that folder.

    fun backupJson(): String {
        val clean = settings.copy(lastBackup = null, backupFolderUri = null, backupFolderName = null)
        return kpJson.encodeToString(KPPayData.serializer(), KPPayData(payments, salaries, payday, clean))
    }

    fun backupFileName(): String =
        "KPPay-backup-" + LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd-HHmm", Locale.UK))

    fun setBackupFolder(uri: Uri) {
        val flags = Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
        context.contentResolver.takePersistableUriPermission(uri, flags)
        val name = DocumentFile.fromTreeUri(context, uri)?.name ?: "Chosen folder"
        updateSettings { it.copy(backupFolderUri = uri.toString(), backupFolderName = name) }
    }

    /** Saves a backup in the chosen folder and keeps the newest 4. Returns false if it couldn't. */
    fun backUpNow(): Boolean {
        val folderUri = settings.backupFolderUri ?: return false
        return try {
            val folder = DocumentFile.fromTreeUri(context, Uri.parse(folderUri)) ?: return false
            val newFile = folder.createFile("application/json", backupFileName()) ?: return false
            context.contentResolver.openOutputStream(newFile.uri, "wt")?.use {
                it.write(backupJson().toByteArray())
            } ?: return false
            folder.listFiles()
                .filter { (it.name ?: "").startsWith("KPPay-backup-") }
                .sortedByDescending { it.name ?: "" }
                .drop(4)
                .forEach { it.delete() }
            updateSettings { it.copy(lastBackup = System.currentTimeMillis()) }
            true
        } catch (e: Exception) {
            false
        }
    }

    /** Writes one backup to a file the user created with the Files picker. */
    fun saveBackupTo(uri: Uri): Boolean = try {
        context.contentResolver.openOutputStream(uri, "wt")?.use { it.write(backupJson().toByteArray()) }
        updateSettings { it.copy(lastBackup = System.currentTimeMillis()) }
        true
    } catch (e: Exception) {
        false
    }

    /** Weekly automatic backup, run when the app is opened. */
    private fun backUpIfDue() {
        if (!settings.weeklyBackup || settings.backupFolderUri == null) return
        val last = settings.lastBackup
        if (last != null && System.currentTimeMillis() - last < 7L * 24 * 60 * 60 * 1000) return
        backUpNow()
    }

    fun readBackup(uri: Uri): KPPayData? = try {
        val text = context.contentResolver.openInputStream(uri)?.use { it.readBytes().decodeToString() }
        text?.let { kpJson.decodeFromString(KPPayData.serializer(), it) }
    } catch (e: Exception) {
        null
    }

    /** Replaces payments, salary and payday with a backup's. Settings on this phone stay as they are. */
    fun restore(data: KPPayData) {
        payments = data.payments
        salaries = data.salaries
        payday = data.payday ?: payday
        save()
    }
}
