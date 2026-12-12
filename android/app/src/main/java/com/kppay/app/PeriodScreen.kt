package com.kppay.app

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.abs

private val shortDate = DateTimeFormatter.ofPattern("d MMM", Locale.UK)
private val dayDate = DateTimeFormatter.ofPattern("EEE d MMM", Locale.UK)

@Composable
fun PeriodScreen(
    store: BudgetStore,
    period: YearMonth,
    onChangePeriod: (YearMonth) -> Unit,
    onEditSalary: () -> Unit,
    onEditPayment: (Payment) -> Unit,
) {
    val salary = store.salary(period)
    val out = store.total(period)
    val left = salary - out
    val isCurrent = period == store.currentPeriod()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp)
            .padding(top = 12.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        // Header
        Row(verticalAlignment = Alignment.CenterVertically) {
            RoundIcon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, "Previous pay period") { onChangePeriod(period.minusMonths(1)) }
            Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                Text("PAY PERIOD", color = KP.Secondary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                Text(store.periodTitle(period), color = KP.Text, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                if (isCurrent) {
                    val days = store.daysUntilPayday(period)
                    val next = store.periodStart(period.plusMonths(1)).format(dayDate)
                    Text(
                        "Next payday $next · ${if (days == 1L) "1 day" else "$days days"}",
                        color = KP.Accent,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        textAlign = TextAlign.Center,
                    )
                } else {
                    TextButton(onClick = { onChangePeriod(store.currentPeriod()) }) {
                        Text("Back to this pay period", color = KP.Accent, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
            RoundIcon(Icons.AutoMirrored.Filled.KeyboardArrowRight, "Next pay period") { onChangePeriod(period.plusMonths(1)) }
        }

        HeroCard(store, period, salary, out, left, isCurrent, onEditSalary)

        if (store.payments(period).isEmpty()) {
            KPCard {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Nothing added for this pay period yet", color = KP.Text, fontWeight = FontWeight.SemiBold, fontSize = 17.sp)
                    Text(
                        "Tap + to add your rent, bills, food and personal spending. Payments set to repeat show up in every pay period after.",
                        color = KP.Secondary,
                        fontSize = 15.sp,
                    )
                }
            }
        }

        for (category in PayCategory.entries) {
            val items = store.payments(period, category)
            if (items.isNotEmpty()) {
                CategorySection(store, period, category, items, onEditPayment)
            }
        }
    }
}

@Composable
private fun RoundIcon(icon: androidx.compose.ui.graphics.vector.ImageVector, label: String, onClick: () -> Unit) {
    IconButton(
        onClick = onClick,
        modifier = Modifier.size(44.dp),
        colors = IconButtonDefaults.iconButtonColors(containerColor = KP.Card, contentColor = KP.Text),
    ) {
        Icon(icon, contentDescription = label)
    }
}

@Composable
private fun HeroCard(
    store: BudgetStore,
    period: YearMonth,
    salary: Double,
    out: Double,
    left: Double,
    isCurrent: Boolean,
    onEditSalary: () -> Unit,
) {
    val progress = if (salary > 0) (left / salary).toFloat() else 0f
    val toCome = store.stillToCome(period)
    val white = Color.White

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(24.dp))
            .background(if (left >= 0) KP.Hero else KP.HeroOver)
            .padding(horizontal = 20.dp, vertical = 18.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Column {
            Text(
                when {
                    left < 0 -> "Over budget by"
                    isCurrent -> "Left over until payday"
                    else -> "Left over this pay period"
                },
                color = white.copy(alpha = 0.9f),
                fontSize = 14.sp,
                fontWeight = FontWeight.Medium,
            )
            Text(money(abs(left)), color = white, fontSize = 40.sp, fontWeight = FontWeight.ExtraBold, maxLines = 1)
        }
        ProgressBar(progress, track = white.copy(alpha = 0.25f), fill = KP.Text)
        if (toCome > 0) {
            Text("${moneyShort(toCome)} still to come out before payday", color = white.copy(alpha = 0.9f), fontSize = 13.sp)
        }
        Row(
            modifier = Modifier.height(IntrinsicSize.Min),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(14.dp))
                    .background(white.copy(alpha = 0.14f))
                    .clickable(onClickLabel = "Edit salary and payday", onClick = onEditSalary)
                    .padding(horizontal = 12.dp, vertical = 9.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Text("Paid ${store.periodStart(period).format(dayDate)}", color = white.copy(alpha = 0.9f), fontSize = 12.sp)
                    Text(if (salary > 0) moneyShort(salary) else "Add salary", color = white, fontSize = 17.sp, fontWeight = FontWeight.Bold)
                }
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(KP.Card),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(Icons.Filled.Edit, contentDescription = null, tint = KP.Accent, modifier = Modifier.size(18.dp))
                }
            }
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(14.dp))
                    .background(white.copy(alpha = 0.14f))
                    .padding(horizontal = 12.dp, vertical = 9.dp),
            ) {
                Text("Going out", color = white.copy(alpha = 0.9f), fontSize = 12.sp)
                Text(moneyShort(out), color = white, fontSize = 17.sp, fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
private fun CategorySection(
    store: BudgetStore,
    period: YearMonth,
    category: PayCategory,
    items: List<Payment>,
    onEditPayment: (Payment) -> Unit,
) {
    val today = LocalDate.now()
    KPCard {
        Column(Modifier.padding(horizontal = 16.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(category.icon, contentDescription = null, tint = category.color, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text(category.label.uppercase(), color = category.color, fontSize = 13.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                Text(moneyShort(store.total(period, category)), color = category.color, fontSize = 13.sp, fontWeight = FontWeight.Bold)
            }
            for (payment in items) {
                val date = store.dateOf(payment, period)
                val gone = !date.isAfter(today)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 40.dp)
                        .clickable { onEditPayment(payment) },
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(Modifier.width(64.dp)) {
                        if (gone) {
                            Text(date.format(shortDate), color = KP.Secondary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                        } else {
                            Text(
                                date.format(shortDate),
                                color = if (category == PayCategory.BILLS) KP.Text else category.color,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(category.selectedBackground)
                                    .padding(horizontal = 6.dp, vertical = 2.dp),
                            )
                        }
                    }
                    Text(
                        payment.name,
                        color = KP.Text,
                        fontSize = 16.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    if (payment.repeatsMonthly) {
                        Spacer(Modifier.width(6.dp))
                        Icon(Icons.Filled.Refresh, contentDescription = "Repeats monthly", tint = KP.Secondary, modifier = Modifier.size(13.dp))
                    }
                    Spacer(Modifier.weight(1f))
                    Text(
                        moneyShort(payment.amount),
                        color = if (gone) KP.Secondary else KP.Text,
                        fontSize = 16.sp,
                        fontWeight = if (gone) FontWeight.SemiBold else FontWeight.Bold,
                    )
                }
            }
        }
    }
}
