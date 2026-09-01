# Quickstart: HIIT Workout Timer

Validation guide for the feature described in [spec.md](./spec.md), built per [plan.md](./plan.md). Not implementation code — see data-model.md and contracts/ for the pieces being validated.

## Prerequisites

- Android Studio (current stable) with an Android 8.0 (API 26)+ emulator or device, screen unlocked
- Project built via `./gradlew :app:assembleDebug` (or run directly from Android Studio)
- Device/emulator volume turned up (cues are audio-only per FR-006/FR-007/FR-008)

## Setup

```bash
./gradlew :app:installDebug
adb shell am start -n com.hiittimer.app/.MainActivity
```

## Automated checks

```bash
./gradlew :app:testDebugUnitTest        # domain phase-sequencer + timer-anchor logic (unit)
./gradlew :app:connectedDebugAndroidTest # Compose UI flows + service/notification behavior (instrumented)
```

## Manual validation scenarios (traced to spec acceptance scenarios)

### 1. Core sequencing (User Story 1)

1. Configure 5 sets, 10s prep, 30s work, 15s rest. Start.
2. Confirm: prep runs 10s, then work/rest alternate for 5 work intervals with rest between, ending immediately after the 5th work interval — no trailing rest, no 6th phase. *(Spec Acceptance Scenario 1)*
3. Repeat with 1 set: confirm prep → 1 work interval → end, with zero rest intervals played. *(Scenario 2)*
4. During any phase, confirm the app auto-advances at 0 remaining with no button press needed. *(Scenario 3)*
5. Try starting with 0 sets, then with 0s work time: confirm Start is blocked and the invalid field is indicated. *(Scenario 4)*

### 2. Audio-only usability (User Story 2)

1. Start a workout, turn the screen off (or look away). Confirm you can identify every phase transition by ear alone: a countdown near the end of each phase, then a start sound distinguishable by phase type (prep vs. work vs. rest all sound different).
2. Background the app (Home button) mid-workout; confirm cues keep firing on schedule and the persistent notification is visible with current phase + remaining time. *(Scenario 3 / FR-013)*

### 3. Workout completion cue (User Story 3)

1. Run a multi-set workout to completion. Confirm every non-final work-interval end plays the normal rest-transition cue, and only the final work interval's end plays the distinct workout-complete sound, after which nothing further plays. *(Scenarios 1–2)*

### 4. Pause/resume/stop (FR-011, FR-012)

1. Mid-workout, pause: confirm timer and notification freeze, no cues fire while paused.
2. Resume: confirm it continues from the exact remaining time (not reset).
3. Stop mid-workout: confirm return to the Configure screen and the notification is dismissed.

### 5. Persistence (FR-015, FR-016)

1. Configure values, start and stop a workout, kill and relaunch the app: confirm the same values are pre-filled.
2. Save the current config as a named preset; attempt to save another preset under the same name: confirm it's rejected with a name-conflict message.
3. Rename and delete a preset; confirm the list updates and no fixed-count limit is enforced (create several).

### 6. Edge cases

1. Set prep to 0: confirm no prep countdown plays and the first work countdown begins immediately at start.
2. Set work time shorter than the countdown length: confirm the countdown is capped and doesn't overlap incorrectly into the previous phase.

## Expected result

All scenarios above pass with cues audible and phase transitions within 1 second of schedule (SC-005), including with the screen off.
