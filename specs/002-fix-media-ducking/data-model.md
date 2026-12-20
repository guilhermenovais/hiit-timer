# Data Model: Cue Audio Focus Hold

No persisted data. The only state is an in-memory focus-hold state machine owned by `CueAudioFocusController` (one instance per `SoundCuePlayer`, i.e. per service lifetime).

## Entity: FocusHold

| Field | Type | Meaning |
|-------|------|---------|
| `state` | `IDLE` \| `HOLDING` \| `RELEASED` | Whether the app currently holds cue focus |
| `releaseAtMs` | Long (virtual/monotonic ms) | When the pending abandon fires; meaningful only in `HOLDING` |
| `pendingRelease` | coroutine `Job?` | The scheduled abandon; null outside `HOLDING` |

Input per cue: `holdMs = cueDurationMs(cue) + TAIL_MS` (`TAIL_MS = 300`), see [research.md §3](./research.md).

## State transitions

```text
            onCueStart(holdMs)                       onCueStart(holdMs)
  IDLE ───────────────────────────► HOLDING ◄──────────────────────────┐
   ▲   request focus; schedule       │  │   no new request; releaseAt =   │
   │   abandon at now+holdMs         │  │   max(releaseAt, now+holdMs);   │
   │                                 │  └─ reschedule ────────────────────┘
   │        deadline reached         │
   └──────── abandon focus ◄─────────┘
                                     │ release()
  IDLE / HOLDING ── release() ──► RELEASED   (cancel pending; abandon if HOLDING;
                                              further onCueStart calls are ignored)
```

## Invariants (map to spec requirements)

- Focus is requested at most once per contiguous hold window (no pumping on back-to-back cues).
- In `IDLE`, the app holds no focus → other apps at normal volume (FR-001, SC-001).
- `HOLDING` ends no later than `last cue start + holdMs`, i.e. ≤ 300 ms after the last cue's audio ends (FR-003, SC-002).
- After `release()`, no focus is held and none can be re-acquired (FR-006, SC-005).
- The requested focus type is always `GAIN_TRANSIENT_MAY_DUCK` (FR-004).
