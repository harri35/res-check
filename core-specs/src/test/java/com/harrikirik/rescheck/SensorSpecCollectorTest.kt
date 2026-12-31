package com.harrikirik.rescheck

import android.hardware.Sensor
import com.harrikirik.rescheck.util.SensorSpecCollector
import com.harrikirik.rescheck.util.SensorSpecCollector.RawHardwareSensor
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

@Suppress("MagicNumber")
class SensorSpecCollectorTest {

    @Test
    fun formatHardwareSensorChips_deduplicatesWakeUpVariantsAndFiltersPrivateTypes() {
        val raw = listOf(
            RawHardwareSensor(Sensor.TYPE_ACCELEROMETER, "BMI320 Accelerometer Wakeup", "Bosch", isWakeUp = true),
            RawHardwareSensor(Sensor.TYPE_ACCELEROMETER, "BMI320 Accelerometer", "Bosch", isWakeUp = false),
            RawHardwareSensor(Sensor.TYPE_GYROSCOPE, "BMI320 Gyroscope Non-wakeup", "Bosch", isWakeUp = false),
            RawHardwareSensor(Sensor.TYPE_GYROSCOPE, "BMI320 Gyroscope (wakeup)", "Bosch", isWakeUp = true),
            RawHardwareSensor(Sensor.TYPE_PRESSURE, "STMicro LPS22DF Pressure", "STMicro", isWakeUp = false),
            RawHardwareSensor(Sensor.TYPE_DEVICE_PRIVATE_BASE + 7, "com.vendor.double_twist", "Google", isWakeUp = true),
            RawHardwareSensor(Sensor.TYPE_LIGHT, "   ", "AMS", isWakeUp = false),
        )

        val chips = SensorSpecCollector.formatHardwareSensorChips(raw)

        assertEquals(
            listOf(
                "BMI320 Accelerometer · Bosch",
                "BMI320 Gyroscope · Bosch",
                "STMicro LPS22DF Pressure",
            ),
            chips,
        )
    }

    @Test
    fun formatHardwareSensorChips_respectsMaxChipCapAndHandlesEmptyInput() {
        assertTrue(SensorSpecCollector.formatHardwareSensorChips(emptyList()).isEmpty())

        val many = (1..30).map { index ->
            RawHardwareSensor(type = index, name = "Sensor $index", vendor = "Vendor $index")
        }
        val capped = SensorSpecCollector.formatHardwareSensorChips(many, maxChips = 5)
        assertEquals(5, capped.size)
        assertEquals("Sensor 1 · Vendor 1", capped.first())
        assertEquals("Sensor 5 · Vendor 5", capped.last())
    }

    @Test
    fun formatHardwareSensorChips_preservesDistinctVendorsSharingSensorTypeAndName() {
        val raw = listOf(
            RawHardwareSensor(Sensor.TYPE_ACCELEROMETER, "Accelerometer", "Bosch", isWakeUp = false),
            RawHardwareSensor(Sensor.TYPE_ACCELEROMETER, "Accelerometer Wakeup", "Bosch", isWakeUp = true),
            RawHardwareSensor(Sensor.TYPE_ACCELEROMETER, "Accelerometer", "STMicro", isWakeUp = false),
        )

        val chips = SensorSpecCollector.formatHardwareSensorChips(raw)

        assertEquals(
            listOf(
                "Accelerometer · Bosch",
                "Accelerometer · STMicro",
            ),
            chips,
        )
    }

    @Test
    fun formatHardwareSensorChips_stripsHyphenPrefixedWakeupSuffix() {
        val raw = listOf(
            RawHardwareSensor(
                Sensor.TYPE_ACCELEROMETER_UNCALIBRATED,
                "K6DS3TR Accelerometer Uncalibrated -Wakeup",
                "STMicroelectronics",
                isWakeUp = false,
            ),
        )

        val chips = SensorSpecCollector.formatHardwareSensorChips(raw)

        assertEquals(listOf("K6DS3TR Accelerometer Uncalibrated · STMicroelectronics"), chips)
    }
}
