import Foundation
import Shared

/// Owns the Kotlin dependency graph for the lifetime of the app.
///
/// Koin is started exactly once with configuration read from Info.plist (populated from
/// `Configuration/Config.xcconfig` and an optional, untracked `Secrets.xcconfig`). An empty base URL
/// means the shared module uses its offline fake data source.
@MainActor
final class SharedModuleProvider {
    static let shared = SharedModuleProvider()

    let facade: SharedFacade
    /// Keeps notification reminders in sync with trips and settings for the app's lifetime.
    private var reminderSync: Cancellable?

    private init() {
        let info = Bundle.main.infoDictionary ?? [:]
        let baseUrl = (info["TripMateApiBaseURL"] as? String) ?? ""
        let apiKey = (info["TripMateApiKey"] as? String) ?? ""
        #if DEBUG
        let logging = true
        #else
        let logging = false
        #endif
        IosKoin.shared.start(baseUrl: baseUrl, apiKey: apiKey, enableLogging: logging, reminderScheduler: IOSTripReminderScheduler())
        facade = SharedFacade()
        reminderSync = facade.startReminderSync()
    }
}
