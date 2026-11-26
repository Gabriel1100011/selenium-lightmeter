package com.cadmium.lightmeter

import android.app.Application
import com.cadmium.lightmeter.data.SettingsRepository
import com.cadmium.lightmeter.data.db.CadmiumDatabase
import com.cadmium.lightmeter.sensors.IncidentLightMeter
import com.cadmium.lightmeter.sensors.LocationHelper
import com.cadmium.lightmeter.sensors.TactileFeedback

class AppContainer(application: Application) {
    val database: CadmiumDatabase = CadmiumDatabase.build(application)
    val settingsRepository: SettingsRepository = SettingsRepository(application)
    val incidentLightMeter: IncidentLightMeter = IncidentLightMeter(application)
    val locationHelper: LocationHelper = LocationHelper(application)
    val tactileFeedback: TactileFeedback = TactileFeedback(application)
}

class CadmiumApp : Application() {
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
