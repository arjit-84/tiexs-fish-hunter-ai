# TIEX'S FISH HUNTER AI

Android companion app for observing a fish-shooting game in DEMO mode.

## Current status
The Android app includes screen-capture telemetry, a manual target-economy calculator, and an offline Fish Lab simulator with manual and simulated-auto modes. The simulator is isolated from real games and does not send touch events. This is still an early Android starter. The current detector is not a trained YOLO model yet. Dataset frames are unlabelled and must be annotated before training/evaluation. No catch probability or server/game-state access is claimed.

## Planned pipeline
- YOLO11n object detection: small fish, medium fish, large fish, boss, non-target.
- ByteTrack-style temporal tracking.
- On-device inference (LiteRT/TFLite after model validation).
- Manual target observation and optional assisted aiming only where permitted by the demo game.
- Floating controls and local observation history.

## Build
Open this project in Android Studio and build the app module. CI workflow will be added after the starter sources are committed.

## Dataset
See `dataset/unlabeled_video_frames/` and `dataset/labels/classes.yaml`. Frames are from the user-provided demo recording and are not labelled yet.
