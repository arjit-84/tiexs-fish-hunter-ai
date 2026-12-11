#!/usr/bin/env python3
"""Train/export TIEX fish detector only after reviewed YOLO labels exist.

Install separately: pip install ultralytics
Expected layout:
  dataset/annotated/images/{train,val,test}/
  dataset/annotated/labels/{train,val,test}/
YOLO label rows:
  class_id x_center y_center width height  (normalized 0..1)
"""
from pathlib import Path
import argparse
import math

ROOT = Path(__file__).resolve().parents[1]
DATA = ROOT / "dataset" / "annotated"
CLASSES = 5
IMAGE_SUFFIXES = {".jpg", ".jpeg", ".png"}


def validate():
    """Fail closed on missing images, labels, invalid classes, or invalid boxes."""
    for split in ("train", "val"):
        images = DATA / "images" / split
        labels = DATA / "labels" / split
        if not images.is_dir() or not labels.is_dir():
            raise SystemExit(f"Missing {split} images/labels folders under {DATA}")

        image_files = sorted(
            p for p in images.iterdir()
            if p.is_file() and p.suffix.lower() in IMAGE_SUFFIXES
        )
        if not image_files:
            raise SystemExit(f"No {split} images found in {images}")

        seen_stems = set()
        for image in image_files:
            if image.stem in seen_stems:
                raise SystemExit(f"Duplicate image stem in {split}: {image.stem}")
            seen_stems.add(image.stem)
            label = labels / (image.stem + ".txt")
            if not label.is_file():
                raise SystemExit(f"Missing label file: {label}")

            for line_no, line in enumerate(label.read_text(encoding="utf-8").splitlines(), 1):
                if not line.strip():
                    continue
                parts = line.split()
                if len(parts) != 5:
                    raise SystemExit(f"{label}:{line_no}: expected 5 YOLO fields")

                try:
                    cls_value = float(parts[0])
                    coords = [float(value) for value in parts[1:]]
                except ValueError:
                    raise SystemExit(f"{label}:{line_no}: fields must be numeric")

                if not math.isfinite(cls_value) or not cls_value.is_integer():
                    raise SystemExit(f"{label}:{line_no}: class_id must be an integer")
                cls = int(cls_value)
                if cls < 0 or cls >= CLASSES:
                    raise SystemExit(f"{label}:{line_no}: class_id must be 0..{CLASSES - 1}")
                if not all(math.isfinite(value) for value in coords):
                    raise SystemExit(f"{label}:{line_no}: coordinates must be finite")

                x_center, y_center, width, height = coords
                if not (0.0 <= x_center <= 1.0 and 0.0 <= y_center <= 1.0):
                    raise SystemExit(f"{label}:{line_no}: box center must be normalized to 0..1")
                if not (0.0 < width <= 1.0 and 0.0 < height <= 1.0):
                    raise SystemExit(f"{label}:{line_no}: box width/height must be in (0, 1]")
                if (x_center - width / 2 < 0 or x_center + width / 2 > 1
                        or y_center - height / 2 < 0 or y_center + height / 2 > 1):
                    raise SystemExit(f"{label}:{line_no}: bounding box extends outside image")


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument("--base", default="yolo11n.pt")
    parser.add_argument("--epochs", type=int, default=80)
    parser.add_argument("--imgsz", type=int, default=640)
    args = parser.parse_args()
    if args.epochs < 1 or args.imgsz < 32:
        raise SystemExit("--epochs must be positive and --imgsz must be at least 32")

    validate()
    try:
        from ultralytics import YOLO
    except ImportError:
        raise SystemExit("Install Ultralytics first: pip install ultralytics")

    model = YOLO(args.base)
    result = model.train(
        data=str(ROOT / "dataset" / "fish.yaml"),
        epochs=args.epochs,
        imgsz=args.imgsz,
        project=str(ROOT / "runs"),
        name="tiex_fish_yolo11n",
        patience=20,
        seed=42,
    )
    best = Path(result.save_dir) / "weights" / "best.pt"
    if not best.is_file():
        raise SystemExit("Training ended without best.pt; inspect training logs.")

    trained = YOLO(str(best))
    exported = trained.export(format="tflite", imgsz=args.imgsz)
    print(f"Training complete: {best}")
    print(f"Exported model: {exported}")
    print("Review validation metrics and test on-device before enabling detector status.")


if __name__ == "__main__":
    main()
