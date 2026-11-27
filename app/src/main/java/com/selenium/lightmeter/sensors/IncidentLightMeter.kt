package com.selenium.lightmeter.sensors

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import com.selenium.lightmeter.domain.ExposureMath
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow

data class IncidentReading(
    val lux: Float,
    val ev100: Double?,
    val timestampMs: Long = System.currentTimeMillis()
)

class IncidentLightMeter(context: Context) {

    private val sensorManager =
        context.applicationContext.getSystemService(Context.SENSOR_SERVICE) as? SensorManager

    private val lightSensor: Sensor? = sensorManager?.getDefaultSensor(Sensor.TYPE_LIGHT)

    val isAvailable: Boolean
        get() = lightSensor != null

    fun observeReadings(): Flow<IncidentReading> = callbackFlow {
        val manager = sensorManager
        val sensor = lightSensor
        if (manager == null || sensor == null) {
            close()
            return@callbackFlow
        }

        val listener = object : SensorEventListener {
            override fun onSensorChanged(event: SensorEvent) {
                val lux = event.values.firstOrNull() ?: return
                val ev100 = ExposureMath.incidentEv100FromLux(lux.toDouble())
                trySend(IncidentReading(lux = lux, ev100 = ev100))
            }

            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
        }

        manager.registerListener(listener, sensor, SensorManager.SENSOR_DELAY_UI)
        awaitClose {
            manager.unregisterListener(listener)
        }
    }
}
