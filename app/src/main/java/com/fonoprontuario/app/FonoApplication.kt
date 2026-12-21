package com.fonoprontuario.app

import android.app.Application
import kotlinx.coroutines.launch

class FonoApplication : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        container.reminderNotifier.createChannel()
        // Re-arms the alarm after a restore or a force stop, which erase it.
        container.applicationScope.launch { container.reminderScheduler.scheduleNext() }
    }
}
