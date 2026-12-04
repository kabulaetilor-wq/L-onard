package com.pythonplus

import android.content.Context
import android.graphics.Typeface
import android.os.Build

/**
 * Polices de Python Plus : Manrope (interface) et JetBrains Mono (code), licence SIL OFL.
 * Les fichiers sont téléchargés à la compilation dans assets/fonts. S'ils manquent,
 * l'application utilise les polices du système sans planter.
 */
object Fonts {
    private var loaded = false
    private var uiRegular: Typeface? = null
    private var uiBold: Typeface? = null
    private var monoFace: Typeface? = null

    private fun load(ctx: Context) {
        if (loaded) return
        loaded = true
        try {
            monoFace = Typeface.createFromAsset(ctx.assets, "fonts/JetBrainsMono-Regular.ttf")
        } catch (e: Exception) {
            monoFace = null
        }
        if (Build.VERSION.SDK_INT >= 26) {
            try {
                uiRegular = Typeface.Builder(ctx.assets, "fonts/Manrope.ttf")
                    .setFontVariationSettings("'wght' 500").build()
                uiBold = Typeface.Builder(ctx.assets, "fonts/Manrope.ttf")
                    .setFontVariationSettings("'wght' 700").build()
            } catch (e: Exception) {
                uiRegular = null
                uiBold = null
            }
        }
    }

    fun ui(ctx: Context, bold: Boolean = false): Typeface {
        load(ctx)
        val face = if (bold) uiBold else uiRegular
        return face ?: if (bold) Typeface.DEFAULT_BOLD else Typeface.DEFAULT
    }

    fun mono(ctx: Context): Typeface {
        load(ctx)
        return monoFace ?: Typeface.MONOSPACE
    }
}
