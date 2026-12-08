package com.engzxikeyboard.app

import android.content.Context
import android.graphics.*
import android.media.AudioManager
import android.media.SoundPool
import java.io.File

data class Theme(val top: Int, val bottom: Int, val key: Int, val text: Int, val accent: Int, val glass: Boolean = false)

object Themes {
    val names = listOf("Liquid Glass", "Material", "Performance", "iOS", "AMOLED", "Sunset", "Mint")
    private fun c(v: Long) = v.toInt()

    fun get(i: Int, night: Boolean, accent: Int, alpha: Int): Theme {
        val text = if (night) c(0xFFFFFFFF) else c(0xFF141820)
        val key = if (night) c(0xFF38363E) else c(0xFFFFFFFF)
        val glassKey = Color.argb(alpha * 255 / 100 / (if (night) 4 else 1), 255, 255, 255)
        return when (i) {
            0 -> Theme(if (night) c(0xFF141C30) else c(0xFFCDDEF5), if (night) c(0xFF2C1E3E) else c(0xFFE7DAF2), glassKey, text, accent, true)
            3 -> Theme(if (night) c(0xFF2B2B2D) else c(0xFFD1D4DB), if (night) c(0xFF2B2B2D) else c(0xFFD1D4DB), if (night) c(0xFF6B6B6E) else key, text, c(0xFF007AFF))
            4 -> Theme(c(0xFF000000), c(0xFF000000), c(0xFF161618), c(0xFFFFFFFF), accent)
            5 -> Theme(c(0xFF5B2A6E), c(0xFFE0685A), c(0x40FFFFFF), c(0xFFFFFFFF), c(0xFFFF9F45), true)
            6 -> Theme(c(0xFFD8F3E8), c(0xFFB5E3D4), c(0xCCFFFFFF), c(0xFF10352B), c(0xFF0A8F6C), true)
            else -> Theme(if (night) c(0xFF1C1B1F) else c(0xFFECEAF0), if (night) c(0xFF1C1B1F) else c(0xFFECEAF0), key, text, accent)
        }
    }
}

/** Aset opsional: font, wallpaper, dan suara. Semua aman bila filenya tidak ada. */
class Assets(private val context: Context) {
    private fun font(name: String) = try {
        Typeface.createFromAsset(context.assets, "font/$name")
    } catch (e: RuntimeException) { null }

    val emoji = font("emoji.ttf")
    val text = font("text.ttf")
    var wallpaper: Bitmap? = null
        private set
    private var stamp = -1L
    private val pool = SoundPool.Builder().setMaxStreams(4).build()
    private val loaded = HashMap<String, Int>()

    fun reload(sound: String) {
        val file = wallpaperFile(context)
        val now = file.lastModified()
        if (now != stamp) {
            stamp = now
            wallpaper = if (file.exists()) BitmapFactory.decodeFile(file.path) else null
        }
        if (sound != "off" && sound != "system" && sound !in loaded) {
            try {
                context.assets.openFd("sound/$sound").use { loaded[sound] = pool.load(it, 1) }
            } catch (e: java.io.IOException) { }
        }
    }

    fun play(sound: String) {
        val audio = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
        if (sound == "off" || audio.ringerMode != AudioManager.RINGER_MODE_NORMAL) return
        val id = loaded[sound]
        if (id != null) pool.play(id, 0.6f, 0.6f, 1, 0, 1f)
        else audio.playSoundEffect(AudioManager.FX_KEYPRESS_STANDARD, 0.5f)
    }

    companion object {
        fun wallpaperFile(c: Context) = File(c.filesDir, "wallpaper.jpg")
        fun sounds(c: Context) = listOf("off", "system") + c.assets.list("sound").orEmpty()
            .filter { it.endsWith(".ogg") || it.endsWith(".wav") || it.endsWith(".mp3") }
    }
}

/** Ikon garis digambar sendiri, kanvas 24x24. */
object Icons {
    fun draw(canvas: Canvas, code: String, x: Float, y: Float, size: Float, color: Int, filled: Boolean): Boolean {
        val p = Path()
        fun line(vararg v: Float) {
            p.moveTo(v[0], v[1])
            for (i in 2 until v.size step 2) p.lineTo(v[i], v[i + 1])
        }
        when (code) {
            "SHIFT" -> line(12f,3f, 21f,12f, 16f,12f, 16f,20f, 8f,20f, 8f,12f, 3f,12f, 12f,3f)
            "DEL" -> { line(8f,5f, 22f,5f, 22f,19f, 8f,19f, 2f,12f, 8f,5f); line(11f,9f, 17f,15f); line(17f,9f, 11f,15f) }
            "ENTER" -> { line(20f,5f, 20f,13f, 5f,13f); line(10f,8f, 5f,13f, 10f,18f) }
            "EMOJI" -> {
                p.addCircle(12f, 12f, 10f, Path.Direction.CW)
                line(9f,9f, 9f,10f); line(15f,9f, 15f,10f)
                p.addArc(RectF(7f, 7f, 17f, 17f), 30f, 120f)
            }
            "CLIP" -> { p.addRoundRect(RectF(5f, 4f, 19f, 22f), 2f, 2f, Path.Direction.CW); line(9f,2f, 15f,2f, 15f,6f, 9f,6f, 9f,2f) }
            "GLOBE" -> {
                p.addCircle(12f, 12f, 10f, Path.Direction.CW)
                p.addOval(RectF(7f, 2f, 17f, 22f), Path.Direction.CW); line(2f,12f, 22f,12f)
            }
            "SETTINGS" -> {
                line(3f,6f, 21f,6f); line(3f,12f, 21f,12f); line(3f,18f, 21f,18f)
                p.addCircle(9f, 6f, 2f, Path.Direction.CW); p.addCircle(15f, 12f, 2f, Path.Direction.CW)
                p.addCircle(8f, 18f, 2f, Path.Direction.CW)
            }
            else -> return false
        }
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            this.color = color
            style = if (filled) Paint.Style.FILL_AND_STROKE else Paint.Style.STROKE
            strokeWidth = 1.7f
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
        }
        canvas.save()
        canvas.translate(x - size / 2, y - size / 2)
        canvas.scale(size / 24, size / 24)
        canvas.drawPath(p, paint)
        canvas.restore()
        return true
    }
}
