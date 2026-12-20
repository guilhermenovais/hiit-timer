# Contract: Cue Audio Focus (internal)

Internal to the `audio/` package. The service-facing contract of `SoundCuePlayer` (see `specs/001-hiit-workout-timer/contracts/workout-timer-service.md`) is **unchanged**: `SoundCuePlayer(context)`, `play(cue)`, `release()`.

## `AudioFocusGate`

```kotlin
interface AudioFocusGate {
    /** Request GAIN_TRANSIENT_MAY_DUCK focus. Return value is informational only. */
    fun request(): Boolean
    fun abandon()
}
```

Production implementation wraps a single `AudioFocusRequest` built with `AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK`, the cue `AudioAttributes`, and a no-op change listener. Tests use a fake that records calls with timestamps.

## `CueAudioFocusController`

```kotlin
class CueAudioFocusController(
    private val gate: AudioFocusGate,
    private val scope: CoroutineScope,
    // Monotonic clock; injectable so tests can drive virtual time (added during implementation).
    private val nowMs: () -> Long = { SystemClock.elapsedRealtime() },
) {
    /** Call immediately BEFORE starting a cue's playback. */
    fun onCueStart(holdMs: Long)
    /** Cancel any pending abandon, abandon if holding, ignore later onCueStart. Idempotent. */
    fun release()
}
```

### Behavior guarantees

| # | Given | When | Then |
|---|-------|------|------|
| C1 | IDLE | `onCueStart(h)` at t | `gate.request()` called once, synchronously, before returning; `gate.abandon()` at t+h |
| C2 | HOLDING, release at r | `onCueStart(h)` at t | no new `request()`; abandon moves to `max(r, t+h)` |
| C3 | HOLDING | deadline reached | `gate.abandon()` exactly once; state IDLE |
| C4 | HOLDING | `release()` | pending abandon cancelled; `gate.abandon()` once, immediately |
| C5 | IDLE | `release()` | no `gate` calls |
| C6 | RELEASED | `onCueStart` / `release()` | no `gate` calls |
| C7 | `request()` returns false | `onCueStart` | behaves as C1 (abandon still scheduled); caller still plays the cue |

## `SoundCuePlayer` changes

- `init` no longer requests focus.
- `play(cue)`: `controller.onCueStart(durationMs(cue) + 300)` then `soundPool.play(...)`.
- `release()`: `controller.release()`, cancel its own scope, `soundPool.release()`.
- Every `SoundCue` value must have a duration entry (enforced by unit test).
