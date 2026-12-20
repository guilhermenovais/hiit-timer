---

description: "Task list for 002-fix-media-ducking"
---

# Tasks: Stop Lowering Other Apps' Audio for the Whole Workout

**Input**: Design documents from `/specs/002-fix-media-ducking/`

**Prerequisites**: plan.md, spec.md, research.md, data-model.md, contracts/cue-audio-focus.md, quickstart.md

**Tests**: Included — plan.md and quickstart.md require a new `CueAudioFocusControllerTest` (contract C1–C7 + "every `SoundCue` has a duration") and require the existing Robolectric service tests to keep passing.

**Organization**: Tasks are grouped by user story. All three stories are served by the same two files (`CueAudioFocusController.kt`, `SoundCuePlayer.kt`), so the shared controller is built in the Foundational phase and each story phase adds the wiring, tests and on-device checks that make that story verifiable.

## Format: `[ID] [P?] [Story] Description`

- **[P]**: Can run in parallel (different files, no dependencies on incomplete tasks)
- **[Story]**: US1, US2, US3 (from spec.md)

## Path Conventions

Single Android module. Production code: `app/src/main/java/com/hiittimer/app/`. Unit tests: `app/src/test/java/com/hiittimer/app/`. Package for all new code: `com.hiittimer.app.audio`.

---

## Phase 1: Setup (Baseline)

**Purpose**: Confirm a green baseline and capture the bug on the device before changing code. No new dependencies are needed (`kotlinx-coroutines-test` and JUnit4 are already in `app/build.gradle.kts`).

- [X] T001 Run `./gradlew :app:testDebugUnitTest` from the repo root and confirm all existing tests pass (especially `app/src/test/java/com/hiittimer/app/service/WorkoutTimerService*Test.kt`); record any pre-existing failures in `specs/002-fix-media-ducking/quickstart.md` under a new "Baseline notes" heading so they are not attributed to this fix
- [X] T002 Reproduce the bug on the USB phone per `specs/002-fix-media-ducking/quickstart.md` §2 using the current build (`./gradlew :app:installDebug`, Echo Music playing, workout running mid-phase): run `adb shell dumpsys audio | sed -n '/Audio Focus stack entries/,/^$/p'` and confirm `com.hiittimer.app` sits on top with `GAIN_TRANSIENT_MAY_DUCK` and Echo Music shows `LOSS_TRANSIENT_CAN_DUCK`; append the observed output to the "Device check" paragraph in `specs/002-fix-media-ducking/research.md` §1

---

## Phase 2: Foundational (Blocking Prerequisites)

**Purpose**: The framework-free focus-hold state machine used by every story (data-model.md "FocusHold", contract `contracts/cue-audio-focus.md`).

**⚠️ CRITICAL**: US1–US3 wiring in `SoundCuePlayer` depends on this phase.

### Tests (write first, they must fail before T005)

- [X] T003 Create `app/src/test/java/com/hiittimer/app/audio/CueAudioFocusControllerTest.kt` with a `FakeAudioFocusGate` (implements `AudioFocusGate`; records each `request()`/`abandon()` call with `testScheduler.currentTime`; `request()` returns a configurable `granted: Boolean`, default `true`) and tests using `runTest` + `backgroundScope` as the controller scope and `{ testScheduler.currentTime }` as its clock:
  - C1: IDLE, `onCueStart(390)` at t=0 → exactly one `request()` recorded synchronously (before `advanceTimeBy`), one `abandon()` at t=390, none before
  - C2: `onCueStart(390)` at t=0, then `onCueStart(390)` at t=200 → still one `request()`; single `abandon()` at t=590. Also: `onCueStart(980)` at t=0 then `onCueStart(390)` at t=100 → abandon at t=980 (deadline never shortened)
  - C3: after the deadline, exactly one `abandon()`; a subsequent `onCueStart` issues a new `request()` (state back to IDLE)
  - C4: `onCueStart(980)` at t=0, `release()` at t=100 → `abandon()` at t=100, and no further `abandon()` after `advanceUntilIdle()`
  - C5: `release()` on a fresh controller → zero gate calls
  - C6: after `release()`, `onCueStart(390)` and a second `release()` → zero additional gate calls
  - C7: `granted = false` → `onCueStart(390)` still schedules `abandon()` at t=390
- [X] T004 [P] Add `AudioFocusGate` interface (`fun request(): Boolean`, `fun abandon()`, KDoc per `contracts/cue-audio-focus.md`) at the top of new file `app/src/main/java/com/hiittimer/app/audio/CueAudioFocusController.kt`

### Implementation

- [X] T005 Implement `class CueAudioFocusController(private val gate: AudioFocusGate, private val scope: CoroutineScope, private val nowMs: () -> Long = { android.os.SystemClock.elapsedRealtime() })` in `app/src/main/java/com/hiittimer/app/audio/CueAudioFocusController.kt` following data-model.md: private `enum State { IDLE, HOLDING, RELEASED }`, `releaseAtMs: Long`, `pendingRelease: Job?`; `onCueStart(holdMs)` — RELEASED → return; IDLE → `gate.request()` (ignore result), `releaseAtMs = now + holdMs`, state HOLDING; HOLDING → `releaseAtMs = max(releaseAtMs, now + holdMs)`; in both non-RELEASED cases cancel `pendingRelease` and launch a new job in `scope` that `delay(releaseAtMs - nowMs())` then (under the lock, only if still HOLDING) calls `gate.abandon()` and sets IDLE. `release()` — idempotent: cancel `pendingRelease`; if HOLDING call `gate.abandon()`; state RELEASED. Guard all state mutation with a private lock object (`synchronized`) because `play()` runs on the service's coroutine and `release()` on the main thread. NOTE: the `nowMs` clock parameter is an addition to the contract signature, needed so tests can drive virtual time — update the constructor block in `specs/002-fix-media-ducking/contracts/cue-audio-focus.md` accordingly
- [X] T006 Run `./gradlew :app:testDebugUnitTest --tests 'com.hiittimer.app.audio.CueAudioFocusControllerTest'` and make C1–C7 pass

**Checkpoint**: Controller behaves per contract in pure JVM tests; no production behavior changed yet.

---

## Phase 3: User Story 1 - Music stays at normal volume during a workout (Priority: P1) 🎯 MVP

**Goal**: The app holds no audio focus between cues, during pauses, or at any time a cue is not playing (FR-001, SC-001).

**Independent Test**: Echo Music playing, workout running, mid-phase with no cue: `adb shell dumpsys audio` shows no `com.hiittimer.app` focus entry and Echo Music is not ducked; same during a 10 s pause.

### Implementation for User Story 1

- [X] T007 [US1] In `app/src/main/java/com/hiittimer/app/audio/SoundCuePlayer.kt` add a private `AudioManagerFocusGate(audioManager: AudioManager, focusRequest: AudioFocusRequest) : AudioFocusGate` (request → `audioManager.requestAudioFocus(focusRequest) == AudioManager.AUDIOFOCUS_REQUEST_GRANTED`; abandon → `audioManager.abandonAudioFocusRequest(focusRequest)`), reusing the existing `focusRequest` (keep `AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK`, existing `audioAttributes`, no-op listener)
- [X] T008 [US1] In `app/src/main/java/com/hiittimer/app/audio/SoundCuePlayer.kt` delete the `init { audioManager.requestAudioFocus(focusRequest) }` block; add `private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)` and `private val focusController = CueAudioFocusController(AudioManagerFocusGate(audioManager, focusRequest), scope)`
- [X] T009 [US1] In `app/src/main/java/com/hiittimer/app/audio/SoundCuePlayer.kt` add `internal companion object { const val TAIL_MS = 300L; val CUE_DURATIONS_MS: Map<SoundCue, Long> = mapOf(COUNTDOWN to 90, PREP_START to 300, WORK_START to 390, REST_START to 350, WORKOUT_COMPLETE to 680) }` (values from research.md §3) and change `play(cue)` to: look up `soundId` (return if missing), call `focusController.onCueStart(CUE_DURATIONS_MS.getValue(cue) + TAIL_MS)`, then `soundPool.play(...)` — focus is requested immediately before playback and the cue plays regardless of the result
- [X] T010 [US1] In `app/src/main/java/com/hiittimer/app/audio/SoundCuePlayer.kt` change `release()` to `focusController.release()`, then `scope.cancel()`, then `soundPool.release()`; remove the direct `abandonAudioFocusRequest` call; rewrite the class KDoc to say focus is held only around each cue (spec 002) while cues are still always attempted regardless of focus state
- [X] T011 [US1] Run `./gradlew :app:testDebugUnitTest` and confirm the existing service tests in `app/src/test/java/com/hiittimer/app/service/` (no edits expected — `WorkoutTimerService.kt` is unchanged) plus `CueAudioFocusControllerTest` all pass
- [X] T012 [US1] On-device check (quickstart.md §2 steps 1–3 and 5): `./gradlew :app:installDebug`, Echo Music playing, workout 2 sets / prep 10 s / work 20 s / rest 15 s; mid-phase and during a 10 s pause run the `dumpsys audio` commands and confirm `com.hiittimer.app` is absent from the focus stack and Echo Music is not ducked

**Checkpoint**: The reported bug is fixed; music is at normal volume between cues and while paused.

---

## Phase 4: User Story 2 - Cues remain clearly audible over music (Priority: P1)

**Goal**: Music dips only while a cue plays, back-to-back cues produce one continuous dip, and music is back within 1 s of the last cue (FR-002, FR-003, FR-005, SC-002, SC-003).

**Independent Test**: With music at a normal volume, every countdown / phase-start / workout-complete cue is clearly audible and the music is back to normal within ~1 s after each one.

### Tests for User Story 2

- [X] T013 [P] [US2] In `app/src/test/java/com/hiittimer/app/audio/CueAudioFocusControllerTest.kt` add `everySoundCueHasADuration`: assert `SoundCue.entries.all { it in SoundCuePlayer.CUE_DURATIONS_MS }`, every value > 0, and `SoundCuePlayer.TAIL_MS <= 300` (keeps release well within 1 s of the cue's audio ending, FR-003)
- [X] T014 [P] [US2] In `app/src/test/java/com/hiittimer/app/audio/CueAudioFocusControllerTest.kt` add `countdownTailIntoPhaseStartIsOneDip`: simulate countdown beeps `onCueStart(390)` at t=0, 1000, 2000 and assert each one issues its own `request()` with `abandon()` at t=390, 1390, 2390 (holds don't overlap, so music recovers between beeps); then, on a fresh controller, `onCueStart(390)` (COUNTDOWN) at t=0 immediately followed by `onCueStart(690)` (WORK_START) at t=100 and assert a single `request()` and a single `abandon()` at t=790 (one continuous dip, no pumping)
- [X] T015 [US2] Run `./gradlew :app:testDebugUnitTest --tests 'com.hiittimer.app.audio.*'` and make T013–T014 pass

### Verification for User Story 2

- [X] T016 [US2] On-device check (quickstart.md §2 step 4 and the optional `watch -n 0.5` view): listen through several phase transitions and the workout-complete sound with Echo Music at normal volume; confirm cues are clearly audible, the `com.hiittimer.app` focus entry appears only briefly around each cue, and music returns to normal within ~1 s. If cues are masked or the release feels late, adjust only `TAIL_MS` in `app/src/main/java/com/hiittimer/app/audio/SoundCuePlayer.kt` (must stay ≤ 300 ms per research.md §3) and re-run T015

**Checkpoint**: US1 + US2 together satisfy the full reported scenario.

---

## Phase 5: User Story 3 - Music is never stopped or paused by the app (Priority: P2)

**Goal**: Start, pause, resume, stop and completion never pause or stop the other app, and no lowered state is left behind (FR-004, FR-006, SC-004, SC-005).

**Independent Test**: With music playing, go start → pause → resume → stop, and separately run a workout to completion; music keeps playing throughout and no `com.hiittimer.app` focus entry remains afterwards.

### Implementation for User Story 3

- [X] T017 [US3] In `app/src/main/java/com/hiittimer/app/audio/SoundCuePlayer.kt` add a one-line comment on the `AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK)` call stating it must never be `AUDIOFOCUS_GAIN` / `AUDIOFOCUS_GAIN_TRANSIENT` because those pause other apps (FR-004), and confirm no other code path in `app/src/main/java/com/hiittimer/app/` calls `requestAudioFocus` (`grep -rn requestAudioFocus app/src/main`)
- [X] T018 [US3] Read `app/src/main/java/com/hiittimer/app/service/WorkoutTimerService.kt` and confirm `soundCuePlayer.release()` is reached on every end path (user stop, completion → `stopSelf`, `onDestroy`); if any path stops the service without `onDestroy` running `release()`, call `soundCuePlayer.release()` there (FR-006) — no change is expected per plan.md

### Verification for User Story 3

- [X] T019 [US3] On-device check (quickstart.md §2 steps 6–7): with Echo Music playing run start → pause → resume → stop, then a full workout to completion, then repeat the mid-phase check with the screen locked; confirm Echo Music never pauses, `dumpsys audio` shows no `com.hiittimer.app` focus entry after each workout ends, and background/screen-off behavior matches foreground (FR-007)

**Checkpoint**: All three stories verified.

---

## Phase 6: Polish & Cross-Cutting Concerns

- [X] T020 [P] Run the project's lint/format checks (`./gradlew :app:lintDebug` and ktlint/spotless if configured in `app/build.gradle.kts`) and fix findings in `app/src/main/java/com/hiittimer/app/audio/CueAudioFocusController.kt`, `SoundCuePlayer.kt` and `app/src/test/java/com/hiittimer/app/audio/CueAudioFocusControllerTest.kt`
- [X] T021 [P] Update `specs/002-fix-media-ducking/research.md` §1 "Device check" with the post-fix `dumpsys audio` observation from T012/T019, and replace the "Baseline notes" left by T001 in `specs/002-fix-media-ducking/quickstart.md` if it is empty
- [X] T022 Final full run of `./gradlew :app:testDebugUnitTest` and `./gradlew :app:assembleDebug`; all green

---

## Dependencies & Execution Order

### Phase Dependencies

- **Setup (Phase 1)**: none
- **Foundational (Phase 2)**: after Setup; blocks all stories
- **US1 (Phase 3)**: after Phase 2 — this is the fix itself
- **US2 (Phase 4)**: after US1 (needs `CUE_DURATIONS_MS`/`TAIL_MS` from T009 and the wired player for on-device checks)
- **US3 (Phase 5)**: after US1 (needs the wired player); independent of US2 and can run alongside it
- **Polish (Phase 6)**: after all stories

### Within Phases

- T003 (tests) before T005 (implementation); T004 can be written alongside T003
- T007 → T008 → T009 → T010 are sequential (same file)
- On-device tasks (T012, T016, T019) need a fresh `installDebug` after the code tasks of their phase

### Parallel Opportunities

- T003 ∥ T004 (test file vs. production file)
- T013 ∥ T014 are separate test functions in the same file — parallel only if written as independent edits; otherwise do sequentially
- US2 (T013–T016) ∥ US3 (T017–T019) after US1: US2 touches the test file, US3 touches `SoundCuePlayer.kt` comments and the service read-through
- T020 ∥ T021

### Parallel Example: after US1

```text
Agent A: T013, T014, T015 (CueAudioFocusControllerTest.kt)
Agent B: T017, T018 (SoundCuePlayer.kt comment, WorkoutTimerService.kt review)
Then:    T016 and T019 on the device (one device → sequential)
```

---

## Implementation Strategy

### MVP (User Story 1)

1. Phase 1 → Phase 2 → Phase 3
2. **Stop and validate** with T012: music no longer ducked between cues or while paused — the reported bug is fixed
3. Can ship here; US2/US3 add guarantees and verification on top of the same code

### Incremental Delivery

1. Setup + Foundational → controller proven by unit tests
2. US1 → bug fixed (MVP)
3. US2 → cue audibility and ≤ 1 s release confirmed, tail tuned if needed
4. US3 → no pause/stop, no lingering duck on every end path
5. Polish → lint, docs, final build
