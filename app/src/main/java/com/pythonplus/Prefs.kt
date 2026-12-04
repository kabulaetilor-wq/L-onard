package com.pythonplus

import android.content.Context
import android.content.SharedPreferences

object Prefs {
    fun sp(ctx: Context): SharedPreferences =
        ctx.getSharedPreferences("python_plus", Context.MODE_PRIVATE)

    fun getBool(ctx: Context, key: String, def: Boolean): Boolean = sp(ctx).getBoolean(key, def)
    fun getInt(ctx: Context, key: String, def: Int): Int = sp(ctx).getInt(key, def)
    fun getStr(ctx: Context, key: String, def: String): String = sp(ctx).getString(key, def) ?: def

    fun put(ctx: Context, key: String, v: Any) {
        val e = sp(ctx).edit()
        when (v) {
            is Boolean -> e.putBoolean(key, v)
            is Int -> e.putInt(key, v)
            is String -> e.putString(key, v)
        }
        e.apply()
    }
}
