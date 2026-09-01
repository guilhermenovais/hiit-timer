# Phase 1 Data Model: HIIT Workout Timer

Derived from spec.md's Key Entities section and Functional Requirements.

## WorkoutConfig

The set of parameters a user defines for a workout. Used both as the transient "current form values" and, when saved, as a Preset.

| Field | Type | Notes |
|---|---|---|
| `sets` | Int | Positive whole number ≥ 1 (FR-001, FR-014) |
| `prepSeconds` | Int | ≥ 0; 0 means preparation phase is skipped (FR-002, Edge Cases) |
| `workSeconds` | Int | > 0 (FR-003, FR-014) |
| `restSeconds` | Int | ≥ 0; only used when `sets` > 1 (FR-004) |

**Validation rules** (FR-014):
- `sets >= 1` — else "Number of sets must be at least 1"
- `workSeconds >= 1` — else "Work time must be greater than 0"
- `prepSeconds >= 0`, `restSeconds >= 0` (0 is valid/meaningful, not an error)
- Validation runs before Start is enabled/accepted; the first invalid field is surfaced to the user.

## WorkoutPreset (persisted, Room)

A named, saved `WorkoutConfig`.

| Field | Type | Notes |
|---|---|---|
| `id` | Long (PK, autogenerate) | |
| `name` | String | `UNIQUE` index (FR-016) — save/rename fails with a "name already in use" error on conflict |
| `sets`, `prepSeconds`, `workSeconds`, `restSeconds` | Int | Same validation as WorkoutConfig |
| `createdAt` | Long (epoch millis) | For stable list ordering |

**Operations**: Create (save current config under a new name), Rename (update `name`, re-validated for uniqueness excluding self), Delete, List (all presets, e.g. ordered by `name` or `createdAt`). No fixed count limit (FR-016).

## LastUsedConfig (persisted, DataStore)

A single, always-overwritten `WorkoutConfig` (no `name`) — the values shown by default on app launch (FR-015). Not the same store as presets; saving/loading a preset does not itself change what's remembered as "last used" unless the user also starts a workout with it, at which point it becomes last-used too.

## WorkoutPhaseType (enum)

`PREPARATION | WORK | REST`

## WorkoutPhase

A single scheduled segment within a session, derived from a `WorkoutConfig` by the phase-sequencer (domain logic, not persisted).

| Field | Type | Notes |
|---|---|---|
| `type` | WorkoutPhaseType | |
| `durationSeconds` | Int | 0 for `PREPARATION` is valid (phase is present but instantaneous / effectively skipped per Edge Cases) |
| `setNumber` | Int? | Only meaningful for `WORK`/`REST` phases — which work interval (1-based) this belongs to; null for `PREPARATION` |
| `isFinalWork` | Boolean | True only for the last `WORK` phase — drives the workout-complete cue instead of the normal transition cue (FR-008) |

**Sequencing rule** (FR-005): `[PREPARATION] + for s in 1..sets: [WORK(s)] + (if s < sets: [REST(s)])`. E.g. sets=5 → `PREP, WORK1, REST1, WORK2, REST2, WORK3, REST3, WORK4, REST4, WORK5`. sets=1 → `PREP, WORK1`. If `prepSeconds == 0`, the `PREPARATION` phase is still present in the sequence but has zero duration, so the sequencer immediately advances past it (equivalent to "skipped" per Edge Cases) without emitting a countdown for a phase with no time to count down.

## WorkoutSession (runtime only, held by the service — not persisted across process death per spec Assumptions/Edge Cases)

| Field | Type | Notes |
|---|---|---|
| `phases` | List\<WorkoutPhase\> | Full sequence for this run, computed once at start |
| `currentPhaseIndex` | Int | Index into `phases` |
| `phaseEndAtElapsedRealtimeMs` | Long | Anchor for remaining-time computation (see research.md §1) |
| `remainingMillisAtPause` | Long? | Set when paused, used to recompute a new anchor on resume; null while running |
| `status` | SessionStatus | `RUNNING \| PAUSED \| COMPLETE` |

**State transitions**:
`RUNNING` --(phase timer hits 0, more phases remain)--> `RUNNING` (advance `currentPhaseIndex`, new anchor, fire phase-start cue)
`RUNNING` --(user pause, FR-011)--> `PAUSED` (capture `remainingMillisAtPause`)
`PAUSED` --(user resume, FR-011)--> `RUNNING` (recompute anchor from `remainingMillisAtPause`)
`RUNNING` --(user stop, FR-012)--> session discarded, service stops, UI returns to Configure screen
`RUNNING` --(final WORK phase timer hits 0)--> `COMPLETE` (fire workout-complete cue instead of transition cue, FR-008; service stops itself)

## SoundCue (enum)

`COUNTDOWN | PREP_START | WORK_START | REST_START | WORKOUT_COMPLETE`

Each maps 1:1 to a bundled `res/raw` asset (FR-017 — fixed built-in set, no user selection). `COUNTDOWN` is reused across all phase types per FR-006 (a single countdown sound, not per-phase-type); the three `*_START` cues plus `WORKOUT_COMPLETE` are what must be mutually distinguishable per FR-007/FR-008/SC-004.
