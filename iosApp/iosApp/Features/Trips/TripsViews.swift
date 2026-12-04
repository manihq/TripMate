import PhotosUI
import SwiftUI
import Shared

// MARK: - Trips list

@MainActor
@Observable
final class TripsModel {
    enum Filter: String, CaseIterable, Identifiable {
        case upcoming = "Upcoming", completed = "Completed"
        var id: String { rawValue }
    }

    private(set) var state: LoadState<[Trip]> = .loading
    var filter: Filter = .upcoming { didSet { apply() } }
    private var allTrips: [Trip]?
    private let repository: TripMateRepository

    init(repository: TripMateRepository = AppDependencies.shared.repository) {
        self.repository = repository
    }

    func observe() async {
        do {
            for try await trips in repository.trips() {
                allTrips = trips
                apply()
            }
        } catch {
            if let mapped = SharedErrorMapper.map(error) { state = .failed(mapped.message) }
        }
    }

    /// Ongoing trips appear first under "Upcoming"; completed trips are most recent first.
    private func apply() {
        guard let allTrips else { return }
        let visible: [Trip]
        switch filter {
        case .upcoming:
            visible = allTrips.filter { $0.status != .completed }
                .sorted { ($0.status == .ongoing ? 0 : 1, $0.startDate.toEpochDays()) < ($1.status == .ongoing ? 0 : 1, $1.startDate.toEpochDays()) }
        case .completed:
            visible = allTrips.filter { $0.status == .completed }.sorted { $0.startDate.toEpochDays() > $1.startDate.toEpochDays() }
        }
        state = visible.isEmpty ? .empty : .loaded(visible)
    }
}

struct TripsView: View {
    @Environment(AppRouter.self) private var router
    @State private var model = TripsModel()

    var body: some View {
        VStack(spacing: 0) {
            Picker("Filter", selection: $model.filter) {
                ForEach(TripsModel.Filter.allCases) { Text($0.rawValue).tag($0) }
            }
            .pickerStyle(.segmented)
            .padding(.horizontal, 20)
            .padding(.vertical, Spacing.sm)

            switch model.state {
            case .loading: ProgressView().frame(maxHeight: .infinity)
            case let .failed(message): ErrorStateView(message: message)
            case .empty:
                if model.filter == .upcoming {
                    EmptyStateView(systemImage: "airplane.departure", title: "Nothing planned yet",
                                   message: "Your next adventure starts with a name and some dates.", actionTitle: "Plan a trip") {
                        router.present(.createTrip(destinationId: nil))
                    }
                } else {
                    EmptyStateView(systemImage: "clock.arrow.circlepath", title: "No completed trips", message: "Trips move here automatically once they end.")
                }
            case let .loaded(trips):
                ScrollView {
                    LazyVStack(spacing: Spacing.md) {
                        ForEach(trips) { trip in
                            Button { router.push(.tripDetails(id: trip.id)) } label: { TripCardView(trip: trip) }
                                .buttonStyle(.plain)
                        }
                    }
                    .padding(20)
                }
            }
        }
        .background(Color(.systemGroupedBackground))
        .navigationTitle("My trips")
        .toolbar {
            ToolbarItem(placement: .primaryAction) {
                Button { router.present(.createTrip(destinationId: nil)) } label: { Label("New trip", systemImage: "plus") }
            }
        }
        .task { await model.observe() }
    }
}

// MARK: - Create / edit trip

@MainActor
@Observable
final class TripFormModel {
    let tripId: String?
    private let presetDestinationId: String?
    private let repository: TripMateRepository

    var title = ""
    var description = ""
    var destination = ""
    var destinationId: String?
    var startDate = Calendar.current.date(byAdding: .day, value: 14, to: Date()) ?? Date()
    var endDate = Calendar.current.date(byAdding: .day, value: 18, to: Date()) ?? Date()
    var budget = ""
    var currency: Shared.Currency = .usd
    var travelers: [String] = []
    var travelerDraft = ""
    var coverImage: String?
    private(set) var suggestions: [Destination] = []
    /// Text we set ourselves (prefill, picking a suggestion) shouldn't be treated as the user editing.
    private var programmaticDestination: String?
    private(set) var fieldErrors: [String: String] = [:]
    private(set) var isSaving = false
    private(set) var isLoading: Bool
    var message: String?

    var isEditing: Bool { tripId != nil }

    init(tripId: String?, presetDestinationId: String?, repository: TripMateRepository = AppDependencies.shared.repository) {
        self.tripId = tripId
        self.presetDestinationId = presetDestinationId
        self.repository = repository
        self.isLoading = tripId != nil
    }

    func load() async {
        if let tripId {
            do {
                for try await details in repository.tripDetails(id: tripId) {
                    guard let trip = details?.trip else { message = "This trip no longer exists."; break }
                    title = trip.title
                    description = trip.description_
                    programmaticDestination = trip.destination
                    destination = trip.destination
                    destinationId = trip.destinationId
                    startDate = DateBridge.date(from: trip.startDate)
                    endDate = DateBridge.date(from: trip.endDate)
                    let major = trip.totalBudget.major
                    budget = major.rounded() == major ? String(Int64(major)) : String(major)
                    currency = trip.currency
                    travelers = trip.travelers
                    coverImage = trip.coverImage
                    break
                }
            } catch {
                message = SharedErrorMapper.map(error)?.message
            }
            isLoading = false
        } else {
            do {
                for try await profile in repository.profile() {
                    currency = profile.homeCurrency
                    travelers = [profile.name.isEmpty ? "You" : profile.name]
                    break
                }
            } catch {
                travelers = ["You"]
            }
            if let presetDestinationId {
                do {
                    for try await destination in repository.destination(id: presetDestinationId) {
                        if let destination { pick(destination) }
                        break
                    }
                } catch {}
            }
        }
    }

    /// Debounced destination suggestions while typing.
    func searchSuggestions() async {
        let query = destination.trimmingCharacters(in: .whitespaces)
        guard destinationId == nil, query.count >= 2 else { suggestions = []; return }
        try? await Task.sleep(for: .milliseconds(250))
        guard !Task.isCancelled else { return }
        do {
            for try await results in repository.destinations(query: query) {
                suggestions = Array(results.prefix(5))
                break
            }
        } catch {
            suggestions = []
        }
    }

    func destinationEdited() {
        if destination == programmaticDestination { return }
        programmaticDestination = nil
        destinationId = nil
        fieldErrors["DESTINATION"] = nil
    }

    func pick(_ destination: Destination) {
        let text = "\(destination.name), \(destination.country)"
        programmaticDestination = text
        self.destination = text
        destinationId = destination.id
        if coverImage == nil { coverImage = destination.imageUrl }
        if title.trimmingCharacters(in: .whitespaces).isEmpty { title = "Trip to \(destination.name)" }
        suggestions = []
    }

    func addTraveler() {
        let name = travelerDraft.trimmingCharacters(in: .whitespacesAndNewlines)
        travelerDraft = ""
        guard !name.isEmpty, !travelers.contains(where: { $0.caseInsensitiveCompare(name) == .orderedSame }) else { return }
        travelers.append(name)
        fieldErrors["TRAVELERS"] = nil
    }

    func removeTraveler(_ name: String) { travelers.removeAll { $0 == name } }

    func error(for field: String) -> String? { fieldErrors[field] }

    /// Returns the saved trip's id on success.
    func save() async -> String? {
        guard !isSaving else { return nil }
        isSaving = true
        defer { isSaving = false }
        let pending = travelerDraft.trimmingCharacters(in: .whitespaces)
        let input = TripInput(
            title: title,
            description: description,
            destination: destination,
            destinationId: destinationId,
            startDate: DateBridge.localDate(from: startDate),
            endDate: DateBridge.localDate(from: endDate),
            budgetMajor: Double(budget.isEmpty ? "0" : budget).map { KotlinDouble(value: $0) },
            currencyCode: currency.code,
            travelers: travelers + (pending.isEmpty ? [] : [pending]),
            coverImage: coverImage
        )
        let result: Result<Trip, SharedError>
        if let tripId {
            result = await repository.updateTrip(id: tripId, input: input)
        } else {
            result = await repository.createTrip(input)
        }
        switch result {
        case let .success(trip):
            return trip.id
        case let .failure(error):
            fieldErrors = error.fieldErrors
            if error.kind != .validation { message = error.message }
            return nil
        }
    }
}

struct CreateTripView: View {
    @Environment(\.dismiss) private var dismiss
    @Environment(AppRouter.self) private var router
    @State private var model: TripFormModel

    init(tripId: String?, presetDestinationId: String?) {
        _model = State(initialValue: TripFormModel(tripId: tripId, presetDestinationId: presetDestinationId))
    }

    var body: some View {
        NavigationStack {
            Form {
                Section {
                    ZStack(alignment: .bottomLeading) {
                        TravelImage(url: model.coverImage, accessibilityLabel: "Trip cover photo").frame(height: 150).clipped()
                        Brand.scrim
                        CoverPhotoPickerButton(coverImage: $model.coverImage)
                            .padding(Spacing.md)
                    }
                    .listRowInsets(EdgeInsets())
                }

                Section("Where to?") {
                    TextField("Destination (city, country)", text: $model.destination)
                        .onChange(of: model.destination) { model.destinationEdited() }
                        .task(id: model.destination) { await model.searchSuggestions() }
                    ForEach(model.suggestions) { suggestion in
                        Button { model.pick(suggestion) } label: {
                            Label("\(suggestion.name), \(suggestion.country)", systemImage: "mappin.circle")
                        }
                    }
                    FieldError(model.error(for: "DESTINATION"))
                    TextField("Trip name", text: $model.title)
                    FieldError(model.error(for: "TITLE"))
                }

                Section("When") {
                    DatePicker("Starts", selection: $model.startDate, displayedComponents: .date)
                    DatePicker("Ends", selection: $model.endDate, in: model.startDate..., displayedComponents: .date)
                    FieldError(model.error(for: "DATE_RANGE") ?? model.error(for: "START_DATE") ?? model.error(for: "END_DATE"))
                }

                Section("Budget") {
                    HStack {
                        TextField("Amount", text: $model.budget).keyboardType(.decimalPad)
                        Picker("Currency", selection: $model.currency) {
                            ForEach(Shared.Currency.entries) { Text($0.code).tag($0) }
                        }
                        .labelsHidden()
                    }
                    FieldError(model.error(for: "BUDGET"))
                }

                Section("Travelers") {
                    FlowLayout {
                        ForEach(model.travelers, id: \.self) { name in
                            Button { model.removeTraveler(name) } label: { ChipView(title: name, systemImage: "xmark") }
                                .buttonStyle(.plain)
                                .accessibilityLabel("Remove \(name)")
                        }
                    }
                    HStack {
                        TextField("Add a traveler", text: $model.travelerDraft).onSubmit { model.addTraveler() }
                        Button("Add") { model.addTraveler() }.disabled(model.travelerDraft.trimmingCharacters(in: .whitespaces).isEmpty)
                    }
                    FieldError(model.error(for: "TRAVELERS"))
                }

                Section("Notes") {
                    TextField("Anything to remember?", text: $model.description, axis: .vertical).lineLimit(3...6)
                }
            }
            .disabled(model.isLoading)
            .navigationTitle(model.isEditing ? "Edit trip" : "New trip")
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItem(placement: .cancellationAction) { Button("Cancel") { dismiss() } }
                ToolbarItem(placement: .confirmationAction) {
                    Button("Save") {
                        Task {
                            if let id = await model.save() {
                                let isNew = !model.isEditing
                                dismiss()
                                if isNew { router.push(.tripDetails(id: id)) }
                            }
                        }
                    }
                    .disabled(model.isSaving)
                }
            }
            .alert("Couldn't save", isPresented: Binding(get: { model.message != nil }, set: { if !$0 { model.message = nil } })) {
                Button("OK", role: .cancel) {}
            } message: { Text(model.message ?? "") }
            .task { await model.load() }
        }
    }
}

struct FieldError: View {
    let message: String?
    init(_ message: String?) { self.message = message }

    var body: some View {
        if let message {
            Text(message).font(.footnote).foregroundStyle(.red).accessibilityLabel("Error: \(message)")
        }
    }
}

/// Lets the user choose a cover photo with the system PhotosPicker (no photo-library permission prompt needed
/// for picking). The image is copied into Application Support and referenced by file URL.
struct CoverPhotoPickerButton: View {
    @Binding var coverImage: String?
    @State private var selection: PhotosPickerItem?
    @State private var failed = false

    var body: some View {
        PhotosPicker(selection: $selection, matching: .images, photoLibrary: .shared()) {
            Label(coverImage == nil ? "Add a cover photo" : "Change cover photo", systemImage: "photo")
                .font(.subheadline.weight(.semibold))
                .padding(.horizontal, 12)
                .padding(.vertical, 8)
                .background(.black.opacity(0.35), in: Capsule())
                .foregroundStyle(.white)
        }
        .onChange(of: selection) { _, item in
            guard let item else { return }
            Task {
                do {
                    if let data = try await item.loadTransferable(type: Data.self) {
                        coverImage = try CoverImageStore.save(data)
                    }
                } catch {
                    failed = true
                }
            }
        }
        .alert("Couldn't use that photo", isPresented: $failed) { Button("OK", role: .cancel) {} }
    }
}

// MARK: - Trip details

@MainActor
@Observable
final class TripDetailsModel {
    let tripId: String
    private(set) var state: LoadState<TripDetails> = .loading
    var showDeleteConfirmation = false
    var message: String?
    private var isDeleting = false
    private let repository: TripMateRepository

    init(tripId: String, repository: TripMateRepository = AppDependencies.shared.repository) {
        self.tripId = tripId
        self.repository = repository
    }

    func observe() async {
        do {
            for try await details in repository.tripDetails(id: tripId) {
                if let details { state = .loaded(details) } else if !isDeleting { state = .failed("This trip no longer exists.") }
            }
        } catch {
            if let mapped = SharedErrorMapper.map(error) { state = .failed(mapped.message) }
        }
    }

    func delete() async -> Bool {
        isDeleting = true
        switch await repository.deleteTrip(id: tripId) {
        case .success: return true
        case let .failure(error):
            isDeleting = false
            message = error.message
            return false
        }
    }
}

struct TripDetailsView: View {
    @Environment(AppRouter.self) private var router
    @State private var model: TripDetailsModel

    init(tripId: String) {
        _model = State(initialValue: TripDetailsModel(tripId: tripId))
    }

    var body: some View {
        Group {
            switch model.state {
            case .loading, .empty: ProgressView()
            case let .failed(message): ErrorStateView(message: message)
            case let .loaded(details): detailsView(details)
            }
        }
        .navigationBarTitleDisplayMode(.inline)
        .toolbar {
            ToolbarItem(placement: .primaryAction) {
                Menu {
                    Button { router.present(.editTrip(id: model.tripId)) } label: { Label("Edit trip", systemImage: "pencil") }
                    Button(role: .destructive) { model.showDeleteConfirmation = true } label: { Label("Delete trip", systemImage: "trash") }
                } label: {
                    Label("More", systemImage: "ellipsis.circle")
                }
            }
        }
        .confirmationDialog("Delete this trip?", isPresented: $model.showDeleteConfirmation, titleVisibility: .visible) {
            Button("Delete trip", role: .destructive) {
                Task { if await model.delete() { router.pop() } }
            }
        } message: {
            Text("Its itinerary and expenses will be deleted too. This can't be undone.")
        }
        .alert("Couldn't delete", isPresented: Binding(get: { model.message != nil }, set: { if !$0 { model.message = nil } })) {
            Button("OK", role: .cancel) {}
        } message: { Text(model.message ?? "") }
        .task { await model.observe() }
    }

    private func detailsView(_ details: TripDetails) -> some View {
        let trip = details.trip
        return ScrollView {
            VStack(alignment: .leading, spacing: Spacing.lg) {
                ZStack(alignment: .bottomLeading) {
                    TravelImage(url: trip.coverImage ?? details.destination?.imageUrl, accessibilityLabel: "Cover photo for \(trip.title)")
                        .frame(height: 300)
                        .clipped()
                    Brand.scrim
                    VStack(alignment: .leading, spacing: Spacing.sm) {
                        StatusBadge(status: trip.status)
                        Text(trip.title).font(.display(.largeTitle)).foregroundStyle(.white).accessibilityAddTraits(.isHeader)
                        Text(trip.destination).font(.headline).foregroundStyle(.white.opacity(0.9))
                    }
                    .padding(20)
                }
                .frame(height: 300)

                VStack(alignment: .leading, spacing: Spacing.sm) {
                    Label(Format.tripDates(trip), systemImage: "calendar")
                    if let destination = details.destination {
                        Button { router.push(.destination(id: destination.id)) } label: {
                            Label("\(destination.name), \(destination.country) · best \(destination.bestSeason)", systemImage: "mappin.and.ellipse")
                        }
                    }
                    if !trip.travelers.isEmpty { Label(trip.travelers.joined(separator: " · "), systemImage: "person.2") }
                    if !trip.description_.isEmpty { Text(trip.description_).foregroundStyle(.secondary) }
                    if let destination = details.destination {
                        DestinationMapView(name: destination.name, latitude: destination.latitude, longitude: destination.longitude)
                            .padding(.top, Spacing.sm)
                    }
                }
                .padding(.horizontal, 20)

                VStack(alignment: .leading) {
                    SectionHeader(title: "Budget", actionTitle: "Expenses") { router.push(.expenses(tripId: trip.id)) }
                    Button { router.push(.expenses(tripId: trip.id)) } label: { BudgetCardView(budget: details.budget) }.buttonStyle(.plain)
                }
                .padding(.horizontal, 20)

                VStack(alignment: .leading) {
                    SectionHeader(title: "Itinerary", actionTitle: details.itineraryCount > 0 ? "See all \(details.itineraryCount)" : nil) {
                        router.push(.itinerary(tripId: trip.id))
                    }
                    if details.itineraryPreview.isEmpty {
                        EmptyStateView(systemImage: "clock", title: "No activities yet", message: "Add sights, meals and transfers to build your days.", actionTitle: "Add activity") {
                            router.present(.addActivity(tripId: trip.id, date: nil))
                        }
                    } else {
                        VStack(spacing: 0) {
                            ForEach(details.itineraryPreview) { item in
                                HStack(spacing: Spacing.md) {
                                    Image(systemName: item.category.symbol).foregroundStyle(Brand.ocean).frame(width: 28)
                                    VStack(alignment: .leading) {
                                        Text(item.title).lineLimit(1)
                                        Text([Format.weekday(item.date), Format.timeRange(item.startTime, item.endTime), item.location.isEmpty ? nil : item.location]
                                            .compactMap { $0 }.joined(separator: " · "))
                                            .font(.footnote).foregroundStyle(.secondary)
                                    }
                                    Spacer()
                                }
                                .padding(.vertical, 10)
                            }
                        }
                        .padding(.horizontal, Spacing.md)
                        .background(Color(.secondarySystemGroupedBackground), in: RoundedRectangle(cornerRadius: 24, style: .continuous))
                        Button("Open itinerary") { router.push(.itinerary(tripId: trip.id)) }
                            .buttonStyle(.bordered)
                            .tint(Brand.ocean)
                            .frame(maxWidth: .infinity)
                    }
                }
                .padding(.horizontal, 20)

                VStack(alignment: .leading) {
                    SectionHeader(title: "Expenses", actionTitle: "Add") { router.present(.addExpense(tripId: trip.id)) }
                    if details.recentExpenses.isEmpty {
                        EmptyStateView(systemImage: "receipt", title: "No expenses yet", message: "Log what you spend to track the budget and split costs.", actionTitle: "Add expense") {
                            router.present(.addExpense(tripId: trip.id))
                        }
                    } else {
                        Button { router.push(.expenses(tripId: trip.id)) } label: {
                            VStack(alignment: .leading, spacing: 0) {
                                ForEach(details.recentExpenses) { expense in
                                    HStack {
                                        VStack(alignment: .leading) {
                                            Text(expense.title)
                                            Text("\(expense.category.label) · \(expense.paidBy)").font(.footnote).foregroundStyle(.secondary)
                                        }
                                        Spacer()
                                        Text(Format.money(expense.amount)).font(.subheadline.weight(.semibold))
                                    }
                                    .padding(.vertical, 10)
                                }
                                Text("Total \(Format.money(details.expenseSummary.total)) across \(details.expenseSummary.expenseCount) expenses")
                                    .font(.subheadline.weight(.semibold))
                                    .foregroundStyle(Brand.ocean)
                                    .padding(.vertical, 12)
                            }
                            .padding(.horizontal, Spacing.md)
                            .background(Color(.secondarySystemGroupedBackground), in: RoundedRectangle(cornerRadius: 24, style: .continuous))
                        }
                        .buttonStyle(.plain)
                    }
                }
                .padding(.horizontal, 20)
            }
            .padding(.bottom, Spacing.xl)
        }
        .ignoresSafeArea(edges: .top)
        .background(Color(.systemGroupedBackground))
    }
}
