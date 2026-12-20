# Feature Specification: Stop Lowering Other Apps' Audio for the Whole Workout

**Feature Branch**: `002-fix-media-ducking`

**Created**: 2026-12-20

**Status**: Draft

**Input**: User description: "Quando eu inicio um treino, as mídias que estão tocando tem seu volume abaixado (exemplo: músicas no Echo Music). Elas só voltam ao volume normal quando o treino acaba. Corrija isso. Se quiser, pode usar o celular conectado via USB para verificar esse comportamento"

## Context

Users commonly listen to music or podcasts from another app (e.g., Echo Music) while training. Today, as soon as a workout starts, that other audio is turned down and stays turned down until the workout ends — even during the long stretches where the timer is silent. This makes the user's music quieter for the entire session, which is the bug being fixed.

## User Scenarios & Testing *(mandatory)*

### User Story 1 - Music stays at normal volume during a workout (Priority: P1)

A user starts music in another app, then starts a workout. Between cues (i.e., most of the workout), the music plays at the same volume it had before the workout started.

**Why this priority**: This is the reported bug; it affects every workout of every user who trains with music.

**Independent Test**: Play music in another app, start a workout, and listen during a stretch with no cue (e.g., the middle of a work interval). The music volume must match its pre-workout level.

**Acceptance Scenarios**:

1. **Given** music is playing in another app, **When** the user starts a workout, **Then** the music continues at its normal volume (not lowered) as long as no cue is playing.
2. **Given** a workout is running with music playing, **When** a phase is in progress with no countdown or start sound playing, **Then** the music is at its normal volume.
3. **Given** a workout is running, **When** the user pauses the workout, **Then** the music is at its normal volume for the whole pause.

---

### User Story 2 - Cues remain clearly audible over music (Priority: P1)

While music plays, countdown beeps, phase-start sounds and the workout-complete sound are still clearly heard. The music may dip briefly while a cue plays, and returns to normal volume right after the cue finishes.

**Why this priority**: Audio cues are the core of the app (spec 001, User Story 2). Fixing the volume bug must not make cues hard to hear.

**Independent Test**: With music playing at a typical listening volume, run a workout and confirm every countdown, phase-start and workout-complete sound is audible, and that the music returns to normal volume within about a second after each cue.

**Acceptance Scenarios**:

1. **Given** music is playing and a workout is running, **When** a countdown or phase-start cue plays, **Then** the cue is clearly audible over the music.
2. **Given** a cue has just finished playing, **When** about 1 second has passed, **Then** the music is back at its normal volume.
3. **Given** the final work interval ends, **When** the workout-complete sound plays, **Then** it is audible and the music returns to normal volume afterwards.

---

### User Story 3 - Music is never stopped or paused by the app (Priority: P2)

Starting, pausing, resuming, stopping or completing a workout never pauses or stops the user's music in the other app.

**Why this priority**: A fix that pauses the music instead of lowering it would be a worse experience than the current bug.

**Independent Test**: With music playing, go through start → pause → resume → stop (and separately a full workout to completion) and confirm the music keeps playing throughout.

**Acceptance Scenarios**:

1. **Given** music is playing, **When** the user starts, pauses, resumes, stops or completes a workout, **Then** the music keeps playing without interruption.

---

### Edge Cases

- No other app is playing audio: cues play exactly as before; nothing else changes.
- Cues fire back-to-back (countdown tail immediately followed by a phase-start sound): the music may stay dipped across the combined cue, but returns to normal volume right after the last one.
- Another app starts playing music mid-workout: same behavior — normal volume between cues, brief dip only during cues.
- A phone call or another app takes exclusive audio (e.g., navigation prompt) during the workout: cues still attempt to play at their scheduled times, as already required by spec 001.
- The workout is stopped or the app is closed while a cue is playing: the music returns to normal volume and is not left lowered.
- The workout runs with the screen off / app in background: same behavior as in the foreground.

## Requirements *(mandatory)*

### Functional Requirements

- **FR-001**: The system MUST NOT lower, pause or stop other apps' audio merely because a workout is running, paused, or in progress.
- **FR-002**: The system MAY briefly lower other apps' audio only while one of its own sound cues is actually playing.
- **FR-003**: After a cue (or a back-to-back group of cues) finishes, other apps' audio MUST return to its normal volume within 1 second.
- **FR-004**: The system MUST NOT pause or stop other apps' audio at any point (start, pause, resume, stop, completion of a workout).
- **FR-005**: All existing sound cues (countdown, preparation/work/rest start, workout complete) MUST remain audible over other apps' audio and MUST continue to fire at their scheduled times (existing spec 001 FR-006 to FR-008 and SC-005 still apply).
- **FR-006**: When a workout ends for any reason (completed, stopped by the user, or the app/service shut down), the system MUST NOT leave other apps' audio in a lowered state.
- **FR-007**: The behavior MUST be the same whether the app is in the foreground, in the background, or the screen is off.

## Success Criteria *(mandatory)*

### Measurable Outcomes

- **SC-001**: During a workout with music playing in another app, the music is at its normal volume for at least 90% of the workout's duration (i.e., any lowering is limited to the moments cues play).
- **SC-002**: After every cue, the other app's music is back to normal volume within 1 second, in 100% of observed cues.
- **SC-003**: 100% of cues remain clearly audible over music played at a typical listening volume.
- **SC-004**: Zero occurrences of the other app's music being paused or stopped by starting, pausing, resuming, stopping or completing a workout.
- **SC-005**: Zero occurrences of the other app's music remaining lowered after a workout has ended.

## Assumptions

- Briefly lowering the music while a cue plays (and only then) is acceptable and desirable, as it matches common fitness-app behavior and keeps cues easy to hear. The fix targets the session-long lowering, not the per-cue dip.
- Cue sounds, their timing and their volume relative to each other are unchanged; no new user setting (e.g., "duck music on/off") is introduced in this fix.
- The bug reproduces with any media app, not only Echo Music; Echo Music is used as the reference app for manual verification on the user's USB-connected phone.
- Spec 001's requirement that cues keep attempting to play after a transient audio interruption (e.g., a phone call) remains in force.
