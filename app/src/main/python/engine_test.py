"""Test du moteur Python téléchargé : affiche la version et les modules disponibles."""
import sys

print("Python", sys.version.split()[0], sys.platform, sys.maxsize > 2**32 and "64 bits" or "32 bits")
for name in ("ssl", "sqlite3", "zlib", "bz2", "lzma", "ctypes", "ensurepip"):
    try:
        __import__(name)
        print("  ", name, "ok")
    except Exception as e:  # noqa: BLE001
        print("  ", name, "ABSENT :", e)
