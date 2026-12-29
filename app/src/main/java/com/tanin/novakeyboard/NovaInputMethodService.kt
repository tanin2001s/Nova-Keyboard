package com.tanin.novakeyboard

import android.content.BroadcastReceiver
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.inputmethodservice.InputMethodService
import android.os.Build
import android.util.TypedValue
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.inputmethod.EditorInfo
import android.widget.HorizontalScrollView
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import org.json.JSONArray
import java.util.Locale
import kotlin.math.abs

class NovaInputMethodService : InputMethodService() {
    private var mode = MODE_ENGLISH
    private var shift = false
    private var symbols = false
    private var spaceDownX = 0f
    private val avroBuffer = StringBuilder()
    private var uniJoyHasantaPending = false
    private var emojiVisible = false
    private var clipboardVisible = false
    private var suggestionRow: LinearLayout? = null
    private var receiverRegistered = false
    private val clipboardHistory = mutableListOf<String>()

    private data class Palette(val background: Int, val key: Int, val foreground: Int)

    private val palettes = listOf(
        Palette(Color.rgb(25, 28, 34), Color.rgb(59, 65, 76), Color.WHITE),
        Palette(Color.rgb(17, 37, 67), Color.rgb(37, 91, 145), Color.WHITE),
        Palette(Color.rgb(238, 241, 246), Color.rgb(255, 255, 255), Color.rgb(27, 35, 46)),
        Palette(Color.rgb(30, 24, 38), Color.rgb(83, 61, 100), Color.WHITE),
        Palette(Color.rgb(20, 39, 34), Color.rgb(45, 83, 68), Color.WHITE)
    )
    private var themeIndex = 0
    private val palette: Palette get() = palettes[themeIndex]
    private val modeNames = arrayOf("English", "Avro বাংলা", "UniJoy বাংলা")
    private val shiftedSymbols = mapOf(
        '1' to "!", '2' to "@", '3' to "#", '4' to "$", '5' to "%",
        '6' to "^", '7' to "&", '8' to "*", '9' to "(", '0' to ")"
    )
    private val englishCorrections = mapOf(
        "teh" to "the", "adn" to "and", "dont" to "don't", "doesnt" to "doesn't",
        "didnt" to "didn't", "cant" to "can't", "wont" to "won't", "isnt" to "isn't",
        "im" to "I'm", "ive" to "I've", "youre" to "you're", "thier" to "their",
        "recieve" to "receive", "becuase" to "because", "seperate" to "separate",
        "definately" to "definitely", "occured" to "occurred", "goverment" to "government"
    )

    private val clipboardManager by lazy {
        getSystemService(CLIPBOARD_SERVICE) as ClipboardManager
    }

    private val clipboardListener = ClipboardManager.OnPrimaryClipChangedListener {
        rememberClipboard()
    }

    private val voiceReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            val spokenText = intent?.getStringExtra(VoiceInputActivity.EXTRA_TEXT)?.trim().orEmpty()
            if (spokenText.isNotEmpty()) {
                finishComposition()
                currentInputConnection?.commitText(spokenText, 1)
                Toast.makeText(this@NovaInputMethodService, "Voice text inserted", Toast.LENGTH_SHORT).show()
            }
        }
    }

    companion object {
        private const val MODE_ENGLISH = 0
        private const val MODE_AVRO = 1
        private const val MODE_UNIJOY = 2
        private const val KEY_SHIFT = "SHIFT"
        private const val KEY_BACKSPACE = "BACKSPACE"
        private const val KEY_SYMBOLS = "SYMBOLS"
        private const val KEY_LANGUAGE = "LANGUAGE"
        private const val KEY_SPACE = "SPACE"
        private const val KEY_ENTER = "ENTER"
        private const val PREFS = "nova_keyboard"
        private const val HISTORY_KEY = "clipboard_history"
    }

    override fun onCreate() {
        super.onCreate()
        val prefs = getSharedPreferences(PREFS, MODE_PRIVATE)
        themeIndex = prefs.getInt("theme", 0).coerceIn(0, palettes.lastIndex)
        loadClipboardHistory()
        clipboardManager.addPrimaryClipChangedListener(clipboardListener)
        val filter = IntentFilter(VoiceInputActivity.ACTION_VOICE_RESULT)
        if (Build.VERSION.SDK_INT >= 33) {
            registerReceiver(voiceReceiver, filter, Context.RECEIVER_NOT_EXPORTED)
        } else {
            @Suppress("DEPRECATION")
            registerReceiver(voiceReceiver, filter)
        }
        receiverRegistered = true
    }

    override fun onDestroy() {
        clipboardManager.removePrimaryClipChangedListener(clipboardListener)
        if (receiverRegistered) {
            unregisterReceiver(voiceReceiver)
            receiverRegistered = false
        }
        super.onDestroy()
    }

    override fun onCreateInputView(): View = buildKeyboard()

    override fun onStartInput(attribute: EditorInfo?, restarting: Boolean) {
        super.onStartInput(attribute, restarting)
        avroBuffer.setLength(0)
        uniJoyHasantaPending = false
        refreshSuggestionRow()
    }

    override fun onFinishInputView(finishingInput: Boolean) {
        finishComposition()
        super.onFinishInputView(finishingInput)
    }

    private fun dp(value: Int): Int = TypedValue.applyDimension(
        TypedValue.COMPLEX_UNIT_DIP, value.toFloat(), resources.displayMetrics
    ).toInt()

    private fun buildKeyboard(): View {
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(5), dp(6), dp(5), dp(7))
            setBackgroundColor(palette.background)
        }

        val toolbar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        toolbar.addView(
            keyView("Nova · ${modeNames[mode]}") { cycleMode(1) },
            LinearLayout.LayoutParams(0, dp(38), 1f).apply { setMargins(dp(2), 0, dp(2), dp(2)) }
        )
        toolbar.addView(keyView("😀") {
            emojiVisible = !emojiVisible
            clipboardVisible = false
            setInputView(buildKeyboard())
        }, toolbarButtonParams())
        toolbar.addView(keyView("📋") {
            clipboardVisible = !clipboardVisible
            emojiVisible = false
            setInputView(buildKeyboard())
        }, toolbarButtonParams())
        toolbar.addView(keyView("🎙") { startVoiceInput() }, toolbarButtonParams())
        toolbar.addView(keyView("🎨") {
            themeIndex = (themeIndex + 1) % palettes.size
            getSharedPreferences(PREFS, MODE_PRIVATE).edit().putInt("theme", themeIndex).apply()
            setInputView(buildKeyboard())
        }, toolbarButtonParams())
        toolbar.addView(keyView("⚙") {
            startActivity(Intent(this@NovaInputMethodService, SettingsActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }, toolbarButtonParams())
        root.addView(toolbar)

        if (clipboardVisible) {
            val heading = TextView(this).apply {
                text = "Recent clipboard · stored only on this device"
                textSize = 11f
                setTextColor(palette.foreground)
                setPadding(dp(5), dp(4), dp(5), dp(2))
            }
            root.addView(heading)
            val scroller = HorizontalScrollView(this).apply { isHorizontalScrollBarEnabled = false }
            val strip = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
            clipboardHistory.take(10).forEach { item ->
                strip.addView(
                    keyView(item.replace("\n", " ").take(24)) {
                        finishComposition()
                        currentInputConnection?.commitText(item, 1)
                        clipboardVisible = false
                        setInputView(buildKeyboard())
                    },
                    LinearLayout.LayoutParams(dp(92), dp(42)).apply {
                        setMargins(dp(2), dp(2), dp(2), dp(2))
                    }
                )
            }
            if (clipboardHistory.isEmpty()) {
                strip.addView(TextView(this).apply {
                    text = "No copied text yet"
                    textSize = 13f
                    setTextColor(palette.foreground)
                    gravity = Gravity.CENTER
                }, LinearLayout.LayoutParams(dp(160), dp(42)))
            }
            strip.addView(keyView("Clear") {
                clipboardHistory.clear()
                persistClipboardHistory()
                setInputView(buildKeyboard())
            }, LinearLayout.LayoutParams(dp(64), dp(42)).apply {
                setMargins(dp(2), dp(2), dp(2), dp(2))
            })
            scroller.addView(strip)
            root.addView(scroller)
        } else if (emojiVisible) {
            val scroller = HorizontalScrollView(this).apply { isHorizontalScrollBarEnabled = false }
            val strip = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
            }
            listOf("😀", "😂", "🥰", "😍", "😊", "😎", "😭", "🙏", "❤️", "👍", "🔥", "✨", "🎉", "🙂").forEach { emoji ->
                strip.addView(
                    keyView(emoji) {
                        finishComposition()
                        currentInputConnection?.commitText(emoji, 1)
                        emojiVisible = false
                        setInputView(buildKeyboard())
                    },
                    LinearLayout.LayoutParams(dp(44), dp(42)).apply {
                        setMargins(dp(2), dp(2), dp(2), dp(2))
                    }
                )
            }
            scroller.addView(strip)
            root.addView(scroller)
        }

        suggestionRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        root.addView(suggestionRow, LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT, dp(38)
        ))
        refreshSuggestionRow()

        val letterRows = listOf(
            listOf("q", "w", "e", "r", "t", "y", "u", "i", "o", "p"),
            listOf("a", "s", "d", "f", "g", "h", "j", "k", "l"),
            listOf(KEY_SHIFT, "z", "x", "c", "v", "b", "n", "m", KEY_BACKSPACE)
        )
        val symbolRows = listOf(
            listOf("1", "2", "3", "4", "5", "6", "7", "8", "9", "0"),
            listOf("@", "#", "$", "&", "*", "-", "+", "(", ")"),
            listOf(KEY_SHIFT, "%", "\"", "'", ";", ":", "!", "?", KEY_BACKSPACE)
        )
        val rows = if (symbols) symbolRows else letterRows

        rows.forEach { row ->
            val line = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER
            }
            row.forEach { code ->
                val weight = when (code) {
                    KEY_SHIFT, KEY_BACKSPACE -> 1.45f
                    else -> 1f
                }
                line.addView(
                    keyView(keyLabel(code)) { press(code) },
                    LinearLayout.LayoutParams(0, dp(47), weight).apply {
                        setMargins(dp(2), dp(3), dp(2), dp(3))
                    }
                )
            }
            root.addView(line)
        }

        val bottom = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
        }
        val bottomKeys = listOf(
            if (symbols) "ABC" else KEY_SYMBOLS,
            ",", KEY_LANGUAGE, KEY_SPACE, ".", KEY_ENTER
        )
        bottomKeys.forEach { code ->
            val label = when (code) {
                KEY_SYMBOLS -> "?123"
                KEY_SPACE -> modeNames[mode]
                KEY_LANGUAGE -> "🌐"
                KEY_ENTER -> "↵"
                else -> code
            }
            val weight = when (code) {
                KEY_SPACE -> 4.6f
                KEY_SYMBOLS, "ABC", KEY_ENTER -> 1.35f
                KEY_LANGUAGE -> 1.1f
                else -> 0.9f
            }
            val view = keyView(label) { press(code) }
            if (code == KEY_SPACE) {
                view.setOnTouchListener { _, event ->
                    when (event.action) {
                        MotionEvent.ACTION_DOWN -> {
                            spaceDownX = event.rawX
                            true
                        }
                        MotionEvent.ACTION_UP -> {
                            val delta = event.rawX - spaceDownX
                            if (abs(delta) > dp(35)) {
                                cycleMode(if (delta > 0) 1 else -1)
                            } else {
                                press(KEY_SPACE)
                            }
                            true
                        }
                        MotionEvent.ACTION_CANCEL -> true
                        else -> true
                    }
                }
            }
            bottom.addView(
                view,
                LinearLayout.LayoutParams(0, dp(48), weight).apply {
                    setMargins(dp(2), dp(3), dp(2), dp(3))
                }
            )
        }
        root.addView(bottom)
        return root
    }

    private fun toolbarButtonParams() = LinearLayout.LayoutParams(dp(36), dp(38)).apply {
        setMargins(dp(1), 0, dp(1), dp(2))
    }

    private fun keyLabel(code: String): String {
        return when (code) {
            KEY_SHIFT -> "⇧"
            KEY_BACKSPACE -> "⌫"
            else -> {
                if (symbols && shift && code.length == 1 && shiftedSymbols.containsKey(code[0])) {
                    shiftedSymbols[code[0]] ?: code
                } else {
                    val displayed = if (shift && code.length == 1 && code[0].isLetter()) {
                        code.uppercase(Locale.ROOT)
                    } else code
                    if (!symbols && mode == MODE_UNIJOY && displayed.length == 1) {
                        UniJoy.map(displayed[0])
                    } else displayed
                }
            }
        }
    }

    private fun keyView(label: String, action: () -> Unit): TextView {
        return TextView(this).apply {
            text = label
            textSize = when {
                label.length > 12 -> 11f
                label.length > 3 -> 13f
                else -> 17f
            }
            gravity = Gravity.CENTER
            setTextColor(palette.foreground)
            typeface = Typeface.DEFAULT_BOLD
            background = GradientDrawable().apply {
                setColor(palette.key)
                cornerRadius = dp(9).toFloat()
            }
            isClickable = true
            isFocusable = true
            setOnClickListener { action() }
        }
    }

    private fun refreshSuggestionRow() {
        val row = suggestionRow ?: return
        row.removeAllViews()
        val suggestions = if (mode == MODE_AVRO && avroBuffer.isNotEmpty()) {
            val converted = runCatching { Avro.convert(this, avroBuffer.toString()) }.getOrDefault("")
            (listOf(converted) + AvroDictionary.suggest(avroBuffer.toString()))
                .filter { it.isNotBlank() }.distinct().take(5)
        } else emptyList()
        row.visibility = if (suggestions.isEmpty()) View.INVISIBLE else View.VISIBLE
        suggestions.forEach { candidate ->
            row.addView(
                keyView(candidate) { commitAvroCandidate(candidate) },
                LinearLayout.LayoutParams(0, dp(34), 1f).apply {
                    setMargins(dp(2), dp(1), dp(2), dp(1))
                }
            )
        }
    }

    private fun commitAvroCandidate(candidate: String) {
        val ic = currentInputConnection ?: return
        ic.commitText(candidate, 1)
        avroBuffer.setLength(0)
        suggestionRow?.let { refreshSuggestionRow() }
    }

    private fun press(code: String) {
        val ic = currentInputConnection ?: return
        when (code) {
            KEY_SHIFT -> {
                shift = !shift
                setInputView(buildKeyboard())
                return
            }
            KEY_SYMBOLS -> {
                symbols = true
                shift = false
                setInputView(buildKeyboard())
                return
            }
            "ABC" -> {
                symbols = false
                shift = false
                setInputView(buildKeyboard())
                return
            }
            KEY_LANGUAGE -> {
                cycleMode(1)
                return
            }
            KEY_SPACE -> {
                finishComposition(" ")
                shift = false
                return
            }
            KEY_BACKSPACE -> {
                backspace()
                return
            }
            KEY_ENTER -> {
                finishComposition()
                val action = currentInputEditorInfo?.imeOptions?.and(EditorInfo.IME_MASK_ACTION)
                    ?: EditorInfo.IME_ACTION_NONE
                if (action == EditorInfo.IME_ACTION_NONE || action == EditorInfo.IME_ACTION_UNSPECIFIED) {
                    ic.commitText("\n", 1)
                } else {
                    ic.performEditorAction(action)
                }
                shift = false
                return
            }
        }

        val typed = when {
            symbols && shift && code.length == 1 -> shiftedSymbols[code[0]] ?: code
            shift && code.length == 1 && code[0].isLetter() -> code.uppercase(Locale.ROOT)
            else -> code
        }

        if (!symbols && typed.length == 1 && typed[0].isLetter()) {
            when (mode) {
                MODE_AVRO -> typeAvro(typed)
                MODE_UNIJOY -> typeUniJoy(typed[0])
                else -> ic.commitText(typed, 1)
            }
        } else {
            finishComposition(typed)
        }

        if (shift) {
            shift = false
            setInputView(buildKeyboard())
        }
    }

    private fun typeAvro(value: String) {
        val ic = currentInputConnection ?: return
        avroBuffer.append(value.lowercase(Locale.ROOT))
        val converted = runCatching { Avro.convert(this, avroBuffer.toString()) }.getOrDefault(avroBuffer.toString())
        ic.setComposingText(converted, 1)
        refreshSuggestionRow()
    }

    private fun typeUniJoy(key: Char) {
        val ic = currentInputConnection ?: return
        if (uniJoyHasantaPending) {
            if (UniJoy.isVowelSignKey(key)) {
                ic.commitText(UniJoy.independentVowel(key), 1)
            } else if (key == 'g') {
                ic.commitText("্‌", 1)
            } else {
                ic.commitText("্" + UniJoy.map(key), 1)
            }
            uniJoyHasantaPending = false
            return
        }
        if (key == 'g') {
            uniJoyHasantaPending = true
            return
        }
        ic.commitText(UniJoy.map(key), 1)
    }

    private fun backspace() {
        val ic = currentInputConnection ?: return
        when {
            mode == MODE_AVRO && avroBuffer.isNotEmpty() -> {
                avroBuffer.deleteCharAt(avroBuffer.length - 1)
                val converted = runCatching { Avro.convert(this, avroBuffer.toString()) }.getOrDefault("")
                ic.setComposingText(converted, 1)
                if (avroBuffer.isEmpty()) ic.finishComposingText()
                refreshSuggestionRow()
            }
            mode == MODE_UNIJOY && uniJoyHasantaPending -> {
                uniJoyHasantaPending = false
            }
            else -> ic.deleteSurroundingText(1, 0)
        }
    }

    private fun finishComposition(ending: String = "") {
        val ic = currentInputConnection ?: return
        if (avroBuffer.isNotEmpty()) {
            val converted = runCatching { Avro.convert(this, avroBuffer.toString()) }
                .getOrDefault(avroBuffer.toString())
            ic.commitText(converted + ending, 1)
            avroBuffer.setLength(0)
        } else if (ending.isNotEmpty()) {
            if (mode == MODE_ENGLISH && ending == " ") {
                commitEnglishWordCorrection()
            }
            ic.commitText(ending, 1)
        }
        if (uniJoyHasantaPending) {
            ic.commitText("্", 1)
            uniJoyHasantaPending = false
        }
        refreshSuggestionRow()
    }

    private fun commitEnglishWordCorrection() {
        val ic = currentInputConnection ?: return
        val before = ic.getTextBeforeCursor(80, 0)?.toString().orEmpty()
        val match = Regex("([A-Za-z']+)$").find(before) ?: return
        val original = match.groupValues[1]
        val correction = englishCorrections[original.lowercase(Locale.ROOT)] ?: return
        val replacement = if (original.firstOrNull()?.isUpperCase() == true) {
            correction.replaceFirstChar { it.uppercase(Locale.ROOT) }
        } else correction
        ic.deleteSurroundingText(original.length, 0)
        ic.commitText(replacement, 1)
    }

    private fun startVoiceInput() {
        finishComposition()
        clipboardVisible = false
        emojiVisible = false
        val language = if (mode == MODE_ENGLISH) "en-US" else "bn-BD"
        try {
            startActivity(
                Intent(this, VoiceInputActivity::class.java)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    .putExtra(VoiceInputActivity.EXTRA_LANGUAGE, language)
            )
        } catch (_: Exception) {
            Toast.makeText(this, "Voice typing is unavailable.", Toast.LENGTH_LONG).show()
        }
    }

    private fun pasteClipboard() {
        val clip = clipboardManager.primaryClip ?: return
        if (clip.itemCount < 1) return
        val text = clip.getItemAt(0).coerceToText(this)?.toString().orEmpty()
        if (text.isNotEmpty()) {
            finishComposition()
            currentInputConnection?.commitText(text, 1)
        }
    }

    private fun rememberClipboard() {
        val clip = clipboardManager.primaryClip ?: return
        if (clip.itemCount < 1) return
        val text = clip.getItemAt(0).coerceToText(this)?.toString()?.trim().orEmpty()
        if (text.isEmpty() || text.length > 2000 || clipboardHistory.firstOrNull() == text) return
        clipboardHistory.remove(text)
        clipboardHistory.add(0, text)
        while (clipboardHistory.size > 10) clipboardHistory.removeAt(clipboardHistory.lastIndex)
        persistClipboardHistory()
        if (clipboardVisible && inputView != null) setInputView(buildKeyboard())
    }

    private fun loadClipboardHistory() {
        clipboardHistory.clear()
        val raw = getSharedPreferences(PREFS, MODE_PRIVATE).getString(HISTORY_KEY, "[]") ?: "[]"
        runCatching {
            val array = JSONArray(raw)
            for (index in 0 until array.length()) {
                val value = array.optString(index)
                if (value.isNotBlank()) clipboardHistory.add(value)
            }
        }
    }

    private fun persistClipboardHistory() {
        val array = JSONArray()
        clipboardHistory.forEach { array.put(it) }
        getSharedPreferences(PREFS, MODE_PRIVATE).edit()
            .putString(HISTORY_KEY, array.toString()).apply()
    }

    private fun cycleMode(direction: Int) {
        finishComposition()
        mode = (mode + direction + modeNames.size) % modeNames.size
        shift = false
        setInputView(buildKeyboard())
    }
}
