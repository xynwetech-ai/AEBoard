package com.engzxikeyboard.app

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

    /** Koreksi hanya bila ada tepat satu kata kamus berjarak satu edit. */
    fun correct(word: String): String? {
        if (word.length < 3) return null
        val low = word.lowercase()
        if (low in words) return null
        val hit = words.filter { oneEdit(low, it) }.distinct().singleOrNull() ?: return null
        return if (word[0].isUpperCase()) hit.replaceFirstChar(Char::uppercaseChar) else hit
    }

    private fun oneEdit(a: String, b: String): Boolean {
        if (a == b || kotlin.math.abs(a.length - b.length) > 1) return false
        val i = a.commonPrefixWith(b).length
        return when {
            a.length > b.length -> a.substring(i + 1) == b.substring(i)
            a.length < b.length -> a.substring(i) == b.substring(i + 1)
            else -> a.substring(i + 1) == b.substring(i + 1) ||
                (i + 1 < a.length && a[i] == b[i + 1] && a[i + 1] == b[i] &&
                    a.substring(i + 2) == b.substring(i + 2))
        }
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
