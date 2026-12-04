package com.pythonplus

import android.content.Context
import android.graphics.Color
import android.graphics.Typeface
import android.text.InputFilter
import android.text.InputType
import android.text.SpannableString
import android.text.Spanned
import android.text.style.ForegroundColorSpan
import android.view.Gravity
import android.view.inputmethod.InputMethodManager
import android.widget.EditText
import java.util.concurrent.LinkedBlockingQueue

/** Console : le texte déjà affiché est verrouillé, on ne tape qu'après l'invite d'input(). */
class ConsoleView(context: Context) : EditText(context) {
    private var inputStart = 0
    private var accepting = false
    private var bypass = false
    var onLine: ((String) -> Unit)? = null

    init {
        typeface = Fonts.mono(context)
        textSize = 13f
        setTextColor(context.col(R.color.text))
        setBackgroundColor(Color.TRANSPARENT)
        gravity = Gravity.TOP or Gravity.START
        inputType = InputType.TYPE_CLASS_TEXT or
            InputType.TYPE_TEXT_FLAG_MULTI_LINE or
            InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS
        setPadding(context.dp(12), context.dp(10), context.dp(12), context.dp(10))
        showSoftInputOnFocus = false
        filters = arrayOf(InputFilter { source, start, end, dest, dstart, dend ->
            filterEdit(source, start, end, dest, dstart, dend)
        })
    }

    private fun filterEdit(
        source: CharSequence, start: Int, end: Int, dest: Spanned, dstart: Int, dend: Int
    ): CharSequence? {
        if (bypass) return null
        if (!accepting || dstart < inputStart) return dest.subSequence(dstart, dend)
        val typed = source.subSequence(start, end).toString()
        val nl = typed.indexOf('\n')
        if (nl >= 0) {
            val line = dest.subSequence(inputStart, dstart).toString() +
                typed.substring(0, nl) +
                dest.subSequence(dend, dest.length).toString()
            post { onLine?.invoke(line) }
            return ""
        }
        return null
    }

    override fun onSelectionChanged(selStart: Int, selEnd: Int) {
        super.onSelectionChanged(selStart, selEnd)
        if (accepting && selStart == selEnd && selStart < inputStart && inputStart <= length()) {
            setSelection(inputStart)
        }
    }

    fun clear() {
        bypass = true
        editableText.clear()
        bypass = false
        inputStart = 0
        accepting = false
    }

    fun appendOutput(s: String, color: Int? = null) {
        bypass = true
        val e = editableText
        if (e.length > 300_000) e.delete(0, 100_000)
        if (color == null) {
            e.append(s)
        } else {
            val span = SpannableString(s)
            span.setSpan(ForegroundColorSpan(color), 0, s.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
            e.append(span)
        }
        bypass = false
        inputStart = e.length
        setSelection(e.length)
    }

    fun beginInput() {
        accepting = true
        inputStart = length()
        showSoftInputOnFocus = true
        requestFocus()
        setSelection(length())
        val imm = context.getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager
        imm.showSoftInput(this, InputMethodManager.SHOW_IMPLICIT)
    }

    fun endInput(hideKeyboard: Boolean = true) {
        accepting = false
        showSoftInputOnFocus = false
        if (hideKeyboard) {
            val imm = context.getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager
            imm.hideSoftInputFromWindow(windowToken, 0)
        }
    }
}

/** Pont appelé depuis Python : affichage de la sortie et lecture d'input(). */
class ConsoleBridge(
    private val onWrite: (String) -> Unit,
    private val onWaiting: () -> Unit,
    private val onImage: (String) -> Unit = {},
    private val onDialog: (String, String, String, String, (String) -> Unit) -> Unit = { _, _, _, _, done -> done("") },
    onFirstGfx: () -> Unit = {}
) {
    val surface = GfxSurface().also { it.onFirst = onFirstGfx }

    @Volatile
    private var dialogQueue: LinkedBlockingQueue<String>? = null

    private val queue = LinkedBlockingQueue<String>()

    @Volatile
    var waiting = false

    fun write(text: String) {
        onWrite(text)
    }

    fun readLine(): String {
        waiting = true
        onWaiting()
        try {
            return queue.take()
        } finally {
            waiting = false
        }
    }

    fun gfx(cmd: String) {
        surface.apply(cmd)
    }

    fun pollEvent(): String = surface.events.poll() ?: ""

    /** Fenêtre de dialogue (info, yesno, text) : bloque jusqu'à la réponse de l'utilisateur. */
    fun dialog(kind: String, title: String, message: String, initial: String): String {
        val q = LinkedBlockingQueue<String>()
        dialogQueue = q
        onDialog(kind, title, message, initial) { r -> q.put(r) }
        try {
            return q.take()
        } finally {
            dialogQueue = null
        }
    }

    fun showImage(path: String) {
        onImage(path)
    }

    fun submit(line: String) {
        queue.put(line)
    }

    fun cancel() {
        queue.put("__PYTHON_PLUS_STOP__")
        dialogQueue?.put("__PYTHON_PLUS_STOP__")
    }
}
