import SwiftUI
import Shared

@MainActor
@Observable
final class SavedPlacesModel {
    private(set) var state: LoadState<[SavedDestination]> = .loading
    var message: String?
    private let repository: TripMateRepository

    init(repository: TripMateRepository = AppDependencies.shared.repository) {
        self.repository = repository
    }

    func observe() async {
        do {
            for try await saved in repository.savedDestinations() { state = saved.isEmpty ? .empty : .loaded(saved) }
        } catch {
            if let mapped = SharedErrorMapper.map(error) { state = .failed(mapped.message) }
        }
    }

    func remove(_ saved: SavedDestination) async {
        if case let .failure(error) = await repository.removeSaved(destinationId: saved.destination.id) { message = error.message }
    }
}

struct SavedPlacesView: View {
    @Environment(AppRouter.self) private var router
    @State private var model = SavedPlacesModel()

    var body: some View {
        Group {
            switch model.state {
            case .loading: ProgressView()
            case let .failed(message): ErrorStateView(message: message)
            case .empty:
                EmptyStateView(systemImage: "heart", title: "Nothing saved yet",
                               message: "Tap the heart on any destination to keep it here, even offline.", actionTitle: "Explore destinations") {
                    router.selectedTab = .explore
                }
            case let .loaded(saved):
                List {
                    ForEach(saved, id: \.place.id) { item in
                        Button { router.push(.destination(id: item.destination.id)) } label: {
                            HStack(spacing: Spacing.md) {
                                TravelImage(url: item.destination.imageUrl)
                                    .frame(width: 84, height: 84)
                                    .clipShape(RoundedRectangle(cornerRadius: 16, style: .continuous))
                                VStack(alignment: .leading, spacing: 2) {
                                    Text(item.place.name).font(.headline).foregroundStyle(.primary)
                                    Text(item.place.location).font(.subheadline).foregroundStyle(.secondary)
                                    Text(item.place.category.label).font(.caption.weight(.semibold)).foregroundStyle(Brand.ocean)
                                }
                                Spacer()
                            }
                        }
                        .swipeActions {
                            Button(role: .destructive) { Task { await model.remove(item) } } label: { Label("Remove", systemImage: "heart.slash") }
                        }
                        .accessibilityAction(named: "Remove from saved") { Task { await model.remove(item) } }
                    }
                }
                .listStyle(.insetGrouped)
            }
        }
        .navigationTitle("Saved places")
        .task { await model.observe() }
        .alert("Couldn't remove", isPresented: Binding(get: { model.message != nil }, set: { if !$0 { model.message = nil } })) {
            Button("OK", role: .cancel) {}
        } message: { Text(model.message ?? "") }
    }
}
