package com.pythonplus

import android.content.Context
import android.os.Build
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.TimeUnit
import java.util.zip.ZipInputStream
import kotlin.concurrent.thread

/**
 * Moteurs Python téléchargeables : un vrai CPython (3.13, 3.14) compilé pour Android, installé après
 * coup dans le dossier de l'application et lancé comme un processus séparé.
 * Seulement pour les téléphones 64 bits (Python 3.12+ n'existe pas pour Android 32 bits).
 */
object EngineManager {
    val VERSIONS = listOf("3.13", "3.14")
    private const val LINKER = "/system/bin/linker64"

    fun supported(): Boolean = Build.SUPPORTED_ABIS.contains("arm64-v8a")

    fun root(ctx: Context) = File(ctx.filesDir, "engine")
    fun dir(ctx: Context, v: String) = File(root(ctx), "py" + v.replace(".", ""))
    fun python(ctx: Context, v: String) = File(dir(ctx, v), "bin/python3")
    fun isInstalled(ctx: Context, v: String) = python(ctx, v).exists()
    fun installed(ctx: Context): List<String> = VERSIONS.filter { isInstalled(ctx, it) }

    fun versionOf(pref: String): String? = when (pref) {
        "py313" -> "3.13"
        "py314" -> "3.14"
        else -> null
    }

    fun prefOf(v: String) = "py" + v.replace(".", "")

    /** Version du moteur choisi dans les réglages, ou null pour le Python intégré. */
    fun selected(ctx: Context): String? {
        val v = versionOf(Prefs.getStr(ctx, "engine", "plus")) ?: return null
        return if (isInstalled(ctx, v)) v else null
    }

    fun sizeMb(ctx: Context, v: String): Long =
        dir(ctx, v).walkTopDown().filter { it.isFile }.sumOf { it.length() } / (1024 * 1024)

    // ------------------------------------------------------------------ lancement

    /** Commande de base. Android 10+ interdit d'exécuter un fichier du dossier de l'app : on passe par le chargeur système. */
    fun command(ctx: Context, v: String): List<String> {
        val py = python(ctx, v).path
        return if (Prefs.getStr(ctx, "engine_launch", "linker") == "direct") listOf(py) else listOf(LINKER, py)
    }

    fun applyEnv(ctx: Context, v: String, pb: ProcessBuilder) {
        val py = dir(ctx, v)
        val e = pb.environment()
        e["PYTHONHOME"] = py.path
        e["LD_LIBRARY_PATH"] = File(py, "lib").path
        e["HOME"] = ctx.filesDir.path
        e["TMPDIR"] = ctx.cacheDir.path
        e["SSL_CERT_DIR"] = "/system/etc/security/cacerts"
        e["PYTHONIOENCODING"] = "utf-8"
        e["PYTHONUNBUFFERED"] = "1"
    }

    /** Copie les scripts Python de l'application (runner, graphismes...) à côté du moteur. */
    fun prepareScripts(ctx: Context): File {
        val dir = File(root(ctx), "pylib").apply { mkdirs() }
        for (name in ctx.assets.list("") ?: emptyArray()) {
            if (!name.endsWith(".py")) continue
            ctx.assets.open(name).use { input -> FileOutputStream(File(dir, name)).use { input.copyTo(it) } }
        }
        return dir
    }

    // ------------------------------------------------------------------ installation

    fun install(ctx: Context, repo: String, v: String, log: (String) -> Unit) {
        if (!supported()) throw IOException("Ce téléphone n'est pas en 64 bits.")
        val r = repo.trim().removePrefix("https://github.com/").trim('/')
        if (!Regex("[\\w.-]+/[\\w.-]+").matches(r)) {
            throw IOException("Dépôt invalide : écrivez utilisateur/dépôt (celui où le moteur est compilé).")
        }
        val url = "https://github.com/$r/releases/download/engines/python-$v-aarch64.zip"
        val tmp = File(ctx.cacheDir, "engine-$v.zip")
        log("Téléchargement : $url")
        download(url, tmp, log)
        val staging = File(root(ctx), "staging-$v")
        staging.deleteRecursively()
        staging.mkdirs()
        log("Extraction…")
        unzip(tmp, staging)
        tmp.delete()
        if (!File(staging, "bin/python3").exists()) {
            staging.deleteRecursively()
            throw IOException("Archive invalide : bin/python3 introuvable.")
        }
        File(staging, "bin").listFiles()?.forEach { it.setExecutable(true, false) }
        val target = dir(ctx, v)
        target.deleteRecursively()
        if (!staging.renameTo(target)) throw IOException("Installation impossible (espace disque ?).")
        log("Installé : Python $v (" + sizeMb(ctx, v) + " Mo). Touchez « Tester ».")
    }

    fun uninstall(ctx: Context, v: String) {
        dir(ctx, v).deleteRecursively()
    }

    private fun download(url: String, dest: File, log: (String) -> Unit) {
        val c = URL(url).openConnection() as HttpURLConnection
        c.connectTimeout = 20000
        c.readTimeout = 60000
        try {
            if (c.responseCode == 404) {
                throw IOException("Moteur introuvable (404). Compilez-le d'abord dans votre dépôt de moteurs, et vérifiez que le dépôt est public.")
            }
            if (c.responseCode != 200) throw IOException("Erreur réseau ${c.responseCode}")
            var done = 0L
            var next = 10L * 1024 * 1024
            c.inputStream.use { input ->
                FileOutputStream(dest).use { out ->
                    val buf = ByteArray(64 * 1024)
                    while (true) {
                        val n = input.read(buf)
                        if (n < 0) break
                        out.write(buf, 0, n)
                        done += n
                        if (done >= next) {
                            log("… " + done / (1024 * 1024) + " Mo")
                            next += 10L * 1024 * 1024
                        }
                    }
                }
            }
        } finally {
            c.disconnect()
        }
    }

    private fun unzip(zip: File, dest: File) {
        val base = dest.canonicalPath + File.separator
        ZipInputStream(zip.inputStream()).use { zin ->
            var e = zin.nextEntry
            while (e != null) {
                val rel = e.name.removePrefix("python/")
                if (rel.isNotEmpty()) {
                    val out = File(dest, rel)
                    if (!out.canonicalPath.startsWith(base)) throw IOException("Archive invalide")
                    if (e.isDirectory) {
                        out.mkdirs()
                    } else {
                        out.parentFile?.mkdirs()
                        FileOutputStream(out).use { zin.copyTo(it) }
                    }
                }
                e = zin.nextEntry
            }
        }
    }

    // ------------------------------------------------------------------ test et pip

    /** Lance le moteur avec les deux méthodes possibles et retient celle qui marche. */
    fun test(ctx: Context, v: String): String {
        val pylib = prepareScripts(ctx)
        val py = python(ctx, v).path
        val sb = StringBuilder()
        for (mode in listOf("linker", "direct")) {
            val cmd = (if (mode == "linker") listOf(LINKER, py) else listOf(py)) +
                listOf("-u", File(pylib, "engine_test.py").path)
            val out = runCapture(ctx, v, cmd, 30)
            sb.append("[").append(mode).append("]\n").append(out.trim()).append("\n\n")
            if (out.contains("Python $v")) {
                Prefs.put(ctx, "engine_launch", mode)
                sb.append("Moteur opérationnel (méthode : ").append(mode).append(").")
                return sb.toString()
            }
        }
        sb.append("Le moteur ne démarre pas sur ce téléphone. Copiez ce message pour le signaler.")
        return sb.toString()
    }

    private fun runCapture(ctx: Context, v: String, cmd: List<String>, seconds: Long): String =
        try {
            val pb = ProcessBuilder(cmd).redirectErrorStream(true).directory(ctx.filesDir)
            applyEnv(ctx, v, pb)
            val p = pb.start()
            val out = StringBuilder()
            val reader = thread {
                p.inputStream.bufferedReader().use { r ->
                    val buf = CharArray(1024)
                    while (true) {
                        val n = r.read(buf)
                        if (n < 0) break
                        synchronized(out) { out.append(buf, 0, n) }
                    }
                }
            }
            if (!p.waitFor(seconds, TimeUnit.SECONDS)) {
                p.destroyForcibly()
                synchronized(out) { out.append("\n(délai dépassé)") }
            }
            reader.join(1500)
            synchronized(out) { out.toString() }
        } catch (e: Exception) {
            "Erreur : " + (e.message ?: e.toString())
        }

    private fun runStreaming(ctx: Context, v: String, cmd: List<String>, log: (String) -> Unit): Int {
        val pb = ProcessBuilder(cmd).redirectErrorStream(true).directory(ctx.filesDir)
        applyEnv(ctx, v, pb)
        val p = pb.start()
        p.inputStream.bufferedReader().useLines { lines -> lines.forEach { log(it) } }
        return p.waitFor()
    }

    /** pip du moteur (installe les roues Android de PyPI). */
    fun pip(ctx: Context, v: String, args: List<String>, log: (String) -> Unit): Int {
        prepareScripts(ctx)
        val base = command(ctx, v)
        if (runStreaming(ctx, v, base + listOf("-m", "pip", "--version"), {}) != 0) {
            log("Installation de pip…")
            runStreaming(ctx, v, base + listOf("-m", "ensurepip", "--upgrade"), log)
        }
        val key = "pip_upgraded_" + v
        if (!Prefs.getBool(ctx, key, false)) {
            log("Mise à jour de pip (nécessaire pour reconnaître les roues Android)…")
            if (runStreaming(ctx, v, base + listOf("-m", "pip", "install", "--upgrade", "pip"), log) == 0) {
                Prefs.put(ctx, key, true)
            }
        }
        return runStreaming(ctx, v, base + listOf("-m", "pip") + args, log)
    }
}
