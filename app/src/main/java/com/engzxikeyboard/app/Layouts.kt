package com.engzxikeyboard.app

data class Key(
    val label: String,
    val code: String = label,
    val weight: Float = 1f,
    val alt: String? = null,
)

enum class Panel { LETTERS, SYMBOLS, EMOJI, CLIPBOARD }

object Layouts {
    private fun chars(s: String) = s.map { Key(it.toString()) }
    private val shift = Key("⇧", "SHIFT", 1.5f)
    private val del = Key("⌫", "DEL", 1.5f)

    fun letters(field: Field, numberRow: Boolean, enter: String, layout: Int = 0): List<List<Key>> {
        val rows = mutableListOf<List<Key>>()
        if (numberRow || field == Field.PASSWORD) rows += chars("1234567890")
        val (top, mid, low) = when (layout) {
            1 -> Triple("azertyuiop", "qsdfghjklm", "wxcvbn")
            2 -> Triple("qwertzuiop", "asdfghjkl", "yxcvbnm")
            else -> Triple("qwertyuiop", "asdfghjkl", "zxcvbnm")
        }
        rows += top.mapIndexed { i, c -> Key("$c", alt = "1234567890"[i].toString()) }
        rows += chars(mid)
        rows += listOf(shift) + chars(low) + del
        val ent = Key(enter, "ENTER", 1.6f)
        val sym = Key("?123", "SYM", 1.4f)
        rows += when (field) {
            Field.EMAIL -> listOf(sym, Key("@"), Key("space", "SPACE", 3f), Key("."), Key(".com", weight = 1.4f), ent)
            Field.URL -> listOf(sym, Key("/"), Key("space", "SPACE", 3f), Key("."), Key(".com", weight = 1.4f), ent)
            else -> listOf(sym, Key("☺", "EMOJI"), Key(",", alt = "'"), Key("space", "SPACE", 4f), Key(".", alt = "?"), ent)
        }
        return rows
    }

    fun symbols(enter: String): List<List<Key>> = listOf(
        chars("1234567890"),
        chars("@#\$_&-+()/"),
        chars("*\"':;!?%=") ,
        chars("~|\\<>{}[]") + del,
        listOf(Key("ABC", "ABC", 1.5f), Key(","), Key("space", "SPACE", 4f), Key("."), Key(enter, "ENTER", 1.6f)),
    )

    fun pad(field: Field, enter: String): List<List<Key>> {
        val side = when (field) {
            Field.PHONE -> listOf("+", "*", "#")
            Field.DATETIME -> listOf("/", ":", "-")
            else -> listOf("-", ",", ".")
        }
        return listOf(
            chars("123") + Key(side[0]),
            chars("456") + Key(side[1]),
            chars("789") + Key(side[2]),
            listOf(Key("⌫", "DEL"), Key("0"), Key("space", "SPACE"), Key(enter, "ENTER")),
        )
    }

    fun emoji(recent: List<String>): List<List<Key>> {
        val all = "😀 😂 🤣 😊 😍 😘 😎 🤔 😅 😭 😡 🥺 😴 🙏 👍 👎 👏 💪 🔥 ✨ ❤️ 💔 🎉 ✅".split(" ")
        val rows = mutableListOf<List<Key>>()
        if (recent.isNotEmpty()) rows += recent.map { Key(it, "E:$it") }
        rows += all.chunked(8).map { r -> r.map { Key(it, "E:$it") } }
        rows += listOf(Key("ABC", "ABC", 2f), Key("space", "SPACE", 4f), del)
        return rows
    }

    fun clipboard(clips: List<Clip>, enabled: Boolean): List<List<Key>> {
        val rows = mutableListOf<List<Key>>()
        if (clips.isEmpty()) {
            val msg = if (enabled) "Belum ada salinan" else "Aktifkan clipboard di pengaturan"
            rows += listOf(Key(msg, "NONE"))
        }
        clips.take(4).forEachIndexed { i, c ->
            rows += listOf(
                Key(c.text.replace('\n', ' ').take(28), "PASTE:$i", 6f),
                Key(if (c.pinned) "★" else "☆", "PIN:$i"),
                Key("✕", "RM:$i"),
            )
        }
        rows += listOf(Key("ABC", "ABC"), Key("Hapus semua", "CLEAR", 2f))
        return rows
    }
}
