# Changelog

All notable changes to this project will be documented in this file.

The format is based on [Keep a Changelog](https://keepachangelog.com/en/1.1.0/),
and this project adheres to [Semantic Versioning](https://semver.org/spec/v2.0.0.html).

## [1.1.0] — 2026-07-02

### Added

- Roll sound effects via SoundPool: single die plays `die_roll.mp3`, multiple dice play `dice_roll.mp3`.

## [1.0.0] — 2024-01-xx

### Added

- D&D-style dice roller supporting D4, D6, D8, D10, D12, D20, and D100.
- Per-die quantity selectors with increment/decrement controls.
- Animated roll with geometric die face rendering.
- Running total and individual die result breakdowns.
- Roll history log (newest first).
- Edge-to-edge display with Material 3 theming.

### Changed

- Rename app to "Clackity Dice" with adaptive icon (d20 hexagon with dark slate background)
- Restyle history items: per-die rows with gray tones matching results banner
- Add system dark mode support to theme
- Add dice roll modifier with +/- stepper and enhanced history display
