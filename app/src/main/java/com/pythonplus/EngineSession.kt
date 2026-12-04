package com.pythonplus

import android.content.Context
import org.json.JSONArray
import java.io.BufferedReader
import java.io.BufferedWriter
import java.io.File
import java.io.InputStreamReader
import java.io.OutputStreamWriter
import java.net.InetAddress
import java.net.ServerSocket
import java.net.Socket
import java.util.UUID
import java.util.concurrent.TimeUnit
import kotlin.concurrent.thread

/**
 * Une exécution dans un moteur Python téléchargé. L'application joue le rôle de « l'autre côté » du
 * pont : elle relaie la console, input(), les graphiques et les dialogues vers le [ConsoleBridge].
 * Protocole : lignes JSON sur un socket local (voir engine_main.py).
 */
class EngineSession(
    private val ctx: Context,
    private val version: String,
    private val mode: String,
    private val code: String,
    private val cwd: String,
    private val timeout: Int,
    private val b: ConsoleBridge
) {
    @Volatile
    private var proc: Process? = null

    @Volatile
    private var stopped = false

    fun stop() {
        stopped = true
        b.cancel()
        proc?.destroyForcibly()
    }

    /** Retourne 0 (ok), 1 (erreur), 130 (arrêté) ou 124 (délai dépassé). */
    fun run(): Int {
        val pylib = EngineManager.prepareScripts(ctx)
        File(cwd).mkdirs()
        val codeFile = File(ctx.cacheDir, "run_" + System.nanoTime() + ".py")
        codeFile.writeText(code)
        val token = UUID.randomUUID().toString()
        val server = ServerSocket(0, 1, InetAddress.getByName("127.0.0.1"))
        try {
            val cmd = EngineManager.command(ctx, version) + listOf(
                "-u", "-X", "utf8", File(pylib, "engine_main.py").path,
                server.localPort.toString(), token, mode, codeFile.path, cwd, timeout.toString()
            )
            val pb = ProcessBuilder(cmd).redirectErrorStream(true).directory(File(cwd))
            EngineManager.applyEnv(ctx, version, pb)
            val p = pb.start()
            proc = p
            // Sortie brute du processus : erreurs de démarrage ou plantage du moteur.
            val raw = thread {
                try {
                    p.inputStream.bufferedReader().use { r ->
                        val buf = CharArray(2048)
                        while (true) {
                            val n = r.read(buf)
                            if (n < 0) break
                            b.write(String(buf, 0, n))
                        }
                    }
                } catch (e: Exception) {
                    // processus arrêté
                }
            }
            server.soTimeout = 20_000
            val sock = try {
                server.accept()
            } catch (e: Exception) {
                null
            }
            if (sock == null) {
                p.destroyForcibly()
                raw.join(1500)
                if (!stopped) b.write("\nLe moteur Python n’a pas démarré (voir le message ci-dessus).\n")
                return if (stopped) 130 else 1
            }
            val status = serve(sock, token)
            p.destroyForcibly()
            raw.join(1000)
            return status
        } finally {
            try {
                server.close()
            } catch (e: Exception) {
                // déjà fermé
            }
            codeFile.delete()
            proc?.destroyForcibly()
        }
    }

    private fun serve(sock: Socket, token: String): Int {
        var status = -1
        try {
            val input = BufferedReader(InputStreamReader(sock.getInputStream(), Charsets.UTF_8))
            val output = BufferedWriter(OutputStreamWriter(sock.getOutputStream(), Charsets.UTF_8))
            fun reply(kind: String, value: String) {
                val arr = JSONArray()
                arr.put(kind)
                arr.put(value)
                output.write(arr.toString())
                output.write("\n")
                output.flush()
            }
            while (true) {
                val line = input.readLine() ?: break
                val m = JSONArray(line)
                when (m.getString(0)) {
                    "HELLO" -> if (m.getString(1) != token) return 1
                    "W" -> b.write(m.getString(1))
                    "L" -> reply("I", b.readLine())
                    "G" -> b.gfx(m.getString(1))
                    "P" -> reply("E", b.pollEvent())
                    "D" -> reply("R", b.dialog(m.getString(1), m.getString(2), m.getString(3), m.getString(4)))
                    "IMG" -> b.showImage(m.getString(1))
                    "X" -> {
                        status = m.getInt(1)
                        break
                    }
                }
            }
        } catch (e: Exception) {
            // connexion coupée : le moteur s'est arrêté
        } finally {
            try {
                sock.close()
            } catch (e: Exception) {
                // déjà fermé
            }
        }
        proc?.waitFor(2, TimeUnit.SECONDS)
        return when {
            stopped -> 130
            status >= 0 -> status
            else -> 1
        }
    }
}
