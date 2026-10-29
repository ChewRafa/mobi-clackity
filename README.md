# Clackity Dice — D&D Dice Roller

A lightweight Android dice roller app for D&D and other tabletop RPGs, built with Jetpack Compose and Material 3.

## Features

- **8 tabletop dice**: D2, D4, D6, D8, D10, D12, D20, and D100.
- **Per-die quantity selector**: increment and decrement controls for each die type, up to 20.
- **Roll modifier**: a +/- stepper added to the dice total and shown on the result.
- **Animated roll**: geometric die-face rendering with a brief animation window.
- **Roll sound effects**: single-die, multi-die, natural 20, and D20 natural 1 cues via SoundPool.
- **Result breakdown**: per-die values, modifier, and grand total.
- **Roll history**: chronological log of past rolls (newest first), including the roll formula.
- **Edge-to-edge**: immersive display with transparent system bars.

## Prerequisites

- [Android Studio](https://developer.android.com/studio) Hedgehog (2023.1.1) or later.
- JDK 17.
- Android device/emulator running **API 30+** (Android 11).

## Build & Run

```shell
# Build a debug APK
./gradlew assembleDebug

# Install on a connected device/emulator
./gradlew installDebug

# Build a release APK
./gradlew assembleRelease
```

The Gradle wrapper is committed — you don't need a pre-installed Gradle.

## Architecture

```
com.mobiclackity.diceroller
├── MainActivity.kt         Entry point, sets up Material 3 theme
├── DiceViewModel.kt        ViewModel: animation timing and roll sounds
├── DiceSession.kt          Selection, totals, and roll history
├── DiceRollerScreen.kt     Composable UI: selectors, roll button, results, history
└── DiceShapes.kt           Geometric die paths, colors, and pip decorations
```

- **State**: single `DiceUiState` data class exposed via `StateFlow` from `DiceViewModel`.
- **Animation**: Compose `Animatable` driven by the ViewModel's `isRolling` flag.
- **Sound**: audio playback managed via `SoundPool` in `DiceViewModel` using `AndroidViewModel` for application context.
- **Rendering**: custom `Canvas` composable drawing regular-polygon paths for each die face.

## Tech Stack

| Component              | Library                          |
|------------------------|----------------------------------|
| UI                     | Jetpack Compose + Material 3     |
| Architecture           | ViewModel + StateFlow            |
| Build                  | Gradle 8.5 + AGP 8.2.2           |
| Language               | Kotlin 1.9.22                    |
| Min SDK / Target       | 30 / 34                          |

## License

This project is licensed under the MIT License — see the [LICENSE](LICENSE) file for details.

## Contributing

Contributions are welcome! To get started:

1. **Fork** the repository.
2. **Create a feature branch** (`git checkout -b feat/my-feature`).
3. **Make your changes** following the existing code style and conventions.
4. **Run the linter** (`./gradlew lint`) and ensure no new warnings.
5. **Commit** with a descriptive message.
6. **Push** and open a **Pull Request** against the `main` branch.

Guidelines:

- Keep PRs focused on a single concern.
- Add or update documentation where relevant.
- Write clear commit messages in the imperative mood (e.g. "Add dark mode support").
- Be respectful and constructive in reviews.
