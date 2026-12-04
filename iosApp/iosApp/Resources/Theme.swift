import SwiftUI
import Shared

/// TripMate's visual identity, mirrored from the Android theme (androidApp/.../theme/Theme.kt) so both apps
/// feel like one product while each follows its platform's conventions.
enum Brand {
    static let ocean = Color(red: 14 / 255, green: 110 / 255, blue: 115 / 255)
    static let oceanDark = Color(red: 10 / 255, green: 79 / 255, blue: 83 / 255)
    static let lagoon = Color(red: 94 / 255, green: 166 / 255, blue: 168 / 255)
    static let sand = Color(red: 247 / 255, green: 243 / 255, blue: 236 / 255)
    static let sunset = Color(red: 232 / 255, green: 131 / 255, blue: 58 / 255)
    static let gold = Color(red: 242 / 255, green: 182 / 255, blue: 109 / 255)

    static let heroGradient = LinearGradient(colors: [ocean, lagoon, gold], startPoint: .topLeading, endPoint: .bottomTrailing)
    static let scrim = LinearGradient(colors: [.clear, .black.opacity(0.72)], startPoint: .center, endPoint: .bottom)

    static let categoryPalette: [Color] = [
        ocean, sunset, Color(red: 108 / 255, green: 92 / 255, blue: 231 / 255),
        Color(red: 46 / 255, green: 158 / 255, blue: 91 / 255), Color(red: 217 / 255, green: 79 / 255, blue: 112 / 255), .gray,
    ]
}

enum Spacing {
    static let xs: CGFloat = 4
    static let sm: CGFloat = 8
    static let md: CGFloat = 16
    static let lg: CGFloat = 24
    static let xl: CGFloat = 32
}

extension Font {
    /// Serif display face for headings, matching Android's display typography.
    static func display(_ style: Font.TextStyle) -> Font { .system(style, design: .serif).weight(.semibold) }
}

extension ExpenseCategory {
    var color: Color { Brand.categoryPalette[Int(ordinal) % Brand.categoryPalette.count] }

    var symbol: String {
        switch self {
        case .accommodation: return "bed.double"
        case .food: return "fork.knife"
        case .transport: return "car"
        case .activities: return "ticket"
        case .shopping: return "bag"
        default: return "ellipsis.circle"
        }
    }
}

extension ActivityCategory {
    var symbol: String {
        switch self {
        case .sightseeing: return "building.columns"
        case .food: return "fork.knife"
        case .transport: return "tram"
        case .lodging: return "bed.double"
        case .activity: return "figure.hiking"
        case .shopping: return "bag"
        default: return "star"
        }
    }
}

extension TripStatus {
    var label: String {
        switch self {
        case .upcoming: return "Upcoming"
        case .ongoing: return "On the road"
        default: return "Completed"
        }
    }

    var color: Color {
        switch self {
        case .upcoming: return Brand.ocean
        case .ongoing: return Brand.sunset
        default: return .gray
        }
    }
}

extension ThemeMode {
    var colorScheme: ColorScheme? {
        switch self {
        case .light: return .light
        case .dark: return .dark
        default: return nil
        }
    }

    var label: String {
        switch self {
        case .light: return "Light"
        case .dark: return "Dark"
        default: return "System"
        }
    }
}
