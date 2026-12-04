package com.pythonplus

import android.content.ClipData
import android.content.ClipboardManager
import android.graphics.BitmapFactory
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.View
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.view.ViewGroup.LayoutParams.WRAP_CONTENT
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.chaquo.python.Python
import java.io.File
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.concurrent.thread

/** Écran de sortie d'un script : console (input() en direct), graphiques, images Matplotlib. */
class OutputActivity : ComponentActivity() {

    private lateinit var console: ConsoleView
    private lateinit var scroll: ScrollView
    private lateinit var container: LinearLayout
    private var bridge: ConsoleBridge? = null
    private var session: EngineSession? = null
    private var gfxView: View? = null
    private var code = ""
    private var running by mutableStateOf(false)
    private var dialog by mutableStateOf<DialogSpec?>(null)

    private val handler = Handler(Looper.getMainLooper())
    private val pending = StringBuilder()
    private val scheduled = AtomicBoolean(false)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        applyTheme()
        PP.init(this)
        val name = intent.getStringExtra("name") ?: "script.py"
        code = intent.getStringExtra("code") ?: ""

        console = ConsoleView(this)
        console.onLine = { line -> submit(line) }
        // La console, puis les graphiques et images éventuels autour d'elle.
        container = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            addView(console, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT))
        }
        scroll = ScrollView(this).apply {
            isFillViewport = true
            addView(container)
        }

        setContent {
            PPTheme {
                Column(Modifier.fillMaxSize().background(PP.consoleBg)) {
                    TopBar {
                        IconBtn(Icons.Back, "Retour") { finish() }
                        T(
                            name.substringAfterLast('/'), 18, bold = true, maxLines = 1,
                            modifier = Modifier.weight(1f).padding(start = 4.dp)
                        )
                        IconBtn(Icons.Copy, "Copier la sortie") { copyOutput() }
                        IconBtn(
                            if (running) Icons.Stop else Icons.Play,
                            if (running) "Arrêter" else "Relancer",
                            if (running) PP.secondary else PP.accent
                        ) { if (running) stopRun() else startRun() }
                    }
                    AndroidView(factory = { scroll }, modifier = Modifier.weight(1f).fillMaxWidth())
                }
                dialog?.let { spec -> BridgeDialog(spec) { dialog = null } }
            }
        }
        startRun()
    }

    override fun onDestroy() {
        super.onDestroy()
        if (running) stopRun()
        handler.removeCallbacksAndMessages(null)
    }

    // ---------- exécution ----------

    private fun startRun() {
        synchronized(pending) { pending.setLength(0) }
        console.clear()
        while (container.childCount > 1) container.removeViewAt(1)
        gfxView?.let { container.removeView(it) }
        gfxView = null
        running = true
        val b = ConsoleBridge(
            onWrite = { s -> buffer(s) },
            onWaiting = {
                runOnUiThread {
                    flushNow()
                    console.beginInput()
                }
            },
            onImage = { path -> runOnUiThread { addImage(path) } },
            onDialog = { kind, title, message, initial, done ->
                runOnUiThread { dialog = DialogSpec(kind, title, message, initial, done) }
            },
            onFirstGfx = { runOnUiThread { showGfx() } }
        )
        bridge = b
        val cwd = File(filesDir, "projets").absolutePath
        thread {
            var status = 1
            try {
                val engine = EngineManager.selected(this)
                if (engine != null) {
                    val s = EngineSession(this, engine, "run", code, cwd, Prefs.getInt(this, "timeout", 0), b)
                    session = s
                    status = s.run()
                } else {
                    PyHost.ensure(this)
                    status = Python.getInstance().getModule("runner")
                        .callAttr("run", code, b, cwd, Prefs.getInt(this, "timeout", 0)).toInt()
                }
            } catch (e: Exception) {
                b.write("\nErreur interne : " + (e.message ?: e.toString()) + "\n")
            }
            runOnUiThread {
                if (bridge === b) {
                    flushNow()
                    finishRun(status)
                }
            }
        }
    }

    private fun stopRun() {
        bridge?.cancel()
        session?.stop()
        thread {
            try {
                Python.getInstance().getModule("runner").callAttr("stop")
            } catch (e: Exception) {
                // Python n'est pas encore démarré : rien à arrêter.
            }
        }
    }

    private fun finishRun(status: Int) {
        running = false
        console.endInput()
        val msg = when (status) {
            0 -> "[Programme terminé]"
            130 -> "[Arrêté]"
            124 -> "[Temps maximal dépassé]"
            else -> "[Terminé avec une erreur]"
        }
        val sep = if (console.text.endsWith("\n") || console.text.isEmpty()) "" else "\n"
        console.appendOutput(sep + msg, col(R.color.text_muted))
    }

    private fun submit(line: String) {
        console.endInput(false)
        console.appendOutput("\n")
        bridge?.submit(line)
    }

    // ---------- graphismes et images ----------

    private fun showGfx() {
        val surface = bridge?.surface ?: return
        if (gfxView != null) return
        val v = GraphicsView(this, surface)
        gfxView = v
        container.addView(v, 0, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT))
        scroll.post { scroll.fullScroll(View.FOCUS_UP) }
    }

    private fun addImage(path: String) {
        val bmp = BitmapFactory.decodeFile(path) ?: return
        val iv = ImageView(this).apply {
            setImageBitmap(bmp)
            adjustViewBounds = true
            scaleType = ImageView.ScaleType.FIT_CENTER
            setPadding(dp(12), dp(8), dp(12), dp(8))
            contentDescription = "Graphique"
        }
        container.addView(iv, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT))
        scroll.post { scroll.fullScroll(View.FOCUS_DOWN) }
    }

    // ---------- affichage de la sortie ----------

    private fun buffer(s: String) {
        synchronized(pending) { pending.append(s) }
        if (scheduled.compareAndSet(false, true)) {
            handler.postDelayed({
                scheduled.set(false)
                flushNow()
            }, 40)
        }
    }

    private fun flushNow() {
        val chunk = synchronized(pending) {
            val t = pending.toString()
            pending.setLength(0)
            t
        }
        if (chunk.isNotEmpty()) console.appendOutput(chunk)
    }

    private fun copyOutput() {
        val cm = getSystemService(CLIPBOARD_SERVICE) as ClipboardManager
        cm.setPrimaryClip(ClipData.newPlainText("sortie", console.text.toString()))
        Toast.makeText(this, "Sortie copiée", Toast.LENGTH_SHORT).show()
    }
}
