# Fish detection pipeline

- Detector target: YOLO11n, trained specifically on the supplied fish-game visuals.
- Tracker target: ByteTrack or a lightweight IoU/Kalman tracker after detector output.
- Android runtime target: LiteRT/TFLite, benchmarked on the target phone.
- Classes: `small_fish`, `medium_fish`, `large_fish`, `boss`, `projectile_effect`, `other`.
- The app observes visible demo gameplay only. It does not access hidden server state or guarantee catch probability.

## Dataset status (2026-12-11)

The supplied 77.33-second recording is 720x1608. A first-pass sample of 77 frames was extracted at 1 frame/second for visual review. These frames are **unlabelled**; they are not training data until fish instances have reviewed YOLO bounding boxes.

### Annotation rules

1. Draw a tight box around each visible fish body. Include the whole body, not detached glow, bullet trails, coins, or score text.
2. Label by apparent on-screen size: small, medium, or large. Use `boss` for a clearly distinct boss/monster target, even if its body is large.
3. Label projectile/effect only when it is a distinct projectile or persistent effect useful to distinguish from fish. Do not label transient screen-wide flashes as fish.
4. Skip heavily occluded or ambiguous objects rather than guessing. Keep UI controls, cannon, buttons, background decorations, coins, and text out of fish labels.
5. Split training/validation by recording session, not adjacent frames, to reduce near-duplicate leakage.

### Minimum next milestone

Review and annotate a varied set of frames, then add more recordings with different fish sizes, directions, overlap, effects, and boss appearances. Train and evaluate a detector only after labels are reviewed. Until a trained model is bundled and tested on-device, the app must not display a claim that fish recognition is active.
