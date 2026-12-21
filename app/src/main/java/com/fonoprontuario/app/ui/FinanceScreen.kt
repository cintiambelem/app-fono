package com.fonoprontuario.app.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.fonoprontuario.app.AppContainer
import com.fonoprontuario.app.R
import com.fonoprontuario.app.domain.Balance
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
        LazyColumn(
            Modifier.padding(padding),
            contentPadding = PaddingValues(horizontal = Spacing.screen, vertical = Spacing.small),
            verticalArrangement = Arrangement.spacedBy(Spacing.compact),
        ) {
            item {
                BalanceCard(
                    Balance(
                        dueCents = items.sumOf { it.balance.dueCents },
                        upcomingCents = items.sumOf { it.balance.upcomingCents },
                    ),
                    Modifier.padding(bottom = Spacing.small),
                )
            }
            if (items.isEmpty()) {
                item { EmptyMessage(R.string.finance_empty, R.drawable.ic_check_circle) }
            }
            items(items, key = { it.patient.id }) { item ->
                DebtorCard(item, onClick = { onOpenPatient(item.patient.id) })
            }
        }
    }
}

@Composable
private fun DebtorCard(item: PatientBalance, onClick: () -> Unit) {
    val (patient, balance) = item
    AppCard(onClick = onClick, contentPadding = PaddingValues(Spacing.medium)) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(Spacing.medium),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Avatar(patient.id, patient.fullName)
            Column(Modifier.weight(1f)) {
                Text(patient.fullName, style = MaterialTheme.typography.titleMedium)
                if (balance.upcomingCents > 0) {
                    Text(
                        stringResource(R.string.upcoming_amount, formatCents(balance.upcomingCents)),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            Text(formatCents(balance.totalCents), style = MaterialTheme.typography.titleMedium.tabular())
        }
    }
}
