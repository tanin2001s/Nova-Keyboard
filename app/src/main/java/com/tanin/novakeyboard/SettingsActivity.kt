package com.tanin.novakeyboard

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.provider.Settings
import android.view.inputmethod.InputMethodManager
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView

class SettingsActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val box = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(28, 36, 28, 24)
        }

        box.addView(TextView(this).apply {
            text = "Nova Keyboard"
            textSize = 28f
        })
        box.addView(TextView(this).apply {
            text = "Version 1.3\nEnglish • Avro বাংলা • UniJoy বাংলা\n\nSwipe the spacebar left or right to change language.\n\nAvro suggestions, on-device clipboard history, five themes, basic English typo fixes and optional voice typing are included. Clipboard history stays on this device."
            textSize = 15f
            setPadding(0, 12, 0, 20)
        })
        box.addView(Button(this).apply {
            text = "1. Enable Nova Keyboard"
            setOnClickListener {
                startActivity(Intent(Settings.ACTION_INPUT_METHOD_SETTINGS))
            }
        })
        box.addView(Button(this).apply {
            text = "2. Choose Nova Keyboard"
            setOnClickListener {
                (getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager)
                    .showInputMethodPicker()
            }
        })
        setContentView(box)
    }
}
