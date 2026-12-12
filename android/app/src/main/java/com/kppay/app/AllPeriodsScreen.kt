package com.kppay.app

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.time.YearMonth

@Composable
fun AllPeriodsScreen(store: BudgetStore, onPick: (YearMonth) -> Unit, onOpenSettings: () -> Unit) {
    val current = store.currentPeriod()
    var year by remember { mutableIntStateOf(current.year) }

    val periods = (12 downTo 1)
        .map { YearMonth.of(year, it) }
        .filter { it <= current || store.hasData(it) }
    val past = periods.filter { it <= current && store.hasData(it) }
    val lefts = past.map { store.leftOver(it) }
    val total = lefts.sum()
    val average = if (lefts.isEmpty()) 0.0 else total / lefts.size

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp)
            .padding(top = 12.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("All pay periods", color = KP.Text, fontSize = 30.sp, fontWeight = FontWeight.ExtraBold, modifier = Modifier.weight(1f))
            IconButton(
                onClick = onOpenSettings,
                modifier = Modifier.size(44.dp),
                colors = IconButtonDefaults.iconButtonColors(containerColor = KP.Card, contentColor = KP.Text),
            ) {
                Icon(Icons.Filled.Settings, contentDescription = "Settings")
            }
        }

        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = { year -= 1 }) {
                Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = "Previous year", tint = KP.Accent)
            }
            Text(year.toString(), color = KP.Text, fontSize = 20.sp, fontWeight = FontWeight.Bold)
            IconButton(onClick = { year += 1 }) {
                Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = "Next year", tint = KP.Accent)
            }
        }

        KPCard(radius = 20) {
            Row(Modifier.padding(16.dp)) {
                Column(Modifier.weight(1f)) {
                    Text("Left over in $year", color = KP.Secondary, fontSize = 13.sp, fontWeight = FontWeight.Medium)
                    Text(moneyShort(total), color = if (total >= 0) KP.Accent else KP.Danger, fontSize = 24.sp, fontWeight = FontWeight.ExtraBold)
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text("Average a period", color = KP.Secondary, fontSize = 13.sp, fontWeight = FontWeight.Medium)
                    Text(moneyShort(average), color = KP.Text, fontSize = 24.sp, fontWeight = FontWeight.ExtraBold)
                }
            }
        }

        if (periods.isEmpty()) {
            KPCard {
                Text("No pay periods to show for $year.", color = KP.Secondary, modifier = Modifier.padding(16.dp))
            }
        } else {
            KPCard(radius = 20) {
                periods.forEachIndexed { index, period ->
                    PeriodRow(store, period, onPick)
                    if (index < periods.size - 1) CardDivider()
                }
            }
        }
    }
}

@Composable
private fun PeriodRow(store: BudgetStore, period: YearMonth, onPick: (YearMonth) -> Unit) {
    val salary = store.salary(period)
    val out = store.total(period)
    val left = salary - out
    val progress = if (salary > 0) (left / salary).toFloat() else 0f
    val hasData = store.hasData(period)

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onPick(period) }
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row {
                Text(store.periodTitle(period), color = KP.Text, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                if (hasData) {
                    Text(moneyShort(left), color = if (left >= 0) KP.Accent else KP.Danger, fontSize = 16.sp, fontWeight = FontWeight.ExtraBold)
                }
            }
            if (hasData) {
                ProgressBar(progress, track = Color(0xFF1F3A2F), fill = KP.Accent, height = 6)
                Text("${moneyShort(salary)} in · ${moneyShort(out)} out", color = KP.Secondary, fontSize = 12.sp)
            } else {
                Text("Nothing added yet", color = KP.Secondary, fontSize = 12.sp)
            }
        }
        Spacer(Modifier.width(8.dp))
        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = KP.Secondary)
    }
}
