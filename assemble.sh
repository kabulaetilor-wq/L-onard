#!/usr/bin/env bash
# Assemble l'archive du moteur à partir du build CPython Android.
# Usage : ./assemble.sh <version, ex. 3.13> <dossier cpython>
set -euo pipefail
VER="$1"
SRC="$2"
HOST=aarch64-linux-android
PREFIX="$SRC/cross-build/$HOST/prefix"

if [ ! -d "$PREFIX" ]; then
  echo "prefix introuvable : contenu de cross-build :"
  find "$SRC/cross-build" -maxdepth 3 || true
  exit 1
fi

rm -rf out && mkdir -p out/python
cp -a "$PREFIX/lib" out/python/lib
mkdir -p out/python/bin

# 1. Exécutable Python : celui du build, sinon un lanceur compilé avec le NDK.
FOUND=""
if [ -d "$PREFIX/bin" ]; then
  for f in "$PREFIX/bin/python$VER" "$PREFIX/bin/python3"; do
    if [ -f "$f" ] && [ ! -L "$f" ]; then FOUND="$f"; break; fi
  done
fi
if [ -n "$FOUND" ]; then
  cp "$FOUND" out/python/bin/python3
  echo "Exécutable repris du build : $FOUND"
else
  echo "Pas d'exécutable dans le build : compilation du lanceur pprun.c"
  # shellcheck disable=SC1091
  . "$SRC/Android/android-env.sh" "$HOST"
  "$CC" -o out/python/bin/python3 pprun.c \
    -I"$PREFIX/include/python$VER" -L"$PREFIX/lib" -lpython"$VER" -Wl,-rpath,'$ORIGIN/../lib'
fi
chmod +x out/python/bin/python3

# 2. Allègement : tests, outils graphiques et caches inutiles.
LIBPY="out/python/lib/python$VER"
rm -rf "$LIBPY"/test "$LIBPY"/idlelib "$LIBPY"/turtledemo "$LIBPY"/lib2to3 "$LIBPY"/tkinter \
       "$LIBPY"/config-* out/python/lib/pkgconfig
find out -name __pycache__ -type d -prune -exec rm -rf {} +
find out -name '*.a' -delete

# 3. Archive zip (les liens symboliques sont remplacés par des copies).
(cd out && zip -qr "../python-$VER-aarch64.zip" python)
ls -lh "python-$VER-aarch64.zip"
echo "--- contenu de bin et lib ---"
ls out/python/bin
ls out/python/lib | head -20
