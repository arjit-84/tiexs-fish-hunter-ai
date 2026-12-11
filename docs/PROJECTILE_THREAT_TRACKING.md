# Projectile and threat tracking plan

## Purpose
Distinguish the player's own shots from projectiles or attack effects that may originate from fish or bosses. A single screenshot is not enough to establish who fired an object.

## Observation rules
1. Detect candidate projectile-like objects in consecutive captured frames.
2. Track each candidate by position, size, appearance, and time.
3. Estimate motion from its change in screen position across frames.
4. Compare its path with the player cannon location and with nearby fish/boss locations.
5. Mark a candidate as "possible threat toward cannon" only when its observed path consistently approaches the cannon region and its likely origin is not the player cannon.
6. Keep uncertain cases as "unknown"; do not force a player/enemy classification from color or glow alone.

## Suggested output states
- player_projectile: visually appears to originate at the cannon and travel outward.
- possible_enemy_projectile: appears to originate near a fish/boss and moves away from that origin.
- possible_threat_to_cannon: tracked path approaches the cannon region; this is a visual warning, not proof of game damage.
- impact_or_ambient_effect: flash, glow, explosion, or animation without a stable trackable trajectory.
- unknown: insufficient visual evidence.

## Dataset guidance
The current detector classes remain unchanged until representative examples are collected and reviewed. Do not label ordinary glow, boss electricity, coins, UI elements, or screen-wide flashes as enemy projectiles. Collect short consecutive frame sequences for tracking evaluation; isolated still images cannot teach direction of travel.

## Validation
Test with several demo recordings, including scenes with no visible enemy attacks. Measure false warnings as well as missed events. Never infer hidden server state, guaranteed outcomes, or real-money advantage from screen pixels.
