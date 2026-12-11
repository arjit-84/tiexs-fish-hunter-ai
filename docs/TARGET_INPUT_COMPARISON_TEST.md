# TARGET input comparison test

Purpose: determine whether repeated taps on the in-game TARGET control increase visible projectile output, or mainly produce vibration/selection feedback.

## Test conditions
- Demo mode only; use the same game, room, weapon/power setting, target area, and screen orientation.
- Keep each observation window the same length (suggested: 10 seconds).
- Do not change power or other controls between A and B.
- Record the screen with TARGET and the cannon visible.
- Repeat each condition at least three times if practical.

## Conditions
A. Single tap: supplied 15-second recording (1000941714.mp4); user confirms TARGET was tapped once and then released.
B. Continuous press: supplied 27-second recording (1000941715.mp4); user confirms TARGET was pressed continuously.
The recordings have different durations, so compare only matched-duration windows and exclude special-event periods such as the Phoenix Flare free-bullets sequence. Do not compare total bullets across the full clips.

## Record
For each run, note:
- number of visible player projectiles during a matched-duration window (count from video, not from memory);
- whether firing continues after the finger is lifted;
- vibration: none / occasional / continuous / stronger;
- visible target-lock or selection changes;
- any change in power or ammunition display;
- uncertainty or occlusion that makes counting unreliable.

## Interpretation
- Compare visible projectile counts per equal-duration windows for A and B. The 27-second clip contains a Phoenix Flare / FREE 90 BULLETS event near its end; exclude that period from normal firing-rate comparison.
- Treat a difference as preliminary unless it repeats across runs.
- Keep vibration separate from projectile count; vibration alone does not prove faster firing.
- If counts rise only while repeated touches are occurring, describe it as input-correlated firing, not proof of a hidden game mechanic.
- Do not infer hit probability, fish health, server state, or guaranteed reward from projectile count.

## TIEX design consequence
Until this test is reviewed, TIEX should only display observations and recommendations. It must not imitate rapid repeated taps or claim that it can improve firing speed. Any future control automation requires explicit user choice, demo-only validation, and confirmation that it complies with the game's rules.
