#!/bin/sh
# Baja la letra Nunito (Google Fonts, licencia OFL) antes de compilar. No se guarda en el repo.
set -e
d=app/src/main/res/font
mkdir -p "$d"
[ -s "$d/nunito.ttf" ] || curl -fsSL --retry 3 -o "$d/nunito.ttf" "https://github.com/google/fonts/raw/main/ofl/nunito/Nunito%5Bwght%5D.ttf"
ls -la "$d"
