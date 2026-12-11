# Fish detection pipeline (planned)

- Detector: YOLO11n, trained specifically on the supplied fish-game visuals.
- Tracker: ByteTrack or a lightweight IoU/Kalman tracker after detector output.
- Runtime target: Android LiteRT/TFLite export, benchmarked on the target phone.
- Initial classes: small_fish, medium_fish, large_fish, boss, projectile_effect, other.
- The app observes visible demo gameplay only; it does not infer hidden server state or guarantee catch probability.

## Dataset status

The starter dataset will contain sampled, unlabelled frames from the user-provided recording. These require bounding-box annotation and review before model training. Add varied scenes and hard negatives; split by recording/session to avoid near-duplicate leakage.
