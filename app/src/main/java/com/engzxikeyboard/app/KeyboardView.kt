package com.engzxikeyboard.app

import android.content.Context
import android.content.res.Configuration
import android.graphics.*
import android.os.Handler
import android.os.Looper
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.view.View
import kotlin.math.abs

/** Satu View berbasis Canvas: ringan, tanpa blur runtime (Tier 0/1). */
class KeyboardView(context: Context, private val prefs: Prefs) : View(context) {

    interface Listener {
        fun onKey(key: Key)
        fun onCursor(steps: Int)
        fun onDeleteWord()
    }

    private val art = Assets(context)
    var listener: Listener? = null
    var secure = false
    var rows: List<List<Key>> = emptyList()
        set(v) { cancelTouch(); art.reload(prefs.sound); field = v; requestLayout(); invalidate() }
    var strip: List<Key> = emptyList()
        set(v) { field = v; invalidate() }
    var shift = Shift.OFF
        set(v) { field = v; invalidate() }

    private val d = resources.displayMetrics.density
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val boxes = mutableListOf<Pair<RectF, Key>>()
    private val handler = Handler(Looper.getMainLooper())

    private var pressed: Pair<RectF, Key>? = null
    private var pointer = -1
    private var startX = 0f
    private var consumed = false
    private var repeats = 0

    private val longPress = Runnable {
        val key = pressed?.second ?: return@Runnable
        val alt = key.alt ?: return@Runnable
        consumed = true
        buzz()
        listener?.onKey(Key(alt))
    }
    private val repeatDelete: Runnable = object : Runnable {
        override fun run() {
            val key = pressed?.second ?: return
            consumed = true
            if (++repeats > 15) listener?.onDeleteWord() else listener?.onKey(key)
            handler.postDelayed(this, if (repeats > 15) 180L else 55L)
        }
    }

    private val stripHeight get() = 42 * d
    private val rowHeight: Float get() {
        val landscape = resources.configuration.orientation == Configuration.ORIENTATION_LANDSCAPE
        return (if (landscape) prefs.keyHeight * 0.72f else prefs.keyHeight.toFloat()) * d
    }

    override fun onMeasure(w: Int, h: Int) {
        // Tinggi tetap minimal 4 baris agar panel tidak melompat.
        val total = stripHeight + rowHeight * maxOf(rows.size, 4) + 8 * d
        setMeasuredDimension(MeasureSpec.getSize(w), total.toInt())
    }

    private fun dark(): Boolean = (resources.configuration.uiMode and
        Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES

    private fun layoutBoxes() {
        boxes.clear()
        val usable = if (prefs.oneHand == 0) width.toFloat() else width * 0.82f
        val left = if (prefs.oneHand == 2) width - usable else 0f
        fun row(keys: List<Key>, top: Float, height: Float, units: Float) {
            val unit = usable / units
            var x = left + (usable - keys.sumOf { it.weight.toDouble() }.toFloat() * unit) / 2
            for (k in keys) {
                boxes += RectF(x, top, x + k.weight * unit, top + height) to k
                x += k.weight * unit
            }
        }
        fun total(keys: List<Key>) = keys.sumOf { it.weight.toDouble() }.toFloat()
        if (strip.isNotEmpty()) row(strip, 0f, stripHeight, total(strip))
        rows.forEachIndexed { i, r ->
            // Baris "asdf" diberi margin seperti keyboard pada umumnya.
            val units = if (r.size == 9 && r[0].label == "a") 10f else total(r)
            row(r, stripHeight + i * rowHeight, rowHeight, units)
        }
    }

    override fun onDraw(canvas: Canvas) {
        layoutBoxes()
        val night = dark()
        val chosen = intArrayOf(Color.rgb(37, 118, 210), Color.rgb(0, 132, 112),
            Color.rgb(124, 77, 190), Color.rgb(194, 62, 108))[prefs.accent.coerceIn(0, 3)]
        val theme = Themes.get(prefs.style, night, chosen, prefs.glassAlpha)
        val accent = theme.accent
        val text = theme.text
        val w = width.toFloat()
        val h = height.toFloat()

        paint.style = Paint.Style.FILL
        paint.color = Color.BLACK
        paint.shader = LinearGradient(0f, 0f, w, h, theme.top, theme.bottom, Shader.TileMode.CLAMP)
        canvas.drawRect(0f, 0f, w, h, paint)
        paint.shader = null
        val wall = art.wallpaper
        if (wall != null && prefs.style != 2) {
            val scale = maxOf(w / wall.width, h / wall.height)
            val cw = (w / scale).toInt()
            val ch = (h / scale).toInt()
            val left = (wall.width - cw) / 2
            val top = (wall.height - ch) / 2
            paint.isFilterBitmap = true
            canvas.drawBitmap(wall, Rect(left, top, left + cw, top + ch), RectF(0f, 0f, w, h), paint)
            // Lapisan peredup menjaga huruf tetap terbaca.
            canvas.drawColor(if (Color.luminance(text) > 0.5f) Color.argb(90, 0, 0, 0) else Color.argb(90, 255, 255, 255))
        } else if (theme.glass) {
            // Gumpalan warna lembut agar kaca punya sesuatu untuk dibiaskan.
            fun blob(x: Float, y: Float, color: Int) {
                paint.shader = RadialGradient(x, y, w * 0.45f, color and 0x00FFFFFF or 0x66000000,
                    color and 0x00FFFFFF, Shader.TileMode.CLAMP)
                canvas.drawCircle(x, y, w * 0.45f, paint)
            }
            blob(w * 0.15f, h * 0.25f, accent)
            blob(w * 0.85f, h * 0.8f, Color.rgb(255, 120, 190))
            paint.shader = null
        }

        val half = prefs.gap * d / 2
        val radius = prefs.radius * d
        for ((box, key) in boxes) {
            val inStrip = box.top < stripHeight
            val r = RectF(box).apply { inset(half, half) }
            val down = pressed?.second === key
            val active = key.code == "ENTER" || (key.code == "SHIFT" && shift != Shift.OFF)

            paint.style = Paint.Style.FILL
            if (!inStrip) {
                paint.color = Color.argb(45, 0, 0, 0)
                canvas.drawRoundRect(RectF(r.left, r.top + 1.5f * d, r.right, r.bottom + 1.5f * d), radius, radius, paint)
            }
            paint.color = if (active || down) accent else theme.key
            if (!inStrip || down) canvas.drawRoundRect(r, radius, radius, paint)

            if (theme.glass && !inStrip) {
                // Kilau atas dan tepi bergradasi.
                paint.color = Color.WHITE
                paint.shader = LinearGradient(0f, r.top, 0f, r.centerY(), 0x55FFFFFF, 0x00FFFFFF, Shader.TileMode.CLAMP)
                canvas.drawRoundRect(r, radius, radius, paint)
                paint.style = Paint.Style.STROKE
                paint.strokeWidth = d
                paint.shader = LinearGradient(r.left, r.top, r.right, r.bottom,
                    intArrayOf(0xCCFFFFFF.toInt(), 0x22FFFFFF, 0x77FFFFFF), null, Shader.TileMode.CLAMP)
                canvas.drawRoundRect(r, radius, radius, paint)
                paint.shader = null
                paint.style = Paint.Style.FILL
            }

            val ink = if (active || down) Color.WHITE else text
            val icon = key.code != "ENTER" || key.label == "↵"
            if (!(icon && Icons.draw(canvas, key.code, r.centerX(), r.centerY(), 22 * d, ink,
                    key.code == "SHIFT" && shift != Shift.OFF))) {
                var label = key.label
                if (shift != Shift.OFF && label.length == 1 && key.code == label) label = label.uppercase()
                paint.typeface = if (key.code.startsWith("E:")) art.emoji else art.text
                paint.color = ink
                paint.textAlign = Paint.Align.CENTER
                paint.textSize = (if (label.length <= 2) 21 else 14) * d
                val max = r.width() - 4 * d
                val measured = paint.measureText(label)
                if (measured > max) paint.textSize *= max / measured
                canvas.drawText(label, r.centerX(), r.centerY() - (paint.ascent() + paint.descent()) / 2, paint)
                paint.typeface = art.text
            } else if (key.code == "SHIFT" && shift == Shift.LOCK) {
                paint.color = ink
                canvas.drawRect(r.centerX() - 7 * d, r.centerY() + 11 * d, r.centerX() + 7 * d, r.centerY() + 13 * d, paint)
            }
            paint.color = text
            paint.textAlign = Paint.Align.CENTER

            if (key.alt != null && !inStrip) {
                paint.textSize = 10 * d
                paint.alpha = 150
                canvas.drawText(key.alt, r.right - 7 * d, r.top + 12 * d, paint)
            }
        }

        // Popup huruf; dimatikan pada field rahasia.
        val (box, key) = pressed ?: return
        if (secure || !prefs.flag("popup", true) || key.label.length != 1 ||
            key.code != key.label || box.top < stripHeight) return
        val pop = RectF(box.left, box.top - box.height() * 0.9f, box.right, box.top)
        paint.style = Paint.Style.FILL
        paint.color = accent
        canvas.drawRoundRect(pop, radius, radius, paint)
        paint.color = Color.WHITE
        paint.textSize = 28 * d
        val shown = if (shift != Shift.OFF) key.label.uppercase() else key.label
        canvas.drawText(shown, pop.centerX(), pop.centerY() - (paint.ascent() + paint.descent()) / 2, paint)
    }

    private fun hit(x: Float, y: Float) = boxes.firstOrNull { it.first.contains(x, y) }

    private fun buzz() {
        if (prefs.flag("haptic", true)) performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
        art.play(prefs.sound)
    }

    private fun release(commit: Boolean) {
        handler.removeCallbacksAndMessages(null)
        val key = pressed?.second
        val send = commit && !consumed
        pressed = null
        pointer = -1
        invalidate()
        if (send && key != null) listener?.onKey(key)
    }

    fun cancelTouch() = release(false)

    override fun onTouchEvent(e: MotionEvent): Boolean {
        val i = e.actionIndex
        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN, MotionEvent.ACTION_POINTER_DOWN -> {
                // Pengetik cepat: jari baru menyelesaikan tombol sebelumnya.
                if (pressed != null) release(true)
                val target = hit(e.getX(i), e.getY(i)) ?: return true
                pressed = target
                pointer = e.getPointerId(i)
                startX = e.getX(i)
                consumed = false
                repeats = 0
                buzz()
                if (target.second.code == "DEL") handler.postDelayed(repeatDelete, 400)
                else if (target.second.alt != null) handler.postDelayed(longPress, 350)
                invalidate()
            }
            MotionEvent.ACTION_MOVE -> {
                val idx = e.findPointerIndex(pointer)
                if (idx >= 0 && pressed?.second?.code == "SPACE") {
                    val steps = ((e.getX(idx) - startX) / (14 * d)).toInt()
                    if (abs(steps) > 0) {
                        consumed = true
                        startX = e.getX(idx)
                        listener?.onCursor(steps)
                    }
                }
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_POINTER_UP ->
                if (e.getPointerId(i) == pointer) { release(true); performClick() }
            MotionEvent.ACTION_CANCEL -> release(false)
        }
        return true
    }

    override fun performClick(): Boolean { super.performClick(); return true }

    override fun onDetachedFromWindow() { cancelTouch(); super.onDetachedFromWindow() }
}
