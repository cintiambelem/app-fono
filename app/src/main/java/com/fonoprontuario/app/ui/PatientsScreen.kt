package com.fonoprontuario.app.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.fonoprontuario.app.AppContainer
import com.fonoprontuario.app.R
import com.fonoprontuario.app.domain.Patient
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
            ExtendedFloatingActionButton(
                onClick = onNewPatient,
                icon = { Icon(painterResource(R.drawable.ic_add), contentDescription = null) },
                text = { Text(stringResource(R.string.new_patient)) },
            )
        },
    ) { padding ->
        Column(Modifier.padding(padding)) {
            SearchField(query, onQueryChange = { query = it })
            ChoiceChip(
                R.string.show_archived,
                selected = showArchived,
                onClick = { showArchived = !showArchived },
                modifier = Modifier.padding(horizontal = Spacing.screen),
            )
            if (visible == null) return@Column
            if (visible.isEmpty()) {
                val message = when {
                    query.isNotBlank() -> R.string.patients_empty
                    showArchived -> R.string.archived_none
                    else -> R.string.patients_none
                }
                EmptyMessage(message, R.drawable.ic_patient)
            }
            LazyColumn(
                contentPadding = PaddingValues(
                    start = Spacing.screen,
                    end = Spacing.screen,
                    top = Spacing.small,
                    bottom = Spacing.belowList,
                ),
                verticalArrangement = Arrangement.spacedBy(Spacing.compact),
            ) {
                items(visible, key = { it.id }) { patient -> PatientCard(patient, onClick = { onOpenPatient(patient.id) }) }
            }
        }
    }
}

@Composable
private fun SearchField(query: String, onQueryChange: (String) -> Unit) {
    TextField(
        value = query,
        onValueChange = onQueryChange,
        placeholder = { Text(stringResource(R.string.search_patient)) },
        leadingIcon = { Icon(painterResource(R.drawable.ic_search), contentDescription = null) },
        trailingIcon = if (query.isNotEmpty()) {
            {
                IconButton(onClick = { onQueryChange("") }) {
                    Icon(painterResource(R.drawable.ic_close), stringResource(R.string.clear_search))
                }
            }
        } else {
            null
        },
        singleLine = true,
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
        shape = MaterialTheme.shapes.small,
        colors = TextFieldDefaults.colors(
            focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLow,
            unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLow,
            focusedIndicatorColor = Color.Transparent,
            unfocusedIndicatorColor = Color.Transparent,
        ),
        modifier = Modifier.fillMaxWidth().padding(horizontal = Spacing.screen, vertical = Spacing.small),
    )
}

@Composable
private fun PatientCard(patient: Patient, onClick: () -> Unit) {
    AppCard(onClick = onClick, contentPadding = PaddingValues(Spacing.medium)) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(Spacing.medium),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Avatar(patient.id, patient.fullName)
            Column(Modifier.weight(1f)) {
                Text(patient.fullName, style = MaterialTheme.typography.titleMedium)
                Text(
                    stringResource(
                        R.string.patient_billing_summary,
                        formatCents(patient.sessionPriceCents),
                        stringResource(patient.billingMode.labelRes),
                    ),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}
