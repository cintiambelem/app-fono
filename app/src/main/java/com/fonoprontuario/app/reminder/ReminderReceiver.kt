package com.fonoprontuario.app.reminder

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.fonoprontuario.app.FonoApplication
import kotlinx.coroutines.launch

/** Handles the reminder alarm and the system events that erase or shift alarms, such as a reboot. */
class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val container = (context.applicationContext as FonoApplication).container
        val pendingResult = goAsync()
        container.applicationScope.launch {
            try {
                container.reminderScheduler.notifyDueAndScheduleNext()
            } finally {
                pendingResult.finish()
            }
        }
    }
}
