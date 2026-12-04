import Foundation

/// Debug-only launch argument used by the screenshot workflow (.github/workflows/screenshots.yml):
///
///     xcrun simctl launch booted com.manihq.tripmate -screenshot trip
///
/// It completes onboarding with a demo name and opens one screen. Ignored in release builds.
enum ScreenshotMode {
    static let demoName = "Alex"

    static var screen: String? {
        #if DEBUG
        return UserDefaults.standard.string(forKey: "screenshot")
        #else
        return nil
        #endif
    }

    /// Applies the requested screen to the router; ids refer to the bundled seed data.
    @MainActor
    static func apply(_ screen: String, to router: AppRouter) {
        switch screen {
        case "trips": router.selectedTab = .trips
        case "trip": router.homePath = [.tripDetails(id: "seed-trip-kyoto")]
        case "itinerary": router.homePath = [.tripDetails(id: "seed-trip-kyoto"), .itinerary(tripId: "seed-trip-kyoto")]
        case "expenses": router.homePath = [.tripDetails(id: "seed-trip-lisbon"), .expenses(tripId: "seed-trip-lisbon")]
        case "explore": router.selectedTab = .explore
        case "destination": router.homePath = [.destination(id: "santorini")]
        case "profile": router.selectedTab = .profile
        default: break
        }
    }
}
