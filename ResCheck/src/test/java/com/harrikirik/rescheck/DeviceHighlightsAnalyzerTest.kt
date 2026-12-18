package com.harrikirik.rescheck

import com.harrikirik.rescheck.model.FoldablePosture
import com.harrikirik.rescheck.model.HighlightCategory
import com.harrikirik.rescheck.model.LiveEnvironmentSnapshot
import com.harrikirik.rescheck.model.SpecCategoryType
import com.harrikirik.rescheck.model.SpecEntry
import com.harrikirik.rescheck.util.DeviceHighlightsAnalyzer
import com.harrikirik.rescheck.util.DeviceHighlightsAnalyzer.DeviceIdentity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

@Suppress("MagicNumber")
class DeviceHighlightsAnalyzerTest {

    @Test
    fun resolveHighlights_flagshipPhoneGetsFunFactAndTopThreeHighlights() {
        val entries = listOf(
            entry("device_model", "Pixel 8 Pro"),
            entry("display_0_refresh_rate", "120.00 Hz"),
            entry("display_0_hdr", "HDR10, HLG", chips = listOf("HDR10", "HLG")),
            entry("screen_density", "480 dpi", dpi = 480, bucket = "XXHDPI"),
            entry("hw_max_memory", "512.0 MB"),
        )
        val result = DeviceHighlightsAnalyzer.resolveHighlights(
            entries = entries,
            snapshot = LiveEnvironmentSnapshot(windowWidthDp = 412, windowHeightDp = 915),
            identity = DeviceIdentity(
                deviceCodename = "husky",
                model = "Pixel 8 Pro",
                manufacturer = "Google",
                sdkInt = 36,
            ),
        )

        assertEquals(R.string.fun_fact_pixel_8_pro, result.funFactRes)
        assertEquals(3, result.specs.size)
        assertEquals(HighlightCategory.REFRESH_RATE, result.specs[0].category)
        assertEquals(R.string.highlight_refresh_ultra_title, result.specs[0].titleRes)
        assertEquals(HighlightCategory.HDR_COLOR, result.specs[1].category)
        assertEquals(HighlightCategory.DISPLAY_CLARITY, result.specs[2].category)
    }

    @Test
    fun resolveHighlights_olderTabletGetsClassicFactAndBigScreenHighlights() {
        val entries = listOf(
            entry("device_model", "SM-T820"),
            entry("display_0_refresh_rate", "60.00 Hz"),
            entry("display_0_hdr", "HDR10", chips = listOf("HDR10")),
            entry("screen_smallest_width_dp", "768 dp"),
            entry("display_0_physical_size", "9.7\""),
            entry("hw_supported_abis", "[arm64-v8a]", chips = listOf("arm64-v8a")),
            entry("hw_opengl_version", "OpenGL ES 3.2"),
        )
        val result = DeviceHighlightsAnalyzer.resolveHighlights(
            entries = entries,
            snapshot = LiveEnvironmentSnapshot(windowWidthDp = 1024, windowHeightDp = 768),
            identity = DeviceIdentity(
                deviceCodename = "gts3lwifi",
                model = "SM-T820",
                manufacturer = "samsung",
                sdkInt = 28,
            ),
        )

        assertEquals(R.string.fun_fact_galaxy_tab_s3, result.funFactRes)
        assertTrue(result.specs.any { it.category == HighlightCategory.HDR_COLOR })
        assertTrue(result.specs.any { it.category == HighlightCategory.FORM_FACTOR })
        val archHighlight = result.specs.first { it.category == HighlightCategory.MODERN_ARCHITECTURE }
        assertEquals(listOf("3.2"), archHighlight.titleArgs)
    }

    @Test
    fun resolveHighlights_lowRamBudgetPhoneFallsBackToPositiveHighlights() {
        val entries = listOf(
            entry("device_model", "Budget Phone"),
            entry("display_0_resolution_px", "720x1600 px"),
            entry("display_0_refresh_rate", "60.00 Hz"),
            entry("hw_low_ram", "Yes"),
        )
        val result = DeviceHighlightsAnalyzer.resolveHighlights(
            entries = entries,
            snapshot = LiveEnvironmentSnapshot(windowWidthDp = 360, windowHeightDp = 800),
            identity = DeviceIdentity(
                deviceCodename = "budget_x",
                model = "Budget Phone",
                manufacturer = "Generic",
                sdkInt = 30,
            ),
        )

        assertEquals(2, result.specs.size)
        assertEquals(HighlightCategory.LOW_RAM_EFFICIENCY, result.specs[0].category)
        assertEquals(HighlightCategory.RELIABLE_COMPANION, result.specs[1].category)
    }

    @Test
    fun resolveHighlights_foldableDevicePrioritizesFoldableHighlight() {
        val entries = listOf(
            entry("device_model", "Pixel 9 Pro Fold"),
            entry("display_0_refresh_rate", "60.00 Hz"),
        )
        val result = DeviceHighlightsAnalyzer.resolveHighlights(
            entries = entries,
            snapshot = LiveEnvironmentSnapshot(
                windowWidthDp = 841,
                windowHeightDp = 701,
                foldablePosture = FoldablePosture.BOOK,
            ),
            identity = DeviceIdentity(
                deviceCodename = "comet",
                model = "Pixel 9 Pro Fold",
                manufacturer = "Google",
                sdkInt = 35,
            ),
        )

        assertEquals(R.string.fun_fact_pixel_fold, result.funFactRes)
        assertEquals(HighlightCategory.FORM_FACTOR, result.specs[0].category)
        assertEquals(R.string.highlight_foldable_title, result.specs[0].titleRes)
    }

    @Test
    fun resolveHighlights_noTouchTvBoxDoesNotClaimCompactOneHandedUse() {
        val entries = listOf(
            entry("device_model", "MiBox S"),
            entry("display_0_physical_size", "4.6\""),
            entry("display_0_resolution_px", "1920x1080 px"),
            entry("screen_touch_type", "No touch"),
        )
        val result = DeviceHighlightsAnalyzer.resolveHighlights(
            entries = entries,
            snapshot = LiveEnvironmentSnapshot(windowWidthDp = 960, windowHeightDp = 540),
            identity = DeviceIdentity(
                deviceCodename = "oneday",
                model = "MiBox S",
                manufacturer = "Xiaomi",
                sdkInt = 31,
            ),
        )

        assertEquals(R.string.fun_fact_mibox_s, result.funFactRes)
        assertTrue(result.specs.none { it.category == HighlightCategory.COMPACT_ERGONOMICS })
    }

    @Test
    fun buildSocialComposeUrls_encodePostTextProperly() {
        val post = "Checked my Pixel 8 Pro! @harrikirik"
        val threadsUrl = DeviceHighlightsAnalyzer.buildThreadsComposeUrl(post)
        val blueskyUrl = DeviceHighlightsAnalyzer.buildBlueskyComposeUrl(post)

        assertTrue(threadsUrl.startsWith("https://www.threads.com/intent/post?text="))
        assertTrue(blueskyUrl.startsWith("https://bsky.app/intent/compose?text="))
        assertTrue(threadsUrl.contains("Pixel%208%20Pro"))
        assertTrue(blueskyUrl.contains("%40harrikirik"))
    }

    private fun entry(
        id: String,
        value: String,
        dpi: Int? = null,
        bucket: String? = null,
        chips: List<String> = emptyList(),
    ): SpecEntry = SpecEntry(
        id = id,
        categoryType = SpecCategoryType.DEVICE,
        sectionTitle = "Test",
        key = id,
        value = value,
        description = "Test entry",
        densityDpi = dpi,
        densityBucket = bucket,
        chipValues = chips,
    )
}
