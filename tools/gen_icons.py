#!/usr/bin/env python3
"""Génère les icônes vectorielles Android (VectorDrawable) de Python Plus.
Aucune image, aucun emoji : tout est dessiné en traits. Lancé par GitHub Actions
avant la compilation. Sortie : app/src/main/res/drawable/ic_*.xml
"""
import os

W = "1.75"  # épaisseur du trait


def circle(cx, cy, r):
    return f"M{cx - r} {cy}a{r} {r} 0 1 0 {2 * r} 0a{r} {r} 0 1 0 -{2 * r} 0"


S, F = "s", "f"  # trait / remplissage
ICONS = {
    # --- barre de navigation ---
    "ic_nav_code": [(S, "M8 7l-5 5 5 5"), (S, "M16 7l5 5-5 5")],
    "ic_nav_files": [(S, "M3 6h7l2 2h9v11H3z")],
    "ic_nav_console": [(S, "M4 5h16v14H4z"), (S, "M8 10l3 2-3 2"), (S, "M13 15h4")],
    "ic_nav_tools": [(S, "M4 4h7v7H4z"), (S, "M13 4h7v7h-7z"), (S, "M4 13h7v7H4z"), (S, "M13 13h7v7h-7z")],
    "ic_nav_settings": [(S, circle(12, 12, 3)),
                        (S, "M12 3v3M12 18v3M3 12h3M18 12h3M5.6 5.6l2.1 2.1M16.3 16.3l2.1 2.1M18.4 5.6l-2.1 2.1M7.7 16.3l-2.1 2.1")],
    # --- éditeur ---
    "ic_play": [(F, "M5 3l16 9-16 9z")],
    "ic_stop": [(S, "M8 6h8a2 2 0 0 1 2 2v8a2 2 0 0 1-2 2H8a2 2 0 0 1-2-2V8a2 2 0 0 1 2-2z")],
    "ic_undo": [(S, "M9 14L4 9l5-5"), (S, "M4 9h10a6 6 0 0 1 0 12h-4")],
    "ic_redo": [(S, "M15 14l5-5-5-5"), (S, "M20 9H10a6 6 0 0 0 0 12h4")],
    "ic_search": [(S, circle(11, 11, 6)), (S, "M16 16l5 5")],
    "ic_save": [(S, "M5 4h11l3 3v13H5z"), (S, "M8 4v5h7V4"), (S, "M8 20v-6h8v6")],
    "ic_import": [(S, "M12 4v11"), (S, "M7 10l5 5 5-5"), (S, "M5 20h14")],
    "ic_export": [(S, "M12 15V4"), (S, "M7 9l5-5 5 5"), (S, "M5 20h14")],
    "ic_restart": [(S, "M20 12a8 8 0 1 1-2.34-5.66"), (S, "M20 4v5h-5")],
    "ic_send": [(S, "M21 3L3 10l7 3 3 7z"), (S, "M10 13L21 3")],
    # --- général ---
    "ic_add": [(S, "M12 5v14"), (S, "M5 12h14")],
    "ic_back": [(S, "M20 12H4"), (S, "M10 6l-6 6 6 6")],
    "ic_close": [(S, "M6 6l12 12"), (S, "M18 6L6 18")],
    "ic_check": [(S, "M5 12l5 5 9-10")],
    "ic_chevron_right": [(S, "M9 6l6 6-6 6")],
    "ic_more": [(F, circle(12, 5, 1.6)), (F, circle(12, 12, 1.6)), (F, circle(12, 19, 1.6))],
    # --- fichiers ---
    "ic_folder": [(S, "M3 6h7l2 2h9v11H3z")],
    "ic_file": [(S, "M6 3h8l4 4v14H6z"), (S, "M14 3v4h4")],
    "ic_copy": [(S, "M9 9h11v11H9z"), (S, "M5 15V4h11")],
    "ic_duplicate": [(S, "M8 8h12v12H8z"), (S, "M4 16V4h12"), (S, "M14 11v6M11 14h6")],
    "ic_rename": [(S, "M4 20h4L19 9l-4-4L4 16z"), (S, "M13 7l4 4")],
    "ic_move": [(S, "M3 6h7l2 2h9v11H3z"), (S, "M8 14h8"), (S, "M13 11l3 3-3 3")],
    "ic_share": [(S, circle(18, 5, 3)), (S, circle(6, 12, 3)), (S, circle(18, 19, 3)),
                 (S, "M8.6 10.5l6.8-4"), (S, "M8.6 13.5l6.8 4")],
    "ic_delete": [(S, "M4 7h16"), (S, "M9 7V4h6v3"), (S, "M6 7l1 13h10l1-13"), (S, "M10 11v6"), (S, "M14 11v6")],
    # --- outils ---
    "ic_library": [(S, "M12 3l8 4v10l-8 4-8-4V7z"), (S, "M4 7l8 4 8-4"), (S, "M12 11v10")],
    "ic_snippet": [(S, "M9 4C6 4 6 6 6 8s0 3-2 4c2 1 2 2 2 4s0 4 3 4"),
                   (S, "M15 4c3 0 3 2 3 4s0 3 2 4c-2 1-2 2-2 4s0 4-3 4")],
    "ic_variable": [(S, "M7 5H4v14h3"), (S, "M17 5h3v14h-3"), (S, "M9 9l6 6"), (S, "M15 9l-6 6")],
}


def xml(paths):
    out = ['<vector xmlns:android="http://schemas.android.com/apk/res/android"',
           '    android:width="24dp"', '    android:height="24dp"',
           '    android:viewportWidth="24"', '    android:viewportHeight="24"',
           '    android:tint="@color/icon_default">']
    for kind, d in paths:
        if kind == S:
            out.append(f'    <path android:pathData="{d}" android:strokeColor="#FF000000" '
                       f'android:strokeWidth="{W}" android:strokeLineCap="round" '
                       f'android:strokeLineJoin="round"/>')
        else:
            out.append(f'    <path android:pathData="{d}" android:fillColor="#FF000000"/>')
    out.append('</vector>')
    return "\n".join(out) + "\n"


def kt_name(n):
    return "".join(part.capitalize() for part in n[3:].split("_"))


def kotlin_icons():
    out = [
        "package com.pythonplus",
        "",
        "import androidx.compose.ui.graphics.Color",
        "import androidx.compose.ui.graphics.SolidColor",
        "import androidx.compose.ui.graphics.StrokeCap",
        "import androidx.compose.ui.graphics.StrokeJoin",
        "import androidx.compose.ui.graphics.vector.ImageVector",
        "import androidx.compose.ui.graphics.vector.addPathNodes",
        "import androidx.compose.ui.unit.dp",
        "",
        "// Fichier généré par tools/gen_icons.py : ne pas modifier à la main.",
        "private fun icon(name: String, vararg paths: Pair<Boolean, String>): ImageVector {",
        "    val b = ImageVector.Builder(name, 24.dp, 24.dp, 24f, 24f)",
        "    for ((fill, d) in paths) {",
        "        if (fill) {",
        "            b.addPath(pathData = addPathNodes(d), fill = SolidColor(Color.Black))",
        "        } else {",
        "            b.addPath(",
        "                pathData = addPathNodes(d),",
        "                stroke = SolidColor(Color.Black),",
        "                strokeLineWidth = 1.75f,",
        "                strokeLineCap = StrokeCap.Round,",
        "                strokeLineJoin = StrokeJoin.Round",
        "            )",
        "        }",
        "    }",
        "    return b.build()",
        "}",
        "",
        "object Icons {",
    ]
    for name, paths in ICONS.items():
        args = ", ".join('%s to "%s"' % ("true" if k == F else "false", d) for k, d in paths)
        out.append('    val %s: ImageVector by lazy { icon("%s", %s) }' % (kt_name(name), name[3:], args))
    out.append("}")
    return "\n".join(out) + "\n"


if __name__ == "__main__":
    here = os.path.dirname(os.path.abspath(__file__))
    dest = os.path.join(here, "..", "app", "src", "main", "res", "drawable")
    os.makedirs(dest, exist_ok=True)
    for name, paths in ICONS.items():
        with open(os.path.join(dest, name + ".xml"), "w", encoding="utf-8") as f:
            f.write(xml(paths))
    kt = os.path.join(here, "..", "app", "src", "main", "java", "com", "pythonplus", "Icons.kt")
    with open(kt, "w", encoding="utf-8") as f:
        f.write(kotlin_icons())
    print(f"{len(ICONS)} icônes générées dans {os.path.normpath(dest)} et Icons.kt")
