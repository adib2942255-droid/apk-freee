package app.shilex.android.power

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.hardware.display.DisplayManager
import android.view.Display
import android.view.Surface
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.sqrt

data class OrientationReading(
    val azimuthDeg: Float = 0f,
    val pitchDeg: Float = 0f,
    val rollDeg: Float = 0f,
    val cardinal: String = "N",
    val hasCompass: Boolean = false,
) {
    val isLevel: Boolean get() = kotlin.math.abs(pitchDeg) < 2.2f && kotlin.math.abs(rollDeg) < 2.2f
}

/**
 * Streams real accelerometer + magnetometer orientation readings with proper DisplayManager
 * screen rotation remapping (API 24-37 safe).
 */
object SensorTools {
    fun hasOrientationSensors(context: Context): Boolean {
        val sm = context.getSystemService(SensorManager::class.java) ?: return false
        return sm.getDefaultSensor(Sensor.TYPE_ACCELEROMETER) != null
    }

    fun observeOrientation(context: Context): Flow<OrientationReading> = callbackFlow {
        val sm = context.getSystemService(SensorManager::class.java)
        val dm = context.getSystemService(DisplayManager::class.java)
        val accel = sm?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
        val mag = sm?.getDefaultSensor(Sensor.TYPE_MAGNETIC_FIELD)
        if (sm == null || accel == null) {
            trySend(OrientationReading(hasCompass = false))
            close()
            return@callbackFlow
        }

        val gravity = FloatArray(3)
        val geomagnetic = FloatArray(3)
        val rotMatrix = FloatArray(9)
        val remappedMatrix = FloatArray(9)
        val orientation = FloatArray(3)
        var hasAccel = false
        var hasMag = false
        var smoothAzimuth = 0f
        var smoothPitch = 0f
        var smoothRoll = 0f

        val listener = object : SensorEventListener {
            override fun onSensorChanged(event: SensorEvent) {
                when (event.sensor.type) {
                    Sensor.TYPE_ACCELEROMETER -> {
                        val alpha = 0.2f
                        for (i in 0..2) {
                            gravity[i] = gravity[i] + alpha * (event.values[i] - gravity[i])
                        }
                        hasAccel = true
                    }
                    Sensor.TYPE_MAGNETIC_FIELD -> {
                        val alpha = 0.2f
                        for (i in 0..2) {
                            geomagnetic[i] = geomagnetic[i] + alpha * (event.values[i] - geomagnetic[i])
                        }
                        hasMag = true
                    }
                }
                if (!hasAccel) return

                if (hasMag && SensorManager.getRotationMatrix(rotMatrix, null, gravity, geomagnetic)) {
                    val rotation = dm?.getDisplay(Display.DEFAULT_DISPLAY)?.rotation ?: Surface.ROTATION_0
                    val (axisX, axisY) = when (rotation) {
                        Surface.ROTATION_90 -> SensorManager.AXIS_Y to SensorManager.AXIS_MINUS_X
                        Surface.ROTATION_180 -> SensorManager.AXIS_MINUS_X to SensorManager.AXIS_MINUS_Y
                        Surface.ROTATION_270 -> SensorManager.AXIS_MINUS_Y to SensorManager.AXIS_X
                        else -> SensorManager.AXIS_X to SensorManager.AXIS_Y
                    }
                    SensorManager.remapCoordinateSystem(rotMatrix, axisX, axisY, remappedMatrix)
                    SensorManager.getOrientation(remappedMatrix, orientation)
                    val az = ((Math.toDegrees(orientation[0].toDouble()) + 360.0) % 360.0).toFloat()
                    val pitch = Math.toDegrees(orientation[1].toDouble()).toFloat()
                    val roll = Math.toDegrees(orientation[2].toDouble()).toFloat()
                    smoothAzimuth = lerpAngle(smoothAzimuth, az, 0.25f)
                    smoothPitch = smoothPitch * 0.75f + pitch * 0.25f
                    smoothRoll = smoothRoll * 0.75f + roll * 0.25f
                    trySend(
                        OrientationReading(
                            azimuthDeg = smoothAzimuth,
                            pitchDeg = smoothPitch,
                            rollDeg = smoothRoll,
                            cardinal = cardinalFor(smoothAzimuth),
                            hasCompass = true,
                        )
                    )
                } else {
                    // Fallback bubble-level using accelerometer only
                    val gx = gravity[0]
                    val gy = gravity[1]
                    val gz = gravity[2]
                    val norm = sqrt(gx * gx + gy * gy + gz * gz).coerceAtLeast(0.01f)
                    val pitch = (atan2(-gy.toDouble(), sqrt((gx * gx + gz * gz).toDouble())) * 180.0 / PI).toFloat()
                    val roll = (atan2(gx.toDouble(), gz.toDouble()) * 180.0 / PI).toFloat()
                    if (norm > 0.5f) {
                        smoothPitch = smoothPitch * 0.75f + pitch * 0.25f
                        smoothRoll = smoothRoll * 0.75f + roll * 0.25f
                        trySend(
                            OrientationReading(
                                azimuthDeg = 0f,
                                pitchDeg = smoothPitch,
                                rollDeg = smoothRoll,
                                cardinal = "—",
                                hasCompass = false,
                            )
                        )
                    }
                }
            }

            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
        }

        sm.registerListener(listener, accel, SensorManager.SENSOR_DELAY_UI)
        if (mag != null) {
            sm.registerListener(listener, mag, SensorManager.SENSOR_DELAY_UI)
        }
        awaitClose { sm.unregisterListener(listener) }
    }

    private fun lerpAngle(a: Float, b: Float, t: Float): Float {
        var diff = b - a
        while (diff > 180f) diff -= 360f
        while (diff < -180f) diff += 360f
        return (a + diff * t + 360f) % 360f
    }

    private fun cardinalFor(deg: Float): String = when {
        deg >= 337.5f || deg < 22.5f -> "N"
        deg < 67.5f -> "NE"
        deg < 112.5f -> "E"
        deg < 157.5f -> "SE"
        deg < 202.5f -> "S"
        deg < 247.5f -> "SW"
        deg < 292.5f -> "W"
        else -> "NW"
    }
}
