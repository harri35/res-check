package com.harrikirik.rescheck

import com.harrikirik.rescheck.core.R
import com.harrikirik.rescheck.util.DeviceFunFactCatalog
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class DeviceFunFactCatalogTest {

    @Test
    fun findFactRes_matchesTopPlayConsoleTvAndStreamingBoxes() {
        assertEquals(
            R.string.fun_fact_mibox_s,
            DeviceFunFactCatalog.findFactRes("oneday", "MiBox S", "Xiaomi"),
        )
        assertEquals(
            R.string.fun_fact_shield_tv,
            DeviceFunFactCatalog.findFactRes("mdarcy", "SHIELD Android TV", "NVIDIA"),
        )
        assertEquals(
            R.string.fun_fact_shield_tv,
            DeviceFunFactCatalog.findFactRes("darcy", "SHIELD Android TV", "NVIDIA"),
        )
        assertEquals(
            R.string.fun_fact_chromecast_gtv,
            DeviceFunFactCatalog.findFactRes("sabrina", "Chromecast", "Google"),
        )
        assertEquals(
            R.string.fun_fact_adt3,
            DeviceFunFactCatalog.findFactRes("adt3", "ADT-3", "Google"),
        )
        assertEquals(
            R.string.fun_fact_sony_bravia,
            DeviceFunFactCatalog.findFactRes("BRAVIA_ATV3_4K", "BRAVIA 4K GB ATV3", "Sony"),
        )
        assertEquals(
            R.string.fun_fact_tcl_tv,
            DeviceFunFactCatalog.findFactRes("BeyondTV", "Beyond TV", "TCL"),
        )
        assertEquals(
            R.string.fun_fact_tcl_tv,
            DeviceFunFactCatalog.findFactRes("G08", "G08", "TCL"),
        )
        assertEquals(
            R.string.fun_fact_xiaomi_mitv,
            DeviceFunFactCatalog.findFactRes("croods", "MiTV", "Xiaomi"),
        )
        assertEquals(
            R.string.fun_fact_fire_tv,
            DeviceFunFactCatalog.findFactRes("mantis", "AFTMM", "Amazon"),
        )
    }

    @Test
    fun findFactRes_matchesSamsungFlagshipsMidrangeAndTablets() {
        assertEquals(
            R.string.fun_fact_galaxy_s24_ultra,
            DeviceFunFactCatalog.findFactRes("e3q", "SM-S928B", "samsung"),
        )
        assertEquals(
            R.string.fun_fact_galaxy_s25_ultra,
            DeviceFunFactCatalog.findFactRes("pa3q", "SM-S938B", "samsung"),
        )
        assertEquals(
            R.string.fun_fact_galaxy_a5x,
            DeviceFunFactCatalog.findFactRes("a55x", "SM-A556B", "samsung"),
        )
        assertEquals(
            R.string.fun_fact_galaxy_a1x,
            DeviceFunFactCatalog.findFactRes("a15", "SM-A155F", "samsung"),
        )
        assertEquals(
            R.string.fun_fact_galaxy_tab_s3,
            DeviceFunFactCatalog.findFactRes("gts3lwifi", "SM-T820", "samsung"),
        )
        assertEquals(
            R.string.fun_fact_galaxy_z_fold,
            DeviceFunFactCatalog.findFactRes("q6q", "SM-F956B", "samsung"),
        )
    }

    @Test
    fun findFactRes_matchesPixelsOtherFlagshipsAndEmulators() {
        assertEquals(
            R.string.fun_fact_pixel_8_pro,
            DeviceFunFactCatalog.findFactRes("husky", "Pixel 8 Pro", "Google"),
        )
        assertEquals(
            R.string.fun_fact_pixel_fold,
            DeviceFunFactCatalog.findFactRes("comet", "Pixel 9 Pro Fold", "Google"),
        )
        assertEquals(
            R.string.fun_fact_pixel_9a,
            DeviceFunFactCatalog.findFactRes("tegu", "Pixel 9a", "Google"),
        )
        assertEquals(
            R.string.fun_fact_pixel_9a,
            DeviceFunFactCatalog.findFactRes("unknown", "Pixel 9a", "Google"),
        )
        assertEquals(
            R.string.fun_fact_pixel_9,
            DeviceFunFactCatalog.findFactRes("caiman", "Pixel 9 Pro", "Google"),
        )
        assertEquals(
            R.string.fun_fact_pixel_9,
            DeviceFunFactCatalog.findFactRes("komodo", "Pixel 9 Pro XL", "Google"),
        )
        assertEquals(
            R.string.fun_fact_pixel_10,
            DeviceFunFactCatalog.findFactRes("blazer", "Pixel 10 Pro", "Google"),
        )
        assertEquals(
            R.string.fun_fact_pixel_tablet,
            DeviceFunFactCatalog.findFactRes("tangorpro", "Pixel Tablet", "Google"),
        )
        assertEquals(
            R.string.fun_fact_pixel_3,
            DeviceFunFactCatalog.findFactRes("blueline", "Pixel 3", "Google"),
        )
        assertNull(DeviceFunFactCatalog.findFactRes("sargo", "Pixel 3a", "Google"))
        assertEquals(
            R.string.fun_fact_emulator,
            DeviceFunFactCatalog.findFactRes("emu64x", "sdk_gphone64_x86_64", "Google"),
        )
    }

    @Test
    fun findFactRes_returnsNullForUnknownOrBlankDevice() {
        assertNull(DeviceFunFactCatalog.findFactRes("unknown_codename", "Custom Prototype 9000", "Acme"))
        assertNull(DeviceFunFactCatalog.findFactRes("", "", ""))
    }

    @Test
    fun findFactRes_matchesXrHeadsetsAndXrEmulator() {
        assertEquals(
            R.string.fun_fact_galaxy_xr,
            DeviceFunFactCatalog.findFactRes("moohan", "SM-I610", "samsung", isXrDevice = true),
        )
        assertEquals(
            R.string.fun_fact_galaxy_xr,
            DeviceFunFactCatalog.findFactRes("unknown", "Galaxy XR", "samsung", isXrDevice = true),
        )
        assertEquals(
            R.string.fun_fact_xr_emulator,
            DeviceFunFactCatalog.findFactRes("emu64x", "sdk_gxr64_x86_64", "Google", isXrDevice = true),
        )
        assertEquals(
            R.string.fun_fact_emulator,
            DeviceFunFactCatalog.findFactRes("emu64x", "sdk_gphone64_x86_64", "Google", isXrDevice = false),
        )
    }

    @Test
    fun findFactRes_doesNotCrossMatchNonSamsungDevices() {
        assertNull(DeviceFunFactCatalog.findFactRes("a15", "CPH2185", "OPPO"))
        assertNull(DeviceFunFactCatalog.findFactRes("a55", "CPH2325", "OPPO"))
        assertNull(DeviceFunFactCatalog.findFactRes("aft_custom", "AFT-100", "Generic"))
        assertNull(DeviceFunFactCatalog.findFactRes("moohan", "SM-I610", "Generic", isXrDevice = true))
    }

    @Test
    fun findFactRes_matchesWearWatchesAndWearEmulator() {
        assertEquals(
            R.string.fun_fact_pixel_watch,
            DeviceFunFactCatalog.findFactRes("eos", "Google Pixel Watch 2", "Google", isWatchDevice = true),
        )
        assertEquals(
            R.string.fun_fact_galaxy_watch,
            DeviceFunFactCatalog.findFactRes("freshbl", "SM-L310", "samsung", isWatchDevice = true),
        )
        assertEquals(
            R.string.fun_fact_oneplus_watch,
            DeviceFunFactCatalog.findFactRes("opwwe231", "OnePlus Watch 2", "OnePlus", isWatchDevice = true),
        )
        assertEquals(
            R.string.fun_fact_wear_emulator,
            DeviceFunFactCatalog.findFactRes("emu64x", "sdk_gwear_x86_64", "Google", isWatchDevice = true),
        )
        assertEquals(
            R.string.fun_fact_xiaomi_flagship,
            DeviceFunFactCatalog.findFactRes("aurora", "Xiaomi 14 Ultra", "Xiaomi", isWatchDevice = false),
        )
    }
}
