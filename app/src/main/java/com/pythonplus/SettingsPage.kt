package com.pythonplus

import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import kotlin.concurrent.thread

/** Page ouverte dans l'onglet Réglages (conservée si l'activité est recréée). */
object SettingsNav {
    var page by mutableStateOf("hub")
}

@Composable
fun SettingsPage(onEditorChanged: () -> Unit, onThemeChanged: () -> Unit) {
    val ctx = LocalContext.current
    Column(Modifier.fillMaxSize().background(PP.bg)) {
        when (SettingsNav.page) {
            "editor" -> EditorSettings(ctx, onEditorChanged)
            "appearance" -> AppearanceSettings(ctx, onThemeChanged)
            "run" -> RunSettings(ctx)
            "engines" -> EnginesSettings(ctx)
            else -> HubSettings(ctx)
        }
    }
}

@Composable
private fun Header(title: String, back: Boolean) {
    TopBar {
        if (back) IconBtn(Icons.Back, "Retour") { SettingsNav.page = "hub" }
        T(title, 18, bold = true, modifier = Modifier.padding(start = if (back) 4.dp else 8.dp))
    }
}

@Composable
private fun PrefSwitch(ctx: Context, title: String, sub: String, key: String, def: Boolean, after: () -> Unit) {
    var v by remember { mutableStateOf(Prefs.getBool(ctx, key, def)) }
    SwitchRow(title, sub, v) {
        v = it
        Prefs.put(ctx, key, it)
        after()
    }
}

@Composable
private fun PrefChoice(
    ctx: Context, title: String, key: String, def: Int,
    labels: List<String>, values: List<Int>, after: () -> Unit
) {
    var cur by remember { mutableStateOf(Prefs.getInt(ctx, key, def)) }
    var open by remember { mutableStateOf(false) }
    val idx = values.indexOf(cur).let { if (it < 0) 0 else it }
    ListRow(title, labels[idx], onClick = { open = true })
    if (open) {
        ChoiceDialog(
            title = title, labels = labels, selected = idx,
            onPick = { i ->
                cur = values[i]
                Prefs.put(ctx, key, values[i])
                open = false
                after()
            },
            onDismiss = { open = false }
        )
    }
}

@Composable
private fun HubSettings(ctx: Context) {
    var licenses by remember { mutableStateOf(false) }
    val version = try {
        ctx.packageManager.getPackageInfo(ctx.packageName, 0).versionName ?: "1.0"
    } catch (e: Exception) {
        "1.0"
    }
    Header("Réglages", false)
    Column(Modifier.verticalScroll(rememberScrollState())) {
        ListRow("Éditeur", "Taille, tabulation, aide à la saisie, analyse", onClick = { SettingsNav.page = "editor" })
        ListRow("Apparence", "Thème et couleur d’accent", onClick = { SettingsNav.page = "appearance" })
        ListRow("Exécution", "Python et délai maximal", onClick = { SettingsNav.page = "run" })
        SectionTitle("À propos")
        ListRow("Version", version)
        ListRow("Licences open source", onClick = { licenses = true })
    }
    if (licenses) {
        AlertDialog(
            onDismissRequest = { licenses = false },
            containerColor = PP.alt,
            title = { T("Licences open source", 18, bold = true) },
            text = {
                T(
                    "Python Plus utilise :\n\n" +
                        "• Python (licence PSF)\n" +
                        "• Chaquopy, qui embarque Python dans Android (licence MIT)\n" +
                        "• Jetpack Compose et AndroidX (licence Apache 2.0)\n" +
                        "• Polices Manrope et JetBrains Mono (licence SIL OFL 1.1)\n" +
                        "• NumPy, pandas, Matplotlib et pyflakes (licences BSD, PSF et MIT), si inclus\n\n" +
                        "L’interface et le code de Python Plus sont écrits pour cette application.",
                    14, PP.muted
                )
            },
            confirmButton = { TextButton(onClick = { licenses = false }) { T("OK", 14, PP.accent, bold = true) } }
        )
    }
}

@Composable
private fun EditorSettings(ctx: Context, after: () -> Unit) {
    Header("Éditeur", true)
    Column(Modifier.verticalScroll(rememberScrollState())) {
        PrefChoice(ctx, "Taille du code", "font_size", 14, listOf("12 pt", "14 pt", "16 pt", "18 pt", "20 pt"), listOf(12, 14, 16, 18, 20), after)
        PrefSwitch(ctx, "Numéros de ligne", "", "line_numbers", true, after)
        PrefSwitch(ctx, "Coloration syntaxique", "", "syntax", true, after)
        PrefSwitch(ctx, "Barre de touches", "", "key_bar", true, after)
        PrefSwitch(ctx, "Tab insère des espaces", "", "tab_spaces", true, after)
        PrefChoice(ctx, "Longueur de tabulation", "tab_len", 4, listOf("2 espaces", "4 espaces", "8 espaces"), listOf(2, 4, 8), after)
        PrefSwitch(ctx, "Retour à la ligne automatique", "", "wrap", false, after)
        PrefSwitch(ctx, "Fermeture automatique", "Parenthèses et guillemets", "autoclose", true, after)
        PrefSwitch(ctx, "Indentation automatique", "Après Entrée et après « : »", "autoindent", true, after)
        PrefSwitch(ctx, "Autocomplétion", "Suggestions de mots", "autocomplete", true, after)
        PrefSwitch(ctx, "Analyse du code", "Erreurs de syntaxe", "analysis", true, after)
        PrefSwitch(ctx, "Afficher les avertissements", "Noms non définis, imports inutilisés", "warnings", true, after)
        PrefSwitch(ctx, "Enregistrement automatique", "Toutes les 30 secondes", "autosave", true, after)
    }
}

@Composable
private fun Choices(options: List<String>, current: String, onPick: (String) -> Unit) {
    val shape = RoundedCornerShape(12.dp)
    Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp)) {
        for (o in options) {
            val active = o == current
            Box(
                Modifier.weight(1f).padding(horizontal = 4.dp).height(52.dp).clip(shape)
                    .background(PP.surface)
                    .border(2.dp, if (active) PP.accent else PP.border, shape)
                    .clickable { if (!active) onPick(o) },
                contentAlignment = Alignment.Center
            ) {
                T(o, 14, bold = active)
            }
        }
    }
}

@Composable
private fun AppearanceSettings(ctx: Context, onThemeChanged: () -> Unit) {
    Header("Apparence", true)
    Column(Modifier.verticalScroll(rememberScrollState())) {
        SectionTitle("Thème")
        Choices(listOf("Nuit", "Charbon", "Clair"), Prefs.getStr(ctx, "theme", "Nuit")) {
            Prefs.put(ctx, "theme", it)
            onThemeChanged()
        }
        SectionTitle("Couleur d’accent")
        Choices(listOf("Menthe", "Violet", "Corail"), Prefs.getStr(ctx, "accent", "Menthe")) {
            Prefs.put(ctx, "accent", it)
            onThemeChanged()
        }
    }
}

@Composable
private fun RunSettings(ctx: Context) {
    Header("Exécution", true)
    Column(Modifier.verticalScroll(rememberScrollState())) {
        ListRow("Version de Python", BuildConfig.PY_EDITION + (if (BuildConfig.PY_EDITION == "3.13") " (64 bits)" else " (32 et 64 bits)"))
        PrefChoice(
            ctx, "Arrêt automatique", "timeout", 0,
            listOf("Désactivé", "30 secondes", "1 minute", "5 minutes"), listOf(0, 30, 60, 300)
        ) {}
        ListRow("Dossier de travail", "Dossier « projets » de l’application")
        ListRow(
            "Moteurs Python", "Télécharger Python 3.13 ou 3.14 (64 bits)",
            onClick = { SettingsNav.page = "engines" }
        )
        EngineChoice(ctx)
    }
}

/** Moteur d'exécution : Python intégré, moteur téléchargé, ou l'application externe « Python Plus Kivy ». */
@Composable
private fun EngineChoice(ctx: Context) {
    var cur by remember { mutableStateOf(Prefs.getStr(ctx, "engine", "plus")) }
    var open by remember { mutableStateOf(false) }
    val values = listOf("plus") + EngineManager.installed(ctx).map { EngineManager.prefOf(it) } + listOf("kivy")
    val labels = values.map {
        when (it) {
            "plus" -> "Python Plus (intégré, Python " + BuildConfig.PY_EDITION + ")"
            "kivy" -> "Kivy (application Python Plus Kivy)"
            else -> "Python " + EngineManager.versionOf(it) + " (moteur téléchargé)"
        }
    }
    val idx = values.indexOf(cur).let { if (it < 0) 0 else it }
    ListRow("Moteur d’exécution", labels[idx], onClick = { open = true })
    if (open) {
        ChoiceDialog(
            title = "Moteur d’exécution", labels = labels, selected = idx,
            onPick = { i ->
                cur = values[i]
                Prefs.put(ctx, "engine", cur)
                open = false
            },
            onDismiss = { open = false }
        )
    }
}

/** Moteurs Python téléchargeables (CPython compilé pour Android, lancé comme programme séparé). */
@Composable
private fun EnginesSettings(ctx: Context) {
    var repo by remember { mutableStateOf(Prefs.getStr(ctx, "engine_repo", "")) }
    var log by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var tick by remember { mutableStateOf(0) }
    val installed = remember(tick) { EngineManager.installed(ctx) }

    fun say(m: String) {
        log += (if (log.isEmpty()) "" else "\n") + m
    }

    fun task(work: () -> Unit) {
        if (busy) return
        busy = true
        log = ""
        thread {
            try {
                work()
            } catch (e: Exception) {
                say("Échec : " + (e.message ?: e.toString()))
            }
            tick++
            busy = false
        }
    }

    Header("Moteurs Python", true)
    Column(Modifier.verticalScroll(rememberScrollState()).padding(16.dp)) {
        T(
            "Un moteur est un vrai Python (CPython) téléchargé après l'installation de l'application. " +
                "Il se compile dans votre propre dépôt GitHub (projet PythonPlusEngine) et se télécharge " +
                "depuis ses « Releases ».",
            13, PP.muted
        )
        if (!EngineManager.supported()) {
            Spacer(Modifier.height(10.dp))
            T(
                "Ce téléphone est en 32 bits : Python 3.12 et plus n'existent pas pour Android 32 bits. " +
                    "Le Python intégré (3.11) reste disponible.",
                14, PP.danger
            )
        }
        Spacer(Modifier.height(14.dp))
        T("Dépôt GitHub des moteurs", 13, PP.secondary, bold = true)
        Spacer(Modifier.height(6.dp))
        Field(
            repo, { repo = it; Prefs.put(ctx, "engine_repo", it.trim()) },
            "utilisateur/PythonPlusEngine", Modifier.fillMaxWidth(), mono = true
        )
        Spacer(Modifier.height(8.dp))
        for (v in EngineManager.VERSIONS) {
            val ok = installed.contains(v)
            ListRow(
                title = "Python $v",
                sub = if (ok) "Installé · " + EngineManager.sizeMb(ctx, v) + " Mo" else "Non installé",
                trailing = {
                    Row {
                        if (ok) {
                            SmallBtn("Tester", enabled = !busy) { task { say(EngineManager.test(ctx, v)) } }
                            Spacer(Modifier.width(6.dp))
                            SmallBtn("Supprimer", enabled = !busy) {
                                task {
                                    EngineManager.uninstall(ctx, v)
                                    say("Python $v supprimé.")
                                }
                            }
                        } else {
                            SmallBtn("Télécharger", primary = true, enabled = !busy && EngineManager.supported()) {
                                task { EngineManager.install(ctx, repo, v) { say(it) } }
                            }
                        }
                    }
                }
            )
        }
        if (log.isNotEmpty()) {
            Spacer(Modifier.height(12.dp))
            T(log, 12, PP.muted, mono = true)
        }
        Spacer(Modifier.height(12.dp))
        T(
            "Ensuite : Réglages > Exécution > Moteur d’exécution, pour choisir ce moteur. " +
                "Dans Outils > Bibliothèques, les paquets s'installent alors avec pip.",
            13, PP.muted
        )
    }
}
