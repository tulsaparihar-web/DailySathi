package com.parihardigitallabs.dailysathi

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsSelected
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
        composeRule.onNodeWithText("Home").assertIsDisplayed()
        composeRule.onNodeWithText("Repair").assertIsDisplayed()
        composeRule.onNodeWithText("Marketplace").assertIsDisplayed()
        composeRule.onNodeWithText("More").assertIsDisplayed()
        composeRule.onNodeWithText("Home").assertIsSelected()
    }

    @Test
    fun primaryDestinationsCanBeOpened() {
        composeRule.onNodeWithText("Repair").performClick()
        composeRule.onNodeWithText("Repair").assertIsSelected()

        composeRule.onNodeWithText("Marketplace").performClick()
        composeRule.onNodeWithText("Marketplace").assertIsSelected()

        composeRule.onNodeWithText("More").performClick()
        composeRule.onNodeWithText("More").assertIsSelected()

        composeRule.onNodeWithText("Home").performClick()
        composeRule.onNodeWithText("Home").assertIsSelected()
    }
}
