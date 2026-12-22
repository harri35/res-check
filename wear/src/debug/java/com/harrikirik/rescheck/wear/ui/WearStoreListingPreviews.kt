@file:Suppress("MatchingDeclarationName")

package com.harrikirik.rescheck.wear.ui

import androidx.compose.foundation.background
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.wear.compose.material3.AppScaffold
import androidx.wear.compose.material3.MaterialTheme
import com.harrikirik.rescheck.model.SpecCategoryType
import com.harrikirik.rescheck.wear.ui.theme.ResCheckWearTheme

// Play Store Wear OS screenshot spec (WO-G5): 1:1 square >= 384x384 px, pure black background,
// no alpha transparency or device frame. 454x454 px @ 320 dpi = 227x227 dp (WearDevices.LARGE_ROUND).
private const val WEAR_STORE_SPEC = "spec:width=454px,height=454px,dpi=320,isRound=true"

@Preview(
    name = "01 Wear Home",
    device = WEAR_STORE_SPEC,
    showBackground = true,
    backgroundColor = 0xFF000000,
)
@Composable
fun StoreWear01Home() {
    ResCheckWearTheme(useDynamicColor = false) {
        AppScaffold(modifier = Modifier.background(MaterialTheme.colorScheme.background)) {
            WearHomeScreen(
                uiState = sampleWearUiState(),
                onOpenHighlights = {},
                onOpenCategory = {},
                onSendToPhone = {},
            )
        }
    }
}

@Preview(
    name = "02 Wear Screen Specs",
    device = WEAR_STORE_SPEC,
    showBackground = true,
    backgroundColor = 0xFF000000,
)
@Composable
fun StoreWear02ScreenSpecs() {
    val state = sampleWearUiState()
    ResCheckWearTheme(useDynamicColor = false) {
        AppScaffold(modifier = Modifier.background(MaterialTheme.colorScheme.background)) {
            WearSpecListScreen(
                category = SpecCategoryType.SCREEN,
                entries = state.entriesFor(SpecCategoryType.SCREEN),
                onOpenDetail = {},
            )
        }
    }
}

@Preview(
    name = "03 Wear Hardware & Sensors",
    device = WEAR_STORE_SPEC,
    showBackground = true,
    backgroundColor = 0xFF000000,
)
@Composable
fun StoreWear03HardwareSensors() {
    val state = sampleWearUiState()
    ResCheckWearTheme(useDynamicColor = false) {
        AppScaffold(modifier = Modifier.background(MaterialTheme.colorScheme.background)) {
            WearSpecDetailScreen(entry = state.findSpec("wear_sensors_summary"))
        }
    }
}

@Preview(
    name = "04 Wear Highlights",
    device = WEAR_STORE_SPEC,
    showBackground = true,
    backgroundColor = 0xFF000000,
)
@Composable
fun StoreWear04Highlights() {
    ResCheckWearTheme(useDynamicColor = false) {
        AppScaffold(modifier = Modifier.background(MaterialTheme.colorScheme.background)) {
            WearHighlightsScreen(uiState = sampleWearUiState())
        }
    }
}
