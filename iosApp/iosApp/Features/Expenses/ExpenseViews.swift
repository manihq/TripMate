import SwiftUI
import Charts
import Shared

// MARK: - Expenses

@MainActor
@Observable
final class ExpensesModel {
    enum Tab: String, CaseIterable, Identifiable {
        case history = "History", breakdown = "Breakdown", split = "Split"
        var id: String { rawValue }
    }

    let tripId: String
    private(set) var state: LoadState<ExpenseOverview> = .loading
    var tab: Tab = .history
    var pendingDelete: Expense?
    var message: String?
    var exportFile: ShareableFile?
    private(set) var isExporting = false
    private let repository: TripMateRepository

    init(tripId: String, repository: TripMateRepository = AppDependencies.shared.repository) {
        self.tripId = tripId
        self.repository = repository
    }

    func export() async {
        isExporting = true
        defer { isExporting = false }
        switch await repository.exportExpensesCsv(tripId: tripId) {
        case let .success(url): exportFile = ShareableFile(url: url)
        case let .failure(error): message = error.message
        }
    }

    func observe() async {
        do {
            for try await overview in repository.expenseOverview(tripId: tripId) { state = .loaded(overview) }
        } catch {
            if let mapped = SharedErrorMapper.map(error) { state = .failed(mapped.message) }
        }
    }

    func confirmDelete() async {
        guard let expense = pendingDelete else { return }
        pendingDelete = nil
        if case let .failure(error) = await repository.deleteExpense(id: expense.id) { message = error.message }
    }
}

struct ExpensesView: View {
    @Environment(AppRouter.self) private var router
    @State private var model: ExpensesModel

    init(tripId: String) {
        _model = State(initialValue: ExpensesModel(tripId: tripId))
    }

    var body: some View {
        Group {
            switch model.state {
            case .loading, .empty: ProgressView()
            case let .failed(message): ErrorStateView(message: message)
            case let .loaded(overview): content(overview)
            }
        }
        .navigationTitle("Expenses")
        .toolbar {
            ToolbarItem(placement: .primaryAction) {
                Button { router.present(.addExpense(tripId: model.tripId)) } label: { Label("Add expense", systemImage: "plus") }
            }
            ToolbarItem(placement: .secondaryAction) {
                Button { Task { await model.export() } } label: { Label("Export CSV", systemImage: "square.and.arrow.up") }
                    .disabled(model.isExporting || model.state.value == nil)
            }
        }
        .sheet(item: $model.exportFile) { file in
            ShareSheet(items: [file.url]).presentationDetents([.medium, .large])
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

    private func content(_ overview: ExpenseOverview) -> some View {
        List {
            Section {
                BudgetCardView(budget: overview.budget)
                    .listRowInsets(EdgeInsets())
                    .listRowBackground(Color.clear)
                HStack(spacing: 12) {
                    StatTile(value: Format.moneyCompact(overview.summary.total), label: "Total spent")
                    StatTile(value: "\(overview.summary.expenseCount)", label: "Expenses")
                    StatTile(value: Format.moneyCompact(perPerson(overview)), label: "Per person")
                }
                .listRowInsets(EdgeInsets())
                .listRowBackground(Color.clear)
            }
            Section {
                Picker("View", selection: $model.tab) {
                    ForEach(ExpensesModel.Tab.allCases) { Text($0.rawValue).tag($0) }
                }
                .pickerStyle(.segmented)
                .listRowBackground(Color.clear)
                .listRowInsets(EdgeInsets())
            }
            if overview.expenses.isEmpty {
                EmptyStateView(systemImage: "receipt", title: "No expenses yet",
                               message: "Add your first expense to see totals, categories and who owes whom.", actionTitle: "Add expense") {
                    router.present(.addExpense(tripId: model.tripId))
                }
                .listRowBackground(Color.clear)
            } else {
                switch model.tab {
                case .history: history(overview)
                case .breakdown: breakdown(overview.summary)
                case .split: split(overview.split)
                }
            }
        }
        .listStyle(.insetGrouped)
    }

    private func perPerson(_ overview: ExpenseOverview) -> Money {
        let count = Int64(max(overview.trip.travelers.count, 1))
        return Money(minor: overview.summary.total.minor / count, currency: overview.trip.currency)
    }

    private func history(_ overview: ExpenseOverview) -> some View {
        Section {
            ForEach(overview.expenses) { expense in
                Button { router.present(.editExpense(tripId: model.tripId, expenseId: expense.id)) } label: {
                    HStack(spacing: Spacing.md) {
                        Image(systemName: expense.category.symbol)
                            .frame(width: 36, height: 36)
                            .background(expense.category.color.opacity(0.15), in: Circle())
                            .foregroundStyle(expense.category.color)
                            .accessibilityLabel(expense.category.label)
                        VStack(alignment: .leading, spacing: 2) {
                            Text(expense.title).foregroundStyle(.primary)
                            Text("\(Format.shortDate(expense.date)) · \(expense.paidBy) paid · split with \(expense.splitBetween.isEmpty ? "everyone" : expense.splitBetween.joined(separator: ", "))")
                                .font(.footnote).foregroundStyle(.secondary).lineLimit(2)
                        }
                        Spacer()
                        VStack(alignment: .trailing) {
                            Text(Format.money(expense.amount)).font(.subheadline.weight(.semibold)).foregroundStyle(.primary)
                            if expense.currency != overview.trip.currency {
                                Text(expense.currency.code).font(.caption2).foregroundStyle(.secondary)
                            }
                        }
                    }
                }
                .swipeActions {
                    Button(role: .destructive) { model.pendingDelete = expense } label: { Label("Delete", systemImage: "trash") }
                }
            }
        }
    }

    private func breakdown(_ summary: ExpenseSummary) -> some View {
        Section {
            Chart(summary.byCategory, id: \.category) { item in
                SectorMark(angle: .value("Amount", item.total.major), innerRadius: .ratio(0.62), angularInset: 1.5)
                    .foregroundStyle(item.category.color)
                    .accessibilityLabel(item.category.label)
                    .accessibilityValue("\(Int(item.fraction * 100)) percent")
            }
            .chartBackground { _ in
                VStack {
                    Text("Total").font(.caption).foregroundStyle(.secondary)
                    Text(Format.moneyCompact(summary.total)).font(.headline)
                }
            }
            .frame(height: 220)
            .padding(.vertical)
            ForEach(summary.byCategory, id: \.category) { item in
                HStack {
                    Circle().fill(item.category.color).frame(width: 12, height: 12)
                    Text(item.category.label)
                    Spacer()
                    Text("\(Int(item.fraction * 100))%").foregroundStyle(.secondary)
                    Text(Format.money(item.total)).font(.subheadline.weight(.semibold)).frame(minWidth: 90, alignment: .trailing)
                }
                .accessibilityElement(children: .combine)
            }
        }
    }

    private func split(_ split: SplitResult) -> some View {
        Group {
            Section("Balances") {
                ForEach(split.balances, id: \.traveler) { balance in
                    HStack {
                        VStack(alignment: .leading) {
                            Text(balance.traveler)
                            Text("Paid \(Format.money(balance.paid)) · share \(Format.money(balance.share))").font(.footnote).foregroundStyle(.secondary)
                        }
                        Spacer()
                        balanceLabel(balance.net)
                    }
                    .accessibilityElement(children: .combine)
                }
            }
            Section("Settle up") {
                if split.settlements.isEmpty {
                    Label("Everyone is even.", systemImage: "checkmark.circle").foregroundStyle(Brand.ocean)
                } else {
                    ForEach(Array(split.settlements.enumerated()), id: \.offset) { _, settlement in
                        HStack {
                            Text(settlement.from).font(.headline)
                            Image(systemName: "arrow.right").foregroundStyle(.secondary).accessibilityLabel("pays")
                            Text(settlement.to).font(.headline)
                            Spacer()
                            Text(Format.money(settlement.amount)).font(.headline).foregroundStyle(Brand.ocean)
                        }
                        .accessibilityElement(children: .combine)
                    }
                }
            }
        }
    }

    @ViewBuilder
    private func balanceLabel(_ net: Money) -> some View {
        if net.minor > 0 {
            Text("gets back \(Format.money(net))").font(.subheadline.weight(.semibold)).foregroundStyle(Brand.ocean)
        } else if net.minor < 0 {
            Text("owes \(Format.money(Money(minor: -net.minor, currency: net.currency)))").font(.subheadline.weight(.semibold)).foregroundStyle(Brand.sunset)
        } else {
            Text("settled").font(.subheadline).foregroundStyle(.secondary)
        }
    }
}

// MARK: - Add / edit expense

@MainActor
@Observable
final class ExpenseFormModel {
    let tripId: String
    let expenseId: String?
    private let repository: TripMateRepository

    var title = ""
    var amount = ""
    var currency: Shared.Currency = .usd
    var category: ExpenseCategory = .food
    var paidBy = ""
    var date = Date()
    var notes = ""
    var splitBetween: Set<String> = []
    private(set) var people: [String] = []
    private(set) var isLoaded = false
    private(set) var fieldErrors: [String: String] = [:]
    private(set) var isSaving = false
    var message: String?

    var isEditing: Bool { expenseId != nil }

    init(tripId: String, expenseId: String?, repository: TripMateRepository = AppDependencies.shared.repository) {
        self.tripId = tripId
        self.expenseId = expenseId
        self.repository = repository
    }

    /// Preview of each participant's share while typing.
    var perPersonPreview: String? {
        guard let value = Double(amount), value > 0, !splitBetween.isEmpty else { return nil }
        return Format.money(Money.companion.ofMajor(amount: value / Double(splitBetween.count), currency: currency))
    }

    func load() async {
        do {
            for try await overview in repository.expenseOverview(tripId: tripId) {
                let trip = overview.trip
                people = trip.travelers
                if let expenseId {
                    if let existing = overview.expenses.first(where: { $0.id == expenseId }) {
                        title = existing.title
                        amount = String(existing.amount.major)
                        currency = existing.currency
                        category = existing.category
                        paidBy = existing.paidBy
                        date = DateBridge.date(from: existing.date)
                        notes = existing.notes
                        splitBetween = Set(existing.splitBetween.isEmpty ? trip.travelers : existing.splitBetween)
                    } else {
                        message = "This expense no longer exists."
                    }
                } else {
                    currency = trip.currency
                    paidBy = trip.travelers.first ?? ""
                    date = DateBridge.date(from: trip.startDate)
                    splitBetween = Set(trip.travelers)
                }
                isLoaded = true
                break
            }
        } catch {
            message = SharedErrorMapper.map(error)?.message
        }
    }

    func toggle(_ person: String) {
        if splitBetween.contains(person) {
            // At least one person must share the cost.
            if splitBetween.count > 1 { splitBetween.remove(person) }
        } else {
            splitBetween.insert(person)
        }
    }

    func save() async -> Bool {
        guard !isSaving else { return false }
        isSaving = true
        defer { isSaving = false }
        let input = ExpenseInput(
            tripId: tripId,
            title: title,
            amountMajor: Double(amount).map { KotlinDouble(value: $0) },
            currencyCode: currency.code,
            categoryName: category.name,
            paidBy: paidBy,
            date: DateBridge.localDate(from: date),
            notes: notes,
            // Keep the trip's traveler order so splits are deterministic.
            splitBetween: people.filter { splitBetween.contains($0) }
        )
        let result: Result<Void, SharedError>
        if let expenseId {
            result = await repository.updateExpense(id: expenseId, input: input)
        } else {
            result = await repository.addExpense(input)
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

struct AddExpenseView: View {
    @Environment(\.dismiss) private var dismiss
    @State private var model: ExpenseFormModel

    init(tripId: String, expenseId: String?) {
        _model = State(initialValue: ExpenseFormModel(tripId: tripId, expenseId: expenseId))
    }

    var body: some View {
        NavigationStack {
            Form {
                Section {
                    HStack {
                        Text(model.currency.symbol).foregroundStyle(.secondary)
                        TextField("Amount", text: $model.amount).keyboardType(.decimalPad).font(.title2)
                        Picker("Currency", selection: $model.currency) {
                            ForEach(Shared.Currency.entries) { Text($0.code).tag($0) }
                        }
                        .labelsHidden()
                    }
                    FieldError(model.fieldErrors["AMOUNT"])
                    TextField("What was it for?", text: $model.title)
                    FieldError(model.fieldErrors["TITLE"])
                }
                Section("Category") {
                    FlowLayout {
                        ForEach(ExpenseCategory.entries, id: \.self) { category in
                            Button { model.category = category } label: {
                                ChipView(title: category.label, systemImage: category.symbol, isSelected: model.category == category)
                            }
                            .buttonStyle(.plain)
                        }
                    }
                }
                Section {
                    Picker("Paid by", selection: $model.paidBy) {
                        ForEach(model.people, id: \.self) { Text($0).tag($0) }
                    }
                    FieldError(model.fieldErrors["PAID_BY"])
                    DatePicker("Date", selection: $model.date, displayedComponents: .date)
                    FieldError(model.fieldErrors["DATE"])
                }
                Section {
                    FlowLayout {
                        ForEach(model.people, id: \.self) { person in
                            Button { model.toggle(person) } label: {
                                ChipView(title: person, systemImage: model.splitBetween.contains(person) ? "checkmark" : nil, isSelected: model.splitBetween.contains(person))
                            }
                            .buttonStyle(.plain)
                        }
                    }
                    FieldError(model.fieldErrors["SPLIT_BETWEEN"])
                } header: {
                    Text("Split between")
                } footer: {
                    if let preview = model.perPersonPreview { Text("≈ \(preview) each") }
                }
                Section("Notes") {
                    TextField("Optional", text: $model.notes, axis: .vertical).lineLimit(2...5)
                }
            }
            .disabled(!model.isLoaded)
            .navigationTitle(model.isEditing ? "Edit expense" : "New expense")
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItem(placement: .cancellationAction) { Button("Cancel") { dismiss() } }
                ToolbarItem(placement: .confirmationAction) {
                    Button("Save") { Task { if await model.save() { dismiss() } } }.disabled(model.isSaving || !model.isLoaded)
                }
            }
            .alert("Couldn't save", isPresented: Binding(get: { model.message != nil }, set: { if !$0 { model.message = nil } })) {
                Button("OK", role: .cancel) {}
            } message: { Text(model.message ?? "") }
            .task { await model.load() }
        }
    }
}
