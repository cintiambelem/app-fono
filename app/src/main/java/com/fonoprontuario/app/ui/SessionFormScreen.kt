package com.fonoprontuario.app.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import com.fonoprontuario.app.AppContainer
import com.fonoprontuario.app.R
import com.fonoprontuario.app.data.PatientRepository
import com.fonoprontuario.app.data.SessionRepository
import com.fonoprontuario.app.domain.Appointment
import com.fonoprontuario.app.domain.Patient
import com.fonoprontuario.app.domain.SessionWithPatient
import com.fonoprontuario.app.domain.centsToInput
import com.fonoprontuario.app.domain.formatted
import com.fonoprontuario.app.domain.formattedDateTime
import com.fonoprontuario.app.domain.formattedTime
import com.fonoprontuario.app.domain.parseCents
import com.fonoprontuario.app.domain.repeatedWeekly
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.LocalTime

private const val DEFAULT_DURATION_MINUTES = 45

/** Above this system font scale, a date no longer fits in half of the screen. */
private const val STACKED_FONT_SCALE = 1.3f
private val DURATION_RANGE = 5..480
private val WEEKS_RANGE = 1..52

data class SessionForm(
    val patient: Patient? = null,
    val date: LocalDate = LocalDate.now(),
    val time: LocalTime = LocalTime.now().plusHours(1).withMinute(0).withSecond(0).withNano(0),
    val duration: String = DEFAULT_DURATION_MINUTES.toString(),
    val price: String = "",
    val weeks: String = "1",
    val priceLocked: Boolean = false,
) {
    val durationMinutes: Int? get() = duration.toIntOrNull()?.takeIf { it in DURATION_RANGE }
    val weekCount: Int? get() = weeks.toIntOrNull()?.takeIf { it in WEEKS_RANGE }
    val hasValidPrice: Boolean get() = parseCents(price) != null

    fun isValid(isEditing: Boolean): Boolean =
        patient != null && durationMinutes != null && hasValidPrice && (isEditing || weekCount != null)
}

class SessionFormViewModel(
    private val patientRepository: PatientRepository,
    private val sessionRepository: SessionRepository,
    patientId: Long,
    private val sessionId: Long,
) : ViewModel() {
    val isEditing = sessionId != 0L
    var form by mutableStateOf(SessionForm())
    var patients by mutableStateOf<List<Patient>>(emptyList())
        private set
    var conflicts by mutableStateOf<List<SessionWithPatient>>(emptyList())
        private set
    var showErrors by mutableStateOf(false)
        private set
    private var loaded = false
    private var saving = false

    init {
        viewModelScope.launch {
            val session = if (isEditing) sessionRepository.find(sessionId) else null
            val everyone = patientRepository.observeAll().first()
            patients = everyone.filterNot(Patient::archived)
            val patient = everyone.find { it.id == (session?.patientId ?: patientId) }
            form = when {
                session != null -> SessionForm(
                    patient = patient,
                    date = session.startsAt.toLocalDate(),
                    time = session.startsAt.toLocalTime(),
                    duration = session.durationMinutes.toString(),
                    price = centsToInput(session.priceCents),
                    priceLocked = session.isPaid,
                )
                patient != null -> form.withPatient(patient)
                else -> form
            }
            loaded = true
        }
    }

    fun selectPatient(patient: Patient) {
        form = form.withPatient(patient)
    }

    fun dismissConflicts() {
        conflicts = emptyList()
    }

    fun save(ignoreConflicts: Boolean, onSaved: () -> Unit) {
        showErrors = true
        val patient = form.patient ?: return
        val priceCents = parseCents(form.price) ?: return
        val duration = form.durationMinutes ?: return
        val weeks = if (isEditing) 1 else form.weekCount ?: return
        if (!loaded || saving) return
        saving = true
        conflicts = emptyList()
        val appointments = Appointment(form.date.atTime(form.time), duration, priceCents).repeatedWeekly(weeks)
        viewModelScope.launch {
            try {
                if (!ignoreConflicts) {
                    conflicts = sessionRepository.findConflicts(appointments, sessionId.takeIf { isEditing })
                    if (conflicts.isNotEmpty()) return@launch
                }
                if (isEditing) {
                    sessionRepository.updateAppointment(sessionId, appointments.single())
                } else {
                    sessionRepository.schedule(patient.id, appointments)
                }
                onSaved()
            } finally {
                saving = false
            }
        }
    }

    private fun SessionForm.withPatient(patient: Patient) =
        copy(patient = patient, price = centsToInput(patient.sessionPriceCents))
}

@Composable
fun SessionFormScreen(container: AppContainer, patientId: Long, sessionId: Long, onDone: () -> Unit) {
    val viewModel = viewModel {
        SessionFormViewModel(container.patientRepository, container.sessionRepository, patientId, sessionId)
    }
    val form = viewModel.form
    val showErrors = viewModel.showErrors
    var pickingDate by remember { mutableStateOf(false) }
    var pickingTime by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            FonoTopBar(
                stringResource(if (viewModel.isEditing) R.string.reschedule_or_edit else R.string.new_session),
                onBack = onDone,
            )
        },
        bottomBar = {
            SaveBar(
                showInvalidNotice = showErrors && !form.isValid(viewModel.isEditing),
                onSave = { viewModel.save(false, onDone) },
            )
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
            SectionCard(R.string.patient, R.drawable.ic_patient) {
                val patient = form.patient
                if (!viewModel.isEditing) {
                    SelectField(
                        label = R.string.patient,
                        selected = patient?.fullName.orEmpty(),
                        options = viewModel.patients,
                        optionLabel = { it.fullName },
                        onSelect = viewModel::selectPatient,
                        error = R.string.required_field.takeIf { showErrors && patient == null },
                    )
                } else if (patient != null) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(Spacing.medium),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Avatar(patient.id, patient.fullName)
                        Text(patient.fullName, Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
                    }
                }
            }

            SectionCard(R.string.section_schedule, R.drawable.ic_calendar) {
                ScheduleFields(form, onPickDate = { pickingDate = true }, onPickTime = { pickingTime = true })
                FormField(
                    form.duration,
                    { viewModel.form = form.copy(duration = it) },
                    R.string.duration_minutes,
                    keyboardType = KeyboardType.Number,
                    error = R.string.invalid_duration.takeIf { showErrors && form.durationMinutes == null },
                )
                if (!viewModel.isEditing) {
                    FormField(
                        form.weeks,
                        { viewModel.form = form.copy(weeks = it) },
                        R.string.repeat_weeks,
                        keyboardType = KeyboardType.Number,
                        error = R.string.invalid_weeks.takeIf { showErrors && form.weekCount == null },
                    )
                }
            }

            SectionCard(R.string.section_billing, R.drawable.ic_finance) {
                FormField(
                    form.price,
                    { viewModel.form = form.copy(price = it) },
                    R.string.session_price,
                    keyboardType = KeyboardType.Decimal,
                    error = R.string.invalid_price.takeIf { showErrors && !form.hasValidPrice },
                    hint = R.string.price_locked.takeIf { form.priceLocked },
                    enabled = !form.priceLocked,
                )
            }
        }
    }

    if (pickingDate) {
        DateDialog(
            initial = form.date,
            onSelect = {
                viewModel.form = form.copy(date = it)
                pickingDate = false
            },
            onDismiss = { pickingDate = false },
        )
    }
    if (pickingTime) {
        TimeDialog(
            initial = form.time,
            onSelect = {
                viewModel.form = form.copy(time = it)
                pickingTime = false
            },
            onDismiss = { pickingTime = false },
        )
    }
    if (viewModel.conflicts.isNotEmpty()) {
        ConfirmDialog(
            title = stringResource(R.string.conflict_title),
            text = viewModel.conflicts.joinToString("\n") {
                "${it.session.startsAt.formattedDateTime()} · ${it.patientName}"
            },
            confirmLabel = R.string.schedule_anyway,
            onConfirm = { viewModel.save(true, onDone) },
            onDismiss = viewModel::dismissConflicts,
        )
    }
}

@Composable
private fun ScheduleFields(form: SessionForm, onPickDate: () -> Unit, onPickTime: () -> Unit) {
    val date: @Composable (Modifier) -> Unit = {
        PickerField(R.string.date, form.date.formatted(), R.drawable.ic_calendar, onPickDate, it)
    }
    val time: @Composable (Modifier) -> Unit = {
        PickerField(R.string.time, form.date.atTime(form.time).formattedTime(), R.drawable.ic_clock, onPickTime, it)
    }
    if (LocalDensity.current.fontScale > STACKED_FONT_SCALE) {
        date(Modifier.fillMaxWidth())
        time(Modifier.fillMaxWidth())
    } else {
        Row(horizontalArrangement = Arrangement.spacedBy(Spacing.small)) {
            date(Modifier.weight(1.4f))
            time(Modifier.weight(1f))
        }
    }
}
