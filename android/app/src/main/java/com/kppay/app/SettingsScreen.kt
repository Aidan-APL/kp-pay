package com.kppay.app

import android.Manifest
import android.net.Uri
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

@Composable
fun SettingsScreen(store: BudgetStore, onBack: () -> Unit) {
    val context = LocalContext.current
    val settings = store.settings
    var message by remember { mutableStateOf<String?>(null) }
    var pendingRestore by remember { mutableStateOf<KPPayData?>(null) }
    var notificationsOff by remember { mutableStateOf(false) }
    // Which reminder switch asked for notification permission.
    var turningOn by remember { mutableStateOf<String?>(null) }

    fun applyTurnOn(which: String?) {
        when (which) {
            "bills" -> store.updateSettings { it.copy(billReminders = true) }
            "payday" -> store.updateSettings { it.copy(paydayReminder = true) }
        }
    }

    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) applyTurnOn(turningOn) else notificationsOff = true
        turningOn = null
    }

    fun turnOn(which: String) {
        if (Reminders.canNotify(context)) {
            applyTurnOn(which)
        } else if (Build.VERSION.SDK_INT >= 33) {
            turningOn = which
            permission.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    val pickFolder = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri: Uri? ->
        if (uri != null) {
            try {
                store.setBackupFolder(uri)
                message = if (store.backUpNow()) "Backed up to ${store.settings.backupFolderName}." else "Couldn't back up to that folder. Try another one."
            } catch (e: Exception) {
                message = "Couldn't use that folder. Try another one."
            }
        }
    }
    val saveFile = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri: Uri? ->
        if (uri != null) {
            message = if (store.saveBackupTo(uri)) "Backup file saved." else "Couldn't save the backup file."
        }
    }
    val pickBackup = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri != null) {
            val data = store.readBackup(uri)
            if (data == null) {
                message = "That file isn't a KP Pay backup. Pick a file whose name starts with KPPay-backup."
            } else {
                pendingRestore = data
            }
        }
    }

    Column(
        Modifier
            .fillMaxSize()
            .background(KP.Background)
            .statusBarsPadding(),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 4.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = KP.Accent)
            }
            Text("Settings", color = KP.Text, fontSize = 20.sp, fontWeight = FontWeight.Bold)
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(24.dp),
        ) {
            // ---- Reminders ----
            Column {
                SectionLabel("Reminders")
                KPCard {
                    SwitchRow("Bill reminders", "Before each payment comes out", settings.billReminders) { on ->
                        if (on) turnOn("bills") else store.updateSettings { it.copy(billReminders = false) }
                    }
                    if (settings.billReminders) {
                        CardDivider()
                        MenuRow(
                            "Remind me",
                            if (settings.remindDayBefore) "Day before" else "Same day",
                            listOf("Day before" to true, "Same day" to false),
                        ) { value -> store.updateSettings { it.copy(remindDayBefore = value) } }
                        CardDivider()
                        MenuRow(
                            "At",
                            timeLabel(settings.remindHour, settings.remindMinute),
                            listOf(7, 8, 9, 12, 18, 20).map { timeLabel(it, 0) to it },
                        ) { hour -> store.updateSettings { it.copy(remindHour = hour, remindMinute = 0) } }
                        CardDivider()
                        MenuRow(
                            "Only payments over",
                            if (settings.minReminderAmount == 0.0) "Any amount" else moneyShort(settings.minReminderAmount),
                            listOf(0.0, 10.0, 25.0, 50.0, 100.0).map { (if (it == 0.0) "Any amount" else moneyShort(it)) to it },
                        ) { value -> store.updateSettings { it.copy(minReminderAmount = value) } }
                    }
                    CardDivider()
                    SwitchRow("Payday reminder", "Morning of the ${ordinal(store.payday)}", settings.paydayReminder) { on ->
                        if (on) turnOn("payday") else store.updateSettings { it.copy(paydayReminder = false) }
                    }
                }
            }

            // ---- Backup ----
            Column {
                SectionLabel("Backup")
                KPCard {
                    val hasBackup = settings.lastBackup != null
                    Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .clip(CircleShape)
                                .background(if (hasBackup) KP.SoftGreen else KP.WarningBg),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                if (hasBackup) Icons.Filled.Check else Icons.Filled.Warning,
                                contentDescription = null,
                                tint = if (hasBackup) KP.Accent else KP.Warning,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text("Last backup", color = KP.Text, fontSize = 16.sp)
                            Text(lastBackupText(settings), color = KP.Secondary, fontSize = 13.sp)
                        }
                        Button(
                            onClick = {
                                if (settings.backupFolderUri == null) {
                                    message = "Choose a folder for backups."
                                    pickFolder.launch(null)
                                } else {
                                    message = if (store.backUpNow()) "Backed up." else "Backup didn't work. Try choosing the folder again."
                                }
                            },
                            shape = RoundedCornerShape(18.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = KP.Accent, contentColor = KP.OnAccent),
                        ) { Text("Back up now", fontWeight = FontWeight.Bold) }
                    }
                    CardDivider()
                    LinkRow(
                        "Backup folder",
                        settings.backupFolderName ?: "Not chosen yet",
                        if (settings.backupFolderName == null) "Choose" else "Change",
                    ) { pickFolder.launch(null) }
                    CardDivider()
                    LinkRow("Save a backup file", "Choose where to save one copy", "Save") {
                        saveFile.launch(store.backupFileName() + ".json")
                    }
                    CardDivider()
                    SwitchRow("Back up every week", "When you open the app. Keeps the last 4.", settings.weeklyBackup) { on ->
                        store.updateSettings { it.copy(weeklyBackup = on) }
                    }
                    CardDivider()
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 52.dp)
                            .clickable { pickBackup.launch(arrayOf("*/*")) }
                            .padding(horizontal = 16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text("Restore from a backup", color = KP.Text, fontSize = 16.sp, modifier = Modifier.weight(1f))
                        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = KP.Secondary)
                    }
                }
                message?.let {
                    Text(it, color = KP.Accent, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(start = 4.dp, top = 10.dp))
                }
                Text(
                    "Pick a folder such as Google Drive or Downloads so your payments and salary are safe even if the app is deleted.",
                    color = KP.Secondary,
                    fontSize = 13.sp,
                    modifier = Modifier.padding(start = 4.dp, top = 10.dp),
                )
            }
        }
    }

    pendingRestore?.let { backup ->
        AlertDialog(
            onDismissRequest = { pendingRestore = null },
            containerColor = KP.Card,
            title = { Text("Restore this backup?", color = KP.Text) },
            text = { Text("Your payments, salary and payday in KP Pay will be replaced with the ones in the backup.", color = KP.Secondary) },
            confirmButton = {
                TextButton(onClick = {
                    store.restore(backup)
                    pendingRestore = null
                    message = "Restored from backup."
                }) { Text("Restore", color = KP.Danger) }
            },
            dismissButton = {
                TextButton(onClick = { pendingRestore = null }) { Text("Cancel", color = KP.Accent) }
            },
        )
    }

    if (notificationsOff) {
        AlertDialog(
            onDismissRequest = { notificationsOff = false },
            containerColor = KP.Card,
            title = { Text("Notifications are off", color = KP.Text) },
            text = { Text("To get reminders, allow notifications for KP Pay in your phone's Settings app.", color = KP.Secondary) },
            confirmButton = {
                TextButton(onClick = { notificationsOff = false }) { Text("OK", color = KP.Accent) }
            },
        )
    }
}

private fun timeLabel(hour: Int, minute: Int): String {
    val h = if (hour % 12 == 0) 12 else hour % 12
    val m = if (minute == 0) "" else ":" + minute.toString().padStart(2, '0')
    return "$h$m${if (hour < 12) "am" else "pm"}"
}

private fun lastBackupText(settings: AppSettings): String {
    val last = settings.lastBackup ?: return "Never backed up"
    val time = Instant.ofEpochMilli(last).atZone(ZoneId.systemDefault())
        .format(DateTimeFormatter.ofPattern("d MMM, HH:mm", Locale.UK))
    return settings.backupFolderName?.let { "$time · $it" } ?: time
}

@Composable
private fun SwitchRow(title: String, detail: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, color = KP.Text, fontSize = 16.sp)
            Text(detail, color = KP.Secondary, fontSize = 13.sp)
        }
        Switch(
            checked = checked,
            onCheckedChange = onChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = KP.Text,
                checkedTrackColor = KP.Accent,
                uncheckedThumbColor = KP.Secondary,
                uncheckedTrackColor = KP.Divider,
                uncheckedBorderColor = KP.Divider,
            ),
        )
    }
}

@Composable
private fun <T> MenuRow(title: String, current: String, options: List<Pair<String, T>>, onPick: (T) -> Unit) {
    var open by remember { mutableStateOf(false) }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(title, color = KP.Text, fontSize = 16.sp, modifier = Modifier.weight(1f))
        Box {
            TextButton(
                onClick = { open = true },
                modifier = Modifier.clip(RoundedCornerShape(10.dp)).background(KP.Divider),
            ) {
                Text(current, color = KP.Accent, fontWeight = FontWeight.SemiBold)
            }
            DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
                for ((label, value) in options) {
                    DropdownMenuItem(
                        text = { Text(label) },
                        onClick = {
                            onPick(value)
                            open = false
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun LinkRow(title: String, detail: String, action: String, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, color = KP.Text, fontSize = 16.sp)
            Text(detail, color = KP.Secondary, fontSize = 13.sp)
        }
        Text(action, color = KP.Accent, fontWeight = FontWeight.SemiBold)
    }
}
