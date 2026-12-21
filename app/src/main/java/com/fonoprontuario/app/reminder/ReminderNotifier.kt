package com.fonoprontuario.app.reminder

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import com.fonoprontuario.app.MainActivity
import com.fonoprontuario.app.R
import com.fonoprontuario.app.domain.SessionWithPatient
import com.fonoprontuario.app.domain.formattedTime

class ReminderNotifier(private val context: Context) {
    private val manager = context.getSystemService(NotificationManager::class.java)

    fun createChannel() {
        manager.createNotificationChannel(
            NotificationChannel(
                CHANNEL_ID,
                context.getString(R.string.reminder_channel),
                NotificationManager.IMPORTANCE_HIGH,
            ),
        )
    }

    fun areNotificationsEnabled(): Boolean = manager.areNotificationsEnabled()

    /** Returns false when the user has blocked notifications, so the reminder stays pending. */
    fun notifySession(item: SessionWithPatient): Boolean {
        if (!areNotificationsEnabled()) return false
        val session = item.session
        val time = session.startsAt.formattedTime()
        // The patient's name is health-related data, so a locked screen shows only the time.
        val publicVersion = builder()
            .setContentTitle(context.getString(R.string.reminder_public_title, time))
            .build()
        val notification = builder()
            .setContentTitle(context.getString(R.string.reminder_title, time))
            .setContentText(item.patientName)
            .setVisibility(Notification.VISIBILITY_PRIVATE)
            .setPublicVersion(publicVersion)
            .setContentIntent(openSessionIntent(session.id))
            .setAutoCancel(true)
            .build()
        manager.notify(session.id.toInt(), notification)
        return true
    }

    private fun builder() = Notification.Builder(context, CHANNEL_ID)
        .setSmallIcon(R.drawable.ic_notification)
        .setCategory(Notification.CATEGORY_REMINDER)

    private fun openSessionIntent(sessionId: Long): PendingIntent = PendingIntent.getActivity(
        context,
        sessionId.toInt(),
        Intent(context, MainActivity::class.java)
            .putExtra(MainActivity.EXTRA_SESSION_ID, sessionId)
            .addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )

    private companion object {
        const val CHANNEL_ID = "session_reminders"
    }
}
