package com.fonoprontuario.app.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Card
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.fonoprontuario.app.AppContainer
import com.fonoprontuario.app.R
import com.fonoprontuario.app.domain.PatientBalance
import com.fonoprontuario.app.domain.calculateBalance
import com.fonoprontuario.app.domain.formatCents
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import java.time.LocalDate

/** Archived patients stay in the list while they owe something. */
private fun AppContainer.observeBalances(): Flow<List<PatientBalance>> =
    combine(patientRepository.observeAll(), sessionRepository.observeOpenDebts()) { patients, debts ->
        val today = LocalDate.now()
        val debtsByPatient = debts.groupBy { it.patientId }
        patients
            .map { PatientBalance(it, calculateBalance(debtsByPatient[it.id].orEmpty(), it.billingMode, today)) }
            .filter { it.balance.totalCents > 0 }
            .sortedByDescending { it.balance.totalCents }
    }

@Composable
fun FinanceScreen(container: AppContainer, bottomBar: @Composable () -> Unit, onOpenPatient: (Long) -> Unit) {
    val balances by remember { container.observeBalances() }.collectAsStateWithLifecycle(null)

    Scaffold(
        topBar = { FonoTopBar(stringResource(R.string.tab_finance)) },
        bottomBar = bottomBar,
    ) { padding ->
        val items = balances ?: return@Scaffold
        LazyColumn(Modifier.padding(padding).padding(horizontal = 16.dp)) {
            item {
                Card(Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
                    Column(Modifier.padding(16.dp)) {
                        LabelledValue(R.string.balance_total, formatCents(items.sumOf { it.balance.totalCents }))
                        LabelledValue(R.string.balance_due, formatCents(items.sumOf { it.balance.dueCents }))
                        LabelledValue(R.string.balance_upcoming, formatCents(items.sumOf { it.balance.upcomingCents }))
                    }
                }
            }
            if (items.isEmpty()) item { EmptyMessage(R.string.finance_empty) }
            items(items, key = { it.patient.id }) { (patient, balance) ->
                ListItem(
                    headlineContent = { Text(patient.fullName) },
                    supportingContent = {
                        if (balance.upcomingCents > 0) {
                            Text(stringResource(R.string.upcoming_amount, formatCents(balance.upcomingCents)))
                        }
                    },
                    trailingContent = {
                        Text(formatCents(balance.totalCents), style = MaterialTheme.typography.titleMedium)
                    },
                    modifier = Modifier.clickable { onOpenPatient(patient.id) },
                )
            }
        }
    }
}
