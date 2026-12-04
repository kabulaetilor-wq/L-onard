package com.pythonplus

import android.content.Context
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily

/** Couleurs et polices courantes (lues dans [Theme] ; l'activité est recréée si le thème change). */
object PP {
    var bg = Color.Black
    var surface = Color.Black
    var alt = Color.Black
    var border = Color.Gray
    var text = Color.White
    var muted = Color.Gray
    var accent = Color.Green
    var onAccent = Color.Black
    var secondary = Color.Magenta
    var danger = Color.Red
    var consoleBg = Color.Black
    var codeString = Color.Cyan
    var light = false
    var ui: FontFamily = FontFamily.Default
    var uiBold: FontFamily = FontFamily.Default
    var mono: FontFamily = FontFamily.Monospace

    fun init(ctx: Context) {
        Theme.ensureLoaded(ctx)
        fun c(id: Int) = Color(ctx.col(id))
        bg = c(R.color.bg)
        surface = c(R.color.surface)
        alt = c(R.color.surface_alt)
        border = c(R.color.border)
        text = c(R.color.text)
        muted = c(R.color.text_muted)
        accent = c(R.color.accent_mint)
        onAccent = c(R.color.on_mint)
        secondary = c(R.color.accent_violet)
        danger = c(R.color.danger)
        consoleBg = c(R.color.console_bg)
        codeString = c(R.color.code_string)
        light = Theme.isLight
        ui = FontFamily(Fonts.ui(ctx))
        uiBold = FontFamily(Fonts.ui(ctx, true))
        mono = FontFamily(Fonts.mono(ctx))
    }
}

@Composable
fun PPTheme(content: @Composable () -> Unit) {
    val scheme = if (PP.light) {
        lightColorScheme(
            primary = PP.accent, onPrimary = PP.onAccent, secondary = PP.secondary,
            background = PP.bg, onBackground = PP.text, surface = PP.surface, onSurface = PP.text,
            surfaceVariant = PP.alt, onSurfaceVariant = PP.muted, outline = PP.border, error = PP.danger
        )
    } else {
        darkColorScheme(
            primary = PP.accent, onPrimary = PP.onAccent, secondary = PP.secondary,
            background = PP.bg, onBackground = PP.text, surface = PP.surface, onSurface = PP.text,
            surfaceVariant = PP.alt, onSurfaceVariant = PP.muted, outline = PP.border, error = PP.danger
        )
    }
    val base = Typography()
    val f = PP.ui
    val typography = Typography(
        displayLarge = base.displayLarge.copy(fontFamily = f),
        displayMedium = base.displayMedium.copy(fontFamily = f),
        displaySmall = base.displaySmall.copy(fontFamily = f),
        headlineLarge = base.headlineLarge.copy(fontFamily = f),
        headlineMedium = base.headlineMedium.copy(fontFamily = f),
        headlineSmall = base.headlineSmall.copy(fontFamily = f),
        titleLarge = base.titleLarge.copy(fontFamily = f),
        titleMedium = base.titleMedium.copy(fontFamily = f),
        titleSmall = base.titleSmall.copy(fontFamily = f),
        bodyLarge = base.bodyLarge.copy(fontFamily = f),
        bodyMedium = base.bodyMedium.copy(fontFamily = f),
        bodySmall = base.bodySmall.copy(fontFamily = f),
        labelLarge = base.labelLarge.copy(fontFamily = f),
        labelMedium = base.labelMedium.copy(fontFamily = f),
        labelSmall = base.labelSmall.copy(fontFamily = f)
    )
    MaterialTheme(colorScheme = scheme, typography = typography, content = content)
}
