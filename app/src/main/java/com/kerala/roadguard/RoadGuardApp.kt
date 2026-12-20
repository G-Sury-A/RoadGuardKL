package com.kerala.roadguard

import android.app.Application
import com.kerala.roadguard.di.AppContainer
import com.kerala.roadguard.update.UpdateNotificationScheduler
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class RoadGuardApp : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        container.carConnectionMonitor.start()
        container.appScope.launch {
            container.radarRepository.seedIfNeeded()
            val settings = container.radarPreferences.settings.first()
            if (settings.updateNotificationsEnabled) {
                UpdateNotificationScheduler.schedule(this@RoadGuardApp)
            }
        }
    }
}
