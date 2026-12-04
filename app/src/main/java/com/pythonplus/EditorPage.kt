package com.pythonplus

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView

@Composable
fun EditorPage(c: EditorController) {
    Column(Modifier.fillMaxSize().background(PP.bg)) {
        TopBar {
            Column(Modifier.weight(1f).padding(start = 8.dp)) {
                T(c.current.substringAfterLast('/'), 16, bold = true, maxLines = 1)
                T("Python " + BuildConfig.PY_EDITION, 12, PP.muted, maxLines = 1)
            }
            IconBtn(Icons.Undo, "Annuler") { c.undo() }
            IconBtn(Icons.Redo, "Rétablir") { c.redo() }
            IconBtn(Icons.Search, "Rechercher") { c.searchOpen = !c.searchOpen }
            Spacer(Modifier.width(4.dp))
            RunButton { c.run() }
        }
        TabsRow(c)
        IssueBanner(c)
        AndroidView(factory = { c.view() }, modifier = Modifier.weight(1f).fillMaxWidth())
        if (c.searchOpen) SearchPanel(c)
        if (c.suggestions.isNotEmpty()) SuggestRow(c)
        if (c.keyBarOn) KeyBar(c)
    }
}

@Composable
private fun TabsRow(c: EditorController) {
    LazyRow(
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        items(c.openFiles.toList()) { n ->
            Chip(n.substringAfterLast('/'), n == c.current, onLong = { c.closeTab(n) }) { c.switchTo(n) }
        }
        item { IconBtn(Icons.Add, "Nouveau fichier", PP.muted) { c.newFile() } }
    }
}

@Composable
private fun IssueBanner(c: EditorController) {
    if (!c.analysisOn || c.issues.isEmpty()) return
    val i = c.issues[c.issueIdx % c.issues.size]
    val isError = i.kind == "erreur"
    Box(
        Modifier.fillMaxWidth().background(PP.surface).clickable { c.jumpToIssue() }
            .padding(horizontal = 14.dp, vertical = 8.dp)
    ) {
        T(
            "${c.issueIdx % c.issues.size + 1}/${c.issues.size}  " +
                (if (isError) "Erreur" else "Avertissement") + " · ligne ${i.line} · ${i.msg}",
            13, if (isError) PP.danger else PP.secondary, maxLines = 2
        )
    }
}

@Composable
private fun SearchPanel(c: EditorController) {
    var q by remember { mutableStateOf("") }
    var r by remember { mutableStateOf("") }
    Column(Modifier.fillMaxWidth().background(PP.surface).padding(12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Field(q, { q = it }, "Rechercher", Modifier.weight(1f))
            Spacer(Modifier.width(6.dp))
            SmallBtn("Suivant", primary = true) { c.findNext(q) }
        }
        Spacer(Modifier.height(6.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Field(r, { r = it }, "Remplacer par", Modifier.weight(1f))
            Spacer(Modifier.width(6.dp))
            SmallBtn("Remplacer") { c.replaceOne(q, r) }
            Spacer(Modifier.width(6.dp))
            SmallBtn("Tout") { c.replaceAll(q, r) }
        }
    }
}

@Composable
private fun SuggestRow(c: EditorController) {
    LazyRow(
        modifier = Modifier.fillMaxWidth().background(PP.surface),
        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        items(c.suggestions) { w ->
            Chip(w, active = false, mono = true) { c.applySuggestion(w) }
        }
    }
}

@Composable
private fun KeyBar(c: EditorController) {
    val shape = RoundedCornerShape(10.dp)
    Row(
        Modifier.fillMaxWidth().background(PP.surface).padding(horizontal = 6.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        for (k in listOf("Tab", ":", "(", ")", "\"", "#")) {
            Box(
                Modifier.weight(1f).height(44.dp).clip(shape).background(PP.alt)
                    .border(1.dp, PP.border, shape).clickable { c.key(k) },
                contentAlignment = Alignment.Center
            ) {
                T(k, 15, mono = true)
            }
        }
    }
}
