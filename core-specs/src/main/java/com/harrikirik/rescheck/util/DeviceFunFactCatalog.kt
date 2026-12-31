package com.harrikirik.rescheck.util

import androidx.annotation.StringRes
import com.harrikirik.rescheck.core.R
import java.util.Locale

/**
 * Curated offline catalog of positive device fun facts covering ResCheck's top Play Console
 * streaming boxes, Android TVs, popular global smartphones, and flagship devices.
 */
object DeviceFunFactCatalog {

    private data class FunFactRule(
        @param:StringRes val factRes: Int,
        val deviceExact: Set<String> = emptySet(),
        val devicePrefixes: List<String> = emptyList(),
        val modelPrefixes: List<String> = emptyList(),
        val modelContains: List<String> = emptyList(),
        val manufacturerFilter: String? = null,
    ) {
        fun matches(device: String, model: String, manufacturer: String): Boolean {
            if (manufacturerFilter != null && !manufacturer.contains(manufacturerFilter)) {
                return false
            }
            return device in deviceExact ||
                devicePrefixes.any { device.startsWith(it) } ||
                modelPrefixes.any { model.startsWith(it) } ||
                modelContains.any { model.contains(it) }
        }
    }

    private val TV_AND_STREAMING_RULES = listOf(
        FunFactRule(
            factRes = R.string.fun_fact_mibox_s,
            deviceExact = setOf("oneday", "once"),
            modelContains = listOf("mibox", "mi box"),
        ),
        FunFactRule(
            factRes = R.string.fun_fact_shield_tv,
            deviceExact = setOf("mdarcy", "darcy", "foster", "sif"),
            modelContains = listOf("shield android tv", "shield tv"),
        ),
        FunFactRule(
            factRes = R.string.fun_fact_chromecast_gtv,
            deviceExact = setOf("sabrina", "boreal"),
            modelContains = listOf("chromecast"),
        ),
        FunFactRule(
            factRes = R.string.fun_fact_google_tv_streamer,
            deviceExact = setOf("kirkwood"),
            modelContains = listOf("google tv streamer"),
        ),
        FunFactRule(
            factRes = R.string.fun_fact_adt3,
            deviceExact = setOf("adt3"),
            modelContains = listOf("adt-3", "adt3"),
        ),
        FunFactRule(
            factRes = R.string.fun_fact_sony_bravia,
            devicePrefixes = listOf("bravia"),
            modelContains = listOf("bravia"),
        ),
        FunFactRule(
            factRes = R.string.fun_fact_tcl_tv,
            deviceExact = setOf("g08", "g07", "g05", "c06", "g03"),
            devicePrefixes = listOf("beyondtv", "uniontv"),
            modelContains = listOf("beyondtv", "beyond tv", "uniontv", "union tv", "g07_4k", "g05_4k", "c06_2k", "g03_4k"),
        ),
        FunFactRule(
            factRes = R.string.fun_fact_xiaomi_mitv,
            deviceExact = setOf("croods", "tarzan", "dangal", "anglee", "aquaman"),
            modelContains = listOf("mitv", "mi tv"),
        ),
        FunFactRule(
            factRes = R.string.fun_fact_fire_tv,
            devicePrefixes = listOf("aft", "mantis", "sheldon", "kara"),
            modelPrefixes = listOf("aft"),
            modelContains = listOf("fire tv"),
            manufacturerFilter = "amazon",
        ),
    )

    private val SAMSUNG_RULES = listOf(
        FunFactRule(
            factRes = R.string.fun_fact_galaxy_s24_ultra,
            deviceExact = setOf("e3q"),
            modelPrefixes = listOf("sm-s928"),
            modelContains = listOf("s24 ultra"),
            manufacturerFilter = "samsung",
        ),
        FunFactRule(
            factRes = R.string.fun_fact_galaxy_s25_ultra,
            deviceExact = setOf("pa3q"),
            modelPrefixes = listOf("sm-s938"),
            modelContains = listOf("s25 ultra"),
            manufacturerFilter = "samsung",
        ),
        FunFactRule(
            factRes = R.string.fun_fact_galaxy_s26,
            modelPrefixes = listOf("sm-s94"),
            modelContains = listOf("galaxy s26", "s26 ultra"),
            manufacturerFilter = "samsung",
        ),
        FunFactRule(
            factRes = R.string.fun_fact_galaxy_s24_s25,
            deviceExact = setOf("e1q", "e2q", "e1s", "e2s", "pa1q", "pa2q"),
            modelPrefixes = listOf("sm-s921", "sm-s926", "sm-s931", "sm-s936", "sm-s937"),
            modelContains = listOf("galaxy s24", "galaxy s25"),
            manufacturerFilter = "samsung",
        ),
        FunFactRule(
            factRes = R.string.fun_fact_galaxy_s23_ultra,
            deviceExact = setOf("dm3q"),
            modelPrefixes = listOf("sm-s918"),
            modelContains = listOf("s23 ultra"),
            manufacturerFilter = "samsung",
        ),
        FunFactRule(
            factRes = R.string.fun_fact_galaxy_z_fold,
            deviceExact = setOf("q4q", "q5q", "q6q", "q7q"),
            modelPrefixes = listOf("sm-f93", "sm-f94", "sm-f95", "sm-f96"),
            modelContains = listOf("z fold"),
            manufacturerFilter = "samsung",
        ),
        FunFactRule(
            factRes = R.string.fun_fact_galaxy_z_flip,
            deviceExact = setOf("b4q", "b5q", "b6q", "b7q"),
            modelPrefixes = listOf("sm-f72", "sm-f73", "sm-f74", "sm-f75", "sm-f76"),
            modelContains = listOf("z flip"),
            manufacturerFilter = "samsung",
        ),
        FunFactRule(
            factRes = R.string.fun_fact_galaxy_a5x,
            devicePrefixes = listOf("a54", "a55", "a56"),
            modelPrefixes = listOf("sm-a54", "sm-a55", "sm-a56"),
            modelContains = listOf("galaxy a54", "galaxy a55", "galaxy a56"),
            manufacturerFilter = "samsung",
        ),
        FunFactRule(
            factRes = R.string.fun_fact_galaxy_a1x,
            devicePrefixes = listOf("a12", "a13", "a14", "a15", "a16", "a05", "a06", "a07", "a32"),
            modelPrefixes = listOf("sm-a12", "sm-a13", "sm-a14", "sm-a15", "sm-a16", "sm-a05", "sm-a06", "sm-a07", "sm-a32"),
            modelContains = listOf(
                "galaxy a12", "galaxy a13", "galaxy a14", "galaxy a15", "galaxy a16",
                "galaxy a05", "galaxy a06", "galaxy a07", "galaxy a32",
            ),
            manufacturerFilter = "samsung",
        ),
        FunFactRule(
            factRes = R.string.fun_fact_galaxy_tab_s3,
            devicePrefixes = listOf("gts3"),
            modelPrefixes = listOf("sm-t820", "sm-t825", "sm-t827"),
            modelContains = listOf("tab s3"),
            manufacturerFilter = "samsung",
        ),
        FunFactRule(
            factRes = R.string.fun_fact_galaxy_xr,
            deviceExact = setOf("moohan"),
            modelPrefixes = listOf("sm-i610"),
            modelContains = listOf("galaxy xr"),
            manufacturerFilter = "samsung",
        ),
    )

    private val PIXEL_AND_OTHER_RULES = listOf(
        FunFactRule(
            factRes = R.string.fun_fact_pixel_fold,
            deviceExact = setOf("felix", "comet", "rango"),
            modelContains = listOf("pixel fold", "pro fold"),
        ),
        FunFactRule(
            factRes = R.string.fun_fact_pixel_10,
            deviceExact = setOf("frankel", "blazer", "mustang"),
            modelContains = listOf("pixel 10"),
        ),
        FunFactRule(
            factRes = R.string.fun_fact_pixel_9a,
            deviceExact = setOf("tegu"),
            modelContains = listOf("pixel 9a"),
        ),
        FunFactRule(
            factRes = R.string.fun_fact_pixel_9,
            deviceExact = setOf("tokay", "caiman", "komodo"),
            modelContains = listOf("pixel 9"),
        ),
        FunFactRule(
            factRes = R.string.fun_fact_pixel_8_pro,
            deviceExact = setOf("husky"),
            modelContains = listOf("pixel 8 pro"),
        ),
        FunFactRule(
            factRes = R.string.fun_fact_pixel_8,
            deviceExact = setOf("shiba", "akita"),
            modelContains = listOf("pixel 8"),
        ),
        FunFactRule(
            factRes = R.string.fun_fact_pixel_tablet,
            deviceExact = setOf("tangorpro"),
            modelContains = listOf("pixel tablet"),
        ),
        FunFactRule(
            factRes = R.string.fun_fact_pixel_3,
            deviceExact = setOf("blueline", "crosshatch"),
            manufacturerFilter = "google",
        ),
        FunFactRule(
            factRes = R.string.fun_fact_xiaomi_flagship,
            deviceExact = setOf("fuxi", "nuwa", "ishtar", "houji", "shennong", "aurora", "dada", "haotian", "xuanyuan"),
            modelContains = listOf("xiaomi 13", "xiaomi 14", "xiaomi 15"),
        ),
        FunFactRule(
            factRes = R.string.fun_fact_redmi_popular,
            deviceExact = setOf("sapphire", "emerald", "garnet", "lake", "pond"),
            modelContains = listOf("redmi"),
        ),
        FunFactRule(
            factRes = R.string.fun_fact_oneplus_open,
            deviceExact = setOf("op5913l1"),
            modelPrefixes = listOf("cph2551"),
            modelContains = listOf("oneplus open"),
        ),
        FunFactRule(
            factRes = R.string.fun_fact_oneplus_12,
            deviceExact = setOf("op594dl1", "waffle", "aston"),
            modelPrefixes = listOf("cph258", "cph257"),
            modelContains = listOf("oneplus 12", "oneplus 13"),
        ),
        FunFactRule(
            factRes = R.string.fun_fact_nothing_phone_2,
            deviceExact = setOf("pong", "pacman"),
            modelPrefixes = listOf("a065", "a142"),
            modelContains = listOf("nothing phone"),
        ),
        FunFactRule(
            factRes = R.string.fun_fact_motorola_razr,
            deviceExact = setOf("zeekr", "juno", "arcfox", "scout"),
            modelContains = listOf("razr"),
        ),
        FunFactRule(
            factRes = R.string.fun_fact_sony_xperia,
            deviceExact = setOf("pdx234", "pdx237", "pdx245"),
            modelPrefixes = listOf("xq-dq", "xq-de", "xq-ec"),
            modelContains = listOf("xperia 1", "xperia 5"),
        ),
        FunFactRule(
            factRes = R.string.fun_fact_rog_phone_8,
            deviceExact = setOf("asus_ai2401"),
            modelPrefixes = listOf("ai2401"),
            modelContains = listOf("rog phone 8", "rog phone 9"),
        ),
        FunFactRule(
            factRes = R.string.fun_fact_honor_flagship,
            devicePrefixes = listOf("brp", "bvl", "ptp"),
            modelContains = listOf("x9c", "magic"),
            manufacturerFilter = "honor",
        ),
        FunFactRule(
            factRes = R.string.fun_fact_emulator,
            devicePrefixes = listOf("emu", "generic", "sdk_gphone", "sdk_gxr", "vsoc_", "xr_emu"),
            modelContains = listOf("sdk_gphone", "sdk_gxr", "emulator", "android sdk built for"),
        ),
    )

    private val WEAR_WATCH_RULES = listOf(
        FunFactRule(
            factRes = R.string.fun_fact_pixel_watch,
            deviceExact = setOf("r11", "eos", "aurora", "selene", "luna", "meridian", "sol"),
            modelContains = listOf("pixel watch"),
            manufacturerFilter = "google",
        ),
        FunFactRule(
            factRes = R.string.fun_fact_galaxy_watch,
            devicePrefixes = listOf("fresh", "wise", "heart", "freshul", "freshbl", "freshbs"),
            modelPrefixes = listOf("sm-r8", "sm-r9", "sm-l3", "sm-l7"),
            modelContains = listOf("galaxy watch"),
            manufacturerFilter = "samsung",
        ),
        FunFactRule(
            factRes = R.string.fun_fact_oneplus_watch,
            modelContains = listOf("oneplus watch", "opwwe"),
            manufacturerFilter = "oneplus",
        ),
    )

    private val ALL_RULES = WEAR_WATCH_RULES + TV_AND_STREAMING_RULES + SAMSUNG_RULES + PIXEL_AND_OTHER_RULES

    @StringRes
    fun findFactRes(
        device: String,
        model: String,
        manufacturer: String,
        isXrDevice: Boolean = false,
        isWatchDevice: Boolean = false,
    ): Int? {
        val normDevice = device.trim().lowercase(Locale.ROOT)
        val normModel = model.trim().lowercase(Locale.ROOT)
        val normManufacturer = manufacturer.trim().lowercase(Locale.ROOT)
        if (normDevice.isEmpty() && normModel.isEmpty()) return null
        val matched = ALL_RULES.firstOrNull { it.matches(normDevice, normModel, normManufacturer) }?.factRes
        return when {
            matched == R.string.fun_fact_emulator && isXrDevice -> R.string.fun_fact_xr_emulator
            matched == R.string.fun_fact_emulator && isWatchDevice -> R.string.fun_fact_wear_emulator
            matched == null && isWatchDevice && (normDevice.startsWith("sdk_gwear") || normModel.contains("gwear")) ->
                R.string.fun_fact_wear_emulator
            else -> matched
        }
    }
}
