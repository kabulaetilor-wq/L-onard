package com.pythonplus

import android.content.Context
import android.net.Uri
import org.json.JSONObject

/** Accès au plugin « Python Plus Libs » (une autre application qui contient les bibliothèques). */
object PluginLibs {
    private val AUTHORITY: String = BuildConfig.PLUGIN_AUTHORITY

    class Pkg(val name: String, val version: String, val wheels: List<String>, val size: Long, val cat: String)

    fun wheelUri(file: String): Uri = Uri.parse("content://$AUTHORITY/wheel/$file")

    /** Liste des paquets du plugin, ou null si le plugin n'est pas installé. */
    fun index(ctx: Context): List<Pkg>? =
        try {
            ctx.contentResolver.query(Uri.parse("content://$AUTHORITY/index"), null, null, null, null)?.use { c ->
                if (!c.moveToFirst()) return null
                val packages = JSONObject(c.getString(0)).getJSONObject("packages")
                val out = mutableListOf<Pkg>()
                for (name in packages.keys().asSequence().sorted()) {
                    val p = packages.getJSONObject(name)
                    val arr = p.getJSONArray("wheels")
                    val wheels = (0 until arr.length()).map { arr.getString(it) }
                    out.add(Pkg(name, p.optString("version"), wheels, p.optLong("size"), p.optString("cat", "Autres")))
                }
                out
            }
        } catch (e: Exception) {
            null
        }
}
