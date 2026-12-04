import XCTest
import Shared
@testable import TripMate

/// A repository that never touches Kotlin storage: streams finish immediately and writes record their input.
@MainActor
final class FakeRepository: TripMateRepository {
    var savedNames: [String] = []

    private func empty<T>() -> AsyncThrowingStream<T, Error> { AsyncThrowingStream { $0.finish() } }
    private let unsupported = SharedError(kind: .unknown, message: "unsupported in fake")

    func initialize() async -> Result<Void, SharedError> { .success(()) }
    func home() -> AsyncThrowingStream<HomeOverview, Error> { empty() }
    func profile() -> AsyncThrowingStream<UserProfile, Error> { empty() }
    func completeOnboarding(name: String) async -> Result<Void, SharedError> { savedNames.append(name); return .success(()) }
    func setName(_ name: String) async -> Result<Void, SharedError> { savedNames.append(name); return .success(()) }
    func setHomeCurrency(_ currency: Shared.Currency) async -> Result<Void, SharedError> { .success(()) }
    func setThemeMode(_ mode: ThemeMode) async -> Result<Void, SharedError> { .success(()) }
    func setNotificationsEnabled(_ enabled: Bool) async -> Result<Void, SharedError> { .success(()) }
    func trips() -> AsyncThrowingStream<[Trip], Error> { empty() }
    func tripDetails(id: String) -> AsyncThrowingStream<TripDetails?, Error> { empty() }
    func createTrip(_ input: TripInput) async -> Result<Trip, SharedError> { .failure(unsupported) }
    func updateTrip(id: String, input: TripInput) async -> Result<Trip, SharedError> { .failure(unsupported) }
    func deleteTrip(id: String) async -> Result<Void, SharedError> { .success(()) }
    func itinerary(tripId: String) -> AsyncThrowingStream<[ItineraryDay], Error> { empty() }
    func addActivity(_ input: ItineraryInput) async -> Result<Void, SharedError> { .success(()) }
    func updateActivity(id: String, input: ItineraryInput) async -> Result<Void, SharedError> { .success(()) }
    func deleteActivity(id: String) async -> Result<Void, SharedError> { .success(()) }
    func moveActivity(day: ItineraryDay, from: Int, to: Int) async -> Result<Void, SharedError> { .success(()) }
    func expenseOverview(tripId: String) -> AsyncThrowingStream<ExpenseOverview, Error> { empty() }
    func addExpense(_ input: ExpenseInput) async -> Result<Void, SharedError> { .success(()) }
    func updateExpense(id: String, input: ExpenseInput) async -> Result<Void, SharedError> { .success(()) }
    func deleteExpense(id: String) async -> Result<Void, SharedError> { .success(()) }
    func destinations(query: String) -> AsyncThrowingStream<[Destination], Error> { empty() }
    func destination(id: String) -> AsyncThrowingStream<Destination?, Error> { empty() }
    func savedDestinations() -> AsyncThrowingStream<[SavedDestination], Error> { empty() }
    func refreshDestinations() async -> Result<Void, SharedError> { .success(()) }
    func toggleSaved(_ destination: Destination) async -> Result<Bool, SharedError> { .success(true) }
    func removeSaved(destinationId: String) async -> Result<Void, SharedError> { .success(()) }
    func nearbyDestinations(latitude: Double, longitude: Double) -> AsyncThrowingStream<[NearbyDestination], Error> { empty() }
    func exportExpensesCsv(tripId: String) async -> Result<URL, SharedError> { .failure(unsupported) }
}

final class SharedErrorMapperTests: XCTestCase {

    func testValidationErrorsAreKeyedByField() {
        let error = AppError.Validation(errors: [
            ValidationError(field: .amount, message: "Enter an amount."),
            ValidationError(field: .amount, message: "Second message is ignored."),
            ValidationError(field: .paidBy, message: "Choose who paid."),
        ])
        let mapped = SharedErrorMapper.map(error)
        XCTAssertEqual(mapped.kind, .validation)
        XCTAssertEqual(mapped.fieldErrors["AMOUNT"], "Enter an amount.")
        XCTAssertEqual(mapped.fieldErrors["PAID_BY"], "Choose who paid.")
        XCTAssertEqual(mapped.message, "Enter an amount.")
    }

    func testNotFoundUsesUserSafeMessage() {
        let mapped = SharedErrorMapper.map(AppError.NotFound(entity: "trip", id: "42"))
        XCTAssertEqual(mapped.kind, .notFound)
        XCTAssertEqual(mapped.message, "This trip no longer exists.")
    }

    func testCancellationIsNotShownAsAnError() {
        XCTAssertNil(SharedErrorMapper.map(CancellationError() as Error))
    }
}

final class BridgeAndFormatTests: XCTestCase {

    func testLocalDateRoundTripKeepsTheCalendarDay() {
        let components = DateComponents(year: 2026, month: 11, day: 3, hour: 23, minute: 30)
        let date = Calendar.current.date(from: components)!
        let local = DateBridge.localDate(from: date)
        let back = DateBridge.date(from: local)
        XCTAssertEqual(Calendar.current.dateComponents([.year, .month, .day], from: back), DateComponents(year: 2026, month: 11, day: 3))
    }

    func testLocalTimeConversion() {
        let date = Calendar.current.date(bySettingHour: 14, minute: 45, second: 0, of: Date())!
        let time = DateBridge.localTime(from: date)
        XCTAssertEqual(Shared.DateBridge.shared.hour(time: time), 14)
        XCTAssertEqual(Shared.DateBridge.shared.minute(time: time), 45)
    }

    func testMoneyFormattingMatchesSharedFormatter() {
        XCTAssertEqual(Format.money(Money(minor: 123_456, currency: .usd)), "$1,234.56")
        XCTAssertEqual(Format.money(Money(minor: 450_000, currency: .jpy)), "¥450,000")
        XCTAssertEqual(Format.moneyCompact(Money(minor: 1_250_000, currency: .usd)), "$12.5K")
    }

    func testTimeRangeFormatting() {
        let nine = Shared.DateBridge.shared.time(hour: 9, minute: 0)
        XCTAssertNil(Format.timeRange(nil, nil))
        XCTAssertNotNil(Format.timeRange(nine, nil))
    }
}

@MainActor
final class FormModelTests: XCTestCase {

    func testExpenseSplitKeepsAtLeastOneParticipant() {
        let model = ExpenseFormModel(tripId: "t", expenseId: nil, repository: FakeRepository())
        model.splitBetween = ["Asha", "Ben"]
        model.toggle("Asha")
        model.toggle("Ben")
        XCTAssertEqual(model.splitBetween, ["Ben"])
        model.toggle("Chen")
        XCTAssertEqual(model.splitBetween, ["Ben", "Chen"])
    }

    func testExpensePerPersonPreview() {
        let model = ExpenseFormModel(tripId: "t", expenseId: nil, repository: FakeRepository())
        model.currency = .usd
        model.amount = "30"
        model.splitBetween = ["A", "B", "C"]
        XCTAssertEqual(model.perPersonPreview, "$10.00")
        model.amount = "abc"
        XCTAssertNil(model.perPersonPreview)
    }

    func testTravelersAreDeduplicatedCaseInsensitively() {
        let model = TripFormModel(tripId: nil, presetDestinationId: nil, repository: FakeRepository())
        model.travelerDraft = "Asha"
        model.addTraveler()
        model.travelerDraft = "  asha "
        model.addTraveler()
        model.travelerDraft = "Ben"
        model.addTraveler()
        XCTAssertEqual(model.travelers, ["Asha", "Ben"])
        model.removeTraveler("Asha")
        XCTAssertEqual(model.travelers, ["Ben"])
    }

    func testSettingsNameCanOnlyBeSavedWhenChanged() async {
        let repository = FakeRepository()
        let model = SettingsModel(repository: repository)
        model.nameDraft = "   "
        XCTAssertFalse(model.canSaveName)
        model.nameDraft = "Mani"
        XCTAssertTrue(model.canSaveName)
        await model.saveName()
        XCTAssertEqual(repository.savedNames, ["Mani"])
        XCTAssertEqual(model.message, "Name updated")
    }

    func testOnboardingFallsBackToTraveler() async {
        let repository = FakeRepository()
        let model = OnboardingModel(repository: repository)
        model.name = "   "
        let finished = await model.finish()
        XCTAssertTrue(finished)
        XCTAssertEqual(repository.savedNames, ["Traveler"])
    }
}
