package com.example.vision

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import kotlin.math.asin
import kotlin.math.atan2
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow

data class MotionOrientation(
  val yawDeg: Float = 0f,
  val pitchDeg: Float = 0f,
  val rollDeg: Float = 0f,
  val isAvailable: Boolean = false,
)

class MotionTracker(context: Context) {
  private val sensorManager = context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager

  fun orientationFlow(): Flow<MotionOrientation> = callbackFlow {
    val manager = sensorManager
    val rotationSensor = manager?.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR)
    if (manager == null || rotationSensor == null) {
      trySend(MotionOrientation(isAvailable = false))
      close()
      return@callbackFlow
    }

    var baselineYaw: Float? = null
    var baselinePitch: Float? = null
    val rotMatrix = FloatArray(9)
    val orientation = FloatArray(3)

    val listener =
      object : SensorEventListener {
        override fun onSensorChanged(event: SensorEvent?) {
          if (event == null) return
          SensorManager.getRotationMatrixFromVector(rotMatrix, event.values)
          SensorManager.getOrientation(rotMatrix, orientation)

          val yaw = Math.toDegrees(orientation[0].toDouble()).toFloat()
          val pitch = Math.toDegrees(asin((-rotMatrix[7]).coerceIn(-1f, 1f).toDouble())).toFloat()
          val roll = Math.toDegrees(atan2(rotMatrix[6].toDouble(), rotMatrix[8].toDouble())).toFloat()

          if (baselineYaw == null) {
            baselineYaw = yaw
            baselinePitch = pitch
          }

          var relYaw = yaw - (baselineYaw ?: 0f)
          if (relYaw > 180f) relYaw -= 360f
          if (relYaw < -180f) relYaw += 360f

          val relPitch = pitch - (baselinePitch ?: 0f)

          trySend(
            MotionOrientation(
              yawDeg = relYaw,
              pitchDeg = relPitch,
              rollDeg = roll,
              isAvailable = true,
            )
          )
        }

        override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
      }

    manager.registerListener(listener, rotationSensor, SensorManager.SENSOR_DELAY_GAME)
    awaitClose { manager.unregisterListener(listener) }
  }
}
