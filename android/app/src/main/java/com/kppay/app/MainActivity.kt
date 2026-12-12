package com.kppay.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import java.time.YearMonth

class MainActivity : ComponentActivity() {
    private lateinit var store: BudgetStore

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        store = BudgetStore(applicationContext)
        Reminders.ensureChannel(applicationContext)
        setContent {
            KPTheme {
                KPPayApp(store)
            }
        }
    }

    override fun onResume() {
        super.onResume()
        store.appOpened()
    }
}

/** What's open on top of the main screens. */
sealed class Editing {
    data object NewPayment : Editing()
    data class EditPayment(val payment: Payment) : Editing()
    data object Salary : Editing()
}

@Composable
fun KPPayApp(store: BudgetStore) {
    var tab by remember { mutableIntStateOf(0) }
    var period by remember { mutableStateOf(store.currentPeriod()) }
    var showSettings by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf<Editing?>(null) }

    // When the payday changes, jump to the pay period we're in now.
    LaunchedEffect(store.payday) { period = store.currentPeriod() }

    if (showSettings) {
        BackHandler { showSettings = false }
        SettingsScreen(store, onBack = { showSettings = false })
        return
    }

    Scaffold(
        containerColor = KP.Background,
        bottomBar = {
            NavigationBar(containerColor = KP.Card) {
                val colors = NavigationBarItemDefaults.colors(
                    selectedIconColor = KP.Accent,
                    selectedTextColor = KP.Accent,
                    indicatorColor = KP.SoftGreen,
                    unselectedIconColor = KP.Secondary,
                    unselectedTextColor = KP.Secondary,
                )
                NavigationBarItem(
                    selected = tab == 0,
                    onClick = { tab = 0 },
                    icon = { Icon(Icons.Filled.DateRange, contentDescription = null) },
                    label = { Text("Pay period") },
                    colors = colors,
                )
                NavigationBarItem(
                    selected = tab == 1,
                    onClick = { tab = 1 },
                    icon = { Icon(Icons.AutoMirrored.Filled.List, contentDescription = null) },
                    label = { Text("All periods") },
                    colors = colors,
                )
            }
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = { editing = Editing.NewPayment },
                containerColor = KP.Accent,
                contentColor = KP.OnAccent,
            ) {
                Icon(Icons.Filled.Add, contentDescription = "Add a payment")
            }
        },
    ) { padding ->
        Box(Modifier.fillMaxSize().padding(padding)) {
            when (tab) {
                0 -> PeriodScreen(
                    store = store,
                    period = period,
                    onChangePeriod = { period = it },
                    onEditSalary = { editing = Editing.Salary },
                    onEditPayment = { editing = Editing.EditPayment(it) },
                )
                else -> AllPeriodsScreen(
                    store = store,
                    onPick = { picked: YearMonth ->
                        period = picked
                        tab = 0
                    },
                    onOpenSettings = { showSettings = true },
                )
            }
        }
    }

    when (val current = editing) {
        null -> {}
        Editing.NewPayment -> PaymentEditor(store, period, existing = null, onClose = { editing = null })
        is Editing.EditPayment -> PaymentEditor(store, period, existing = current.payment, onClose = { editing = null })
        Editing.Salary -> SalaryEditor(store, period, onClose = { editing = null })
    }
}
