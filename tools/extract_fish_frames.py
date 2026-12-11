#!/usr/bin/env python3
"""Extract review frames from a fish-game recording for YOLO annotation.

Usage:
  python tools/extract_fish_frames.py input.mp4 --out dataset/unlabeled_video_frames --fps 1

This script only samples frames. It does not label fish or train a model.
"""
import argparse
from pathlib import Path
import cv2

parser = argparse.ArgumentParser()
parser.add_argument("video", type=Path)
parser.add_argument("--out", type=Path, default=Path("dataset/unlabeled_video_frames"))
parser.add_argument("--fps", type=float, default=1.0)
args = parser.parse_args()
if args.fps <= 0:
    raise SystemExit("--fps must be greater than zero")
args.out.mkdir(parents=True, exist_ok=True)
cap = cv2.VideoCapture(str(args.video))
if not cap.isOpened():
    raise SystemExit(f"Cannot open video: {args.video}")
source_fps = cap.get(cv2.CAP_PROP_FPS) or 30.0
interval = max(1, round(source_fps / args.fps))
index = saved = 0
while True:
    ok, frame = cap.read()
    if not ok:
        break
    if index % interval == 0:
        path = args.out / f"fish_{saved + 1:04d}.jpg"
        if cv2.imwrite(str(path), frame, [cv2.IMWRITE_JPEG_QUALITY, 92]):
            saved += 1
    index += 1
cap.release()
print(f"Saved {saved} unlabelled review frames to {args.out}")
