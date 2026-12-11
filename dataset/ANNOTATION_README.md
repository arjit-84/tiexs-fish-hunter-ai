# Annotated fish dataset

Do not put unlabelled images in the training folders. The source review set is stored separately in `unlabeled_video_frames/`.

Create this layout after annotation:
```
dataset/annotated/
  images/{train,val,test}/
  labels/{train,val,test}/
```

Use a YOLO bounding-box annotation tool (for example CVAT or Label Studio with YOLO export). Split by recording/session, not neighboring frames. Review every box, especially fish partly hidden by explosions and overlapping targets.

Class IDs (keep exact):
0 small_fish
1 medium_fish
2 large_fish
3 boss (includes BOMB FISH)
4 projectile_effect

Do not label UI, cannon, bullets as fish, coins, score text, background plants, or screen-wide flashes as fish. Treat BOMB FISH as class 3 `boss`; do not create a separate BOMB FISH class. Skip ambiguous targets. `other` is intentionally not a training class in the first detector; background objects are represented by the absence of boxes.

After reviewed labels exist, run `python tools/train_fish_detector.py`. The script validates labels before training and exports a TFLite model. Training metrics and on-device performance must be reviewed before enabling detector status in the app.
