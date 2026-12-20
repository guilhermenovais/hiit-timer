# Research: Stop Lowering Other Apps' Audio for the Whole Workout

## 1. Root cause

**Finding**: `SoundCuePlayer` (`app/src/main/java/com/hiittimer/app/audio/SoundCuePlayer.kt`) calls `audioManager.requestAudioFocus(focusRequest)` in `init` with `AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK`, and only calls `abandonAudioFocusRequest` in `release()`. `WorkoutTimerService` builds the player in `onCreate()` and releases it in `onDestroy()`, so focus is held for the service's whole lifetime. Since API 26 the system automatically ducks the focus loser (e.g. Echo Music, `USAGE_MEDIA`/`CONTENT_TYPE_MUSIC`) for as long as a may-duck request is on top of the focus stack → music stays lowered until the workout ends.

**Device check (2026-12-20)**: connected phone (`19071FDEE007GX`) shows only `echo.music.iad1tya` in the focus stack with no workout running, consistent with the app adding its entry only while the service is alive. Full repro (app entry on top of the stack, Echo Music in "ducked players" between cues) is part of [quickstart.md](./quickstart.md).

**Repro on the pre-fix build (2026-12-20, T002)**: Echo Music playing, workout started, 8 s into a 30 s prep with no cue sounding:

```text
pack: echo.music.iad1tya -- gain: GAIN -- loss: LOSS_TRANSIENT_CAN_DUCK
pack: com.hiittimer.app  -- gain: GAIN_TRANSIENT_MAY_DUCK -- loss: none
ducked players piids: uid:10397 piids: 9479
```

Also observed: after tapping **Stop**, the pre-fix build *kept* its focus entry, because the configure screen stays bound to the service, so `onDestroy()` (and thus `release()`) does not run. The duck persisted after the workout ended. The per-cue hold fixes this too, since focus is abandoned at most ~1 s after the last cue whatever the service lifecycle.

**Post-fix (2026-12-20, T012/T016/T019)**: focus stack sampled every ~70 ms with `dumpsys audio`:

- Running phases: `com.hiittimer.app` appears only around cues (prep start ≈ 0.56 s, countdown ≈ 0.35 s, work start ≈ 0.6–0.7 s, workout complete ≈ 0.75 s) and Echo Music is un-ducked in between.
- Paused 10 s: 152/152 samples with no app entry and no duck.
- After stop and after completion: only `echo.music.iad1tya` (`loss: none`) remains; Echo Music `PLAYING` throughout (never paused).
- Screen off (device dozing): identical pattern to foreground.


## 2. Focus strategy

**Decision**: Request `AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK` immediately before each cue, abandon it `cueDuration + tail` later; extend the pending abandon if another cue starts in the meantime.

**Rationale**: This is the pattern Android recommends for short notification-like sounds (navigation prompts, fitness coaching cues): the other app dips only while the cue is audible, keeping cues intelligible (spec User Story 2) while satisfying FR-001/FR-003. Extending instead of abandon+re-request avoids audible "pumping" when the countdown tail runs straight into a phase-start cue.

**Alternatives considered**:
- *No audio focus at all* — music never dips (simplest), but cues (90–680 ms) can be masked by loud music; violates spec User Story 2's intent. Rejected.
- *Abandon focus while paused, keep it while running* — still ducks for >90% of the workout. Rejected (SC-001).
- *`AUDIOFOCUS_GAIN_TRANSIENT` (no duck)* — would make other apps pause, violating FR-004. Rejected.
- *Use `SoundPool` completion callbacks to know when to abandon* — `SoundPool` has no per-stream completion callback. Rejected in favor of known durations.

## 3. Knowing when a cue ends

**Decision**: Hard-code each cue's duration in a `SoundCue → ms` map inside `SoundCuePlayer`, measured from the bundled assets, plus a fixed tail of **300 ms**.

| Cue | Asset | Duration |
|-----|-------|----------|
| COUNTDOWN | `cue_countdown.wav` | 90 ms |
| PREP_START | `cue_prep_start.wav` | 300 ms |
| WORK_START | `cue_work_start.wav` | 390 ms |
| REST_START | `cue_rest_start.wav` | 350 ms |
| WORKOUT_COMPLETE | `cue_workout_complete.wav` | 680 ms |

**Rationale**: The cue set is fixed and bundled (001 FR-017), so durations are static. The 300 ms tail covers SoundPool start latency and the system's duck fade, and keeps release well under the 1 s budget (FR-003). A unit test asserts every `SoundCue` has a duration entry so a new cue can't silently fall back to zero.

**Alternatives considered**: `MediaMetadataRetriever` at startup to read durations — extra code and I/O for values that never change. Rejected; a single conservative constant (e.g. 1 s for all) — simpler but holds focus longer than needed for the frequent 90 ms countdown beep. Rejected.

## 4. Scheduling the abandon

**Decision**: `CueAudioFocusController` takes a `CoroutineScope` and an `AudioFocusGate` (request/abandon). It keeps one pending `Job` that `delay`s until the release deadline; a new cue cancels and replaces it with `max(currentDeadline, now + hold)`. `SoundCuePlayer` owns a `CoroutineScope(SupervisorJob() + Dispatchers.Default)` and cancels it in `release()`.

**Rationale**: Coroutines are already used throughout (engine, service). `delay` makes the logic testable with `runTest` virtual time and no Android framework. `AudioManager` focus calls are thread-safe binder calls, so a background dispatcher is fine.

**Alternatives considered**: `Handler.postDelayed` — works, but needs Robolectric/Looper control in tests. Rejected.

## 5. Focus denied / lost

**Decision**: Play the cue regardless of the request result (unchanged behavior from 001). Keep the no-op `OnAudioFocusChangeListener`. If the request was not granted, still schedule the abandon (abandoning an ungranted/pending request is harmless) so state stays simple.

**Rationale**: Spec 001 edge case: cues must keep firing after a phone call etc. Spec 002 FR-005.
