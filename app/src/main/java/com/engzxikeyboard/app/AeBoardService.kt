package com.engzxikeyboard.app

import android.content.ClipboardManager
import android.content.Intent
import android.inputmethodservice.InputMethodService
import android.os.SystemClock
import android.text.InputType
import android.view.KeyEvent
import android.view.View
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputMethodManager

class AeBoardService : InputMethodService(), KeyboardView.Listener {
    private lateinit var prefs: Prefs
    private var view: KeyboardView? = null
    private var field = Field.TEXT
    private var panel = Panel.LETTERS
    private var noSuggest = false
    private var lastShiftTap = 0L
    private var lastSpaceTap = 0L
    private var undo: Pair<String, String>? = null // asli, hasil koreksi

    private val clipListener = ClipboardManager.OnPrimaryClipChangedListener { captureClip() }
    private val clipboard get() = getSystemService(CLIPBOARD_SERVICE) as ClipboardManager

    override fun onCreate() {
        super.onCreate()
        prefs = Prefs(this)
        clipboard.addPrimaryClipChangedListener(clipListener)
    }

    override fun onDestroy() {
        clipboard.removePrimaryClipChangedListener(clipListener)
        super.onDestroy()
    }

    override fun onCreateInputView(): View =
        KeyboardView(this, prefs).also { it.listener = this; view = it }

    override fun onStartInputView(info: EditorInfo, restarting: Boolean) {
        super.onStartInputView(info, restarting)
        field = resolveField(info.inputType)
        val cls = info.inputType and InputType.TYPE_MASK_CLASS
        noSuggest = field != Field.TEXT || cls != InputType.TYPE_CLASS_TEXT ||
            info.inputType and InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS != 0 ||
            info.imeOptions and EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING != 0
        panel = Panel.LETTERS
        undo = null
        view?.secure = isSecureEditor()
        view?.shift = Shift.OFF
        autoCaps()
        render()
    }

    override fun onFinishInputView(finishingInput: Boolean) {
        view?.cancelTouch()
        super.onFinishInputView(finishingInput)
    }

    override fun onUpdateSelection(a: Int, b: Int, c: Int, d: Int, e: Int, f: Int) {
        super.onUpdateSelection(a, b, c, d, e, f)
        autoCaps()
        updateStrip()
    }

    private fun resolveField(type: Int): Field {
        val variation = type and InputType.TYPE_MASK_VARIATION
        return when (type and InputType.TYPE_MASK_CLASS) {
            InputType.TYPE_CLASS_NUMBER -> Field.NUMBER // PIN: lihat isSecureEditor()
            InputType.TYPE_CLASS_PHONE -> Field.PHONE
            InputType.TYPE_CLASS_DATETIME -> Field.DATETIME
            InputType.TYPE_CLASS_TEXT -> when (variation) {
                InputType.TYPE_TEXT_VARIATION_PASSWORD,
                InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD,
                InputType.TYPE_TEXT_VARIATION_WEB_PASSWORD -> Field.PASSWORD
                InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS,
                InputType.TYPE_TEXT_VARIATION_WEB_EMAIL_ADDRESS -> Field.EMAIL
                InputType.TYPE_TEXT_VARIATION_URI -> Field.URL
                else -> Field.TEXT
            }
            else -> Field.TEXT
        }
    }

    private fun isSecureEditor(): Boolean {
        val type = currentInputEditorInfo?.inputType ?: return false
        val v = type and InputType.TYPE_MASK_VARIATION
        return field == Field.PASSWORD ||
            (type and InputType.TYPE_MASK_CLASS == InputType.TYPE_CLASS_NUMBER &&
                v == InputType.TYPE_NUMBER_VARIATION_PASSWORD)
    }

    private fun enterLabel(): String {
        val o = currentInputEditorInfo?.imeOptions ?: 0
        if (o and EditorInfo.IME_FLAG_NO_ENTER_ACTION != 0) return "↵"
        return when (o and EditorInfo.IME_MASK_ACTION) {
            EditorInfo.IME_ACTION_SEARCH -> "Cari"
            EditorInfo.IME_ACTION_SEND -> "Kirim"
            EditorInfo.IME_ACTION_GO -> "Buka"
            EditorInfo.IME_ACTION_NEXT -> "Lanjut"
            EditorInfo.IME_ACTION_DONE -> "Selesai"
            else -> "↵"
        }
    }

    private fun render() {
        val v = view ?: return
        val enter = enterLabel()
        v.rows = when (panel) {
            Panel.EMOJI -> Layouts.emoji(prefs.recentEmoji)
            Panel.CLIPBOARD -> Layouts.clipboard(prefs.clips(), prefs.flag("clipboard", false))
            Panel.SYMBOLS -> Layouts.symbols(enter)
            Panel.LETTERS -> when (field) {
                Field.NUMBER, Field.PHONE, Field.DATETIME -> Layouts.pad(field, enter)
                else -> Layouts.letters(field, prefs.flag("numberRow", false), enter, prefs.layout)
            }
        }
        updateStrip()
    }

    private fun updateStrip() {
        val v = view ?: return
        val words = if (!noSuggest && !isSecureEditor() && panel == Panel.LETTERS &&
            prefs.flag("suggest", true)) {
            val before = currentInputConnection?.getTextBeforeCursor(32, 0)?.toString().orEmpty()
            Logic.suggest(Logic.currentWord(before))
        } else emptyList()
        v.strip = if (words.isNotEmpty()) words.map { Key(it, "WORD:$it") } else listOfNotNull(
            Key("☺", "EMOJI"),
            if (isSecureEditor()) null else Key("Clipboard", "CLIP"),
            Key(listOf("Penuh", "Kiri", "Kanan")[prefs.oneHand], "HAND"),
            Key("Tema", "THEME"),
            Key("Ganti", "GLOBE"),
            Key("⚙", "SETTINGS"),
        )
    }

    private fun autoCaps() {
        val v = view ?: return
        if (v.shift == Shift.LOCK) return
        val type = currentInputEditorInfo?.inputType ?: return
        val caps = field == Field.TEXT && prefs.flag("autoCaps", true) &&
            (currentInputConnection?.getCursorCapsMode(type) ?: 0) != 0
        v.shift = if (caps) Shift.ONCE else Shift.OFF
    }

    override fun onKey(key: Key) {
        val ic = currentInputConnection ?: return
        val v = view ?: return
        val code = key.code
        val last = undo
        undo = null
        if (code == "DEL" && last != null &&
            ic.getTextBeforeCursor(last.second.length + 1, 0)?.toString() == last.second + " ") {
            ic.beginBatchEdit()
            ic.deleteSurroundingText(last.second.length + 1, 0)
            ic.commitText(last.first, 1)
            ic.endBatchEdit()
            return
        }
        when {
            code == "NONE" -> Unit
            code == "SHIFT" -> {
                val now = SystemClock.uptimeMillis()
                v.shift = Logic.nextShift(v.shift, now - lastShiftTap < 300)
                lastShiftTap = now
            }
            code == "DEL" -> deleteOne()
            code == "ENTER" -> enter()
            code == "SPACE" -> space()
            code == "SYM" -> { panel = Panel.SYMBOLS; render() }
            code == "ABC" -> { panel = Panel.LETTERS; render() }
            code == "EMOJI" -> { panel = Panel.EMOJI; render() }
            code == "CLIP" -> if (!isSecureEditor()) { panel = Panel.CLIPBOARD; render() }
            code == "HAND" -> { prefs.oneHand = (prefs.oneHand + 1) % 3; render() }
            code == "THEME" -> { prefs.style = (prefs.style + 1) % Themes.names.size; v.invalidate() }
            code == "GLOBE" -> (getSystemService(INPUT_METHOD_SERVICE) as InputMethodManager).showInputMethodPicker()
            code == "SETTINGS" -> startActivity(
                Intent(this, SettingsActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            code == "CLEAR" -> { prefs.saveClips(emptyList()); render() }
            code.startsWith("WORD:") -> {
                val before = ic.getTextBeforeCursor(32, 0)?.toString().orEmpty()
                ic.beginBatchEdit()
                ic.deleteSurroundingText(Logic.currentWord(before).length, 0)
                ic.commitText(code.removePrefix("WORD:") + " ", 1)
                ic.endBatchEdit()
            }
            code.startsWith("E:") -> {
                val e = code.removePrefix("E:")
                ic.commitText(e, 1)
                if (!isSecureEditor()) prefs.recentEmoji = listOf(e) + (prefs.recentEmoji - e)
            }
            code.startsWith("PASTE:") || code.startsWith("PIN:") || code.startsWith("RM:") -> {
                val list = prefs.clips().toMutableList()
                val i = code.substringAfter(':').toInt()
                val clip = list.getOrNull(i) ?: return
                when (code.substringBefore(':')) {
                    "PASTE" -> ic.commitText(clip.text, 1)
                    "PIN" -> { list[i] = clip.copy(pinned = !clip.pinned); prefs.saveClips(list); render() }
                    else -> { list.removeAt(i); prefs.saveClips(list); render() }
                }
            }
            else -> {
                ic.commitText(if (v.shift != Shift.OFF && code.length == 1) code.uppercase() else code, 1)
                if (v.shift == Shift.ONCE) v.shift = Shift.OFF
                autoCaps()
            }
        }
    }

    private fun deleteOne() {
        val ic = currentInputConnection ?: return
        val before = ic.getTextBeforeCursor(32, 0)
        when {
            !ic.getSelectedText(0).isNullOrEmpty() -> ic.commitText("", 1)
            before.isNullOrEmpty() -> sendDownUpKeyEvents(KeyEvent.KEYCODE_DEL)
            else -> ic.deleteSurroundingText(Logic.lastGraphemeLength(before.toString()), 0)
        }
    }

    override fun onDeleteWord() {
        val ic = currentInputConnection ?: return
        val before = ic.getTextBeforeCursor(64, 0)?.toString().orEmpty()
        if (before.isEmpty() || !ic.getSelectedText(0).isNullOrEmpty()) deleteOne()
        else ic.deleteSurroundingText(Logic.lastWordLength(before), 0)
    }

    private fun space() {
        val ic = currentInputConnection ?: return
        val now = SystemClock.uptimeMillis()
        val before = ic.getTextBeforeCursor(2, 0)?.toString().orEmpty()
        if (field == Field.TEXT && prefs.flag("doubleSpace", true) && now - lastSpaceTap < 400 &&
            before.length == 2 && before[0].isLetterOrDigit() && before[1] == ' ') {
            ic.deleteSurroundingText(1, 0)
            ic.commitText(". ", 1)
        } else {
            autoCorrect()
            ic.commitText(" ", 1)
        }
        lastSpaceTap = now
        autoCaps()
    }

    private fun autoCorrect() {
        val ic = currentInputConnection ?: return
        if (noSuggest || isSecureEditor() || !prefs.flag("autoCorrect", false)) return
        if (!ic.getSelectedText(0).isNullOrEmpty()) return
        val word = Logic.currentWord(ic.getTextBeforeCursor(32, 0)?.toString().orEmpty())
        val fixed = Logic.correct(word) ?: return
        ic.beginBatchEdit()
        ic.deleteSurroundingText(word.length, 0)
        ic.commitText(fixed, 1)
        ic.endBatchEdit()
        undo = word to fixed
    }

    private fun enter() {
        val info = currentInputEditorInfo ?: return
        val action = info.imeOptions and EditorInfo.IME_MASK_ACTION
        if (info.imeOptions and EditorInfo.IME_FLAG_NO_ENTER_ACTION == 0 &&
            action != EditorInfo.IME_ACTION_NONE && action != EditorInfo.IME_ACTION_UNSPECIFIED) {
            currentInputConnection?.performEditorAction(action)
        } else sendDownUpKeyEvents(KeyEvent.KEYCODE_ENTER)
    }

    override fun onCursor(steps: Int) {
        val code = if (steps < 0) KeyEvent.KEYCODE_DPAD_LEFT else KeyEvent.KEYCODE_DPAD_RIGHT
        repeat(kotlin.math.abs(steps).coerceAtMost(10)) { sendDownUpKeyEvents(code) }
    }

    private fun captureClip() {
        if (!prefs.flag("clipboard", false) || isSecureEditor()) return
        val data = clipboard.primaryClip ?: return
        if (data.description.extras?.getBoolean("android.content.extra.IS_SENSITIVE") == true) return
        val text = data.getItemAt(0)?.text?.toString() ?: return
        if (text.isBlank() || text.length > 2000 || Logic.looksSensitive(text)) return
        if (text.contains('\u001E') || text.contains('\u001F')) return
        val old = prefs.clips()
        val pinned = old.any { it.text == text && it.pinned }
        prefs.saveClips(listOf(Clip(text, System.currentTimeMillis(), pinned)) + old.filter { it.text != text })
    }
}
