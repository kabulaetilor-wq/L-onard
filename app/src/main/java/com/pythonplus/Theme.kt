package com.pythonplus

import android.content.Context
import android.graphics.Color

/** Thèmes (Nuit, Charbon, Clair) et couleurs d'accent (Menthe, Violet, Corail). */
object Theme {
    private class Pal(
        val bg: String, val surface: String, val alt: String, val border: String,
        val text: String, val muted: String, val danger: String, val console: String,
        val kw: String, val str: String, val com: String, val num: String, val fn: String
    )

    private class Acc(val primary: String, val on: String, val secondary: String)

    private val NUIT = Pal(
        "#10131A", "#171B26", "#1F2433", "#2C3345", "#E8EAF2", "#A3A9BC", "#FF9AA2", "#0B0D12",
        "#FF8FA3", "#9ED0FF", "#8A92A8", "#7CF0C2", "#D9B8FF"
    )
    private val CHARBON = Pal(
        "#121212", "#1B1B1B", "#262626", "#3A3A3A", "#EDEDED", "#A8A8A8", "#FF9AA2", "#000000",
        "#FF8FA3", "#9ED0FF", "#8A92A8", "#7CF0C2", "#D9B8FF"
    )
    private val CLAIR = Pal(
        "#F6F5FB", "#FFFFFF", "#EDEBF5", "#D3D0E2", "#1B1D26", "#5B6070", "#C62F3E", "#FBFAFF",
        "#C2185B", "#0B62A4", "#6B7280", "#0B7F59", "#6B4FD8"
    )

    private fun accent(name: String, light: Boolean): Acc = when (name) {
        "Violet" -> if (light) Acc("#6B4FD8", "#FFFFFF", "#0B7F59") else Acc("#B9A6FF", "#1A1330", "#7CF0C2")
        "Corail" -> if (light) Acc("#D9482F", "#FFFFFF", "#9A5B00") else Acc("#FF9A8B", "#3A0F0A", "#FFD58A")
        else -> if (light) Acc("#0B7F59", "#FFFFFF", "#6B4FD8") else Acc("#7CF0C2", "#06281C", "#C9B8FF")
    }

    private var loaded = false
    private val map = HashMap<Int, Int>()

    var isLight = false
        private set
    var keyword = 0
        private set
    var string = 0
        private set
    var comment = 0
        private set
    var number = 0
        private set
    var func = 0
        private set

    fun ensureLoaded(ctx: Context) {
        if (!loaded) reload(ctx)
    }

    fun reload(ctx: Context) {
        val themeName = Prefs.getStr(ctx, "theme", "Nuit")
        val accentName = Prefs.getStr(ctx, "accent", "Menthe")
        val p = when (themeName) {
            "Charbon" -> CHARBON
            "Clair" -> CLAIR
            else -> NUIT
        }
        isLight = themeName == "Clair"
        val a = accent(accentName, isLight)
        map.clear()
        map[R.color.bg] = Color.parseColor(p.bg)
        map[R.color.surface] = Color.parseColor(p.surface)
        map[R.color.surface_alt] = Color.parseColor(p.alt)
        map[R.color.border] = Color.parseColor(p.border)
        map[R.color.text] = Color.parseColor(p.text)
        map[R.color.text_muted] = Color.parseColor(p.muted)
        map[R.color.danger] = Color.parseColor(p.danger)
        map[R.color.console_bg] = Color.parseColor(p.console)
        map[R.color.accent_mint] = Color.parseColor(a.primary)
        map[R.color.on_mint] = Color.parseColor(a.on)
        map[R.color.accent_violet] = Color.parseColor(a.secondary)
        map[R.color.icon_default] = Color.parseColor(a.secondary)
        keyword = Color.parseColor(p.kw)
        string = Color.parseColor(p.str)
        comment = Color.parseColor(p.com)
        number = Color.parseColor(p.num)
        func = Color.parseColor(p.fn)
        map[R.color.code_keyword] = keyword
        map[R.color.code_string] = string
        map[R.color.code_comment] = comment
        map[R.color.code_number] = number
        map[R.color.code_func] = func
        loaded = true
    }

    fun color(id: Int): Int? = map[id]
}
