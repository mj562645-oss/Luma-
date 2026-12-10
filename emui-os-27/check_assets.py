#!/usr/bin/env python3
"""Dependency-free checks for the source assets; not an HWT package validator."""
from pathlib import Path
import re
import struct
import sys
import xml.etree.ElementTree as ET

ROOT = Path(__file__).resolve().parent
errors = []
for mode in ("light", "dark"):
    path = ROOT / "wallpaper" / f"unlock_wallpaper_0_{mode}.jpg"
    if not path.exists():
        errors.append(f"missing {path.name}")
        continue
    data = path.read_bytes()
    if not data.startswith(b"\xff\xd8"):
        errors.append(f"{path.name}: not a JPEG")
        continue
    width = height = None
    pos = 2
    while pos + 4 < len(data):
        if data[pos] != 0xFF:
            pos += 1
            continue
        marker = data[pos + 1]
        pos += 2
        if marker in (0xD8, 0xD9) or 0xD0 <= marker <= 0xD7:
            continue
        if pos + 2 > len(data):
            break
        length = struct.unpack(">H", data[pos:pos + 2])[0]
        if marker in (0xC0, 0xC1, 0xC2, 0xC3, 0xC5, 0xC6, 0xC7, 0xC9, 0xCA, 0xCB, 0xCD, 0xCE, 0xCF):
            height, width = struct.unpack(">HH", data[pos + 3:pos + 7])
            break
        pos += length
    if (width, height) != (1080, 2160):
        errors.append(f"{path.name}: expected 1080x2160, got {width}x{height}")
    if len(data) >= 1_000_000:
        errors.append(f"{path.name}: exceeds Huawei's documented 1 MB limit ({len(data)} bytes)")
    print(f"{path.name}: {width}x{height}, {len(data)} bytes")

for path in sorted((ROOT / "icons").glob("*.svg")):
    try:
        root = ET.parse(path).getroot()
        if root.tag.split("}")[-1] != "svg":
            errors.append(f"{path.name}: root element is not svg")
    except ET.ParseError as exc:
        errors.append(f"{path.name}: invalid XML ({exc})")
print(f"icons: {len(list((ROOT / 'icons').glob('*.svg')))} SVG sources")
if errors:
    print("\n".join(f"ERROR: {e}" for e in errors), file=sys.stderr)
    sys.exit(1)
print("Source assets pass basic checks. This does not validate Theme Studio export or HWT installability.")
