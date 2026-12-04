import SwiftUI
import Shared

struct SplashView: View {
    @Environment(AppModel.self) private var appModel
    @State private var appeared = false

    var body: some View {
        ZStack {
            LinearGradient(colors: [Brand.ocean, Brand.oceanDark], startPoint: .top, endPoint: .bottom).ignoresSafeArea()
            VStack(spacing: Spacing.md) {
                Image(systemName: "mappin.and.ellipse")
                    .font(.system(size: 64, weight: .semibold))
                    .foregroundStyle(.white, Brand.gold)
                Text(AppInfo.shared.NAME).font(.display(.largeTitle)).foregroundStyle(.white).accessibilityAddTraits(.isHeader)
                Text(AppInfo.shared.TAGLINE).font(.body).foregroundStyle(.white.opacity(0.85)).multilineTextAlignment(.center)
                if case let .failed(message) = appModel.phase {
                    Text(message).foregroundStyle(.white).multilineTextAlignment(.center).padding(.top)
                    Button("Try again") { Task { await appModel.start() } }
                        .buttonStyle(.borderedProminent)
                        .tint(Brand.gold)
                } else {
                    ProgressView().tint(.white).padding(.top, Spacing.lg)
                }
            }
            .padding(Spacing.xl)
            .opacity(appeared ? 1 : 0)
            .scaleEffect(appeared ? 1 : 0.96)
        }
        .onAppear { withAnimation(.easeOut(duration: 0.6)) { appeared = true } }
    }
}

@MainActor
@Observable
final class OnboardingModel {
    var page = 0
    var name = ""
    private(set) var isSaving = false
    private(set) var error: String?
    let pageCount = 3
    private let repository: TripMateRepository

    init(repository: TripMateRepository = AppDependencies.shared.repository) {
        self.repository = repository
    }

    var isLastPage: Bool { page == pageCount - 1 }

    func finish() async -> Bool {
        guard !isSaving else { return false }
        isSaving = true
        defer { isSaving = false }
        let trimmed = name.trimmingCharacters(in: .whitespacesAndNewlines)
        switch await repository.completeOnboarding(name: trimmed.isEmpty ? "Traveler" : String(trimmed.prefix(40))) {
        case .success: return true
        case let .failure(error):
            self.error = error.message
            return false
        }
    }
}

struct OnboardingView: View {
    @Environment(AppModel.self) private var appModel
    @State private var model = OnboardingModel()
    @FocusState private var nameFocused: Bool

    private let pages: [(symbol: String, title: String, body: String)] = [
        ("point.topleft.down.to.point.bottomright.curvepath", "Plan every day", "Build day-by-day itineraries, reorder activities and keep every booking in one timeline."),
        ("creditcard", "Track and split costs", "Log expenses in any currency, watch your budget and see exactly who owes whom."),
        ("safari", "Discover and save", "Browse hand-picked destinations and save the places you dream about. Everything works offline."),
    ]

    var body: some View {
        VStack {
            HStack {
                Spacer()
                if !model.isLastPage {
                    Button("Skip") { withAnimation { model.page = model.pageCount - 1 } }.padding()
                }
            }
            TabView(selection: $model.page) {
                ForEach(pages.indices, id: \.self) { index in
                    VStack(spacing: Spacing.lg) {
                        Spacer()
                        Image(systemName: pages[index].symbol)
                            .font(.system(size: 64, weight: .medium))
                            .foregroundStyle(.white)
                            .frame(width: 160, height: 160)
                            .background(LinearGradient(colors: [Brand.ocean, Brand.lagoon], startPoint: .topLeading, endPoint: .bottomTrailing), in: Circle())
                            .accessibilityHidden(true)
                        Text(pages[index].title).font(.display(.title)).accessibilityAddTraits(.isHeader)
                        Text(pages[index].body).font(.body).foregroundStyle(.secondary).multilineTextAlignment(.center)
                        if index == pages.count - 1 {
                            TextField("What should we call you?", text: $model.name)
                                .textContentType(.givenName)
                                .submitLabel(.done)
                                .focused($nameFocused)
                                .padding()
                                .background(Color(.secondarySystemBackground), in: RoundedRectangle(cornerRadius: 14))
                            if let error = model.error { Text(error).foregroundStyle(.red).font(.footnote) }
                        }
                        Spacer()
                    }
                    .padding(.horizontal, Spacing.xl)
                    .tag(index)
                }
            }
            .tabViewStyle(.page(indexDisplayMode: .always))
            .indexViewStyle(.page(backgroundDisplayMode: .always))

            Button {
                if model.isLastPage {
                    Task { if await model.finish() { appModel.finishOnboarding() } }
                } else {
                    withAnimation { model.page += 1 }
                }
            } label: {
                Text(model.isLastPage ? "Get started" : "Next").frame(maxWidth: .infinity).padding(.vertical, 6)
            }
            .buttonStyle(.borderedProminent)
            .tint(Brand.ocean)
            .disabled(model.isSaving)
            .padding(Spacing.lg)
        }
    }
}
