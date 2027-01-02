package ph.para.app.location

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorManager
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.shadows.SensorEventBuilder
import org.robolectric.shadows.ShadowSensor
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
class PhoneHeadingSourceTest {
    private val context: Context = RuntimeEnvironment.getApplication()
    private val sensors = shadowOf(context.getSystemService(SensorManager::class.java))

    private fun add(type: Int): Sensor = ShadowSensor.newInstance(type).also(sensors::addSensor)

    @Test
    fun theCompassIsReadOnlyWhileSomeoneListens() =
        runTest(UnconfinedTestDispatcher()) {
            add(Sensor.TYPE_MAGNETIC_FIELD)
            val turning = add(Sensor.TYPE_ROTATION_VECTOR)
            val headings = mutableListOf<Float>()
            assertFalse(sensors.listeners.isNotEmpty())
            val listening = launch { PhoneHeadingSource(context).headings().toList(headings) }
            assertTrue(sensors.listeners.isNotEmpty())
            // Flat on its back, its top to the north.
            sensors.sendSensorEventToListeners(
                SensorEventBuilder
                    .newBuilder()
                    .setSensor(turning)
                    .setValues(floatArrayOf(0f, 0f, 0f, 1f))
                    .build(),
            )
            assertEquals(listOf(0f), headings)
            listening.cancel()
            assertFalse(sensors.listeners.isNotEmpty())
        }

    @Test
    fun aPhoneWithNoGyroscopeStillHasACompass() =
        runTest(UnconfinedTestDispatcher()) {
            add(Sensor.TYPE_MAGNETIC_FIELD)
            add(Sensor.TYPE_GEOMAGNETIC_ROTATION_VECTOR)
            val listening = launch { PhoneHeadingSource(context).headings().collect {} }
            assertTrue(sensors.listeners.isNotEmpty())
            listening.cancel()
        }

    @Test
    fun aPhoneWithNoMagnetometerSaysNothing() =
        runTest(UnconfinedTestDispatcher()) {
            add(Sensor.TYPE_ROTATION_VECTOR)
            val listening = launch { PhoneHeadingSource(context).headings().collect {} }
            assertFalse(sensors.listeners.isNotEmpty())
            listening.cancel()
        }
}
