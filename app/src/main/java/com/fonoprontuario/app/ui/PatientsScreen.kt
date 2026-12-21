package com.fonoprontuario.app.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.fonoprontuario.app.AppContainer
import com.fonoprontuario.app.R
import com.fonoprontuario.app.domain.formatCents

@Composable
fun PatientsScreen(
    container: AppContainer,
    bottomBar: @Composable () -> Unit,
    onOpenPatient: (Long) -> Unit,
    onNewPatient: () -> Unit,
) {
    val patients by remember { container.patientRepository.observeAll() }.collectAsStateWithLifecycle(null)
    var query by rememberSaveable { mutableStateOf("") }
    var showArchived by rememberSaveable { mutableStateOf(false) }
    val visible = patients?.filter { it.archived == showArchived && it.fullName.contains(query.trim(), ignoreCase = true) }

    Scaffold(
        topBar = { FonoTopBar(stringResource(R.string.tab_patients)) },
        bottomBar = bottomBar,
        floatingActionButton = {
            FloatingActionButton(onClick = onNewPatient) {
                Icon(Icons.Filled.Add, stringResource(R.string.new_patient))
            }
        },
    ) { padding ->
        Column(Modifier.padding(padding)) {
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                placeholder = { Text(stringResource(R.string.search_patient)) },
                leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
            )
            FilterChip(
                selected = showArchived,
                onClick = { showArchived = !showArchived },
                label = { Text(stringResource(R.string.show_archived)) },
                modifier = Modifier.padding(horizontal = 16.dp),
            )
            if (visible == null) return@Column
            if (visible.isEmpty()) EmptyMessage(R.string.patients_empty)
            LazyColumn {
                items(visible, key = { it.id }) { patient ->
                    ListItem(
                        headlineContent = { Text(patient.fullName) },
                        supportingContent = {
                            Text(
                                stringResource(
                                    R.string.patient_billing_summary,
                                    formatCents(patient.sessionPriceCents),
                                    stringResource(patient.billingMode.labelRes),
                                ),
                            )
                        },
                        modifier = Modifier.clickable { onOpenPatient(patient.id) },
                    )
                }
            }
        }
    }
}
