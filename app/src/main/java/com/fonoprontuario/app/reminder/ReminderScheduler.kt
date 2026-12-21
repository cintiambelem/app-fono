package com.fonoprontuario.app.reminder

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import com.fonoprontuario.app.data.AppSettings
import com.fonoprontuario.app.data.SessionDao
import com.fonoprontuario.app.data.SessionWithPatientRow
import com.fonoprontuario.app.data.toDomain
import java.time.LocalDateTime
import java.time.ZoneId

/**
 * Keeps a single system alarm, always for the next pending session. This avoids tracking one
 * alarm per session and stays far from the system's limit of concurrent alarms.
 */
class ReminderScheduler(
    private val context: Context,
    private val sessionDao: SessionDao,
    private val settings: AppSettings,
    private val notifier: ReminderNotifier,
) {
    private val alarmManager = context.getSystemService(AlarmManager::class.java)

    /** Notifies sessions that already are inside the reminder window, then arms the next alarm. */
    suspend fun notifyDueAndScheduleNext() {
        val now = LocalDateTime.now()
        val due = sessionDao
            .findPendingReminders(after = now, until = now.plusMinutes(settings.reminderLeadMinutes.toLong()))
            .map(SessionWithPatientRow::toDomain)
        val notified = due.filter(notifier::notifySession)
        if (notified.isNotEmpty()) sessionDao.markReminded(notified.map { it.session.id })
        scheduleNext()
    }

    suspend fun scheduleNext() {
        val leadMinutes = settings.reminderLeadMinutes.toLong()
        val nextStart = sessionDao.findNextStart(after = LocalDateTime.now().plusMinutes(leadMinutes))
        val alarm = alarmIntent()
        if (nextStart == null) {
            alarmManager.cancel(alarm)
            return
        }
        val triggerAt = nextStart.minusMinutes(leadMinutes).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
        if (canScheduleExact()) {
            alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, alarm)
        } else {
            alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, alarm)
        }
    }

    private fun canScheduleExact(): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.S || alarmManager.canScheduleExactAlarms()

    private fun alarmIntent(): PendingIntent = PendingIntent.getBroadcast(
        context,
        0,
        Intent(context, ReminderReceiver::class.java),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )
}
