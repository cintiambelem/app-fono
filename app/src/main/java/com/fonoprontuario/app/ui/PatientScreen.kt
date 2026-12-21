package com.fonoprontuario.app.ui

import android.content.ClipData
import android.content.Context
import android.content.Intent
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.fonoprontuario.app.AppContainer
import com.fonoprontuario.app.R
import com.fonoprontuario.app.domain.OpenMonth
import com.fonoprontuario.app.domain.Patient
import com.fonoprontuario.app.domain.Session
import com.fonoprontuario.app.domain.buildSessionReport
import com.fonoprontuario.app.domain.calculateBalance
import com.fonoprontuario.app.domain.formatCents
import com.fonoprontuario.app.domain.formatted
import com.fonoprontuario.app.domain.formattedDateTime
import com.fonoprontuario.app.domain.isDue
import com.fonoprontuario.app.domain.openMonths
import com.fonoprontuario.app.domain.sessionsToSettle
import kotlinx.coroutines.launch
import java.io.File
import java.time.LocalDate
import java.time.Period
import java.time.YearMonth

@Composable
fun PatientScreen(
    container: AppContainer,
    patientId: Long,
    onBack: () -> Unit,
    onEdit: () -> Unit,
    onNewSession: () -> Unit,
    onOpenSession: (Long) -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val patient by remember { container.patientRepository.observe(patientId) }.collectAsStateWithLifecycle(null)
    val sessions by remember { container.sessionRepository.observeByPatient(patientId) }
        .collectAsStateWithLifecycle(emptyList())
    var choosingPeriod by remember { mutableStateOf(false) }
    var settlingIds by remember { mutableStateOf<List<Long>>(emptyList()) }

    val current = patient
    Scaffold(
        topBar = {
            FonoTopBar(stringResource(R.string.patient), onBack) {
                IconButton(onClick = onEdit) { Icon(painterResource(R.drawable.ic_edit), stringResource(R.string.edit_patient)) }
            }
        },
    ) { padding ->
        if (current == null) return@Scaffold
        val today = LocalDate.now()
        LazyColumn(
            Modifier.padding(padding),
            contentPadding = PaddingValues(horizontal = Spacing.screen, vertical = Spacing.small),
            verticalArrangement = Arrangement.spacedBy(Spacing.compact),
        ) {
            item { PatientHeader(current, today) }
            item {
                val toSettle = sessionsToSettle(sessions, current.billingMode, today)
                BalanceCard(
                    calculateBalance(sessions, current.billingMode, today),
                    Modifier.padding(top = Spacing.small),
                    action = {
                        ActionButton(
                            stringResource(R.string.settle_amount, formatCents(toSettle.sumOf(Session::priceCents))),
                            R.drawable.ic_check,
                            onClick = { settlingIds = toSettle.map(Session::id) },
                            modifier = Modifier.fillMaxWidth(),
                            emphasis = ButtonEmphasis.TONAL,
                        )
                    },
                )
            }
            item {
                Row(
                    Modifier.padding(top = Spacing.extraSmall),
                    horizontalArrangement = Arrangement.spacedBy(Spacing.compact),
                ) {
                    ActionButton(
                        stringResource(R.string.schedule),
                        R.drawable.ic_calendar,
                        onNewSession,
                        Modifier.weight(1f),
                    )
                    ActionButton(
                        stringResource(R.string.generate_pdf),
                        R.drawable.ic_pdf,
                        onClick = { choosingPeriod = true },
                        modifier = Modifier.weight(1f),
                        emphasis = ButtonEmphasis.TONAL,
                    )
                }
            }
            val months = openMonths(sessions)
            if (months.isNotEmpty()) {
                item { SectionTitle(R.string.open_months, R.drawable.ic_finance, Modifier.padding(top = Spacing.compact)) }
                items(months, key = { "month-${it.month}" }) { month ->
                    OpenMonthCard(
                        month,
                        isDue = month.isDue(current.billingMode, today),
                        onSettle = { settlingIds = month.sessionIds },
                    )
                }
            }
            item { SectionTitle(R.string.sessions, R.drawable.ic_calendar, Modifier.padding(top = Spacing.compact)) }
            if (sessions.isEmpty()) item { EmptyMessage(R.string.sessions_empty, R.drawable.ic_calendar) }
            items(sessions, key = { it.id }) { session ->
                SessionCard(session, onClick = { onOpenSession(session.id) })
            }
            item { PatientDetails(current, Modifier.padding(top = Spacing.compact)) }
            item {
                ActionButton(
                    stringResource(if (current.archived) R.string.unarchive else R.string.archive),
                    if (current.archived) R.drawable.ic_unarchive else R.drawable.ic_archive,
                    onClick = {
                        scope.launch { container.patientRepository.setArchived(patientId, !current.archived) }
                    },
                    modifier = Modifier.fillMaxWidth(),
                    emphasis = ButtonEmphasis.GHOST,
                )
            }
        }
    }

    if (settlingIds.isNotEmpty()) {
        DateDialog(
            initial = LocalDate.now(),
            onSelect = { paidOn ->
                val ids = settlingIds
                settlingIds = emptyList()
                scope.launch { container.sessionRepository.markPaid(ids, paidOn) }
            },
            onDismiss = { settlingIds = emptyList() },
        )
    }

    if (choosingPeriod && current != null) {
        PeriodDialog(
            months = sessions.map { YearMonth.from(it.startsAt) }.distinct().sortedDescending(),
            onSelect = { period ->
                choosingPeriod = false
                scope.launch {
                    val report = buildSessionReport(current, sessions, period, LocalDate.now())
                    sharePdf(context, container.reportPdf.create(report))
                }
            },
            onDismiss = { choosingPeriod = false },
        )
    }
}

@Composable
private fun PatientHeader(patient: Patient, today: LocalDate) {
    val summary = listOfNotNull(patient.ageOn(today)?.let { ageText(it) }, patient.phone.ifBlank { null })
    Row(
        horizontalArrangement = Arrangement.spacedBy(Spacing.medium),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Avatar(patient.id, patient.fullName, size = 64.dp)
        Column(Modifier.weight(1f)) {
            Text(patient.fullName, style = MaterialTheme.typography.headlineSmall)
            if (summary.isNotEmpty()) {
                Text(
                    summary.joinToString(" · "),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun ageText(age: Period): String =
    if (age.years > 0) {
        pluralStringResource(R.plurals.age_years, age.years, age.years)
    } else {
        pluralStringResource(R.plurals.age_months, age.months, age.months)
    }

@Composable
private fun PatientDetails(patient: Patient, modifier: Modifier = Modifier) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(Spacing.screen)) {
        SectionCard(R.string.section_details, R.drawable.ic_identification) {
            LabelledValue(R.string.session_price, formatCents(patient.sessionPriceCents))
            LabelledValue(R.string.billing_mode, stringResource(patient.billingMode.labelRes))
            patient.birthDate?.let { LabelledValue(R.string.birth_date, it.formatted()) }
            if (patient.guardianName.isNotBlank()) LabelledValue(R.string.guardian_name, patient.guardianName)
            if (patient.phone.isNotBlank()) LabelledValue(R.string.phone, patient.phone)
        }
        if (patient.clinicalNotes.isNotBlank()) {
            SectionCard(R.string.clinical_notes, R.drawable.ic_notes) {
                Text(patient.clinicalNotes, style = MaterialTheme.typography.bodyLarge)
            }
        }
    }
}

@Composable
private fun OpenMonthCard(month: OpenMonth, isDue: Boolean, onSettle: () -> Unit) {
    AppCard(contentPadding = PaddingValues(Spacing.medium)) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(Spacing.compact),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(month.month.formatted(), style = MaterialTheme.typography.titleMedium)
                Text(
                    pluralStringResource(
                        R.plurals.open_month_summary,
                        month.sessionIds.size,
                        month.sessionIds.size,
                        formatCents(month.totalCents),
                    ),
                    style = MaterialTheme.typography.bodyMedium.tabular(),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (isDue) {
                    Badge(stringResource(R.string.month_pending), semanticColors.warning)
                } else {
                    Badge(stringResource(R.string.month_upcoming), semanticColors.info)
                }
            }
            FilledTonalButton(
                onClick = onSettle,
                modifier = Modifier.heightIn(min = MinTouchTarget),
                shape = MaterialTheme.shapes.small,
            ) { Text(stringResource(R.string.settle)) }
        }
    }
}

@Composable
private fun SessionCard(session: Session, onClick: () -> Unit) {
    val paidOn = session.paidOn
    AppCard(onClick = onClick, contentPadding = PaddingValues(Spacing.medium)) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(Spacing.compact),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text(session.startsAt.formattedDateTime(), style = MaterialTheme.typography.bodyLarge.tabular())
                Text(
                    when {
                        paidOn != null -> stringResource(R.string.paid_on, paidOn.formatted())
                        session.isOpenDebt -> stringResource(R.string.owes, formatCents(session.priceCents))
                        else -> formatCents(session.priceCents)
                    },
                    style = MaterialTheme.typography.bodyMedium.tabular(),
                    color = when {
                        paidOn != null -> semanticColors.success.content
                        session.isOpenDebt -> semanticColors.warning.content
                        else -> MaterialTheme.colorScheme.onSurfaceVariant
                    },
                )
            }
            StatusBadge(session.status)
        }
    }
}

@Composable
private fun PeriodDialog(months: List<YearMonth>, onSelect: (YearMonth?) -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.pdf_choose_period)) },
        text = {
            LazyColumn {
                item { PeriodOption(stringResource(R.string.pdf_all_period), onClick = { onSelect(null) }) }
                items(months, key = YearMonth::toString) { month ->
                    PeriodOption(month.formatted(), onClick = { onSelect(month) })
                }
            }
        },
        confirmButton = {},
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}

@Composable
private fun PeriodOption(label: String, onClick: () -> Unit) {
    Box(
        Modifier.fillMaxWidth().heightIn(min = MinTouchTarget).clickable(role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.CenterStart,
    ) { Text(label, style = MaterialTheme.typography.bodyLarge) }
}

private fun sharePdf(context: Context, file: File) {
    val uri = FileProvider.getUriForFile(context, "${context.packageName}.files", file)
    val send = Intent(Intent.ACTION_SEND)
        .setType("application/pdf")
        .putExtra(Intent.EXTRA_STREAM, uri)
        .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    // The clip data extends the read grant to the app that the user picks in the chooser.
    send.clipData = ClipData.newRawUri(null, uri)
    context.startActivity(Intent.createChooser(send, context.getString(R.string.share_pdf)))
}
