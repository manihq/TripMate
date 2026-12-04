package com.manihq.tripmate.android

import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * End-to-end flows through the real app (real Koin graph, SQLite database and seed data) on a device or
 * emulator. CI runs these on an Android emulator in .github/workflows/screenshots.yml.
 */
@OptIn(ExperimentalTestApi::class)
@RunWith(AndroidJUnit4::class)
class AppFlowsTest {

    @get:Rule val compose = createAndroidComposeRule<MainActivity>()

    private val timeout = 15_000L

    private fun tab(label: String) = hasText(label) and SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Tab)

    /** Gets past onboarding on a fresh install; does nothing once it has been completed. */
    private fun reachHome() {
        compose.waitUntil(timeout) {
            compose.onAllNodes(tab("Home")).fetchSemanticsNodes().isNotEmpty() ||
                compose.onAllNodes(hasText("Skip")).fetchSemanticsNodes().isNotEmpty()
        }
        if (compose.onAllNodes(hasText("Skip")).fetchSemanticsNodes().isNotEmpty()) {
            compose.onNodeWithText("Skip").performClick()
            compose.waitUntilAtLeastOneExists(hasText("What should we call you?"), timeout)
            compose.onNodeWithText("What should we call you?").performTextInput("Test")
            compose.onNodeWithText("Get started").performClick()
        }
        compose.waitUntilAtLeastOneExists(tab("Home"), timeout)
    }

    @Test
    fun addingAnExpenseToATripShowsItOnTheTrip() {
        reachHome()
        compose.onNode(tab("Trips")).performClick()
        compose.waitUntilAtLeastOneExists(hasText("Autumn in Kyoto") and hasClickAction(), timeout)
        compose.onNode(hasText("Autumn in Kyoto") and hasClickAction()).performClick()

        compose.waitUntilAtLeastOneExists(hasText("Budget"), timeout)
        compose.onNode(hasScrollAction()).performScrollToNode(hasText("Add"))
        compose.onNode(hasText("Add") and hasClickAction()).performClick()

        compose.waitUntilAtLeastOneExists(hasText("New expense"), timeout)
        compose.onNodeWithText("Amount").performTextInput("1200")
        compose.onNodeWithText("What was it for?").performTextInput("Taxi to Kiyomizu")
        compose.onNode(hasText("Save") and hasClickAction()).performClick()

        compose.waitUntilAtLeastOneExists(hasText("Budget"), timeout)
        compose.onNode(hasScrollAction()).performScrollToNode(hasText("Taxi to Kiyomizu"))
        compose.waitUntilAtLeastOneExists(hasText("Taxi to Kiyomizu"), timeout)
    }

    @Test
    fun savingADestinationAddsItToSavedPlaces() {
        reachHome()
        compose.onNode(tab("Explore")).performClick()
        compose.waitUntilAtLeastOneExists(hasText("Hand-picked places for your next trip"), timeout)

        val save = hasContentDescription("Save Santorini")
        val alreadySaved = hasContentDescription("Remove Santorini from saved")
        compose.onNode(hasScrollAction()).performScrollToNode(save or alreadySaved)
        if (compose.onAllNodes(save).fetchSemanticsNodes().isNotEmpty()) {
            compose.onNode(save).performClick()
            compose.waitUntilAtLeastOneExists(alreadySaved, timeout)
        }

        compose.onNode(tab("Saved")).performClick()
        compose.waitUntilAtLeastOneExists(hasText("Santorini"), timeout)
    }
}
