package com.pythonplus

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.chaquo.python.Python
import kotlin.concurrent.thread

/** Onglet Outils : un menu qui ouvre Bibliothèques, Extraits de code ou Variables. */
class ToolsController(val onInsert: (String) -> Unit) {
    var sub by mutableStateOf("hub")

    /** Retour système : revient au menu Outils si un sous-écran est ouvert. */
    fun back(): Boolean {
        if (sub == "hub") return false
        sub = "hub"
        return true
    }
}

@Composable
fun ToolsPage(c: ToolsController) {
    when (c.sub) {
        "libs" -> LibrariesPage { c.sub = "hub" }
        "snippets" -> SnippetsPage({ c.sub = "hub" }, c.onInsert)
        "vars" -> VariablesPage { c.sub = "hub" }
        else -> ToolsHub(c)
    }
}

@Composable
private fun ToolCard(title: String, desc: String, onClick: () -> Unit) {
    val shape = RoundedCornerShape(16.dp)
    Column(
        Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp).clip(shape)
            .background(PP.surface).border(1.dp, PP.border, shape).clickable { onClick() }.padding(18.dp)
    ) {
        T(title, 16, bold = true)
        Spacer(Modifier.height(4.dp))
        T(desc, 13, PP.muted)
    }
}

@Composable
private fun ToolsHub(c: ToolsController) {
    Column(Modifier.fillMaxSize().background(PP.bg)) {
        TopBar { T("Outils", 18, bold = true, modifier = Modifier.padding(start = 8.dp)) }
        Spacer(Modifier.height(6.dp))
        ToolCard("Bibliothèques", "Installer des paquets pur Python depuis PyPI ou depuis le plugin Python Plus Libs") {
            c.sub = "libs"
        }
        ToolCard("Extraits de code", "Modèles prêts à insérer dans l’éditeur") { c.sub = "snippets" }
        ToolCard("Variables", "Voir les valeurs du dernier script exécuté") { c.sub = "vars" }
    }
}

@Composable
private fun BackBar(title: String, onBack: () -> Unit, extra: @Composable () -> Unit = {}) {
    TopBar {
        IconBtn(Icons.Back, "Retour", onClick = onBack)
        T(title, 18, bold = true, maxLines = 1, modifier = Modifier.weight(1f).padding(start = 4.dp))
        extra()
    }
}

// ------------------------------------------------------------------ Bibliothèques

@Composable
fun LibrariesPage(onBack: () -> Unit) {
    val ctx = LocalContext.current
    val mgr = remember { LibraryManager(ctx) }
    val engineV = remember { EngineManager.selected(ctx) }
    var name by remember { mutableStateOf("") }
    var log by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var installed by remember { mutableStateOf(mgr.installed()) }
    var plugin by remember { mutableStateOf<List<PluginLibs.Pkg>?>(null) }
    var pluginLoaded by remember { mutableStateOf(false) }
    var removeFor by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(Unit) {
        thread {
            val list = PluginLibs.index(ctx)
            plugin = list
            pluginLoaded = true
        }
    }

    fun doTask(task: () -> Unit, done: String) {
        if (busy) return
        busy = true
        log = ""
        thread {
            var ok = true
            try {
                task()
            } catch (e: Exception) {
                ok = false
                log += (if (log.isEmpty()) "" else "\n") + "Échec : " + (e.message ?: e.toString())
            }
            if (ok && done.isNotEmpty()) log += (if (log.isEmpty()) "" else "\n") + done
            installed = mgr.installed()
            busy = false
        }
    }

    fun say(m: String) {
        log += (if (log.isEmpty()) "" else "\n") + m
    }

    Column(Modifier.fillMaxSize().background(PP.bg)) {
        BackBar("Bibliothèques", onBack)
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(16.dp)) {
            T(
                if (engineV != null) {
                    "Moteur Python $engineV : les paquets s'installent avec pip, depuis PyPI " +
                        "(roues Android quand elles existent, sinon paquets pur Python)."
                } else {
                    "Tapez un nom pour installer un paquet pur Python depuis PyPI, ou pour filtrer la liste du plugin. " +
                        "Les paquets natifs (numpy, scipy, pandas…) " +
                        "viennent du plugin Python Plus Libs, plus bas."
                },
                13, PP.muted
            )
            Spacer(Modifier.height(14.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Field(name, { name = it }, "Nom du paquet, ex. requests", Modifier.weight(1f))
                Spacer(Modifier.width(8.dp))
                SmallBtn("Installer", primary = true, enabled = !busy && name.isNotBlank()) {
                    val n = name.trim()
                    if (engineV != null) {
                        doTask({
                            val code = EngineManager.pip(
                                ctx, engineV,
                                listOf("install", "--only-binary=:all:", "--disable-pip-version-check", n)
                            ) { m -> say(m) }
                            if (code != 0) throw RuntimeException("pip a échoué (code $code)")
                        }, "Terminé.")
                    } else {
                        doTask({ mgr.install(n) { m -> say(m) } }, "Terminé.")
                    }
                }
            }
            if (log.isNotEmpty()) {
                Spacer(Modifier.height(12.dp))
                T(log, 12, PP.muted, mono = true)
            }
            if (engineV == null) SectionTitle("Plugin Python Plus Libs")
            val pl = plugin
            if (engineV != null) {
                // pip gère tout : ni plugin ni liste « installées » (celles-ci concernent le Python intégré)
            } else if (!pluginLoaded) {
                T("Recherche du plugin…", 13, PP.muted)
            } else if (pl == null) {
                T(
                    "Plugin non installé. Installez l’application « Python Plus Libs » " +
                        "(même architecture que Python Plus), puis revenez ici.",
                    14, PP.muted
                )
            } else {
                val q = name.trim().lowercase()
                val shown = pl.filter { q.isEmpty() || it.name.contains(q) }
                if (shown.isEmpty()) T("Aucun paquet du plugin ne correspond à « $name ».", 13, PP.muted)
                for ((cat, group) in shown.groupBy { it.cat }.toList().sortedBy { it.first }) {
                    T(cat, 13, PP.secondary, bold = true, modifier = Modifier.padding(top = 14.dp, bottom = 2.dp))
                    for (p in group) {
                        ListRow(
                            title = p.name,
                            sub = p.version + " · " + (p.size / (1024 * 1024)) + " Mo",
                            trailing = {
                                if (installed.contains(p.name)) {
                                    T("Installé", 13, PP.accent, bold = true)
                                } else {
                                    SmallBtn("Installer", primary = true, enabled = !busy) {
                                        doTask(
                                            { mgr.installFromPlugin(p) { m -> say(m) } },
                                            "Terminé. Essayez : import " + p.name
                                        )
                                    }
                                }
                            }
                        )
                    }
                }
            }
            if (engineV == null) SectionTitle("Installées")
            if (engineV == null && installed.isEmpty()) T("Aucun paquet installé", 14, PP.muted)
            for (n in (if (engineV == null) installed else emptyList())) {
                ListRow(
                    title = n,
                    trailing = { IconBtn(Icons.Delete, "Désinstaller $n", PP.danger) { removeFor = n } }
                )
            }
        }
    }

    val rf = removeFor
    if (rf != null) {
        ConfirmDialog(
            title = "Désinstaller « $rf » ?", message = "", confirm = "Désinstaller", danger = true,
            onConfirm = {
                removeFor = null
                mgr.uninstall(rf)
                installed = mgr.installed()
            },
            onCancel = { removeFor = null }
        )
    }
}

// ------------------------------------------------------------------ Extraits de code

private class Snippet(val category: String, val title: String, val code: String)

private fun lines(vararg l: String) = l.joinToString("\n") + "\n"

private val SNIPPETS = listOf(
    Snippet("Bases", "Boucle for", lines("for i in range(5):", "    print(i)")),
    Snippet("Bases", "Fonction", lines("def ma_fonction(x):", "    return x * 2")),
    Snippet("Bases", "Condition", lines("if x > 0:", "    print(\"positif\")", "else:", "    print(\"négatif ou nul\")")),
    Snippet("Bases", "Liste en compréhension", lines("carres = [n ** 2 for n in range(10)]")),
    Snippet("Bases", "Saisie utilisateur", lines("nom = input(\"Votre nom : \")", "print(\"Bonjour\", nom)")),
    Snippet("Fichiers", "Lire un fichier", lines("with open(\"fichier.txt\", encoding=\"utf-8\") as f:", "    texte = f.read()")),
    Snippet("Fichiers", "Écrire un fichier", lines("with open(\"sortie.txt\", \"w\", encoding=\"utf-8\") as f:", "    f.write(\"Bonjour\\n\")")),
    Snippet(
        "Graphismes", "turtle : un carré",
        lines("import turtle", "", "t = turtle.Turtle()", "t.speed(5)", "for _ in range(4):", "    t.forward(100)", "    t.left(90)", "turtle.done()")
    ),
    Snippet(
        "Graphismes", "pygame : une balle",
        lines(
            "import pygame", "", "pygame.init()", "screen = pygame.display.set_mode((400, 300))",
            "clock = pygame.time.Clock()", "x, vx = 50, 4", "for _ in range(300):",
            "    screen.fill((20, 20, 40))", "    pygame.draw.circle(screen, (255, 120, 0), (x, 150), 20)",
            "    x += vx", "    if x < 20 or x > 380:", "        vx = -vx", "    pygame.display.flip()", "    clock.tick(60)"
        )
    ),
    Snippet(
        "Graphismes", "tkinter : un compteur",
        lines(
            "import tkinter as tk", "", "root = tk.Tk()", "n = tk.IntVar(value=0)",
            "tk.Label(root, textvariable=n, font=(\"Arial\", 32)).pack(pady=10)",
            "tk.Button(root, text=\"+1\", command=lambda: n.set(n.get() + 1)).pack(pady=10)", "root.mainloop()"
        )
    ),
    Snippet("Réseau", "Requête HTTP", lines("import urllib.request", "", "with urllib.request.urlopen(\"https://example.com\") as r:", "    print(r.status)")),
    Snippet("Réseau", "Lire du JSON", lines("import json", "", "data = json.loads('{\"a\": 1}')", "print(data[\"a\"])"))
)

@Composable
fun SnippetsPage(onBack: () -> Unit, onInsert: (String) -> Unit) {
    val categories = listOf("Tous", "Bases", "Fichiers", "Graphismes", "Réseau")
    var selected by remember { mutableStateOf("Tous") }
    Column(Modifier.fillMaxSize().background(PP.bg)) {
        BackBar("Extraits de code", onBack)
        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(categories) { c -> Chip(c, c == selected) { selected = c } }
        }
        val shape = RoundedCornerShape(16.dp)
        LazyColumn(
            Modifier.weight(1f).fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            items(SNIPPETS.filter { selected == "Tous" || it.category == selected }) { s ->
                Column(Modifier.fillMaxWidth().clip(shape).background(PP.surface).border(1.dp, PP.border, shape).padding(16.dp)) {
                    T(s.title, 16, bold = true)
                    T(s.category, 13, PP.muted)
                    Spacer(Modifier.height(8.dp))
                    T(s.code.trimEnd(), 12, PP.codeString, mono = true)
                    Spacer(Modifier.height(10.dp))
                    SmallBtn("Insérer", primary = true) { onInsert(s.code) }
                }
            }
        }
    }
}

// ------------------------------------------------------------------ Variables

@Composable
fun VariablesPage(onBack: () -> Unit) {
    var rows by remember { mutableStateOf<List<Triple<String, String, String>>>(emptyList()) }
    var started by remember { mutableStateOf(Python.isStarted()) }
    var tick by remember { mutableStateOf(0) }

    LaunchedEffect(tick) {
        started = Python.isStarted()
        if (started) {
            thread {
                rows = try {
                    Python.getInstance().getModule("runner").callAttr("variables").asList().map { r ->
                        val l = r.asList()
                        Triple(l[0].toString(), l[1].toString(), l[2].toString())
                    }
                } catch (e: Exception) {
                    emptyList()
                }
            }
        }
    }

    Column(Modifier.fillMaxSize().background(PP.bg)) {
        BackBar("Variables", onBack) { SmallBtn("Actualiser") { tick++ } }
        LazyColumn(Modifier.weight(1f).fillMaxWidth()) {
            if (!started) {
                item { Hint("Lancez un script depuis l’onglet Code pour voir ses variables.") }
            } else if (rows.isEmpty()) {
                item { Hint("Aucune variable : lancez d’abord un script.") }
            }
            items(rows) { r ->
                Column {
                    Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                        T(r.first, 13, mono = true, modifier = Modifier.width(88.dp), maxLines = 1)
                        T(r.second, 12, PP.secondary, mono = true, modifier = Modifier.width(72.dp), maxLines = 1)
                        T(r.third, 13, PP.codeString, mono = true, modifier = Modifier.weight(1f), maxLines = 2)
                    }
                    androidx.compose.material3.HorizontalDivider(color = PP.border)
                }
            }
        }
    }
}
