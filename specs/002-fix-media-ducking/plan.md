# Implementation Plan: Stop Lowering Other Apps' Audio for the Whole Workout

**Branch**: `002-fix-media-ducking` | **Date**: 2026-12-20 | **Spec**: [spec.md](./spec.md)

**Input**: Feature specification from `/specs/002-fix-media-ducking/spec.md`

## Summary

Other apps' music is ducked for the entire workout because `SoundCuePlayer` requests `AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK` once in `init` (i.e. when `WorkoutTimerService.onCreate()` runs) and only abandons it in `release()` (service `onDestroy()`). Android keeps the other player ducked for as long as that transient focus is held.

Fix: hold audio focus **only around each cue**. Before a cue plays, request transient may-duck focus; schedule the abandon for *cue duration + short tail* after the cue starts. If another cue starts before the pending abandon fires (countdown tail → phase-start), the hold window is extended rather than abandoned and re-requested, so back-to-back cues produce one continuous dip instead of a pumping effect. `release()` cancels any pending abandon and abandons immediately. The hold/extend/abandon logic lives in a small, framework-free `CueAudioFocusController` so it can be unit-tested with virtual time.

## Technical Context

**Language/Version**: Kotlin 2.0.21 (JVM target 17), AGP 8.x — unchanged from 001

**Primary Dependencies**: Android `AudioManager` / `AudioFocusRequest` (API 26+), `SoundPool`, Kotlin Coroutines — no new dependencies

**Storage**: N/A

**Testing**: JUnit4 + `kotlinx-coroutines-test` (virtual time) for `CueAudioFocusController`; existing Robolectric service tests must keep passing; manual on-device verification with `adb shell dumpsys audio` (USB-connected phone, Echo Music as reference player)

**Target Platform**: Android, minSdk 26, targetSdk 35 — unchanged

**Project Type**: Mobile app (single `app/` module)

**Performance Goals**: Other app's audio back to normal ≤ 1 s after a cue ends (spec FR-003 / SC-002); cue playback latency unchanged (focus request is a synchronous binder call of a few ms, done right before `SoundPool.play`)

**Constraints**: Never pause/stop other apps' audio (FR-004) → keep `GAIN_TRANSIENT_MAY_DUCK`, never `GAIN` / `GAIN_TRANSIENT`; cues must still play even if focus is denied (spec 001 edge case); no focus may remain held after the service is destroyed (FR-006)

**Scale/Scope**: 1 production class changed (`SoundCuePlayer`), 1 new class (`CueAudioFocusController` + small `AudioFocusGate` interface), 1 new unit test file. Service wiring unchanged.

## Constitution Check

*GATE: Must pass before Phase 0 research. Re-check after Phase 1 design.*

`.specify/memory/constitution.md` is still the unfilled template — no ratified principles, so no project-specific gates. Bar used instead: the layering established in 001 (`audio/` owns sound concerns; timing logic testable in plain JUnit) and Android audio-focus guidelines. **PASS**, no violations.

**Post-Phase 1 re-check**: Design adds one small class inside the existing `audio/` package and no new dependencies, services, or permissions. **PASS**.

## Project Structure

### Documentation (this feature)

```text
specs/002-fix-media-ducking/
├── plan.md              # This file
├── research.md          # Phase 0 output
├── data-model.md        # Phase 1 output (focus-hold state machine)
├── quickstart.md        # Phase 1 output (unit + on-device validation)
├── contracts/
│   └── cue-audio-focus.md   # Internal contract for CueAudioFocusController
├── checklists/
│   └── requirements.md  # From /speckit-specify
└── tasks.md             # Phase 2 output (/speckit-tasks — NOT created here)
```

### Source Code (repository root)

```text
app/src/main/java/com/hiittimer/app/
├── audio/
│   ├── SoundCuePlayer.kt            # CHANGED: no focus request in init; delegates to controller per cue
│   └── CueAudioFocusController.kt   # NEW: AudioFocusGate interface + hold/extend/abandon logic
└── service/
    └── WorkoutTimerService.kt       # UNCHANGED (still constructs SoundCuePlayer / calls release())

app/src/test/java/com/hiittimer/app/
└── audio/
    └── CueAudioFocusControllerTest.kt   # NEW: virtual-time unit tests
```

**Structure Decision**: Keep the change inside `audio/`, matching 001's layout. The service API (`onCue → soundCuePlayer.play(cue)`, `onDestroy → release()`) is unchanged, so existing Robolectric service tests remain valid without edits.

## Complexity Tracking

*No constitution violations to justify — section intentionally left empty.*
