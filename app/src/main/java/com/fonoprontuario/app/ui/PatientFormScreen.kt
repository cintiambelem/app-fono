package com.fonoprontuario.app.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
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
    ) { padding ->
        Column(
            Modifier
                .fillMaxSize()
                .padding(padding)
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            FormField(
                form.fullName,
                { viewModel.form = form.copy(fullName = it) },
                R.string.full_name,
                error = R.string.required_field.takeIf { showErrors && !form.hasName },
            )
            FormField(
                form.birthDate,
                { viewModel.form = form.copy(birthDate = it) },
                R.string.birth_date_input,
                error = R.string.invalid_date.takeIf { showErrors && !form.hasValidBirthDate },
            )
            FormField(form.guardianName, { viewModel.form = form.copy(guardianName = it) }, R.string.guardian_name)
            FormField(
                form.phone,
                { viewModel.form = form.copy(phone = it) },
                R.string.phone,
                keyboardType = KeyboardType.Phone,
            )
            FormField(
                form.cpf,
                { viewModel.form = form.copy(cpf = it) },
                R.string.cpf_optional,
                keyboardType = KeyboardType.Number,
            )
            FormField(
                form.price,
                { viewModel.form = form.copy(price = it) },
                R.string.session_price,
                keyboardType = KeyboardType.Decimal,
                error = R.string.invalid_price.takeIf { showErrors && !form.hasValidPrice },
            )
            SelectField(
                label = R.string.billing_mode,
                selected = stringResource(form.billingMode.labelRes),
                options = BillingMode.entries,
                optionLabel = { stringResource(it.labelRes) },
                onSelect = { viewModel.form = form.copy(billingMode = it) },
            )
            FormField(
                form.clinicalNotes,
                { viewModel.form = form.copy(clinicalNotes = it) },
                R.string.clinical_notes,
                singleLine = false,
            )
            Button(onClick = { viewModel.save(onDone) }, modifier = Modifier.fillMaxWidth()) {
                Text(stringResource(R.string.save))
            }
        }
    }
}
