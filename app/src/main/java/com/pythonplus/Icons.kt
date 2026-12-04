package com.pythonplus

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.unit.dp

// Fichier généré par tools/gen_icons.py : ne pas modifier à la main.
private fun icon(name: String, vararg paths: Pair<Boolean, String>): ImageVector {
    val b = ImageVector.Builder(name, 24.dp, 24.dp, 24f, 24f)
    for ((fill, d) in paths) {
        if (fill) {
            b.addPath(pathData = addPathNodes(d), fill = SolidColor(Color.Black))
        } else {
            b.addPath(
                pathData = addPathNodes(d),
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 1.75f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            )
        }
    }
    return b.build()
}

object Icons {
    val NavCode: ImageVector by lazy { icon("nav_code", false to "M8 7l-5 5 5 5", false to "M16 7l5 5-5 5") }
    val NavFiles: ImageVector by lazy { icon("nav_files", false to "M3 6h7l2 2h9v11H3z") }
    val NavConsole: ImageVector by lazy { icon("nav_console", false to "M4 5h16v14H4z", false to "M8 10l3 2-3 2", false to "M13 15h4") }
    val NavTools: ImageVector by lazy { icon("nav_tools", false to "M4 4h7v7H4z", false to "M13 4h7v7h-7z", false to "M4 13h7v7H4z", false to "M13 13h7v7h-7z") }
    val NavSettings: ImageVector by lazy { icon("nav_settings", false to "M9 12a3 3 0 1 0 6 0a3 3 0 1 0 -6 0", false to "M12 3v3M12 18v3M3 12h3M18 12h3M5.6 5.6l2.1 2.1M16.3 16.3l2.1 2.1M18.4 5.6l-2.1 2.1M7.7 16.3l-2.1 2.1") }
    val Play: ImageVector by lazy { icon("play", true to "M5 3l16 9-16 9z") }
    val Stop: ImageVector by lazy { icon("stop", false to "M8 6h8a2 2 0 0 1 2 2v8a2 2 0 0 1-2 2H8a2 2 0 0 1-2-2V8a2 2 0 0 1 2-2z") }
    val Undo: ImageVector by lazy { icon("undo", false to "M9 14L4 9l5-5", false to "M4 9h10a6 6 0 0 1 0 12h-4") }
    val Redo: ImageVector by lazy { icon("redo", false to "M15 14l5-5-5-5", false to "M20 9H10a6 6 0 0 0 0 12h4") }
    val Search: ImageVector by lazy { icon("search", false to "M5 11a6 6 0 1 0 12 0a6 6 0 1 0 -12 0", false to "M16 16l5 5") }
    val Save: ImageVector by lazy { icon("save", false to "M5 4h11l3 3v13H5z", false to "M8 4v5h7V4", false to "M8 20v-6h8v6") }
    val Import: ImageVector by lazy { icon("import", false to "M12 4v11", false to "M7 10l5 5 5-5", false to "M5 20h14") }
    val Export: ImageVector by lazy { icon("export", false to "M12 15V4", false to "M7 9l5-5 5 5", false to "M5 20h14") }
    val Restart: ImageVector by lazy { icon("restart", false to "M20 12a8 8 0 1 1-2.34-5.66", false to "M20 4v5h-5") }
    val Send: ImageVector by lazy { icon("send", false to "M21 3L3 10l7 3 3 7z", false to "M10 13L21 3") }
    val Add: ImageVector by lazy { icon("add", false to "M12 5v14", false to "M5 12h14") }
    val Back: ImageVector by lazy { icon("back", false to "M20 12H4", false to "M10 6l-6 6 6 6") }
    val Close: ImageVector by lazy { icon("close", false to "M6 6l12 12", false to "M18 6L6 18") }
    val Check: ImageVector by lazy { icon("check", false to "M5 12l5 5 9-10") }
    val ChevronRight: ImageVector by lazy { icon("chevron_right", false to "M9 6l6 6-6 6") }
    val More: ImageVector by lazy { icon("more", true to "M10.4 5a1.6 1.6 0 1 0 3.2 0a1.6 1.6 0 1 0 -3.2 0", true to "M10.4 12a1.6 1.6 0 1 0 3.2 0a1.6 1.6 0 1 0 -3.2 0", true to "M10.4 19a1.6 1.6 0 1 0 3.2 0a1.6 1.6 0 1 0 -3.2 0") }
    val Folder: ImageVector by lazy { icon("folder", false to "M3 6h7l2 2h9v11H3z") }
    val File: ImageVector by lazy { icon("file", false to "M6 3h8l4 4v14H6z", false to "M14 3v4h4") }
    val Copy: ImageVector by lazy { icon("copy", false to "M9 9h11v11H9z", false to "M5 15V4h11") }
    val Duplicate: ImageVector by lazy { icon("duplicate", false to "M8 8h12v12H8z", false to "M4 16V4h12", false to "M14 11v6M11 14h6") }
    val Rename: ImageVector by lazy { icon("rename", false to "M4 20h4L19 9l-4-4L4 16z", false to "M13 7l4 4") }
    val Move: ImageVector by lazy { icon("move", false to "M3 6h7l2 2h9v11H3z", false to "M8 14h8", false to "M13 11l3 3-3 3") }
    val Share: ImageVector by lazy { icon("share", false to "M15 5a3 3 0 1 0 6 0a3 3 0 1 0 -6 0", false to "M3 12a3 3 0 1 0 6 0a3 3 0 1 0 -6 0", false to "M15 19a3 3 0 1 0 6 0a3 3 0 1 0 -6 0", false to "M8.6 10.5l6.8-4", false to "M8.6 13.5l6.8 4") }
    val Delete: ImageVector by lazy { icon("delete", false to "M4 7h16", false to "M9 7V4h6v3", false to "M6 7l1 13h10l1-13", false to "M10 11v6", false to "M14 11v6") }
    val Library: ImageVector by lazy { icon("library", false to "M12 3l8 4v10l-8 4-8-4V7z", false to "M4 7l8 4 8-4", false to "M12 11v10") }
    val Snippet: ImageVector by lazy { icon("snippet", false to "M9 4C6 4 6 6 6 8s0 3-2 4c2 1 2 2 2 4s0 4 3 4", false to "M15 4c3 0 3 2 3 4s0 3 2 4c-2 1-2 2-2 4s0 4-3 4") }
    val Variable: ImageVector by lazy { icon("variable", false to "M7 5H4v14h3", false to "M17 5h3v14h-3", false to "M9 9l6 6", false to "M15 9l-6 6") }
}
