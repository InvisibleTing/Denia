#!/bin/sh
# Baja la letra Nunito (Google Fonts, licencia OFL) y saca un archivo fijo por cada grosor. No se guarda en el repo.
set -e
d=app/src/main/res/font
mkdir -p "$d"
if [ ! -s "$d/nunito_black.ttf" ]; then
  curl -fsSL --retry 3 -o /tmp/nunito_var.ttf "https://github.com/google/fonts/raw/main/ofl/nunito/Nunito%5Bwght%5D.ttf"
  python3 -m pip install --quiet --disable-pip-version-check fonttools 2>/dev/null || python3 -m pip install --quiet --break-system-packages fonttools
  python3 - "$d" <<'PY'
import sys
from fontTools.ttLib import TTFont
from fontTools.varLib.instancer import instantiateVariableFont
d = sys.argv[1]
for w, n in [(400, 'regular'), (500, 'medium'), (600, 'semibold'), (700, 'bold'), (800, 'extrabold'), (900, 'black')]:
    f = instantiateVariableFont(TTFont('/tmp/nunito_var.ttf'), {'wght': w}, updateFontNames=False)
    f.save(f'{d}/nunito_{n}.ttf')
PY
fi
rm -f "$d/nunito.ttf"
ls -la "$d"
