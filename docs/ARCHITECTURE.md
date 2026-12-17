# TripMate architecture

This document explains how TripMate is put together and why. The [README](../README.md) has the overview
and build steps.

## Layers

```mermaid
flowchart TB
    subgraph Android["androidApp (Kotlin)"]
        AUI["Jetpack Compose screens"] --> AVM["AndroidX ViewModels<br/>UiState · UiEvent · UiEffect"]
    end
    subgraph iOS["iosApp (Swift)"]
        IUI["SwiftUI views"] --> IVM["@Observable models"]
        IVM --> IAD["SharedRepositoryAdapter<br/>SharedStateAdapter<br/>SharedErrorMapper"]
    end
    subgraph Shared["shared (Kotlin Multiplatform)"]
        UC["Use cases"] --> REPO["Repository interfaces"]
        UC --> CALC["Validation · ExpenseCalculator<br/>TripReminderPlanner · GeoMath · CSV"]
        REPOIMPL["Repository implementations"] -.implements.-> REPO
        REPOIMPL --> DB["SQLDelight (source of truth)"]
        REPOIMPL --> NET["Ktor RemoteDataSource<br/>(fake until an API exists)"]
        FACADE["iosMain: SharedFacade + FlowWrapper"] --> UC
    end
    AVM --> UC
    IAD --> FACADE
```

Dependencies point inwards: UI → presentation → use cases → repository interfaces. Repository
implementations, SQLDelight and Ktor sit behind those interfaces and are wired by Koin.

## Decisions

### 1. One shared Gradle module with package boundaries
`shared` contains `core`, `domain` (models, repositories, use cases, validation, calculation), `data` (local,
remote, datasource, mapper, repository) and `di` packages instead of several Gradle modules.

*Why:* iOS consumes Kotlin through one framework. Several KMP modules would need an umbrella module that
re-exports them, or each would ship its own copy of the Kotlin runtime. One module keeps the build simple and
the framework small, and the package layout still enforces layering in code review. It is straightforward to
split later (e.g. `:shared:domain`, `:shared:data`) behind an umbrella module if the team grows.

### 2. The local database is the source of truth
Screens observe SQLDelight queries as `Flow`s. Writes go to SQLite; observers re-emit automatically. The
destination catalogue is refreshed from a `DestinationRemoteDataSource` and upserted into SQLite.

There is **no remote synchronisation** of trips, itineraries or expenses. The repository interfaces don't
expose storage details, so a sync engine (outbox table + background worker) can be added behind them later.

### 3. A fake remote data source instead of an unavailable API
`FakeDestinationRemoteDataSource` returns the bundled catalogue after a short delay. It never touches the
network and is only used when `ApiConfig.baseUrl` is blank. `KtorDestinationRemoteDataSource` + `KtorApiService`
are real and tested against Ktor's `MockEngine`, so plugging in an API is configuration, not code.

### 4. Money as integer minor units
`Money(minor: Long, currency)` keeps totals and splits exact. `ExpenseCalculator.shares` splits an amount into
parts that differ by at most one minor unit and always add up to the total. Converting between currencies uses
a fixed reference-rate table (`FixedRateCurrencyConverter`) because the app works offline; rates are
approximate and documented as such.

### 5. Errors are values
Use cases return `AppResult<T>` (`Success` / `Failure(AppError)`). `AppError` is a sealed hierarchy (database,
network, serialization, validation with per-field messages, not found, unknown) with a `userMessage` that is safe
to show. Flows signal failure with `AppException(AppError)`. Exceptions are never swallowed: they are logged with
Kermit and converted to a typed error. Cancellation is always rethrown.

### 6. Kotlin Flow → Swift
Kotlin/Native exports `Flow` as an opaque protocol that Swift can't iterate. Instead of adding a plugin,
`iosMain` exposes `FlowWrapper<T>.subscribe(onEach:onError:) -> Cancellable`, which collects on
`Dispatchers.Main` in its own `MainScope`. `SharedStateAdapter.swift` turns that into an `AsyncThrowingStream`
whose `onTermination` cancels the Kotlin coroutine. SwiftUI views consume streams in `.task {}`, so leaving a
screen cancels the task, which cancels the Kotlin collection: no leaked subscriptions.

Suspend functions are exported by Kotlin/Native as Swift `async throws` functions; `SharedRepositoryAdapter`
wraps them into `Result<T, SharedError>`.

### 7. Platform features through interfaces, not expect/actual
Shared business logic decides *what* should happen; the platform decides *how*:

| Capability | Shared | Android | iOS |
|---|---|---|---|
| Trip reminders | `TripReminderPlanner`, `TripReminderSync`, `TripReminderScheduler` interface | `AndroidTripReminderScheduler` (androidMain, AlarmManager) | `IOSTripReminderScheduler` (Swift, UserNotifications), injected into Koin at start-up |
| CSV export | `ExpenseCsvBuilder`, `ExportExpensesCsvUseCase` | cache file + `FileProvider` + share intent | temp file + `UIActivityViewController` |
| Nearby destinations | `GeoMath`, `GetNearbyDestinationsUseCase` | `LocationManager` (approximate) | CoreLocation |
| Maps | — | maps-compose (with key) / Open in Maps | MapKit |
| Cover photo | stored as a URI string on `Trip` | Photo Picker + persistable URI | PhotosPicker + file in Application Support |

The only `expect/actual` declarations are `platformModule` (SQLite driver + Ktor engine) and the test driver
factory, where the platform genuinely differs.

Permissions are requested only when the feature is used: notifications when reminders are switched on,
approximate location when "Near me" is tapped. Android uses inexact alarms (no exact-alarm permission). Alarms
don't survive a reboot, so `RescheduleRemindersReceiver` (with `RECEIVE_BOOT_COMPLETED`, an install-time
permission) calls `TripReminderSync.syncNow()` after a reboot, an app update, or a time-zone or clock change.

### 8. Presentation state
Android: `BaseViewModel<S : UiState, E : UiEvent, F : UiEffect>` exposes `StateFlow<S>`; one-off effects go
through a `Channel` so each is delivered exactly once, and screens collect with `collectAsStateWithLifecycle` /
`repeatOnLifecycle(STARTED)`. iOS: `@MainActor @Observable` models with the same loading / empty / error /
content states.

## Database

```mermaid
erDiagram
    TripEntity ||--o{ ItineraryEntity : "has (cascade)"
    TripEntity ||--o{ ExpenseEntity : "has (cascade)"
    DestinationEntity ||--o| SavedPlaceEntity : "saved as (cascade)"
    DestinationEntity |o--o{ TripEntity : "optional link (set null)"
    TripEntity {
        TEXT id PK
        TEXT title
        TEXT destination
        TEXT destination_id FK
        INTEGER start_date "epoch day"
        INTEGER end_date "epoch day"
        INTEGER total_budget_minor
        TEXT currency
        TEXT travelers "JSON array"
    }
    ItineraryEntity {
        TEXT id PK
        TEXT trip_id FK
        INTEGER date "epoch day"
        INTEGER start_minute
        INTEGER end_minute
        TEXT category
        INTEGER order_index
    }
    ExpenseEntity {
        TEXT id PK
        TEXT trip_id FK
        INTEGER amount_minor
        TEXT currency
        TEXT paid_by
        TEXT split_between "JSON array, v2"
    }
    DestinationEntity {
        TEXT id PK
        TEXT name
        TEXT country
        REAL latitude
        REAL longitude
        REAL rating
    }
    SavedPlaceEntity {
        TEXT id PK
        TEXT destination_id FK "UNIQUE"
        INTEGER saved_at
    }
```

- Foreign keys are enabled on every connection (Android driver callback, native driver configuration, JDBC
  property in tests).
- Indexes: `trip_start_date_idx`, `itinerary_trip_day_order_idx`, `expense_trip_date_idx`,
  `destination_name_idx`, `saved_place_saved_at_idx`.
- Multi-step writes (reordering a day, moving an activity between days, upserting the catalogue, seeding) run
  in transactions.
- Destinations are upserted with `INSERT OR IGNORE` + `UPDATE`, never `INSERT OR REPLACE`, which would delete the
  row and cascade to saved places. `ON CONFLICT DO UPDATE` is avoided because it needs SQLite 3.24 (Android 11+).
- Migration `1.sqm` (v1 → v2) adds `ExpenseEntity.split_between`; `PersistenceTest` migrates a real v1 file.

## Testing strategy

- **Shared (JVM and iOS simulator):** calculations, validation, money formatting, repositories over a real
  in-memory SQLite database, use cases, flows (Turbine), networking with `MockEngine`, serialization,
  reminder planning and sync, CSV, distances, offline start-up and the Koin graph.
- **Shared (JVM only):** restart persistence on a file database and the v1 → v2 migration.
- **Android:** ViewModel tests against real shared use cases with in-memory repository fakes; Compose component
  tests and end-to-end flows (`AppFlowsTest`) on an emulator.
- **iOS:** XCTest for error mapping, date bridging, formatting and form/presentation logic with a fake repository.
