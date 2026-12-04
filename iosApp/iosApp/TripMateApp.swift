import SwiftUI
import Shared

@main
struct TripMateApp: App {
    var body: some Scene {
        WindowGroup {
            VStack(spacing: 8) {
                Text(AppInfo.shared.NAME).font(.largeTitle.bold())
                Text(AppInfo.shared.TAGLINE).font(.body).foregroundStyle(.secondary)
            }
        }
    }
}
