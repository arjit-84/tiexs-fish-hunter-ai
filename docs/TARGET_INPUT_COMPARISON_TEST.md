# TARGET input comparison test

Purpose: determine whether repeated taps on the in-game TARGET control increase visible projectile output, or mainly produce vibration/selection feedback.

## Test conditions
- Demo mode only; use the same game, room, weapon/power setting, target area, and screen orientation.
- Keep each observation window the same length (suggested: 10 seconds).
- Do not change power or other controls between A and B.
- Record the screen with TARGET and the cannon visible.
- Repeat each condition at least three times if practical.

## Conditions
A. Single tap: tap TARGET once, lift the finger, then observe for 10 seconds without further input.
B. Repeated taps: tap TARGET repeatedly for the same 10-second window. Do not use an automated tapper.

## Record
For each run, note:
- number of visible player projectiles during the window (count from video, not from memory);
- whether firing continues after the finger is lifted;
- vibration: none / occasional / continuous / stronger;
- visible target-lock or selection changes;
- any change in power or ammunition display;
- uncertainty or occlusion that makes counting unreliable.

## Interpretation
- Compare average projectile counts per 10 seconds for A and B.
- Treat a difference as preliminary unless it repeats across runs.
- Keep vibration separate from projectile count; vibration alone does not prove faster firing.
- If counts rise only while repeated touches are occurring, describe it as input-correlated firing, not proof of a hidden game mechanic.
- Do not infer hit probability, fish health, server state, or guaranteed reward from projectile count.

## TIEX design consequence
Until this test is reviewed, TIEX should only display observations and recommendations. It must not imitate rapid repeated taps or claim that it can improve firing speed. Any future control automation requires explicit user choice, demo-only validation, and confirmation that it complies with the game's rules.
