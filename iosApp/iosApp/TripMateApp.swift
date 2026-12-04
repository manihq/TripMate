import SwiftUI
import Shared

@main
struct TripMateApp: App {
    @State private var router = AppRouter()
    @State private var appModel = AppModel()

    var body: some Scene {
        WindowGroup {
            RootView()
                .environment(router)
                .environment(appModel)
                .preferredColorScheme(appModel.themeMode.colorScheme)
                .task { await appModel.observeTheme() }
        }
    }
}

/// App-level state: startup phase and the theme chosen in Settings.
@MainActor
@Observable
final class AppModel {
    enum Phase: Equatable { case launching, onboarding, ready, failed(String) }

    private(set) var phase: Phase = .launching
    private(set) var themeMode: ThemeMode = .system
    private let repository: TripMateRepository

    init(repository: TripMateRepository = AppDependencies.shared.repository) {
        self.repository = repository
    }

    func start() async {
        phase = .launching
        switch await repository.initialize() {
        case let .failure(error):
            phase = .failed(error.message)
        case .success:
            if let screen = ScreenshotMode.screen, !screen.isEmpty {
                _ = await repository.completeOnboarding(name: ScreenshotMode.demoName)
            }
            do {
                for try await profile in repository.profile() {
                    phase = profile.hasCompletedOnboarding ? .ready : .onboarding
                    break
                }
            } catch {
                phase = .failed(SharedErrorMapper.map(error)?.message ?? "Something went wrong.")
            }
        }
    }

    func finishOnboarding() { phase = .ready }

    func observeTheme() async {
        do {
            for try await profile in repository.profile() { themeMode = profile.themeMode }
        } catch {
            themeMode = .system
        }
    }
}

struct RootView: View {
    @Environment(AppModel.self) private var appModel
    @Environment(AppRouter.self) private var router

    var body: some View {
        Group {
            switch appModel.phase {
            case .launching, .failed: SplashView()
            case .onboarding: OnboardingView()
            case .ready: MainTabView()
            }
        }
        .animation(.easeInOut(duration: 0.35), value: appModel.phase)
        .onChange(of: appModel.phase) { _, phase in
            if phase == .ready, let screen = ScreenshotMode.screen { ScreenshotMode.apply(screen, to: router) }
        }
        .task { if appModel.phase == .launching { await appModel.start() } }
    }
}
