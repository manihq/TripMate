package com.manihq.tripmate.android

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.FlightTakeoff
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.manihq.tripmate.android.components.BudgetCard
import com.manihq.tripmate.android.components.EmptyState
import com.manihq.tripmate.android.components.SaveButton
import com.manihq.tripmate.android.components.TripCard
import com.manihq.tripmate.android.theme.TripMateTheme
import com.manihq.tripmate.domain.model.BudgetSummary
import com.manihq.tripmate.domain.model.Currency
import com.manihq.tripmate.domain.model.Money
import com.manihq.tripmate.domain.model.Trip
import com.manihq.tripmate.domain.model.TripStatus
import kotlinx.datetime.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ComponentsUiTest {

    @get:Rule val compose = createComposeRule()

    private val trip = Trip(
        id = "t", title = "Autumn in Kyoto", description = "", destination = "Kyoto, Japan", destinationId = null,
        startDate = LocalDate(2026, 11, 1), endDate = LocalDate(2026, 11, 5), coverImage = null,
        totalBudget = Money(450_000, Currency.JPY), travelers = listOf("A"), status = TripStatus.UPCOMING, createdAt = 0,
    )

    @Test
    fun tripCardShowsTitleStatusAndHandlesClicks() {
        var clicks = 0
        compose.setContent { TripMateTheme { TripCard(trip, onClick = { clicks++ }) } }
        compose.onNodeWithText("Autumn in Kyoto").assertIsDisplayed()
        compose.onNodeWithText("Upcoming").assertIsDisplayed()
        compose.onNodeWithText("Autumn in Kyoto").performClick()
        assertEquals(1, clicks)
    }

    @Test
    fun emptyStateActionIsClickable() {
        var tapped = false
        compose.setContent {
            TripMateTheme { EmptyState(Icons.Outlined.FlightTakeoff, "No trips planned yet", "Create one", actionLabel = "Plan a trip", onAction = { tapped = true }) }
        }
        compose.onNodeWithText("Plan a trip").performClick()
        assertTrue(tapped)
    }

    @Test
    fun saveButtonExposesAccessibleLabel() {
        compose.setContent { TripMateTheme { SaveButton(isSaved = false, name = "Kyoto", onToggle = {}) } }
        compose.onNodeWithContentDescription("Save Kyoto").assertIsDisplayed()
    }

    @Test
    fun budgetCardShowsOverBudgetWarning() {
        compose.setContent { TripMateTheme { BudgetCard(BudgetSummary(Money(10_000, Currency.USD), Money(12_500, Currency.USD))) } }
        compose.onNodeWithText("Over budget by $25.00").assertIsDisplayed()
        compose.onNodeWithText("125% used").assertIsDisplayed()
    }
}
