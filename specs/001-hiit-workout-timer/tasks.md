---

description: "Task list for HIIT Workout Timer implementation"
---

# Tasks: HIIT Workout Timer

**Input**: Design documents from `/specs/001-hiit-workout-timer/`

**Prerequisites**: plan.md, spec.md, research.md, data-model.md, contracts/preset-storage.md, contracts/workout-timer-service.md, quickstart.md

**Tests**: Included. plan.md's Technical Context designates specific frameworks per layer (JUnit4 + kotlinx-coroutines-test + Turbine for domain/service unit tests, Robolectric for service/notification tests, Compose UI Test + Espresso for instrumented flows), and research.md explicitly calls out unit-testability of the phase-sequencer as the top correctness risk to cover.

**Organization**: Tasks are grouped by user story (US1/US2/US3 from spec.md) to enable independent implementation and testing of each.

## Format: `[ID] [P?] [Story] Description`

- **[P]**: Can run in parallel (different files, no dependencies)
- **[Story]**: Which user story this task belongs to (US1, US2, US3)
- File paths are relative to repository root, under the single Android module `app/` per plan.md's Project Structure

## Path Conventions

Single Android application module, per plan.md:
`app/src/main/java/com/hiittimer/app/{data,domain,service,audio,ui}/...`, `app/src/main/res/...`, `app/src/test/...` (unit + Robolectric), `app/src/androidTest/...` (instrumented)

---

## Phase 1: Setup (Shared Infrastructure)

**Purpose**: Project initialization and basic structure

- [X] T001 Create Android application project skeleton (Gradle Kotlin DSL, AGP 8.x, Kotlin 2.0/JVM 17, minSdk 26, targetSdk 35, applicationId `com.hiittimer.app`) at repository root, including `settings.gradle.kts`, root `build.gradle.kts`, `app/build.gradle.kts`, `app/src/main/AndroidManifest.xml`, and the package skeleton `app/src/main/java/com/hiittimer/app/` (empty `data/db/`, `data/prefs/`, `domain/model/`, `domain/timer/`, `service/`, `audio/`, `ui/configure/`, `ui/presets/`, `ui/session/`, `ui/nav/` directories per plan.md's Project Structure)
- [X] T002 Add core dependencies to `app/build.gradle.kts`: Jetpack Compose BOM + Material 3, AndroidX Lifecycle/ViewModel/Compose integration, Navigation Compose, Room (+ `kapt`/KSP compiler), DataStore Preferences, Kotlin Coroutines, plus test dependencies (JUnit4, `kotlinx-coroutines-test`, Turbine, Robolectric, Compose UI Test, Espresso)
- [X] T003 [P] Configure Kotlin linting/formatting (ktlint or equivalent Gradle plugin) and enable Compose compiler options in `app/build.gradle.kts`
- [X] T004 [P] Create base app theme and `MainActivity.kt` (single-activity Compose host with an empty `NavHost` placeholder) in `app/src/main/java/com/hiittimer/app/ui/nav/` and `app/src/main/java/com/hiittimer/app/MainActivity.kt`

**Checkpoint**: Project builds and installs an empty shell app.

---

## Phase 2: Foundational (Blocking Prerequisites)

**Purpose**: Domain model, phase-sequencing engine, and persistence layer that every user story depends on

**⚠️ CRITICAL**: No user story work can begin until this phase is complete

- [X] T005 [P] Define `WorkoutConfig` data class (`sets: Int`, `prepSeconds: Int`, `workSeconds: Int`, `restSeconds: Int`) with FR-014 validation function (`sets >= 1`, `workSeconds >= 1`, `prepSeconds >= 0`, `restSeconds >= 0`, returning which field is invalid) in `app/src/main/java/com/hiittimer/app/domain/model/WorkoutConfig.kt`
- [X] T006 [P] Define `WorkoutPhaseType` enum (`PREPARATION | WORK | REST`), `WorkoutPhase` data class (`type`, `durationSeconds`, `setNumber: Int?`, `isFinalWork: Boolean`), `SessionStatus` enum (`RUNNING | PAUSED | COMPLETE | IDLE`), and `SoundCue` enum (`COUNTDOWN | PREP_START | WORK_START | REST_START | WORKOUT_COMPLETE`) in `app/src/main/java/com/hiittimer/app/domain/model/WorkoutPhase.kt` and `SoundCue.kt`
- [X] T007 [US1] Implement `PhaseSequencer` in `app/src/main/java/com/hiittimer/app/domain/timer/PhaseSequencer.kt`: given a `WorkoutConfig`, produce the ordered `List<WorkoutPhase>` per data-model.md's sequencing rule (`[PREPARATION] + for s in 1..sets: [WORK(s)] + (if s < sets: [REST(s)])`), marking `isFinalWork = true` only on the last `WORK` phase
- [X] T008 [US1] Implement `WorkoutClock` in `app/src/main/java/com/hiittimer/app/domain/timer/WorkoutClock.kt`: `SystemClock.elapsedRealtime()`-anchored countdown per research.md §1 — computes phase end time once (`elapsedRealtime() + remainingMillis`), exposes remaining-time reads by delta against the anchor (no accumulation), and supports capturing/recomputing an anchor across pause/resume (data-model.md `WorkoutSession.remainingMillisAtPause`)
- [X] T009 [P] Create Room entities/DAO: `WorkoutPresetEntity` (`id` PK autogenerate, `name` with `UNIQUE` index, `sets`, `prepSeconds`, `workSeconds`, `restSeconds`, `createdAt`) and `PresetDao` (`observeAll(): Flow<List<WorkoutPresetEntity>>`, `insert` with `OnConflictStrategy.ABORT`, `update`, `delete`) per contracts/preset-storage.md, in `app/src/main/java/com/hiittimer/app/data/db/WorkoutPresetEntity.kt` and `PresetDao.kt`
- [X] T010 [P] Create `AppDatabase` (Room database class registering `WorkoutPresetEntity`/`PresetDao`) in `app/src/main/java/com/hiittimer/app/data/db/AppDatabase.kt`
- [X] T011 [P] Implement `LastUsedConfigStore` (DataStore Preferences-backed, `val config: Flow<WorkoutConfig?>`, `suspend fun save(config: WorkoutConfig)`) per contracts/preset-storage.md in `app/src/main/java/com/hiittimer/app/data/prefs/LastUsedConfigStore.kt`
- [X] T012 [P] Implement `PresetRepository` wrapping `PresetDao`, converting `SQLiteConstraintException` on insert/update into a typed `PresetSaveResult.NameConflict` (vs. `PresetSaveResult.Success`) per contracts/preset-storage.md, in `app/src/main/java/com/hiittimer/app/data/db/PresetRepository.kt`
- [X] T013 [P] [US1] Unit tests for `PhaseSequencer` in `app/src/test/java/com/hiittimer/app/domain/timer/PhaseSequencerTest.kt`: 5 sets/10s prep/30s work/15s rest → `PREP, WORK1, REST1, WORK2, REST2, WORK3, REST3, WORK4, REST4, WORK5` with only `WORK5.isFinalWork == true` (spec Acceptance Scenario 1); 1 set → `PREP, WORK1` with no `REST` phases (Scenario 2); `prepSeconds == 0` → `PREPARATION` phase present with `durationSeconds == 0` (Edge Cases)
- [X] T014 [P] [US1] Unit tests for `WorkoutClock` in `app/src/test/java/com/hiittimer/app/domain/timer/WorkoutClockTest.kt`: remaining time derives correctly from an `elapsedRealtime()` anchor under a fake/injectable clock source, pause captures remaining millis, resume recomputes a fresh anchor continuing from the paused value (not reset)
- [X] T015 [P] Unit tests for `WorkoutConfig` validation in `app/src/test/java/com/hiittimer/app/domain/model/WorkoutConfigTest.kt`: `sets = 0` and `workSeconds = 0` are rejected with the correct invalid-field indicated; `prepSeconds = 0` and `restSeconds = 0` are accepted (data-model.md validation rules)
- [X] T016 [P] Unit tests for `PresetRepository` name-uniqueness handling in `app/src/test/java/com/hiittimer/app/data/db/PresetRepositoryTest.kt` (Robolectric, in-memory Room database): saving a duplicate name yields `PresetSaveResult.NameConflict`; rename re-validates uniqueness excluding self

**Checkpoint**: Foundation ready — domain phase-sequencing/timing logic and persistence layer are implemented and unit-tested; user story implementation can now begin.

---

## Phase 3: User Story 1 - Configure and run a HIIT workout (Priority: P1) 🎯 MVP

**Goal**: A user can configure sets/prep/work/rest, start a workout, and the app runs the correct phase sequence (prep → alternating work/rest → ends after final work, no trailing rest) with automatic phase transitions and input validation blocking invalid starts.

**Independent Test**: Enter values for sets/prep/work/rest, start the workout, and confirm the app moves through the correct sequence of phases and stops after the final work interval (per quickstart.md §1).

### Tests for User Story 1

- [X] T017 [P] [US1] Robolectric test for `WorkoutTimerService` phase sequencing in `app/src/test/java/com/hiittimer/app/service/WorkoutTimerServiceSequencingTest.kt`: `ACTION_START` with 5 sets/10s/30s/15s config drives `sessionState` through the full expected phase/set sequence and reaches `COMPLETE` after the 5th work phase with no further phase (spec Acceptance Scenario 1); 1-set config reaches `COMPLETE` after prep + 1 work with no `REST` phase observed (Scenario 2); phase auto-advances at `remainingSeconds == 0` with no external input (Scenario 3)
- [X] T018 [P] [US1] Compose UI test for Configure screen validation in `app/src/androidTest/java/com/hiittimer/app/ui/configure/ConfigureScreenTest.kt`: entering 0 sets or 0s work time disables/blocks Start and surfaces which field is invalid (Scenario 4); valid input enables Start

### Implementation for User Story 1

- [X] T019 [US1] Implement `WorkoutTimerService` (foreground `Service`, type `mediaPlayback`) in `app/src/main/java/com/hiittimer/app/service/WorkoutTimerService.kt`: handles `ACTION_START` (validate config defensively per FR-014, build phase sequence via `PhaseSequencer`, start `WorkoutClock` at phase 0, `status = RUNNING`), `ACTION_STOP` (discard session, stop foreground); exposes `WorkoutSessionState` (`status`, `currentPhaseType`, `currentSetNumber`, `totalSets`, `remainingSeconds`) via `StateFlow` per contracts/workout-timer-service.md; a coroutine ticks (e.g. every 200ms) against the `WorkoutClock` anchor to detect phase-boundary crossings and advance `currentPhaseIndex`, transitioning to `COMPLETE` after the final `WORK` phase with no further phase entered
- [X] T020 [US1] Implement local `Binder` in `WorkoutTimerService.kt` exposing `WorkoutTimerServiceApi` (`sessionState: StateFlow<WorkoutSessionState>` plus start/pause/resume/stop methods) for same-process bound-client access per contracts/workout-timer-service.md
- [X] T021 [US1] Register `WorkoutTimerService` in `app/src/main/AndroidManifest.xml` with `foregroundServiceType="mediaPlayback"` and the `FOREGROUND_SERVICE`/`FOREGROUND_SERVICE_MEDIA_PLAYBACK` permissions
- [X] T022 [US1] Implement Configure screen `ConfigureViewModel` in `app/src/main/java/com/hiittimer/app/ui/configure/ConfigureViewModel.kt`: holds form state for sets/prep/work/rest, runs `WorkoutConfig` validation live, loads `LastUsedConfigStore.config` on init to pre-populate fields (FR-015), exposes `startEnabled` + first-invalid-field message
- [X] T023 [US1] Implement Configure screen composable in `app/src/main/java/com/hiittimer/app/ui/configure/ConfigureScreen.kt`: numeric inputs for sets/prep/work/rest, inline validation error display (FR-014), Start button that persists config via `LastUsedConfigStore.save()` and starts `WorkoutTimerService` (binds + sends `ACTION_START`)
- [X] T024 [US1] Implement Running Session `SessionViewModel` in `app/src/main/java/com/hiittimer/app/ui/session/SessionViewModel.kt`: binds to `WorkoutTimerService`, forwards `sessionState` as Compose UI state, navigates back to Configure on `COMPLETE`
- [X] T025 [US1] Implement Running Session screen composable in `app/src/main/java/com/hiittimer/app/ui/session/SessionScreen.kt`: displays current phase, remaining time in current phase, and current set number relative to total sets, updating at least once per second while running (FR-009)
- [X] T026 [US1] Wire Navigation Compose graph in `app/src/main/java/com/hiittimer/app/ui/nav/NavGraph.kt` connecting Configure → Session screens, replacing the placeholder `NavHost` from T004

**Checkpoint**: User Story 1 is fully functional and independently testable — configure, start, run through correct phase sequence, auto-advance, and validation-blocked invalid starts all work.

---

## Phase 4: User Story 2 - Follow the workout using audio cues alone (Priority: P2)

**Goal**: Countdown cues play before every phase transition, followed by a phase-specific start sound, audible even with the screen off or app backgrounded, via the persistent notification keeping the foreground service alive.

**Independent Test**: Run a workout and confirm a countdown sound plays before every phase transition, immediately followed by a phase-specific start sound, audible without looking at the screen (per quickstart.md §2).

### Tests for User Story 2

- [X] T027 [P] [US2] Robolectric test for cue-firing contract in `app/src/test/java/com/hiittimer/app/service/WorkoutTimerServiceCuesTest.kt`: `COUNTDOWN` fires once a fixed number of seconds before every phase boundary; exactly one of `PREP_START`/`WORK_START`/`REST_START` fires on crossing into the matching phase; a phase shorter than the countdown length caps the countdown to that phase's start with no overlap into the previous phase (Edge Cases); pausing mid-countdown suspends cue scheduling and resuming re-schedules from preserved remaining time (contracts/workout-timer-service.md)
- [X] T028 [P] [US2] Robolectric test for persistent notification in `app/src/test/java/com/hiittimer/app/service/WorkoutTimerNotificationTest.kt`: notification is shown for the full `RUNNING`/`PAUSED` duration, displays current phase type + remaining seconds updated ≥ once/sec, and is removed on `COMPLETE`/`STOP` (FR-013)

### Implementation for User Story 2

- [X] T029 [P] [US2] Add fixed built-in cue sound assets (countdown beep, prep-start, work-start, rest-start, workout-complete — 5 short audio files) to `app/src/main/res/raw/`
- [X] T030 [US2] Implement `SoundCuePlayer` in `app/src/main/java/com/hiittimer/app/audio/SoundCuePlayer.kt`: `SoundPool` wrapper preloading the 5 `res/raw` assets at construction, exposing a `play(cue: SoundCue)` method for fast back-to-back playback per research.md §3
- [X] T031 [US2] Extend `WorkoutTimerService` (in `app/src/main/java/com/hiittimer/app/service/WorkoutTimerService.kt`) to own a `SoundCuePlayer` instance and fire `COUNTDOWN`/`PREP_START`/`WORK_START`/`REST_START` cues per the cue-firing contract in contracts/workout-timer-service.md, driven by the same tick loop that detects phase-boundary crossings from T019 (depends on T019, T030)
- [X] T032 [US2] Implement persistent notification builder/updater in `app/src/main/java/com/hiittimer/app/service/WorkoutTimerService.kt` (or a dedicated `WorkoutNotificationBuilder.kt` in the same package): creates a notification channel (minSdk 26 requirement per plan.md), builds an ongoing/non-dismissable notification showing current phase + remaining seconds, updated at the `sessionState` cadence, shown for `RUNNING`/`PAUSED` and removed on `COMPLETE`/`STOP` (depends on T019)
- [X] T033 [US2] Add notification action buttons (pause/resume/stop) wired to `ACTION_PAUSE`/`ACTION_RESUME`/`ACTION_STOP` `Intent`s so they work with no UI bound, per contracts/workout-timer-service.md

**Checkpoint**: User Stories 1 AND 2 both work independently — audio cues and background/screen-off reliability are in place on top of correct phase sequencing.

---

## Phase 5: User Story 3 - Recognize workout completion (Priority: P3)

**Goal**: The final work interval's end plays a distinct "workout complete" sound instead of the normal transition cue.

**Independent Test**: Run a full workout to completion and confirm the sound played at the end of the last work interval differs from the sound played at the end of any other work interval (per quickstart.md §3).

### Tests for User Story 3

- [X] T034 [P] [US3] Robolectric test for workout-complete cue in `app/src/test/java/com/hiittimer/app/service/WorkoutTimerServiceCompletionTest.kt`: a non-final `WORK` phase ending fires the normal rest-transition cue (`REST_START`, preceded by `COUNTDOWN`) (Scenario 1); the final `WORK` phase ending fires `WORKOUT_COMPLETE` instead of any transition cue, `status` becomes `COMPLETE`, and no further phase is entered (Scenario 2)

### Implementation for User Story 3

- [X] T035 [US3] Extend `WorkoutTimerService`'s phase-boundary handling (in `app/src/main/java/com/hiittimer/app/service/WorkoutTimerService.kt`) to check `WorkoutPhase.isFinalWork` when the current phase ends: if true, fire `SoundCue.WORKOUT_COMPLETE` in place of the normal transition cue, set `status = COMPLETE`, and stop the service instead of advancing `currentPhaseIndex` (depends on T019, T031)

**Checkpoint**: All three user stories are independently functional — this is the full core-workout feature set (P1+P2+P3).

---

## Phase 6: Pause/Resume/Stop & Preset Management (FR-011, FR-012, FR-016)

**Purpose**: Round out the remaining functional requirements not covered by US1–US3's acceptance scenarios but required by spec.md (pause/resume/stop controls, and named-preset CRUD) — these are cross-cutting on top of the P1–P3 core and validated by quickstart.md §4–5.

- [X] T036 [P] Unit/Robolectric tests for pause/resume/stop in `app/src/test/java/com/hiittimer/app/service/WorkoutTimerServicePauseResumeTest.kt`: `ACTION_PAUSE` freezes remaining time and stops cue firing while `PAUSED`; `ACTION_RESUME` continues from the exact preserved remaining time (not reset); `ACTION_STOP` discards the session and stops the foreground service
- [X] T037 Implement `ACTION_PAUSE`/`ACTION_RESUME` handling in `WorkoutTimerService.kt` per contracts/workout-timer-service.md: `ACTION_PAUSE` captures remaining time via `WorkoutClock`, sets `status = PAUSED`, updates notification, suspends the tick loop's cue scheduling; `ACTION_RESUME` recomputes a fresh anchor and resumes (depends on T019, T008)
- [X] T038 Add pause/resume/stop controls to the Running Session screen (`app/src/main/java/com/hiittimer/app/ui/session/SessionScreen.kt`) calling the corresponding `SessionViewModel` methods, which forward to the bound `WorkoutTimerServiceApi` (FR-011, FR-012)
- [X] T039 [P] Compose UI test for pause/resume/stop controls in `app/src/androidTest/java/com/hiittimer/app/ui/session/SessionScreenTest.kt`: pause freezes the displayed remaining time, resume continues it, stop navigates back to Configure
- [X] T040 [P] Unit tests for preset CRUD name-conflict UX in `app/src/test/java/com/hiittimer/app/ui/presets/PresetsViewModelTest.kt`: saving a duplicate preset name surfaces a "name already in use" error and does not create a second entry; rename re-validates uniqueness excluding the preset being renamed
- [X] T041 Implement `PresetsViewModel` in `app/src/main/java/com/hiittimer/app/ui/presets/PresetsViewModel.kt`: observes `PresetRepository`'s preset list, exposes create/rename/delete actions surfacing `PresetSaveResult.NameConflict` as a user-facing error (FR-016)
- [X] T042 Implement Presets screen/dialog composable in `app/src/main/java/com/hiittimer/app/ui/presets/PresetsScreen.kt`: lists all saved presets (no fixed count limit), supports create-from-current-config, rename, delete, and selecting a preset to load its values into the Configure screen
- [X] T043 [P] Compose UI test for preset CRUD in `app/src/androidTest/java/com/hiittimer/app/ui/presets/PresetsScreenTest.kt`: create, rename, delete a preset and confirm the list updates; attempt a duplicate-name save and confirm the conflict message appears (quickstart.md §5)
- [X] T044 Wire Presets screen into the Navigation Compose graph (`app/src/main/java/com/hiittimer/app/ui/nav/NavGraph.kt`) from the Configure screen, and wire "load preset" to populate `ConfigureViewModel`'s form state

**Checkpoint**: All functional requirements (FR-001–FR-017) are implemented and covered by tests.

---

## Phase 7: Polish & Cross-Cutting Concerns

**Purpose**: Final validation and hardening across all stories

- [X] T045 [P] Instrumented test for backgrounded/screen-off cue timing in `app/src/androidTest/java/com/hiittimer/app/service/WorkoutTimerBackgroundTest.kt`: with the app backgrounded, phase transitions and cues occur within 1 second of scheduled time (SC-005), validated against `SystemClock.elapsedRealtime()` deltas rather than wall-clock sleeps
- [X] T046 [P] Verify audio-focus handling in `SoundCuePlayer`/`WorkoutTimerService` so cues still attempt to play once audio focus is available again after an interruption (e.g. phone call), per spec.md Edge Cases
- [X] T047 Run through quickstart.md manual validation scenarios §1–§6 end-to-end on a physical device or emulator (screen-off and backgrounded cases require a real/emulated device, not Robolectric) — automated instrumented coverage (all 7 androidTest cases, including the background-timing SC-005 check) verified passing on a physical Pixel 6 Pro; manual eyes-on walkthrough of quickstart.md §1–§6 (visual/audio confirmation) still recommended before shipping
- [X] T048 [P] Code cleanup pass: remove unused sample/template code, confirm package structure matches plan.md's Project Structure exactly

---

## Dependencies & Execution Order

### Phase Dependencies

- **Setup (Phase 1)**: No dependencies — start immediately
- **Foundational (Phase 2)**: Depends on Setup — BLOCKS all user stories (domain model, phase-sequencer, clock, and persistence layer are shared by every story)
- **User Story 1 (Phase 3)**: Depends on Foundational — no dependency on US2/US3
- **User Story 2 (Phase 4)**: Depends on Foundational; extends the `WorkoutTimerService` built in US1 (T019) with cues/notification — implement after US1 for a working service to extend, though the cue/notification logic itself is additive and does not change US1's phase-sequencing behavior
- **User Story 3 (Phase 5)**: Depends on Foundational; extends US1's phase-boundary handling (T019) and US2's cue firing (T031) — implement after US2
- **Pause/Resume/Presets (Phase 6)**: Depends on Foundational and US1's service (T019) — independent of US2/US3 internals, can be developed in parallel with them once T019 exists
- **Polish (Phase 7)**: Depends on all prior phases being complete

### User Story Dependencies

- **User Story 1 (P1)**: No dependencies on other stories — the standalone MVP
- **User Story 2 (P2)**: Builds on the `WorkoutTimerService` skeleton from US1 (same file, additive changes) but is conceptually independent and independently testable via its own Robolectric tests
- **User Story 3 (P3)**: Builds on US1's phase-boundary detection and US2's cue-firing mechanism (same file, additive changes) but is independently testable via its own Robolectric test

### Parallel Opportunities

- T003, T004 in Setup can run in parallel
- T005, T006, T009, T010, T011, T012 in Foundational can run in parallel (distinct files); T013–T016 (foundational tests) can run in parallel once their subjects (T007, T008, T005, T012 respectively) exist
- T017, T018 (US1 tests) can run in parallel with each other before/alongside US1 implementation
- T027, T028 (US2 tests) can run in parallel; T029 (audio assets) can run in parallel with T027/T028
- T036, T039, T040, T043 (Phase 6 tests) can run in parallel with each other
- T045, T046, T048 in Polish can run in parallel

---

## Parallel Example: Foundational Phase

```bash
Task: "Define WorkoutConfig data class with FR-014 validation in app/src/main/java/com/hiittimer/app/domain/model/WorkoutConfig.kt"
Task: "Define WorkoutPhaseType/WorkoutPhase/SessionStatus/SoundCue in app/src/main/java/com/hiittimer/app/domain/model/"
Task: "Create Room WorkoutPresetEntity + PresetDao in app/src/main/java/com/hiittimer/app/data/db/"
Task: "Implement LastUsedConfigStore (DataStore) in app/src/main/java/com/hiittimer/app/data/prefs/LastUsedConfigStore.kt"
```

## Parallel Example: User Story 1 Tests

```bash
Task: "Robolectric test for WorkoutTimerService phase sequencing in app/src/test/java/com/hiittimer/app/service/WorkoutTimerServiceSequencingTest.kt"
Task: "Compose UI test for Configure screen validation in app/src/androidTest/java/com/hiittimer/app/ui/configure/ConfigureScreenTest.kt"
```

---

## Implementation Strategy

### MVP First (User Story 1 Only)

1. Complete Phase 1: Setup
2. Complete Phase 2: Foundational (CRITICAL — blocks all stories)
3. Complete Phase 3: User Story 1
4. **STOP and VALIDATE**: Run quickstart.md §1 manually; confirm phase sequencing and validation-blocked starts
5. This is a demoable, silent (no audio cues yet) but structurally-complete timer

### Incremental Delivery

1. Setup + Foundational → foundation ready
2. Add User Story 1 → validate independently → MVP demo (visual-only timer)
3. Add User Story 2 → validate independently (quickstart.md §2) → demo with full audio-cue usability, the app's core differentiator
4. Add User Story 3 → validate independently (quickstart.md §3) → demo with completion cue
5. Add Phase 6 (pause/resume/stop + presets) → validate (quickstart.md §4–5) → feature-complete
6. Phase 7 polish → validate SC-005 background timing accuracy (quickstart.md §6) → ship-ready

---

## Notes

- [P] tasks = different files, no dependencies
- [Story] label maps task to specific user story for traceability; Setup/Foundational/Phase 6/Polish tasks carry no story label as they are cross-cutting
- US2 and US3 both extend the same `WorkoutTimerService.kt` file created in US1 (T019) — sequential within that file even though conceptually independent; their own test files are still separate and parallelizable against each other
- Verify Robolectric/unit tests fail before implementing the corresponding service logic (tests are listed before implementation tasks in each phase)
- Commit after each task or logical group
- Stop at any checkpoint to validate a story independently, per quickstart.md's per-story manual scenarios
