#!/usr/bin/env python3
"""Extract the original Angkor Wat texture from the supplied Coursera ZIP.

Usage:
  python prepare_angkor_texture.py --course-zip path/to/course.zip

Writes sample-app/app/src/main/res/drawable/angkor.jpg.
No third-party Python packages are required.
"""
from __future__ import annotations

import argparse
import hashlib
import sys
import zipfile
from pathlib import Path

MEMBER_SUFFIX = (
    "DesignGraphics with OpenGL - Texture/"
    "app/src/main/res/drawable/angkor.jpg"
)
EXPECTED_SHA256 = "3c9727e35e5d0cd7a9542c4a8ede8467d22ac13bf5c5c5ed5712618593643b68"
DEFAULT_OUTPUT = Path("sample-app/app/src/main/res/drawable/angkor.jpg")


def main() -> int:
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--course-zip", required=True, type=Path)
    parser.add_argument("--output", type=Path, default=DEFAULT_OUTPUT)
    parser.add_argument(
        "--skip-checksum",
        action="store_true",
        help="Skip checksum validation only if the course image was re-encoded",
    )
    args = parser.parse_args()

    if not args.course_zip.is_file():
        parser.error(f"Course ZIP does not exist: {args.course_zip}")

    try:
        with zipfile.ZipFile(args.course_zip, "r") as archive:
            matches = [
                name for name in archive.namelist()
                if name.endswith(MEMBER_SUFFIX)
            ]
            if len(matches) != 1:
                raise RuntimeError(
                    f"Expected exactly one member ending in {MEMBER_SUFFIX!r}; "
                    f"found {len(matches)}"
                )
            with archive.open(matches[0], "r") as source:
                image_bytes = source.read()
    except (OSError, zipfile.BadZipFile) as exc:
        print(f"Could not read course ZIP: {exc}", file=sys.stderr)
        return 2

    if not image_bytes.startswith(b"\xff\xd8\xff"):
        print("The extracted resource does not have a JPEG signature.", file=sys.stderr)
        return 3

    digest = hashlib.sha256(image_bytes).hexdigest()
    if not args.skip_checksum and digest != EXPECTED_SHA256:
        print(
            "The extracted image checksum differs from the supplied course asset.\n"
            f"Expected: {EXPECTED_SHA256}\nReceived: {digest}\n"
            "Use --skip-checksum only for a re-encoded copy.",
            file=sys.stderr,
        )
        return 4

    args.output.parent.mkdir(parents=True, exist_ok=True)
    args.output.write_bytes(image_bytes)
    print(f"Extracted: {matches[0]}")
    print(f"Written:   {args.output}")
    print(f"Bytes:     {len(image_bytes):,}")
    print(f"SHA-256:   {digest}")
    print("Android resource name: R.drawable.angkor")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
