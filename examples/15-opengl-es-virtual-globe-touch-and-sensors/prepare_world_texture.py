#!/usr/bin/env python3
"""Extract and verify the original course world-map JPEG.

Usage:
  python prepare_world_texture.py /path/to/Advanced-Android-MOOC-VirtualReality-master.zip
  python prepare_world_texture.py course.zip --output sample-code/resources/world.jpg
"""
from __future__ import annotations

import argparse
import hashlib
import sys
import zipfile
from pathlib import Path

EXPECTED_SHA256 = (
    "1684c4f8f51970dcb4a7451302bf3be17bed657aed9fece6f80d7b191e8afa3d"
)
ARCHIVE_MEMBER = (
    "Advanced-Android-MOOC-VirtualReality-master/"
    "app/src/main/res/drawable/world.jpg"
)


def main() -> int:
    parser = argparse.ArgumentParser()
    parser.add_argument("archive", type=Path, help="Uploaded course ZIP archive")
    parser.add_argument(
        "--output",
        type=Path,
        default=Path(__file__).parent / "sample-code" / "resources" / "world.jpg",
        help="Where to write the verified JPEG",
    )
    args = parser.parse_args()

    if not args.archive.is_file():
        print(f"Archive not found: {args.archive}", file=sys.stderr)
        return 2

    try:
        with zipfile.ZipFile(args.archive) as archive:
            try:
                image_bytes = archive.read(ARCHIVE_MEMBER)
            except KeyError:
                print(f"Missing ZIP member: {ARCHIVE_MEMBER}", file=sys.stderr)
                return 3
    except zipfile.BadZipFile:
        print("The supplied file is not a valid ZIP archive.", file=sys.stderr)
        return 4

    digest = hashlib.sha256(image_bytes).hexdigest()
    if digest != EXPECTED_SHA256:
        print(
            "Texture checksum mismatch. Refusing to write an unverified asset.\n"
            f"Expected: {EXPECTED_SHA256}\n"
            f"Actual:   {digest}",
            file=sys.stderr,
        )
        return 5

    if not image_bytes.startswith(b"\xff\xd8\xff"):
        print("The extracted image does not have a JPEG signature.", file=sys.stderr)
        return 6

    args.output.parent.mkdir(parents=True, exist_ok=True)
    args.output.write_bytes(image_bytes)

    print(f"Extracted: {args.output}")
    print(f"Bytes: {len(image_bytes):,}")
    print(f"SHA-256: {digest}")
    print("Source dimensions: 5400 x 2700")
    print("Copy this image to your Android app's res/drawable/world.jpg.")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
