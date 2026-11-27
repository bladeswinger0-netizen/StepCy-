# AY+ StepCy 1.1.0

Native Android step tracker: Kotlin, Compose, Room, DataStore, hardware step counter.

## Status
- Counting, streak, insight and backup logic: 35 JVM unit tests pass.
- The whole app type-checks against hand-written stand-ins for the Android libraries.
- **It has not been built with the real Android SDK or run on a device.** The first real
  build can still fail on library signatures, Room processing, resources or Gradle setup.

## Build
**Android Studio:** open this folder, let it sync, press Run.

**GitHub Actions (no computer needed):** push this folder to a repository. The
"Build APK" workflow runs the tests and uploads `AYPlusStepCy-debug-apk`.
Put the contents of this folder (including `.github`) at the repository root.

**Command line (JDK 17 + Android SDK):** `./gradlew testDebugUnitTest assembleDebug`

Requires Android 8.0+ (minSdk 26), targets API 36.

## Included
Onboarding, today view, 7/30/90-day chart and month calendar, day detail, gap disclosure,
insights, streaks, milestones, daily goal, distance estimate, optional calorie estimate,
tracking notification with Pause, home screen widget, restart after reboot or update,
light/dark theme, CSV/JSON export, JSON restore, delete all.

## Not included
Health Connect, hourly timeline, reminders, adaptive goals, localisation (English only),
cloud sync, instrumented and Room migration tests.

## Choices that differ from the blueprint
- A small hand-written container instead of Hilt/Koin (fewer build moving parts).
- Tabs switch with Compose state; no navigation library.
- `BootCount` is used as boot identity, with elapsed time as the fallback.
- Library versions are a known, slightly older set, not the newest releases.

See `docs/` for the counting rules, data map, device test plan and release checklist.
