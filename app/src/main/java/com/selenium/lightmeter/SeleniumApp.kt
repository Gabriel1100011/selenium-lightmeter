package com.selenium.lightmeter

import android.app.Application
import com.selenium.lightmeter.data.SettingsRepository
import com.selenium.lightmeter.data.db.SeleniumDatabase
import com.selenium.lightmeter.sensors.IncidentLightMeter
import com.selenium.lightmeter.sensors.LocationHelper
import com.selenium.lightmeter.sensors.TactileFeedback

class AppContainer(application: Application) {
    val database: SeleniumDatabase = SeleniumDatabase.build(application)
    val settingsRepository: SettingsRepository = SettingsRepository(application)
    val incidentLightMeter: IncidentLightMeter = IncidentLightMeter(application)
    val locationHelper: LocationHelper = LocationHelper(application)
    val tactileFeedback: TactileFeedback = TactileFeedback(application)
}

class SeleniumApp : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
    }

    override fun onTerminate() {
        container.tactileFeedback.release()
        super.onTerminate()
    }
}
