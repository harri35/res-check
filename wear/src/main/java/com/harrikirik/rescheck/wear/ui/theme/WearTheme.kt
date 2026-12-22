@file:Suppress("MagicNumber")

package com.harrikirik.rescheck.wear.ui.theme

import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.wear.compose.material3.ColorScheme
import androidx.wear.compose.material3.MaterialTheme
import androidx.wear.compose.material3.dynamicColorScheme

// Cobalt-slate Wear OS dark fallback tuned for pure OLED black background (WO-V13).
private val ResCheckWearFallbackColorScheme = ColorScheme(
    primary = Color(0xFF9AC9FF),
    primaryDim = Color(0xFF6BA6E8),
    onPrimary = Color(0xFF003258),
    primaryContainer = Color(0xFF19446B),
    onPrimaryContainer = Color(0xFFD2E4FF),
    secondary = Color(0xFFB7C8DC),
    secondaryDim = Color(0xFF8FA5BC),
    onSecondary = Color(0xFF213241),
    secondaryContainer = Color(0xFF384958),
    onSecondaryContainer = Color(0xFFD3E4F8),
    tertiary = Color(0xFF7ED0ED),
    tertiaryDim = Color(0xFF53B2D4),
    onTertiary = Color(0xFF003544),
    tertiaryContainer = Color(0xFF004E61),
    onTertiaryContainer = Color(0xFFB6EAFF),
    background = Color.Black,
    onBackground = Color(0xFFE2E2E6),
    surfaceContainerLow = Color(0xFF16191D),
    surfaceContainer = Color(0xFF1D2024),
    surfaceContainerHigh = Color(0xFF282A2F),
    onSurface = Color(0xFFE2E2E6),
    onSurfaceVariant = Color(0xFFC2C7CF),
    outline = Color(0xFF8C9199),
    outlineVariant = Color(0xFF42474E),
)

@Composable
fun ResCheckWearTheme(
    useDynamicColor: Boolean = true,
    content: @Composable () -> Unit,
) {
    val context = LocalContext.current
    val dynamicScheme = if (useDynamicColor) {
        dynamicColorScheme(context)?.copy(background = Color.Black)
    } else {
        null
    }
    MaterialTheme(
        colorScheme = dynamicScheme ?: ResCheckWearFallbackColorScheme,
        content = content,
    )
}
