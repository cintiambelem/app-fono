package com.fonoprontuario.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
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
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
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
                icon = { Icon(Icons.Filled.Add, contentDescription = null) },
                text = { Text(stringResource(R.string.new_patient)) },
            )
        },
    ) { padding ->
        Column(Modifier.padding(padding)) {
            SearchField(query, onQueryChange = { query = it })
            FilterChip(
                selected = showArchived,
                onClick = { showArchived = !showArchived },
                label = { Text(stringResource(R.string.show_archived)) },
                leadingIcon = if (showArchived) {
                    { Icon(Icons.Filled.Check, contentDescription = null, Modifier.size(FilterChipDefaults.IconSize)) }
                } else {
                    null
                },
                modifier = Modifier.padding(horizontal = Spacing.medium),
            )
            if (visible == null) return@Column
            if (visible.isEmpty()) {
                val message = when {
                    query.isNotBlank() -> R.string.patients_empty
                    showArchived -> R.string.archived_none
                    else -> R.string.patients_none
                }
                EmptyMessage(message, rememberVectorPainter(Icons.Outlined.Person))
            }
            LazyColumn(contentPadding = PaddingValues(bottom = Spacing.belowList)) {
                items(visible, key = { it.id }) { patient -> PatientRow(patient, onClick = { onOpenPatient(patient.id) }) }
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
        leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
        trailingIcon = if (query.isNotEmpty()) {
            {
                IconButton(onClick = { onQueryChange("") }) {
                    Icon(Icons.Filled.Close, stringResource(R.string.clear_search))
                }
            }
        } else {
            null
        },
        singleLine = true,
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
        shape = CircleShape,
        colors = TextFieldDefaults.colors(
            focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            focusedIndicatorColor = Color.Transparent,
            unfocusedIndicatorColor = Color.Transparent,
        ),
        modifier = Modifier.fillMaxWidth().padding(horizontal = Spacing.medium, vertical = Spacing.small),
    )
}

@Composable
private fun PatientRow(patient: Patient, onClick: () -> Unit) {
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
        leadingContent = { Initial(patient.fullName) },
        modifier = Modifier.clickable(onClick = onClick),
    )
}

/** Decorative, so screen readers skip it and read only the full name. */
@Composable
private fun Initial(name: String) {
    Box(
        Modifier
            .size(40.dp)
            .background(MaterialTheme.colorScheme.secondaryContainer, CircleShape)
            .clearAndSetSemantics {},
        contentAlignment = Alignment.Center,
    ) {
        Text(
            name.take(1).uppercase(),
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSecondaryContainer,
        )
    }
}
