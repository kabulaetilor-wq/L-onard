package com.pythonplus

import android.content.Context
import java.io.File
import java.io.FileOutputStream
import java.io.InputStream
import java.io.OutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

class FileStore(context: Context) {

    class Entry(val name: String, val rel: String, val isDir: Boolean, val modified: Long, val count: Int)

    private val root = File(context.filesDir, "projets").apply { mkdirs() }

    init {
        if (list().isEmpty()) {
            write(
                "main.py",
                "import math\n\ndef aire(r):\n    return math.pi * r ** 2\n\n# Bonjour Python Plus\nprint(\"Aire :\", aire(3))\n"
            )
        }
    }

    private fun file(rel: String): File = if (rel.isEmpty()) root else File(root, rel)

    private fun relOf(f: File): String = f.relativeTo(root).invariantSeparatorsPath

    private fun entry(f: File): Entry = Entry(
        f.name, relOf(f), f.isDirectory, f.lastModified(),
        if (f.isDirectory) (f.listFiles()?.size ?: 0) else 0
    )

    fun validName(n: String): Boolean =
        n.isNotBlank() && '/' !in n && '\\' !in n && n != "." && n != ".."

    /** Tous les fichiers (chemins relatifs, sous-dossiers compris). */
    fun list(): List<String> =
        root.walkTopDown().filter { it.isFile }.map { relOf(it) }.sorted().toList()

    fun entries(dir: String): List<Entry> =
        (file(dir).listFiles() ?: emptyArray()).map { entry(it) }.sortedWith(
            compareBy<Entry>({ !it.isDir }, { if (it.isDir) 0L else -it.modified }, { it.name.lowercase() })
        )

    fun search(q: String): List<Entry> =
        root.walkTopDown()
            .filter { it != root && it.name.contains(q, ignoreCase = true) }
            .map { entry(it) }
            .sortedBy { it.rel }
            .toList()

    fun allDirs(): List<String> =
        listOf("") + root.walkTopDown().filter { it.isDirectory && it != root }.map { relOf(it) }.sorted().toList()

    fun exists(rel: String): Boolean = file(rel).exists()

    fun read(rel: String): String {
        val f = file(rel)
        return if (f.isFile) f.readText() else ""
    }

    fun write(rel: String, text: String) {
        val f = file(rel)
        f.parentFile?.mkdirs()
        f.writeText(text)
    }

    fun createNew(dir: String = ""): String {
        var i = 1
        while (File(file(dir), "sans_titre_$i.py").exists()) i++
        val rel = (if (dir.isEmpty()) "" else "$dir/") + "sans_titre_$i.py"
        write(rel, "")
        return rel
    }

    fun createFolder(dir: String, name: String): String? {
        if (!validName(name)) return null
        val f = File(file(dir), name)
        if (f.exists()) return null
        return if (f.mkdirs()) relOf(f) else null
    }

    fun rename(rel: String, newName: String): String? {
        if (!validName(newName)) return null
        val src = file(rel)
        val dst = File(src.parentFile, newName)
        if (dst.exists()) return null
        return if (src.renameTo(dst)) relOf(dst) else null
    }

    fun move(rel: String, destDir: String): String? {
        val src = file(rel)
        val dst = File(file(destDir), src.name)
        if (dst.exists()) return null
        if (dst.absolutePath.startsWith(src.absolutePath + File.separator)) return null
        return if (src.renameTo(dst)) relOf(dst) else null
    }

    fun duplicate(rel: String): String? {
        val src = file(rel)
        if (!src.isFile) return null
        val dot = src.name.lastIndexOf('.')
        val base = if (dot > 0) src.name.substring(0, dot) else src.name
        val ext = if (dot > 0) src.name.substring(dot) else ""
        var i = 1
        var dst = File(src.parentFile, "${base}_copie$ext")
        while (dst.exists()) {
            i++
            dst = File(src.parentFile, "${base}_copie$i$ext")
        }
        src.copyTo(dst)
        return relOf(dst)
    }

    fun delete(rel: String): Boolean = file(rel).deleteRecursively()

    /** Copie un flux (fichier importé) dans un dossier du projet, sans écraser l'existant. */
    fun importStream(dir: String, name: String, input: InputStream): String {
        val clean = name.replace('/', '_').replace('\\', '_').ifBlank { "importe.py" }
        val dot = clean.lastIndexOf('.')
        val base = if (dot > 0) clean.substring(0, dot) else clean
        val ext = if (dot > 0) clean.substring(dot) else ""
        var i = 1
        var target = File(file(dir), clean)
        while (target.exists()) {
            i++
            target = File(file(dir), "${base}_$i$ext")
        }
        target.parentFile?.mkdirs()
        FileOutputStream(target).use { out -> input.copyTo(out) }
        return relOf(target)
    }

    fun exportTo(rel: String, out: OutputStream) {
        file(rel).inputStream().use { it.copyTo(out) }
    }

    /** Exporte un dossier sous forme d'archive zip. */
    fun exportZip(rel: String, out: OutputStream) {
        val src = file(rel)
        ZipOutputStream(out).use { zip ->
            for (f in src.walkTopDown().filter { it.isFile }) {
                zip.putNextEntry(ZipEntry(f.relativeTo(src).invariantSeparatorsPath))
                f.inputStream().use { it.copyTo(zip) }
                zip.closeEntry()
            }
        }
    }
}
