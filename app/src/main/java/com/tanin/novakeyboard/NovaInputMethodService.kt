package com.tanin.novakeyboard

import android.content.Intent
import android.content.ClipboardManager
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.inputmethodservice.InputMethodService
import android.util.TypedValue
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.inputmethod.EditorInfo
import android.widget.LinearLayout
import android.widget.HorizontalScrollView
import android.widget.TextView
import kotlin.math.abs
import java.util.Locale

class NovaInputMethodService : InputMethodService() {
    private var mode = MODE_ENGLISH
    private var shift = false
    private var symbols = false
    private var spaceDownX = 0f
    private val avroBuffer = StringBuilder()
    private var uniJoyHasantaPending = false

    private data class Palette(val background: Int, val key: Int, val foreground: Int)

    private val palettes = listOf(
        Palette(Color.rgb(25, 28, 34), Color.rgb(59, 65, 76), Color.WHITE),
        Palette(Color.rgb(17, 37, 67), Color.rgb(37, 91, 145), Color.WHITE),
        Palette(Color.rgb(238, 241, 246), Color.rgb(255, 255, 255), Color.rgb(27, 35, 46))
    )
    private var themeIndex = 0
    private var emojiVisible = false
    private val palette: Palette get() = palettes[themeIndex]

    private val modeNames = arrayOf("English", "Avro", "UniJoy")
    private val shiftedSymbols = mapOf(
        '1' to "!", '2' to "@", '3' to "#", '4' to "$", '5' to "%",
        '6' to "^", '7' to "&", '8' to "*", '9' to "(", '0' to ")"
    )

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
    }

    override fun onCreate() {
        super.onCreate()
        themeIndex = getSharedPreferences("nova_keyboard", MODE_PRIVATE)
            .getInt("theme", 0).coerceIn(0, palettes.lastIndex)
    }

    override fun onCreateInputView(): View = buildKeyboard()

    override fun onStartInput(attribute: EditorInfo?, restarting: Boolean) {
        super.onStartInput(attribute, restarting)
        avroBuffer.setLength(0)
        uniJoyHasantaPending = false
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
            keyView("Nova  ·  ${modeNames[mode]}") { cycleMode(1) },
            LinearLayout.LayoutParams(0, dp(38), 1f).apply { setMargins(dp(2), 0, dp(2), dp(2)) }
        )
        toolbar.addView(
            keyView("😀") {
                emojiVisible = !emojiVisible
                setInputView(buildKeyboard())
            },
            LinearLayout.LayoutParams(dp(40), dp(38)).apply { setMargins(dp(1), 0, dp(1), dp(2)) }
        )
        toolbar.addView(
            keyView("📋") { pasteClipboard() },
            LinearLayout.LayoutParams(dp(40), dp(38)).apply { setMargins(dp(1), 0, dp(1), dp(2)) }
        )
        toolbar.addView(
            keyView("🎨") {
                themeIndex = (themeIndex + 1) % palettes.size
                getSharedPreferences("nova_keyboard", MODE_PRIVATE).edit()
                    .putInt("theme", themeIndex).apply()
                setInputView(buildKeyboard())
            },
            LinearLayout.LayoutParams(dp(40), dp(38)).apply { setMargins(dp(1), 0, dp(1), dp(2)) }
        )
        toolbar.addView(
            keyView("⚙") {
                startActivity(Intent(this@NovaInputMethodService, SettingsActivity::class.java)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            },
            LinearLayout.LayoutParams(dp(40), dp(38)).apply { setMargins(dp(1), 0, dp(1), dp(2)) }
        )
        root.addView(toolbar)

        if (emojiVisible) {
            val scroller = HorizontalScrollView(this).apply {
                isHorizontalScrollBarEnabled = false
            }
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

        val letterRows = listOf(
            listOf("q","w","e","r","t","y","u","i","o","p"),
            listOf("a","s","d","f","g","h","j","k","l"),
            listOf(KEY_SHIFT,"z","x","c","v","b","n","m",KEY_BACKSPACE)
        )
        val symbolRows = listOf(
            listOf("1","2","3","4","5","6","7","8","9","0"),
            listOf("@","#","$","&","*","-","+","(",")"),
            listOf(KEY_SHIFT,"%","\"","'",";",":","!","?",KEY_BACKSPACE)
        )
        val rows = if (symbols) symbolRows else letterRows

        rows.forEachIndexed { rowIndex, row ->
            val line = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER
            }
            row.forEach { code ->
                val label = keyLabel(code)
                val weight = when (code) {
                    KEY_SHIFT, KEY_BACKSPACE -> 1.45f
                    else -> 1f
                }
                line.addView(
                    keyView(label) { press(code) },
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
            ",", "🌐", KEY_SPACE, ".", KEY_ENTER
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
                            false
                        }
                        MotionEvent.ACTION_UP -> {
                            val delta = event.rawX - spaceDownX
                            if (abs(delta) > dp(35)) {
                                cycleMode(if (delta > 0) 1 else -1)
                                true
                            } else false
                        }
                        else -> false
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
            textSize = if (label.length > 2) 13f else 17f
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
        avroBuffer.append(value)
        ic.setComposingText(Avro.convert(this, avroBuffer.toString()), 1)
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
                ic.setComposingText(Avro.convert(this, avroBuffer.toString()), 1)
                if (avroBuffer.isEmpty()) ic.finishComposingText()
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
            val rawText = avroBuffer.toString() + ending
            ic.commitText(Avro.convert(this, rawText), 1)
            avroBuffer.setLength(0)
        } else if (ending.isNotEmpty()) {
            ic.commitText(if (mode == MODE_AVRO) Avro.convert(this, ending) else ending, 1)
        }
        if (uniJoyHasantaPending) {
            ic.commitText("্", 1)
            uniJoyHasantaPending = false
        }
    }

    private fun pasteClipboard() {
        val clipboard = getSystemService(CLIPBOARD_SERVICE) as ClipboardManager
        val clip = clipboard.primaryClip ?: return
        if (clip.itemCount < 1) return
        val text = clip.getItemAt(0).coerceToText(this)?.toString().orEmpty()
        if (text.isNotEmpty()) {
            finishComposition()
            currentInputConnection?.commitText(text, 1)
        }
    }

    private fun cycleMode(direction: Int) {
        finishComposition()
        mode = (mode + direction + modeNames.size) % modeNames.size
        shift = false
        setInputView(buildKeyboard())
    }
}
