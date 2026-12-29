package com.example

import android.app.Application
import androidx.work.Configuration
import androidx.work.WorkManager

class RoozVazheApp : Application(), Configuration.Provider {
    lateinit var container: AppContainer
        private set

    override val workManagerConfiguration: Configuration
        get() = Configuration.Builder().build()

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        container.reminderScheduler.ensureNotificationChannels()
        runCatching { WorkManager.initialize(this, workManagerConfiguration) }
        container.reminderScheduler.ensurePeriodicWorkWatchdog()
    }
}
