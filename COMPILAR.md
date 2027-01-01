# Compilar Denia

## 1. Crear el repositorio (una vez)
1. En GitHub crea un repositorio **público y vacío** `Denia` en la cuenta `InvisibleTing`
   (sin README ni licencia; las actualizaciones automáticas leen `InvisibleTing/Denia`).
2. Avísale a Claude: él sube el código. (Si lo haces tú, sube todo **menos** `denia.jks`, `SECRETOS.txt` y `SIGNING_KEY.txt`.)

## 2. Secretos de firma (una vez)
**Settings → Secrets and variables → Actions → New repository secret**. Crea estos 4 con los valores de `SECRETOS.txt`:

| Secreto | Contenido |
|---|---|
| `SIGNING_KEY` | todo el texto de `SIGNING_KEY.txt` |
| `ALIAS` | `denia` |
| `KEY_STORE_PASSWORD` | la contraseña de `SECRETOS.txt` |
| `KEY_PASSWORD` | la misma contraseña |

La llave **nunca** se regenera: si cambia, Android no deja instalar las versiones nuevas encima. Guarda una copia fuera del repositorio.

## 3. Publicar una versión
Lo hace Claude: sube `VERSION` en `version.properties`, crea `novedades/vX.Y.Z.md`, sube el código a `main`
y, si «Comprobar compilación» sale en verde, sube la etiqueta `vX.Y.Z`. Eso lanza **"Publicar Denia"**,
que crea el Release con los APK (`arm64-v8a`, `armeabi-v7a`, `x86_64` y `universal`).

A mano también funciona: **Actions → "Publicar Denia" → Run workflow**.

Cada subida a `main` ejecuta además **"Comprobar compilación"**. Si sale en rojo, abre el paso en rojo y copia el error.

## 4. Probar sin teléfono (opcional)
**Actions → "Probar en un teléfono virtual" → Run workflow**: abre la app en un emulador y deja capturas en la rama `capturas`.
