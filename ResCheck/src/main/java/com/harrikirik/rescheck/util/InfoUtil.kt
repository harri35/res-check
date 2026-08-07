package com.harrikirik.rescheck.util

import android.app.ActivityManager
import android.content.Context
import android.content.res.Configuration
import android.hardware.display.DisplayManager
import android.os.Build
import android.os.SystemClock
import android.text.TextUtils
import android.util.DisplayMetrics
import android.view.Display
import android.view.View
import android.view.WindowManager
import com.harrikirik.rescheck.R
import com.harrikirik.rescheck.dto.BaseInfoObject
import com.harrikirik.rescheck.dto.CategorisedInfoItem
import com.harrikirik.rescheck.dto.InfoCategory
import com.harrikirik.rescheck.dto.InfoDensityItem
import com.harrikirik.rescheck.dto.InfoImageItem
import com.harrikirik.rescheck.dto.InfoItem
import timber.log.Timber
import java.util.ArrayList
import java.util.Locale
import java.util.concurrent.TimeUnit
import kotlin.math.pow
import kotlin.math.sqrt

/**
 * Util class to get the actual device info
 * Harri Kirik, harri35@gmail.com
 */
@Suppress("MagicNumber", "TooManyFunctions")
object InfoUtil {
    private val LOW_RAM_DEVICE_YES = R.string.text_low_ram_device_yes
    private val LOW_RAM_DEVICE_NO = R.string.text_low_ram_device_no

    @JvmStatic
    fun getFullInfo(context: Context): ArrayList<BaseInfoObject> {
        val items = ArrayList<BaseInfoObject>()

        try {
            items.addAll(getGeneralDeviceInfo(context))
        } catch (e: Exception) {
            Timber.e(e, "getFullInfo -> getGeneralDeviceInfo")
        }

        try {
            val dm = context.getSystemService(Context.DISPLAY_SERVICE) as? DisplayManager
            val displays = dm?.displays ?: emptyArray()
            for (display in displays) {
                items.addAll(getDisplayInfo(context, display))
                items.addAll(getAdvancedDisplayInfo(context, display))
            }
        } catch (e: Exception) {
            Timber.e(e, "getFullInfo -> getDisplayInfo/getAdvancedDisplayInfo")
        }

        try {
            items.addAll(getScreenInfo(context))
        } catch (e: Exception) {
            Timber.e(e, "getFullInfo -> getScreenInfo")
        }

        try {
            items.addAll(getMemoryInfo(context))
        } catch (e: Exception) {
            Timber.e(e, "getFullInfo -> getMemoryInfo")
        }

        try {
            items.addAll(getABIInfo(context))
        } catch (e: Exception) {
            Timber.e(e, "getFullInfo -> getABIInfo")
        }

        try {
            items.addAll(getGraphicsInfo(context))
        } catch (e: Exception) {
            Timber.e(e, "getFullInfo -> getGraphicsInfo")
        }

        return items
    }

    @Suppress("LongMethod", "CyclomaticComplexMethod")
    private fun getGeneralDeviceInfo(context: Context): ArrayList<BaseInfoObject> {
        val items = ArrayList<BaseInfoObject>()
        val cat = InfoCategory(context.getString(R.string.text_device_general_info))
        addItem(items, context.getString(R.string.text_model), Build.MODEL, cat)
        addItem(items, context.getString(R.string.text_build_version), getBuildVersionName(), cat)
        addItem(items, context.getString(R.string.text_api_level), getAndroidVersionName(context), cat)
        addItem(items, context.getString(R.string.text_manufacturer), Build.MANUFACTURER, cat)
        addItem(items, context.getString(R.string.text_device), Build.DEVICE, cat)
        addItem(items, context.getString(R.string.text_product), Build.PRODUCT, cat)
        if (Build.SERIAL != null && Build.SERIAL != "unknown") {
            addItem(items, context.getString(R.string.text_serial), Build.SERIAL, cat)
        }
        addItem(items, context.getString(R.string.text_build_tags), Build.TAGS, cat)

        addItem(items, context.getString(R.string.text_security_patch), Build.VERSION.SECURITY_PATCH, cat)
        addItem(items, context.getString(R.string.text_hardware), Build.HARDWARE, cat)
        addItem(items, context.getString(R.string.text_bootloader), Build.BOOTLOADER, cat)

        val radioVersion = Build.getRadioVersion()
        val isRadioPlaceholder = radioVersion.isNullOrBlank()
        addItem(
            items,
            context.getString(R.string.text_radio_version),
            if (isRadioPlaceholder) context.getString(R.string.text_n_a) else radioVersion,
            cat,
            isRadioPlaceholder
        )

        addItem(items, context.getString(R.string.text_kernel_version), System.getProperty("os.version"), cat)
        addItem(items, context.getString(R.string.text_uptime), getSystemUptime(), cat)
        addItem(items, context.getString(R.string.text_java_vm), System.getProperty("java.vm.version"), cat)

        return items
    }

    private fun getABIInfo(context: Context): ArrayList<BaseInfoObject> {
        val items = ArrayList<BaseInfoObject>()
        val cat = InfoCategory(context.getString(R.string.text_application_binary_interface))
        addItem(items, context.getString(R.string.text_supported_abis), Build.SUPPORTED_ABIS.contentToString(), cat)
        return items
    }

    private fun getGraphicsInfo(context: Context): ArrayList<BaseInfoObject> {
        val items = ArrayList<BaseInfoObject>()
        val cat = InfoCategory(context.getString(R.string.text_graphics))
        val am = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
        if (am != null) {
            val info = am.deviceConfigurationInfo
            addItem(items, context.getString(R.string.text_openg_gl_version), context.getString(R.string.text_opengl_es, info.glEsVersion), cat)
        }
        return items
    }

    private fun getBuildVersionName(): String = if (TextUtils.equals(Build.VERSION.CODENAME, "REL")) Build.VERSION.RELEASE else Build.VERSION.CODENAME

    @Suppress("CyclomaticComplexMethod", "LongMethod")
    private fun getAndroidVersionName(context: Context): String {
        val versionInt = Build.VERSION.SDK_INT
        var versionName: String? = null
        when (versionInt) {
            Build.VERSION_CODES.BASE -> versionName = "BASE"
            Build.VERSION_CODES.BASE_1_1 -> versionName = "BASE 1.1"
            Build.VERSION_CODES.CUPCAKE -> versionName = "CUPCAKE"
            Build.VERSION_CODES.DONUT -> versionName = "DONUT"
            Build.VERSION_CODES.ECLAIR -> versionName = "ECLAIR"
            Build.VERSION_CODES.ECLAIR_0_1 -> versionName = "ECLAIR 0.1"
            Build.VERSION_CODES.ECLAIR_MR1 -> versionName = "ECLAIR MR1"
            Build.VERSION_CODES.FROYO -> versionName = "FROYO"
            Build.VERSION_CODES.GINGERBREAD -> versionName = "GINGERBREAD"
            Build.VERSION_CODES.GINGERBREAD_MR1 -> versionName = "GINGERBREAD MR1"
            Build.VERSION_CODES.HONEYCOMB -> versionName = "HONEYCOMB"
            Build.VERSION_CODES.HONEYCOMB_MR1 -> versionName = "HONEYCOMB MR1"
            Build.VERSION_CODES.HONEYCOMB_MR2 -> versionName = "HONEYCOMB MR2"
            Build.VERSION_CODES.ICE_CREAM_SANDWICH -> versionName = "ICE CREAM SANDWICH"
            Build.VERSION_CODES.ICE_CREAM_SANDWICH_MR1 -> versionName = "ICE CREAM SANDWICH MR1"
            Build.VERSION_CODES.JELLY_BEAN -> versionName = "JELLY BEAN"
            Build.VERSION_CODES.JELLY_BEAN_MR1 -> versionName = "JELLY BEAN MR1"
            Build.VERSION_CODES.JELLY_BEAN_MR2 -> versionName = "JELLY BEAN MR2"
            Build.VERSION_CODES.KITKAT -> versionName = "KITKAT"
            Build.VERSION_CODES.LOLLIPOP -> versionName = "LOLLIPOP"
            Build.VERSION_CODES.LOLLIPOP_MR1 -> versionName = "LOLLIPOP MR1"
            Build.VERSION_CODES.M -> versionName = "MARSHMALLOW"
            Build.VERSION_CODES.N -> versionName = "NOUGAT"
            Build.VERSION_CODES.N_MR1 -> versionName = "NOUGAT MR1"
            Build.VERSION_CODES.O -> versionName = "OREO"
            Build.VERSION_CODES.O_MR1 -> versionName = "OREO MR1"
            Build.VERSION_CODES.P -> versionName = "PIE"
            Build.VERSION_CODES.Q -> versionName = "ANDROID 10"
            Build.VERSION_CODES.R -> versionName = "ANDROID 11"
            Build.VERSION_CODES.S -> versionName = "ANDROID 12"
            Build.VERSION_CODES.S_V2 -> versionName = "ANDROID 12L"
            Build.VERSION_CODES.TIRAMISU -> versionName = "ANDROID 13"
            Build.VERSION_CODES.UPSIDE_DOWN_CAKE -> versionName = "ANDROID 14"
            35 -> versionName = "ANDROID 15" // Build.VERSION_CODES.VANILLA_ICE_CREAM
            Build.VERSION_CODES.CUR_DEVELOPMENT -> versionName = "DEVELOPMENT"
        }
        return if (!versionName.isNullOrEmpty()) {
            context.getString(R.string.text_api_level_x_y, versionInt.toString(), versionName)
        } else {
            versionInt.toString()
        }
    }

    @Suppress("LongMethod", "CyclomaticComplexMethod")
    private fun getDisplayInfo(context: Context, display: Display): ArrayList<BaseInfoObject> {
        val metrics = DisplayMetrics()
        display.getMetrics(metrics)

        val items = ArrayList<BaseInfoObject>()

        val displayLabel = if (display.displayId == Display.DEFAULT_DISPLAY) {
            context.getString(R.string.text_device_display)
        } else {
            context.getString(R.string.text_display_x, display.displayId)
        }

        val cat = InfoCategory(displayLabel)
        addItem(items, context.getString(R.string.text_display_id), display.displayId.toString(), cat)
        addItem(items, context.getString(R.string.text_display_name), display.name, cat)
        val displayType = getDisplayType(context, display)
        val displayTypeUnknown = context.getString(R.string.text_display_type_unknown)
        addItem(items, context.getString(R.string.text_display_type), displayType, cat, displayType == displayTypeUnknown)

        addItem(
            items,
            context.getString(R.string.text_display_resolution_px),
            context.getString(R.string.text_x_pixels, "${metrics.widthPixels}x${metrics.heightPixels}"),
            cat
        )

        val orientationUnknown = context.getString(R.string.text_orientation_unknown)
        var orientation = orientationUnknown
        when (context.resources.configuration.orientation) {
            Configuration.ORIENTATION_LANDSCAPE -> orientation = context.getString(R.string.text_orientation_landscape)
            Configuration.ORIENTATION_PORTRAIT -> orientation = context.getString(R.string.text_orientation_portrait)
            Configuration.ORIENTATION_SQUARE -> orientation = context.getString(R.string.text_orientation_square)
            else -> {}
        }
        addItem(items, context.getString(R.string.text_display_orientation), orientation, cat, orientation == orientationUnknown)

        return items
    }

    @Suppress("NestedBlockDepth", "LongMethod")
    private fun getAdvancedDisplayInfo(context: Context, display: Display): ArrayList<BaseInfoObject> {
        val items = ArrayList<BaseInfoObject>()
        val cat = InfoCategory(
            if (display.displayId == Display.DEFAULT_DISPLAY) {
                context.getString(R.string.text_device_display)
            } else {
                context.getString(
                    R.string.text_display_x,
                    display.displayId
                )
            }
        )

        addItem(
            items,
            context.getString(R.string.text_refresh_rate),
            context.getString(R.string.text_x_hz, String.format(Locale.ROOT, "%.2f", display.refreshRate)),
            cat
        )
        val modes = display.supportedModes
        val modesStr =
            modes.joinToString(", ") { "${it.physicalWidth}x${it.physicalHeight} @ ${String.format(Locale.ROOT, "%.2f", it.refreshRate)}Hz" }
        addItem(items, context.getString(R.string.text_supported_modes), modesStr, cat)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            val hdr = display.hdrCapabilities
            if (hdr != null) {
                val types = ArrayList<String>()
                hdr.supportedHdrTypes.forEach {
                    when (it) {
                        Display.HdrCapabilities.HDR_TYPE_DOLBY_VISION -> types.add("Dolby Vision")
                        Display.HdrCapabilities.HDR_TYPE_HDR10 -> types.add("HDR10")
                        Display.HdrCapabilities.HDR_TYPE_HDR10_PLUS -> types.add("HDR10+")
                        Display.HdrCapabilities.HDR_TYPE_HLG -> types.add("HLG")
                    }
                }
                addItem(
                    items,
                    context.getString(R.string.text_hdr_support),
                    if (types.isEmpty()) context.getString(R.string.text_no) else types.joinToString(", "),
                    cat
                )
            }
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            addItem(
                items,
                context.getString(R.string.text_wide_color_gamut),
                if (display.isWideColorGamut) context.getString(R.string.text_yes) else context.getString(R.string.text_no),
                cat
            )
        }

        val metrics = DisplayMetrics()
        display.getRealMetrics(metrics)
        val xInches = metrics.widthPixels.toDouble() / metrics.xdpi
        val yInches = metrics.heightPixels.toDouble() / metrics.ydpi
        val diagonal = sqrt(xInches.pow(2.0) + yInches.pow(2.0))
        addItem(
            items,
            context.getString(R.string.text_physical_size_inches),
            context.getString(R.string.text_x_inches, String.format(Locale.ROOT, "%.1f", diagonal)),
            cat
        )
        addItem(items, context.getString(R.string.text_physical_dpi_x_y), "${metrics.xdpi}/${metrics.ydpi}", cat)

        return items
    }

    private fun getDisplayType(context: Context, display: Display): String {
        if (Build.VERSION.SDK_INT >= 34) {
            try {
                val type = display.javaClass.getMethod("getType").invoke(display) as Int
                val typeUnknown = context.getString(R.string.text_display_type_unknown)
                return when (type) {
                    1 -> context.getString(R.string.text_display_type_built_in) // TYPE_INTERNAL
                    2 -> context.getString(R.string.text_display_type_external) // TYPE_EXTERNAL
                    3 -> context.getString(R.string.text_display_type_wifi) // TYPE_WIFI
                    4 -> context.getString(R.string.text_display_type_wifi) // TYPE_OVERLAY
                    5 -> context.getString(R.string.text_display_type_virtual) // TYPE_VIRTUAL
                    else -> typeUnknown
                }
            } catch (_: Exception) {
                // Fallback
            }
        }

        return when {
            display.displayId == Display.DEFAULT_DISPLAY -> context.getString(R.string.text_display_type_built_in)
            display.flags and Display.FLAG_PRESENTATION != 0 -> context.getString(R.string.text_display_type_external)
            else -> context.getString(R.string.text_display_type_virtual)
        }
    }

    @Suppress("LongMethod", "CyclomaticComplexMethod")
    private fun getScreenInfo(context: Context): ArrayList<BaseInfoObject> {
        val conf = context.resources.configuration

        val items = ArrayList<BaseInfoObject>()
        val wm = context.getSystemService(Context.WINDOW_SERVICE) as WindowManager
        val display = wm.defaultDisplay
        val metrics = DisplayMetrics()
        display.getMetrics(metrics)

        val cat = InfoCategory(context.getString(R.string.text_device_screen))
        addItem(
            items,
            context.getString(R.string.text_logical_size_dp),
            context.getString(R.string.text_x_dpi, "${conf.screenWidthDp}x${conf.screenHeightDp}"),
            cat
        )
        addItem(
            items,
            context.getString(R.string.text_screen_smallest_width_dp),
            context.getString(R.string.text_x_dpi, conf.smallestScreenWidthDp.toString()),
            cat
        )

        val bucketName = getDensityBucketName(metrics.densityDpi)
        items.add(InfoDensityItem(context.getString(R.string.text_screen_density), metrics.densityDpi, bucketName, cat, bucketName == "UNKNOWN"))

        addItem(items, context.getString(R.string.text_scale_factor), metrics.density.toString(), cat)
        addItem(items, context.getString(R.string.text_font_scale_factor), metrics.scaledDensity.toString(), cat)
        addItem(items, context.getString(R.string.text_font_scale), conf.fontScale.toString(), cat)

        val screenSize = conf.screenLayout and Configuration.SCREENLAYOUT_SIZE_MASK
        val screenSizeUnknown = context.getString(R.string.text_screen_unknown_caps)
        val sizeValue = when (screenSize) {
            Configuration.SCREENLAYOUT_SIZE_NORMAL -> context.getString(R.string.text_screen_normal_caps)
            Configuration.SCREENLAYOUT_SIZE_SMALL -> context.getString(R.string.text_screen_small_caps)
            Configuration.SCREENLAYOUT_SIZE_LARGE -> context.getString(R.string.text_screen_large_caps)
            Configuration.SCREENLAYOUT_SIZE_XLARGE -> context.getString(R.string.text_screen_xlarge_caps)
            else -> screenSizeUnknown
        }
        addItem(items, context.getString(R.string.screen_size), sizeValue, cat, sizeValue == screenSizeUnknown)

        val screenLength = conf.screenLayout and Configuration.SCREENLAYOUT_LONG_MASK

        val screenLengthUnknown = context.getString(R.string.screen_length_unknown_caps)
        val lengthValue = when (screenLength) {
            Configuration.SCREENLAYOUT_LONG_YES -> context.getString(R.string.screen_length_long_caps)
            Configuration.SCREENLAYOUT_LONG_NO -> context.getString(R.string.screen_length_notlong_caps)
            else -> screenLengthUnknown
        }
        addItem(items, context.getString(R.string.text_screen_length), lengthValue, cat, lengthValue == screenLengthUnknown)

        val touchScreenUnknown = context.getString(R.string.touchscreen_unknown)
        var touchScreenValue = touchScreenUnknown
        if (conf.touchscreen == Configuration.TOUCHSCREEN_FINGER) {
            touchScreenValue = context.getString(R.string.touchscreen_finger)
        } else if (conf.touchscreen == Configuration.TOUCHSCREEN_NOTOUCH) {
            touchScreenValue = context.getString(R.string.touchscreen_no_touch)
        }
        addItem(items, context.getString(R.string.text_screen_touch_type), touchScreenValue, cat, touchScreenValue == touchScreenUnknown)

        var layoutDirectionValue: String? = null
        if (conf.layoutDirection == View.LAYOUT_DIRECTION_LTR) {
            layoutDirectionValue = context.getString(R.string.screen_layout_direction_left_to_right)
        } else if (conf.layoutDirection == View.LAYOUT_DIRECTION_RTL) {
            layoutDirectionValue = context.getString(R.string.screen_layout_direction_right_to_left)
        }
        addItem(items, context.getString(R.string.text_screen_layout_direction), layoutDirectionValue, cat)

        return items
    }

    private fun getDensityBucketName(densityDpi: Int): String = when {
        densityDpi <= DisplayMetrics.DENSITY_LOW -> "LDPI"
        densityDpi <= DisplayMetrics.DENSITY_MEDIUM -> "MDPI"
        densityDpi <= DisplayMetrics.DENSITY_TV -> "TVDPI"
        densityDpi <= DisplayMetrics.DENSITY_HIGH -> "HDPI"
        densityDpi <= 280 -> "280DPI"
        densityDpi <= DisplayMetrics.DENSITY_XHIGH -> "XHDPI"
        densityDpi <= 400 -> "400DPI"
        densityDpi <= 420 -> "420DPI"
        densityDpi <= 440 -> "440DPI"
        densityDpi <= DisplayMetrics.DENSITY_XXHIGH -> "XXHDPI"
        densityDpi <= 560 -> "560DPI"
        densityDpi <= DisplayMetrics.DENSITY_XXXHIGH -> "XXXHDPI"
        else -> "UNKNOWN"
    }

    @Suppress("MagicNumber")
    private fun getMemoryInfo(context: Context): ArrayList<BaseInfoObject> {
        val items = ArrayList<BaseInfoObject>()
        val cat = InfoCategory(context.getString(R.string.text_device_memory))
        addItem(
            items,
            context.getString(R.string.text_device_memory_class_mb),
            context.getString(
                R.string.text_x_mb,
                (
                    getMemoryClass(context) /
                        1024.0 /
                        1024.0
                    ).toString()
            ),
            cat
        )
        addItem(
            items,
            context.getString(R.string.text_device_max_memory_mb),
            context.getString(R.string.text_x_mb, (allowedMemory / 1024.0 / 1024.0).toString()),
            cat
        )
        addItem(items, context.getString(R.string.text_low_ram_device), context.getString(isLowRamDevice(context)), cat)
        return items
    }

    private fun createCategorizedInfo(items: ArrayList<BaseInfoObject>?): ArrayList<BaseInfoObject> {
        val catItems = ArrayList<BaseInfoObject>()
        if (items == null || items.isEmpty()) {
            return catItems
        }

        // Group by category, but avoid duplicates if the same category appears multiple times (like with multiple displays)
        var lastCat: InfoCategory? = null
        for (o in items) {
            if (o is CategorisedInfoItem) {
                if (o.category?.name != lastCat?.name) {
                    lastCat = InfoCategory(o.category!!.name)
                    catItems.add(lastCat)
                }
            }
            catItems.add(o)
        }

        return catItems
    }

    @JvmStatic
    fun getFullInfoString(context: Context): String {
        val builder = StringBuilder()
        val items = createCategorizedInfo(getFullInfo(context))
        for (item in items) {
            if (item is InfoImageItem) {
                // Skip
                continue
            }

            if (item is InfoCategory && builder.isNotEmpty()) {
                builder.append("\n\n")
            } else if (builder.isNotEmpty()) {
                builder.append("\n")
            }
            builder.append(item.toPrintableString())
        }

        return builder.toString()
    }

    private fun addItem(items: ArrayList<BaseInfoObject>, key: String, value: String?, cat: InfoCategory, isPlaceholder: Boolean = false) {
        items.add(InfoItem(key, value, cat, isPlaceholder))
    }

    private val allowedMemory: Long
        get() {
            val defaultValue = 16L * 1024L * 1024L
            val runtime = Runtime.getRuntime()
            return if (runtime != null) {
                val value = runtime.maxMemory()
                if (value == Long.MAX_VALUE) defaultValue else value
            } else {
                defaultValue
            }
        }

    @Suppress("MagicNumber")
    private fun getMemoryClass(context: Context): Long {
        val defaultValue = 16L * 1024L * 1024L
        val activityManager = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
        return if (activityManager != null) {
            activityManager.memoryClass * 1024L * 1024L
        } else {
            defaultValue
        }
    }

    private fun isLowRamDevice(context: Context): Int {
        val activityManager = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
            ?: return LOW_RAM_DEVICE_NO
        return if (activityManager.isLowRamDevice) LOW_RAM_DEVICE_YES else LOW_RAM_DEVICE_NO
    }

    private fun getSystemUptime(): String {
        val uptimeMillis = SystemClock.elapsedRealtime()
        val days = TimeUnit.MILLISECONDS.toDays(uptimeMillis)
        val hours = TimeUnit.MILLISECONDS.toHours(uptimeMillis) % 24
        val minutes = TimeUnit.MILLISECONDS.toMinutes(uptimeMillis) % 60
        return if (days > 0) {
            "${days}d ${hours}h ${minutes}m"
        } else {
            "${hours}h ${minutes}m"
        }
    }
}
