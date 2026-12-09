package com.egreen.biblereader.data

import android.content.Context
import org.json.JSONObject

class Prefs(context: Context) {
    private val sp = context.getSharedPreferences("bible_reader", Context.MODE_PRIVATE)

    fun str(k: String, d: String): String = sp.getString(k, d) ?: d
    fun putStr(k: String, v: String) = sp.edit().putString(k, v).apply()
    fun bool(k: String, d: Boolean): Boolean = sp.getBoolean(k, d)
    fun putBool(k: String, v: Boolean) = sp.edit().putBoolean(k, v).apply()
    fun int(k: String, d: Int): Int = sp.getInt(k, d)
    fun putInt(k: String, v: Int) = sp.edit().putInt(k, v).apply()
    fun float(k: String, d: Float): Float = sp.getFloat(k, d)
    fun putFloat(k: String, v: Float) = sp.edit().putFloat(k, v).apply()

    fun json(k: String): JSONObject =
        runCatching { JSONObject(sp.getString(k, "{}") ?: "{}") }.getOrDefault(JSONObject())

    fun putJson(k: String, o: JSONObject) = sp.edit().putString(k, o.toString()).apply()
}
