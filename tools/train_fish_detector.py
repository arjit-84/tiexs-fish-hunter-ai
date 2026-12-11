#!/usr/bin/env python3
"""Train/export the TIEX fish detector after YOLO labels have been reviewed.

Install separately: pip install ultralytics
Expected dataset layout:
  dataset/annotated/images/{train,val,test}/
  dataset/annotated/labels/{train,val,test}/
Each label file must use YOLO detection format:
  class_id x_center y_center width height  (normalized 0..1)

This script refuses to train when label files are absent or malformed.
"""
from pathlib import Path
import argparse

ROOT = Path(__file__).resolve().parents[1]
DATA = ROOT / "dataset" / "annotated"
CLASSES = 5

def validate():
    for split in ("train", "val"):
        images = DATA / "images" / split
        labels = DATA / "labels" / split
        if not images.exists() or not labels.exists():
            raise SystemExit(f"Missing {split} images/labels folders under {DATA}")
        image_files = [p for p in images.iterdir() if p.suffix.lower() in {".jpg", ".jpeg", ".png"}]
        if not image_files:
            raise SystemExit(f"No {split} images found")
        for image in image_files:
            label = labels / (image.stem + ".txt")
            if not label.exists():
                raise SystemExit(f"Missing label file: {label}")
            for line_no, line in enumerate(label.read_text().splitlines(), 1):
                parts = line.split()
                if len(parts) != 5:
                    raise SystemExit(f"{label}:{line_no}: expected 5 YOLO fields")
                cls = int(parts[0])
                coords = [float(x) for x in parts[1:]]
                if cls < 0 or cls >= CLASSES or any(v < 0 or v > 1 for v in coords):
                    raise SystemExit(f"{label}:{line_no}: class/normalized coordinate out of range")
                if coords[2] <= 0 or coords[3] <= 0:
                    raise SystemExit(f"{label}:{line_no}: box width/height must be positive")

def main():
    parser = argparse.ArgumentParser()
    parser.add_argument("--base", default="yolo11n.pt")
    parser.add_argument("--epochs", type=int, default=80)
    parser.add_argument("--imgsz", type=int, default=640)
    args = parser.parse_args()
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
    if not best.exists():
        raise SystemExit("Training ended without best.pt; inspect training logs.")
    trained = YOLO(str(best))
    trained.export(format="tflite", imgsz=args.imgsz)
    print(f"Training complete. Review metrics before shipping: {best}")

if __name__ == "__main__":
    main()
