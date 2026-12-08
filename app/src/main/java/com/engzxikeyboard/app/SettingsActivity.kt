package com.engzxikeyboard.app

import android.app.Activity
import android.app.AlertDialog
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.os.Bundle
import android.provider.Settings
import android.view.inputmethod.InputMethodManager
import android.widget.*

class SettingsActivity : Activity() {
    private lateinit var prefs: Prefs
    private lateinit var preview: KeyboardView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        prefs = Prefs(this)
        build()
    }

    @Deprecated("API bawaan Activity")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        val uri = data?.data ?: return
        if (requestCode != 1 || resultCode != RESULT_OK) return
        try {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
            val options = BitmapFactory.Options()
            options.inSampleSize = maxOf(1, maxOf(bounds.outWidth, bounds.outHeight) / 1280)
            val image = contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, options) }
            if (image == null) {
                Toast.makeText(this, "Gambar tidak bisa dibaca", Toast.LENGTH_SHORT).show()
                return
            }
            Assets.wallpaperFile(this).outputStream().use { image.compress(Bitmap.CompressFormat.JPEG, 90, it) }
            build()
        } catch (e: Exception) {
            Toast.makeText(this, "Gagal memuat gambar", Toast.LENGTH_SHORT).show()
        }
    }

    private fun build() {
        val pad = (16 * resources.displayMetrics.density).toInt()
        val root = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(pad, pad, pad, pad) }

        fun title(t: String) = root.addView(TextView(this).apply {
            text = t; textSize = 18f; setPadding(0, pad, 0, pad / 2)
        })
        fun button(t: String, action: () -> Unit) = root.addView(Button(this).apply {
            text = t; isAllCaps = false; setOnClickListener { action() }
        })
        fun toggle(t: String, key: String, def: Boolean) = root.addView(Switch(this).apply {
            text = t; isChecked = prefs.flag(key, def); minHeight = pad * 3
            setOnCheckedChangeListener { _, on -> prefs.setFlag(key, on) }
        })
        fun slider(t: String, min: Int, max: Int, value: Int, save: (Int) -> Unit) {
            val label = TextView(this).apply { text = "$t: $value" }
            root.addView(label)
            root.addView(SeekBar(this).apply {
                this.max = max - min
                progress = value - min
                setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                    override fun onProgressChanged(s: SeekBar, p: Int, user: Boolean) {
                        if (!user) return
                        save(min + p); label.text = "$t: ${min + p}"
                        preview.requestLayout(); preview.invalidate()
                    }
                    override fun onStartTrackingTouch(s: SeekBar) = Unit
                    override fun onStopTrackingTouch(s: SeekBar) = Unit
                })
            })
        }

        title("Aktifkan AeBoard")
        button("1. Aktifkan di pengaturan Android") {
            startActivity(Intent(Settings.ACTION_INPUT_METHOD_SETTINGS))
        }
        button("2. Pilih sebagai keyboard") {
            (getSystemService(INPUT_METHOD_SERVICE) as InputMethodManager).showInputMethodPicker()
        }
        root.addView(EditText(this).apply { hint = "Coba mengetik di sini" })

        title("Tampilan")
        preview = KeyboardView(this, prefs).apply {
            rows = Layouts.letters(Field.TEXT, false, "↵", prefs.layout)
        }
        root.addView(preview)
        button("Gaya: ${Themes.names[prefs.style]}") { prefs.style = (prefs.style + 1) % Themes.names.size; build() }
        button("Pilih wallpaper") {
            startActivityForResult(Intent(Intent.ACTION_OPEN_DOCUMENT)
                .addCategory(Intent.CATEGORY_OPENABLE).setType("image/*"), 1)
        }
        button("Hapus wallpaper") { Assets.wallpaperFile(this).delete(); build() }
        val colors = listOf("Biru", "Toska", "Ungu", "Merah muda")
        button("Warna aksen: ${colors[prefs.accent]}") { prefs.accent = (prefs.accent + 1) % 4; build() }
        val layouts = listOf("QWERTY", "AZERTY", "QWERTZ")
        button("Layout: ${layouts[prefs.layout]}") { prefs.layout = (prefs.layout + 1) % 3; build() }
        toggle("Popup huruf", "popup", true)
        slider("Tinggi tombol", 40, 68, prefs.keyHeight) { prefs.keyHeight = it }
        slider("Sudut tombol", 0, 24, prefs.radius) { prefs.radius = it }
        slider("Jarak tombol", 2, 10, prefs.gap) { prefs.gap = it }
        slider("Opasitas kaca", 40, 100, prefs.glassAlpha) { prefs.glassAlpha = it }
        toggle("Baris angka", "numberRow", false)

        title("Mengetik")
        toggle("Saran kata", "suggest", true)
        toggle("Koreksi otomatis (kamus kecil)", "autoCorrect", false)
        toggle("Huruf besar otomatis", "autoCaps", true)
        toggle("Dua spasi menjadi titik", "doubleSpace", true)
        toggle("Getar", "haptic", true)
        val sounds = Assets.sounds(this)
        val current = sounds.indexOf(prefs.sound).coerceAtLeast(0)
        val shown = when (sounds[current]) { "off" -> "mati"; "system" -> "sistem"; else -> sounds[current] }
        button("Suara tombol: $shown") { prefs.sound = sounds[(current + 1) % sounds.size]; build() }

        title("Privasi")
        root.addView(TextView(this).apply {
            text = "AeBoard tidak punya izin internet. Isi ketikan tidak disimpan. " +
                "Riwayat clipboard mati secara bawaan dan hanya tersimpan di perangkat ini."
        })
        toggle("Riwayat clipboard", "clipboard", false)
        val times = listOf(15, 60, 1440, 0)
        val names = listOf("15 menit", "1 jam", "1 hari", "tidak pernah")
        val at = times.indexOf(prefs.clipExpiryMin).coerceAtLeast(0)
        button("Hapus otomatis: ${names[at]}") { prefs.clipExpiryMin = times[(at + 1) % 4]; build() }
        button("Hapus riwayat clipboard dan emoji") {
            prefs.saveClips(emptyList()); prefs.recentEmoji = emptyList()
            Toast.makeText(this, "Riwayat dihapus", Toast.LENGTH_SHORT).show()
        }
        button("Reset semua pengaturan") {
            AlertDialog.Builder(this).setMessage("Reset semua pengaturan dan riwayat?")
                .setPositiveButton("Reset") { _, _ -> prefs.reset(); Assets.wallpaperFile(this).delete(); build() }
                .setNegativeButton("Batal", null).show()
        }

        setContentView(ScrollView(this).apply { addView(root) })
    }
}
