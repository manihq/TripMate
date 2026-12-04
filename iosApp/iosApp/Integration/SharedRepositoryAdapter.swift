import Foundation
import Shared

/// Swift-friendly façade over the shared use cases: typed `async` functions returning `Result`, and typed
/// streams. Views and view models depend on this protocol so they can be tested with a fake.
@MainActor
protocol TripMateRepository: AnyObject {
    func initialize() async -> Result<Void, SharedError>

    func home() -> AsyncThrowingStream<HomeOverview, Error>
    func profile() -> AsyncThrowingStream<UserProfile, Error>
    func completeOnboarding(name: String) async -> Result<Void, SharedError>
    func setName(_ name: String) async -> Result<Void, SharedError>
    func setHomeCurrency(_ currency: Shared.Currency) async -> Result<Void, SharedError>
    func setThemeMode(_ mode: ThemeMode) async -> Result<Void, SharedError>
    func setNotificationsEnabled(_ enabled: Bool) async -> Result<Void, SharedError>

    func trips() -> AsyncThrowingStream<[Trip], Error>
    func tripDetails(id: String) -> AsyncThrowingStream<TripDetails?, Error>
    func createTrip(_ input: TripInput) async -> Result<Trip, SharedError>
    func updateTrip(id: String, input: TripInput) async -> Result<Trip, SharedError>
    func deleteTrip(id: String) async -> Result<Void, SharedError>

    func itinerary(tripId: String) -> AsyncThrowingStream<[ItineraryDay], Error>
    func addActivity(_ input: ItineraryInput) async -> Result<Void, SharedError>
    func updateActivity(id: String, input: ItineraryInput) async -> Result<Void, SharedError>
    func deleteActivity(id: String) async -> Result<Void, SharedError>
    func moveActivity(day: ItineraryDay, from: Int, to: Int) async -> Result<Void, SharedError>

    func expenseOverview(tripId: String) -> AsyncThrowingStream<ExpenseOverview, Error>
    func addExpense(_ input: ExpenseInput) async -> Result<Void, SharedError>
    func updateExpense(id: String, input: ExpenseInput) async -> Result<Void, SharedError>
    func deleteExpense(id: String) async -> Result<Void, SharedError>

    func destinations(query: String) -> AsyncThrowingStream<[Destination], Error>
    func destination(id: String) -> AsyncThrowingStream<Destination?, Error>
    func savedDestinations() -> AsyncThrowingStream<[SavedDestination], Error>
    func refreshDestinations() async -> Result<Void, SharedError>
    func toggleSaved(_ destination: Destination) async -> Result<Bool, SharedError>
    func removeSaved(destinationId: String) async -> Result<Void, SharedError>

    func nearbyDestinations(latitude: Double, longitude: Double) -> AsyncThrowingStream<[NearbyDestination], Error>
    func exportExpensesCsv(tripId: String) async -> Result<URL, SharedError>
}

/// Production implementation backed by the Kotlin `SharedFacade`.
@MainActor
final class SharedRepositoryAdapter: TripMateRepository {
    private let facade: SharedFacade

    init(facade: SharedFacade = SharedModuleProvider.shared.facade) {
        self.facade = facade
    }

    // MARK: - Result conversion

    /// Converts a Kotlin `AppResult` (or a thrown Kotlin exception) into a Swift `Result`.
    private func run<T: AnyObject, R>(_ call: () async throws -> AppResult<T>, transform: (T) -> R) async -> Result<R, SharedError> {
        do {
            let result = try await call()
            if let error = result.errorOrNull() {
                return .failure(SharedErrorMapper.map(error))
            }
            if let value = result.getOrNull() {
                return .success(transform(value))
            }
            return .failure(SharedError(kind: .unknown, message: "Something went wrong. Please try again."))
        } catch {
            return .failure(SharedErrorMapper.map(error) ?? SharedError(kind: .unknown, message: "Cancelled"))
        }
    }

    private func runVoid<T: AnyObject>(_ call: () async throws -> AppResult<T>) async -> Result<Void, SharedError> {
        await run(call) { _ in () }
    }

    // MARK: - App & profile

    func initialize() async -> Result<Void, SharedError> { await runVoid { try await facade.initializeApp() } }
    func home() -> AsyncThrowingStream<HomeOverview, Error> { SharedStateAdapter.stream(facade.observeHome()) }
    func profile() -> AsyncThrowingStream<UserProfile, Error> { SharedStateAdapter.stream(facade.observeProfile()) }
    func completeOnboarding(name: String) async -> Result<Void, SharedError> { await runVoid { try await facade.completeOnboarding(name: name) } }
    func setName(_ name: String) async -> Result<Void, SharedError> { await runVoid { try await facade.setProfileName(name: name) } }
    func setHomeCurrency(_ currency: Shared.Currency) async -> Result<Void, SharedError> { await runVoid { try await facade.setHomeCurrency(currency: currency) } }
    func setThemeMode(_ mode: ThemeMode) async -> Result<Void, SharedError> { await runVoid { try await facade.setThemeMode(mode: mode) } }
    func setNotificationsEnabled(_ enabled: Bool) async -> Result<Void, SharedError> { await runVoid { try await facade.setNotificationsEnabled(enabled: enabled) } }

    // MARK: - Trips

    func trips() -> AsyncThrowingStream<[Trip], Error> { SharedStateAdapter.listStream(facade.observeTrips()) }
    func tripDetails(id: String) -> AsyncThrowingStream<TripDetails?, Error> { SharedStateAdapter.stream(facade.observeTripDetails(tripId: id)) }
    func createTrip(_ input: TripInput) async -> Result<Trip, SharedError> { await run({ try await facade.createTrip(input: input) }) { $0 } }
    func updateTrip(id: String, input: TripInput) async -> Result<Trip, SharedError> { await run({ try await facade.updateTrip(tripId: id, input: input) }) { $0 } }
    func deleteTrip(id: String) async -> Result<Void, SharedError> { await runVoid { try await facade.deleteTrip(tripId: id) } }

    // MARK: - Itinerary

    func itinerary(tripId: String) -> AsyncThrowingStream<[ItineraryDay], Error> { SharedStateAdapter.listStream(facade.observeItinerary(tripId: tripId)) }
    func addActivity(_ input: ItineraryInput) async -> Result<Void, SharedError> { await runVoid { try await facade.addItineraryItem(input: input) } }
    func updateActivity(id: String, input: ItineraryInput) async -> Result<Void, SharedError> { await runVoid { try await facade.updateItineraryItem(itemId: id, input: input) } }
    func deleteActivity(id: String) async -> Result<Void, SharedError> { await runVoid { try await facade.deleteItineraryItem(itemId: id) } }
    func moveActivity(day: ItineraryDay, from: Int, to: Int) async -> Result<Void, SharedError> {
        await runVoid { try await facade.moveItineraryItem(day: day, fromIndex: Int32(from), toIndex: Int32(to)) }
    }

    // MARK: - Expenses

    func expenseOverview(tripId: String) -> AsyncThrowingStream<ExpenseOverview, Error> { SharedStateAdapter.stream(facade.observeExpenseOverview(tripId: tripId)) }
    func addExpense(_ input: ExpenseInput) async -> Result<Void, SharedError> { await runVoid { try await facade.addExpense(input: input) } }
    func updateExpense(id: String, input: ExpenseInput) async -> Result<Void, SharedError> { await runVoid { try await facade.updateExpense(expenseId: id, input: input) } }
    func deleteExpense(id: String) async -> Result<Void, SharedError> { await runVoid { try await facade.deleteExpense(expenseId: id) } }

    // MARK: - Destinations

    func destinations(query: String) -> AsyncThrowingStream<[Destination], Error> { SharedStateAdapter.listStream(facade.observeDestinations(query: query)) }
    func destination(id: String) -> AsyncThrowingStream<Destination?, Error> { SharedStateAdapter.stream(facade.observeDestination(destinationId: id)) }
    func savedDestinations() -> AsyncThrowingStream<[SavedDestination], Error> { SharedStateAdapter.listStream(facade.observeSavedDestinations()) }
    func refreshDestinations() async -> Result<Void, SharedError> { await runVoid { try await facade.refreshDestinations() } }
    func toggleSaved(_ destination: Destination) async -> Result<Bool, SharedError> {
        await run({ try await facade.toggleSavedDestination(destination: destination) }) { $0.boolValue }
    }
    func removeSaved(destinationId: String) async -> Result<Void, SharedError> { await runVoid { try await facade.removeSavedDestination(destinationId: destinationId) } }

    // MARK: - Platform features

    func nearbyDestinations(latitude: Double, longitude: Double) -> AsyncThrowingStream<[NearbyDestination], Error> {
        SharedStateAdapter.listStream(facade.observeNearbyDestinations(latitude: latitude, longitude: longitude))
    }

    func exportExpensesCsv(tripId: String) async -> Result<URL, SharedError> {
        let result = await run({ try await facade.exportExpensesCsv(tripId: tripId) }) { $0 }
        switch result {
        case let .success(export):
            do { return .success(try CsvFileWriter.write(export)) } catch {
                return .failure(SharedError(kind: .unknown, message: "Couldn't create the export file."))
            }
        case let .failure(error):
            return .failure(error)
        }
    }
}
