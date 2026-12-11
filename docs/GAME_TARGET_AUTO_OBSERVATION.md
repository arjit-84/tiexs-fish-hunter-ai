# Game control observation: TARGET vs AUTO

## Current evidence
The user reports that tapping the in-game TARGET control causes repeated firing to continue after the finger is lifted. The current TIEX Fish Hunter APK does not send touch events and has no automatic-fire implementation. Therefore this repeated firing is observed as game behavior, not an action initiated by TIEX.

## New user observation
The user reports that one tap on TARGET starts repeated firing, and repeated taps on TARGET visibly produce more bullets and stronger/faster vibration. This is an observed correlation only; it does not yet prove the game increases firing rate because of repeated TARGET inputs.

## Required visual checks
- Observe the TARGET control state before and after one tap.
- Observe whether the cannon continues firing with no further touch input.
- Observe the separate AUTO control, if present, without assuming TARGET and AUTO mean the same thing.
- Compare equal-length demo clips: one TARGET tap versus repeated TARGET taps. Count visible projectiles over the same duration and note vibration separately.
- Check whether repeated TARGET taps change shot frequency, merely queue shots, or cause repeated target-selection feedback.
- Record short demo-only clips with the controls visible and note the exact transition.
- Distinguish game-provided target lock / repeat-fire behavior from any future TIEX assistance.

## TIEX development sequence
1. Add visual recognition for the game screen and its TARGET/AUTO controls.
2. Display a clear standby state when the game screen is not recognized; do not treat a generic frame counter as proof that a game is active.
3. Detect and report visible control states only after collecting examples and validating them.
4. Build fish/boss detection and multi-frame object tracking.
5. Consider any permitted user-facing automation only after the visual pipeline is reliable and the game/platform rules allow it. Do not silently trigger shots or claim that TIEX is firing when the game itself is doing so.

## Safety and accuracy
All tests are limited to demo play. Do not infer hidden server state or guaranteed outcomes from screen pixels. If a control's meaning is ambiguous, report it as unknown rather than guessing.
