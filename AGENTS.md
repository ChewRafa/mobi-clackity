# AGENTS.md — mobiClackity

Android application targeting API level 30+.

## Commands

- Build debug:    ./gradlew assembleDebug
- Build release:  ./gradlew assembleRelease
- Run on device:  ./gradlew installDebug
- Run tests:      ./gradlew test
- Run lint:       ./gradlew lint

## Architecture

- Entry points: `MainActivity.kt`
- Key modules: `DiceViewModel.kt` (StateFlow, ViewModel), `DiceRollerScreen.kt` (UI), `DiceShapes.kt` (diagonistics)
- `minSdk = 30` — use API 30 APIs freely; do not use APIs newer than the project's `compileSdk` without version checks.

## Quirks & Conventions

- API level 30 (Android 11) minimum — scoped storage, foreground service types, and package visibility rules apply.
- Use `AndroidX` dependencies (not the old support library).
