package com.harrikirik.rescheck.util

import android.content.Context
import android.content.pm.PackageManager
import android.hardware.Sensor
import android.hardware.SensorManager
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.os.Build
import android.view.InputDevice
import android.view.MotionEvent
import com.harrikirik.rescheck.core.R
import com.harrikirik.rescheck.model.LiveEnvironmentSnapshot
import com.harrikirik.rescheck.model.SpecCategoryType
import com.harrikirik.rescheck.model.SpecEntry
import com.harrikirik.rescheck.model.SpecVisualKind

/**
 * Collects Wear OS screen, input, hardware feature, and sensor availability specs.
 * Returns an empty list on non-watch devices so phones, tablets, TVs, desktops, and XR headsets
 * stay uncluttered. All hardware and sensor checks query capability/presence only with zero
 * runtime permissions.
 */
object WearSpecCollector {

    const val WEAR_LARGE_SCREEN_BREAKPOINT_DP = 225

    private val WEAR_EXCLUDED_SPEC_IDS = setOf(
        "screen_foldable_posture",
        "screen_window_size_class",
    )

    private const val VIDEO_SPEC_ID_PREFIX = "video_"
    private const val CAMERA_SPEC_ID_PREFIX = "camera_"

    fun filterForWear(entries: List<SpecEntry>): List<SpecEntry> = entries.filterNot {
        it.id in WEAR_EXCLUDED_SPEC_IDS ||
            it.id.startsWith(VIDEO_SPEC_ID_PREFIX) ||
            it.id.startsWith(CAMERA_SPEC_ID_PREFIX)
    }

    data class WearCapabilities(
        val isRound: Boolean,
        val screenWidthDp: Int,
        val hasRotaryInput: Boolean,
        val hardwareFeatures: List<String>,
        val sensors: List<String>,
        val totalSensorCount: Int,
    )

    fun isWatchDevice(context: Context): Boolean =
        runCatching { context.packageManager.hasSystemFeature(PackageManager.FEATURE_WATCH) }.getOrDefault(false)

    fun isLargeWatchScreen(widthDp: Int): Boolean = widthDp >= WEAR_LARGE_SCREEN_BREAKPOINT_DP

    fun collect(context: Context, snapshot: LiveEnvironmentSnapshot): List<SpecEntry> {
        if (!isWatchDevice(context)) return emptyList()
        val conf = context.resources.configuration
        val widthDp = if (snapshot.windowWidthDp > 0) snapshot.windowWidthDp else conf.screenWidthDp
        val capabilities = WearCapabilities(
            isRound = conf.isScreenRound,
            screenWidthDp = widthDp,
            hasRotaryInput = detectRotaryInput(),
            hardwareFeatures = collectHardwareFeatures(context),
            sensors = collectSensorSummary(context),
            totalSensorCount = countTotalSensors(context),
        )
        return buildEntries(context, capabilities)
    }

    internal fun buildEntries(context: Context, capabilities: WearCapabilities): List<SpecEntry> {
        val screenSection = context.getString(R.string.text_device_screen)
        val wearSection = context.getString(R.string.text_wear_hardware_sensors)
        val entries = ArrayList<SpecEntry>()

        addWearScreenEntries(context, screenSection, capabilities, entries)
        addWearHardwareEntries(context, wearSection, capabilities, entries)
        return entries
    }

    private fun addWearScreenEntries(
        context: Context,
        section: String,
        capabilities: WearCapabilities,
        entries: MutableList<SpecEntry>,
    ) {
        entries.add(
            SpecEntry(
                id = "wear_screen_shape",
                categoryType = SpecCategoryType.SCREEN,
                sectionTitle = section,
                key = context.getString(R.string.text_wear_screen_shape),
                value = context.getString(
                    if (capabilities.isRound) R.string.wear_shape_round else R.string.wear_shape_square,
                ),
                description = context.getString(R.string.desc_wear_screen_shape),
                apiReference = "Configuration.isScreenRound",
                relatedIds = listOf("wear_size_tier", "screen_logical_size_dp"),
            ),
        )

        val isLarge = isLargeWatchScreen(capabilities.screenWidthDp)
        entries.add(
            SpecEntry(
                id = "wear_size_tier",
                categoryType = SpecCategoryType.SCREEN,
                sectionTitle = section,
                key = context.getString(R.string.text_wear_size_tier),
                value = context.getString(
                    if (isLarge) R.string.wear_size_tier_large else R.string.wear_size_tier_small,
                    capabilities.screenWidthDp,
                ),
                description = context.getString(R.string.desc_wear_size_tier),
                apiReference = "LocalConfiguration.current.screenWidthDp >= $WEAR_LARGE_SCREEN_BREAKPOINT_DP",
                developerTip = context.getString(
                    if (isLarge) R.string.tip_wear_size_large else R.string.tip_wear_size_small,
                ),
                relatedIds = listOf("wear_screen_shape", "screen_logical_size_dp", "screen_smallest_width_dp"),
            ),
        )

        entries.add(
            SpecEntry(
                id = "wear_rotary_input",
                categoryType = SpecCategoryType.SCREEN,
                sectionTitle = section,
                key = context.getString(R.string.text_wear_rotary_input),
                value = context.getString(
                    if (capabilities.hasRotaryInput) R.string.text_yes else R.string.text_no,
                ),
                description = context.getString(R.string.desc_wear_rotary_input),
                apiReference = "InputDevice.SOURCE_ROTARY_ENCODER · MotionEvent.AXIS_SCROLL",
                relatedIds = listOf("screen_touch_type", "wear_hardware_features"),
            ),
        )
    }

    private fun addWearHardwareEntries(
        context: Context,
        section: String,
        capabilities: WearCapabilities,
        entries: MutableList<SpecEntry>,
    ) {
        val noneLabel = context.getString(R.string.text_not_supported)
        entries.add(
            SpecEntry(
                id = "wear_hardware_features",
                categoryType = SpecCategoryType.HARDWARE,
                sectionTitle = section,
                key = context.getString(R.string.text_wear_hardware_features),
                value = capabilities.hardwareFeatures.takeIf { it.isNotEmpty() }?.joinToString(", ") ?: noneLabel,
                description = context.getString(R.string.desc_wear_hardware_features),
                apiReference = "PackageManager.hasSystemFeature() · AudioManager.getDevices()",
                visualKind = if (capabilities.hardwareFeatures.isNotEmpty()) {
                    SpecVisualKind.CHIP_LIST
                } else {
                    SpecVisualKind.NONE
                },
                chipValues = capabilities.hardwareFeatures,
                relatedIds = listOf("wear_sensors_summary", "wear_rotary_input"),
            ),
        )

        entries.add(
            SpecEntry(
                id = "wear_sensors_summary",
                categoryType = SpecCategoryType.HARDWARE,
                sectionTitle = section,
                key = context.getString(R.string.text_wear_sensors_summary),
                value = capabilities.sensors.takeIf { it.isNotEmpty() }?.joinToString(", ") ?: noneLabel,
                description = context.getString(R.string.desc_wear_sensors_summary),
                apiReference = "SensorManager.getDefaultSensor() · PackageManager.FEATURE_SENSOR_*",
                visualKind = if (capabilities.sensors.isNotEmpty()) {
                    SpecVisualKind.CHIP_LIST
                } else {
                    SpecVisualKind.NONE
                },
                chipValues = capabilities.sensors,
                relatedIds = listOf("wear_sensor_count", "wear_hardware_features"),
            ),
        )

        if (capabilities.totalSensorCount > 0) {
            entries.add(
                SpecEntry(
                    id = "wear_sensor_count",
                    categoryType = SpecCategoryType.HARDWARE,
                    sectionTitle = section,
                    key = context.getString(R.string.text_wear_sensor_count),
                    value = context.getString(R.string.text_wear_x_sensors, capabilities.totalSensorCount),
                    description = context.getString(R.string.desc_wear_sensor_count),
                    apiReference = "SensorManager.getSensorList(Sensor.TYPE_ALL).size",
                    relatedIds = listOf("wear_sensors_summary"),
                ),
            )
        }
    }

    private fun detectRotaryInput(): Boolean = runCatching {
        InputDevice.getDeviceIds().any { id ->
            val device = InputDevice.getDevice(id) ?: return@any false
            val supportsRotary = device.supportsSource(InputDevice.SOURCE_ROTARY_ENCODER)
            val hasScrollRange = device.getMotionRange(
                MotionEvent.AXIS_SCROLL,
                InputDevice.SOURCE_ROTARY_ENCODER,
            ) != null
            supportsRotary || hasScrollRange
        }
    }.getOrDefault(false)

    private fun collectHardwareFeatures(context: Context): List<String> {
        val pm = context.packageManager
        val hasSpeaker = hasBuiltInSpeaker(context, pm)
        return buildList {
            if (hasSpeaker) add(context.getString(R.string.wear_hw_speaker))
            if (pm.hasSystemFeature(PackageManager.FEATURE_MICROPHONE)) {
                add(context.getString(R.string.wear_hw_microphone))
            }
            if (pm.hasSystemFeature(PackageManager.FEATURE_NFC)) {
                add(context.getString(R.string.wear_hw_nfc))
            }
            val hasTelephony = pm.hasSystemFeature(PackageManager.FEATURE_TELEPHONY)
            val hasEsim = Build.VERSION.SDK_INT >= Build.VERSION_CODES.P &&
                pm.hasSystemFeature(PackageManager.FEATURE_TELEPHONY_EUICC)
            if (hasTelephony || hasEsim) {
                add(context.getString(if (hasEsim) R.string.wear_hw_lte_esim else R.string.wear_hw_cellular))
            }
            if (pm.hasSystemFeature(PackageManager.FEATURE_WIFI)) {
                add(context.getString(R.string.wear_hw_wifi))
            }
            if (pm.hasSystemFeature(PackageManager.FEATURE_BLUETOOTH_LE)) {
                add(context.getString(R.string.wear_hw_ble))
            }
            if (pm.hasSystemFeature(PackageManager.FEATURE_LOCATION_GPS)) {
                add(context.getString(R.string.wear_hw_gps))
            }
        }
    }

    private fun hasBuiltInSpeaker(context: Context, pm: PackageManager): Boolean {
        val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
        val hasBuiltInOutput = runCatching {
            audioManager?.getDevices(AudioManager.GET_DEVICES_OUTPUTS)
                ?.any { it.type == AudioDeviceInfo.TYPE_BUILTIN_SPEAKER }
        }.getOrNull()
        return hasBuiltInOutput ?: pm.hasSystemFeature(PackageManager.FEATURE_AUDIO_OUTPUT)
    }

    private fun collectSensorSummary(context: Context): List<String> {
        val pm = context.packageManager
        val sm = context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
        return buildList {
            if (hasSensorOrFeature(sm, pm, Sensor.TYPE_HEART_RATE, PackageManager.FEATURE_SENSOR_HEART_RATE)) {
                add(context.getString(R.string.wear_sensor_heart_rate))
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
                hasSensor(sm, Sensor.TYPE_LOW_LATENCY_OFFBODY_DETECT)
            ) {
                add(context.getString(R.string.wear_sensor_off_body))
            }
            if (hasSensorOrFeature(sm, pm, Sensor.TYPE_PRESSURE, PackageManager.FEATURE_SENSOR_BAROMETER)) {
                add(context.getString(R.string.wear_sensor_barometer))
            }
            if (hasSensorOrFeature(sm, pm, Sensor.TYPE_STEP_COUNTER, PackageManager.FEATURE_SENSOR_STEP_COUNTER)) {
                add(context.getString(R.string.wear_sensor_step_counter))
            }
            if (hasSensorOrFeature(sm, pm, Sensor.TYPE_MAGNETIC_FIELD, PackageManager.FEATURE_SENSOR_COMPASS)) {
                add(context.getString(R.string.wear_sensor_compass))
            }
            if (hasSensorOrFeature(sm, pm, Sensor.TYPE_GYROSCOPE, PackageManager.FEATURE_SENSOR_GYROSCOPE)) {
                add(context.getString(R.string.wear_sensor_gyroscope))
            }
            if (hasSensorOrFeature(sm, pm, Sensor.TYPE_LIGHT, PackageManager.FEATURE_SENSOR_LIGHT)) {
                add(context.getString(R.string.wear_sensor_ambient_light))
            }
        }
    }

    private fun hasSensorOrFeature(
        sm: SensorManager?,
        pm: PackageManager,
        sensorType: Int,
        featureName: String,
    ): Boolean = hasSensor(sm, sensorType) || runCatching { pm.hasSystemFeature(featureName) }.getOrDefault(false)

    private fun hasSensor(sm: SensorManager?, sensorType: Int): Boolean =
        runCatching { sm?.getDefaultSensor(sensorType) != null }.getOrDefault(false)

    private fun countTotalSensors(context: Context): Int = runCatching {
        val sm = context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
        sm?.getSensorList(Sensor.TYPE_ALL)?.size ?: 0
    }.getOrDefault(0)
}
