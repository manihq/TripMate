import SwiftUI
import Shared

@MainActor
@Observable
final class HomeModel {
    private(set) var state: LoadState<HomeOverview> = .loading
    private(set) var isRefreshing = false
    var message: String?
    var query = ""
    private let repository: TripMateRepository

    init(repository: TripMateRepository = AppDependencies.shared.repository) {
        self.repository = repository
    }

    func observe() async {
        do {
            for try await overview in repository.home() { state = .loaded(overview) }
        } catch {
            if let mapped = SharedErrorMapper.map(error) { state = .failed(mapped.message) }
        }
    }

    func refresh() async {
        isRefreshing = true
        defer { isRefreshing = false }
        if case let .failure(error) = await repository.refreshDestinations() { message = error.message }
    }

    func toggleSaved(_ destination: Destination) async {
        if case let .failure(error) = await repository.toggleSaved(destination) { message = error.message }
    }
}

struct HomeView: View {
    @Environment(AppRouter.self) private var router
    @State private var model = HomeModel()

    var body: some View {
        content
            .navigationTitle("Home")
            .toolbar(.hidden, for: .navigationBar)
            .task { await model.observe() }
            .refreshable { await model.refresh() }
            .alert("Couldn't refresh", isPresented: Binding(get: { model.message != nil }, set: { if !$0 { model.message = nil } })) {
                Button("OK", role: .cancel) {}
            } message: { Text(model.message ?? "") }
    }

    @ViewBuilder
    private var content: some View {
        switch model.state {
        case .loading, .empty: ProgressView().frame(maxWidth: .infinity, maxHeight: .infinity)
        case let .failed(message): ErrorStateView(message: message) { Task { await model.observe() } }
        case let .loaded(overview): overviewView(overview)
        }
    }

    private func overviewView(_ overview: HomeOverview) -> some View {
        let covers = Dictionary(overview.popularDestinations.map { ($0.id, $0.imageUrl) }, uniquingKeysWith: { first, _ in first })
        return ScrollView {
            VStack(alignment: .leading, spacing: Spacing.lg) {
                VStack(alignment: .leading, spacing: Spacing.xs) {
                    Text(greeting).font(.body).foregroundStyle(.secondary)
                    Text(overview.greetingName.isEmpty ? "Traveler" : overview.greetingName)
                        .font(.display(.largeTitle))
                        .accessibilityAddTraits(.isHeader)
                }
                HStack {
                    Image(systemName: "magnifyingglass").foregroundStyle(.secondary)
                    TextField("Search destinations", text: $model.query)
                        .submitLabel(.search)
                        .onSubmit { router.openExplore(query: model.query.trimmingCharacters(in: .whitespaces)) }
                }
                .padding(14)
                .background(Color(.secondarySystemBackground), in: Capsule())

                HStack(spacing: 12) {
                    QuickAction(symbol: "plus", title: "New trip") { router.present(.createTrip(destinationId: nil)) }
                    QuickAction(symbol: "safari", title: "Explore") { router.selectedTab = .explore }
                    QuickAction(symbol: "heart", title: "Saved") { router.selectedTab = .saved }
                }

                if let ongoing = overview.ongoingTrip {
                    SectionHeader(title: "Happening now")
                    Button { router.push(.tripDetails(id: ongoing.id)) } label: {
                        TripCardView(trip: ongoing, imageUrl: ongoing.destinationId.flatMap { covers[$0] })
                    }
                    .buttonStyle(.plain)
                }

                SectionHeader(title: "Upcoming trips", actionTitle: "See all") { router.selectedTab = .trips }
                if overview.upcomingTrips.isEmpty {
                    EmptyStateView(
                        systemImage: "airplane.departure",
                        title: "No trips planned yet",
                        message: "Create a trip to start planning days, budgets and bookings.",
                        actionTitle: "Plan a trip"
                    ) { router.present(.createTrip(destinationId: nil)) }
                } else {
                    ScrollView(.horizontal, showsIndicators: false) {
                        LazyHStack(spacing: 14) {
                            ForEach(overview.upcomingTrips) { trip in
                                Button { router.push(.tripDetails(id: trip.id)) } label: {
                                    TripCardView(trip: trip, imageUrl: trip.destinationId.flatMap { covers[$0] }).frame(width: 300)
                                }
                                .buttonStyle(.plain)
                            }
                        }
                        .scrollTargetLayout()
                    }
                    .scrollTargetBehavior(.viewAligned)
                }

                SectionHeader(title: "Popular destinations", actionTitle: "Explore") { router.selectedTab = .explore }
                ScrollView(.horizontal, showsIndicators: false) {
                    LazyHStack(spacing: 12) {
                        ForEach(overview.popularDestinations) { destination in
                            Button { router.push(.destination(id: destination.id)) } label: {
                                DestinationCardView(destination: destination) { Task { await model.toggleSaved(destination) } }
                                    .frame(width: 160)
                            }
                            .buttonStyle(.plain)
                        }
                    }
                }

                if !overview.recentActivity.isEmpty {
                    SectionHeader(title: "Recent activity")
                    VStack(spacing: 0) {
                        ForEach(Array(overview.recentActivity.enumerated()), id: \.offset) { _, activity in
                            Button { router.push(.tripDetails(id: activity.tripId)) } label: { ActivityRow(activity: activity) }
                                .buttonStyle(.plain)
                        }
                    }
                }
            }
            .padding(.horizontal, 20)
            .padding(.vertical, Spacing.md)
        }
        .background(Color(.systemGroupedBackground))
    }

    private var greeting: String {
        switch Calendar.current.component(.hour, from: Date()) {
        case 5..<12: return "Good morning,"
        case 12..<17: return "Good afternoon,"
        default: return "Good evening,"
        }
    }
}

private struct QuickAction: View {
    let symbol: String
    let title: String
    let action: () -> Void

    var body: some View {
        Button(action: action) {
            VStack(spacing: Spacing.sm) {
                Image(systemName: symbol)
                    .font(.headline)
                    .frame(width: 40, height: 40)
                    .background(Brand.ocean.opacity(0.15), in: Circle())
                    .foregroundStyle(Brand.ocean)
                Text(title).font(.subheadline.weight(.semibold)).foregroundStyle(.primary)
            }
            .frame(maxWidth: .infinity)
            .padding(.vertical, Spacing.md)
            .background(Color(.secondarySystemGroupedBackground), in: RoundedRectangle(cornerRadius: 18, style: .continuous))
        }
        .buttonStyle(.plain)
    }
}

private struct ActivityRow: View {
    let activity: RecentActivity

    var body: some View {
        HStack(spacing: Spacing.md) {
            Image(systemName: symbol)
                .frame(width: 40, height: 40)
                .background(Brand.sunset.opacity(0.15), in: Circle())
                .foregroundStyle(Brand.sunset)
            VStack(alignment: .leading, spacing: 2) {
                Text(title).font(.body).lineLimit(1)
                Text(subtitle).font(.footnote).foregroundStyle(.secondary).lineLimit(1)
            }
            Spacer()
        }
        .padding(.vertical, 10)
        .contentShape(Rectangle())
        .accessibilityElement(children: .combine)
    }

    private var symbol: String { activity is RecentActivity.TripCreated ? "suitcase" : "receipt" }

    private var title: String {
        if let created = activity as? RecentActivity.TripCreated { return "Planned \(created.trip.title)" }
        if let expense = activity as? RecentActivity.ExpenseAdded { return "\(expense.expense.title) · \(Format.money(expense.expense.amount))" }
        return ""
    }

    private var subtitle: String {
        if let created = activity as? RecentActivity.TripCreated { return Format.tripDates(created.trip) }
        if let expense = activity as? RecentActivity.ExpenseAdded { return "\(expense.tripTitle) · paid by \(expense.expense.paidBy)" }
        return ""
    }
}
