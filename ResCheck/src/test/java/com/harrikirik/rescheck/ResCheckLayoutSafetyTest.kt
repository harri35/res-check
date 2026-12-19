package com.harrikirik.rescheck

import androidx.compose.material3.adaptive.navigationsuite.NavigationSuiteType
import androidx.compose.ui.unit.dp
import com.harrikirik.rescheck.ui.resolveSafeNavigationSuiteType
import org.junit.Assert.assertEquals
import org.junit.Test

@Suppress("MagicNumber")
class ResCheckLayoutSafetyTest {

    @Test
    fun resolveSafeNavigationSuiteType_hidesWideRailOnZeroOrTinyBounds() {
        assertEquals(
            NavigationSuiteType.None,
            resolveSafeNavigationSuiteType(NavigationSuiteType.WideNavigationRailExpanded, 0.dp, 0.dp),
        )
        assertEquals(
            NavigationSuiteType.None,
            resolveSafeNavigationSuiteType(NavigationSuiteType.WideNavigationRailExpanded, 1280.dp, 80.dp),
        )
        assertEquals(
            NavigationSuiteType.None,
            resolveSafeNavigationSuiteType(NavigationSuiteType.WideNavigationRailCollapsed, 64.dp, 600.dp),
        )
        assertEquals(
            NavigationSuiteType.None,
            resolveSafeNavigationSuiteType(NavigationSuiteType.ShortNavigationBarCompact, 360.dp, 90.dp),
        )
    }

    @Test
    fun resolveSafeNavigationSuiteType_preservesPreferredChromeOnNormalBounds() {
        assertEquals(
            NavigationSuiteType.WideNavigationRailExpanded,
            resolveSafeNavigationSuiteType(NavigationSuiteType.WideNavigationRailExpanded, 1280.dp, 800.dp),
        )
        assertEquals(
            NavigationSuiteType.WideNavigationRailCollapsed,
            resolveSafeNavigationSuiteType(NavigationSuiteType.WideNavigationRailCollapsed, 891.dp, 360.dp),
        )
        assertEquals(
            NavigationSuiteType.ShortNavigationBarCompact,
            resolveSafeNavigationSuiteType(NavigationSuiteType.ShortNavigationBarCompact, 412.dp, 860.dp),
        )
    }
}
