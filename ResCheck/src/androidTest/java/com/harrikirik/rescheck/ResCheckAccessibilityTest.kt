package com.harrikirik.rescheck

import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.ComposeTestRule
import androidx.compose.ui.test.junit4.accessibility.enableAccessibilityChecks
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.harrikirik.rescheck.activity.MainActivity
import com.harrikirik.rescheck.core.R
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ResCheckAccessibilityTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<MainActivity>()

    @Before
    fun enableA11yChecks() {
        composeRule.enableAccessibilityChecks()
    }

    @Test
    fun coldStart_doesNotMountFocusedSearchField() {
        composeRule.onAllNodes(hasSetTextAction()).assertCountEquals(0)
    }

    @Test
    fun searchFilterAndCloseButton_passAccessibilityChecks() {
        val searchDesc = composeRule.activity.getString(R.string.cd_search)
        val filterHint = composeRule.activity.getString(R.string.text_filter_hint)

        val hasCollapsedSearch = composeRule.nodeCountWithDescription(searchDesc) > 0
        if (hasCollapsedSearch) {
            composeRule.onNodeWithContentDescription(searchDesc).performClick()
        } else {
            composeRule.onNodeWithText(filterHint).performClick()
        }

        val densityLabel = composeRule.activity.getString(R.string.text_screen_density)
        composeRule.onNode(hasSetTextAction()).performTextInput(densityLabel)
        composeRule.onNodeWithText(densityLabel, substring = true).assertIsDisplayed()

        val closeOrClear = if (hasCollapsedSearch) {
            composeRule.activity.getString(R.string.cd_close_search)
        } else {
            composeRule.activity.getString(R.string.cd_clear_search)
        }
        composeRule.onNodeWithContentDescription(closeOrClear).performClick()
        composeRule.onAllNodes(hasSetTextAction()).assertCountEquals(0)
    }

    @Test
    fun specDetailNavigation_displaysDescriptionAndPassesAccessibilityChecks() {
        val modelLabel = composeRule.activity.getString(R.string.text_model)
        composeRule.onNodeWithText(modelLabel).performClick()
        val whatItMeans = composeRule.activity.getString(R.string.detail_what_it_means)
        composeRule.onNodeWithText(whatItMeans).assertIsDisplayed()
    }
}

private fun ComposeTestRule.nodeCountWithDescription(label: String): Int =
    onAllNodes(hasContentDescription(label)).fetchSemanticsNodes().size
