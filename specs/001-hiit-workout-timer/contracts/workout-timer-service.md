# Contract: WorkoutTimerService (foreground service)

The internal boundary between the UI layer and the background timer/audio engine. Since this app has no network/external API, this is the interface that matters most to get right — it's what every UI screen and the notification depend on, and what unit/instrumented tests target for User Stories 1–3.

## Lifecycle entry points (via `Intent` action, `startForegroundService`)

| Action | Payload | Effect |
|---|---|---|
| `ACTION_START` | `WorkoutConfig` (sets, prepSeconds, workSeconds, restSeconds) | Validates config (rejects per FR-014 if invalid — caller is expected to have already validated before sending, this is a defensive re-check); computes the phase sequence (data-model.md); starts foreground with the persistent notification; begins `RUNNING` at phase 0. |
| `ACTION_PAUSE` | — | No-op unless `status == RUNNING`. Captures remaining time, sets `status = PAUSED`, updates notification. |
| `ACTION_RESUME` | — | No-op unless `status == PAUSED`. Recomputes anchor from captured remaining time, sets `status = RUNNING`. |
| `ACTION_STOP` | — | Discards the session, cancels the notification, stops the foreground service. |

## Observable state (bound clients collect this)

```kotlin
data class WorkoutSessionState(
    val status: SessionStatus,           // RUNNING | PAUSED | COMPLETE | IDLE
    val currentPhaseType: WorkoutPhaseType?,
    val currentSetNumber: Int?,           // 1-based, null during PREPARATION
    val totalSets: Int,
    val remainingSeconds: Int,            // ceil, updates ≥ once/sec while RUNNING (FR-009)
)

interface WorkoutTimerServiceApi {
    val sessionState: StateFlow<WorkoutSessionState>
}
```

Bound via a local `Binder` (same-process, no IPC/AIDL needed) exposing `sessionState` plus the four actions above as direct method calls in addition to (or instead of) `Intent` actions — `Intent` actions exist so the persistent notification's own action buttons (pause/resume/stop) work even with no UI bound.

## Cue-firing contract (internal to the service, not exposed to UI, but must hold for User Stories 2 & 3)

- A `SoundCue.COUNTDOWN` fires once, a fixed number of seconds before every phase boundary (including the boundary into `COMPLETE`), *except* when the upcoming phase's own duration is shorter than the countdown length — in that case the countdown is capped to start at that phase's start (Edge Cases: "countdown longer than the phase").
- Immediately on crossing a phase boundary, exactly one of `PREP_START` / `WORK_START` / `REST_START` fires, matching the phase being entered — **except** the boundary into the state after the final `WORK` phase, which fires `WORKOUT_COMPLETE` instead of any transition cue (FR-008) and does not enter a new phase.
- No `COUNTDOWN` or `*_START` cue is ever skipped due to pause: pausing mid-countdown suspends cue scheduling along with the timer; resuming re-schedules from the preserved remaining time.

## Persistent notification contract (FR-013)

- Shown for the entire duration `status ∈ {RUNNING, PAUSED}`; removed on `COMPLETE` or `STOP`.
- Must display at minimum: current phase type and remaining seconds in that phase, updated at the same cadence as `sessionState` (≥ 1/sec).
- Ongoing/non-dismissable while a workout is active (user dismisses it only by stopping/completing the workout, not by swiping).
