#!/usr/bin/env bash
# Converts the approved illustration sources (2048 px JPEG) to 720x720 WebP in res/drawable-nodpi.
# Usage: tools/illustrations.sh [SOURCE_DIR]
# The sources are not in the repo; the default is the owner's design folder.
set -euo pipefail

SRC="${1:-$HOME/illustrations}"
OUT="$(cd "$(dirname "$0")/.." && pwd)/app/src/main/res/drawable-nodpi"
SIZE=720
QUALITY=85

command -v ffmpeg >/dev/null || { echo "ffmpeg is required" >&2; exit 1; }
mkdir -p "$OUT"

# source file name (no extension) -> drawable name. Keep in step with core/Illustrations.kt.
convert() {
  local from="$1" to="$2"
  ffmpeg -v error -y -i "$SRC/$from.jpg" -vf "scale=$SIZE:$SIZE:flags=lanczos" \
    -c:v libwebp -quality "$QUALITY" -compression_level 6 "$OUT/$to.webp"
  echo "$to.webp"
}

convert tut-01-que-hace ill_tut_que_hace
convert tut-02-llave ill_tut_llave
convert tut-03-dos-formas ill_tut_dos_formas
convert tut-04-que-se-bloquea ill_tut_que_se_bloquea
convert tut-05-codigos ill_tut_codigos
convert tut-06-conexion ill_tut_conexion
convert empty-activity ill_empty_activity
convert empty-llave-perdida ill_empty_llave_perdida
convert empty-sin-apps ill_empty_sin_apps
convert empty-solo-default ill_empty_solo_default
convert empty-sin-conexion ill_empty_sin_conexion
convert pair-espera ill_pair_espera
convert pair-exito ill_pair_exito
convert pair-tipos-llave ill_pair_tipos_llave
