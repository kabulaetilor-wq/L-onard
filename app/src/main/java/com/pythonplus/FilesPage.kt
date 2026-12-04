package com.pythonplus

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.OpenableColumns
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp

/** Dossier courant et recherche : conservés quand on change d'onglet. */
class FilesState {
    var dir by mutableStateOf("")
    var query by mutableStateOf("")
}

/** Copie un fichier choisi sur le téléphone dans le dossier [dir] du projet. */
fun importUri(ctx: Context, store: FileStore, uri: Uri, dir: String): String? =
    try {
        var name: String? = null
        ctx.contentResolver.query(uri, null, null, null, null)?.use { c ->
            if (c.moveToFirst()) {
                val i = c.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (i >= 0) name = c.getString(i)
            }
        }
        ctx.contentResolver.openInputStream(uri)?.use {
            store.importStream(dir, name ?: uri.lastPathSegment ?: "importe.py", it)
        }
    } catch (e: Exception) {
        null
    }

private fun ago(t: Long): String {
    val days = ((System.currentTimeMillis() - t) / 86_400_000L).toInt()
    return when {
        days <= 0 -> "Modifié aujourd’hui"
        days == 1 -> "Modifié hier"
        else -> "Modifié il y a $days jours"
    }
}

@Composable
fun FilesPage(st: FilesState, store: FileStore, editor: EditorController, onOpen: (String) -> Unit) {
    val ctx = LocalContext.current
    var tick by remember { mutableStateOf(0) }
    val entries = remember(st.dir, st.query, tick) {
        if (st.query.isNotEmpty()) store.search(st.query) else store.entries(st.dir)
    }
    var addMenu by remember { mutableStateOf(false) }
    var actionFor by remember { mutableStateOf<FileStore.Entry?>(null) }
    var prompt by remember { mutableStateOf<PromptSpec?>(null) }
    var confirmFor by remember { mutableStateOf<FileStore.Entry?>(null) }
    var moveFor by remember { mutableStateOf<FileStore.Entry?>(null) }
    var exportFor by remember { mutableStateOf<FileStore.Entry?>(null) }

    fun toast(m: String) = Toast.makeText(ctx, m, Toast.LENGTH_SHORT).show()
    fun prefix(): String = if (st.dir.isEmpty()) "" else st.dir + "/"

    val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris ->
        var done = 0
        var last: String? = null
        for (u in uris) {
            val rel = importUri(ctx, store, u, st.dir)
            if (rel != null) {
                done++
                last = rel
            }
        }
        tick++
        if (uris.isNotEmpty() && done == 0) {
            toast("Import impossible")
        } else if (done == 1 && last != null && last.endsWith(".py")) {
            onOpen(last)
        } else if (done > 0) {
            toast("$done fichier(s) importé(s)")
        }
    }
    val exportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("*/*")) { uri ->
        val e = exportFor
        exportFor = null
        if (e != null && uri != null) {
            try {
                ctx.contentResolver.openOutputStream(uri)?.use { out ->
                    if (e.isDir) store.exportZip(e.rel, out) else store.exportTo(e.rel, out)
                }
                toast("Exporté : " + e.name)
            } catch (ex: Exception) {
                toast("Échec de l’export")
            }
        }
    }

    fun openEntry(e: FileStore.Entry) {
        if (e.isDir) {
            st.query = ""
            st.dir = e.rel
        } else {
            onOpen(e.rel)
        }
    }

    Column(Modifier.fillMaxSize().background(PP.bg)) {
        TopBar {
            T("Projets", 18, bold = true, modifier = Modifier.weight(1f).padding(start = 8.dp))
            IconBtn(Icons.Add, "Nouveau") { addMenu = true }
        }
        Field(
            st.query, { st.query = it }, "Rechercher un fichier",
            Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 12.dp)
        )
        if (st.query.isEmpty()) {
            val crumbs = remember(st.dir) {
                val list = mutableListOf("Mes projets" to "")
                var path = ""
                if (st.dir.isNotEmpty()) {
                    for (part in st.dir.split("/")) {
                        path = if (path.isEmpty()) part else "$path/$part"
                        list.add(part to path)
                    }
                }
                list
            }
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                items(crumbs) { c -> Chip(c.first, c.second == st.dir) { st.dir = c.second } }
            }
        }
        LazyColumn(Modifier.weight(1f).fillMaxWidth()) {
            if (st.query.isNotEmpty()) {
                item { SectionTitle("Résultats") }
                if (entries.isEmpty()) item { Hint("Aucun résultat") }
                items(entries) { e -> EntryRow(e, true, ::openEntry) { actionFor = it } }
            } else {
                val dirs = entries.filter { it.isDir }
                val files = entries.filter { !it.isDir }
                if (dirs.isNotEmpty()) {
                    item { SectionTitle("Dossiers") }
                    items(dirs) { e -> EntryRow(e, false, ::openEntry) { actionFor = it } }
                }
                if (files.isNotEmpty()) {
                    item { SectionTitle("Fichiers") }
                    items(files) { e -> EntryRow(e, false, ::openEntry) { actionFor = it } }
                }
                if (entries.isEmpty()) item { Hint("Dossier vide") }
            }
        }
    }

    if (addMenu) {
        ActionSheet(
            "Nouveau",
            listOf(
                SheetAction(Icons.File, "Nouveau fichier") {
                    prompt = PromptSpec("Nouveau fichier", "nouveau.py") { n ->
                        val name = if (n.contains('.')) n else "$n.py"
                        if (!store.validName(name) || store.exists(prefix() + name)) {
                            toast("Nom invalide ou déjà utilisé")
                        } else {
                            store.write(prefix() + name, "")
                            tick++
                            onOpen(prefix() + name)
                        }
                    }
                },
                SheetAction(Icons.Import, "Importer un fichier") { importLauncher.launch(arrayOf("*/*")) },
                SheetAction(Icons.Folder, "Nouveau dossier") {
                    prompt = PromptSpec("Nouveau dossier", "dossier") { n ->
                        if (store.createFolder(st.dir, n) == null) toast("Nom invalide ou déjà utilisé") else tick++
                    }
                }
            )
        ) { addMenu = false }
    }

    val af = actionFor
    if (af != null) {
        val actions = mutableListOf<SheetAction>()
        actions.add(SheetAction(Icons.Rename, "Renommer") {
            prompt = PromptSpec("Renommer", af.name) { n ->
                editor.save()
                val renamed = store.rename(af.rel, n)
                if (renamed == null) {
                    toast("Nom invalide ou déjà utilisé")
                } else {
                    editor.pathChanged(af.rel, renamed)
                    tick++
                }
            }
        })
        if (!af.isDir) {
            actions.add(SheetAction(Icons.Duplicate, "Dupliquer") {
                editor.save()
                store.duplicate(af.rel)
                tick++
            })
        }
        actions.add(SheetAction(Icons.Move, "Déplacer") { moveFor = af })
        if (!af.isDir) {
            actions.add(SheetAction(Icons.Share, "Partager") {
                editor.save()
                val send = Intent(Intent.ACTION_SEND)
                    .setType("text/plain")
                    .putExtra(Intent.EXTRA_SUBJECT, af.name)
                    .putExtra(Intent.EXTRA_TEXT, store.read(af.rel))
                ctx.startActivity(Intent.createChooser(send, "Partager").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            })
        }
        actions.add(SheetAction(Icons.Export, if (af.isDir) "Exporter en zip" else "Exporter") {
            editor.save()
            exportFor = af
            exportLauncher.launch(if (af.isDir) af.name + ".zip" else af.name)
        })
        actions.add(SheetAction(Icons.Delete, "Supprimer", danger = true) { confirmFor = af })
        ActionSheet(af.name, actions) { actionFor = null }
    }

    val p = prompt
    if (p != null) {
        PromptDialog(
            title = p.title, initial = p.initial,
            onOk = {
                prompt = null
                p.onOk(it)
            },
            onCancel = { prompt = null }
        )
    }

    val cf = confirmFor
    if (cf != null) {
        ConfirmDialog(
            title = "Supprimer « ${cf.name} » ?",
            message = if (cf.isDir) "Le dossier et tout son contenu seront supprimés." else "Cette action est définitive.",
            confirm = "Supprimer", danger = true,
            onConfirm = {
                confirmFor = null
                store.delete(cf.rel)
                editor.pathChanged(cf.rel, null)
                tick++
            },
            onCancel = { confirmFor = null }
        )
    }

    val mf = moveFor
    if (mf != null) {
        val dirs = store.allDirs().filter { d -> !(mf.isDir && (d == mf.rel || d.startsWith(mf.rel + "/"))) }
        ChoiceDialog(
            title = "Déplacer vers",
            labels = dirs.map { if (it.isEmpty()) "Mes projets" else it },
            selected = -1,
            onPick = { i ->
                moveFor = null
                editor.save()
                val moved = store.move(mf.rel, dirs[i])
                if (moved == null) {
                    toast("Déplacement impossible")
                } else {
                    editor.pathChanged(mf.rel, moved)
                    tick++
                }
            },
            onDismiss = { moveFor = null }
        )
    }
}

@Composable
private fun EntryRow(
    e: FileStore.Entry,
    showPath: Boolean,
    onOpen: (FileStore.Entry) -> Unit,
    onActions: (FileStore.Entry) -> Unit
) {
    val sub = when {
        showPath -> {
            val parent = e.rel.substringBeforeLast('/', "")
            if (parent.isEmpty()) "Mes projets" else parent
        }
        e.isDir -> "${e.count} élément" + if (e.count > 1) "s" else ""
        else -> ago(e.modified)
    }
    ListRow(
        title = e.name,
        sub = sub,
        onClick = { onOpen(e) },
        onLong = { onActions(e) },
        leading = {
            Icon(
                if (e.isDir) Icons.Folder else Icons.File, contentDescription = null,
                tint = if (e.isDir) PP.secondary else PP.muted, modifier = Modifier.size(24.dp)
            )
        },
        trailing = { IconBtn(Icons.More, "Actions", PP.muted) { onActions(e) } }
    )
}
