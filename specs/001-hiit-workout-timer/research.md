# Phase 0 Research: HIIT Workout Timer

All items below were open technical-approach decisions (not spec ambiguities — the spec's own clarifications are already resolved in spec.md). Each is resolved here with rationale and alternatives considered.

## 1. Background timing mechanism

**Decision**: A foreground `Service` (type `mediaPlayback`, since the app's core function is emitting timed audio cues) owns a single countdown clock, anchored to `SystemClock.elapsedRealtime()`. The service computes each phase's absolute end time (`elapsedRealtime() + remainingMillis`) once, then a coroutine ticks (e.g. every 200ms) purely to *read* the delta against that anchor and re-derive remaining time / decide whether a cue boundary was crossed — it never accumulates by subtracting the tick interval. State is exposed via `StateFlow<WorkoutSessionState>` that the UI (when bound) and the notification updater both observe.

**Rationale**: `elapsedRealtime()` doesn't drift with wall-clock adjustments and keeps ticking during sleep as long as the process is alive; anchoring to an absolute target (vs. accumulating "tick − 200ms" each loop) avoids compounding coroutine-scheduling jitter, which is what would violate the ±1s requirement (FR-013/SC-005) over a multi-minute workout. A foreground service is the documented, reliable way to keep a process (and its audio) alive with the screen off on modern Android, and pairing it with a persistent notification is mandatory per the spec's own clarification.

**Alternatives considered**:
- `AlarmManager` exact alarms for each phase boundary — rejected: doesn't handle pause/resume or mid-phase countdown cues cleanly, and exact-alarm permission requirements are heavier than needed for a short-lived foreground task.
- `WorkManager` — rejected: designed for deferrable/guaranteed background work, not sub-second-precision continuous countdowns.
- Plain accumulator (`remaining -= tickInterval` each loop) — rejected: coroutine/`Handler` scheduling delay accumulates across many ticks and risks exceeding the ±1s budget over a full workout.

## 2. UI toolkit

**Decision**: Jetpack Compose with Material 3.

**Rationale**: Current standard for new Android apps; simplifies binding UI to the service's `StateFlow` (via `collectAsStateWithLifecycle`), and Compose UI Test gives straightforward instrumented coverage of the acceptance scenarios in User Story 1.

**Alternatives considered**: Classic View/XML + Fragments — rejected as unnecessary legacy overhead for a greenfield app with no existing View-based code to integrate with.

## 3. Audio playback for cues

**Decision**: `SoundPool` for all cue sounds (countdown beep, 3× phase-start sounds, 1× workout-complete sound).

**Rationale**: All cues are short, fixed, bundled sound effects (FR-017 — no user-supplied audio) that need low playback latency and the ability to fire back-to-back (countdown tail overlapping into a phase-start cue must not stutter). `SoundPool` is purpose-built for this; sounds are preloaded once at service start.

**Alternatives considered**: `MediaPlayer` — rejected: higher per-play latency and awkward for rapid sequential/overlapping short clips. `ExoPlayer` — rejected: unnecessary weight for fixed short local assets, no streaming/format needs.

## 4. Preset persistence

**Decision**: Room (SQLite) for the list of named presets (supports CRUD + a unique-name constraint via a `UNIQUE` index, per FR-016). DataStore Preferences (proto/Preferences) for the single "most recently used" configuration (FR-015), since it's a single flat value blob, not a list needing queries.

**Rationale**: Splits by access pattern — Room is the natural fit for a growing, queryable, uniquely-keyed list (name uniqueness enforced at the DB layer, so a duplicate-save attempt fails predictably and the UI surfaces FR-016's constraint); DataStore is simpler and sufficient for one always-overwritten record, avoiding a one-row Room table.

**Alternatives considered**: `SharedPreferences` for everything, serializing the preset list as JSON — rejected: no enforced uniqueness constraint, no structured querying, manual (de)serialization risk. A single Room table for both presets and the last-used config (flag row) — considered viable but rejected as it conflates two different lifecycles (last-used is ephemeral/always-overwritten; presets are durable user data) for no benefit.

## 5. Overall architecture

**Decision**: MVVM. Each screen has a `ViewModel` holding UI state; the running-session `ViewModel` binds to `WorkoutTimerService` and forwards its `StateFlow` plus exposes pause/resume/stop as calls into the service (via bound-service `Messenger`/interface, since UI and service are in the same process). Phase-sequencing logic (given config → ordered list of phases, next-phase-after-current) lives in a plain Kotlin `domain` class with no Android dependencies, unit-testable in isolation — this directly covers the phase-ordering acceptance scenarios in User Story 1 (5 sets → prep+5 work+4 rest; 1 set → prep+1 work+0 rest).

**Rationale**: Standard, well-understood pattern for this app size; isolating phase-sequencing as pure logic makes the highest-correctness-risk piece (get the phase order/edge cases wrong and the whole app is wrong) fast to test without emulator/instrumentation.

**Alternatives considered**: MVI with a single global reducer — rejected as more ceremony than this app's state complexity warrants.
