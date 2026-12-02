#!/usr/bin/env python3
"""Convert the approved illustration sources (JPEG) into WebP drawables for the app.

Run from the repo root with isolated mode, so nothing in the working directory shadows Pillow:

    python3 -I tools/illustrations.py [SOURCE_DIR]

Each source becomes app/src/main/res/drawable-nodpi/<drawable>.webp, scaled down so the longest side is
at most 1080 px (aspect kept, never upscaled), lossy WebP q=82, EXIF stripped. Stale ill_*.webp files that no
longer have a source entry are removed. Re-running after a redo of a source replaces its file; no code changes.
"""

import sys
from pathlib import Path

from PIL import Image, ImageOps

MAX_SIDE = 1080
QUALITY = 82
DEFAULT_SOURCE = Path.home() / "illustrations"
REPO_ROOT = Path(__file__).resolve().parent.parent
OUT_DIR = REPO_ROOT / "app/src/main/res/drawable-nodpi"

# source file (no extension) -> drawable name. Keep in step with core/Illustration.kt.
# Four sources (tut-04-que-se-bloquea, pair-exito, pair-espera, empty-sin-conexion) are placeholders
# to be regenerated; same names, so a re-run is all that is needed.
TABLE: dict[str, str] = {
    "tut-01-que-hace": "ill_tut_que_hace",
    "tut-02-llave": "ill_tut_llave",
    "tut-03-dos-formas": "ill_tut_dos_formas",
    "tut-04-que-se-bloquea": "ill_tut_que_se_bloquea",
    "tut-05-codigos": "ill_tut_codigos",
    "tut-06-conexion": "ill_tut_conexion",
    "empty-activity": "ill_empty_activity",
    "empty-llave-perdida": "ill_empty_llave_perdida",
    "empty-sin-apps": "ill_empty_sin_apps",
    "empty-solo-default": "ill_empty_solo_default",
    "empty-sin-conexion": "ill_empty_sin_conexion",
    "pair-espera": "ill_pair_espera",
    "pair-exito": "ill_pair_exito",
    "pair-tipos-llave": "ill_pair_tipos_llave",
}


def convert(source: Path, target: Path) -> int:
    """Write one WebP and return its size in bytes."""
    with Image.open(source) as img:
        frame = ImageOps.exif_transpose(img).convert("RGB")
        frame.thumbnail((MAX_SIDE, MAX_SIDE), Image.Resampling.LANCZOS)
        frame.save(target, "WEBP", quality=QUALITY, method=6)
    return target.stat().st_size


def main(argv: list[str]) -> int:
    source_dir = Path(argv[1]) if len(argv) > 1 else DEFAULT_SOURCE
    missing = [name for name in TABLE if not (source_dir / f"{name}.jpg").is_file()]
    if missing:
        print(f"Missing sources in {source_dir}: {', '.join(missing)}", file=sys.stderr)
        return 1

    OUT_DIR.mkdir(parents=True, exist_ok=True)
    wanted = {f"{drawable}.webp" for drawable in TABLE.values()}
    for stale in OUT_DIR.glob("ill_*.webp"):
        if stale.name not in wanted:
            stale.unlink()
            print(f"removed {stale.name}")

    total = 0
    for source_name, drawable in TABLE.items():
        size = convert(source_dir / f"{source_name}.jpg", OUT_DIR / f"{drawable}.webp")
        total += size
        print(f"{drawable}.webp {size} bytes")
    print(f"total {total} bytes")
    return 0


if __name__ == "__main__":
    sys.exit(main(sys.argv))
