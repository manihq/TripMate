import SwiftUI
import Shared

// MARK: - Profile

struct ProfileStats: Equatable {
    var totalTrips = 0
    var upcomingTrips = 0
    var completedTrips = 0
    var destinations = 0
    var savedPlaces = 0

    /// Pure presentation logic, unit tested in iosAppTests.
    static func make(trips: [Trip], savedCount: Int) -> ProfileStats {
        ProfileStats(
            totalTrips: trips.count,
            upcomingTrips: trips.filter { $0.status == .upcoming }.count,
            completedTrips: trips.filter { $0.status == .completed }.count,
            destinations: Set(trips.map { $0.destination.split(separator: ",").last.map { $0.trimmingCharacters(in: .whitespaces).lowercased() } ?? "" }).count,
            savedPlaces: savedCount
        )
    }
}

@MainActor
@Observable
final class ProfileModel {
    private(set) var profile: UserProfile?
    private(set) var stats = ProfileStats()
    private(set) var error: String?
    private var trips: [Trip] = []
    private var savedCount = 0
    private let repository: TripMateRepository

    init(repository: TripMateRepository = AppDependencies.shared.repository) {
        self.repository = repository
    }

    func observe() async {
        await withTaskGroup(of: Void.self) { group in
            group.addTask { await self.observeProfile() }
            group.addTask { await self.observeTrips() }
            group.addTask { await self.observeSaved() }
        }
    }

    private func observeProfile() async {
        do { for try await value in repository.profile() { profile = value } } catch { self.error = SharedErrorMapper.map(error)?.message }
    }

    private func observeTrips() async {
        do {
            for try await value in repository.trips() {
                trips = value
                stats = ProfileStats.make(trips: trips, savedCount: savedCount)
            }
        } catch { self.error = SharedErrorMapper.map(error)?.message }
    }

    private func observeSaved() async {
        do {
            for try await value in repository.savedDestinations() {
                savedCount = value.count
                stats = ProfileStats.make(trips: trips, savedCount: savedCount)
            }
        } catch { self.error = SharedErrorMapper.map(error)?.message }
    }
}

struct ProfileView: View {
    @Environment(AppRouter.self) private var router
    @State private var model = ProfileModel()

    var body: some View {
        Group {
            if let error = model.error {
                ErrorStateView(message: error)
            } else if let profile = model.profile {
                List {
                    Section {
                        HStack(spacing: Spacing.md) {
                            Text(String(profile.name.first ?? "T").uppercased())
                                .font(.display(.title))
                                .foregroundStyle(.white)
                                .frame(width: 72, height: 72)
                                .background(LinearGradient(colors: [Brand.ocean, Brand.sunset], startPoint: .topLeading, endPoint: .bottomTrailing), in: Circle())
                                .accessibilityHidden(true)
                            VStack(alignment: .leading) {
                                Text(profile.name.isEmpty ? "Traveler" : profile.name).font(.display(.title2)).accessibilityAddTraits(.isHeader)
                                Text("Home currency: \(profile.homeCurrency.code)").font(.subheadline).foregroundStyle(.secondary)
                            }
                        }
                        .listRowBackground(Color.clear)
                    }
                    Section {
                        Grid(horizontalSpacing: 12, verticalSpacing: 12) {
                            GridRow {
                                StatTile(value: "\(model.stats.totalTrips)", label: "Trips")
                                StatTile(value: "\(model.stats.upcomingTrips)", label: "Upcoming")
                                StatTile(value: "\(model.stats.completedTrips)", label: "Completed")
                            }
                            GridRow {
                                StatTile(value: "\(model.stats.destinations)", label: "Destinations")
                                StatTile(value: "\(model.stats.savedPlaces)", label: "Saved places")
                                Color.clear
                            }
                        }
                        .listRowInsets(EdgeInsets())
                        .listRowBackground(Color.clear)
                    }
                    Section {
                        NavigationLink(value: Route.settings) {
                            Label("Settings", systemImage: "gearshape")
                        }
                        Label {
                            VStack(alignment: .leading) {
                                Text("Works offline")
                                Text("Trips, itineraries, expenses and saved places are stored on this device.")
                                    .font(.footnote).foregroundStyle(.secondary)
                            }
                        } icon: {
                            Image(systemName: "wifi.slash").foregroundStyle(Brand.ocean)
                        }
                    }
                }
                .listStyle(.insetGrouped)
            } else {
                ProgressView()
            }
        }
        .navigationTitle("Profile")
        .task { await model.observe() }
    }
}

// MARK: - Settings

@MainActor
@Observable
final class SettingsModel {
    private(set) var profile: UserProfile?
    var nameDraft = ""
    var message: String?
    private let repository: TripMateRepository

    init(repository: TripMateRepository = AppDependencies.shared.repository) {
        self.repository = repository
    }

    func observe() async {
        do {
            for try await value in repository.profile() {
                if profile == nil { nameDraft = value.name }
                profile = value
            }
        } catch {
            message = SharedErrorMapper.map(error)?.message
        }
    }

    var canSaveName: Bool {
        let trimmed = nameDraft.trimmingCharacters(in: .whitespaces)
        return !trimmed.isEmpty && trimmed != profile?.name
    }

    func saveName() async { await handle(repository.setName(nameDraft), success: "Name updated") }
    func setTheme(_ mode: ThemeMode) async { await handle(repository.setThemeMode(mode)) }
    func setCurrency(_ currency: Shared.Currency) async { await handle(repository.setHomeCurrency(currency)) }
    /// Enabling asks for notification permission first; reminders are only switched on if it's granted.
    func setNotifications(_ enabled: Bool) async {
        if enabled {
            guard await IOSTripReminderScheduler.requestAuthorization() else {
                message = "Allow notifications for TripMate in Settings to get trip reminders."
                return
            }
            await handle(repository.setNotificationsEnabled(true), success: "You'll get a reminder the day before each trip.")
        } else {
            await handle(repository.setNotificationsEnabled(false))
        }
    }

    private func handle(_ result: Result<Void, SharedError>, success: String? = nil) async {
        switch result {
        case .success: if let success { message = success }
        case let .failure(error): message = error.message
        }
    }
}

struct SettingsView: View {
    @State private var model = SettingsModel()

    var body: some View {
        Form {
            if let profile = model.profile {
                Section("Profile") {
                    TextField("Your name", text: $model.nameDraft).textContentType(.givenName)
                    Button("Save name") { Task { await model.saveName() } }.disabled(!model.canSaveName)
                }
                Section("Appearance") {
                    Picker("Theme", selection: Binding(get: { profile.themeMode }, set: { mode in Task { await model.setTheme(mode) } })) {
                        ForEach([ThemeMode.system, ThemeMode.light, ThemeMode.dark], id: \.self) { Text($0.label).tag($0) }
                    }
                    .pickerStyle(.segmented)
                }
                Section("Currency") {
                    Picker("Default for new trips", selection: Binding(get: { profile.homeCurrency }, set: { currency in Task { await model.setCurrency(currency) } })) {
                        ForEach(Shared.Currency.entries) { Text("\($0.code) · \($0.displayName)").tag($0) }
                    }
                }
                Section {
                    Toggle("Trip reminders", isOn: Binding(get: { profile.notificationsEnabled }, set: { enabled in Task { await model.setNotifications(enabled) } }))
                } header: {
                    Text("Notifications")
                } footer: {
                    Text("A reminder the day before each trip starts.")
                }
                Section("About") {
                    LabeledContent(AppInfo.shared.NAME, value: Bundle.main.object(forInfoDictionaryKey: "CFBundleShortVersionString") as? String ?? "")
                    Text(AppInfo.shared.TAGLINE).font(.footnote).foregroundStyle(.secondary)
                }
            } else {
                ProgressView()
            }
        }
        .navigationTitle("Settings")
        .task { await model.observe() }
        .alert("Settings", isPresented: Binding(get: { model.message != nil }, set: { if !$0 { model.message = nil } })) {
            Button("OK", role: .cancel) {}
        } message: { Text(model.message ?? "") }
    }
}
