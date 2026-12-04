package com.pythonplus

import android.content.Context
import org.json.JSONObject
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.util.zip.ZipInputStream

/**
 * Installe des paquets PURE PYTHON depuis PyPI (fichiers .whl « none-any »).
 * Les paquets natifs (numpy, pandas...) ne peuvent pas être installés à l'exécution
 * avec Chaquopy : ils doivent être ajoutés à la compilation (build.gradle.kts).
 */
class LibraryManager(context: Context) {

    private val ctx = context.applicationContext
    private val dir = File(context.filesDir, "libs").apply { mkdirs() }
    private val meta = File(dir, ".pp").apply { mkdirs() }

    fun installed(): List<String> =
        meta.listFiles()?.map { it.nameWithoutExtension }?.sorted() ?: emptyList()

    fun uninstall(name: String) {
        val m = File(meta, "$name.txt")
        if (m.exists()) {
            m.readLines().filter { it.isNotBlank() }.forEach { File(dir, it).deleteRecursively() }
            m.delete()
        }
    }

    fun install(name: String, log: (String) -> Unit) {
        installRec(name, log, mutableSetOf(), 0)
    }

    /** Installe un paquet (et ses dépendances) à partir des roues du plugin Python Plus Libs. */
    fun installFromPlugin(pkg: PluginLibs.Pkg, log: (String) -> Unit) {
        val tops = linkedSetOf<String>()
        for (file in pkg.wheels) {
            log("Copie de $file…")
            val tmp = File(dir, ".download.whl")
            val input = ctx.contentResolver.openInputStream(PluginLibs.wheelUri(file))
                ?: throw IOException("Plugin inaccessible : $file")
            input.use { src -> FileOutputStream(tmp).use { src.copyTo(it) } }
            tops.addAll(unzip(tmp))
            tmp.delete()
        }
        File(meta, normalize(pkg.name) + ".txt").writeText(tops.joinToString("\n"))
        log("Installé : ${pkg.name} ${pkg.version}")
    }

    private fun normalize(name: String): String =
        name.trim().lowercase().replace(Regex("[-_.]+"), "-")

    private fun installRec(name: String, log: (String) -> Unit, visited: MutableSet<String>, depth: Int) {
        val norm = normalize(name)
        if (!visited.add(norm)) return
        log("Recherche de $norm…")
        val root = JSONObject(httpGet("https://pypi.org/pypi/$norm/json", norm))
        val info = root.getJSONObject("info")
        val files = root.getJSONArray("urls")
        var found: JSONObject? = null
        for (i in 0 until files.length()) {
            val f = files.getJSONObject(i)
            if (f.optString("filename").endsWith("-none-any.whl")) {
                found = f
                break
            }
        }
        val wheel = found ?: throw IOException("$norm : pas de version pure Python. Les paquets natifs se trouvent dans le plugin Python Plus Libs.")
        log("Téléchargement de ${wheel.getString("filename")}…")
        val tmp = File(dir, ".download.whl")
        download(wheel.getString("url"), tmp)
        val tops = unzip(tmp)
        tmp.delete()
        File(meta, "$norm.txt").writeText(tops.joinToString("\n"))
        log("Installé : $norm ${info.optString("version")}")

        val reqs = info.optJSONArray("requires_dist")
        if (reqs != null && depth < 3) {
            for (i in 0 until reqs.length()) {
                val r = reqs.getString(i)
                if (r.contains(';')) continue
                val dep = Regex("^[A-Za-z0-9_.\\-]+").find(r)?.value ?: continue
                try {
                    installRec(dep, log, visited, depth + 1)
                } catch (e: IOException) {
                    log("Dépendance ignorée : $dep (${e.message})")
                }
            }
        }
    }

    private fun httpGet(url: String, label: String): String {
        val c = URL(url).openConnection() as HttpURLConnection
        c.connectTimeout = 15000
        c.readTimeout = 30000
        try {
            if (c.responseCode == 404) throw IOException("Paquet introuvable : $label")
            if (c.responseCode != 200) throw IOException("Erreur réseau ${c.responseCode}")
            return c.inputStream.bufferedReader().use { it.readText() }
        } finally {
            c.disconnect()
        }
    }

    private fun download(url: String, dest: File) {
        val c = URL(url).openConnection() as HttpURLConnection
        c.connectTimeout = 15000
        c.readTimeout = 60000
        try {
            if (c.responseCode != 200) throw IOException("Téléchargement impossible (${c.responseCode})")
            c.inputStream.use { input -> FileOutputStream(dest).use { input.copyTo(it) } }
        } finally {
            c.disconnect()
        }
    }

    private fun unzip(zip: File): List<String> {
        val tops = linkedSetOf<String>()
        val base = dir.canonicalPath + File.separator
        ZipInputStream(FileInputStream(zip)).use { zin ->
            var e = zin.nextEntry
            while (e != null) {
                val out = File(dir, e.name)
                if (!out.canonicalPath.startsWith(base)) throw IOException("Archive invalide")
                tops.add(e.name.substringBefore('/'))
                if (e.isDirectory) {
                    out.mkdirs()
                } else {
                    out.parentFile?.mkdirs()
                    if (out.exists()) {
                        out.setWritable(true)
                        out.delete()
                    }
                    FileOutputStream(out).use { zin.copyTo(it) }
                    if (out.name.endsWith(".so")) out.setReadOnly()
                }
                e = zin.nextEntry
            }
        }
        return tops.toList()
    }
}
