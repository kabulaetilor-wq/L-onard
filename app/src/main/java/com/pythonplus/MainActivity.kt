package com.pythonplus

import android.content.ComponentName
import android.content.Intent
import android.graphics.Rect
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier

class MainActivity : ComponentActivity() {

    private lateinit var store: FileStore
    private lateinit var editor: EditorController
    private lateinit var console: ConsoleController
    private lateinit var tools: ToolsController
    private val files = FilesState()
    private var tab by mutableStateOf(0)
    private var keyboardOpen by mutableStateOf(false)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        applyTheme()
        PP.init(this)

        store = FileStore(this)
        editor = EditorController(this, store) { name, code ->
            if (Prefs.getStr(this, "engine", "plus") == "kivy") {
                runInKivy(name, code)
            } else {
                startActivity(
                    Intent(this, OutputActivity::class.java)
                        .putExtra("name", name)
                        .putExtra("code", code)
                )
            }
        }
        console = ConsoleController(this)
        tools = ToolsController { code ->
            editor.insertSnippet(code)
            tab = 0
        }
        tab = savedInstanceState?.getInt("tab") ?: 0

        setContent { PPTheme { AppContent() } }

        // Cache la barre du bas quand le clavier est ouvert.
        val decor = window.decorView
        decor.viewTreeObserver.addOnGlobalLayoutListener {
            val r = Rect()
            decor.getWindowVisibleDisplayFrame(r)
            keyboardOpen = decor.height - r.bottom > dp(120)
        }
        if (savedInstanceState == null) handleView(intent)
    }

    @Composable
    private fun AppContent() {
        BackHandler(enabled = (tab == 3 && tools.sub != "hub") || (tab == 4 && SettingsNav.page != "hub")) {
            if (tab == 3) tools.back() else SettingsNav.page = "hub"
        }
        LaunchedEffect(tab) { if (tab == 2) console.ensureStarted() }
        Column(Modifier.fillMaxSize().background(PP.bg)) {
            Box(Modifier.weight(1f).fillMaxWidth()) {
                when (tab) {
                    0 -> EditorPage(editor)
                    1 -> FilesPage(files, store, editor) { rel ->
                        editor.openFile(rel)
                        tab = 0
                    }
                    2 -> ConsolePage(console)
                    3 -> ToolsPage(tools)
                    else -> SettingsPage(
                        onEditorChanged = { editor.applySettings() },
                        onThemeChanged = {
                            Theme.reload(this@MainActivity)
                            recreate()
                        }
                    )
                }
            }
            if (!keyboardOpen) BottomNav(tab) { tab = it }
        }
    }

    /** Envoie le script à l'application « Python Plus Kivy » (vrai Kivy, application séparée). */
    private fun runInKivy(name: String, code: String) {
        val i = Intent()
            .setComponent(ComponentName("com.pythonplus.kivy", "org.kivy.android.PythonActivity"))
            .putExtra("name", name)
            .putExtra("code", code)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        try {
            startActivity(i)
        } catch (e: Exception) {
            Toast.makeText(
                this,
                "Application « Python Plus Kivy » introuvable : installez-la d’abord.",
                Toast.LENGTH_LONG
            ).show()
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleView(intent)
    }

    /** Ouvre un fichier .py envoyé par un gestionnaire de fichiers (« Ouvrir avec »). */
    private fun handleView(i: Intent?) {
        if (i?.action != Intent.ACTION_VIEW) return
        val uri = i.data ?: return
        i.action = null
        val rel = importUri(this, store, uri, "") ?: return
        editor.openFile(rel)
        tab = 0
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putInt("tab", tab)
    }

    override fun onPause() {
        super.onPause()
        editor.save()
    }
}
