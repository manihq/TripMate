import SwiftUI
import Shared

// MARK: - Itinerary timeline

@MainActor
@Observable
final class ItineraryModel {
    let tripId: String
    private(set) var days: [ItineraryDay] = []
    private(set) var isLoading = true
    private(set) var error: String?
    var selectedDayIndex = 0
    var pendingDelete: ItineraryItem?
    var message: String?
    private let repository: TripMateRepository

    init(tripId: String, repository: TripMateRepository = AppDependencies.shared.repository) {
        self.tripId = tripId
        self.repository = repository
    }

    var selectedDay: ItineraryDay? { days.indices.contains(selectedDayIndex) ? days[selectedDayIndex] : nil }

    func observe() async {
        do {
            for try await value in repository.itinerary(tripId: tripId) {
                days = value
                isLoading = false
                selectedDayIndex = min(selectedDayIndex, max(days.count - 1, 0))
            }
        } catch {
            isLoading = false
            self.error = SharedErrorMapper.map(error)?.message
        }
    }

    func move(from source: IndexSet, to destination: Int) async {
        guard let day = selectedDay, let from = source.first else { return }
        // SwiftUI's `onMove` destination is the index *before* removal; convert to the final index.
        let to = destination > from ? destination - 1 : destination
        guard from != to else { return }
        if case let .failure(error) = await repository.moveActivity(day: day, from: from, to: to) { message = error.message }
    }

    func confirmDelete() async {
        guard let item = pendingDelete else { return }
        pendingDelete = nil
        if case let .failure(error) = await repository.deleteActivity(id: item.id) { message = error.message }
    }
}

struct ItineraryView: View {
    @Environment(AppRouter.self) private var router
    @State private var model: ItineraryModel

    init(tripId: String) {
        _model = State(initialValue: ItineraryModel(tripId: tripId))
    }

    var body: some View {
        VStack(spacing: 0) {
            if model.isLoading {
                ProgressView().frame(maxHeight: .infinity)
            } else if let error = model.error {
                ErrorStateView(message: error)
            } else {
                dayTabs
                timeline
            }
        }
        .navigationTitle("Itinerary")
        .toolbar {
            ToolbarItem(placement: .primaryAction) {
                Button { router.present(.addActivity(tripId: model.tripId, date: model.selectedDay?.date)) } label: {
                    Label("Add activity", systemImage: "plus")
                }
            }
            ToolbarItem(placement: .secondaryAction) { EditButton() }
        }
        .confirmationDialog(
            "Delete “\(model.pendingDelete?.title ?? "")”?",
            isPresented: Binding(get: { model.pendingDelete != nil }, set: { if !$0 { model.pendingDelete = nil } }),
            titleVisibility: .visible
        ) {
            Button("Delete", role: .destructive) { Task { await model.confirmDelete() } }
        }
        .alert("Something went wrong", isPresented: Binding(get: { model.message != nil }, set: { if !$0 { model.message = nil } })) {
            Button("OK", role: .cancel) {}
        } message: { Text(model.message ?? "") }
        .task { await model.observe() }
    }

    private var dayTabs: some View {
        ScrollViewReader { proxy in
            ScrollView(.horizontal, showsIndicators: false) {
                HStack(spacing: Spacing.sm) {
                    ForEach(Array(model.days.enumerated()), id: \.offset) { index, day in
                        let selected = index == model.selectedDayIndex
                        Button { withAnimation(.snappy) { model.selectedDayIndex = index } } label: {
                            VStack(spacing: 2) {
                                Text("Day \(day.dayNumber)").font(.subheadline.weight(.semibold))
                                Text(Format.shortDate(day.date)).font(.caption2)
                            }
                            .padding(.horizontal, 14)
                            .padding(.vertical, 8)
                            .background(selected ? Brand.ocean : Color(.tertiarySystemFill), in: Capsule())
                            .foregroundStyle(selected ? .white : .primary)
                        }
                        .buttonStyle(.plain)
                        .id(index)
                        .accessibilityAddTraits(selected ? .isSelected : [])
                    }
                }
                .padding(.horizontal, Spacing.md)
                .padding(.vertical, Spacing.sm)
            }
            .onChange(of: model.selectedDayIndex) { _, index in withAnimation { proxy.scrollTo(index, anchor: .center) } }
        }
    }

    @ViewBuilder
    private var timeline: some View {
        if let day = model.selectedDay, !day.items.isEmpty {
            List {
                ForEach(Array(day.items.enumerated()), id: \.element.id) { index, item in
                    TimelineRow(item: item, isFirst: index == 0, isLast: index == day.items.count - 1)
                        .contentShape(Rectangle())
                        .onTapGesture { router.present(.editActivity(tripId: model.tripId, itemId: item.id)) }
                        .swipeActions {
                            Button(role: .destructive) { model.pendingDelete = item } label: { Label("Delete", systemImage: "trash") }
                            Button { router.present(.editActivity(tripId: model.tripId, itemId: item.id)) } label: { Label("Edit", systemImage: "pencil") }
                                .tint(Brand.ocean)
                        }
                        .accessibilityAction(named: "Edit") { router.present(.editActivity(tripId: model.tripId, itemId: item.id)) }
                        .listRowSeparator(.hidden)
                        .listRowBackground(Color.clear)
                }
                .onMove { source, destination in Task { await model.move(from: source, to: destination) } }
            }
            .listStyle(.plain)
            .animation(.default, value: day.items.map(\.id))
        } else {
            EmptyStateView(
                systemImage: "clock",
                title: "A free day",
                message: "Nothing planned for \(model.selectedDay.map { Format.weekday($0.date) } ?? "this day") yet.",
                actionTitle: "Add activity"
            ) { router.present(.addActivity(tripId: model.tripId, date: model.selectedDay?.date)) }
        }
    }
}

private struct TimelineRow: View {
    let item: ItineraryItem
    let isFirst: Bool
    let isLast: Bool

    var body: some View {
        HStack(alignment: .top, spacing: Spacing.md) {
            VStack(spacing: 0) {
                Rectangle().fill(isFirst ? .clear : Color(.separator)).frame(width: 2, height: 12)
                Image(systemName: item.category.symbol)
                    .font(.subheadline)
                    .frame(width: 36, height: 36)
                    .background(Brand.ocean.opacity(0.15), in: Circle())
                    .foregroundStyle(Brand.ocean)
                    .accessibilityLabel(item.category.label)
                Rectangle().fill(isLast ? .clear : Color(.separator)).frame(width: 2).frame(maxHeight: .infinity)
            }
            VStack(alignment: .leading, spacing: 4) {
                if let time = Format.timeRange(item.startTime, item.endTime) {
                    Text(time).font(.subheadline.weight(.semibold)).foregroundStyle(Brand.ocean)
                }
                Text(item.title).font(.headline)
                if !item.location.isEmpty {
                    Label(item.location, systemImage: "mappin").font(.subheadline).foregroundStyle(.secondary)
                }
                if !item.description_.isEmpty {
                    Text(item.description_).font(.subheadline)
                }
            }
            .frame(maxWidth: .infinity, alignment: .leading)
            .padding(14)
            .background(Color(.secondarySystemGroupedBackground), in: RoundedRectangle(cornerRadius: 18, style: .continuous))
            .padding(.bottom, 12)
        }
        .accessibilityElement(children: .combine)
    }
}

// MARK: - Add / edit activity

@MainActor
@Observable
final class ActivityFormModel {
    let tripId: String
    let itemId: String?
    private let repository: TripMateRepository

    var title = ""
    var details = ""
    var location = ""
    var notes = ""
    var date = Date()
    var hasStartTime = false
    var startTime = Calendar.current.date(bySettingHour: 9, minute: 0, second: 0, of: Date()) ?? Date()
    var hasEndTime = false
    var endTime = Calendar.current.date(bySettingHour: 10, minute: 0, second: 0, of: Date()) ?? Date()
    var category: ActivityCategory = .sightseeing
    private(set) var tripRange: ClosedRange<Date>?
    private(set) var fieldErrors: [String: String] = [:]
    private(set) var isSaving = false
    var message: String?

    var isEditing: Bool { itemId != nil }

    init(tripId: String, itemId: String?, presetDate: KLocalDate?, repository: TripMateRepository = AppDependencies.shared.repository) {
        self.tripId = tripId
        self.itemId = itemId
        self.repository = repository
        if let presetDate { date = DateBridge.date(from: presetDate) }
    }

    func load() async {
        do {
            for try await details in repository.tripDetails(id: tripId) {
                if let trip = details?.trip {
                    let start = DateBridge.date(from: trip.startDate)
                    let end = DateBridge.date(from: trip.endDate)
                    tripRange = start...end
                    if !(start...end).contains(date) { date = start }
                }
                break
            }
            guard let itemId else { return }
            for try await days in repository.itinerary(tripId: tripId) {
                if let item = days.flatMap(\.items).first(where: { $0.id == itemId }) {
                    title = item.title
                    details = item.description_
                    location = item.location
                    notes = item.notes
                    date = DateBridge.date(from: item.date)
                    category = item.category
                    if let start = item.startTime { hasStartTime = true; startTime = DateBridge.date(from: start) }
                    if let end = item.endTime { hasEndTime = true; endTime = DateBridge.date(from: end) }
                } else {
                    message = "This activity no longer exists."
                }
                break
            }
        } catch {
            message = SharedErrorMapper.map(error)?.message
        }
    }

    func save() async -> Bool {
        guard !isSaving else { return false }
        isSaving = true
        defer { isSaving = false }
        let input = ItineraryInput(
            tripId: tripId,
            title: title,
            description: details,
            location: location,
            date: DateBridge.localDate(from: date),
            startTime: hasStartTime ? DateBridge.localTime(from: startTime) : nil,
            endTime: hasEndTime ? DateBridge.localTime(from: endTime) : nil,
            categoryName: category.name,
            notes: notes
        )
        let result: Result<Void, SharedError>
        if let itemId {
            result = await repository.updateActivity(id: itemId, input: input)
        } else {
            result = await repository.addActivity(input)
        }
        switch result {
        case .success: return true
        case let .failure(error):
            fieldErrors = error.fieldErrors
            if error.kind != .validation { message = error.message }
            return false
        }
    }
}

struct AddItineraryView: View {
    @Environment(\.dismiss) private var dismiss
    @State private var model: ActivityFormModel

    init(tripId: String, itemId: String?, presetDate: KLocalDate?) {
        _model = State(initialValue: ActivityFormModel(tripId: tripId, itemId: itemId, presetDate: presetDate))
    }

    var body: some View {
        NavigationStack {
            Form {
                Section {
                    TextField("What are you doing?", text: $model.title)
                    FieldError(model.fieldErrors["TITLE"])
                }
                Section("Category") {
                    FlowLayout {
                        ForEach(ActivityCategory.entries, id: \.self) { category in
                            Button { model.category = category } label: {
                                ChipView(title: category.label, systemImage: category.symbol, isSelected: model.category == category)
                            }
                            .buttonStyle(.plain)
                        }
                    }
                }
                Section("When") {
                    if let range = model.tripRange {
                        DatePicker("Day", selection: $model.date, in: range, displayedComponents: .date)
                    } else {
                        DatePicker("Day", selection: $model.date, displayedComponents: .date)
                    }
                    FieldError(model.fieldErrors["DATE"])
                    Toggle("Start time", isOn: $model.hasStartTime.animation())
                    if model.hasStartTime { DatePicker("Starts", selection: $model.startTime, displayedComponents: .hourAndMinute) }
                    Toggle("End time", isOn: $model.hasEndTime.animation())
                    if model.hasEndTime { DatePicker("Ends", selection: $model.endTime, displayedComponents: .hourAndMinute) }
                    FieldError(model.fieldErrors["TIME_RANGE"])
                }
                Section("Details") {
                    TextField("Location", text: $model.location)
                    TextField("Description", text: $model.details, axis: .vertical).lineLimit(2...5)
                    TextField("Notes / booking reference", text: $model.notes, axis: .vertical).lineLimit(2...5)
                }
            }
            .navigationTitle(model.isEditing ? "Edit activity" : "New activity")
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItem(placement: .cancellationAction) { Button("Cancel") { dismiss() } }
                ToolbarItem(placement: .confirmationAction) {
                    Button("Save") { Task { if await model.save() { dismiss() } } }.disabled(model.isSaving)
                }
            }
            .alert("Couldn't save", isPresented: Binding(get: { model.message != nil }, set: { if !$0 { model.message = nil } })) {
                Button("OK", role: .cancel) {}
            } message: { Text(model.message ?? "") }
            .task { await model.load() }
        }
    }
}
