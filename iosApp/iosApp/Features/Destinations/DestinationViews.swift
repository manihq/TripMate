import SwiftUI
import Shared

// MARK: - Explore

@MainActor
@Observable
final class DestinationsModel {
    private(set) var state: LoadState<[Destination]> = .loading
    var query = ""
    var message: String?
    /// Non-nil while "Near me" is active: user's position used to sort by distance.
    private(set) var nearMe: (latitude: Double, longitude: Double)?
    private(set) var distances: [String: String] = [:]
    private(set) var isLocating = false
    private let repository: TripMateRepository
    private let location = LocationProvider()

    init(repository: TripMateRepository = AppDependencies.shared.repository) {
        self.repository = repository
    }

    /// Restarted by `.task(id: query)`; the short sleep debounces typing and cancellation stops the old stream.
    func observe(query: String) async {
        try? await Task.sleep(for: .milliseconds(200))
        guard !Task.isCancelled else { return }
        do {
            for try await list in repository.destinations(query: query.trimmingCharacters(in: .whitespaces)) {
                state = list.isEmpty ? .empty : .loaded(list)
            }
        } catch {
            if let mapped = SharedErrorMapper.map(error) { state = .failed(mapped.message) }
        }
    }

    func refresh() async {
        if case let .failure(error) = await repository.refreshDestinations() { message = error.message }
    }

    func locate() async {
        isLocating = true
        defer { isLocating = false }
        do {
            let coordinate = try await location.currentLocation()
            nearMe = (coordinate.latitude, coordinate.longitude)
        } catch LocationProvider.LocationError.denied {
            message = "Allow location access for TripMate in Settings to sort destinations by distance."
        } catch {
            message = "Your location isn't available right now."
        }
    }

    func clearNearMe() {
        nearMe = nil
        distances = [:]
    }

    /// Streams destinations sorted by distance while "Near me" is active.
    func observeNearby(latitude: Double, longitude: Double) async {
        let facade = SharedModuleProvider.shared.facade
        do {
            for try await list in repository.nearbyDestinations(latitude: latitude, longitude: longitude) {
                distances = Dictionary(list.map { ($0.destination.id, facade.formatDistance(km: $0.distanceKm)) }, uniquingKeysWith: { first, _ in first })
                let destinations = list.map(\.destination)
                state = destinations.isEmpty ? .empty : .loaded(destinations)
            }
        } catch {
            if let mapped = SharedErrorMapper.map(error) { state = .failed(mapped.message) }
        }
    }

    func toggleSaved(_ destination: Destination) async {
        if case let .failure(error) = await repository.toggleSaved(destination) { message = error.message }
    }
}

struct DestinationsView: View {
    @Environment(AppRouter.self) private var router
    @State private var model = DestinationsModel()

    private let columns = [GridItem(.adaptive(minimum: 160), spacing: 12)]

    var body: some View {
        ScrollView {
            HStack {
                Text("Hand-picked places for your next trip")
                    .font(.subheadline)
                    .foregroundStyle(.secondary)
                Spacer()
                Button {
                    if model.nearMe != nil { model.clearNearMe() } else { Task { await model.locate() } }
                } label: {
                    ChipView(title: model.isLocating ? "Locating…" : "Near me", systemImage: "location", isSelected: model.nearMe != nil)
                }
                .buttonStyle(.plain)
                .disabled(model.isLocating)
            }
            .padding(.horizontal, Spacing.md)
            switch model.state {
            case .loading:
                ProgressView().padding(.top, 80)
            case let .failed(message):
                ErrorStateView(message: message) { Task { await model.refresh() } }
            case .empty:
                EmptyStateView(systemImage: "magnifyingglass", title: "No matches", message: "Try another city, country or a tag like “beach” or “food”.")
                    .padding(.top, 40)
            case let .loaded(destinations):
                LazyVGrid(columns: columns, spacing: 12) {
                    ForEach(destinations) { destination in
                        VStack(alignment: .leading, spacing: 4) {
                            Button { router.push(.destination(id: destination.id)) } label: {
                                DestinationCardView(destination: destination) { Task { await model.toggleSaved(destination) } }
                            }
                            .buttonStyle(.plain)
                            if let distance = model.distances[destination.id] {
                                Text("\(distance) away").font(.caption).foregroundStyle(.secondary).padding(.leading, 4)
                            }
                        }
                    }
                }
                .padding(Spacing.md)
            }
        }
        .background(Color(.systemGroupedBackground))
        .navigationTitle("Explore")
        .searchable(text: $model.query, prompt: "City, country or vibe (beach, food…)")
        .refreshable { await model.refresh() }
        .task(id: "\(model.query)|\(model.nearMe.map { "\($0.latitude),\($0.longitude)" } ?? "")") {
            if let point = model.nearMe {
                await model.observeNearby(latitude: point.latitude, longitude: point.longitude)
            } else {
                await model.observe(query: model.query)
            }
        }
        .onAppear {
            // Home's search field hands its query over through the router.
            if !router.exploreQuery.isEmpty {
                model.query = router.exploreQuery
                router.exploreQuery = ""
            }
        }
        .onChange(of: router.exploreQuery) { _, newValue in
            if !newValue.isEmpty { model.query = newValue; router.exploreQuery = "" }
        }
        .alert("Notice", isPresented: Binding(get: { model.message != nil }, set: { if !$0 { model.message = nil } })) {
            Button("OK", role: .cancel) {}
        } message: { Text(model.message ?? "") }
    }
}

// MARK: - Destination details

@MainActor
@Observable
final class DestinationDetailsModel {
    let destinationId: String
    private(set) var state: LoadState<Destination> = .loading
    var message: String?
    private let repository: TripMateRepository

    init(destinationId: String, repository: TripMateRepository = AppDependencies.shared.repository) {
        self.destinationId = destinationId
        self.repository = repository
    }

    func observe() async {
        do {
            for try await destination in repository.destination(id: destinationId) {
                state = destination.map { .loaded($0) } ?? .failed("This destination no longer exists.")
            }
        } catch {
            if let mapped = SharedErrorMapper.map(error) { state = .failed(mapped.message) }
        }
    }

    func toggleSaved() async {
        guard let destination = state.value else { return }
        if case let .failure(error) = await repository.toggleSaved(destination) { message = error.message }
    }
}

struct DestinationDetailsView: View {
    @Environment(AppRouter.self) private var router
    @State private var model: DestinationDetailsModel

    init(destinationId: String) {
        _model = State(initialValue: DestinationDetailsModel(destinationId: destinationId))
    }

    var body: some View {
        Group {
            switch model.state {
            case .loading, .empty: ProgressView()
            case let .failed(message): ErrorStateView(message: message)
            case let .loaded(destination): details(destination)
            }
        }
        .navigationBarTitleDisplayMode(.inline)
        .task { await model.observe() }
        .alert("Notice", isPresented: Binding(get: { model.message != nil }, set: { if !$0 { model.message = nil } })) {
            Button("OK", role: .cancel) {}
        } message: { Text(model.message ?? "") }
    }

    private func details(_ destination: Destination) -> some View {
        ScrollView {
            VStack(alignment: .leading, spacing: Spacing.md) {
                ZStack(alignment: .bottomLeading) {
                    TravelImage(url: destination.imageUrl, accessibilityLabel: "Photo of \(destination.name)")
                        .frame(height: 360)
                        .clipped()
                    Brand.scrim
                    VStack(alignment: .leading, spacing: Spacing.sm) {
                        RatingPill(rating: destination.rating)
                        Text(destination.name).font(.display(.largeTitle)).foregroundStyle(.white).accessibilityAddTraits(.isHeader)
                        Text(destination.country).font(.headline).foregroundStyle(.white.opacity(0.9))
                    }
                    .padding(20)
                }
                .frame(height: 360)

                VStack(alignment: .leading, spacing: Spacing.md) {
                    Text(destination.description_).font(.body)
                    VStack(spacing: 0) {
                        LabeledContent {
                            Text(destination.bestSeason.isEmpty ? "All year" : destination.bestSeason)
                        } label: {
                            Label("Best time to visit", systemImage: "sun.max").foregroundStyle(Brand.sunset)
                        }
                        .padding()
                        Divider()
                        LabeledContent {
                            Text(String(format: "%.4f, %.4f", destination.latitude, destination.longitude))
                        } label: {
                            Label("Coordinates", systemImage: "globe").foregroundStyle(Brand.ocean)
                        }
                        .padding()
                    }
                    .background(Color(.secondarySystemGroupedBackground), in: RoundedRectangle(cornerRadius: 18, style: .continuous))
                    if !destination.tags.isEmpty {
                        FlowLayout {
                            ForEach(destination.tags, id: \.self) { ChipView(title: $0.capitalized) }
                        }
                    }
                    DestinationMapView(name: destination.name, latitude: destination.latitude, longitude: destination.longitude)
                }
                .padding(.horizontal, 20)
            }
            .padding(.bottom, 100)
        }
        .ignoresSafeArea(edges: .top)
        .safeAreaInset(edge: .bottom) {
            HStack(spacing: 12) {
                Button { Task { await model.toggleSaved() } } label: {
                    Label(destination.isSaved ? "Saved" : "Save", systemImage: destination.isSaved ? "heart.fill" : "heart")
                        .frame(maxWidth: .infinity)
                        .padding(.vertical, 6)
                }
                .buttonStyle(.bordered)
                .tint(destination.isSaved ? Brand.sunset : Brand.ocean)
                .sensoryFeedback(.selection, trigger: destination.isSaved)

                Button { router.present(.createTrip(destinationId: destination.id)) } label: {
                    Label("Plan a trip", systemImage: "airplane.departure")
                        .frame(maxWidth: .infinity)
                        .padding(.vertical, 6)
                }
                .buttonStyle(.borderedProminent)
                .tint(Brand.ocean)
            }
            .padding()
            .background(.bar)
        }
    }
}
