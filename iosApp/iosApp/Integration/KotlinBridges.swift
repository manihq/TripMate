import Foundation
import Shared

/// kotlinx-datetime types as exported by Kotlin/Native.
typealias KLocalDate = Kotlinx_datetimeLocalDate
typealias KLocalTime = Kotlinx_datetimeLocalTime

/// Conversions between Foundation dates and kotlinx-datetime values. All conversions use the user's
/// current calendar so a date picked in SwiftUI is the same calendar day in shared code.
enum DateBridge {
    static var calendar: Calendar { Calendar.current }

    static func localDate(from date: Date) -> KLocalDate {
        let parts = calendar.dateComponents([.year, .month, .day], from: date)
        return Shared.DateBridge.shared.date(year: Int32(parts.year ?? 2000), month: Int32(parts.month ?? 1), day: Int32(parts.day ?? 1))
    }

    static func date(from local: KLocalDate) -> Date {
        let bridge = Shared.DateBridge.shared
        let components = DateComponents(year: Int(bridge.year(date: local)), month: Int(bridge.month(date: local)), day: Int(bridge.day(date: local)))
        return calendar.date(from: components) ?? Date()
    }

    static func localTime(from date: Date) -> KLocalTime {
        let parts = calendar.dateComponents([.hour, .minute], from: date)
        return Shared.DateBridge.shared.time(hour: Int32(parts.hour ?? 0), minute: Int32(parts.minute ?? 0))
    }

    static func date(from time: KLocalTime, on day: Date = Date()) -> Date {
        let bridge = Shared.DateBridge.shared
        return calendar.date(bySettingHour: Int(bridge.hour(time: time)), minute: Int(bridge.minute(time: time)), second: 0, of: day) ?? day
    }
}

/// Display formatting. Money is formatted by shared Kotlin code (the platform formatter in the device locale)
/// so both apps show identical amounts.
enum Format {
    static func money(_ money: Money) -> String { MoneyFormatter.shared.formatLocalized(money: money, localeTag: nil) }
    static func moneyCompact(_ money: Money) -> String { MoneyFormatter.shared.formatCompact(money: money) }

    static func date(_ local: KLocalDate) -> String {
        DateBridge.date(from: local).formatted(.dateTime.day().month(.abbreviated).year())
    }

    static func shortDate(_ local: KLocalDate) -> String {
        DateBridge.date(from: local).formatted(.dateTime.day().month(.abbreviated))
    }

    static func weekday(_ local: KLocalDate) -> String {
        DateBridge.date(from: local).formatted(.dateTime.weekday(.abbreviated).day().month(.abbreviated))
    }

    static func time(_ local: KLocalTime) -> String {
        DateBridge.date(from: local).formatted(date: .omitted, time: .shortened)
    }

    static func dateRange(_ start: KLocalDate, _ end: KLocalDate) -> String {
        if Shared.DateBridge.shared.isSameDay(a: start, b: end) { return date(start) }
        return "\(shortDate(start)) – \(date(end))"
    }

    static func tripDates(_ trip: Trip) -> String {
        let days = Int(trip.durationDays)
        return "\(dateRange(trip.startDate, trip.endDate)) · \(days) \(days == 1 ? "day" : "days")"
    }

    static func timeRange(_ start: KLocalTime?, _ end: KLocalTime?) -> String? {
        switch (start, end) {
        case let (start?, end?): return "\(time(start)) – \(time(end))"
        case let (start?, nil): return time(start)
        default: return nil
        }
    }
}

extension Shared.Currency: Identifiable {
    public var id: String { code }
}

extension Trip: Identifiable {}
extension Destination: Identifiable {}
extension ItineraryItem: Identifiable {}
extension Expense: Identifiable {}
