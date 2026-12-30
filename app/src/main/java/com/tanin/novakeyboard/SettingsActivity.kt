package com.tanin.novakeyboard

import android.Manifest
import android.app.Activity
import android.content.pm.PackageManager
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.provider.Settings
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.inputmethod.InputMethodManager
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.SeekBar
import android.widget.Switch
import android.widget.TextView

class SettingsActivity : Activity() {
    private val prefs by lazy { getSharedPreferences("nova_keyboard", Context.MODE_PRIVATE) }
    private lateinit var heightLabel: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val scroll = ScrollView(this).apply { setBackgroundColor(Color.rgb(247, 248, 250)) }
        val box = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(24), dp(20), dp(32))
        }
        scroll.addView(box)

        box.addView(LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(22), dp(20), dp(22))
            background = GradientDrawable(
                GradientDrawable.Orientation.TL_BR,
                intArrayOf(Color.rgb(20, 42, 92), Color.rgb(37, 99, 235), Color.rgb(124, 58, 237))
            ).apply { cornerRadius = dp(24).toFloat() }
            elevation = dp(5).toFloat()
            addView(TextView(this@SettingsActivity).apply {
                text = "✦  NOVA"
                textSize = 13f
                letterSpacing = 0.16f
                setTextColor(Color.rgb(191, 219, 254))
            })
            addView(TextView(this@SettingsActivity).apply {
                text = "Keyboard, reimagined."
                textSize = 25f
                setTypeface(typeface, android.graphics.Typeface.BOLD)
                setTextColor(Color.WHITE)
                setPadding(0, dp(8), 0, dp(3))
            })
            addView(TextView(this@SettingsActivity).apply {
                text = "Fast typing  ·  Bangla + English  ·  Personal tools"
                textSize = 12f
                setTextColor(Color.rgb(219, 234, 254))
            })
        }, matchParams(dp(132)))
        box.addView(TextView(this).apply {
            text = "Version 1.9 · Personal keyboard"
            textSize = 13f
            setTextColor(Color.rgb(100, 110, 125))
            setPadding(0, dp(4), 0, dp(18))
        })

        box.addView(actionButton("Enable Nova Keyboard") {
            startActivity(Intent(Settings.ACTION_INPUT_METHOD_SETTINGS))
        })
        box.addView(actionButton("Choose Nova Keyboard") {
            (getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager).showInputMethodPicker()
        })
        box.addView(actionButton("Enable in-keyboard voice typing") {
            if (android.os.Build.VERSION.SDK_INT >= 23 &&
                checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
                requestPermissions(arrayOf(Manifest.permission.RECORD_AUDIO), 732)
            }
        })

        section(box, "KEYBOARD LAYOUT")
        heightLabel = TextView(this).apply {
            textSize = 14f
            setTextColor(Color.rgb(45, 53, 66))
            setPadding(0, dp(12), 0, dp(4))
        }
        box.addView(heightLabel)
        val height = SeekBar(this).apply {
            max = 40
            progress = (prefs.getInt("keyboard_height", 105) - 75).coerceIn(0, 40)
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(seekBar: SeekBar?, progress: Int, fromUser: Boolean) {
                    val value = progress + 75
                    heightLabel.text = "Keyboard height: $value%"
                    if (fromUser) { prefs.edit().putInt("keyboard_height", value).apply(); notifyKeyboardSettingsChanged() }
                }
                override fun onStartTrackingTouch(seekBar: SeekBar?) {}
                override fun onStopTrackingTouch(seekBar: SeekBar?) {}
            })
        }
        heightLabel.text = "Keyboard height: ${prefs.getInt("keyboard_height", 105)}%"
        box.addView(height)

        addSwitch(box, "Separate number row", "Off by default: digits appear as small hints on QWERTY keys", "number_row", false)
        addSwitch(box, "Long-press symbols", "Hold a letter to type its small symbol hint", "long_press_symbols", false)

        section(box, "TYPING")
        addSwitch(box, "Smart spelling correction", "Fix common English typos and sentence capitalization", "auto_correct", true)
        addSwitch(box, "Key vibration", "Light haptic feedback when supported by the phone", "haptic", false)

        section(box, "THEMES")
        val themeNames = listOf("Midnight", "Ocean", "Light", "Plum", "Forest")
        val themeColors = listOf(
            Color.rgb(23, 25, 31), Color.rgb(14, 35, 57), Color.rgb(235, 239, 245),
            Color.rgb(34, 26, 42), Color.rgb(19, 39, 33)
        )
        themeNames.forEachIndexed { index, name ->
            val active = prefs.getInt("theme", 0) == index
            box.addView(Button(this).apply {
                text = if (active) "✓  $name" else name
                setTextColor(if (index == 2) Color.BLACK else Color.WHITE)
                setBackgroundColor(themeColors[index])
                isAllCaps = false
                setOnClickListener {
                    prefs.edit().putInt("theme", index).apply()
                    notifyKeyboardSettingsChanged()
                    recreate()
                }
            }, matchParams(dp(48)).apply { setMargins(0, dp(3), 0, dp(3)) })
        }

        section(box, "TEXT TOOLS")
        box.addView(TextView(this).apply {
            text = "Offline typing, Avro conversion, UniJoy conversion, and local word suggestions run on your phone. Optional Grammar, Live Translate, and AI Ask tools send only the text you submit to Nova's online AI service; normal keystrokes are not sent to that service."
            textSize = 13f
            setTextColor(Color.rgb(90, 99, 112))
            setPadding(0, dp(3), 0, dp(12))
        })
        box.addView(actionButton("Clear clipboard history") {
            prefs.edit().putString("clipboard_history", "[]").apply()
            notifyKeyboardSettingsChanged()
        })
        box.addView(TextView(this).apply {
            text = "Privacy: normal keystrokes and local suggestions stay on-device. In-keyboard voice typing uses the speech-recognition service available on your phone; if on-device recognition is supported, Nova prefers it. Otherwise the provider may use its own network service."
            textSize = 12f
            setTextColor(Color.rgb(105, 112, 124))
            setPadding(0, dp(16), 0, 0)
        })

        setContentView(scroll)
        if (intent.getBooleanExtra("request_mic_permission", false) &&
            android.os.Build.VERSION.SDK_INT >= 23 &&
            checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(arrayOf(Manifest.permission.RECORD_AUDIO), 732)
        }
    }

    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<out String>, grantResults: IntArray) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == 732) finish()
    }


    private fun notifyKeyboardSettingsChanged() {
        sendBroadcast(Intent(NovaInputMethodService.ACTION_SETTINGS_CHANGED).setPackage(packageName))
    }

    private fun section(parent: LinearLayout, title: String) {
        parent.addView(TextView(this).apply {
            text = title
            textSize = 12f
            letterSpacing = 0.08f
            setTextColor(Color.rgb(65, 105, 155))
            setPadding(0, dp(22), 0, dp(4))
        })
    }

    private fun addSwitch(parent: LinearLayout, title: String, summary: String, key: String, default: Boolean) {
        val holder = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(0, dp(8), 0, dp(8))
        }
        val toggle = Switch(this).apply {
            text = title
            textSize = 15f
            setTextColor(Color.rgb(35, 43, 55))
            isChecked = prefs.getBoolean(key, default)
            setOnCheckedChangeListener { _, checked -> prefs.edit().putBoolean(key, checked).apply()
                notifyKeyboardSettingsChanged() }
        }
        holder.addView(toggle)
        holder.addView(TextView(this).apply {
            text = summary
            textSize = 12f
            setTextColor(Color.rgb(110, 118, 130))
        })
        parent.addView(holder, matchParams())
    }

    private fun actionButton(label: String, action: () -> Unit) = Button(this).apply {
        text = label
        isAllCaps = false
        textSize = 14f
        setTextColor(Color.WHITE)
        background = GradientDrawable(
            GradientDrawable.Orientation.LEFT_RIGHT,
            intArrayOf(Color.rgb(37, 99, 235), Color.rgb(79, 70, 229))
        ).apply { cornerRadius = dp(14).toFloat() }
        elevation = dp(2).toFloat()
        setPadding(dp(12), dp(5), dp(12), dp(5))
        setOnClickListener { action() }
    }

    private fun matchParams(height: Int = -2) = LinearLayout.LayoutParams(
        LinearLayout.LayoutParams.MATCH_PARENT, height
    )

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()
}
