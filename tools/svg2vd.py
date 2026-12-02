#!/usr/bin/env python3
"""Converts Phosphor SVGs (viewBox 256, fill paths) into VectorDrawable XML.

Usage: tools/svg2vd.py <out-dir> <svg> [<svg> ...]
Output names: ph_<name with - as _>.xml. Paths are painted black; Compose tints them at draw time.
Phosphor Icons are MIT (see app/src/main/assets/licenses/phosphor.txt).
"""
import re
import sys
from pathlib import Path

HEADER = (
    '<vector xmlns:android="http://schemas.android.com/apk/res/android"\n'
    '    android:width="24dp"\n'
    '    android:height="24dp"\n'
    '    android:viewportWidth="256"\n'
    '    android:viewportHeight="256">\n'
)


def convert(svg: str) -> str:
    paths = re.findall(r'<path[^>]*\sd="([^"]+)"', svg)
    if not paths:
        raise ValueError("no <path> found")
    body = "".join(
        f'    <path\n        android:fillColor="#FF000000"\n        android:pathData="{d}" />\n' for d in paths
    )
    return HEADER + body + "</vector>\n"


def main() -> None:
    out = Path(sys.argv[1])
    out.mkdir(parents=True, exist_ok=True)
    for arg in sys.argv[2:]:
        src = Path(arg)
        name = "ph_" + src.stem.replace("-", "_") + ".xml"
        (out / name).write_text(convert(src.read_text()))
        print(name)


if __name__ == "__main__":
    main()
