#!/usr/bin/env python3
"""Create review contact sheets and a blank annotation manifest.

This does not detect or label fish. It prepares extracted frames for human review.
Usage:
  python tools/prepare_annotation_review.py dataset/unlabeled_video_frames --out annotation_review
"""
from pathlib import Path
import argparse
import csv
import math

IMAGE_SUFFIXES = {".jpg", ".jpeg", ".png", ".webp"}


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument("frames", type=Path, help="Folder containing extracted, unlabelled frames")
    parser.add_argument("--out", type=Path, default=Path("annotation_review"))
    parser.add_argument("--per-sheet", type=int, default=20)
    parser.add_argument("--columns", type=int, default=4)
    parser.add_argument("--thumb-width", type=int, default=320)
    args = parser.parse_args()

    if args.per_sheet < 1 or args.columns < 1 or args.thumb_width < 80:
        raise SystemExit("--per-sheet/--columns must be positive and --thumb-width at least 80")
    if not args.frames.is_dir():
        raise SystemExit(f"Frame folder not found: {args.frames}")

    try:
        from PIL import Image, ImageDraw, ImageFont
    except ImportError:
        raise SystemExit("Install Pillow first: pip install pillow")

    images = sorted(
        p for p in args.frames.iterdir()
        if p.is_file() and p.suffix.lower() in IMAGE_SUFFIXES
    )
    if not images:
        raise SystemExit(f"No image frames found in {args.frames}")

    args.out.mkdir(parents=True, exist_ok=True)
    manifest = args.out / "annotation_manifest.csv"
    with manifest.open("w", newline="", encoding="utf-8") as handle:
        writer = csv.writer(handle)
        writer.writerow([
            "image", "review_status", "session_id", "class_id",
            "x_center", "y_center", "width", "height", "review_notes"
        ])
        for path in images:
            writer.writerow([path.name, "not_reviewed", "", "", "", "", "", "", ""])

    try:
        font = ImageFont.truetype("DejaVuSans.ttf", 15)
    except OSError:
        font = ImageFont.load_default()

    rows = math.ceil(args.per_sheet / args.columns)
    label_height = 28
    for sheet_index in range(math.ceil(len(images) / args.per_sheet)):
        batch = images[sheet_index * args.per_sheet:(sheet_index + 1) * args.per_sheet]
        tiles = []
        max_thumb_height = 240
        for path in batch:
            with Image.open(path) as source:
                frame = source.convert("RGB")
                scale = min(args.thumb_width / frame.width, max_thumb_height / frame.height)
                size = (max(1, round(frame.width * scale)), max(1, round(frame.height * scale)))
                frame = frame.resize(size)
            tile = Image.new("RGB", (args.thumb_width, max_thumb_height + label_height), "white")
            x = (args.thumb_width - frame.width) // 2
            y = (max_thumb_height - frame.height) // 2
            tile.paste(frame, (x, y))
            draw = ImageDraw.Draw(tile)
            draw.text((6, max_thumb_height + 5), path.name[:38], fill="black", font=font)
            tiles.append(tile)

        sheet = Image.new(
            "RGB",
            (args.columns * args.thumb_width, rows * (max_thumb_height + label_height)),
            (225, 230, 235),
        )
        for index, tile in enumerate(tiles):
            x = (index % args.columns) * args.thumb_width
            y = (index // args.columns) * (max_thumb_height + label_height)
            sheet.paste(tile, (x, y))

        destination = args.out / f"review_sheet_{sheet_index + 1:03d}.jpg"
        sheet.save(destination, quality=90)

    print(f"Frames found: {len(images)}")
    print(f"Contact sheets: {math.ceil(len(images) / args.per_sheet)}")
    print(f"Manifest: {manifest}")
    print("Review every frame manually; this tool does not create YOLO labels.")


if __name__ == "__main__":
    main()
