package com.harrikirik.rescheck.util

import android.content.Context
import android.content.pm.PackageManager
import android.hardware.Sensor
import android.hardware.SensorManager
import android.os.Build
import androidx.annotation.StringRes
import com.harrikirik.rescheck.core.R
import com.harrikirik.rescheck.model.SpecCategoryType
import com.harrikirik.rescheck.model.SpecEntry
import com.harrikirik.rescheck.model.SpecVisualKind
import java.util.Locale

/**
 * Collects zero-permission hardware and composite sensor inventory across all Android platforms.
 * Only queries [SensorManager.getSensorList], [SensorManager.getDefaultSensor], and
 * [PackageManager.hasSystemFeature] without registering any live sensor listener.
 */
object SensorSpecCollector {

    const val MAX_HARDWARE_SENSOR_CHIPS = 24
    private const val DEVICE_PRIVATE_SENSOR_BASE = Sensor.TYPE_DEVICE_PRIVATE_BASE

    private val WAKEUP_SUFFIX_REGEX = Regex(
        """(?i)(?:\s*\((?:non-?)?wake[\s-]?up\)|(?:\s+-\s*|\s+|-\s*)(?:non-?)?wake[\s-]?up)\s*$""",
    )

    enum class StandardSensorKind(@param:StringRes val labelRes: Int) {
        ACCELEROMETER(R.string.sensor_accelerometer),
        GYROSCOPE(R.string.wear_sensor_gyroscope),
        MAGNETOMETER(R.string.wear_sensor_compass),
        PROXIMITY(R.string.sensor_proximity),
        AMBIENT_LIGHT(R.string.wear_sensor_ambient_light),
        BAROMETER(R.string.wear_sensor_barometer),
        STEP_COUNTER(R.string.wear_sensor_step_counter),
        STEP_DETECTOR(R.string.sensor_step_detector),
        ROTATION_VECTOR(R.string.sensor_rotation_vector),
        GRAVITY(R.string.sensor_gravity),
        LINEAR_ACCELERATION(R.string.sensor_linear_acceleration),
        HINGE_ANGLE(R.string.sensor_hinge_angle),
        HEAD_TRACKER(R.string.sensor_head_tracker),
        AMBIENT_TEMPERATURE(R.string.sensor_ambient_temperature),
        RELATIVE_HUMIDITY(R.string.sensor_relative_humidity),
        HEART_RATE(R.string.wear_sensor_heart_rate),
        OFF_BODY_DETECT(R.string.wear_sensor_off_body),
    }

    data class RawHardwareSensor(val type: Int, val name: String, val vendor: String = "", val isWakeUp: Boolean = false)

    data class RawSensorSnapshot(
        val detectedCapabilities: List<StandardSensorKind> = emptyList(),
        val hardwareSensors: List<RawHardwareSensor> = emptyList(),
        val totalSensorCount: Int = 0,
        val wakeUpSensorCount: Int = 0,
    )

    fun collect(context: Context): List<SpecEntry> = buildEntries(context, probe(context))

    fun probe(context: Context): RawSensorSnapshot {
        val pm = context.packageManager
        val sm = context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
        val allSensors = runCatching { sm?.getSensorList(Sensor.TYPE_ALL).orEmpty() }.getOrDefault(emptyList())
        val presentTypes = allSensors.map { it.type }.toSet()

        val capabilities = detectCapabilities(sm, pm, presentTypes)
        val hardwareSensors = allSensors.map { sensor ->
            RawHardwareSensor(
                type = sensor.type,
                name = sensor.name.orEmpty(),
                vendor = sensor.vendor.orEmpty(),
                isWakeUp = sensor.isWakeUpSensor,
            )
        }
        return RawSensorSnapshot(
            detectedCapabilities = capabilities,
            hardwareSensors = hardwareSensors,
            totalSensorCount = allSensors.size,
            wakeUpSensorCount = allSensors.count { it.isWakeUpSensor },
        )
    }

    fun buildEntries(context: Context, snapshot: RawSensorSnapshot): List<SpecEntry> {
        if (snapshot.totalSensorCount <= 0 && snapshot.detectedCapabilities.isEmpty()) {
            return emptyList()
        }
        val section = context.getString(R.string.text_sensors_section)
        val entries = ArrayList<SpecEntry>(2)

        if (snapshot.detectedCapabilities.isNotEmpty()) {
            val labels = snapshot.detectedCapabilities.map { context.getString(it.labelRes) }
            entries.add(
                SpecEntry(
                    id = "hw_sensors_summary",
                    categoryType = SpecCategoryType.HARDWARE,
                    sectionTitle = section,
                    key = context.getString(R.string.text_sensors_summary),
                    value = labels.joinToString(", "),
                    description = context.getString(R.string.desc_sensors_summary),
                    apiReference = "SensorManager.getSensorList(Sensor.TYPE_ALL) · PackageManager.FEATURE_SENSOR_*",
                    visualKind = SpecVisualKind.CHIP_LIST,
                    chipValues = labels,
                    relatedIds = listOf("hw_sensors_count", "hw_soc_model"),
                ),
            )
        }

        if (snapshot.totalSensorCount > 0) {
            val countText = context.resources.getQuantityString(
                R.plurals.sensors_count_label,
                snapshot.totalSensorCount,
                snapshot.totalSensorCount,
            )
            val value = if (snapshot.wakeUpSensorCount > 0) {
                val wakeUpText = context.resources.getQuantityString(
                    R.plurals.sensors_wakeup_suffix,
                    snapshot.wakeUpSensorCount,
                    snapshot.wakeUpSensorCount,
                )
                "$countText · $wakeUpText"
            } else {
                countText
            }
            val hardwareChips = formatHardwareSensorChips(snapshot.hardwareSensors)
            entries.add(
                SpecEntry(
                    id = "hw_sensors_count",
                    categoryType = SpecCategoryType.HARDWARE,
                    sectionTitle = section,
                    key = context.getString(R.string.text_sensors_count),
                    value = value,
                    description = context.getString(R.string.desc_sensors_count),
                    apiReference = "SensorManager.getSensorList(Sensor.TYPE_ALL)",
                    developerTip = context.getString(R.string.tip_sensors_count),
                    visualKind = if (hardwareChips.isNotEmpty()) SpecVisualKind.CHIP_LIST else SpecVisualKind.NONE,
                    chipValues = hardwareChips,
                    relatedIds = listOf("hw_sensors_summary", "hw_soc_model"),
                ),
            )
        }

        return entries
    }

    /**
     * Filters out vendor-private sensor types and deduplicates wake-up / non-wake-up variants
     * of the same physical/standard sensor so detail chips stay concise and readable.
     */
    fun formatHardwareSensorChips(
        sensors: List<RawHardwareSensor>,
        maxChips: Int = MAX_HARDWARE_SENSOR_CHIPS,
    ): List<String> {
        if (sensors.isEmpty() || maxChips <= 0) return emptyList()
        val ordered = sensors
            .filter { it.type in 1 until DEVICE_PRIVATE_SENSOR_BASE && it.name.isNotBlank() }
            .sortedBy { if (it.isWakeUp) 1 else 0 }

        val seenKeys = LinkedHashSet<String>()
        val chips = ArrayList<String>()
        for (sensor in ordered) {
            if (chips.size >= maxChips) break
            val cleanName = stripWakeUpSuffix(sensor.name)
            if (cleanName.isEmpty()) continue
            val cleanVendor = sensor.vendor.trim()
            val dedupKey = "${sensor.type}:${cleanName.lowercase(Locale.ROOT)}:${cleanVendor.lowercase(Locale.ROOT)}"
            if (!seenKeys.add(dedupKey)) continue

            val formatted = if (cleanVendor.isNotEmpty() && !cleanName.contains(cleanVendor, ignoreCase = true)) {
                "$cleanName · $cleanVendor"
            } else {
                cleanName
            }
            chips.add(formatted)
        }
        return chips
    }

    internal fun hasSensorOrFeature(
        sm: SensorManager?,
        pm: PackageManager,
        sensorType: Int,
        featureName: String,
    ): Boolean = hasSensor(sm, sensorType) || hasFeature(pm, featureName)

    internal fun hasSensor(sm: SensorManager?, sensorType: Int): Boolean =
        runCatching { sm?.getDefaultSensor(sensorType) != null }.getOrDefault(false)

    internal fun countTotalSensors(context: Context): Int = runCatching {
        val sm = context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
        sm?.getSensorList(Sensor.TYPE_ALL)?.size ?: 0
    }.getOrDefault(0)

    private fun detectCapabilities(
        sm: SensorManager?,
        pm: PackageManager,
        presentTypes: Set<Int>,
    ): List<StandardSensorKind> = buildList {
        addCoreMotionAndPositionCapabilities(sm, pm, presentTypes)
        addEnvironmentAndExtendedCapabilities(sm, pm, presentTypes)
    }

    private fun MutableList<StandardSensorKind>.addCoreMotionAndPositionCapabilities(
        sm: SensorManager?,
        pm: PackageManager,
        presentTypes: Set<Int>,
    ) {
        if (hasTypeOrFeature(sm, pm, presentTypes, Sensor.TYPE_ACCELEROMETER, PackageManager.FEATURE_SENSOR_ACCELEROMETER)) {
            add(StandardSensorKind.ACCELEROMETER)
        }
        if (hasTypeOrFeature(sm, pm, presentTypes, Sensor.TYPE_GYROSCOPE, PackageManager.FEATURE_SENSOR_GYROSCOPE)) {
            add(StandardSensorKind.GYROSCOPE)
        }
        if (hasTypeOrFeature(sm, pm, presentTypes, Sensor.TYPE_MAGNETIC_FIELD, PackageManager.FEATURE_SENSOR_COMPASS)) {
            add(StandardSensorKind.MAGNETOMETER)
        }
        if (hasTypeOrFeature(sm, pm, presentTypes, Sensor.TYPE_PROXIMITY, PackageManager.FEATURE_SENSOR_PROXIMITY)) {
            add(StandardSensorKind.PROXIMITY)
        }
        if (hasTypeOrFeature(sm, pm, presentTypes, Sensor.TYPE_LIGHT, PackageManager.FEATURE_SENSOR_LIGHT)) {
            add(StandardSensorKind.AMBIENT_LIGHT)
        }
        if (hasTypeOrFeature(sm, pm, presentTypes, Sensor.TYPE_PRESSURE, PackageManager.FEATURE_SENSOR_BAROMETER)) {
            add(StandardSensorKind.BAROMETER)
        }
        if (hasTypeOrFeature(sm, pm, presentTypes, Sensor.TYPE_STEP_COUNTER, PackageManager.FEATURE_SENSOR_STEP_COUNTER)) {
            add(StandardSensorKind.STEP_COUNTER)
        }
        if (hasTypeOrFeature(sm, pm, presentTypes, Sensor.TYPE_STEP_DETECTOR, PackageManager.FEATURE_SENSOR_STEP_DETECTOR)) {
            add(StandardSensorKind.STEP_DETECTOR)
        }
        if (hasType(sm, presentTypes, Sensor.TYPE_ROTATION_VECTOR) ||
            hasType(sm, presentTypes, Sensor.TYPE_GAME_ROTATION_VECTOR)
        ) {
            add(StandardSensorKind.ROTATION_VECTOR)
        }
        if (hasType(sm, presentTypes, Sensor.TYPE_GRAVITY)) {
            add(StandardSensorKind.GRAVITY)
        }
        if (hasType(sm, presentTypes, Sensor.TYPE_LINEAR_ACCELERATION)) {
            add(StandardSensorKind.LINEAR_ACCELERATION)
        }
    }

    private fun MutableList<StandardSensorKind>.addEnvironmentAndExtendedCapabilities(
        sm: SensorManager?,
        pm: PackageManager,
        presentTypes: Set<Int>,
    ) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R &&
            (hasType(sm, presentTypes, Sensor.TYPE_HINGE_ANGLE) || hasFeature(pm, PackageManager.FEATURE_SENSOR_HINGE_ANGLE))
        ) {
            add(StandardSensorKind.HINGE_ANGLE)
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            hasType(sm, presentTypes, Sensor.TYPE_HEAD_TRACKER)
        ) {
            add(StandardSensorKind.HEAD_TRACKER)
        }
        if (hasTypeOrFeature(
                sm,
                pm,
                presentTypes,
                Sensor.TYPE_AMBIENT_TEMPERATURE,
                PackageManager.FEATURE_SENSOR_AMBIENT_TEMPERATURE,
            )
        ) {
            add(StandardSensorKind.AMBIENT_TEMPERATURE)
        }
        if (hasTypeOrFeature(
                sm,
                pm,
                presentTypes,
                Sensor.TYPE_RELATIVE_HUMIDITY,
                PackageManager.FEATURE_SENSOR_RELATIVE_HUMIDITY,
            )
        ) {
            add(StandardSensorKind.RELATIVE_HUMIDITY)
        }
        if (hasTypeOrFeature(sm, pm, presentTypes, Sensor.TYPE_HEART_RATE, PackageManager.FEATURE_SENSOR_HEART_RATE)) {
            add(StandardSensorKind.HEART_RATE)
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
            hasType(sm, presentTypes, Sensor.TYPE_LOW_LATENCY_OFFBODY_DETECT)
        ) {
            add(StandardSensorKind.OFF_BODY_DETECT)
        }
    }

    private fun hasTypeOrFeature(
        sm: SensorManager?,
        pm: PackageManager,
        presentTypes: Set<Int>,
        sensorType: Int,
        featureName: String,
    ): Boolean = hasType(sm, presentTypes, sensorType) || hasFeature(pm, featureName)

    private fun hasType(sm: SensorManager?, presentTypes: Set<Int>, sensorType: Int): Boolean =
        sensorType in presentTypes || hasSensor(sm, sensorType)

    private fun hasFeature(pm: PackageManager, featureName: String): Boolean =
        runCatching { pm.hasSystemFeature(featureName) }.getOrDefault(false)

    private fun stripWakeUpSuffix(rawName: String): String =
        WAKEUP_SUFFIX_REGEX.replace(rawName.trim(), "").trim()
}
