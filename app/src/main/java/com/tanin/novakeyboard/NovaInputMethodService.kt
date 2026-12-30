package com.tanin.novakeyboard

import android.Manifest
import android.content.BroadcastReceiver
import android.content.pm.PackageManager
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.text.InputType
import android.text.SpannableStringBuilder
import android.text.Spanned
import android.text.style.ForegroundColorSpan
import android.text.style.RelativeSizeSpan
import android.text.style.SuperscriptSpan
import android.inputmethodservice.InputMethodService
import android.os.Build
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.util.TypedValue
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.view.inputmethod.EditorInfo
import android.widget.EditText
import android.widget.HorizontalScrollView
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import org.json.JSONArray
import org.json.JSONObject
import java.util.Locale
import java.util.ArrayDeque
import java.util.concurrent.Executors
import java.net.HttpURLConnection
import java.net.URL
import kotlin.math.abs

class NovaInputMethodService : InputMethodService() {
    private var mode = MODE_ENGLISH
    private var shift = false
    private var shouldCapNextEnglish = true
    private var symbolsPage = 0
    private var spaceDownX = 0f
    private var spaceMoved = false
    private val avroBuffer = StringBuilder()
    private var uniJoyHasantaPending = false
    private var emojiVisible = false
    private var clipboardVisible = false
    private var moreVisible = false
    private var suggestionRow: LinearLayout? = null
    private var receiverRegistered = false
    private val clipboardHistory = mutableListOf<String>()
    private val handler = Handler(Looper.getMainLooper())
    private val avroExecutor = Executors.newSingleThreadExecutor { task -> Thread(task, "Nova-Avro-Worker").apply { priority = Thread.NORM_PRIORITY } }
    private val suggestionExecutor = Executors.newSingleThreadExecutor { task -> Thread(task, "Nova-Suggestions").apply { priority = Thread.NORM_PRIORITY } }
    private val correctionExecutor = Executors.newSingleThreadExecutor { task -> Thread(task, "Nova-Autocorrect").apply { priority = Thread.NORM_PRIORITY } }
    private val clipboardExecutor = Executors.newSingleThreadExecutor { task -> Thread(task, "Nova-Clipboard").apply { priority = Thread.NORM_PRIORITY } }
    private val storageExecutor = Executors.newSingleThreadExecutor { task -> Thread(task, "Nova-Storage").apply { priority = Thread.NORM_PRIORITY } }
    private data class AvroWork(val generation: Int, val word: String, val ending: String? = null, val finalizeWord: Boolean = false)
    private val avroWorkLock = Any()
    private var pendingAvroWork: AvroWork? = null
    private var avroWorkerRunning = false
    @Volatile private var avroGeneration = 0
    private var latestAvroSnapshot = ""
    private var avroFinalizing = false
    private var englishCorrectionPending = false
    private var englishCorrectionGeneration = 0
    private val deferredKeyCodes = ArrayDeque<String>()
    private var suggestionGeneration = 0
    private var typingActive = false
    private var voiceActive = false
    private var speechRecognizer: SpeechRecognizer? = null
    private val typingIdle = Runnable { typingActive = false; renderSuggestionRow(emptyList()) }
    private var backspacePressed = false
    private var backspaceLongPressed = false
    private var backspaceGestureHandled = false
    private var backspaceDownX = 0f
    private var backspaceDownAt = 0L
    private var backspaceWordsDeleted = 0
    private var backspaceTapHandled = false
    private data class KeyboardKeyBinding(val code: String, val rowIndex: Int, val view: TextView)
    private val primaryKeyBindings = mutableListOf<KeyboardKeyBinding>()
    private var aiPanelMode = ""
    private var aiSourceText = ""
    private var aiReplaceLength = 0
    private var aiResultText = ""
    private var aiBusy = false
    private var aiQuestion = ""
    private var pendingAvroPreview: String? = null
    private var latestAvroPreview = ""

    private data class Palette(val name: String, val background: Int, val key: Int, val foreground: Int, val accent: Int)
    private val palettes = listOf(
        Palette("Midnight", Color.rgb(23, 25, 31), Color.rgb(52, 57, 67), Color.WHITE, Color.rgb(111, 170, 255)),
        Palette("Ocean", Color.rgb(14, 35, 57), Color.rgb(34, 75, 112), Color.WHITE, Color.rgb(113, 202, 255)),
        Palette("Light", Color.rgb(235, 239, 245), Color.WHITE, Color.rgb(28, 35, 45), Color.rgb(48, 112, 190)),
        Palette("Plum", Color.rgb(34, 26, 42), Color.rgb(76, 58, 91), Color.WHITE, Color.rgb(211, 159, 255)),
        Palette("Forest", Color.rgb(19, 39, 33), Color.rgb(43, 76, 63), Color.WHITE, Color.rgb(117, 216, 160))
    )
    private var themeIndex = 0
    private var keyboardHeight = 105
    private var numberRowEnabled = false
    private var longPressSymbolsEnabled = false
    private var autoCorrectEnabled = true
    private var hapticEnabled = false
    private val palette: Palette get() = palettes[themeIndex]
    private val modeNames = arrayOf("English", "Avro বাংলা", "UniJoy বাংলা")
    private val NOVA_CLIENT_TOKEN = "nova-personal-client-2026-12-v1"

    private val symbolHints = mapOf(
        'q' to "1", 'w' to "2", 'e' to "3", 'r' to "4", 't' to "5",
        'y' to "6", 'u' to "7", 'i' to "8", 'o' to "9", 'p' to "0",
        'a' to "@", 's' to "#", 'd' to "$", 'f' to "%", 'g' to "&",
        'h' to "-", 'j' to "+", 'k' to "(", 'l' to ")",
        'z' to "*", 'x' to "\"", 'c' to "'", 'v' to ":", 'b' to ";",
        'n' to "!", 'm' to "?"
    )
    private val numberHints = mapOf('q' to "1", 'w' to "2", 'e' to "3", 'r' to "4", 't' to "5", 'y' to "6", 'u' to "7", 'i' to "8", 'o' to "9", 'p' to "0")
    private val shiftedSymbols = mapOf(
        '1' to "!", '2' to "@", '3' to "#", '4' to "$", '5' to "%",
        '6' to "^", '7' to "&", '8' to "*", '9' to "(", '0' to ")"
    )
    private val shiftedUniJoyNumbers = mapOf(
        '1' to "!", '2' to "ঁ", '3' to "#", '4' to "৳", '5' to "%",
        '6' to "ঃ", '7' to "ৎ", '8' to "*", '9' to "(", '0' to ")"
    )
    private val symbolPageOne = listOf(
        listOf("1","2","3","4","5","6","7","8","9","0"),
        listOf("@","#","$","%","&","-","+","(",")","/"),
        listOf("=", "*", "\"", "'", ":", ";", "!", "?", KEY_BACKSPACE)
    )
    private val symbolPageTwo = listOf(
        listOf("~","`","|","•","√","π","÷","×","¶","∆"),
        listOf("£","€","¥","৳","¢","^","°","±","≠","≤"),
        listOf("≥","‰","℃","℉","↑","↓","←","→","©",KEY_BACKSPACE)
    )

    private val englishCorrections = mapOf(
        "teh" to "the", "adn" to "and", "thier" to "their", "recieve" to "receive",
        "becuase" to "because", "seperate" to "separate", "definately" to "definitely",
        "occured" to "occurred", "goverment" to "government", "enviroment" to "environment",
        "wich" to "which", "whta" to "what", "taht" to "that", "waht" to "what",
        "dont" to "don't", "doesnt" to "doesn't", "didnt" to "didn't", "cant" to "can't",
        "wont" to "won't", "isnt" to "isn't", "wasnt" to "wasn't", "shouldnt" to "shouldn't",
        "couldnt" to "couldn't", "wouldnt" to "wouldn't", "im" to "I'm", "ive" to "I've",
        "ill" to "I'll", "id" to "I'd", "youre" to "you're", "theyre" to "they're",
        "thats" to "that's", "whats" to "what's", "lets" to "let's", "didnt" to "didn't",
        "becouse" to "because", "begining" to "beginning", "accomodate" to "accommodate",
        "untill" to "until", "freind" to "friend", "acheive" to "achieve", "knowlege" to "knowledge",
        "adress" to "address", "arguement" to "argument", "calender" to "calendar",
        "comming" to "coming", "concious" to "conscious", "curiousity" to "curiosity",
        "embarass" to "embarrass", "existance" to "existence", "fourty" to "forty",
        "grammer" to "grammar", "happend" to "happened", "independant" to "independent",
        "wierd" to "weird", "occassion" to "occasion", "persue" to "pursue",
        "posession" to "possession", "priviledge" to "privilege", "publically" to "publicly",
        "rythm" to "rhythm", "succesful" to "successful", "tommorow" to "tomorrow",
        "truely" to "truly", "usefull" to "useful", "writting" to "writing",
        "alot" to "a lot", "agian" to "again", "becasue" to "because",
        "beleive" to "believe", "buisness" to "business", "dissapear" to "disappear",
        "exagerate" to "exaggerate", "finaly" to "finally", "foriegn" to "foreign",
        "harrass" to "harass", "immediatly" to "immediately", "neccessary" to "necessary",
        "noticable" to "noticeable", "parliment" to "parliament", "refered" to "referred",
        "restaraunt" to "restaurant", "suprise" to "surprise", "tounge" to "tongue"
    )

    private val clipboardManager by lazy { getSystemService(CLIPBOARD_SERVICE) as ClipboardManager }
    private val clipboardListener = ClipboardManager.OnPrimaryClipChangedListener { rememberClipboard() }

    private val suggestionRefresh = Runnable { refreshSuggestionRow(pendingAvroPreview); pendingAvroPreview = null }

    private val deleteRepeat = object : Runnable {
        override fun run() {
            if (!backspacePressed || backspaceGestureHandled) return
            backspaceLongPressed = true

            // Match the familiar Gboard behaviour: a held backspace removes
            // whole words, not one character at a time. The repeat accelerates
            // while held so a full line can be cleared without repeated taps.
            deleteWordBeforeCursor()

            val held = SystemClock.uptimeMillis() - backspaceDownAt
            val delay = when {
                held > 1500L -> 75L
                held > 900L -> 105L
                else -> 155L
            }
            handler.postDelayed(this, delay)
        }
    }

    private val voiceReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            when (intent?.action) {
                ACTION_SETTINGS_CHANGED -> {
                    loadPreferencesAsync(refreshKeyboard = true)
                    loadClipboardHistory()
                }
                VoiceInputActivity.ACTION_VOICE_RESULT -> {
                    val spokenText = intent.getStringExtra(VoiceInputActivity.EXTRA_TEXT)?.trim().orEmpty()
                    if (spokenText.isNotEmpty()) {
                        commitTextAfterComposition(spokenText)
                        Toast.makeText(this@NovaInputMethodService, "Voice text inserted", Toast.LENGTH_SHORT).show()
                    }
                }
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
        private const val KEY_SYMBOLS_MORE = "SYMBOLS_MORE"
        private const val KEY_SPACE = "SPACE"
        private const val KEY_ENTER = "ENTER"
        private const val KEY_EMOJI = "EMOJI"
        private const val KEY_CYCLE_NEXT = "__CYCLE_NEXT__"
        private const val KEY_CYCLE_PREVIOUS = "__CYCLE_PREVIOUS__"
        private const val KEY_COMMIT_TEXT_PREFIX = "__COMMIT_TEXT__:"
        private const val KEY_START_VOICE = "__START_VOICE__"
        private const val PREFS = "nova_keyboard"
        private const val HISTORY_KEY = "clipboard_history"
        const val ACTION_SETTINGS_CHANGED = "com.tanin.novakeyboard.SETTINGS_CHANGED"
    }

    override fun onCreate() {
        super.onCreate()
        loadPreferencesAsync(refreshKeyboard = false)
        loadClipboardHistory()
        // Warm the Avro parser off the UI thread so the first Bangla keystroke
        // does not pay the JavaScript engine's initialisation cost.
        Thread({
            runCatching { Avro.convert(applicationContext, "a") }
            runCatching { AvroDictionary.warmUp() }
            runCatching { BanglaWordDictionary.warmUp(applicationContext) }
        }, "Nova-Keyboard-Warmup").start()
        clipboardManager.addPrimaryClipChangedListener(clipboardListener)
        val filter = IntentFilter(VoiceInputActivity.ACTION_VOICE_RESULT).apply { addAction(ACTION_SETTINGS_CHANGED) }
        if (Build.VERSION.SDK_INT >= 33) {
            registerReceiver(voiceReceiver, filter, Context.RECEIVER_NOT_EXPORTED)
        } else {
            @Suppress("DEPRECATION")
            registerReceiver(voiceReceiver, filter)
        }
        receiverRegistered = true
    }

    override fun onDestroy() {
        handler.removeCallbacks(deleteRepeat)
        handler.removeCallbacks(suggestionRefresh)
        handler.removeCallbacks(typingIdle)
        speechRecognizer?.destroy()
        speechRecognizer = null
        avroGeneration++
        synchronized(avroWorkLock) { pendingAvroWork = null }
        avroExecutor.shutdownNow()
        suggestionExecutor.shutdownNow()
        correctionExecutor.shutdownNow()
        clipboardExecutor.shutdown()
        storageExecutor.shutdown()
        clipboardManager.removePrimaryClipChangedListener(clipboardListener)
        if (receiverRegistered) {
            unregisterReceiver(voiceReceiver)
            receiverRegistered = false
        }
        super.onDestroy()
    }

    private fun loadPreferencesAsync(refreshKeyboard: Boolean) {
        storageExecutor.execute {
            val prefs = getSharedPreferences(PREFS, MODE_PRIVATE)
            val loadedTheme = prefs.getInt("theme", 0).coerceIn(0, palettes.lastIndex)
            val loadedHeight = prefs.getInt("keyboard_height", 105).coerceIn(75, 115)
            val loadedNumbers = prefs.getBoolean("number_row", false)
            val loadedLongPress = prefs.getBoolean("long_press_symbols", false)
            val loadedAutoCorrect = prefs.getBoolean("auto_correct", true)
            val loadedHaptic = prefs.getBoolean("haptic", false)
            handler.post {
                themeIndex = loadedTheme
                keyboardHeight = loadedHeight
                numberRowEnabled = loadedNumbers
                longPressSymbolsEnabled = loadedLongPress
                autoCorrectEnabled = loadedAutoCorrect
                hapticEnabled = loadedHaptic
                if (currentInputConnection != null) setInputView(buildKeyboard())
            }
        }
    }

    override fun onCreateInputView(): View = buildKeyboard()

    override fun onStartInput(attribute: EditorInfo?, restarting: Boolean) {
        super.onStartInput(attribute, restarting)
        typingActive = false
        handler.removeCallbacks(typingIdle)
        avroGeneration++
        synchronized(avroWorkLock) { pendingAvroWork = null }
        avroBuffer.setLength(0)
        latestAvroPreview = ""
        latestAvroSnapshot = ""
        avroFinalizing = false
        englishCorrectionPending = false
        englishCorrectionGeneration++
        deferredKeyCodes.clear()
        uniJoyHasantaPending = false
        val before = currentInputConnection?.getTextBeforeCursor(3, 0)?.toString().orEmpty()
        shouldCapNextEnglish = before.isEmpty() || before.endsWith(". ") || before.endsWith("! ") || before.endsWith("? ") || before.endsWith("\n")
        refreshSuggestionRow()
    }

    override fun onFinishInputView(finishingInput: Boolean) {
        finishComposition()
        super.onFinishInputView(finishingInput)
    }

    private fun dp(value: Int): Int = TypedValue.applyDimension(
        TypedValue.COMPLEX_UNIT_DIP, value.toFloat(), resources.displayMetrics
    ).toInt()

    private fun keyDp(value: Int): Int = dp((value * keyboardHeight / 100f).toInt().coerceAtLeast(1))

    private fun buildKeyboard(): View {
        primaryKeyBindings.clear()
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(3), dp(2), dp(3), dp(2))
            setBackgroundColor(palette.background)
            setMotionEventSplittingEnabled(true)
            clipChildren = false
            clipToPadding = false
        }

        // A single fixed-height strip alternates between actions and candidates.
        val toolbar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setMotionEventSplittingEnabled(true)
        }
        suggestionRow = toolbar
        renderToolbarActions(toolbar)
        root.addView(toolbar, LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT, keyDp(38)
        ))

        if (moreVisible) {
            root.addView(buildMorePanel())
        } else if (clipboardVisible) {
            root.addView(buildClipboardPanel())
        } else if (emojiVisible) {
            root.addView(buildEmojiPanel())
        }
        refreshSuggestionRow()

        if (numberRowEnabled && !symbolsPageIsActive()) {
            // Gboard-style number hints are drawn on the QWERTY row; no separate number row.
        }

        val rows = when {
            symbolsPage == 1 -> symbolPageOne
            symbolsPage == 2 -> symbolPageTwo
            else -> listOf(
                listOf("q","w","e","r","t","y","u","i","o","p"),
                listOf("a","s","d","f","g","h","j","k","l"),
                listOf(KEY_SHIFT,"z","x","c","v","b","n","m",KEY_BACKSPACE)
            )
        }
        rows.forEachIndexed { index, row ->
            val isLast = index == rows.lastIndex
            root.addView(
                buildKeyRow(row, isLast, rowIndex = index),
                LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, keyDp(if (isLast) 52 else 49))
            )
        }

        root.addView(buildBottomRow(), LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT, keyDp(49)
        ))
        return root
    }

    private fun symbolsPageIsActive() = symbolsPage != 0

    private fun renderToolbarActions(row: LinearLayout) {
        row.removeAllViews()
        row.visibility = View.VISIBLE
        row.layoutParams = row.layoutParams?.apply { height = keyDp(38) }
            ?: LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, keyDp(38))
        row.addView(toolbarIconWeighted(R.drawable.ic_grid, "More tools") {
            moreVisible = !moreVisible; clipboardVisible = false; emojiVisible = false
            setInputView(buildKeyboard())
        })
        row.addView(toolbarIconWeighted(R.drawable.ic_settings, "Settings") {
            startActivity(Intent(this@NovaInputMethodService, SettingsActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        })
        row.addView(toolbarIconWeighted(R.drawable.ic_translate, "Live Translate") { openAiPanel("translate") })
        row.addView(toolbarIconWeighted(R.drawable.ic_clipboard, "Clipboard") {
            clipboardVisible = !clipboardVisible; emojiVisible = false; moreVisible = false
            setInputView(buildKeyboard())
        })
        row.addView(toolbarIconWeighted(R.drawable.ic_mic, "Voice typing") { startVoiceInput() })
    }

    private fun toolbarIconWeighted(icon: Int, description: String, action: () -> Unit): View {
        return ImageView(this).apply {
            contentDescription = description
            setImageResource(icon)
            setColorFilter(palette.foreground)
            scaleType = ImageView.ScaleType.FIT_CENTER
            setPadding(dp(9), dp(7), dp(9), dp(7))
            background = roundedDrawable(palette.background, 12f)
            isClickable = true
            isFocusable = true
            setOnClickListener {
                if (hapticEnabled) performHapticFeedback(android.view.HapticFeedbackConstants.KEYBOARD_TAP)
                action()
            }
            layoutParams = LinearLayout.LayoutParams(0, keyDp(38), 1f).apply {
                setMargins(dp(3), dp(2), dp(3), dp(2))
            }
        }
    }

    private fun toolbarGlyph(glyph: String, description: String, action: () -> Unit): View {
        return TextView(this).apply {
            text = glyph
            contentDescription = description
            textSize = if (glyph.length > 1) 17f else 22f
            gravity = Gravity.CENTER
            setTextColor(palette.foreground)
            background = roundedDrawable(palette.key, 12f)
            elevation = dp(2).toFloat()
            isClickable = true
            isFocusable = true
            setOnClickListener {
                if (hapticEnabled) performHapticFeedback(android.view.HapticFeedbackConstants.KEYBOARD_TAP)
                action()
            }
            layoutParams = LinearLayout.LayoutParams(0, keyDp(38), 1f).apply {
                setMargins(dp(3), dp(2), dp(3), dp(2))
            }
        }
    }

    private fun toolbarIcon(icon: Int, description: String, action: () -> Unit): View {
        return ImageView(this).apply {
            contentDescription = description
            setImageResource(icon)
            setColorFilter(palette.foreground)
            scaleType = ImageView.ScaleType.FIT_CENTER
            setPadding(dp(8), dp(5), dp(8), dp(5))
            background = roundedDrawable(palette.key)
            isClickable = true
            setOnClickListener {
                if (hapticEnabled) performHapticFeedback(android.view.HapticFeedbackConstants.KEYBOARD_TAP)
                action()
            }
            layoutParams = LinearLayout.LayoutParams(keyDp(34), keyDp(29)).apply {
                setMargins(dp(2), 0, dp(2), dp(2))
            }
        }
    }

    private fun backspaceIcon(): View {
        return ImageView(this).apply {
            contentDescription = "Backspace"
            setImageResource(R.drawable.ic_backspace)
            setColorFilter(palette.foreground)
            scaleType = ImageView.ScaleType.FIT_CENTER
            setPadding(dp(8), dp(6), dp(8), dp(6))
            background = roundedDrawable(palette.key)
        }
    }

    private fun buildMorePanel(): View {
        val outer = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        val strip = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER }
        listOf(
            "Grammar" to { openAiPanel("grammar") },
            "AI Ask" to { openAiPanel("ask") },
            "Translate" to { openAiPanel("translate") },
            "Settings" to { startActivity(Intent(this@NovaInputMethodService, SettingsActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) },
            "Theme" to { themeIndex = (themeIndex + 1) % palettes.size; saveTheme(); setInputView(buildKeyboard()) }
        ).forEach { (label, action) ->
            strip.addView(keyView(label, 10f, pressOnDown = true, action = action), LinearLayout.LayoutParams(0, keyDp(38), 1f).apply {
                setMargins(dp(1), dp(2), dp(1), dp(2))
            })
        }
        outer.addView(strip)
        if (aiPanelMode.isNotEmpty()) outer.addView(buildAiPanelContent())
        return outer
    }

    private fun openAiPanel(action: String) {
        val ic = currentInputConnection
        val selected = runCatching { ic?.getSelectedText(0)?.toString().orEmpty() }.getOrDefault("")
        val before = if (selected.isBlank()) runCatching { ic?.getTextBeforeCursor(500, 0)?.toString().orEmpty() }.getOrDefault("") else ""
        aiSourceText = if (selected.isNotBlank()) selected else if (action == "grammar") {
            val boundary = maxOf(before.lastIndexOf('.'), before.lastIndexOf('!'), before.lastIndexOf('?'), before.lastIndexOf('\n'))
            before.substring(boundary + 1).trim()
        } else if (action == "translate") before.trim() else ""
        aiReplaceLength = if (selected.isNotBlank()) selected.length else if (action == "ask") 0 else aiSourceText.length
        aiQuestion = ""
        aiResultText = ""
        aiPanelMode = action
        aiBusy = false
        moreVisible = true
        clipboardVisible = false
        emojiVisible = false
        setInputView(buildKeyboard())
    }

    private fun buildAiPanelContent(): View {
        val panel = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(8), dp(5), dp(8), dp(7))
            background = roundedDrawable(palette.key, 14f)
        }
        val heading = when (aiPanelMode) {
            "grammar" -> "✦ Grammar Fix"
            "translate" -> "文A  Live Translate"
            else -> "✦ Nova AI Ask"
        }
        panel.addView(TextView(this).apply {
            text = heading
            textSize = 13f
            setTypeface(typeface, Typeface.BOLD)
            setTextColor(palette.accent)
        })
        if (aiPanelMode == "ask") {
            val question = EditText(this).apply {
                setText(aiQuestion)
                hint = "Ask Nova AI…"
                textSize = 13f
                setTextColor(palette.foreground)
                setHintTextColor(palette.foreground and 0x66FFFFFF)
                setSingleLine(false)
                maxLines = 2
                setPadding(dp(8), dp(4), dp(8), dp(4))
                background = roundedDrawable(palette.background, 8f)
            }
            panel.addView(question, LinearLayout.LayoutParams(-1, keyDp(48)))
            panel.addView(keyView(if (aiBusy) "Thinking…" else "Ask Nova", 12f) {
                if (!aiBusy) {
                    aiQuestion = question.text.toString().trim()
                    if (aiQuestion.isNotBlank()) runAiRequest()
                }
            }, LinearLayout.LayoutParams(-1, keyDp(34)).apply { topMargin = dp(4) })
        } else {
            panel.addView(TextView(this).apply {
                text = aiSourceText.ifBlank { "Select text in the app or type a sentence first." }
                textSize = 12f
                setTextColor(palette.foreground)
                maxLines = 3
                setPadding(0, dp(4), 0, dp(4))
            })
            val actionLabel = when (aiPanelMode) { "grammar" -> "Fix grammar"; else -> "Translate to " + if (mode == MODE_ENGLISH) "Bangla" else "English" }
            panel.addView(keyView(if (aiBusy) "Working…" else actionLabel, 12f) {
                if (!aiBusy && aiSourceText.isNotBlank()) runAiRequest()
            }, LinearLayout.LayoutParams(-1, keyDp(34)))
        }
        if (aiResultText.isNotBlank()) {
            panel.addView(TextView(this).apply {
                text = aiResultText
                textSize = 12f
                setTextColor(palette.foreground)
                setPadding(0, dp(5), 0, dp(5))
            })
            panel.addView(keyView("Apply result", 12f) { applyAiResult() }, LinearLayout.LayoutParams(-1, keyDp(34)))
        }
        if (aiBusy) panel.addView(TextView(this).apply {
            text = "Connecting securely to Nova AI…"
            textSize = 10f
            setTextColor(palette.accent)
        })
        return panel
    }

    private fun runAiRequest() {
        val action = aiPanelMode
        val source = if (action == "ask") aiQuestion else aiSourceText
        if (source.isBlank()) return
        aiBusy = true
        aiResultText = ""
        setInputView(buildKeyboard())
        Thread({
            val result = runCatching {
                val connection = (URL("https://nova-ai.current-affairs-bd-tanin.workers.dev/api").openConnection() as HttpURLConnection)
                connection.requestMethod = "POST"
                connection.connectTimeout = 12000
                connection.readTimeout = 35000
                connection.doOutput = true
                connection.setRequestProperty("Content-Type", "application/json; charset=utf-8")
                connection.setRequestProperty("X-Nova-Client", NOVA_CLIENT_TOKEN)
                val body = JSONObject().put("action", action).put("text", source)
                    .put("targetLanguage", if (mode == MODE_ENGLISH) "bn" else "en")
                if (action == "ask") body.put("question", source)
                connection.outputStream.use { it.write(body.toString().toByteArray(Charsets.UTF_8)) }
                val stream = if (connection.responseCode in 200..299) connection.inputStream else connection.errorStream
                val response = stream.bufferedReader().use { it.readText() }
                connection.disconnect()
                val json = JSONObject(response)
                if (json.optBoolean("success")) json.optString("result")
                else throw IllegalStateException(json.optString("error", "AI service unavailable"))
            }.getOrElse { "Could not connect: ${it.message ?: "please try again"}" }
            handler.post {
                aiBusy = false
                aiResultText = result
                if (moreVisible && aiPanelMode == action) setInputView(buildKeyboard())
            }
        }, "Nova-AI-Request").start()
    }

    private fun applyAiResult() {
        if (aiResultText.isBlank()) return
        val ic = currentInputConnection ?: return
        if (aiPanelMode != "ask" && aiReplaceLength > 0) {
            val selected = runCatching { ic.getSelectedText(0)?.length ?: 0 }.getOrDefault(0)
            if (selected == 0) ic.deleteSurroundingText(aiReplaceLength, 0)
        }
        ic.commitText(aiResultText, 1)
        aiPanelMode = ""
        aiResultText = ""
        aiSourceText = ""
        aiReplaceLength = 0
        moreVisible = false
        setInputView(buildKeyboard())
    }

    private fun buildClipboardPanel(): View {
        val outer = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        outer.addView(TextView(this).apply {
            text = "Recent clipboard · kept on this device"
            textSize = 10f
            setTextColor(palette.foreground)
            setPadding(dp(5), dp(2), dp(5), dp(2))
        })
        val scroller = HorizontalScrollView(this).apply { isHorizontalScrollBarEnabled = false }
        val strip = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        clipboardHistory.take(10).forEach { item ->
            strip.addView(keyView(item.replace("\n", " ").take(22), 11f) {
                commitTextAfterComposition(item)
                clipboardVisible = false
                setInputView(buildKeyboard())
            }, LinearLayout.LayoutParams(dp(92), keyDp(37)).apply { setMargins(dp(2), 0, dp(2), 0) })
        }
        if (clipboardHistory.isEmpty()) {
            strip.addView(TextView(this).apply {
                text = "No copied text yet"
                textSize = 11f
                setTextColor(palette.foreground)
                gravity = Gravity.CENTER
            }, LinearLayout.LayoutParams(dp(150), keyDp(37)))
        }
        strip.addView(keyView("Clear", 11f) {
            clipboardHistory.clear()
            persistClipboardHistory()
            setInputView(buildKeyboard())
        }, LinearLayout.LayoutParams(dp(60), keyDp(37)))
        scroller.addView(strip)
        outer.addView(scroller)
        return outer
    }

    private fun buildEmojiPanel(): View {
        val scroller = HorizontalScrollView(this).apply { isHorizontalScrollBarEnabled = false }
        val strip = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        listOf("😀","😂","🥰","😍","😊","😎","😭","🙏","❤️","👍","🔥","✨","🎉","🙂","😉","🤔","✅","🎯").forEach { emoji ->
            strip.addView(keyView(emoji) {
                commitTextAfterComposition(emoji)
                emojiVisible = false
                setInputView(buildKeyboard())
            }, LinearLayout.LayoutParams(keyDp(39), keyDp(37)).apply { setMargins(dp(1), 0, dp(1), 0) })
        }
        scroller.addView(strip)
        return scroller
    }

    private fun buildKeyRow(codes: List<String>, isLast: Boolean, compact: Boolean = false, rowIndex: Int = 0): View {
        val line = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            setMotionEventSplittingEnabled(true)
            clipChildren = false
            clipToPadding = false
            // Match Gboard's staggered QWERTY geometry: the home row is inset.
            val inset = when (rowIndex) { 1 -> dp(17); else -> dp(2) }
            setPadding(inset, 0, inset, 0)
        }
        codes.forEach { code ->
            val special = code == KEY_SHIFT || code == KEY_BACKSPACE
            val displayed = keyboardKeyLabel(code)
            val supportsLongPress = !special && code.length == 1 && code[0].isLetter() && longPressSymbolsEnabled
            val view: View = if (code == KEY_BACKSPACE) backspaceIcon() else
                keyView(displayed, if (compact) 12f else 17f, pressOnDown = !supportsLongPress) { press(code) }
            if (view is TextView && code != KEY_BACKSPACE) primaryKeyBindings.add(KeyboardKeyBinding(code, rowIndex, view))
            if (code == KEY_BACKSPACE) attachBackspaceGestures(view)
            if (!special && code.length == 1 && code[0].isLetter() && symbolsPage == 0) {
                val textView = view as TextView
                if (longPressSymbolsEnabled) {
                    textView.setOnLongClickListener {
                        if (hapticEnabled) textView.performHapticFeedback(android.view.HapticFeedbackConstants.KEYBOARD_TAP)
                        commitTextAfterComposition(symbolHints[code[0]] ?: "")
                        true
                    }
                }
                val hint = symbolHints[code[0]]
                if (hint != null && longPressSymbolsEnabled) applySymbolHint(textView, displayed, hint)
                else if (rowIndex == 0 && mode == MODE_ENGLISH) applySymbolHint(textView, displayed, numberHints[code[0]] ?: "")
            }
            val weight = when {
                code == KEY_SHIFT || code == KEY_BACKSPACE -> 1.35f
                else -> 1f
            }
            line.addView(view, LinearLayout.LayoutParams(0, keyDp(if (compact) 23 else 40), weight).apply {
                // Visible separation gives every key its own tactile target, like Gboard.
                setMargins(dp(2), dp(2), dp(2), dp(2))
            })
        }
        return line
    }

    private fun attachBackspaceGestures(view: View) {
        view.setOnTouchListener { _, event ->
            when (event.action) {
                MotionEvent.ACTION_DOWN -> {
                    backspacePressed = true
                    backspaceLongPressed = false
                    backspaceGestureHandled = false
                    backspaceTapHandled = false
                    backspaceDownX = event.rawX
                    backspaceDownAt = SystemClock.uptimeMillis()
                    backspaceWordsDeleted = 0
                    backspace()
                    backspaceTapHandled = true
                    handler.removeCallbacks(deleteRepeat)
                    handler.postDelayed(deleteRepeat, 360L)
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    val delta = event.rawX - backspaceDownX
                    if (delta < -dp(26)) {
                        backspaceGestureHandled = true
                        backspacePressed = false
                        handler.removeCallbacks(deleteRepeat)
                        val requestedWords = (abs(delta) / dp(34)).toInt().coerceAtLeast(1).coerceAtMost(12)
                        while (backspaceWordsDeleted < requestedWords) {
                            deleteWordBeforeCursor()
                            backspaceWordsDeleted++
                        }
                    }
                    true
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    backspacePressed = false
                    handler.removeCallbacks(deleteRepeat)
                    if (event.action == MotionEvent.ACTION_UP && !backspaceLongPressed &&
                        !backspaceGestureHandled && !backspaceTapHandled) backspace()
                    true
                }
                else -> true
            }
        }
    }

    private fun buildBottomRow(): View {
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            setMotionEventSplittingEnabled(true)
        }
        val keys = listOf(KEY_SYMBOLS, ",", KEY_EMOJI, KEY_SPACE, ".", KEY_ENTER)
        keys.forEach { code ->
            val label = when (code) {
                KEY_SYMBOLS -> if (symbolsPage == 0) "?123" else if (symbolsPage == 1) "=\\<" else "ABC"
                KEY_EMOJI -> "☺"
                KEY_SPACE -> when (mode) { MODE_ENGLISH -> "English"; MODE_AVRO -> "Avro"; else -> "UniJoy" }
                KEY_ENTER -> enterLabel()
                else -> code
            }
            val weight = when (code) {
                KEY_SPACE -> 4.5f
                KEY_SYMBOLS, KEY_ENTER -> 1.3f
                KEY_EMOJI -> 1.05f
                else -> 0.8f
            }
            val view: View = if (code == KEY_EMOJI) emojiIcon() else keyView(label, when (code) { KEY_ENTER -> 25f; KEY_SPACE -> 11f; else -> 16f }) { press(code) }
            if (code == KEY_ENTER && view is TextView) {
                view.background = roundedDrawable(palette.accent, 22f)
                view.setTextColor(Color.WHITE)
                view.typeface = Typeface.create("sans-serif", Typeface.BOLD)
            }
            if (code == KEY_SPACE) attachSpaceGestures(view as TextView)
            row.addView(view, LinearLayout.LayoutParams(0, keyDp(40), weight).apply {
                setMargins(dp(2), dp(2), dp(2), dp(2))
            })
        }
        return row
    }

    private fun emojiIcon(): View {
        return ImageView(this).apply {
            contentDescription = "Emoji"
            setImageResource(R.drawable.ic_emoji)
            setColorFilter(palette.foreground)
            scaleType = ImageView.ScaleType.FIT_CENTER
            setPadding(dp(7), dp(5), dp(7), dp(5))
            background = roundedDrawable(palette.key)
            isClickable = true
            setOnClickListener {
                if (hapticEnabled) performHapticFeedback(android.view.HapticFeedbackConstants.KEYBOARD_TAP)
                press(KEY_EMOJI)
            }
        }
    }

    private fun enterLabel(): String {
        return when (currentInputEditorInfo?.imeOptions?.and(EditorInfo.IME_MASK_ACTION)) {
            EditorInfo.IME_ACTION_GO -> "Go"
            EditorInfo.IME_ACTION_SEARCH -> "⌕"
            EditorInfo.IME_ACTION_SEND -> "➤"
            EditorInfo.IME_ACTION_NEXT -> "→"
            EditorInfo.IME_ACTION_DONE -> "✓"
            else -> "↵"
        }
    }

    private fun attachSpaceGestures(view: TextView) {
        view.setOnTouchListener { _, event ->
            when (event.action) {
                MotionEvent.ACTION_DOWN -> {
                    spaceDownX = event.rawX
                    spaceMoved = false
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    if (abs(event.rawX - spaceDownX) > dp(18)) spaceMoved = true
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

    private fun roundedDrawable(color: Int, radius: Float = 7f) = GradientDrawable().apply {
        setColor(color)
        cornerRadius = dp(radius.toInt().coerceAtLeast(1)).toFloat()
        alpha = 255
    }

    private fun applySymbolHint(view: TextView, label: String, hint: String) {
        val text = SpannableStringBuilder(label).append(" ").append(hint)
        val start = label.length + 1
        text.setSpan(RelativeSizeSpan(0.55f), start, text.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
        text.setSpan(SuperscriptSpan(), start, text.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
        text.setSpan(ForegroundColorSpan(palette.accent), start, text.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
        view.text = text
    }

    private fun keyLabel(code: String): String = when (code) {
        KEY_SHIFT -> "⇧"
        KEY_BACKSPACE -> "⌫"
        else -> when {
            shift && code.length == 1 && code[0].isDigit() ->
                if (mode == MODE_UNIJOY) shiftedUniJoyNumbers[code[0]] ?: code else shiftedSymbols[code[0]] ?: code
            shift && code.length == 1 && code[0].isLetter() -> code.uppercase(Locale.ROOT)
            else -> code
        }
    }

    private fun keyboardKeyLabel(code: String): String {
        val special = code == KEY_SHIFT || code == KEY_BACKSPACE
        return if (!special && mode == MODE_UNIJOY && code.length == 1 && code[0].isDigit() && symbolsPage == 0) {
            if (shift) shiftedUniJoyNumbers[code[0]] ?: UniJoy.map(code[0]) else UniJoy.map(code[0])
        } else if (!special && mode == MODE_UNIJOY && code.length == 1 && code[0].isLetter() && symbolsPage == 0) {
            UniJoy.map(if (shift) code.uppercase(Locale.ROOT)[0] else code[0])
        } else keyLabel(code)
    }

    private fun updateKeyboardLabels() {
        primaryKeyBindings.forEach { binding ->
            val displayed = keyboardKeyLabel(binding.code)
            binding.view.text = displayed
            val hint = when {
                binding.code.length == 1 && binding.code[0].isLetter() &&
                    binding.rowIndex == 0 && mode == MODE_ENGLISH -> numberHints[binding.code[0]]
                binding.code.length == 1 && binding.code[0].isLetter() &&
                    longPressSymbolsEnabled -> symbolHints[binding.code[0]]
                else -> null
            }
            if (hint != null) applySymbolHint(binding.view, displayed, hint)
        }
    }

    private fun keyView(
        label: String,
        size: Float = 17f,
        pressOnDown: Boolean = true,
        action: () -> Unit
    ): TextView {
        return TextView(this).apply {
            text = label
            textSize = size * keyboardHeight / 100f
            gravity = Gravity.CENTER
            setTextColor(palette.foreground)
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
            background = roundedDrawable(palette.key)
            elevation = 0f
            stateListAnimator = null
            isSoundEffectsEnabled = false
            isClickable = true
            isFocusable = true
            if (pressOnDown) {
                // Highlight immediately, but commit only on a valid release.
                // This prevents a finger sliding across neighbouring keys from
                // registering an unintended character.
                setOnClickListener {
                    action()
                    if (hapticEnabled) post {
                        if (isAttachedToWindow) performHapticFeedback(android.view.HapticFeedbackConstants.KEYBOARD_TAP)
                    }
                }
                setOnTouchListener { target, event ->
                    when (event.actionMasked) {
                        MotionEvent.ACTION_DOWN -> {
                            target.isPressed = true
                            true
                        }
                        MotionEvent.ACTION_MOVE -> {
                            val inside = event.x >= -dp(13) && event.x <= target.width + dp(13) &&
                                event.y >= -dp(13) && event.y <= target.height + dp(13)
                            target.isPressed = inside
                            true
                        }
                        MotionEvent.ACTION_UP -> {
                            val shouldClick = target.isPressed
                            target.isPressed = false
                            if (shouldClick) target.performClick()
                            true
                        }
                        MotionEvent.ACTION_CANCEL -> { target.isPressed = false; true }
                        else -> true
                    }
                }
            } else {
                setOnClickListener {
                    action()
                    if (hapticEnabled) post {
                        if (isAttachedToWindow) performHapticFeedback(android.view.HapticFeedbackConstants.KEYBOARD_TAP)
                    }
                }
            }
        }
    }

    private fun scheduleSuggestionRefresh(avroPreview: String? = null) {
        pendingAvroPreview = avroPreview
        typingActive = true
        handler.removeCallbacks(typingIdle)
        handler.postDelayed(typingIdle, 1100L)
        handler.removeCallbacks(suggestionRefresh)
        handler.postDelayed(suggestionRefresh, 70L)
    }

    private fun refreshSuggestionRow(avroPreview: String? = null) {
        val row = suggestionRow ?: return
        val modeSnapshot = mode
        val wordSnapshot = avroBuffer.toString()
        val previewSnapshot = avroPreview ?: latestAvroPreview
        val englishBefore = if (modeSnapshot == MODE_ENGLISH && shouldAutoCorrect()) {
            currentInputConnection?.getTextBeforeCursor(80, 0)?.toString().orEmpty()
        } else ""
        val banglaBefore = if (modeSnapshot == MODE_UNIJOY) {
            currentInputConnection?.getTextBeforeCursor(80, 0)?.toString().orEmpty()
        } else ""
        val generation = ++suggestionGeneration
        suggestionExecutor.execute {
            val suggestions = when {
                modeSnapshot == MODE_AVRO && wordSnapshot.isNotEmpty() ->
                    (listOf(previewSnapshot) + AvroDictionary.suggest(wordSnapshot)).filter { it.isNotBlank() }.distinct().take(3)
                modeSnapshot == MODE_UNIJOY && banglaBefore.isNotEmpty() -> {
                    val word = Regex("([\\u0980-\\u09FF]+)$").find(banglaBefore)?.groupValues?.get(1).orEmpty()
                    if (word.length >= 2) BanglaWordDictionary.suggest(this@NovaInputMethodService, word, 3) else emptyList()
                }
                modeSnapshot == MODE_ENGLISH && englishBefore.isNotEmpty() -> {
                    val word = Regex("([A-Za-z']+)$").find(englishBefore)?.groupValues?.get(1).orEmpty()
                    val correction = englishCorrections[word.lowercase(Locale.ROOT)]
                    if (word.isNotEmpty() && correction != null) listOf(word, correction) else emptyList()
                }
                else -> emptyList()
            }
            handler.post {
                if (generation != suggestionGeneration || row !== suggestionRow) return@post
                renderSuggestionRow(suggestions)
            }
        }
    }

    private fun renderSuggestionRow(suggestions: List<String>) {
        val row = suggestionRow ?: return
        if (suggestions.isEmpty() && !typingActive) {
            renderToolbarActions(row)
            return
        }
        row.removeAllViews()
        row.visibility = View.VISIBLE
        row.layoutParams = row.layoutParams.apply { height = keyDp(38) }
        suggestions.forEach { candidate ->
            row.addView(keyView(candidate, 13f) {
                when (mode) {
                    MODE_AVRO -> commitAvroCandidate(candidate)
                    MODE_UNIJOY -> commitBanglaSuggestion(candidate)
                    else -> commitEnglishSuggestion(candidate)
                }
            }, LinearLayout.LayoutParams(0, keyDp(34), 1f).apply { setMargins(dp(2), dp(2), dp(2), dp(2)) })
        }
    }
    private fun commitEnglishSuggestion(candidate: String) {
        val ic = currentInputConnection ?: return
        val before = ic.getTextBeforeCursor(100, 0)?.toString().orEmpty()
        val word = Regex("([A-Za-z']+)$").find(before)?.groupValues?.get(1) ?: return
        ic.deleteSurroundingText(word.length, 0)
        ic.commitText(candidate, 1)
        refreshSuggestionRow()
    }

    private fun commitBanglaSuggestion(candidate: String) {
        val ic = currentInputConnection ?: return
        val before = ic.getTextBeforeCursor(100, 0)?.toString().orEmpty()
        val word = Regex("([\\u0980-\\u09FF]+)$").find(before)?.groupValues?.get(1) ?: return
        ic.deleteSurroundingText(word.length, 0)
        ic.commitText(candidate, 1)
        refreshSuggestionRow()
    }

    private fun commitAvroCandidate(candidate: String) {
        val ic = currentInputConnection ?: return
        avroGeneration++
        synchronized(avroWorkLock) { pendingAvroWork = null }
        avroBuffer.setLength(0)
        latestAvroPreview = ""
        latestAvroSnapshot = ""
        ic.commitText(candidate, 1)
        refreshSuggestionRow()
    }

    private fun press(code: String) {
        if (avroFinalizing || englishCorrectionPending) {
            if (deferredKeyCodes.size < 128) deferredKeyCodes.addLast(code)
            return
        }
        if (code == KEY_CYCLE_NEXT) { cycleMode(1); return }
        if (code == KEY_CYCLE_PREVIOUS) { cycleMode(-1); return }
        if (code == KEY_START_VOICE) { launchVoiceInput(); return }
        if (code.startsWith(KEY_COMMIT_TEXT_PREFIX)) {
            currentInputConnection?.commitText(code.removePrefix(KEY_COMMIT_TEXT_PREFIX), 1)
            return
        }
        val ic = currentInputConnection ?: return
        when (code) {
            KEY_SHIFT -> { shift = !shift; updateKeyboardLabels(); return }
            KEY_SYMBOLS -> {
                symbolsPage = when (symbolsPage) { 0 -> 1; 1 -> 2; else -> 0 }
                shift = false
                setInputView(buildKeyboard())
                return
            }
            KEY_EMOJI -> {
                emojiVisible = !emojiVisible
                clipboardVisible = false
                moreVisible = false
                setInputView(buildKeyboard())
                return
            }
            KEY_SPACE -> {
                finishComposition(" ")
                val wasShifted = shift
                shift = false
                if (wasShifted) updateKeyboardLabels()
                return
            }
            KEY_BACKSPACE -> { backspace(); return }
            KEY_ENTER -> {
                finishComposition()
                if (avroFinalizing || englishCorrectionPending) {
                    if (deferredKeyCodes.size < 128) deferredKeyCodes.addLast(KEY_ENTER)
                    return
                }
                val action = currentInputEditorInfo?.imeOptions?.and(EditorInfo.IME_MASK_ACTION)
                    ?: EditorInfo.IME_ACTION_NONE
                if (action == EditorInfo.IME_ACTION_NONE || action == EditorInfo.IME_ACTION_UNSPECIFIED) {
                    ic.commitText("\n", 1)
                } else ic.performEditorAction(action)
                val wasShifted = shift
                shift = false
                if (wasShifted) updateKeyboardLabels()
                return
            }
        }

        if (code == KEY_SYMBOLS_MORE) {
            symbolsPage = 2
            setInputView(buildKeyboard())
            return
        }
        if (code == "ABC") {
            symbolsPage = 0
            shift = false
            setInputView(buildKeyboard())
            return
        }

        val typed = when {
            shift && code.length == 1 && code[0].isDigit() ->
                if (mode == MODE_UNIJOY) shiftedUniJoyNumbers[code[0]] ?: code else shiftedSymbols[code[0]] ?: code
            shift && code.length == 1 && code[0].isLetter() -> code.uppercase(Locale.ROOT)
            else -> code
        }
        if (symbolsPage == 0 && typed.length == 1 && typed[0].isLetter()) {
            when (mode) {
                MODE_AVRO -> typeAvro(typed)
                MODE_UNIJOY -> typeUniJoy(typed[0])
                else -> {
                    ic.commitText(englishCaseAdjusted(typed), 1)
                    scheduleSuggestionRefresh()
                }
            }
        } else if (symbolsPage == 0 && mode == MODE_UNIJOY && typed.length == 1 && typed[0].isDigit()) {
            finishComposition(UniJoy.map(typed[0]))
        } else finishComposition(typed)

        if (shift) {
            shift = false
            updateKeyboardLabels()
        }
    }

    private fun englishCaseAdjusted(value: String): String {
        if (value.length != 1 || !value[0].isLetter()) return value
        val result = if (shouldCapNextEnglish && value[0].isLowerCase()) value.uppercase(Locale.ROOT) else value
        shouldCapNextEnglish = false
        return result
    }

    private fun typeAvro(value: String) {
        if (currentInputConnection == null) return
        avroBuffer.append(value)
        updateAvroCompositionAsync()
    }

    // Rhino/Avro parsing can be expensive. Never run it on Android's main/UI
    // thread: doing so blocks touch dispatch and makes neighbouring taps vanish.
    private fun updateAvroCompositionAsync() {
        val snapshot = avroBuffer.toString()
        enqueueAvroWork(AvroWork(++avroGeneration, snapshot))
    }

    private fun enqueueAvroWork(work: AvroWork) {
        synchronized(avroWorkLock) {
            pendingAvroWork = work
            if (!avroWorkerRunning) {
                avroWorkerRunning = true
                avroExecutor.execute { drainAvroWork() }
            }
        }
    }

    private fun drainAvroWork() {
        while (true) {
            val work = synchronized(avroWorkLock) {
                val next = pendingAvroWork
                pendingAvroWork = null
                if (next == null) {
                    avroWorkerRunning = false
                    return
                }
                next
            }
            val converted = runCatching { Avro.convert(applicationContext, work.word) }.getOrDefault(work.word)
            handler.post {
                if (work.generation != avroGeneration || mode != MODE_AVRO) return@post
                if (work.finalizeWord) {
                    currentInputConnection?.commitText(converted + work.ending.orEmpty(), 1)
                    avroFinalizing = false
                    latestAvroPreview = ""
                    latestAvroSnapshot = ""
                    refreshSuggestionRow()
                    drainDeferredKeyCodes()
                } else if (work.word == avroBuffer.toString()) {
                    latestAvroPreview = converted
                    latestAvroSnapshot = work.word
                    currentInputConnection?.setComposingText(converted, 1)
                    scheduleSuggestionRefresh(converted)
                }
            }
        }
    }
    private fun typeUniJoy(key: Char) {
        val ic = currentInputConnection ?: return
        if (uniJoyHasantaPending) {
            if (UniJoy.isVowelSignKey(key)) ic.commitText(UniJoy.independentVowel(key), 1)
            else if (key == 'g') ic.commitText("্‌", 1)
            else ic.commitText("্" + UniJoy.map(key), 1)
            uniJoyHasantaPending = false
            return
        }
        if (key == 'g') {
            uniJoyHasantaPending = true
        } else {
            val before = ic.getTextBeforeCursor(4, 0)?.toString().orEmpty()
            ic.commitText(UniJoy.mapForContext(key, before), 1)
        }
        scheduleSuggestionRefresh()
    }

    private fun backspace() {
        if (avroFinalizing || englishCorrectionPending) {
            if (deferredKeyCodes.size < 128) deferredKeyCodes.addLast(KEY_BACKSPACE)
            return
        }
        val ic = currentInputConnection ?: return
        val selected = ic.getSelectedText(0)?.length ?: 0
        if (selected > 0) {
            ic.commitText("", 1)
            return
        }
        when {
            mode == MODE_AVRO && avroBuffer.isNotEmpty() -> {
                avroBuffer.deleteCharAt(avroBuffer.length - 1)
                if (avroBuffer.isEmpty()) {
                    avroGeneration++
                    latestAvroPreview = ""
                    latestAvroSnapshot = ""
                    synchronized(avroWorkLock) { pendingAvroWork = null }
                    ic.setComposingText("", 1)
                    ic.finishComposingText()
                    refreshSuggestionRow("")
                } else updateAvroCompositionAsync()
            }
            mode == MODE_UNIJOY && uniJoyHasantaPending -> uniJoyHasantaPending = false
            else -> {
                if (Build.VERSION.SDK_INT >= 24) ic.deleteSurroundingTextInCodePoints(1, 0)
                else ic.deleteSurroundingText(1, 0)
            }
        }
    }

    private fun deleteWordBeforeCursor() {
        if (avroFinalizing || englishCorrectionPending) {
            backspacePressed = false
            handler.removeCallbacks(deleteRepeat)
            if (deferredKeyCodes.size < 128) deferredKeyCodes.addLast(KEY_BACKSPACE)
            return
        }
        val ic = currentInputConnection ?: return
        if ((ic.getSelectedText(0)?.length ?: 0) > 0) {
            ic.commitText("", 1)
            avroGeneration++
            synchronized(avroWorkLock) { pendingAvroWork = null }
            avroBuffer.setLength(0)
            latestAvroPreview = ""
            latestAvroSnapshot = ""
            refreshSuggestionRow("")
            return
        }
        if (avroBuffer.isNotEmpty()) {
            avroGeneration++
            synchronized(avroWorkLock) { pendingAvroWork = null }
            ic.setComposingText("", 1)
            ic.finishComposingText()
            avroBuffer.setLength(0)
            latestAvroPreview = ""
            latestAvroSnapshot = ""
            refreshSuggestionRow("")
        }
        val before = ic.getTextBeforeCursor(240, 0)?.toString().orEmpty()
        if (before.isEmpty()) return
        var index = before.length
        // Remove trailing spaces, then the previous Unicode letter/number word.
        while (index > 0) {
            val cp = before.codePointBefore(index)
            if (!Character.isWhitespace(cp)) break
            index -= Character.charCount(cp)
        }
        val wordEnd = index
        while (index > 0) {
            val cp = before.codePointBefore(index)
            if (!Character.isLetterOrDigit(cp) && cp != '_'.code && cp != '\''.code && cp != 0x2019) break
            index -= Character.charCount(cp)
        }
        if (index == wordEnd && index > 0) {
            val cp = before.codePointBefore(index)
            index -= Character.charCount(cp)
        }
        val deleteChars = before.length - index
        if (deleteChars > 0) ic.deleteSurroundingText(deleteChars, 0)
    }

    private fun finishComposition(ending: String = "") {
        val ic = currentInputConnection ?: return
        if (mode == MODE_AVRO && avroBuffer.isNotEmpty()) {
            val word = avroBuffer.toString()
            val cached = if (latestAvroSnapshot == word) latestAvroPreview else null
            val generation = ++avroGeneration
            synchronized(avroWorkLock) { pendingAvroWork = null }
            avroBuffer.setLength(0)
            latestAvroPreview = ""
            latestAvroSnapshot = ""
            if (cached != null) {
                ic.commitText(cached + ending, 1)
            } else {
                avroFinalizing = true
                enqueueAvroWork(AvroWork(generation, word, ending, finalizeWord = true))
                return
            }
            refreshSuggestionRow()
            return
        }
        if (uniJoyHasantaPending) {
            ic.commitText("্", 1)
            uniJoyHasantaPending = false
        }
        if (ending.isNotEmpty()) {
            val shouldCheck = ending in listOf(" ", ".", ",", "!", "?", ";", ":")
            if (mode == MODE_ENGLISH && shouldAutoCorrect() && shouldCheck) {
                val before = ic.getTextBeforeCursor(100, 0)?.toString().orEmpty()
                val generation = ++englishCorrectionGeneration
                englishCorrectionPending = true
                correctionExecutor.execute {
                    val match = Regex("([A-Za-z']+)$").find(before)
                    val original = match?.groupValues?.get(1).orEmpty()
                    val correction = englishCorrections[original.lowercase(Locale.ROOT)]
                    val replacement = if (correction != null && original.firstOrNull()?.isUpperCase() == true) {
                        correction.replaceFirstChar { it.uppercase(Locale.ROOT) }
                    } else correction
                    handler.post {
                        if (generation != englishCorrectionGeneration) return@post
                        val active = currentInputConnection
                        if (active != null && replacement != null && original.isNotEmpty()) {
                            active.deleteSurroundingText(original.length, 0)
                            active.commitText(replacement, 1)
                        }
                        active?.commitText(ending, 1)
                        if (ending in listOf(".", "!", "?", "\n")) shouldCapNextEnglish = true
                        englishCorrectionPending = false
                        refreshSuggestionRow()
                        drainDeferredKeyCodes()
                    }
                }
                return
            }
            if (mode == MODE_ENGLISH && ending == " ") ensureEnglishPunctuationSpacing()
            ic.commitText(ending, 1)
            if (mode == MODE_ENGLISH && ending in listOf(".", "!", "?", "\n")) shouldCapNextEnglish = true
        }
        refreshSuggestionRow()
    }

    private fun drainDeferredKeyCodes() {
        while (!avroFinalizing && !englishCorrectionPending && deferredKeyCodes.isNotEmpty()) {
            press(deferredKeyCodes.removeFirst())
        }
    }
    private fun shouldAutoCorrect(): Boolean {
        if (!autoCorrectEnabled) return false
        val info = currentInputEditorInfo ?: return false
        val inputType = info.inputType
        if ((inputType and InputType.TYPE_MASK_CLASS) != InputType.TYPE_CLASS_TEXT) return false
        if ((inputType and InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS) != 0) return false
        val variation = inputType and InputType.TYPE_MASK_VARIATION
        return variation !in setOf(
            InputType.TYPE_TEXT_VARIATION_PASSWORD,
            InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD,
            InputType.TYPE_TEXT_VARIATION_WEB_PASSWORD,
            InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS,
            InputType.TYPE_TEXT_VARIATION_WEB_EMAIL_ADDRESS,
            InputType.TYPE_TEXT_VARIATION_URI
        )
    }

    private fun commitEnglishWordCorrection() {
        val ic = currentInputConnection ?: return
        val before = ic.getTextBeforeCursor(100, 0)?.toString().orEmpty()
        val match = Regex("([A-Za-z']+)$").find(before) ?: return
        val original = match.groupValues[1]
        val correction = englishCorrections[original.lowercase(Locale.ROOT)] ?: return
        val replacement = if (original.firstOrNull()?.isUpperCase() == true) {
            correction.replaceFirstChar { it.uppercase(Locale.ROOT) }
        } else correction
        ic.deleteSurroundingText(original.length, 0)
        ic.commitText(replacement, 1)
    }

    private fun ensureEnglishPunctuationSpacing() {
        // Keep this hook reserved for deterministic spacing rules; do not rewrite user text speculatively.
    }


    private fun runTextAssistant() = openAiPanel("grammar")

    private fun startVoiceInput() {
        finishComposition()
        if (avroFinalizing || englishCorrectionPending) {
            if (deferredKeyCodes.size < 128) deferredKeyCodes.addLast(KEY_START_VOICE)
            return
        }
        launchVoiceInput()
    }

    private fun launchVoiceInput() {
        if (Build.VERSION.SDK_INT >= 23 &&
            checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            startActivity(Intent(this, SettingsActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                .putExtra("request_mic_permission", true))
            return
        }
        if (voiceActive) {
            speechRecognizer?.stopListening()
            return
        }
        if (!SpeechRecognizer.isRecognitionAvailable(this)) {
            Toast.makeText(this, "No speech recognition service is available.", Toast.LENGTH_LONG).show()
            return
        }
        clipboardVisible = false
        emojiVisible = false
        moreVisible = false
        val language = if (mode == MODE_ENGLISH) "en-US" else "bn-BD"
        runCatching {
            speechRecognizer?.destroy()
            speechRecognizer = if (Build.VERSION.SDK_INT >= 31 &&
                SpeechRecognizer.isOnDeviceRecognitionAvailable(this)) {
                SpeechRecognizer.createOnDeviceSpeechRecognizer(this)
            } else {
                SpeechRecognizer.createSpeechRecognizer(this)
            }
            speechRecognizer?.setRecognitionListener(object : RecognitionListener {
                override fun onReadyForSpeech(params: Bundle?) {
                    voiceActive = true
                    showVoiceStatus("Listening…")
                }
                override fun onBeginningOfSpeech() { showVoiceStatus("Listening…") }
                override fun onRmsChanged(rmsdB: Float) {}
                override fun onBufferReceived(buffer: ByteArray?) {}
                override fun onEndOfSpeech() { showVoiceStatus("Processing…") }
                override fun onError(error: Int) {
                    voiceActive = false
                    speechRecognizer?.destroy()
                    speechRecognizer = null
                    renderToolbarActions(suggestionRow ?: return)
                    if (error != SpeechRecognizer.ERROR_NO_MATCH &&
                        error != SpeechRecognizer.ERROR_SPEECH_TIMEOUT) {
                        Toast.makeText(this@NovaInputMethodService, "Voice input stopped. Try again.", Toast.LENGTH_SHORT).show()
                    }
                }
                override fun onResults(results: Bundle?) {
                    val spoken = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                        ?.firstOrNull()?.trim().orEmpty()
                    voiceActive = false
                    speechRecognizer?.destroy()
                    speechRecognizer = null
                    if (spoken.isNotEmpty()) commitTextAfterComposition(spoken)
                    suggestionRow?.let { renderToolbarActions(it) }
                }
                override fun onPartialResults(partialResults: Bundle?) {
                    val partial = partialResults?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                        ?.firstOrNull().orEmpty()
                    if (partial.isNotBlank()) showVoiceStatus(partial)
                }
                override fun onEvent(eventType: Int, params: Bundle?) {}
            })
            val request = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                putExtra(RecognizerIntent.EXTRA_LANGUAGE, language)
                putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
                putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 3)
            }
            voiceActive = true
            showVoiceStatus("Starting microphone…")
            speechRecognizer?.startListening(request)
        }.onFailure {
            voiceActive = false
            speechRecognizer?.destroy()
            speechRecognizer = null
            suggestionRow?.let { row -> renderToolbarActions(row) }
            Toast.makeText(this, "Could not start voice typing.", Toast.LENGTH_SHORT).show()
        }
    }

    private fun showVoiceStatus(status: String) {
        val row = suggestionRow ?: return
        row.removeAllViews()
        row.visibility = View.VISIBLE
        row.layoutParams = row.layoutParams.apply { height = keyDp(38) }
        val text = TextView(this).apply {
            this.text = status
            textSize = 12f
            gravity = Gravity.CENTER_VERTICAL
            setTextColor(palette.accent)
            maxLines = 1
            setPadding(dp(8), 0, dp(4), 0)
        }
        row.addView(text, LinearLayout.LayoutParams(0, keyDp(36), 1f))
        row.addView(keyView("Stop", 12f) {
            speechRecognizer?.cancel()
            speechRecognizer?.destroy()
            speechRecognizer = null
            voiceActive = false
            renderToolbarActions(row)
        }, LinearLayout.LayoutParams(dp(62), keyDp(34)).apply { setMargins(dp(2), dp(2), dp(3), dp(2)) })
    }

    private fun commitTextAfterComposition(text: String) {
        finishComposition()
        if (avroFinalizing || englishCorrectionPending) {
            if (deferredKeyCodes.size < 128) deferredKeyCodes.addLast(KEY_COMMIT_TEXT_PREFIX + text)
        } else {
            currentInputConnection?.commitText(text, 1)
        }
    }
    private fun rememberClipboard() {
        clipboardExecutor.execute {
            val clip = clipboardManager.primaryClip ?: return@execute
            if (clip.itemCount < 1) return@execute
            val text = runCatching {
                clip.getItemAt(0).coerceToText(applicationContext)?.toString()?.trim().orEmpty()
            }.getOrDefault("")
            if (text.isEmpty() || text.length > 2000) return@execute
            handler.post {
                if (clipboardHistory.firstOrNull() == text) return@post
                clipboardHistory.remove(text)
                clipboardHistory.add(0, text)
                while (clipboardHistory.size > 10) clipboardHistory.removeAt(clipboardHistory.lastIndex)
                persistClipboardHistory()
                if (clipboardVisible) setInputView(buildKeyboard())
            }
        }
    }

    private fun loadClipboardHistory() {
        storageExecutor.execute {
            val loaded = mutableListOf<String>()
            val raw = getSharedPreferences(PREFS, MODE_PRIVATE).getString(HISTORY_KEY, "[]") ?: "[]"
            runCatching {
                val array = JSONArray(raw)
                for (index in 0 until array.length()) {
                    val value = array.optString(index)
                    if (value.isNotBlank()) loaded.add(value)
                }
            }
            handler.post {
                clipboardHistory.clear()
                clipboardHistory.addAll(loaded.take(10))
                if (clipboardVisible) setInputView(buildKeyboard())
            }
        }
    }

    private fun persistClipboardHistory() {
        val snapshot = clipboardHistory.toList()
        storageExecutor.execute {
            val array = JSONArray()
            snapshot.forEach { array.put(it) }
            getSharedPreferences(PREFS, MODE_PRIVATE).edit()
                .putString(HISTORY_KEY, array.toString()).apply()
        }
    }
    private fun saveTheme() {
        getSharedPreferences(PREFS, MODE_PRIVATE).edit().putInt("theme", themeIndex).apply()
    }

    private fun cycleMode(direction: Int) {
        if (avroFinalizing || englishCorrectionPending) {
            if (deferredKeyCodes.size < 128) deferredKeyCodes.addLast(if (direction > 0) KEY_CYCLE_NEXT else KEY_CYCLE_PREVIOUS)
            return
        }
        finishComposition()
        if (avroFinalizing || englishCorrectionPending) {
            if (deferredKeyCodes.size < 128) deferredKeyCodes.addLast(if (direction > 0) KEY_CYCLE_NEXT else KEY_CYCLE_PREVIOUS)
            return
        }
        // Left swipe from English: Avro first, then UniJoy.
        mode = when (mode) {
            MODE_ENGLISH -> if (direction < 0) MODE_AVRO else MODE_UNIJOY
            MODE_AVRO -> if (direction < 0) MODE_UNIJOY else MODE_ENGLISH
            else -> if (direction < 0) MODE_ENGLISH else MODE_AVRO
        }
        typingActive = false
        handler.removeCallbacks(typingIdle)
        shift = false
        symbolsPage = 0
        setInputView(buildKeyboard())
    }
}
