package com.fonoprontuario.app.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import com.fonoprontuario.app.AppContainer
import com.fonoprontuario.app.R
import com.fonoprontuario.app.data.PatientRepository
import com.fonoprontuario.app.domain.BillingMode
import com.fonoprontuario.app.domain.Patient
import com.fonoprontuario.app.domain.centsToInput
import com.fonoprontuario.app.domain.formatted
import com.fonoprontuario.app.domain.parseCents
import com.fonoprontuario.app.domain.parseDate
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

data class PatientForm(
    val fullName: String = "",
    val birthDate: String = "",
    val guardianName: String = "",
    val phone: String = "",
    val cpf: String = "",
    val price: String = "",
    val billingMode: BillingMode = BillingMode.PER_SESSION,
    val clinicalNotes: String = "",
) {
    val hasName: Boolean get() = fullName.isNotBlank()
    val hasValidBirthDate: Boolean get() = birthDate.isBlank() || parseDate(birthDate) != null
    val hasValidPrice: Boolean get() = parseCents(price) != null
    val isValid: Boolean get() = hasName && hasValidBirthDate && hasValidPrice
}

class PatientFormViewModel(
    private val patientRepository: PatientRepository,
    private val patientId: Long,
) : ViewModel() {
    var form by mutableStateOf(PatientForm())
    var showErrors by mutableStateOf(false)
        private set
    private var original: Patient? = null
    private var saving = false

    init {
        if (patientId != 0L) {
            viewModelScope.launch {
                original = patientRepository.observe(patientId).first()?.also { form = it.toForm() }
            }
        }
    }

    fun save(onSaved: () -> Unit) {
        showErrors = true
        val priceCents = parseCents(form.price)
        val stillLoading = patientId != 0L && original == null
        if (!form.isValid || priceCents == null || saving || stillLoading) return
        saving = true
        viewModelScope.launch {
            patientRepository.save(
                Patient(
                    id = patientId,
                    fullName = form.fullName.trim(),
                    birthDate = parseDate(form.birthDate),
                    guardianName = form.guardianName.trim(),
                    phone = form.phone.trim(),
                    cpf = form.cpf.trim(),
                    sessionPriceCents = priceCents,
                    billingMode = form.billingMode,
                    clinicalNotes = form.clinicalNotes.trim(),
                    archived = original?.archived ?: false,
                ),
            )
            onSaved()
        }
    }

    private fun Patient.toForm() = PatientForm(
        fullName = fullName,
        birthDate = birthDate?.formatted().orEmpty(),
        guardianName = guardianName,
        phone = phone,
        cpf = cpf,
        price = centsToInput(sessionPriceCents),
        billingMode = billingMode,
        clinicalNotes = clinicalNotes,
    )
}

@Composable
fun PatientFormScreen(container: AppContainer, patientId: Long, onDone: () -> Unit) {
    val viewModel = viewModel { PatientFormViewModel(container.patientRepository, patientId) }
    val form = viewModel.form
    val showErrors = viewModel.showErrors

    Scaffold(
        topBar = {
            FonoTopBar(
                stringResource(if (patientId == 0L) R.string.new_patient else R.string.edit_patient),
                onBack = onDone,
            )
        },
        bottomBar = {
            SaveBar(showInvalidNotice = showErrors && !form.isValid, onSave = { viewModel.save(onDone) })
        },
    ) { padding ->
        Column(
            Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = Spacing.screen, vertical = Spacing.small),
            verticalArrangement = Arrangement.spacedBy(Spacing.screen),
        ) {
            SectionCard(R.string.section_identification, R.drawable.ic_identification) {
                FormField(
                    form.fullName,
                    { viewModel.form = form.copy(fullName = it) },
                    R.string.full_name,
                    capitalization = KeyboardCapitalization.Words,
                    error = R.string.required_field.takeIf { showErrors && !form.hasName },
                )
                FormField(
                    form.birthDate,
                    { viewModel.form = form.copy(birthDate = it) },
                    R.string.birth_date_input,
                    error = R.string.invalid_date.takeIf { showErrors && !form.hasValidBirthDate },
                )
                FormField(
                    form.cpf,
                    { viewModel.form = form.copy(cpf = it) },
                    R.string.cpf_optional,
                    keyboardType = KeyboardType.Number,
                )
            }
            SectionCard(R.string.section_contact, R.drawable.ic_phone) {
                FormField(
                    form.guardianName,
                    { viewModel.form = form.copy(guardianName = it) },
                    R.string.guardian_name,
                    capitalization = KeyboardCapitalization.Words,
                )
                FormField(
                    form.phone,
                    { viewModel.form = form.copy(phone = it) },
                    R.string.phone,
                    keyboardType = KeyboardType.Phone,
                )
            }
            SectionCard(R.string.section_billing, R.drawable.ic_finance) {
                FormField(
                    form.price,
                    { viewModel.form = form.copy(price = it) },
                    R.string.session_price,
                    keyboardType = KeyboardType.Decimal,
                    error = R.string.invalid_price.takeIf { showErrors && !form.hasValidPrice },
                )
                BillingModeOptions(form.billingMode, onSelect = { viewModel.form = form.copy(billingMode = it) })
            }
            SectionCard(R.string.clinical_notes, R.drawable.ic_notes) {
                FormField(
                    form.clinicalNotes,
                    { viewModel.form = form.copy(clinicalNotes = it) },
                    R.string.notes,
                    capitalization = KeyboardCapitalization.Sentences,
                    singleLine = false,
                )
            }
        }
    }
}

/** With only two options, showing both takes one tap less than a menu. */
@Composable
private fun BillingModeOptions(selected: BillingMode, onSelect: (BillingMode) -> Unit) {
    Column(Modifier.selectableGroup()) {
        Text(
            stringResource(R.string.billing_mode),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        BillingMode.entries.forEach { mode ->
            Row(
                Modifier
                    .fillMaxWidth()
                    .heightIn(min = MinTouchTarget)
                    .selectable(selected = mode == selected, role = Role.RadioButton, onClick = { onSelect(mode) }),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                RadioButton(selected = mode == selected, onClick = null)
                Text(stringResource(mode.labelRes), style = MaterialTheme.typography.bodyLarge)
            }
        }
    }
}
