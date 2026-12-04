import CoreLocation
import Foundation
import Shared
import SwiftUI
import UIKit
import UserNotifications

/// iOS implementation of the shared `TripReminderScheduler` interface using UserNotifications.
/// Shared code decides which reminders should exist; this class only delivers them.
final class IOSTripReminderScheduler: NSObject, TripReminderScheduler {
    private let center = UNUserNotificationCenter.current()

    func replaceAll(reminders: [TripReminder]) {
        removeOurPendingRequests { [center] in
            for reminder in reminders {
                let content = UNMutableNotificationContent()
                content.title = reminder.title
                content.body = reminder.body
                content.sound = .default

                let bridge = Shared.DateBridge.shared
                var components = DateComponents()
                components.year = Int(bridge.year(date: reminder.date))
                components.month = Int(bridge.month(date: reminder.date))
                components.day = Int(bridge.day(date: reminder.date))
                components.hour = Int(reminder.hour)
                components.minute = Int(reminder.minute)
                // Skip reminders whose time has already passed today.
                if let fireDate = Calendar.current.date(from: components), fireDate <= Date() { continue }

                let trigger = UNCalendarNotificationTrigger(dateMatching: components, repeats: false)
                center.add(UNNotificationRequest(identifier: reminder.id, content: content, trigger: trigger))
            }
        }
    }

    func cancelAll() {
        removeOurPendingRequests {}
    }

    /// Removes only TripMate's own reminder requests, identified by the shared id prefix.
    private func removeOurPendingRequests(then completion: @escaping () -> Void) {
        let prefix = TripReminderPlanner.shared.ID_PREFIX
        center.getPendingNotificationRequests { [center] requests in
            let ids = requests.map(\.identifier).filter { $0.hasPrefix(prefix) }
            center.removePendingNotificationRequests(withIdentifiers: ids)
            completion()
        }
    }

    /// Asks for permission the first time the user enables reminders.
    static func requestAuthorization() async -> Bool {
        (try? await UNUserNotificationCenter.current().requestAuthorization(options: [.alert, .sound, .badge])) ?? false
    }
}

/// One-shot, approximate location using CoreLocation. Permission is requested only when "Near me" is tapped.
@MainActor
final class LocationProvider: NSObject, CLLocationManagerDelegate {
    enum LocationError: Error { case denied, unavailable }

    private let manager = CLLocationManager()
    private var continuation: CheckedContinuation<CLLocationCoordinate2D, Error>?

    override init() {
        super.init()
        manager.delegate = self
        manager.desiredAccuracy = kCLLocationAccuracyKilometer
    }

    func currentLocation() async throws -> CLLocationCoordinate2D {
        if let pending = continuation {
            continuation = nil
            pending.resume(throwing: LocationError.unavailable)
        }
        return try await withCheckedThrowingContinuation { continuation in
            self.continuation = continuation
            switch manager.authorizationStatus {
            case .notDetermined: manager.requestWhenInUseAuthorization()
            case .denied, .restricted: finish(.failure(LocationError.denied))
            default: manager.requestLocation()
            }
        }
    }

    private func finish(_ result: Result<CLLocationCoordinate2D, Error>) {
        continuation?.resume(with: result)
        continuation = nil
    }

    nonisolated func locationManagerDidChangeAuthorization(_ manager: CLLocationManager) {
        Task { @MainActor in
            guard continuation != nil else { return }
            switch manager.authorizationStatus {
            case .authorizedWhenInUse, .authorizedAlways: manager.requestLocation()
            case .denied, .restricted: finish(.failure(LocationError.denied))
            default: break
            }
        }
    }

    nonisolated func locationManager(_ manager: CLLocationManager, didUpdateLocations locations: [CLLocation]) {
        guard let coordinate = locations.last?.coordinate else { return }
        Task { @MainActor in finish(.success(coordinate)) }
    }

    nonisolated func locationManager(_ manager: CLLocationManager, didFailWithError error: Error) {
        Task { @MainActor in finish(.failure(LocationError.unavailable)) }
    }
}

/// Writes the shared CSV to a temporary file for the share sheet.
enum CsvFileWriter {
    static func write(_ export: CsvExport) throws -> URL {
        let directory = FileManager.default.temporaryDirectory.appendingPathComponent("exports", isDirectory: true)
        try FileManager.default.createDirectory(at: directory, withIntermediateDirectories: true)
        let url = directory.appendingPathComponent(export.fileName)
        try export.content.write(to: url, atomically: true, encoding: .utf8)
        return url
    }
}

/// Stores a picked cover photo in Application Support so it survives restarts, returning a file URL string.
enum CoverImageStore {
    static func save(_ data: Data) throws -> String {
        let directory = try FileManager.default.url(for: .applicationSupportDirectory, in: .userDomainMask, appropriateFor: nil, create: true)
            .appendingPathComponent("covers", isDirectory: true)
        try FileManager.default.createDirectory(at: directory, withIntermediateDirectories: true)
        let url = directory.appendingPathComponent("\(UUID().uuidString).jpg")
        let jpeg = UIImage(data: data)?.jpegData(compressionQuality: 0.85) ?? data
        try jpeg.write(to: url, options: .atomic)
        return url.absoluteString
    }
}

/// UIKit share sheet for a file.
struct ShareSheet: UIViewControllerRepresentable {
    let items: [Any]

    func makeUIViewController(context: Context) -> UIActivityViewController {
        UIActivityViewController(activityItems: items, applicationActivities: nil)
    }

    func updateUIViewController(_ controller: UIActivityViewController, context: Context) {}
}

struct ShareableFile: Identifiable {
    let url: URL
    var id: String { url.absoluteString }
}
