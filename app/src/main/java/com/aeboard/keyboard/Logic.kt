package com.aeboard.keyboard

import java.text.BreakIterator

enum class Field { TEXT, EMAIL, URL, NUMBER, PHONE, DATETIME, PASSWORD }
enum class Shift { OFF, ONCE, LOCK }

object Logic {
    /** Panjang (UTF-16) satu karakter utuh di akhir teks, agar emoji tidak terpotong. */
    fun lastGraphemeLength(text: String): Int {
        if (text.isEmpty()) return 0
        val it = BreakIterator.getCharacterInstance()
        it.setText(text)
        val end = it.last()
        val start = it.previous()
        return end - start
    }

    fun lastWordLength(text: String): Int {
        val trimmed = text.trimEnd()
        val cut = trimmed.indexOfLast { it.isWhitespace() }
        return text.length - (cut + 1)
    }

    fun currentWord(before: String): String = before.takeLastWhile { it.isLetter() }

    private val words = ("yang dan di ke dari ini itu aku kamu saya dia kita kami mereka tidak bisa ada " +
        "akan sudah belum juga untuk dengan pada atau tapi karena kalau jadi mau lagi aja sama " +
        "apa siapa kapan mana kenapa bagaimana gimana terima kasih selamat pagi siang sore malam " +
        "baik benar sekali banget besok kemarin sekarang nanti rumah kerja sekolah makan minum " +
        "tolong maaf iya enggak gak udah banyak sedikit semua orang waktu hari minggu bulan tahun " +
        "the and you that this with for have not are was what when thanks good please hello").split(" ")

    fun suggest(prefix: String, limit: Int = 3): List<String> {
        if (prefix.isEmpty()) return emptyList()
        val low = prefix.lowercase()
        return words.filter { it.startsWith(low) && it != low }.take(limit)
            .map { if (prefix[0].isUpperCase()) it.replaceFirstChar(Char::uppercaseChar) else it }
    }

    /** Heuristik, tidak sempurna: OTP, kartu, token, atau string mirip password. */
    fun looksSensitive(s: String): Boolean {
        val t = s.trim()
        val compact = t.replace(" ", "").replace("-", "")
        if (compact.length in 4..19 && compact.all { it.isDigit() }) return true
        if (t.length >= 8 && t.none { it.isWhitespace() } && !t.startsWith("http")) {
            val kinds = listOf(t.any { it.isLetter() }, t.any { it.isDigit() },
                t.any { !it.isLetterOrDigit() }).count { it }
            if (kinds == 3 || (t.length >= 24 && kinds >= 2)) return true
        }
        return false
    }

    fun nextShift(current: Shift, doubleTap: Boolean): Shift = when {
        current == Shift.LOCK -> Shift.OFF
        doubleTap -> Shift.LOCK
        current == Shift.OFF -> Shift.ONCE
        else -> Shift.OFF
    }
}
