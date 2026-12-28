package com.elianiva.jisholens.ui.components

import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner

/**
 * How far the phone has just tilted, from -1 to 1 on each axis: x is a roll to the right and
 * y a tip toward the reader. It measures change, not the angle, so it eases back to zero
 * while the phone is held still in any position. Read it while drawing, so it moves things
 * without recomposing. It listens only while the screen is resumed and decorative motion
 * is on; otherwise it stays at zero.
 */
@Composable
fun rememberTilt(): State<Offset> {
    val tilt = remember { mutableStateOf(Offset.Zero) }
    if (!LocalDecorativeMotion.current) return tilt
    val context = LocalContext.current
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    DisposableEffect(context, lifecycle) {
        val manager = context.getSystemService(SensorManager::class.java)
        val sensor = manager?.getDefaultSensor(Sensor.TYPE_GRAVITY)
            ?: manager?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
        val rest = floatArrayOf(Float.NaN, Float.NaN)
        val smooth = floatArrayOf(0f, 0f)
        val listener = object : SensorEventListener {
            override fun onSensorChanged(event: SensorEvent) {
                val x = -event.values[0] / SensorManager.GRAVITY_EARTH
                val y = event.values[1] / SensorManager.GRAVITY_EARTH
                if (rest[0].isNaN()) {
                    rest[0] = x
                    rest[1] = y
                }
                // The rest position follows slowly, so a held phone settles back to zero.
                rest[0] += (x - rest[0]) * 0.015f
                rest[1] += (y - rest[1]) * 0.015f
                smooth[0] += ((x - rest[0]) * 2.4f - smooth[0]) * 0.25f
                smooth[1] += ((y - rest[1]) * 2.4f - smooth[1]) * 0.25f
                tilt.value = Offset(smooth[0].coerceIn(-1f, 1f), smooth[1].coerceIn(-1f, 1f))
            }

            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
        }
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> if (sensor != null) {
                    manager.registerListener(listener, sensor, SensorManager.SENSOR_DELAY_GAME)
                }
                Lifecycle.Event.ON_PAUSE -> {
                    manager?.unregisterListener(listener)
                    tilt.value = Offset.Zero
                }
                else -> Unit
            }
        }
        lifecycle.addObserver(observer)
        onDispose {
            lifecycle.removeObserver(observer)
            manager?.unregisterListener(listener)
        }
    }
    return tilt
}
