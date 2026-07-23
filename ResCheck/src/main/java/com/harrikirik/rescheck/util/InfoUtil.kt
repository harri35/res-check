package com.harrikirik.rescheck.util

import android.app.ActivityManager
import android.content.Context
import android.content.res.Configuration
import android.os.Build
import android.text.TextUtils
import android.util.DisplayMetrics
import android.view.View
import android.view.WindowManager
import com.harrikirik.rescheck.R
import com.harrikirik.rescheck.dto.BaseInfoObject
import com.harrikirik.rescheck.dto.CategorisedInfoItem
import com.harrikirik.rescheck.dto.InfoCategory
import com.harrikirik.rescheck.dto.InfoImageItem
import com.harrikirik.rescheck.dto.InfoItem
import timber.log.Timber
import java.util.ArrayList
import java.util.Arrays

/**
 * Util class to get the actual device info
 * Harri Kirik, harri35@gmail.com
 */
object InfoUtil {
    private val LOW_RAM_DEVICE_UNKNOWN = R.string.text_low_ram_device_unknown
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
            items.addAll(getDisplayInfo(context))
        } catch (e: Exception) {
            Timber.e(e, "getFullInfo -> getDisplayInfo")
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

    private fun getGeneralDeviceInfo(context: Context): ArrayList<BaseInfoObject> {
        val items = ArrayList<BaseInfoObject>()
        val cat = InfoCategory(context.getString(R.string.text_device_general_info))
        addItem(items, context.getString(R.string.text_model), Build.MODEL, cat)
        addItem(items, context.getString(R.string.text_build_version), getBuildVersionName(), cat)
        addItem(items, context.getString(R.string.text_api_level), getAndroidVersionName(context), cat)
        addItem(items, context.getString(R.string.text_manufacturer), Build.MANUFACTURER, cat)
        addItem(items, context.getString(R.string.text_device), Build.DEVICE, cat)
        addItem(items, context.getString(R.string.text_product), Build.PRODUCT, cat)
        addItem(items, context.getString(R.string.text_serial), Build.SERIAL, cat)
        addItem(items, context.getString(R.string.text_build_tags), Build.TAGS, cat)

        return items
    }

    private fun getABIInfo(context: Context): ArrayList<BaseInfoObject> {
        val items = ArrayList<BaseInfoObject>()
        val cat = InfoCategory(context.getString(R.string.text_application_binary_interface))
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
            addItem(items, context.getString(R.string.text_supported_abis), Arrays.toString(Build.SUPPORTED_ABIS), cat)
        } else {
            addItem(items, context.getString(R.string.text_cpu_abi_1), Build.CPU_ABI, cat)
            addItem(items, context.getString(R.string.text_cpu_abi_2), Build.CPU_ABI2, cat)
        }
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

    @Suppress("CyclomaticComplexMethod")
    private fun getAndroidVersionName(context: Context): String {
        val versionInt = Build.VERSION.SDK_INT
        var versionName: String? = null
        when (versionInt) {
            Build.VERSION_CODES.JELLY_BEAN -> versionName = "JELLY BEAN"
            Build.VERSION_CODES.JELLY_BEAN_MR1 -> versionName = "JELLY BEAN MR1"
            Build.VERSION_CODES.JELLY_BEAN_MR2 -> versionName = "JELLY BEAN MR2"
            Build.VERSION_CODES.HONEYCOMB -> versionName = "HONEYCOMB"
            Build.VERSION_CODES.ICE_CREAM_SANDWICH -> versionName = "ICE CREAM SANDWICH"
            Build.VERSION_CODES.BASE -> versionName = "BASE"
            Build.VERSION_CODES.CUPCAKE -> versionName = "CUPCAKE"
            Build.VERSION_CODES.CUR_DEVELOPMENT -> versionName = "CUR DEVELOPMENT"
            Build.VERSION_CODES.DONUT -> versionName = "DONUT"
            Build.VERSION_CODES.ECLAIR -> versionName = "ECLAIR"
            Build.VERSION_CODES.ECLAIR_0_1 -> versionName = "ECLAIR 0 1"
            Build.VERSION_CODES.ECLAIR_MR1 -> versionName = "ECLAIR MR1"
            Build.VERSION_CODES.FROYO -> versionName = "FROYO"
            Build.VERSION_CODES.GINGERBREAD -> versionName = "GINGERBREAD"
            Build.VERSION_CODES.GINGERBREAD_MR1 -> versionName = "GINGERBREAD MR1"
            Build.VERSION_CODES.HONEYCOMB_MR1 -> versionName = "HONEYCOMB MR1"
            Build.VERSION_CODES.HONEYCOMB_MR2 -> versionName = "HONEYCOMB MR2"
            Build.VERSION_CODES.KITKAT -> versionName = "KITKAT"
            Build.VERSION_CODES.ICE_CREAM_SANDWICH_MR1 -> versionName = "ICE CREAM SANDWICH MR1"
            Build.VERSION_CODES.BASE_1_1 -> versionName = "BASE 1 1"
            Build.VERSION_CODES.LOLLIPOP -> versionName = "LOLLIPOP"
        }
        return if (!TextUtils.isEmpty(
                versionName
            )
        ) {
            context.getString(R.string.text_api_level_x_y, versionInt.toString(), versionName)
        } else {
            versionInt.toString()
        }
    }

    private fun getDisplayInfo(context: Context): ArrayList<BaseInfoObject> {
        val wm = context.getSystemService(Context.WINDOW_SERVICE) as WindowManager
        val display = wm.defaultDisplay
        val metrics = DisplayMetrics()
        display.getMetrics(metrics)

        val items = ArrayList<BaseInfoObject>()

        val cat = InfoCategory(context.getString(R.string.text_device_display))
        addItem(items, context.getString(R.string.text_display_id), display.displayId.toString(), cat)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.JELLY_BEAN_MR1) {
            addItem(items, context.getString(R.string.text_display_name), display.name, cat)
        } else {
            addItem(items, context.getString(R.string.text_display_name), context.getString(R.string.text_unknown), cat)
        }
        addItem(items, context.getString(R.string.text_display_with), context.getString(R.string.text_x_pixels, metrics.widthPixels.toString()), cat)
        addItem(
            items,
            context.getString(R.string.text_display_height),
            context.getString(R.string.text_x_pixels, metrics.heightPixels.toString()),
            cat
        )

        var orientation = context.getString(R.string.text_orientation_unknown)
        when (context.resources.configuration.orientation) {
            Configuration.ORIENTATION_LANDSCAPE -> orientation = context.getString(R.string.text_orientation_landscape)
            Configuration.ORIENTATION_PORTRAIT -> orientation = context.getString(R.string.text_orientation_portrait)
            Configuration.ORIENTATION_SQUARE -> orientation = context.getString(R.string.text_orientation_square)
        }
        addItem(items, context.getString(R.string.text_display_orientation), orientation, cat)

        return items
    }

    @Suppress("LongMethod")
    private fun getScreenInfo(context: Context): ArrayList<BaseInfoObject> {
        val conf = context.resources.configuration

        val items = ArrayList<BaseInfoObject>()
        val wm = context.getSystemService(Context.WINDOW_SERVICE) as WindowManager
        val display = wm.defaultDisplay
        val metrics = DisplayMetrics()
        display.getMetrics(metrics)

        val cat = InfoCategory(context.getString(R.string.text_device_screen))
        addItem(items, context.getString(R.string.text_screen_with), context.getString(R.string.text_x_dpi, conf.screenWidthDp.toString()), cat)
        addItem(items, context.getString(R.string.text_screen_height), context.getString(R.string.text_x_dpi, conf.screenHeightDp.toString()), cat)
        addItem(
            items,
            context.getString(R.string.text_screen_smallest_width_dp),
            context.getString(R.string.text_x_dpi, conf.smallestScreenWidthDp.toString()),
            cat
        )

        items.add(InfoImageItem(context.getString(R.string.text_screen_density), R.drawable.icon_dpi, cat))
        addItem(
            items,
            context.getString(R.string.text_screen_density_value_dpi),
            context.getString(R.string.text_x_dpi, metrics.densityDpi.toString()),
            cat
        )
        addItem(items, context.getString(R.string.text_screen_density_value), metrics.density.toString(), cat)
        addItem(items, context.getString(R.string.text_screen_scaled_density), metrics.scaledDensity.toString(), cat)
        addItem(items, context.getString(R.string.text_font_scale), conf.fontScale.toString(), cat)

        val screenSize = conf.screenLayout and Configuration.SCREENLAYOUT_SIZE_MASK

        var sizeValue: String? = null
        if (screenSize == Configuration.SCREENLAYOUT_SIZE_NORMAL) {
            sizeValue = context.getString(R.string.text_screen_normal_caps)
        } else if (screenSize == Configuration.SCREENLAYOUT_SIZE_SMALL) {
            sizeValue = context.getString(R.string.text_screen_small_caps)
        } else if (screenSize == Configuration.SCREENLAYOUT_SIZE_LARGE) {
            sizeValue = context.getString(R.string.text_screen_large_caps)
        } else if (screenSize == Configuration.SCREENLAYOUT_SIZE_XLARGE) {
            sizeValue = context.getString(R.string.text_screen_xlarge_caps)
        } else if (screenSize == Configuration.SCREENLAYOUT_SIZE_UNDEFINED) {
            sizeValue = context.getString(R.string.text_screen_unknown_caps)
        }
        addItem(items, context.getString(R.string.screen_size), sizeValue, cat)

        val screenLength = conf.screenLayout and Configuration.SCREENLAYOUT_LONG_MASK

        var lengthValue: String? = null
        if (screenLength == Configuration.SCREENLAYOUT_LONG_YES) {
            lengthValue = context.getString(R.string.screen_length_long_caps)
        } else if (screenLength == Configuration.SCREENLAYOUT_LONG_NO) {
            lengthValue = context.getString(R.string.screen_length_notlong_caps)
        } else if (screenLength == Configuration.SCREENLAYOUT_LONG_UNDEFINED) {
            lengthValue = context.getString(R.string.screen_length_unknown_caps)
        }
        addItem(items, context.getString(R.string.text_screen_length), lengthValue, cat)

        var touchScreenValue = context.getString(R.string.touchscreen_unknown)
        if (conf.touchscreen == Configuration.TOUCHSCREEN_FINGER) {
            touchScreenValue = context.getString(R.string.touchscreen_finger)
        } else if (conf.touchscreen == Configuration.TOUCHSCREEN_NOTOUCH) {
            touchScreenValue = context.getString(R.string.touchscreen_no_touch)
        }
        addItem(items, context.getString(R.string.text_screen_touch_type), touchScreenValue, cat)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.JELLY_BEAN_MR1) {
            var layoutDirectionValue: String? = null
            if (conf.layoutDirection == View.LAYOUT_DIRECTION_LTR) {
                layoutDirectionValue = context.getString(R.string.screen_layout_direction_left_to_right)
            } else if (conf.layoutDirection == View.LAYOUT_DIRECTION_RTL) {
                layoutDirectionValue = context.getString(R.string.screen_layout_direction_right_to_left)
            }
            addItem(items, context.getString(R.string.text_screen_layout_direction), layoutDirectionValue, cat)
        } else {
            addItem(items, context.getString(R.string.text_screen_layout_direction), context.getString(R.string.text_unknown), cat)
        }

        return items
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
        if (items == null || items.size == 0) {
            return catItems
        }

        // Assume info is grouped by category already
        var cat: InfoCategory? = null
        for (o in items) {
            if (o is CategorisedInfoItem && o.category != cat) {
                cat = InfoCategory(o.category!!.name)
                catItems.add(cat)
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

    private fun addItem(items: ArrayList<BaseInfoObject>, key: String, value: String?, cat: InfoCategory) {
        items.add(InfoItem(key, value, cat))
    }

    /**
     * Return the available memory size in bytes. <br></br>
     * PS: This is usually the same as [.getMemoryClass] but may be also bigger is some cases,
     * for example for rooted devices with custom builds or when android:largeHeap="true"
     * is set in the Manifest<br></br>
     * PPS: Going over this will crash the app.
     */
    private val allowedMemory: Long
        get() {
            val defaultValue = 16L * 1024L * 1024L

            val runtime = Runtime.getRuntime()
            if (runtime != null) {
                val value = runtime.maxMemory()
                return if (value == Long.MAX_VALUE) {
                    // No value available
                    defaultValue
                } else {
                    value
                }
            }

            return defaultValue
        }

    /**
     * Gives the device memory class, eg the max memory size in bytes that the app should use.<br></br>
     * PS: Should be equal or smaller than [.getAllowedMemory]<br></br>
     * PPS: Going over this may or may not crash the app depending on the actual #getAllowedMemory() value.
     * But it is strongly advised to stay under this limit.
     */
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
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.KITKAT) {
            return LOW_RAM_DEVICE_UNKNOWN
        }
        val activityManager = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
            ?: return LOW_RAM_DEVICE_UNKNOWN
        return if (activityManager.isLowRamDevice) LOW_RAM_DEVICE_YES else LOW_RAM_DEVICE_NO
    }
}
