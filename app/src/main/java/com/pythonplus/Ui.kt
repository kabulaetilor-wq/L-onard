package com.pythonplus

import android.app.Activity
import android.content.Context
import android.content.res.ColorStateList
import android.graphics.Typeface
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.view.Gravity
import android.view.View
import android.widget.Button
import android.widget.EditText
import android.widget.ImageButton
import android.widget.LinearLayout
import android.widget.TextView

fun Context.dp(v: Int): Int = (v * resources.displayMetrics.density).toInt()

fun Context.col(id: Int): Int {
    Theme.ensureLoaded(this)
    return Theme.color(id) ?: getColor(id)
}

fun Activity.applyTheme() {
    Theme.ensureLoaded(this)
    window.setBackgroundDrawable(ColorDrawable(col(R.color.bg)))
    window.statusBarColor = col(R.color.surface)
    window.navigationBarColor = col(R.color.surface)
    var flags = 0
    if (Theme.isLight) {
        flags = View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR
        if (Build.VERSION.SDK_INT >= 26) flags = flags or View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR
    }
    @Suppress("DEPRECATION")
    window.decorView.systemUiVisibility = flags
}

fun Context.rounded(fill: Int, radiusDp: Int, stroke: Int? = null): GradientDrawable =
    GradientDrawable().apply {
        setColor(fill)
        cornerRadius = dp(radiusDp).toFloat()
        if (stroke != null) setStroke(dp(1), stroke)
    }

fun Context.label(text: String, sp: Float, colorRes: Int, bold: Boolean = false, mono: Boolean = false): TextView =
    TextView(this).apply {
        this.text = text
        textSize = sp
        setTextColor(col(colorRes))
        typeface = if (mono) Fonts.mono(this@label) else Fonts.ui(this@label, bold)
    }

fun Context.iconButton(iconRes: Int, desc: String, tint: Int = col(R.color.accent_violet), onClick: () -> Unit): ImageButton =
    ImageButton(this).apply {
        setImageResource(iconRes)
        imageTintList = ColorStateList.valueOf(tint)
        contentDescription = desc
        background = null
        layoutParams = LinearLayout.LayoutParams(dp(44), dp(44))
        setOnClickListener { onClick() }
    }

fun Context.bar(): LinearLayout = LinearLayout(this).apply {
    orientation = LinearLayout.HORIZONTAL
    gravity = Gravity.CENTER_VERTICAL
    setBackgroundColor(col(R.color.surface))
    setPadding(dp(14), 0, dp(8), 0)
    minimumHeight = dp(60)
}

fun Context.divider(): View = View(this).apply {
    setBackgroundColor(col(R.color.border))
    layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(1))
}

fun Context.smallButton(text: String, primary: Boolean): Button = Button(this).apply {
    this.text = text
    isAllCaps = false
    textSize = 14f
    typeface = Fonts.ui(this@smallButton, true)
    setTextColor(col(if (primary) R.color.on_mint else R.color.text))
    background = rounded(col(if (primary) R.color.accent_violet else R.color.border), 10)
    stateListAnimator = null
    minWidth = 0
    minimumWidth = 0
    minHeight = 0
    minimumHeight = 0
    setPadding(dp(14), 0, dp(14), 0)
}

fun Context.field(hint: String): EditText = EditText(this).apply {
    this.hint = hint
    setHintTextColor(col(R.color.text_muted))
    setTextColor(col(R.color.text))
    textSize = 15f
    isSingleLine = true
    typeface = Fonts.ui(this@field)
    background = rounded(col(R.color.surface_alt), 10, col(R.color.border))
    setPadding(dp(12), 0, dp(12), 0)
}
