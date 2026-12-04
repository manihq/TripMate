import SwiftUI
import Shared

/// Dependency container. View models default to `AppDependencies.shared.repository`, and tests inject fakes.
@MainActor
final class AppDependencies {
    static let shared = AppDependencies()
    let repository: TripMateRepository

    init(repository: TripMateRepository? = nil) {
        self.repository = repository ?? SharedRepositoryAdapter()
    }
}

/// Generic loading / loaded / empty / failed state used by list and detail screens.
enum LoadState<Value> {
    case loading
    case empty
    case loaded(Value)
    case failed(String)

    var value: Value? {
        if case let .loaded(value) = self { return value }
        return nil
    }
}

/// Push destinations inside a tab's `NavigationStack`.
enum Route: Hashable {
    case tripDetails(id: String)
    case itinerary(tripId: String)
    case expenses(tripId: String)
    case destination(id: String)
    case settings
}

/// Modal forms, presented as native sheets.
enum SheetRoute: Identifiable {
    case createTrip(destinationId: String?)
    case editTrip(id: String)
    case addActivity(tripId: String, date: KLocalDate?)
    case editActivity(tripId: String, itemId: String)
    case addExpense(tripId: String)
    case editExpense(tripId: String, expenseId: String)

    var id: String {
        switch self {
        case let .createTrip(destinationId): return "createTrip-\(destinationId ?? "")"
        case let .editTrip(id): return "editTrip-\(id)"
        case let .addActivity(tripId, date): return "addActivity-\(tripId)-\(date.map(Format.date) ?? "")"
        case let .editActivity(tripId, itemId): return "editActivity-\(tripId)-\(itemId)"
        case let .addExpense(tripId): return "addExpense-\(tripId)"
        case let .editExpense(tripId, expenseId): return "editExpense-\(tripId)-\(expenseId)"
        }
    }
}

enum AppTab: Hashable { case home, trips, explore, saved, profile }

/// Shared navigation state so any screen can switch tabs or open a sheet.
@MainActor
@Observable
final class AppRouter {
    var selectedTab: AppTab = .home
    var homePath: [Route] = []
    var tripsPath: [Route] = []
    var explorePath: [Route] = []
    var savedPath: [Route] = []
    var profilePath: [Route] = []
    var sheet: SheetRoute?
    var exploreQuery: String = ""

    func push(_ route: Route) {
        switch selectedTab {
        case .home: homePath.append(route)
        case .trips: tripsPath.append(route)
        case .explore: explorePath.append(route)
        case .saved: savedPath.append(route)
        case .profile: profilePath.append(route)
        }
    }

    func pop() {
        switch selectedTab {
        case .home: _ = homePath.popLast()
        case .trips: _ = tripsPath.popLast()
        case .explore: _ = explorePath.popLast()
        case .saved: _ = savedPath.popLast()
        case .profile: _ = profilePath.popLast()
        }
    }

    func present(_ sheet: SheetRoute) { self.sheet = sheet }

    func openExplore(query: String) {
        exploreQuery = query
        selectedTab = .explore
    }
}

/// Resolves a `Route` to its screen. Used by every tab's `navigationDestination`.
struct RouteDestination: View {
    let route: Route

    var body: some View {
        switch route {
        case let .tripDetails(id): TripDetailsView(tripId: id)
        case let .itinerary(tripId): ItineraryView(tripId: tripId)
        case let .expenses(tripId): ExpensesView(tripId: tripId)
        case let .destination(id): DestinationDetailsView(destinationId: id)
        case .settings: SettingsView()
        }
    }
}

/// Resolves a `SheetRoute` to its form.
struct SheetDestination: View {
    let sheet: SheetRoute

    var body: some View {
        switch sheet {
        case let .createTrip(destinationId): CreateTripView(tripId: nil, presetDestinationId: destinationId)
        case let .editTrip(id): CreateTripView(tripId: id, presetDestinationId: nil)
        case let .addActivity(tripId, date): AddItineraryView(tripId: tripId, itemId: nil, presetDate: date)
        case let .editActivity(tripId, itemId): AddItineraryView(tripId: tripId, itemId: itemId, presetDate: nil)
        case let .addExpense(tripId): AddExpenseView(tripId: tripId, expenseId: nil)
        case let .editExpense(tripId, expenseId): AddExpenseView(tripId: tripId, expenseId: expenseId)
        }
    }
}

/// The five-tab shell, each tab with its own navigation stack.
struct MainTabView: View {
    @Environment(AppRouter.self) private var router

    var body: some View {
        @Bindable var router = router
        TabView(selection: $router.selectedTab) {
            NavigationStack(path: $router.homePath) {
                HomeView().navigationDestination(for: Route.self) { RouteDestination(route: $0) }
            }
            .tabItem { Label("Home", systemImage: "house") }
            .tag(AppTab.home)

            NavigationStack(path: $router.tripsPath) {
                TripsView().navigationDestination(for: Route.self) { RouteDestination(route: $0) }
            }
            .tabItem { Label("Trips", systemImage: "suitcase") }
            .tag(AppTab.trips)

            NavigationStack(path: $router.explorePath) {
                DestinationsView().navigationDestination(for: Route.self) { RouteDestination(route: $0) }
            }
            .tabItem { Label("Explore", systemImage: "safari") }
            .tag(AppTab.explore)

            NavigationStack(path: $router.savedPath) {
                SavedPlacesView().navigationDestination(for: Route.self) { RouteDestination(route: $0) }
            }
            .tabItem { Label("Saved", systemImage: "heart") }
            .tag(AppTab.saved)

            NavigationStack(path: $router.profilePath) {
                ProfileView().navigationDestination(for: Route.self) { RouteDestination(route: $0) }
            }
            .tabItem { Label("Profile", systemImage: "person.crop.circle") }
            .tag(AppTab.profile)
        }
        .tint(Brand.ocean)
        .sheet(item: $router.sheet) { sheet in
            SheetDestination(sheet: sheet)
        }
    }
}
