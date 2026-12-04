package com.manihq.tripmate.android.viewmodel

import app.cash.turbine.test
import com.manihq.tripmate.core.ValidationError.Field
import com.manihq.tripmate.domain.calculation.ExpenseCalculator
import com.manihq.tripmate.domain.calculation.FixedRateCurrencyConverter
import com.manihq.tripmate.domain.model.Currency
import com.manihq.tripmate.domain.model.TripStatus
import com.manihq.tripmate.domain.usecase.AddExpenseUseCase
import com.manihq.tripmate.domain.usecase.CreateTripUseCase
import com.manihq.tripmate.domain.usecase.GetDestinationDetailsUseCase
import com.manihq.tripmate.domain.usecase.GetExpenseOverviewUseCase
import com.manihq.tripmate.domain.usecase.GetProfileUseCase
import com.manihq.tripmate.domain.usecase.GetTripDetailsUseCase
import com.manihq.tripmate.domain.usecase.GetTripsUseCase
import com.manihq.tripmate.domain.usecase.SearchDestinationsUseCase
import com.manihq.tripmate.domain.usecase.UpdateExpenseUseCase
import com.manihq.tripmate.domain.usecase.UpdateTripUseCase
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlinx.datetime.LocalDate
import org.junit.After
import org.junit.Before
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue

abstract class ViewModelTest {
    protected val dispatcher: TestDispatcher = StandardTestDispatcher()

    @Before fun setUpMain() = Dispatchers.setMain(dispatcher)
    @After fun tearDownMain() = Dispatchers.resetMain()
}

class TripsViewModelTest : ViewModelTest() {

    private val repository = FakeTripRepository(
        listOf(
            trip("past", LocalDate(2026, 1, 1), LocalDate(2026, 1, 5), TripStatus.COMPLETED),
            trip("later", LocalDate(2026, 6, 1), LocalDate(2026, 6, 5), TripStatus.UPCOMING),
            trip("now", LocalDate(2026, 2, 28), LocalDate(2026, 3, 3), TripStatus.ONGOING),
        ),
    )

    @Test
    fun upcomingShowsOngoingFirstThenBySoonest() = runTest(dispatcher) {
        val viewModel = TripsViewModel(GetTripsUseCase(repository))
        advanceUntilIdle()
        val content = assertIs<ContentState.Success<*>>(viewModel.state.value.content)
        assertEquals(listOf("now", "later"), (content.data as List<*>).map { (it as com.manihq.tripmate.domain.model.Trip).id })
    }

    @Test
    fun completedFilterShowsOnlyPastTrips() = runTest(dispatcher) {
        val viewModel = TripsViewModel(GetTripsUseCase(repository))
        viewModel.onEvent(TripsEvent.FilterSelected(TripFilter.COMPLETED))
        advanceUntilIdle()
        val content = assertIs<ContentState.Success<*>>(viewModel.state.value.content)
        assertEquals(listOf("past"), (content.data as List<*>).map { (it as com.manihq.tripmate.domain.model.Trip).id })
        assertEquals(TripFilter.COMPLETED, viewModel.state.value.filter)
    }

    @Test
    fun noTripsIsEmptyState() = runTest(dispatcher) {
        val viewModel = TripsViewModel(GetTripsUseCase(FakeTripRepository()))
        advanceUntilIdle()
        assertEquals(ContentState.Empty, viewModel.state.value.content)
    }
}

class CreateTripViewModelTest : ViewModelTest() {

    private val trips = FakeTripRepository()
    private val time = FixedTime()
    private val destinations = FakeDestinationRepository()

    private fun viewModel() = CreateTripViewModel(
        tripId = null,
        presetDestinationId = null,
        createTrip = CreateTripUseCase(trips, CountingIds(), time),
        updateTrip = UpdateTripUseCase(trips, time),
        getTripDetails = GetTripDetailsUseCase(trips, FakeItineraryRepository(), FakeExpenseRepository(), destinations, ExpenseCalculator(FixedRateCurrencyConverter())),
        searchDestinations = SearchDestinationsUseCase(destinations),
        getDestination = GetDestinationDetailsUseCase(destinations),
        getProfile = GetProfileUseCase(FakeProfileRepository(name = "Mani")),
    )

    @Test
    fun newTripIsPrefilledFromProfile() = runTest(dispatcher) {
        val vm = viewModel()
        advanceUntilIdle()
        assertEquals(listOf("Mani"), vm.state.value.travelers)
        assertEquals(Currency.EUR, vm.state.value.currency)
    }

    @Test
    fun savingAnIncompleteFormShowsFieldErrorsAndDoesNotNavigate() = runTest(dispatcher) {
        val vm = viewModel()
        advanceUntilIdle()
        vm.effects.test {
            vm.onEvent(TripFormEvent.Save)
            advanceUntilIdle()
            expectNoEvents()
        }
        val errors = vm.state.value.errors
        assertTrue(Field.TITLE in errors && Field.DESTINATION in errors && Field.START_DATE in errors)
        assertTrue(trips.trips.value.isEmpty())
    }

    @Test
    fun savingAValidFormCreatesTheTripAndEmitsSavedOnce() = runTest(dispatcher) {
        val vm = viewModel()
        advanceUntilIdle()
        vm.onEvent(TripFormEvent.DestinationChanged("Lisbon, Portugal"))
        vm.onEvent(TripFormEvent.TitleChanged("Lisbon weekend"))
        vm.onEvent(TripFormEvent.DatesChanged(LocalDate(2026, 5, 1), LocalDate(2026, 5, 4)))
        vm.onEvent(TripFormEvent.BudgetChanged("900"))
        vm.onEvent(TripFormEvent.TravelerDraftChanged("Aarav"))
        vm.onEvent(TripFormEvent.AddTraveler)

        vm.effects.test {
            vm.onEvent(TripFormEvent.Save)
            vm.onEvent(TripFormEvent.Save) // double tap must not create two trips
            advanceUntilIdle()
            val effect = assertIs<TripFormEffect.Saved>(awaitItem())
            assertTrue(effect.isNew)
            expectNoEvents()
        }
        val saved = trips.trips.value.single()
        assertEquals("Lisbon weekend", saved.title)
        assertEquals(listOf("Mani", "Aarav"), saved.travelers)
        assertEquals(90_000L, saved.totalBudget.minor)
    }
}

class AddExpenseViewModelTest : ViewModelTest() {

    private val trips = FakeTripRepository(listOf(trip("t1", LocalDate(2026, 4, 1), LocalDate(2026, 4, 5), TripStatus.UPCOMING)))
    private val expenses = FakeExpenseRepository()
    private val calculator = ExpenseCalculator(FixedRateCurrencyConverter())

    private fun viewModel() = AddExpenseViewModel(
        tripId = "t1",
        expenseId = null,
        getOverview = GetExpenseOverviewUseCase(trips, expenses, calculator),
        addExpense = AddExpenseUseCase(trips, expenses, CountingIds(), FixedTime()),
        updateExpense = UpdateExpenseUseCase(trips, expenses),
    )

    @Test
    fun defaultsComeFromTheTrip() = runTest(dispatcher) {
        val vm = viewModel()
        advanceUntilIdle()
        val state = vm.state.value
        assertEquals(Currency.EUR, state.currency)
        assertEquals("Mani", state.paidBy)
        assertEquals(setOf("Mani", "Aarav"), state.splitBetween)
    }

    @Test
    fun zeroAmountIsRejected() = runTest(dispatcher) {
        val vm = viewModel()
        advanceUntilIdle()
        vm.onEvent(ExpenseFormEvent.TitleChanged("Taxi"))
        vm.onEvent(ExpenseFormEvent.AmountChanged("0"))
        vm.onEvent(ExpenseFormEvent.Save)
        advanceUntilIdle()
        assertTrue(Field.AMOUNT in vm.state.value.errors)
        assertTrue(expenses.expenses.value.isEmpty())
    }

    @Test
    fun cannotDeselectTheLastParticipant() = runTest(dispatcher) {
        val vm = viewModel()
        advanceUntilIdle()
        vm.onEvent(ExpenseFormEvent.SplitToggled("Mani"))
        vm.onEvent(ExpenseFormEvent.SplitToggled("Aarav"))
        assertEquals(setOf("Aarav"), vm.state.value.splitBetween)
    }

    @Test
    fun validExpenseIsSavedWithTheChosenSplit() = runTest(dispatcher) {
        val vm = viewModel()
        advanceUntilIdle()
        vm.onEvent(ExpenseFormEvent.TitleChanged("Museum"))
        vm.onEvent(ExpenseFormEvent.AmountChanged("24.50"))
        vm.onEvent(ExpenseFormEvent.SplitToggled("Aarav"))
        vm.effects.test {
            vm.onEvent(ExpenseFormEvent.Save)
            advanceUntilIdle()
            assertEquals(ExpenseFormEffect.Saved, awaitItem())
        }
        val expense = expenses.expenses.value.single()
        assertEquals(2_450L, expense.amount.minor)
        assertEquals(listOf("Mani"), expense.splitBetween)
    }
}
