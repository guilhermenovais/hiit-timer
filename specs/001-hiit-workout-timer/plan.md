# Implementation Plan: HIIT Workout Timer

**Branch**: `001-hiit-workout-timer` | **Date**: 2026-09-01 | **Spec**: [spec.md](./spec.md)

**Input**: Feature specification from `/specs/001-hiit-workout-timer/spec.md`

## Summary

An Android app that lets a user configure a HIIT workout (sets, preparation, work, rest durations), run it through a phase sequence (prep → [work → rest] × (sets-1) → work), and follow it purely by audio cues (countdown + phase-specific start sound + a distinct completion sound), reliably even while backgrounded, with pause/resume, persisted last-used config, and named CRUD presets.

The core technical challenge is background timing accuracy (±1s, per FR-013/SC-005) while the screen is off or the app isn't foregrounded. This is solved with a **foreground service** owning a single source of truth for the countdown, anchored to `SystemClock.elapsedRealtime()` (immune to wall-clock changes) rather than accumulated tick counting, exposing state to the UI via `StateFlow`, and paired with a persistent notification (FR-013).

## Technical Context

**Language/Version**: Kotlin 2.0 (JVM target 17), Android Gradle Plugin 8.x

**Primary Dependencies**: Jetpack Compose (Material 3) for UI, AndroidX Lifecycle + ViewModel + `StateFlow`, Navigation Compose, Room (preset persistence), DataStore Preferences (last-used config), AndroidX `Service`/`NotificationCompat` (foreground service + persistent notification), `SoundPool` (low-latency short audio cues), Kotlin Coroutines

**Storage**: Room database (SQLite) for named presets; DataStore Preferences for the single most-recently-used configuration

**Testing**: JUnit4 + `kotlinx-coroutines-test` + Turbine for ViewModel/service timing logic (unit); Robolectric for service/notification behavior; Compose UI Test + Espresso for instrumented UI flows

**Target Platform**: Android, minSdk 26 (Oreo — required for notification channels used by the foreground service notification), targetSdk latest stable (35)

**Project Type**: Mobile app (single Android application module, no backend/API — fully offline per spec Assumptions)

**Performance Goals**: Phase transitions and audio cues fire within 1 second of schedule (SC-005) including when backgrounded; UI countdown updates at least once per second while foregrounded (FR-009)

**Constraints**: Fully offline (no network dependency); must survive screen-off/backgrounded state without being killed (persistent notification + foreground service of type `mediaPlayback` or `specialUse`, per FR-013); fixed built-in sound assets only, no user-supplied audio (FR-017)

**Scale/Scope**: Single-user, single-device, no accounts/sync; 3 primary screens (Configure/Presets, Running Session, Preset management dialog/screen) plus 1 foreground service

## Constitution Check

*GATE: Must pass before Phase 0 research. Re-check after Phase 1 design.*

`.specify/memory/constitution.md` is still the unfilled template (no principles have been ratified for this project). There are no project-specific gates to evaluate against. This plan instead follows general Android platform best practice (foreground service for reliable background execution, offline-first local persistence, standard MVVM separation) as the default bar. No violations to track.

**Post-Phase 1 re-check**: Design artifacts (data-model.md, contracts/) introduce no new dependencies or complexity beyond what's listed in Technical Context above. Still no gates to fail.

## Project Structure

### Documentation (this feature)

```text
specs/001-hiit-workout-timer/
├── plan.md              # This file (/speckit-plan command output)
├── research.md          # Phase 0 output (/speckit-plan command)
├── data-model.md         # Phase 1 output (/speckit-plan command)
├── quickstart.md         # Phase 1 output (/speckit-plan command)
├── contracts/             # Phase 1 output (/speckit-plan command)
└── tasks.md              # Phase 2 output (/speckit-tasks command - NOT created by /speckit-plan)
```

### Source Code (repository root)

```text
app/
├── src/
│   ├── main/
│   │   ├── java/com/hiittimer/app/
│   │   │   ├── data/
│   │   │   │   ├── db/                # Room: WorkoutPresetEntity, PresetDao, AppDatabase
│   │   │   │   └── prefs/             # DataStore: LastUsedConfigStore
│   │   │   ├── domain/
│   │   │   │   ├── model/             # WorkoutConfig, WorkoutPhase, WorkoutSession, SoundCue
│   │   │   │   └── timer/             # PhaseSequencer, WorkoutClock (elapsedRealtime-anchored)
│   │   │   ├── service/
│   │   │   │   └── WorkoutTimerService.kt   # Foreground service, owns WorkoutClock + notification
│   │   │   ├── audio/
│   │   │   │   └── SoundCuePlayer.kt  # SoundPool wrapper, loads fixed built-in cue set
│   │   │   └── ui/
│   │   │       ├── configure/         # Configure screen + ViewModel
│   │   │       ├── presets/           # Preset list/CRUD screen + ViewModel
│   │   │       ├── session/           # Running-session screen + ViewModel (binds to service)
│   │   │       └── nav/               # Navigation Compose graph
│   │   ├── res/
│   │   │   ├── raw/                   # Built-in cue sound files (countdown, phase-start x3, complete)
│   │   │   └── values/
│   │   └── AndroidManifest.xml
│   ├── test/                          # Unit tests (JUnit4, coroutines-test, Robolectric)
│   └── androidTest/                   # Instrumented tests (Compose UI Test, Espresso)
└── build.gradle.kts
```

**Structure Decision**: Single Android application module (`app/`). No separate backend/API — everything runs on-device offline. Within the module, code is layered `data` (persistence) / `domain` (pure timing + model logic, unit-testable without Android framework where possible) / `service` (foreground service orchestrating domain timer + notification + audio) / `audio` / `ui` (Compose screens + ViewModels), which is the standard Android MVVM-with-foreground-service layout and keeps the phase-sequencing logic (the highest-risk correctness area per User Story 1) testable in plain JUnit outside of instrumentation.

## Complexity Tracking

*No constitution violations to justify — section intentionally left empty.*
