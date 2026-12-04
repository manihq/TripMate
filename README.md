# TripMate

> Your journeys. Your memories. One place.

TripMate is an offline-first travel planner built with a **pure Kotlin Multiplatform** core and two fully
native UIs: **Jetpack Compose** on Android and **SwiftUI** on iOS. No UI code is shared.

The full documentation (architecture, module structure, build and test instructions) is written in the
final phase of the project. Until then, the short version:

```bash
./gradlew :androidApp:assembleDebug        # Android app
./gradlew :shared:testDebugUnitTest        # Shared tests on the JVM
open iosApp/iosApp.xcodeproj               # iOS app (Xcode 16+, builds the Kotlin framework automatically)
```
