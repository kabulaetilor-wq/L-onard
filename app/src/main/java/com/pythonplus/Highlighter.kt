package com.pythonplus

import android.text.Editable
import android.text.Spanned
import android.text.style.ForegroundColorSpan

object Highlighter {
    private val KEYWORDS = setOf(
        "False", "None", "True", "and", "as", "assert", "async", "await", "break", "class",
        "continue", "def", "del", "elif", "else", "except", "finally", "for", "from", "global",
        "if", "import", "in", "is", "lambda", "nonlocal", "not", "or", "pass", "raise",
        "return", "try", "while", "with", "yield"
    )
    private val BUILTINS = setOf(
        "print", "input", "len", "range", "int", "str", "float", "list", "dict", "set", "tuple",
        "open", "sum", "min", "max", "abs", "sorted", "enumerate", "zip", "map", "type"
    )
    private val TOKEN = Regex(
        """(#[^\n]*)|("(?:[^"\\\n]|\\.)*"|'(?:[^'\\\n]|\\.)*')|(\b\d+(?:\.\d+)?\b)|(\b[A-Za-z_][A-Za-z0-9_]*\b)"""
    )


    fun words(): Set<String> = KEYWORDS + BUILTINS

    fun clear(e: Editable) {
        for (s in e.getSpans(0, e.length, ForegroundColorSpan::class.java)) e.removeSpan(s)
    }

    fun apply(e: Editable) {
        for (s in e.getSpans(0, e.length, ForegroundColorSpan::class.java)) e.removeSpan(s)
        var prev = ""
        for (m in TOKEN.findAll(e)) {
            var color = 0
            if (m.groups[1] != null) {
                color = Theme.comment
            } else if (m.groups[2] != null) {
                color = Theme.string
            } else if (m.groups[3] != null) {
                color = Theme.number
            } else {
                val w = m.value
                color = when {
                    w in KEYWORDS -> Theme.keyword
                    prev == "def" || prev == "class" -> Theme.func
                    w in BUILTINS -> Theme.func
                    else -> 0
                }
                prev = w
            }
            if (color != 0) {
                e.setSpan(
                    ForegroundColorSpan(color),
                    m.range.first,
                    m.range.last + 1,
                    Spanned.SPAN_EXCLUSIVE_EXCLUSIVE
                )
            }
        }
    }
}
