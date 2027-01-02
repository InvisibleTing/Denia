#!/usr/bin/env bash
# Recorre la app en el teléfono virtual y guarda capturas y errores en ./salida
P=io.github.invisibleting.denia; mkdir -p salida
shot(){ adb exec-out screencap -p > "salida/$1.png"; echo "$1 pid=$(adb shell pidof $P)"; }
start(){ adb shell am start -W -n $P/.MainActivity >/dev/null; sleep ${1:-8}; }
back(){ adb shell input keyevent BACK; sleep ${1:-3}; }
t(){ python3 tools/prueba/tocar.py "$1" "${2:-0}"; sleep ${3:-3}; }   # toca un elemento por su texto
adb wait-for-device; adb root; sleep 3; adb wait-for-device
# Sin tarjeta gráfica todo va lento: Android espera 20 veces más antes de decir «no responde».
adb shell setprop ro.hw_timeout_multiplier 20; adb shell stop; sleep 3; adb shell start; sleep 5; adb wait-for-device
for i in $(seq 1 60); do [ "$(adb shell getprop init.svc.bootanim | tr -d '\r')" = stopped ] && adb shell pm path android >/dev/null 2>&1 && break; sleep 3; done; sleep 15; adb shell input keyevent 82
adb shell wm size 720x1600; adb shell wm density 280
adb install -r -g app/build/outputs/apk/release/app-x86_64-release.apk
adb logcat -c
adb shell am start -n $P/.MainActivity >/dev/null; sleep 2; shot 00a-entrada; sleep 1; shot 00b-entrada; sleep 1; shot 00c-entrada; sleep 1; shot 00d-entrada; sleep 14; shot 01-inicio
# ── Recorrido propio de cada app: una línea por pantalla ──
# Fotos de prueba para que la galería no esté vacía (dos iguales para probar la limpieza)
adb shell mkdir -p /sdcard/DCIM/Prueba /sdcard/Download
adb shell screencap -p /sdcard/DCIM/Prueba/captura1.png; adb shell "cp /sdcard/DCIM/Prueba/captura1.png '/sdcard/Download/captura1 (1).png'"
adb shell am broadcast -a android.intent.action.MEDIA_SCANNER_SCAN_FILE -d file:///sdcard/DCIM/Prueba/captura1.png >/dev/null
adb shell am broadcast -a android.intent.action.MEDIA_SCANNER_SCAN_FILE -d "file:///sdcard/Download/captura1%20(1).png" >/dev/null
adb shell content call --method scan_volume --uri content://media --arg external_primary >/dev/null 2>&1
sleep 5
adb shell appops set --uid $P MANAGE_EXTERNAL_STORAGE allow
back; start 12; shot 02-limpio
t "Remi" -1 5; shot 02-fotos
adb shell input tap 90 1130; sleep 6; shot 02b-visor; t "Más" 0 5; shot 02b2-menu; back; back 3; t "Remi" -1 5
arrastrar(){ adb shell input motionevent DOWN $1 $2; y=$2; paso=$(( ($3 - $2) / 8 )); for i in 1 2 3 4 5 6 7 8; do y=$((y + paso)); adb shell input motionevent MOVE $1 $y; done; adb shell input motionevent UP $1 $3; sleep 4; }
arrastrar 360 840 1400; shot 02c-fondo
t "Ver el fondo" 0 4; shot 02c2-boton
arrastrar 200 1150 250; shot 02d-arriba
arrastrar 200 700 1300; shot 02g-lista
t "Remi" -1 4; shot 02e-panel
t "Buscar" 0 4; adb shell input text captura; sleep 4; shot 02f-buscar; back
t "Álbumes"; shot 03-albumes
adb shell input swipe 180 600 180 600 1200; sleep 3; shot 03b-menu-album; back
t "Archivos"; shot 04-archivos
t "Memoria interna"; shot 05-carpetas
t "Limpieza"; shot 06-limpieza
t "Buscar" 0 12; shot 07-repetidos
t "Espacio y basura"; t "Analizar el almacenamiento" 0 15; shot 08-espacio
back; t "Remi" -1 4; t "Ajustes"; shot 09-ajustes
t "Día" 0 5; t "Fotos" 0 8; shot 10-claro
t "Cambiar a noche" 0 6; shot 11-noche; back 4; shot 12-limpio-otra-vez
adb logcat -d -b crash > salida/cierres.txt; adb logcat -d '*:E' | tail -300 > salida/errores.txt
echo "== cierres:"; cat salida/cierres.txt | head -60
