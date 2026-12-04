#!/usr/bin/env bash
# Assemble l'archive à partir de l'installation CPython Android.
# Usage : ./assemble.sh <version, ex. 3.13> <dossier cpython>
set -Eeuo pipefail

if [[ $# -ne 2 ]]; then
  echo "Usage : $0 <version> <dossier-cpython>" >&2
  exit 2
fi

VER="$1"
SRC="${2%/}"
HOST="aarch64-linux-android"
PREFIX="$SRC/cross-build/$HOST/prefix"
LIBPY="python$VER"
OUT="out"
ARCHIVE="python-$VER-aarch64.zip"

if [[ ! -d "$PREFIX/lib/$LIBPY" ]]; then
  echo "ERREUR : bibliothèque standard introuvable : $PREFIX/lib/$LIBPY" >&2
  echo "Contenu du préfixe :" >&2
  find "$PREFIX" -maxdepth 3 -print 2>/dev/null | head -200 || true
  exit 1
fi

if [[ ! -d "$PREFIX/bin" ]]; then
  echo "ERREUR : dossier bin absent de $PREFIX" >&2
  exit 1
fi

# python3 peut être un lien symbolique : -f accepte aussi les liens valides.
PYTHON_BIN=""
for candidate in "$PREFIX/bin/python$VER" "$PREFIX/bin/python${VER/./}" "$PREFIX/bin/python3"; do
  if [[ -f "$candidate" ]]; then
    PYTHON_BIN="$candidate"
    break
  fi
done

if [[ -z "$PYTHON_BIN" ]]; then
  echo "ERREUR : aucun exécutable Python trouvé dans $PREFIX/bin" >&2
  ls -la "$PREFIX/bin" || true
  exit 1
fi

echo "Exécutable sélectionné : $PYTHON_BIN"
echo "Préfixe Android : $PREFIX"

rm -rf "$OUT" "$ARCHIVE"
mkdir -p "$OUT/python/bin" "$OUT/python/lib"

# Déréférencer les liens symboliques pour éviter les liens cassés dans le ZIP.
cp -L "$PYTHON_BIN" "$OUT/python/bin/python3"
cp -RL "$PREFIX/lib/." "$OUT/python/lib/"

if [[ -d "$PREFIX/include" ]]; then
  mkdir -p "$OUT/python/include"
  cp -RL "$PREFIX/include/." "$OUT/python/include/"
fi

chmod 755 "$OUT/python/bin/python3"

# Retirer les composants de développement/tests non nécessaires au runtime.
rm -rf \
  "$OUT/python/lib/$LIBPY/test" \
  "$OUT/python/lib/$LIBPY/idlelib" \
  "$OUT/python/lib/$LIBPY/turtledemo" \
  "$OUT/python/lib/$LIBPY/lib2to3" \
  "$OUT/python/lib/$LIBPY/tkinter" \
  "$OUT/python/lib/pkgconfig"

find "$OUT" -type d -name __pycache__ -prune -exec rm -rf {} +
find "$OUT" -type f \( -name '*.a' -o -name '*.pyc' \) -delete

test -x "$OUT/python/bin/python3"
test -d "$OUT/python/lib/$LIBPY"

(cd "$OUT" && zip -qr "../$ARCHIVE" python)

test -s "$ARCHIVE"
echo "Archive créée :"
ls -lh "$ARCHIVE"
echo "Exécutable :"
ls -lh "$OUT/python/bin"
echo "Bibliothèques partagées :"
find "$OUT/python/lib" -maxdepth 1 -type f -name 'libpython*' -print
echo "Contenu de la bibliothèque standard :"
ls "$OUT/python/lib/$LIBPY" | head -20
