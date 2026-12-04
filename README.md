# TripMate

> Your journeys. Your memories. One place.

[![CI](https://github.com/manihq/TripMate/actions/workflows/ci.yml/badge.svg)](https://github.com/manihq/TripMate/actions/workflows/ci.yml)

TripMate is an offline-first travel planner for Android and iOS. Plan trips day by day, track a budget in any
currency, split costs with friends and discover destinations, all without a network connection.

It is a **pure Kotlin Multiplatform** project: one shared Kotlin core for business logic and data, and two
**fully native UIs**, Jetpack Compose on Android and SwiftUI on iOS. No UI code is shared and Compose
Multiplatform is not used.

## Screenshots

| | Android (Jetpack Compose) | iOS (SwiftUI) |
|---|---|---|
| Home | <img src="docs/screenshots/android/home.png" width="240"> | <img src="docs/screenshots/ios/home.png" width="240"> |
| Trip details | <img src="docs/screenshots/android/trip.png" width="240"> | <img src="docs/screenshots/ios/trip.png" width="240"> |
| Itinerary | <img src="docs/screenshots/android/itinerary.png" width="240"> | <img src="docs/screenshots/ios/itinerary.png" width="240"> |
| Expenses | <img src="docs/screenshots/android/expenses.png" width="240"> | <img src="docs/screenshots/ios/expenses.png" width="240"> |
| Explore | <img src="docs/screenshots/android/explore.png" width="240"> | <img src="docs/screenshots/ios/explore.png" width="240"> |
| Destination | <img src="docs/screenshots/android/destination.png" width="240"> | <img src="docs/screenshots/ios/destination.png" width="240"> |
| Dark theme | <img src="docs/screenshots/android/home-dark.png" width="240"> | <img src="docs/screenshots/ios/home-dark.png" width="240"> |

Screenshots are captured automatically on an Android emulator and an iOS simulator by the
[UI tests & screenshots](.github/workflows/screenshots.yml) workflow.

## Features

- **Trips:** create, edit and delete trips with dates, travelers, a budget in any of 12 currencies and a cover
  photo; upcoming, on-the-road and completed trips are grouped automatically.
- **Itinerary:** every day of the trip as a tab, a timeline of activities with times, locations and categories,
  reordering (drag in edit mode on iOS, move up/down buttons and TalkBack actions on Android) and moving
  activities between days.
- **Expenses:** log expenses in any currency (converted into the trip currency), a category breakdown chart,
  budget used / remaining, and a split view showing each traveler's balance and the minimal set of
  "who pays whom" transfers. Export to CSV.
- **Explore:** a curated catalogue of 18 destinations with search by name, country or vibe, "Near me" sorting
  by distance, maps and one-tap "Plan a trip here".
- **Saved places:** save and remove destinations; available offline.
- **Reminders:** an optional notification the morning before each trip starts.
- **Polish:** light and dark themes, loading / empty / error states, TalkBack and VoiceOver labels, responsive
  layouts (adaptive grids, tablets).

## Architecture

```mermaid
flowchart LR
    subgraph Android["androidApp · Kotlin"]
        A1["Jetpack Compose<br/>Material 3"] --> A2["AndroidX ViewModels<br/>StateFlow"]
    end
    subgraph iOS["iosApp · Swift"]
        I1["SwiftUI<br/>NavigationStack"] --> I2["@Observable models"]
        I2 --> I3["Swift adapters<br/>Flow → AsyncStream"]
    end
    subgraph Shared["shared · Kotlin Multiplatform"]
        S1["Use cases"] --> S2["Repository interfaces"]
        S3["Repositories"] -.-> S2
        S3 --> S4[("SQLDelight<br/>source of truth")]
        S3 --> S5["Ktor remote<br/>data source"]
        S6["iosMain facade<br/>+ FlowWrapper"] --> S1
    end
    A2 --> S1
    I3 --> S6
```

The local database is the single source of truth. Screens observe SQLDelight queries as `Flow`s and update
whenever data changes. Destinations can be refreshed from a remote data source and are stored locally.
Trips, itineraries and expenses are **not** synced to a server; the repository layer is designed so that
synchronisation can be added later. See [docs/ARCHITECTURE.md](docs/ARCHITECTURE.md) for the design decisions,
database schema and testing strategy.

### Shared vs native

| Shared Kotlin (`shared/`) | Android native (`androidApp/`) | iOS native (`iosApp/`) |
|---|---|---|
| Domain models, validation, money and split maths | Jetpack Compose UI, Material 3 theme | SwiftUI UI, native look and feel |
| Use cases and repository interfaces | AndroidX ViewModels (`UiState`/`UiEvent`/`UiEffect`) | `@Observable` models on the main actor |
| SQLDelight database, migrations, seed data | Navigation Compose (type-safe routes) | `NavigationStack` per tab, sheets |
| Ktor networking, DTOs, error mapping | Photo Picker, `LocationManager`, Google Maps | PhotosPicker, CoreLocation, MapKit |
| Reminder planning, CSV building, distances | AlarmManager reminders (androidMain), FileProvider sharing | UserNotifications reminders, share sheet |
| Koin graph, iOS facade and `Flow` wrapper | Koin Android + Compose | Swift integration layer (below) |

**Swift integration layer** (`iosApp/iosApp/Integration`):
`SharedModuleProvider` starts Koin once; `SharedRepositoryAdapter` turns Kotlin `suspend` functions into
`async` calls returning `Result<T, SharedError>`; `SharedStateAdapter` turns Kotlin flows into
`AsyncThrowingStream`s that cancel the Kotlin coroutine when the SwiftUI `.task` ends; `SharedErrorMapper`
maps the sealed Kotlin `AppError` to user-safe Swift errors.

## Tech stack

| Area | Libraries |
|---|---|
| Shared | Kotlin 2.1.21, Coroutines 1.10.2 (`StateFlow`/`SharedFlow`), kotlinx.serialization 1.8.1, Ktor 3.1.3, SQLDelight 2.0.2, Koin 4.0.2, kotlinx-datetime 0.6.2, Kermit 2.0.4 |
| Android | AGP 8.7.3, Jetpack Compose (BOM 2024.12.01), Material 3, Navigation Compose 2.8.5, Lifecycle 2.8.7, Coil 3, maps-compose |
| iOS | Swift 5, SwiftUI, Observation, Swift Charts, MapKit, CoreLocation, PhotosUI, UserNotifications (iOS 17+) |
| Testing | kotlin.test, kotlinx-coroutines-test, Turbine, Ktor MockEngine, JUnit, Compose UI test, XCTest |
| Tooling | Gradle 8.14 (Kotlin DSL, version catalog), GitHub Actions |

All versions live in [`gradle/libs.versions.toml`](gradle/libs.versions.toml).

## Project structure

```
TripMate/
├── androidApp/                     Native Android app (Kotlin, Jetpack Compose)
│   └── src/main/kotlin/com/manihq/tripmate/android/
│       ├── navigation/             Type-safe routes, NavHost, bottom bar
│       ├── screens/                15 screens
│       ├── components/             Cards, forms, state views, map
│       ├── viewmodel/              ViewModels (UiState / UiEvent / UiEffect)
│       ├── platform/               Photo picker, permissions + location, CSV sharing
│       ├── theme/                  Colours, typography, shapes
│       └── di/                     Koin ViewModel module
├── iosApp/                         Native iOS app (Swift, SwiftUI)
│   ├── iosApp/
│   │   ├── TripMateApp.swift
│   │   ├── Features/               Onboarding, Home, Trips, Itinerary, Destinations, Expenses, Saved, Profile
│   │   ├── Components/             Reusable SwiftUI views, MapKit map
│   │   ├── Navigation/             Routes, tab shell, sheets
│   │   ├── Integration/            Swift ↔ Kotlin adapters, platform services
│   │   └── Resources/              Theme, assets
│   ├── iosAppTests/                XCTest
│   └── Configuration/              Config.xcconfig, Info.plist
├── shared/                         Kotlin Multiplatform core
│   └── src/
│       ├── commonMain/kotlin/…/    core · domain (model, repository, usecase, validation, calculation,
│       │                           platform, export) · data (local, remote, datasource, mapper, repository) · di
│       ├── commonMain/sqldelight/  Schema (.sq) and migrations (.sqm)
│       ├── androidMain/            SQLite driver, OkHttp engine, AlarmManager reminders
│       ├── iosMain/                Native driver, Darwin engine, SharedFacade, FlowWrapper
│       ├── commonTest/             Shared tests (run on JVM and iOS simulator)
│       └── androidUnitTest/        JVM-only tests (file database, migrations)
├── docs/                           Architecture notes and screenshots
├── scripts/                        Screenshot capture scripts
└── gradle/libs.versions.toml       Version catalog
```

## Database

Five tables (`TripEntity`, `ItineraryEntity`, `ExpenseEntity`, `DestinationEntity`, `SavedPlaceEntity`) plus a
small `PreferenceEntity` key/value table for settings. Foreign keys cascade deletes from a trip to its
itinerary and expenses, every list query is indexed, multi-step writes are transactional, and schema
version 2 is reached through a tested migration. Dates are stored as epoch days and money as integer minor units.
The ER diagram is in [docs/ARCHITECTURE.md](docs/ARCHITECTURE.md#database).

## Building

**Requirements:** JDK 17, Android Studio (Ladybug or newer) with Android SDK 35, and for iOS a Mac with
Xcode 16+.

### Android

```bash
./gradlew :androidApp:installDebug          # build and install on a connected device/emulator
```

Or open the project in Android Studio and run the `androidApp` configuration.

### iOS

```bash
open iosApp/iosApp.xcodeproj
```

Select the `iosApp` scheme and a simulator, then Run. A build phase runs
`./gradlew :shared:embedAndSignAppleFrameworkForXcode`, so the Kotlin framework is compiled automatically.
To run on a device, choose your team under *Signing & Capabilities*.

### Configuration (optional)

The app runs fully offline with no configuration. Keys are never committed:

| Setting | Android: `local.properties` | iOS: `iosApp/Configuration/Secrets.xcconfig` |
|---|---|---|
| Destination API base URL | `TRIPMATE_API_BASE_URL=…` | `TRIPMATE_API_BASE_URL = https:/$()/…` |
| Destination API key | `TRIPMATE_API_KEY=…` | `TRIPMATE_API_KEY = …` |
| Google Maps key (Android only) | `MAPS_API_KEY=…` | — |

With a blank API URL the bundled fake data source is used. Without a Maps key, Android shows an
"Open in Maps" card instead of an embedded map. See `iosApp/Configuration/Secrets.xcconfig.example`.

## Testing

```bash
./gradlew :shared:testDebugUnitTest          # shared tests on the JVM (incl. file-database & migration tests)
./gradlew :shared:iosSimulatorArm64Test      # the same shared tests on the iOS simulator (macOS)
./gradlew :androidApp:testDebugUnitTest      # Android ViewModel tests
./gradlew :androidApp:connectedDebugAndroidTest   # Compose UI and end-to-end flows on a device/emulator
xcodebuild test -project iosApp/iosApp.xcodeproj -scheme iosApp \
  -destination 'platform=iOS Simulator,name=iPhone 16'           # XCTest
```

What's covered: expense totals with currency conversion, exact splits and settlements, budget maths, date and
amount validation, itinerary ordering and moves, trip create / update / delete with cascades, reactive flows,
networking errors and serialization with Ktor's `MockEngine`, offline start-up, data restored after a restart,
the v1 → v2 migration, reminder planning, CSV export, distance sorting, the Koin graph, ViewModels, and the
"add an expense" and "save a destination" flows end to end.

**CI** ([`ci.yml`](.github/workflows/ci.yml)) runs on every push: shared tests on the JVM and the iOS
simulator, Android unit tests, the Android debug APK and instrumented test APK, and the SwiftUI app with its
XCTest suite on a macOS runner.

## Future improvements

- Two-way sync with a backend (an outbox table and background worker behind the existing repositories) and
  accounts for shared trips.
- Live exchange rates with the fixed table as an offline fallback.
- A real destination discovery API (the Ktor service and DTOs are ready).
- Rescheduling reminders after a reboot on Android without waiting for the next app launch.
- Home-screen widgets and Live Activities for the current trip day.
- Snapshot tests for the Compose and SwiftUI screens.
