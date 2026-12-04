package com.manihq.tripmate.ios

import com.manihq.tripmate.core.AppResult
import com.manihq.tripmate.data.remote.ApiConfig
import com.manihq.tripmate.di.initKoin
import com.manihq.tripmate.domain.model.Currency
import com.manihq.tripmate.domain.model.Destination
import com.manihq.tripmate.domain.model.Expense
import com.manihq.tripmate.domain.model.HomeOverview
import com.manihq.tripmate.domain.model.ItineraryDay
import com.manihq.tripmate.domain.model.ItineraryItem
import com.manihq.tripmate.domain.model.SavedPlace
import com.manihq.tripmate.domain.model.ThemeMode
import com.manihq.tripmate.domain.model.Trip
import com.manihq.tripmate.domain.model.TripDetails
import com.manihq.tripmate.domain.model.UserProfile
import com.manihq.tripmate.domain.usecase.AddExpenseUseCase
import com.manihq.tripmate.domain.usecase.AddItineraryItemUseCase
import com.manihq.tripmate.domain.usecase.CreateTripUseCase
import com.manihq.tripmate.domain.usecase.DeleteExpenseUseCase
import com.manihq.tripmate.domain.usecase.DeleteItineraryItemUseCase
import com.manihq.tripmate.domain.usecase.DeleteTripUseCase
import com.manihq.tripmate.domain.usecase.ExpenseOverview
import com.manihq.tripmate.domain.usecase.GetDestinationDetailsUseCase
import com.manihq.tripmate.domain.usecase.GetExpenseOverviewUseCase
import com.manihq.tripmate.domain.usecase.GetHomeOverviewUseCase
import com.manihq.tripmate.domain.usecase.GetItineraryUseCase
import com.manihq.tripmate.domain.usecase.GetProfileUseCase
import com.manihq.tripmate.domain.usecase.GetSavedDestinationsUseCase
import com.manihq.tripmate.domain.usecase.GetTripDetailsUseCase
import com.manihq.tripmate.domain.usecase.GetTripsUseCase
import com.manihq.tripmate.domain.usecase.InitializeAppUseCase
import com.manihq.tripmate.domain.usecase.RefreshDestinationsUseCase
import com.manihq.tripmate.domain.usecase.RemoveSavedDestinationUseCase
import com.manihq.tripmate.domain.usecase.ReorderItineraryUseCase
import com.manihq.tripmate.domain.usecase.SaveDestinationUseCase
import com.manihq.tripmate.domain.usecase.SavedDestination
import com.manihq.tripmate.domain.usecase.SearchDestinationsUseCase
import com.manihq.tripmate.domain.usecase.ToggleSavedDestinationUseCase
import com.manihq.tripmate.domain.usecase.UpdateExpenseUseCase
import com.manihq.tripmate.domain.usecase.UpdateItineraryItemUseCase
import com.manihq.tripmate.domain.usecase.UpdateProfileUseCase
import com.manihq.tripmate.domain.usecase.UpdateTripUseCase
import com.manihq.tripmate.domain.validation.ExpenseInput
import com.manihq.tripmate.domain.validation.ItineraryInput
import com.manihq.tripmate.domain.validation.TripInput
import com.manihq.tripmate.domain.export.CsvExport
import com.manihq.tripmate.domain.platform.GeoMath
import com.manihq.tripmate.domain.platform.GeoPoint
import com.manihq.tripmate.domain.platform.NearbyDestination
import com.manihq.tripmate.domain.platform.TripReminderScheduler
import com.manihq.tripmate.domain.usecase.ExportExpensesCsvUseCase
import com.manihq.tripmate.domain.usecase.GetNearbyDestinationsUseCase
import com.manihq.tripmate.domain.usecase.TripReminderSync
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.cancel
import org.koin.core.component.KoinComponent
import org.koin.core.component.inject
import org.koin.dsl.module

/** Called once from TripMateApp.init with values read from Info.plist (configured through an xcconfig). */
object IosKoin {
    private var started = false

    /**
     * [reminderScheduler] is implemented in Swift with UserNotifications (IOSTripReminderScheduler.swift) and
     * injected here, so shared code decides *which* reminders exist and iOS decides *how* they are delivered.
     */
    fun start(baseUrl: String, apiKey: String, enableLogging: Boolean, reminderScheduler: TripReminderScheduler) {
        if (started) return
        initKoin(ApiConfig(baseUrl = baseUrl, apiKey = apiKey, enableLogging = enableLogging)) {
            modules(module { single<TripReminderScheduler> { reminderScheduler } })
        }
        started = true
    }
}

/**
 * The single Swift-facing entry point to shared business logic. It only delegates to use cases; it holds no
 * logic of its own. Flows are returned wrapped so Swift can subscribe and cancel; suspend functions are
 * exported by Kotlin/Native as Swift `async` functions and must be called from the main actor.
 */
class SharedFacade : KoinComponent {

    private val initializeAppUseCase: InitializeAppUseCase by inject()
    private val homeOverviewUseCase: GetHomeOverviewUseCase by inject()
    private val profileUseCase: GetProfileUseCase by inject()
    private val updateProfileUseCase: UpdateProfileUseCase by inject()

    private val getTripsUseCase: GetTripsUseCase by inject()
    private val tripDetailsUseCase: GetTripDetailsUseCase by inject()
    private val createTripUseCase: CreateTripUseCase by inject()
    private val updateTripUseCase: UpdateTripUseCase by inject()
    private val deleteTripUseCase: DeleteTripUseCase by inject()

    private val itineraryUseCase: GetItineraryUseCase by inject()
    private val addItineraryItemUseCase: AddItineraryItemUseCase by inject()
    private val updateItineraryItemUseCase: UpdateItineraryItemUseCase by inject()
    private val deleteItineraryItemUseCase: DeleteItineraryItemUseCase by inject()
    private val reorderItineraryUseCase: ReorderItineraryUseCase by inject()

    private val expenseOverviewUseCase: GetExpenseOverviewUseCase by inject()
    private val addExpenseUseCase: AddExpenseUseCase by inject()
    private val updateExpenseUseCase: UpdateExpenseUseCase by inject()
    private val deleteExpenseUseCase: DeleteExpenseUseCase by inject()

    private val searchDestinationsUseCase: SearchDestinationsUseCase by inject()
    private val destinationDetailsUseCase: GetDestinationDetailsUseCase by inject()
    private val refreshDestinationsUseCase: RefreshDestinationsUseCase by inject()
    private val saveDestinationUseCase: SaveDestinationUseCase by inject()
    private val removeSavedDestinationUseCase: RemoveSavedDestinationUseCase by inject()
    private val toggleSavedUseCase: ToggleSavedDestinationUseCase by inject()
    private val savedDestinationsUseCase: GetSavedDestinationsUseCase by inject()
    private val nearbyDestinationsUseCase: GetNearbyDestinationsUseCase by inject()
    private val exportExpensesUseCase: ExportExpensesCsvUseCase by inject()
    private val reminderSync: TripReminderSync by inject()

    // App
    suspend fun initializeApp(): AppResult<Unit> = initializeAppUseCase()
    fun observeHome(): FlowWrapper<HomeOverview> = homeOverviewUseCase().wrap()
    fun observeProfile(): FlowWrapper<UserProfile> = profileUseCase().wrap()
    suspend fun setProfileName(name: String): AppResult<UserProfile> = updateProfileUseCase.setName(name)
    suspend fun setHomeCurrency(currency: Currency): AppResult<UserProfile> = updateProfileUseCase.setHomeCurrency(currency)
    suspend fun setThemeMode(mode: ThemeMode): AppResult<UserProfile> = updateProfileUseCase.setThemeMode(mode)
    suspend fun setNotificationsEnabled(enabled: Boolean): AppResult<UserProfile> = updateProfileUseCase.setNotificationsEnabled(enabled)
    suspend fun completeOnboarding(name: String): AppResult<UserProfile> = updateProfileUseCase.completeOnboarding(name)

    // Trips
    fun observeTrips(): FlowWrapper<List<Trip>> = getTripsUseCase().wrap()
    fun observeTripDetails(tripId: String): NullableFlowWrapper<TripDetails> = tripDetailsUseCase(tripId).wrapNullable()
    suspend fun createTrip(input: TripInput): AppResult<Trip> = createTripUseCase.invoke(input)
    suspend fun updateTrip(tripId: String, input: TripInput): AppResult<Trip> = updateTripUseCase.invoke(tripId, input)
    suspend fun deleteTrip(tripId: String): AppResult<Unit> = deleteTripUseCase.invoke(tripId)

    // Itinerary
    fun observeItinerary(tripId: String): FlowWrapper<List<ItineraryDay>> = itineraryUseCase(tripId).wrap()
    suspend fun addItineraryItem(input: ItineraryInput): AppResult<ItineraryItem> = addItineraryItemUseCase.invoke(input)
    suspend fun updateItineraryItem(itemId: String, input: ItineraryInput): AppResult<ItineraryItem> = updateItineraryItemUseCase.invoke(itemId, input)
    suspend fun deleteItineraryItem(itemId: String): AppResult<Unit> = deleteItineraryItemUseCase.invoke(itemId)
    suspend fun moveItineraryItem(day: ItineraryDay, fromIndex: Int, toIndex: Int): AppResult<Unit> = reorderItineraryUseCase(day, fromIndex, toIndex)

    // Expenses
    fun observeExpenseOverview(tripId: String): FlowWrapper<ExpenseOverview> = expenseOverviewUseCase(tripId).wrap()
    suspend fun addExpense(input: ExpenseInput): AppResult<Expense> = addExpenseUseCase.invoke(input)
    suspend fun updateExpense(expenseId: String, input: ExpenseInput): AppResult<Expense> = updateExpenseUseCase.invoke(expenseId, input)
    suspend fun deleteExpense(expenseId: String): AppResult<Unit> = deleteExpenseUseCase.invoke(expenseId)

    // Destinations
    fun observeDestinations(query: String): FlowWrapper<List<Destination>> = searchDestinationsUseCase(query).wrap()
    fun observeDestination(destinationId: String): NullableFlowWrapper<Destination> = destinationDetailsUseCase(destinationId).wrapNullable()
    fun observeSavedDestinations(): FlowWrapper<List<SavedDestination>> = savedDestinationsUseCase().wrap()
    suspend fun refreshDestinations(): AppResult<Int> = refreshDestinationsUseCase.invoke()
    suspend fun saveDestination(destination: Destination): AppResult<SavedPlace> = saveDestinationUseCase.invoke(destination)
    suspend fun removeSavedDestination(destinationId: String): AppResult<Unit> = removeSavedDestinationUseCase.invoke(destinationId)
    suspend fun toggleSavedDestination(destination: Destination): AppResult<Boolean> = toggleSavedUseCase(destination)
    fun observeNearbyDestinations(latitude: Double, longitude: Double): FlowWrapper<List<NearbyDestination>> =
        nearbyDestinationsUseCase(GeoPoint(latitude, longitude)).wrap()

    // Platform features
    suspend fun exportExpensesCsv(tripId: String): AppResult<CsvExport> = exportExpensesUseCase(tripId)

    /** Starts keeping notifications in sync with trips and settings for the app's lifetime. */
    fun startReminderSync(): Cancellable {
        val scope = MainScope()
        reminderSync.start(scope)
        return object : Cancellable {
            override fun cancel() = scope.cancel()
        }
    }

    fun formatDistance(km: Double): String = GeoMath.formatDistance(km)
}
