package ph.para.app.location

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.hardware.display.DisplayManager
import android.os.Handler
import android.os.HandlerThread
import android.view.Display
import android.view.Surface
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.conflate

private const val MATRIX_SIZE = 9

/**
 * Reads the phone's compass from Android itself, which asks no permission for it. It speaks many times
 * a second, on a thread of its own: on the one that draws, a slow phone would do little else.
 */
class PhoneHeadingSource(
    context: Context,
) : HeadingSource {
    private val sensors = context.getSystemService(SensorManager::class.java)
    private val displays = context.getSystemService(DisplayManager::class.java)

    override fun headings(): Flow<Float> =
        callbackFlow {
            val matrix = FloatArray(MATRIX_SIZE)
            val listener =
                object : SensorEventListener {
                    override fun onSensorChanged(event: SensorEvent) {
                        SensorManager.getRotationMatrixFromVector(matrix, event.values)
                        trySend(headingOf(matrix, screenRotation()))
                    }

                    override fun onAccuracyChanged(
                        sensor: Sensor?,
                        accuracy: Int,
                    ) = Unit
                }
            val compass = compass()
            if (compass == null) {
                awaitClose()
                return@callbackFlow
            }
            val thread = HandlerThread("compass").apply { start() }
            // About 16 times a second. A phone that can't keep up with more would fall behind.
            val every = SensorManager.SENSOR_DELAY_UI
            sensors.registerListener(listener, compass, every, Handler(thread.looper))
            awaitClose {
                sensors.unregisterListener(listener)
                thread.quitSafely()
            }
        }.conflate()

    /**
     * Only one that knows north, which takes a magnetometer. The first also uses the gyroscope, and
     * is quicker and steadier. The second does without, for the cheaper phones that have none.
     */
    private fun compass(): Sensor? {
        if (sensors.getDefaultSensor(Sensor.TYPE_MAGNETIC_FIELD) == null) return null
        return sensors.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR)
            ?: sensors.getDefaultSensor(Sensor.TYPE_GEOMAGNETIC_ROTATION_VECTOR)
    }

    private fun screenRotation(): Int =
        displays.getDisplay(Display.DEFAULT_DISPLAY)?.rotation ?: Surface.ROTATION_0
}
