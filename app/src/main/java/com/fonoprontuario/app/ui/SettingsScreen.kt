package com.fonoprontuario.app.ui

import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import com.fonoprontuario.app.AppContainer
import com.fonoprontuario.app.R
import com.fonoprontuario.app.backup.BackupManager
import com.fonoprontuario.app.backup.InvalidBackupException
import com.fonoprontuario.app.backup.PasswordRequiredException
import com.fonoprontuario.app.backup.WrongPasswordException
import com.fonoprontuario.app.data.AppSettings
import com.fonoprontuario.app.reminder.ReminderScheduler
import kotlinx.coroutines.launch
import java.io.IOException
import java.time.LocalDate

private const val MIN_PASSWORD_LENGTH = 8

private enum class ReminderLead(val minutes: Int, @param:StringRes val label: Int) {
    QUARTER_HOUR(15, R.string.lead_15_minutes),
    HALF_HOUR(30, R.string.lead_30_minutes),
    ONE_HOUR(60, R.string.lead_1_hour),
    TWO_HOURS(120, R.string.lead_2_hours),
    ONE_DAY(1_440, R.string.lead_1_day),
}

class SettingsViewModel(
    private val settings: AppSettings,
    private val reminderScheduler: ReminderScheduler,
    private val backupManager: BackupManager,
) : ViewModel() {
    var reminderLeadMinutes by mutableStateOf(settings.reminderLeadMinutes)
        private set
    var professionalName by mutableStateOf(settings.professionalName)
        private set
    var busy by mutableStateOf(false)
        private set

    @get:StringRes
    var message by mutableStateOf<Int?>(null)
        private set

    /** Backup waiting for its password. */
    var lockedBackup by mutableStateOf<Uri?>(null)
        private set

    /** Kept here, not in saved state, so the password never reaches the disk. */
    private var exportPassword: String? = null

    fun changeReminderLead(minutes: Int) {
        reminderLeadMinutes = minutes
        settings.reminderLeadMinutes = minutes
        viewModelScope.launch { reminderScheduler.notifyDueAndScheduleNext() }
    }

    fun changeProfessionalName(name: String) {
        professionalName = name
        settings.professionalName = name
    }

    fun prepareExport(password: String?) {
        exportPassword = password
    }

    fun export(target: Uri) = runBackupTask(failure = R.string.backup_failed) {
        backupManager.export(target, exportPassword?.toCharArray())
        exportPassword = null
        message = R.string.backup_done
    }

    fun restore(source: Uri, password: String?) = runBackupTask(failure = R.string.restore_failed) {
        lockedBackup = null
        try {
            backupManager.restore(source, password?.toCharArray())
        } catch (_: PasswordRequiredException) {
            lockedBackup = source
        } catch (_: WrongPasswordException) {
            message = R.string.wrong_password
        } catch (_: InvalidBackupException) {
            message = R.string.invalid_backup
        }
    }

    fun dismissPassword() {
        lockedBackup = null
    }

    fun dismissMessage() {
        message = null
    }

    private fun runBackupTask(@StringRes failure: Int, block: suspend () -> Unit) {
        if (busy) return
        busy = true
        viewModelScope.launch {
            try {
                block()
            } catch (_: IOException) {
                message = failure
            } catch (_: SecurityException) {
                message = failure
            } finally {
                busy = false
            }
        }
    }
}

@Composable
fun SettingsScreen(container: AppContainer, bottomBar: @Composable () -> Unit) {
    val context = LocalContext.current
    val viewModel = viewModel {
        SettingsViewModel(container.settings, container.reminderScheduler, container.backupManager)
    }
    var askingExportPassword by remember { mutableStateOf(false) }
    var restoreSource by remember { mutableStateOf<Uri?>(null) }
    var notificationsEnabled by remember { mutableStateOf(true) }

    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        notificationsEnabled = container.reminderNotifier.areNotificationsEnabled()
    }

    val createBackup = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/octet-stream"),
    ) { uri -> uri?.let(viewModel::export) }
    val openBackup = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { restoreSource = it }

    Scaffold(
        topBar = { FonoTopBar(stringResource(R.string.tab_settings)) },
        bottomBar = bottomBar,
    ) { padding ->
        Column(
            Modifier
                .fillMaxSize()
                .padding(padding)
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = Spacing.medium)
                .padding(bottom = Spacing.large),
            verticalArrangement = Arrangement.spacedBy(Spacing.small),
        ) {
            SectionTitle(R.string.reminders)
            val selectedLead = ReminderLead.entries.find { it.minutes == viewModel.reminderLeadMinutes }
            SelectField(
                label = R.string.reminder_lead,
                selected = selectedLead?.let { stringResource(it.label) }.orEmpty(),
                options = ReminderLead.entries,
                optionLabel = { stringResource(it.label) },
                onSelect = { viewModel.changeReminderLead(it.minutes) },
            )
            if (!notificationsEnabled) {
                NotificationsBlockedCard(
                    onOpenSettings = {
                        context.startActivity(
                            Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                                .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName),
                        )
                    },
                )
            }

            SectionTitle(R.string.report_header)
            FormField(viewModel.professionalName, viewModel::changeProfessionalName, R.string.professional_name)

            SectionTitle(R.string.backup)
            Text(
                stringResource(R.string.backup_explanation),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (viewModel.busy) LinearProgressIndicator(Modifier.fillMaxWidth())
            ActionButton(
                R.string.export_backup,
                painterResource(R.drawable.ic_upload),
                onClick = { askingExportPassword = true },
                enabled = !viewModel.busy,
                modifier = Modifier.fillMaxWidth(),
            )
            ActionButton(
                R.string.restore_backup,
                painterResource(R.drawable.ic_restore),
                onClick = { openBackup.launch(arrayOf("*/*")) },
                enabled = !viewModel.busy,
                emphasis = ButtonEmphasis.OUTLINED,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }

    if (askingExportPassword) {
        ExportPasswordDialog(
            onConfirm = { password ->
                askingExportPassword = false
                viewModel.prepareExport(password)
                val extension = if (password == null) "zip" else "fono"
                createBackup.launch("prontuario-${LocalDate.now()}.$extension")
            },
            onDismiss = { askingExportPassword = false },
        )
    }
    restoreSource?.let { source ->
        ConfirmDialog(
            title = stringResource(R.string.restore_backup),
            text = stringResource(R.string.restore_warning),
            confirmLabel = R.string.replace_data,
            onConfirm = {
                restoreSource = null
                viewModel.restore(source, password = null)
            },
            destructive = true,
            onDismiss = { restoreSource = null },
        )
    }
    viewModel.lockedBackup?.let { source ->
        RestorePasswordDialog(
            onConfirm = { viewModel.restore(source, it) },
            onDismiss = viewModel::dismissPassword,
        )
    }
    viewModel.message?.let { message ->
        AlertDialog(
            onDismissRequest = viewModel::dismissMessage,
            text = { Text(stringResource(message)) },
            confirmButton = {
                TextButton(onClick = viewModel::dismissMessage) { Text(stringResource(R.string.ok)) }
            },
        )
    }
}

@Composable
private fun NotificationsBlockedCard(onOpenSettings: () -> Unit) {
    Card(
        Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.errorContainer,
            contentColor = MaterialTheme.colorScheme.onErrorContainer,
        ),
    ) {
        Column(Modifier.padding(Spacing.medium), verticalArrangement = Arrangement.spacedBy(Spacing.small)) {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Icon(painterResource(R.drawable.ic_notifications_off), contentDescription = null)
                Text(stringResource(R.string.notifications_blocked), Modifier.weight(1f))
            }
            Button(
                onClick = onOpenSettings,
                modifier = Modifier.align(Alignment.End).heightIn(min = MinTouchTarget),
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.error,
                    contentColor = MaterialTheme.colorScheme.onError,
                ),
            ) { Text(stringResource(R.string.open_notification_settings)) }
        }
    }
}

/** Calls [onConfirm] with null when the user chooses an unprotected backup. */
@Composable
private fun ExportPasswordDialog(onConfirm: (String?) -> Unit, onDismiss: () -> Unit) {
    var password by remember { mutableStateOf("") }
    var confirmation by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.protect_backup)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(stringResource(R.string.protect_backup_explanation))
                PasswordField(password, { password = it }, R.string.password_hint)
                PasswordField(confirmation, { confirmation = it }, R.string.repeat_password)
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onConfirm(password) },
                enabled = password.length >= MIN_PASSWORD_LENGTH && password == confirmation,
            ) { Text(stringResource(R.string.export_protected)) }
        },
        dismissButton = {
            TextButton(onClick = { onConfirm(null) }) { Text(stringResource(R.string.export_unprotected)) }
        },
    )
}

@Composable
private fun RestorePasswordDialog(onConfirm: (String) -> Unit, onDismiss: () -> Unit) {
    var password by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.backup_password)) },
        text = { PasswordField(password, { password = it }, R.string.password) },
        confirmButton = {
            TextButton(onClick = { onConfirm(password) }, enabled = password.isNotEmpty()) {
                Text(stringResource(R.string.confirm))
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}

@Composable
private fun PasswordField(value: String, onValueChange: (String) -> Unit, @StringRes label: Int) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(stringResource(label)) },
        singleLine = true,
        visualTransformation = PasswordVisualTransformation(),
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
    )
}
