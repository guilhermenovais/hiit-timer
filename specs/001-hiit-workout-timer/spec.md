# Feature Specification: HIIT Workout Timer

**Feature Branch**: `001-hiit-workout-timer`

**Created**: 2026-09-01

**Status**: Draft

**Input**: User description: "I want to create an android app called Hiit Timer. It should allow me to define the following parameters: amount of sets, preparation time (time before the sets start), work time (time on hiit where I'll give the most effort) and rest time (time between work times). The workout should end with a work time. Before each step, there should be countdown beeps, and a sound indicating that the step should start (e.g. after the countdown before a work step, a sound specific to the work step should be played). The last work time should have a special sound when it end to indicate that the workout ended."

## Clarifications

### Session 2026-09-01

- Q: While a workout is running in the background (screen off / app not foregrounded), should the app show a persistent/ongoing notification to keep the OS from killing the timer and audio cues? → A: Persistent notification
- Q: What preset management capabilities should the app support (rename/delete, name uniqueness, limit on count)? → A: Full CRUD (create, rename, delete), preset names must be unique, no fixed limit on count
- Q: What timer accuracy tolerance should phase transitions/cues meet, especially when backgrounded? → A: Within 1 second of the scheduled time

## User Scenarios & Testing *(mandatory)*

### User Story 1 - Configure and run a HIIT workout (Priority: P1)

A user opens the app, sets the number of sets, preparation time, work time, and rest time, then starts the workout. The app guides them through preparation, alternating work and rest intervals, and ends after the final work interval.

**Why this priority**: This is the core value of the app — without configurable timing and a working countdown sequence, the app has no purpose. This alone is a usable, shippable product.

**Independent Test**: Can be fully tested by entering values for sets, preparation, work, and rest time, starting the workout, and confirming the app moves through the correct sequence of phases (prep → work → rest → work → ... → work) and stops after the final work interval.

**Acceptance Scenarios**:

1. **Given** a user has entered 5 sets, 10s preparation, 30s work, and 15s rest, **When** they start the workout, **Then** the app runs preparation for 10s, then alternates work/rest for 5 work intervals with rest between them, ending immediately after the 5th work interval with no trailing rest.
2. **Given** a user has entered 1 set, **When** they start the workout, **Then** the app runs preparation followed by exactly one work interval and then ends, with no rest interval played.
3. **Given** a workout is in progress, **When** the current phase's time reaches zero, **Then** the app automatically transitions to the next phase without requiring user input.
4. **Given** a user enters an invalid value (e.g., zero sets, or zero seconds for work time), **When** they attempt to start the workout, **Then** the app prevents the workout from starting and indicates which value needs correction.

---

### User Story 2 - Follow the workout using audio cues alone (Priority: P2)

While exercising, a user cannot easily watch the screen. Before every phase change, the app plays a countdown (e.g., beeps) followed by a sound that identifies which phase is starting, so the user knows what to do next without looking.

**Why this priority**: HIIT workouts are physically demanding and users typically aren't looking at their phone; audio cues are what make the app usable during an actual workout, distinguishing it from a plain visual timer.

**Independent Test**: Can be fully tested by running a workout and confirming that a countdown sound plays before every phase transition, immediately followed by a phase-specific start sound (a different sound for preparation, work, and rest), audible without looking at the screen.

**Acceptance Scenarios**:

1. **Given** a workout is running, **When** any phase (preparation, work, or rest) is about to end, **Then** a countdown sound plays during the last few seconds of that phase.
2. **Given** the countdown for an upcoming phase has finished, **When** that new phase begins, **Then** a start sound specific to that phase type plays (the work start sound is distinct from the rest start sound and the preparation start sound).
3. **Given** a user is mid-workout with the screen off or the app in the background, **When** a phase transition occurs, **Then** the countdown and start sounds still play audibly.

---

### User Story 3 - Recognize workout completion (Priority: P3)

When the final work interval ends, the user hears a distinct "workout complete" sound rather than the normal work-end/transition sound, so they immediately know the workout is finished without checking the screen.

**Why this priority**: This is a refinement of the core sequencing behavior (P1) — it depends on the workout structure already being correct, and adds a smaller but meaningful piece of feedback that confirms completion.

**Independent Test**: Can be fully tested by running a full workout to completion and confirming that the sound played at the end of the last work interval is different from the sound played at the end of any other work interval.

**Acceptance Scenarios**:

1. **Given** a workout with multiple sets is in progress, **When** a non-final work interval ends, **Then** the normal transition/countdown behavior for moving into rest plays.
2. **Given** a workout is on its final set, **When** the final work interval ends, **Then** a special "workout complete" sound plays instead of the normal rest-transition cue, and the workout ends (no further phases follow).

---

### Edge Cases

- What happens when preparation time is set to zero? The app skips the preparation phase and begins the first work interval's countdown immediately.
- What happens when the number of sets is 1? Only preparation followed by a single work interval plays; no rest interval occurs.
- What happens if the countdown duration is longer than the phase itself (e.g., a very short work time)? The countdown is capped to the phase's duration so cues never overlap incorrectly.
- What happens if the user backgrounds the app or locks the screen during a workout? The workout continues running and audio cues continue to play (see FR-013).
- What happens if the user receives a phone call or another app plays audio during the workout? The countdown/start sounds still attempt to play at the correct times once audio focus is available again.
- What happens if the app is closed (not just backgrounded) during a workout? The in-progress workout does not need to resume automatically; the user starts a new workout on reopening the app.

## Requirements *(mandatory)*

### Functional Requirements

- **FR-001**: Users MUST be able to specify the number of sets (work intervals) for a workout, as a positive whole number.
- **FR-002**: Users MUST be able to specify the preparation time (duration before the first work interval begins), including a value of zero to skip preparation.
- **FR-003**: Users MUST be able to specify the work time (duration of each high-effort interval).
- **FR-004**: Users MUST be able to specify the rest time (duration between consecutive work intervals).
- **FR-005**: The system MUST structure every workout as one preparation phase followed by the configured number of work phases, with a rest phase inserted between each pair of consecutive work phases, and MUST end immediately after the final work phase (no trailing rest phase).
- **FR-006**: The system MUST play a countdown sound cue during the final seconds of every phase (preparation, work, and rest) to signal that the current phase is about to end.
- **FR-007**: The system MUST play a phase-specific start sound immediately when each new phase begins, and this sound MUST be distinguishable by phase type (a different sound for preparation start, work start, and rest start).
- **FR-008**: The system MUST play a distinct "workout complete" sound when the final work phase ends, in place of the normal work-end/transition sound.
- **FR-009**: The system MUST visually display the current phase, the time remaining in the current phase, and the current set number relative to the total number of sets, updating at least once per second while a workout is running.
- **FR-010**: Users MUST be able to start a workout using their configured parameters.
- **FR-011**: Users MUST be able to pause and later resume an in-progress workout, with the current phase and remaining time preserved across the pause.
- **FR-012**: Users MUST be able to stop/cancel a workout before it completes, returning to the configuration screen.
- **FR-013**: The system MUST continue running the workout timer and playing audio cues at the correct times even when the screen is off or the app is not in the foreground, and MUST display a persistent/ongoing notification (showing at least the current phase and time remaining) for the duration of a running workout to support this.
- **FR-014**: The system MUST prevent starting a workout when any configured value is invalid (e.g., zero or negative sets, zero or negative work time), and MUST indicate to the user which value is invalid.
- **FR-015**: The system MUST retain the most recently used set of configuration values so the user does not need to re-enter them on the next app launch.
- **FR-016**: The system MUST allow the user to save and reuse more than one named workout configuration ("preset"), in addition to the single most-recently-used configuration. Users MUST be able to rename and delete existing presets. Preset names MUST be unique; the system MUST prevent saving a preset with a name that duplicates an existing preset. There is no fixed limit on the number of presets a user can save.
- **FR-017**: The system MUST use a fixed, built-in set of sounds for countdown, phase-start, and workout-complete cues; users are not able to upload or select custom sound files in this version.

### Key Entities

- **Workout Configuration**: The set of parameters a user defines for a workout — number of sets, preparation time, work time, and rest time. May optionally have a name if saved as a preset; when named, the name must be unique among saved presets.
- **Workout Session**: A single run of a workout, tracking the current phase (preparation, work, or rest), the current set number, time remaining in the current phase, and whether the session is running, paused, or complete.
- **Sound Cue**: An audio signal tied to a specific moment in the workout — countdown (per phase type), phase-start (per phase type: preparation, work, rest), and workout-complete.

## Success Criteria *(mandatory)*

### Measurable Outcomes

- **SC-001**: A new user can configure all four workout parameters and start a workout in under 30 seconds.
- **SC-002**: Users can complete an entire workout relying solely on audio cues, without looking at the screen, correctly identifying every phase transition and the moment the workout ends.
- **SC-003**: 100% of phase transitions during a workout are preceded by an audible countdown and followed by a phase-specific start sound.
- **SC-004**: Users can distinguish the workout-completion sound from every other in-workout sound without visual confirmation, on first hearing it.
- **SC-005**: Audio cues and phase transitions occur within 1 second of their scheduled time in at least 95% of workouts run with the screen off or the app backgrounded.

## Assumptions

- The app is for personal/individual use (single user per device); no multi-user accounts, sign-in, or cloud sync are required.
- Preparation, work, and rest durations are each entered in seconds (or minutes/seconds), with reasonable practical limits (e.g., up to 99 minutes per phase, up to 99 sets); exact input limits are a UI/implementation detail, not a scoping constraint.
- The countdown cue plays during the last few seconds of a phase (e.g., the final 3 seconds); the exact countdown length is an implementation/design detail, not a scoping constraint.
- Standard workout controls (pause, resume, stop) are expected by users of any interval-timer app and are included as part of this feature, not treated as future scope.
- The device's system volume/media controls govern how loud cues play; the app does not need its own independent volume control.
- Network connectivity is not required to configure or run a workout — all functionality works fully offline.
