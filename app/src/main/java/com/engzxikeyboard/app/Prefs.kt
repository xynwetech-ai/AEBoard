package com.engzxikeyboard.app

import android.content.Context

data class Clip(val text: String, val time: Long, val pinned: Boolean)

class Prefs(context: Context) {
    private val p = context.getSharedPreferences("aeboard", Context.MODE_PRIVATE)

    var style: Int get() = p.getInt("style", 0); set(v) = put("style", v)
    var keyHeight: Int get() = p.getInt("height", 50); set(v) = put("height", v)
    var radius: Int get() = p.getInt("radius", 12); set(v) = put("radius", v)
    var gap: Int get() = p.getInt("gap", 5); set(v) = put("gap", v)
    var glassAlpha: Int get() = p.getInt("alpha", 70); set(v) = put("alpha", v)
    var layout: Int get() = p.getInt("layout", 0); set(v) = put("layout", v)
    var accent: Int get() = p.getInt("accent", 0); set(v) = put("accent", v)
    var oneHand: Int get() = p.getInt("onehand", 0); set(v) = put("onehand", v)
    var clipExpiryMin: Int get() = p.getInt("expiry", 60); set(v) = put("expiry", v)

    fun flag(key: String, def: Boolean) = p.getBoolean(key, def)
    fun setFlag(key: String, v: Boolean) { p.edit().putBoolean(key, v).apply() }
    private fun put(k: String, v: Int) { p.edit().putInt(k, v).apply() }

    var sound: String
        get() = p.getString("soundName", "off")!!
        set(v) { p.edit().putString("soundName", v).apply() }

    var recentEmoji: List<String>
        get() = p.getString("recent", "")!!.split(" ").filter { it.isNotEmpty() }
        set(v) { p.edit().putString("recent", v.take(8).joinToString(" ")).apply() }

    fun clips(): List<Clip> {
        val now = System.currentTimeMillis()
        val ttl = clipExpiryMin * 60_000L
        return p.getString("clips", "")!!.split('\u001E').mapNotNull { row ->
            val f = row.split('\u001F')
            if (f.size != 3) null else Clip(f[2], f[0].toLongOrNull() ?: 0, f[1] == "1")
        }.filter { it.pinned || ttl == 0L || now - it.time < ttl }
    }

    fun saveClips(list: List<Clip>) {
        val kept = list.sortedByDescending { it.pinned }.take(10)
        p.edit().putString("clips", kept.joinToString("\u001E") {
            "${it.time}\u001F${if (it.pinned) 1 else 0}\u001F${it.text}"
        }).apply()
    }

    fun reset() { p.edit().clear().apply() }
}
