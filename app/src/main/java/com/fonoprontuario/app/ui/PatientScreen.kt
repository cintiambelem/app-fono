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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.outlined.DateRange
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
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
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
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
import com.fonoprontuario.app.domain.openMonths
import kotlinx.coroutines.launch
import java.io.File
import java.time.LocalDate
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
    var payingMonth by remember { mutableStateOf<OpenMonth?>(null) }

    val current = patient
    Scaffold(
        topBar = {
            FonoTopBar(current?.fullName.orEmpty(), onBack) {
                IconButton(onClick = onEdit) { Icon(Icons.Outlined.Edit, stringResource(R.string.edit_patient)) }
            }
        },
    ) { padding ->
        if (current == null) return@Scaffold
        LazyColumn(Modifier.padding(padding), contentPadding = PaddingValues(bottom = Spacing.large)) {
            item {
                Column(
                    Modifier.padding(horizontal = Spacing.medium, vertical = Spacing.small),
                    verticalArrangement = Arrangement.spacedBy(Spacing.medium),
                ) {
                    BalanceCard(calculateBalance(sessions, current.billingMode, LocalDate.now()))
                    Row(horizontalArrangement = Arrangement.spacedBy(Spacing.small)) {
                        ActionButton(
                            R.string.schedule,
                            rememberVectorPainter(Icons.Filled.Add),
                            onNewSession,
                            Modifier.weight(1f),
                        )
                        ActionButton(
                            R.string.generate_pdf,
                            painterResource(R.drawable.ic_pdf),
                            onClick = { choosingPeriod = true },
                            modifier = Modifier.weight(1f),
                            emphasis = ButtonEmphasis.TONAL,
                        )
                    }
                }
            }
            val months = openMonths(sessions)
            if (months.isNotEmpty()) {
                item { SectionTitle(R.string.open_months, Modifier.padding(horizontal = Spacing.medium)) }
                items(months, key = { "month-${it.month}" }) { month ->
                    OpenMonthRow(month, onSettle = { payingMonth = month })
                }
            }
            item { SectionTitle(R.string.sessions, Modifier.padding(horizontal = Spacing.medium)) }
            if (sessions.isEmpty()) {
                item { EmptyMessage(R.string.sessions_empty, rememberVectorPainter(Icons.Outlined.DateRange)) }
            }
            items(sessions, key = { it.id }) { session ->
                SessionRow(session, onClick = { onOpenSession(session.id) })
            }
            item {
                Column(Modifier.padding(horizontal = Spacing.medium)) {
                    PatientDetails(current)
                    ActionButton(
                        if (current.archived) R.string.unarchive else R.string.archive,
                        painterResource(if (current.archived) R.drawable.ic_unarchive else R.drawable.ic_archive),
                        onClick = {
                            scope.launch { container.patientRepository.setArchived(patientId, !current.archived) }
                        },
                        modifier = Modifier.fillMaxWidth().padding(top = Spacing.large),
                        emphasis = ButtonEmphasis.OUTLINED,
                    )
                }
            }
        }
    }

    payingMonth?.let { month ->
        DateDialog(
            initial = LocalDate.now(),
            onSelect = { paidOn ->
                payingMonth = null
                scope.launch { container.sessionRepository.markPaid(month.sessionIds, paidOn) }
            },
            onDismiss = { payingMonth = null },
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
private fun PatientDetails(patient: Patient) {
    SectionTitle(R.string.section_details)
    LabelledValue(R.string.session_price, formatCents(patient.sessionPriceCents))
    LabelledValue(R.string.billing_mode, stringResource(patient.billingMode.labelRes))
    patient.birthDate?.let { LabelledValue(R.string.birth_date, it.formatted()) }
    if (patient.guardianName.isNotBlank()) LabelledValue(R.string.guardian_name, patient.guardianName)
    if (patient.phone.isNotBlank()) LabelledValue(R.string.phone, patient.phone)
    if (patient.clinicalNotes.isNotBlank()) {
        SectionTitle(R.string.clinical_notes)
        Text(patient.clinicalNotes, style = MaterialTheme.typography.bodyLarge)
    }
}

@Composable
private fun OpenMonthRow(month: OpenMonth, onSettle: () -> Unit) {
    ListItem(
        headlineContent = { Text(month.month.formatted()) },
        supportingContent = {
            Text(
                pluralStringResource(
                    R.plurals.open_month_summary,
                    month.sessionIds.size,
                    month.sessionIds.size,
                    formatCents(month.totalCents),
                ),
            )
        },
        trailingContent = {
            FilledTonalButton(onClick = onSettle, modifier = Modifier.heightIn(min = MinTouchTarget)) {
                Text(stringResource(R.string.settle))
            }
        },
    )
}

@Composable
private fun SessionRow(session: Session, onClick: () -> Unit) {
    val paidOn = session.paidOn
    ListItem(
        headlineContent = { Text(session.startsAt.formattedDateTime()) },
        supportingContent = {
            when {
                paidOn != null -> Text(stringResource(R.string.paid_on, paidOn.formatted()))
                session.isOpenDebt -> Text(
                    stringResource(R.string.owes, formatCents(session.priceCents)),
                    color = MaterialTheme.colorScheme.tertiary,
                )
                else -> Text(formatCents(session.priceCents))
            }
        },
        trailingContent = { StatusLabel(session.status) },
        modifier = Modifier.clickable(onClick = onClick),
    )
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
