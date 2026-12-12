package com.kppay.app

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.SelectableDates
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.abs

private val pickerDate = DateTimeFormatter.ofPattern("EEE d MMM", Locale.UK)

@Composable
private fun FullScreen(title: String, onClose: () -> Unit, content: @Composable () -> Unit) {
    Dialog(
        onDismissRequest = onClose,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false),
    ) {
        Surface(modifier = Modifier.fillMaxSize(), color = KP.Background) {
            Column(Modifier.fillMaxSize().statusBarsPadding().imePadding()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    TextButton(onClick = onClose) { Text("Cancel", color = KP.Accent, fontSize = 16.sp) }
                    Text(
                        title,
                        color = KP.Text,
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.weight(1f),
                        textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                    )
                    Spacer(Modifier.width(80.dp))
                }
                content()
            }
        }
    }
}

@Composable
private fun kpFieldColors() = OutlinedTextFieldDefaults.colors(
    focusedTextColor = KP.Text,
    unfocusedTextColor = KP.Text,
    focusedBorderColor = KP.Accent,
    unfocusedBorderColor = KP.Divider,
    focusedLabelColor = KP.Accent,
    unfocusedLabelColor = KP.Secondary,
    cursorColor = KP.Accent,
    focusedContainerColor = KP.Card,
    unfocusedContainerColor = KP.Card,
)

// ---------------- Add / edit a payment ----------------

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PaymentEditor(store: BudgetStore, period: YearMonth, existing: Payment?, onClose: () -> Unit) {
    val start = store.periodStart(period)
    val end = store.periodEnd(period)
    var name by remember { mutableStateOf(existing?.name ?: "") }
    var amountText by remember { mutableStateOf(existing?.let { editText(it.amount) } ?: "") }
    var category by remember { mutableStateOf(existing?.category ?: PayCategory.BILLS) }
    var repeats by remember { mutableStateOf(existing?.repeatsMonthly ?: true) }
    var date by remember {
        mutableStateOf(
            existing?.let { store.dateOf(it, period) }
                ?: if (period == store.currentPeriod()) LocalDate.now() else start,
        )
    }
    var showDatePicker by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }

    val amount = parseAmount(amountText)
    val canSave = name.isNotBlank() && (amount ?: 0.0) > 0
    val editingRepeating = existing?.repeatsMonthly == true

    FullScreen(if (existing == null) "Add a payment" else "Edit payment", onClose) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp),
        ) {
            Column {
                SectionLabel("Type")
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    for (row in PayCategory.entries.chunked(2)) {
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            for (item in row) {
                                val selected = item == category
                                Row(
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(56.dp)
                                        .clip(RoundedCornerShape(16.dp))
                                        .background(if (selected) item.selectedBackground else KP.Card)
                                        .border(
                                            BorderStroke(2.dp, if (selected) item.color else Color.Transparent),
                                            RoundedCornerShape(16.dp),
                                        )
                                        .clickable { category = item },
                                    horizontalArrangement = Arrangement.Center,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Icon(item.icon, contentDescription = null, tint = if (selected) item.color else KP.Secondary, modifier = Modifier.size(20.dp))
                                    Spacer(Modifier.width(8.dp))
                                    Text(
                                        item.label,
                                        color = if (selected) item.color else KP.Text,
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold,
                                        fontSize = 16.sp,
                                    )
                                }
                            }
                        }
                    }
                }
            }

            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                label = { Text("Name") },
                placeholder = { Text("e.g. Rent, Groceries, Gym") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                colors = kpFieldColors(),
                modifier = Modifier.fillMaxWidth(),
            )
            OutlinedTextField(
                value = amountText,
                onValueChange = { amountText = it },
                label = { Text(if (repeats) "Amount each month" else "Amount") },
                prefix = { Text("£", color = KP.Secondary) },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                colors = kpFieldColors(),
                modifier = Modifier.fillMaxWidth(),
            )

            KPCard {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("Comes out on", color = KP.Text, fontSize = 16.sp, modifier = Modifier.weight(1f))
                    TextButton(
                        onClick = { showDatePicker = true },
                        modifier = Modifier.clip(RoundedCornerShape(10.dp)).background(KP.Divider),
                    ) {
                        Text(date.format(pickerDate), color = KP.Accent, fontWeight = FontWeight.SemiBold)
                    }
                }
            }

            Column {
                SectionLabel(if (existing == null) "How often" else "Change it for")
                KPCard {
                    ChoiceRow(
                        if (editingRepeating) "Every month from this pay period" else "Every month on the ${ordinal(date.dayOfMonth)}",
                        selected = repeats,
                    ) { repeats = true }
                    CardDivider()
                    ChoiceRow("Just this pay period", selected = !repeats) { repeats = false }
                }
                val notes = buildList {
                    if (repeats && date.dayOfMonth > 28) add("In shorter months it comes out on the last day.")
                    if (editingRepeating) add("Earlier pay periods keep the old amount and date.")
                    existing?.let {
                        val added = java.time.Instant.ofEpochMilli(it.addedOn).atZone(java.time.ZoneId.systemDefault()).toLocalDate()
                        add("Added on ${added.format(DateTimeFormatter.ofPattern("d MMMM yyyy", Locale.UK))}.")
                    }
                }
                for (note in notes) {
                    Text(note, color = KP.Secondary, fontSize = 13.sp, modifier = Modifier.padding(start = 4.dp, top = 6.dp))
                }
            }

            PrimaryButton(if (existing == null) "Add payment" else "Save changes", enabled = canSave) {
                val value = amount ?: return@PrimaryButton
                if (existing != null) {
                    store.update(
                        existing,
                        existing.copy(
                            name = name.trim(),
                            amount = value,
                            category = category,
                            repeatsMonthly = repeats,
                            dayOfMonth = date.dayOfMonth,
                        ),
                        period,
                    )
                } else {
                    store.add(
                        Payment(
                            name = name.trim(),
                            amount = value,
                            category = category,
                            repeatsMonthly = repeats,
                            start = period.key(),
                            dayOfMonth = date.dayOfMonth,
                        ),
                    )
                }
                onClose()
            }

            if (existing != null) {
                TextButton(onClick = { confirmDelete = true }, modifier = Modifier.fillMaxWidth()) {
                    Text("Delete payment", color = KP.Danger, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }

    if (showDatePicker) {
        val startMillis = start.atStartOfDay().toInstant(ZoneOffset.UTC).toEpochMilli()
        val endMillis = end.atStartOfDay().toInstant(ZoneOffset.UTC).toEpochMilli()
        val state = rememberDatePickerState(
            initialSelectedDateMillis = date.atStartOfDay().toInstant(ZoneOffset.UTC).toEpochMilli(),
            selectableDates = object : SelectableDates {
                override fun isSelectableDate(utcTimeMillis: Long): Boolean = utcTimeMillis in startMillis..endMillis
                override fun isSelectableYear(year: Int): Boolean = year in start.year..end.year
            },
        )
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(onClick = {
                    state.selectedDateMillis?.let {
                        date = java.time.Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate()
                    }
                    showDatePicker = false
                }) { Text("OK", color = KP.Accent) }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) { Text("Cancel", color = KP.Accent) }
            },
        ) {
            DatePicker(state = state)
        }
    }

    if (confirmDelete && existing != null) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            containerColor = KP.Card,
            title = { Text("Delete ${existing.name}?", color = KP.Text) },
            text = {
                Column {
                    if (existing.repeatsMonthly) {
                        DialogChoice("Skip just this pay period") {
                            store.skip(existing, period); confirmDelete = false; onClose()
                        }
                        DialogChoice("Stop from this pay period onwards") {
                            store.stop(existing, period); confirmDelete = false; onClose()
                        }
                        DialogChoice("Delete from every pay period") {
                            store.delete(existing); confirmDelete = false; onClose()
                        }
                    } else {
                        DialogChoice("Delete") {
                            store.delete(existing); confirmDelete = false; onClose()
                        }
                    }
                }
            },
            confirmButton = {},
            dismissButton = {
                TextButton(onClick = { confirmDelete = false }) { Text("Cancel", color = KP.Accent) }
            },
        )
    }
}

@Composable
private fun DialogChoice(text: String, onClick: () -> Unit) {
    TextButton(onClick = onClick, modifier = Modifier.fillMaxWidth()) {
        Text(text, color = KP.Danger, fontSize = 16.sp, modifier = Modifier.fillMaxWidth())
    }
}

// ---------------- Salary & payday ----------------

@Composable
fun SalaryEditor(store: BudgetStore, period: YearMonth, onClose: () -> Unit) {
    val current = store.salary(period)
    var text by remember { mutableStateOf(if (current > 0) editText(current) else "") }
    var everyMonth by remember { mutableStateOf(!store.isOneOffSalary(period)) }
    var payday by remember { mutableIntStateOf(store.payday) }
    val amount = parseAmount(text)
    val out = store.total(period)
    val left = (amount ?: 0.0) - out

    FullScreen("Salary & payday", onClose) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp),
        ) {
            OutlinedTextField(
                value = text,
                onValueChange = { text = it },
                label = { Text("Take-home pay (after tax)") },
                supportingText = { Text("The amount that lands in your bank", color = KP.Secondary) },
                prefix = { Text("£", color = KP.Secondary) },
                singleLine = true,
                textStyle = androidx.compose.ui.text.TextStyle(fontSize = 28.sp, fontWeight = FontWeight.ExtraBold),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                colors = kpFieldColors(),
                modifier = Modifier.fillMaxWidth(),
            )

            Column {
                SectionLabel("Payday")
                KPCard {
                    Row(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(
                                buildAnnotatedString {
                                    append("Paid on the ")
                                    withStyle(SpanStyle(color = KP.Accent, fontWeight = FontWeight.Bold)) { append(ordinal(payday)) }
                                },
                                color = KP.Text,
                                fontSize = 16.sp,
                            )
                            Text(
                                if (payday == 1) "Each period runs 1st to end of month"
                                else "Each period runs ${ordinal(payday)} to ${ordinal(payday - 1)}",
                                color = KP.Secondary,
                                fontSize = 13.sp,
                            )
                        }
                        StepButton("−", "Earlier payday", enabled = payday > 1) { payday -= 1 }
                        Spacer(Modifier.width(8.dp))
                        StepButton("+", "Later payday", enabled = payday < 31) { payday += 1 }
                    }
                }
            }

            Column {
                SectionLabel("Use this amount for")
                KPCard {
                    ChoiceRow("${store.periodTitle(period)} only", selected = !everyMonth) { everyMonth = false }
                    CardDivider()
                    ChoiceRow("Every pay period from now", selected = everyMonth) { everyMonth = true }
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .background(KP.SoftGreen)
                    .padding(16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Text(if (left >= 0) "Left over until payday" else "You'll be over by", color = KP.SoftGreenText, fontSize = 13.sp)
                    Text(money(abs(left)), color = KP.SoftGreenText, fontSize = 24.sp, fontWeight = FontWeight.ExtraBold)
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text("${moneyShort(amount ?: 0.0)} in", color = KP.SoftGreenText, fontSize = 13.sp)
                    Text("${moneyShort(out)} out", color = KP.SoftGreenText, fontSize = 13.sp)
                }
            }

            PrimaryButton("Save", enabled = amount != null || text.isBlank()) {
                if (payday != store.payday) store.changePayday(payday)
                amount?.let { store.setSalary(it, period, everyMonth) }
                onClose()
            }
        }
    }
}

@Composable
private fun StepButton(symbol: String, label: String, enabled: Boolean, onClick: () -> Unit) {
    IconButton(
        onClick = onClick,
        enabled = enabled,
        modifier = Modifier.size(44.dp),
        colors = IconButtonDefaults.iconButtonColors(
            containerColor = KP.Divider,
            contentColor = KP.Text,
            disabledContainerColor = KP.Divider,
            disabledContentColor = KP.Secondary,
        ),
    ) {
        Text(symbol, fontSize = 22.sp, fontWeight = FontWeight.Bold, modifier = Modifier.semantics { contentDescription = label })
    }
}
