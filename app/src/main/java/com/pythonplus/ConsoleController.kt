package com.pythonplus

import android.app.Activity
import android.os.Handler
import android.os.Looper
import android.view.View
import android.view.ViewGroup
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.widget.ScrollView
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.chaquo.python.Python
import java.io.File
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.concurrent.thread

/** Onglet Console : session Python interactive (>>>) ou shell Android (sh). */
class ConsoleController(private val act: Activity) {

    var mode by mutableStateOf("python")
        private set

    private val console = ConsoleView(act)
    private var bridge: ConsoleBridge? = null
    private var engineSession: EngineSession? = null
    private var worker: Thread? = null
    private var started = false
    private var shellProc: Process? = null
    private val root = File(act.filesDir, "projets")
    private var shellCwd: File = root

    private val handler = Handler(Looper.getMainLooper())
    private val pending = StringBuilder()
    private val scheduled = AtomicBoolean(false)

    private val nativeView: View by lazy {
        console.onLine = { line -> submit(line) }
        ScrollView(act).apply {
            isFillViewport = true
            addView(console, ViewGroup.LayoutParams(MATCH_PARENT, MATCH_PARENT))
        }
    }

    fun view(): View {
        (nativeView.parent as? ViewGroup)?.removeView(nativeView)
        return nativeView
    }

    fun ensureStarted() {
        if (!started) {
            started = true
            startMode()
        }
    }

    fun setMode(m: String) {
        if (m == mode && started) return
        stopCurrent()
        mode = m
        started = true
        startMode()
    }

    fun restart() {
        stopCurrent()
        startMode()
    }

    fun interrupt() {
        if (mode == "python") {
            val b = bridge ?: return
            if (engineSession != null) {
                restart()
                return
            }
            if (!b.waiting) interruptPython()
        } else {
            shellProc?.destroy()
        }
    }

    // ---------- sessions ----------

    private fun stopCurrent() {
        if (mode == "python") {
            bridge?.cancel()
            engineSession?.stop()
            engineSession = null
            interruptPython()
            bridge = null
        } else {
            shellProc?.destroy()
            shellProc = null
        }
    }

    private fun startMode() {
        synchronized(pending) { pending.setLength(0) }
        console.clear()
        if (mode == "python") startPython() else startShell()
    }

    private fun submit(line: String) {
        if (mode == "python") {
            console.endInput(false)
            console.appendOutput("\n")
            bridge?.submit(line)
        } else {
            shellRun(line)
        }
    }

    // ---------- Python ----------

    private fun startPython() {
        val b = ConsoleBridge(
            onWrite = { s -> buffer(s) },
            onWaiting = {
                act.runOnUiThread {
                    flushNow()
                    console.beginInput()
                }
            }
        )
        bridge = b
        val previous = worker
        val cwd = root.absolutePath
        val engine = EngineManager.selected(act)
        worker = thread {
            try {
                previous?.join()
            } catch (e: InterruptedException) {
                // on continue
            }
            try {
                if (engine != null) {
                    val s = EngineSession(act, engine, "repl", "", cwd, 0, b)
                    engineSession = s
                    s.run()
                } else {
                    PyHost.ensure(act)
                    Python.getInstance().getModule("runner").callAttr("repl", b, cwd)
                }
            } catch (e: Exception) {
                b.write("\nErreur interne : " + (e.message ?: e.toString()) + "\n")
            }
            act.runOnUiThread {
                if (bridge === b) {
                    flushNow()
                    console.endInput()
                    console.appendOutput("\n[Session terminée]\n", act.col(R.color.text_muted))
                }
            }
        }
    }

    private fun interruptPython() {
        thread {
            try {
                Python.getInstance().getModule("runner").callAttr("stop")
            } catch (e: Exception) {
                // Python n'est pas encore démarré.
            }
        }
    }

    // ---------- Shell Android ----------

    private fun startShell() {
        shellCwd = root
        console.appendOutput(
            "Shell Android (sh). Essayez : ls, pwd, cat fichier.py\n",
            act.col(R.color.text_muted)
        )
        shellPrompt()
    }

    private fun shellPrompt() {
        if (console.text.isNotEmpty() && !console.text.endsWith("\n")) console.appendOutput("\n")
        val rel = shellCwd.absolutePath.removePrefix(act.filesDir.absolutePath).trim('/')
        console.appendOutput((if (rel.isEmpty()) "~" else rel) + " $ ")
        console.beginInput()
    }

    private fun shellCd(arg: String) {
        val target = when {
            arg.isEmpty() || arg == "~" -> root
            arg.startsWith("/") -> File(arg)
            else -> File(shellCwd, arg)
        }
        val c = try {
            target.canonicalFile
        } catch (e: Exception) {
            target
        }
        if (c.isDirectory) shellCwd = c else console.appendOutput("cd : dossier introuvable : $arg\n")
    }

    private fun shellRun(raw: String) {
        console.endInput(false)
        console.appendOutput("\n")
        val cmd = raw.trim()
        if (cmd.isEmpty()) {
            shellPrompt()
            return
        }
        if (cmd == "clear") {
            console.clear()
            shellPrompt()
            return
        }
        if (cmd == "cd" || cmd.startsWith("cd ")) {
            shellCd(cmd.removePrefix("cd").trim())
            shellPrompt()
            return
        }
        val dir = shellCwd
        thread {
            try {
                val pb = ProcessBuilder("/system/bin/sh", "-c", cmd)
                    .directory(dir)
                    .redirectErrorStream(true)
                pb.redirectInput(ProcessBuilder.Redirect.from(File("/dev/null")))
                pb.environment()["HOME"] = act.filesDir.absolutePath
                val p = pb.start()
                shellProc = p
                p.inputStream.bufferedReader().use { r ->
                    val buf = CharArray(2048)
                    while (true) {
                        val n = r.read(buf)
                        if (n < 0) break
                        buffer(String(buf, 0, n))
                    }
                }
                p.waitFor()
            } catch (e: Exception) {
                buffer("Erreur : " + (e.message ?: e.toString()) + "\n")
            }
            shellProc = null
            act.runOnUiThread {
                flushNow()
                if (mode == "shell") shellPrompt()
            }
        }
    }

    // ---------- affichage ----------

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
}
