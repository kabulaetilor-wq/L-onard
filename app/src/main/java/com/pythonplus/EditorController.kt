package com.pythonplus

import android.content.Context
import android.graphics.Color
import android.os.Handler
import android.os.Looper
import android.text.Editable
import android.text.InputFilter
import android.text.InputType
import android.text.Spanned
import android.text.TextWatcher
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.view.ViewGroup.LayoutParams.WRAP_CONTENT
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.chaquo.python.Python
import kotlin.concurrent.thread

class Issue(val line: Int, val kind: String, val msg: String)

/**
 * Logique de l'éditeur. La zone de saisie du code reste un vrai EditText Android (clavier et
 * sélection fiables) ; tout le reste de l'écran est dessiné en Jetpack Compose.
 */
class EditorController(
    private val ctx: Context,
    private val store: FileStore,
    private val onRun: (String, String) -> Unit
) {
    // ---- état observé par l'interface Compose ----
    val openFiles = mutableStateListOf<String>()

    var current by mutableStateOf("")
        private set
    var issues by mutableStateOf(listOf<Issue>())
        private set
    var issueIdx by mutableStateOf(0)
        private set
    var suggestions by mutableStateOf(listOf<String>())
        private set
    var keyBarOn by mutableStateOf(true)
        private set
    var analysisOn by mutableStateOf(true)
        private set
    var searchOpen by mutableStateOf(false)

    // ---- vues natives ----
    private val editor = EditText(ctx)
    private val numbers = TextView(ctx)
    private val undoStack = ArrayDeque<String>()
    private val redoStack = ArrayDeque<String>()
    private var restoring = false
    private var sugStart = 0
    private var sugPos = 0

    // ---- réglages ----
    private var syntaxOn = true
    private var tabSpaces = true
    private var tabLen = 4
    private var autosaveOn = true
    private var wrapOn = false
    private var autoClose = true
    private var autoIndent = true
    private var completeOn = true
    private var warningsOn = true

    private val handler = Handler(Looper.getMainLooper())
    private val autosave = object : Runnable {
        override fun run() {
            save()
            handler.postDelayed(this, 30_000)
        }
    }
    private val analysisTask = Runnable { runAnalysis() }

    private val nativeView: View by lazy { buildNativeView() }

    init {
        setupEditor()
        restoreSession()
        applySettings()
        load(current)
    }

    /** Vue native de l'éditeur (numéros de ligne + texte), détachée de son ancien parent. */
    fun view(): View {
        (nativeView.parent as? ViewGroup)?.removeView(nativeView)
        return nativeView
    }

    private fun buildNativeView(): View {
        val row = LinearLayout(ctx).apply { orientation = LinearLayout.HORIZONTAL }
        row.addView(numbers, LinearLayout.LayoutParams(ctx.dp(48), WRAP_CONTENT))
        row.addView(editor, LinearLayout.LayoutParams(0, MATCH_PARENT, 1f))
        return ScrollView(ctx).apply {
            isFillViewport = true
            addView(row)
        }
    }

    // ------------------------------------------------------------------ fichiers

    fun save() {
        if (current.isNotEmpty()) store.write(current, editor.text.toString())
    }

    fun run() {
        save()
        onRun(current, editor.text.toString())
    }

    fun insertSnippet(text: String) {
        insert(text)
    }

    fun openFile(name: String) {
        if (!openFiles.contains(name)) openFiles.add(name)
        if (name == current) {
            saveSession()
            return
        }
        switchTo(name)
    }

    /** Appelé par l'écran Fichiers : fichier ou dossier renommé, déplacé (new != null) ou supprimé. */
    fun pathChanged(old: String, new: String?) {
        val prefix = "$old/"
        val updated = mutableListOf<String>()
        var currentLost = false
        for (f in openFiles) {
            if (f == old || f.startsWith(prefix)) {
                if (new != null) updated.add(new + f.substring(old.length))
                else if (f == current) currentLost = true
            } else {
                updated.add(f)
            }
        }
        if (new != null && (current == old || current.startsWith(prefix))) {
            current = new + current.substring(old.length)
        }
        openFiles.clear()
        openFiles.addAll(updated)
        if (openFiles.isEmpty()) openFiles.add(store.createNew())
        if (currentLost || !openFiles.contains(current)) {
            current = openFiles.first()
            load(current)
        } else {
            saveSession()
        }
    }

    fun newFile() {
        save()
        val name = store.createNew()
        openFiles.add(name)
        switchTo(name)
    }

    fun switchTo(name: String) {
        if (name == current) return
        save()
        current = name
        load(name)
    }

    fun closeTab(name: String) {
        if (openFiles.size <= 1) return
        if (name == current) save()
        openFiles.remove(name)
        if (name == current) {
            current = openFiles.first()
            load(current)
        } else {
            saveSession()
        }
    }

    private fun restoreSession() {
        val saved = Prefs.getStr(ctx, "open_files", "").split("\n").filter { it.isNotBlank() && store.exists(it) }
        if (saved.isNotEmpty()) {
            openFiles.addAll(saved)
            val last = Prefs.getStr(ctx, "current_file", "")
            current = if (openFiles.contains(last)) last else openFiles.first()
        } else {
            val all = store.list()
            current = if (all.contains("main.py")) "main.py" else (all.firstOrNull() ?: store.createNew())
            openFiles.add(current)
        }
    }

    private fun saveSession() {
        Prefs.put(ctx, "open_files", openFiles.joinToString("\n"))
        Prefs.put(ctx, "current_file", current)
    }

    private fun load(name: String) {
        restoring = true
        editor.setText(store.read(name))
        restoring = false
        undoStack.clear()
        redoStack.clear()
        if (syntaxOn) Highlighter.apply(editor.text)
        refreshNumbers()
        if (wrapOn) editor.post { refreshNumbers() }
        issues = emptyList()
        scheduleAnalysis()
        updateSuggestions()
        saveSession()
    }

    // ------------------------------------------------------------------ zone de saisie

    private fun setupEditor() {
        editor.apply {
            typeface = Fonts.mono(ctx)
            textSize = 14f
            setTextColor(ctx.col(R.color.text))
            setBackgroundColor(Color.TRANSPARENT)
            gravity = Gravity.TOP or Gravity.START
            inputType = InputType.TYPE_CLASS_TEXT or
                InputType.TYPE_TEXT_FLAG_MULTI_LINE or
                InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS
            setHorizontallyScrolling(true)
            includeFontPadding = false
            setPadding(ctx.dp(4), ctx.dp(8), ctx.dp(12), ctx.dp(8))
            filters = arrayOf(InputFilter { source, start, end, dest, dstart, dend ->
                smartFilter(source, start, end, dest, dstart, dend)
            })
            addTextChangedListener(object : TextWatcher {
                private var before = ""
                override fun beforeTextChanged(s: CharSequence?, st: Int, c: Int, a: Int) {
                    if (!restoring) before = s?.toString() ?: ""
                }
                override fun onTextChanged(s: CharSequence?, st: Int, b: Int, c: Int) {}
                override fun afterTextChanged(e: Editable) {
                    if (!restoring) {
                        undoStack.addLast(before)
                        if (undoStack.size > 200) undoStack.removeFirst()
                        redoStack.clear()
                    }
                    if (syntaxOn) Highlighter.apply(e)
                    refreshNumbers()
                    if (wrapOn) post { refreshNumbers() }
                    post { updateSuggestions() }
                    scheduleAnalysis()
                }
            })
            addOnLayoutChangeListener { _, left, _, right, _, oldLeft, _, oldRight, _ ->
                if (wrapOn && (right - left) != (oldRight - oldLeft)) refreshNumbers()
            }
        }
        numbers.apply {
            typeface = Fonts.mono(ctx)
            textSize = 14f
            setTextColor(ctx.col(R.color.text_muted))
            gravity = Gravity.END
            includeFontPadding = false
            setPadding(0, ctx.dp(8), ctx.dp(10), ctx.dp(8))
        }
    }

    private fun tabText(): String = if (tabSpaces) " ".repeat(tabLen) else "\t"

    private fun smartFilter(
        source: CharSequence, start: Int, end: Int, dest: Spanned, dstart: Int, dend: Int
    ): CharSequence? {
        if (restoring || end - start != 1 || dstart != dend) return null
        val ch = source[start]
        if (ch == '\n') {
            if (!autoIndent) return null
            val s = dest.toString()
            val lineStart = s.lastIndexOf('\n', dstart - 1) + 1
            val before = s.substring(lineStart, dstart)
            val indent = before.takeWhile { it == ' ' || it == '\t' }
            val extra = if (before.trimEnd().endsWith(":")) tabText() else ""
            return "\n" + indent + extra
        }
        if (!autoClose) return null
        val next = if (dstart < dest.length) dest[dstart] else '\u0000'
        val prev = if (dstart > 0) dest[dstart - 1] else '\u0000'
        val closing = when (ch) {
            '(' -> ')'
            '[' -> ']'
            '{' -> '}'
            else -> null
        }
        if ((ch == ')' || ch == ']' || ch == '}') && next == ch) {
            editor.post { editor.setSelection(minOf(dstart + 1, editor.length())) }
            return ""
        }
        if (closing != null) {
            if (next.isLetterOrDigit() || next == '_') return null
            editor.post { editor.setSelection(minOf(dstart + 1, editor.length())) }
            return "" + ch + closing
        }
        if (ch == '"' || ch == '\'') {
            if (next == ch) {
                editor.post { editor.setSelection(minOf(dstart + 1, editor.length())) }
                return ""
            }
            if (prev.isLetterOrDigit() || prev == ch || next.isLetterOrDigit()) return null
            editor.post { editor.setSelection(minOf(dstart + 1, editor.length())) }
            return "" + ch + ch
        }
        return null
    }

    private fun refreshNumbers() {
        val layout = editor.layout
        val text = if (wrapOn && layout != null) {
            val t = editor.text
            val sb = StringBuilder()
            var n = 0
            for (i in 0 until layout.lineCount) {
                val s = layout.getLineStart(i)
                if (s == 0 || t[s - 1] == '\n') {
                    n++
                    sb.append(n)
                }
                if (i < layout.lineCount - 1) sb.append('\n')
            }
            sb.toString()
        } else {
            val n = editor.text.count { it == '\n' } + 1
            (1..n).joinToString("\n")
        }
        if (numbers.text.toString() != text) numbers.text = text
    }

    private fun insert(t: String) {
        val a = maxOf(editor.selectionStart, 0)
        val b = maxOf(editor.selectionEnd, 0)
        val start = minOf(a, b)
        editor.text.replace(start, maxOf(a, b), t)
        editor.setSelection(minOf(start + t.length, editor.length()))
    }

    fun key(label: String) {
        insert(if (label == "Tab") tabText() else label)
    }

    private fun restore(t: String) {
        restoring = true
        editor.setText(t)
        editor.setSelection(t.length)
        restoring = false
        if (syntaxOn) Highlighter.apply(editor.text)
        refreshNumbers()
    }

    fun undo() {
        val prev = undoStack.removeLastOrNull() ?: return
        redoStack.addLast(editor.text.toString())
        restore(prev)
    }

    fun redo() {
        val next = redoStack.removeLastOrNull() ?: return
        undoStack.addLast(editor.text.toString())
        restore(next)
    }

    // ------------------------------------------------------------------ autocomplétion

    private fun updateSuggestions() {
        if (!completeOn) {
            suggestions = emptyList()
            return
        }
        val pos = editor.selectionStart
        if (pos < 0 || editor.selectionEnd != pos) {
            suggestions = emptyList()
            return
        }
        val t = editor.text
        var s = pos
        while (s > 0 && (t[s - 1].isLetterOrDigit() || t[s - 1] == '_')) s--
        val prefix = t.substring(s, pos)
        if (prefix.length < 2 || prefix[0].isDigit()) {
            suggestions = emptyList()
            return
        }
        val inFile = Regex("[A-Za-z_][A-Za-z0-9_]*").findAll(t.toString()).map { it.value }.toSet()
        suggestions = (Highlighter.words() + inFile)
            .filter { it.startsWith(prefix, ignoreCase = true) && it != prefix }
            .sortedWith(compareBy({ it.length }, { it }))
            .take(8)
        sugStart = s
        sugPos = pos
    }

    fun applySuggestion(word: String) {
        if (sugStart > sugPos || sugPos > editor.length()) return
        editor.text.replace(sugStart, sugPos, word)
        editor.setSelection(sugStart + word.length)
    }

    // ------------------------------------------------------------------ analyse du code

    private fun scheduleAnalysis() {
        handler.removeCallbacks(analysisTask)
        if (analysisOn) handler.postDelayed(analysisTask, 800)
    }

    private fun runAnalysis() {
        if (!analysisOn) return
        val code = editor.text.toString()
        val warn = warningsOn
        val name = current
        thread {
            val list = try {
                PyHost.ensure(ctx)
                Python.getInstance().getModule("runner").callAttr("check", code, warn).asList().map { r ->
                    val l = r.asList()
                    Issue(l[0].toInt(), l[1].toString(), l[2].toString())
                }
            } catch (e: Exception) {
                emptyList()
            }
            handler.post {
                if (name == current && code == editor.text.toString()) {
                    issues = list
                        .filter { warningsOn || it.kind == "erreur" }
                        .sortedWith(compareBy({ it.kind != "erreur" }, { it.line }))
                    issueIdx = 0
                }
            }
        }
    }

    fun jumpToIssue() {
        if (issues.isEmpty()) return
        goToLine(issues[issueIdx % issues.size].line)
        issueIdx = (issueIdx + 1) % issues.size
    }

    private fun goToLine(line: Int) {
        val t = editor.text
        var off = 0
        var l = 1
        while (l < line && off < t.length) {
            if (t[off] == '\n') l++
            off++
        }
        editor.requestFocus()
        editor.setSelection(off)
    }

    // ------------------------------------------------------------------ recherche

    fun findNext(q: String) {
        if (q.isEmpty()) return
        val t = editor.text.toString()
        var i = t.indexOf(q, editor.selectionEnd)
        if (i < 0) i = t.indexOf(q)
        if (i >= 0) {
            editor.requestFocus()
            editor.setSelection(i, i + q.length)
        } else {
            Toast.makeText(ctx, "Introuvable", Toast.LENGTH_SHORT).show()
        }
    }

    fun replaceOne(q: String, r: String) {
        val s = editor.selectionStart
        val e = editor.selectionEnd
        if (q.isNotEmpty() && e - s == q.length && editor.text.substring(s, e) == q) {
            editor.text.replace(s, e, r)
        }
        findNext(q)
    }

    fun replaceAll(q: String, r: String) {
        if (q.isEmpty()) return
        editor.setText(editor.text.toString().replace(q, r))
    }

    // ------------------------------------------------------------------ réglages

    fun applySettings() {
        val size = Prefs.getInt(ctx, "font_size", 14).toFloat()
        editor.textSize = size
        numbers.textSize = size
        numbers.visibility = if (Prefs.getBool(ctx, "line_numbers", true)) View.VISIBLE else View.GONE
        keyBarOn = Prefs.getBool(ctx, "key_bar", true)
        syntaxOn = Prefs.getBool(ctx, "syntax", true)
        tabSpaces = Prefs.getBool(ctx, "tab_spaces", true)
        tabLen = Prefs.getInt(ctx, "tab_len", 4)
        autosaveOn = Prefs.getBool(ctx, "autosave", true)
        wrapOn = Prefs.getBool(ctx, "wrap", false)
        autoClose = Prefs.getBool(ctx, "autoclose", true)
        autoIndent = Prefs.getBool(ctx, "autoindent", true)
        completeOn = Prefs.getBool(ctx, "autocomplete", true)
        analysisOn = Prefs.getBool(ctx, "analysis", true)
        warningsOn = Prefs.getBool(ctx, "warnings", true)
        editor.setHorizontallyScrolling(!wrapOn)
        if (syntaxOn) Highlighter.apply(editor.text) else Highlighter.clear(editor.text)
        refreshNumbers()
        if (wrapOn) editor.post { refreshNumbers() }
        updateSuggestions()
        handler.removeCallbacks(autosave)
        if (autosaveOn) handler.postDelayed(autosave, 30_000)
        if (analysisOn) {
            scheduleAnalysis()
        } else {
            handler.removeCallbacks(analysisTask)
            issues = emptyList()
        }
    }
}
