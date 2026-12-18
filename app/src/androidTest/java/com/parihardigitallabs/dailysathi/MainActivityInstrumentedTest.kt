package com.parihardigitallabs.dailysathi

import androidx.compose.ui.semantics.Role
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.createAndroidComposeRule
import androidx.compose.ui.test.hasRole
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onNode
import androidx.compose.ui.test.performClick
import org.junit.Rule
import org.junit.Test

class MainActivityInstrumentedTest {
    @get:Rule
    val composeRule = createAndroidComposeRule<MainActivity>()

    private fun navigationTab(label: String) =
        hasText(label, substring = false) and hasRole(Role.Tab)

    @Test
    fun launchesAndShowsPrimaryNavigation() {
        composeRule.onNode(navigationTab("Home")).assertIsDisplayed()
        composeRule.onNode(navigationTab("Repair")).assertIsDisplayed()
        composeRule.onNode(navigationTab("Marketplace")).assertIsDisplayed()
        composeRule.onNode(navigationTab("More")).assertIsDisplayed()
        composeRule.onNode(navigationTab("Home")).assertIsSelected()
    }

    @Test
    fun primaryDestinationsCanBeOpened() {
        composeRule.onNode(navigationTab("Repair")).performClick()
        composeRule.onNode(navigationTab("Repair")).assertIsSelected()

        composeRule.onNode(navigationTab("Marketplace")).performClick()
        composeRule.onNode(navigationTab("Marketplace")).assertIsSelected()

        composeRule.onNode(navigationTab("More")).performClick()
        composeRule.onNode(navigationTab("More")).assertIsSelected()

        composeRule.onNode(navigationTab("Home")).performClick()
        composeRule.onNode(navigationTab("Home")).assertIsSelected()
    }
}
