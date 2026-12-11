# TIEX fish annotation workflow

## 1. Extract frames
Use a recording of demo gameplay only:
```bash
python tools/extract_fish_frames.py input.mp4 --out dataset/unlabeled_video_frames --fps 1
```

## 2. Prepare a visual review pack
```bash
pip install pillow
python tools/prepare_annotation_review.py dataset/unlabeled_video_frames --out annotation_review
```
Open the generated `review_sheet_*.jpg` files and `annotation_manifest.csv`. The contact sheets are only for review; they do not contain AI-generated labels.

## 3. Annotate
Use CVAT or Label Studio and export YOLO detection labels. Keep the exact five class IDs:
- 0 `small_fish`
- 1 `medium_fish`
- 2 `large_fish`
- 3 `boss` (includes BOMB FISH)
- 4 `projectile_effect`

BOMB FISH must be annotated as class 3 `boss`. Do not add a sixth class for it.

Split by recording session into `train`, `val`, and optionally `test`. Do not split neighboring frames from the same short clip across train and validation. Skip ambiguous objects. Empty label files are valid for frames with no target objects.

Expected structure:
```
dataset/annotated/
  images/{train,val,test}/
  labels/{train,val,test}/
```

## 4. Train only after review
```bash
pip install ultralytics
python tools/train_fish_detector.py --epochs 80 --imgsz 640
```
The training script refuses to proceed when required reviewed images or labels are missing or malformed. Inspect validation metrics and test the exported model on the Android device before enabling any detector-active status.

**Important:** the current repository's extracted-frame set is not assumed to be present or labelled. No fish detector is considered trained until reviewed annotations, training metrics, and on-device tests exist.
