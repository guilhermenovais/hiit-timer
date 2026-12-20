# Quickstart: Validate the Media-Ducking Fix

## 1. Automated checks

```bash
./gradlew :app:testDebugUnitTest
```

This runs the new `CueAudioFocusControllerTest` (contract C1–C7) and the existing Robolectric service tests in `app/src/test/java/com/hiittimer/app/service/` (cues, pause/resume, completion, notification), which must still pass. Expected: all green. `CueAudioFocusControllerTest` covers [contracts/cue-audio-focus.md](./contracts/cue-audio-focus.md) C1–C7 plus "every `SoundCue` has a duration".

## 2. On-device verification (USB phone, Echo Music)

Prerequisites: phone connected (`adb devices` lists it), debug build installed:

```bash
./gradlew :app:installDebug
```

1. Start a song in Echo Music at a normal listening volume.
2. In HIIT Timer start a workout with long phases so there are quiet stretches, e.g. 2 sets, prep 10 s, work 20 s, rest 15 s.
3. **Mid-phase (no cue playing)**, run:

   ```bash
   adb shell dumpsys audio | sed -n '/Audio Focus stack entries/,/^$/p'
   adb shell dumpsys audio | grep -i -A3 "ducked players"
   ```

   Expected: `com.hiittimer.app` is **not** in the focus stack; Echo Music shows `loss: none` and is not listed as ducked. (Before the fix: `com.hiittimer.app` with `gain: GAIN_TRANSIENT_MAY_DUCK` on top, Echo Music `loss: LOSS_TRANSIENT_CAN_DUCK`.)
4. Listen through a phase transition: the music dips briefly during the countdown + start sound and is back to normal within ~1 s. Cues are clearly audible. (Spec US2, SC-002, SC-003)
5. Pause the workout for 10 s → music at normal volume throughout; resume. (Spec US1 scenario 3)
6. Stop the workout mid-way, and separately let one run to completion → Echo Music never pauses; rerun step 3's command → no `com.hiittimer.app` entry. (Spec US3, FR-006, SC-004, SC-005)
7. Repeat steps 3–4 with the screen off (lock the phone after starting). (FR-007)

Optional continuous view while the workout runs:

```bash
watch -n 0.5 "adb shell dumpsys audio | sed -n '/Audio Focus stack entries/,/^\$/p'"
```

The app's entry should appear only for well under a second around each cue.

## Baseline notes

2026-12-20, before the fix: `./gradlew :app:testDebugUnitTest` is green, with no pre-existing failures. Build environment note: the machine's default JDK is 27, which Gradle 8.7 cannot run on, so run Gradle with `JAVA_HOME=/usr/lib/jvm/java-17-openjdk`.
