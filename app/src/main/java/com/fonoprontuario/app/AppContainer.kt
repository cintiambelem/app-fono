package com.fonoprontuario.app

import android.content.Context
import com.fonoprontuario.app.backup.BackupManager
import com.fonoprontuario.app.backup.DataFiles
import com.fonoprontuario.app.data.AppDatabase
import com.fonoprontuario.app.data.AppSettings
import com.fonoprontuario.app.data.AttachmentStore
import com.fonoprontuario.app.data.PatientRepository
import com.fonoprontuario.app.data.SessionRepository
import com.fonoprontuario.app.reminder.ReminderNotifier
import com.fonoprontuario.app.reminder.ReminderScheduler
import com.fonoprontuario.app.report.SessionReportPdf
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob

/** Manual dependency graph. The app is small enough not to need an injection framework. */
class AppContainer(context: Context) {
    /** For work that must outlive a screen, such as saving the last typed text. */
    val applicationScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    val attachmentStore = AttachmentStore(context)
    val settings = AppSettings(context)

    private val dataFiles = DataFiles(
        database = context.getDatabasePath(AppDatabase.FILE_NAME),
        attachments = attachmentStore.directory,
    ).apply { recoverInterruptedSwap() }

    private val database = AppDatabase.create(context)

    val reminderNotifier = ReminderNotifier(context)
    val reminderScheduler = ReminderScheduler(context, database.sessionDao(), settings, reminderNotifier)
    val patientRepository = PatientRepository(database.patientDao())
    val sessionRepository =
        SessionRepository(database.sessionDao(), database.attachmentDao(), attachmentStore, reminderScheduler)
    val reportPdf = SessionReportPdf(context, settings)
    val backupManager = BackupManager(context, database, attachmentStore, dataFiles)
}
