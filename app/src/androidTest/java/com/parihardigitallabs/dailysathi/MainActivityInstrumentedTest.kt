package com.parihardigitallabs.dailysathi

import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.assertExists
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import org.junit.Rule
import org.junit.Test

class MainActivityInstrumentedTest {
    @get:Rule
    val composeRule = createAndroidComposeRule<MainActivity>()

    @Test
    fun launchesAndShowsPrimaryNavigation() {
        composeRule.onNodeWithText("Home").assertExists()
        composeRule.onNodeWithText("Repair").assertExists()
        composeRule.onNodeWithText("Marketplace").assertExists()
        composeRule.onNodeWithText("More").assertExists()
        composeRule.onNodeWithText("Home").assertIsSelected()
    }

    @Test
    fun primaryDestinationsCanBeOpened() {
        composeRule.onNodeWithText("Repair").performClick().assertIsSelected()
        composeRule.onNodeWithText("Marketplace").performClick().assertIsSelected()
        composeRule.onNodeWithText("More").performClick().assertIsSelected()
        composeRule.onNodeWithText("Home").performClick().assertIsSelected()
    }
}
