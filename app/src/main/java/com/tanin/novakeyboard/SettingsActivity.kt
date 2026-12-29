package com.tanin.novakeyboard
import android.app.Activity
import android.os.Bundle
import android.content.Intent
import android.provider.Settings
import android.view.inputmethod.InputMethodManager
import android.content.Context
import android.widget.*
class SettingsActivity:Activity(){ override fun onCreate(savedInstanceState:Bundle?){super.onCreate(savedInstanceState); val box=LinearLayout(this).apply{orientation=1;setPadding(28,36,28,24)}; box.addView(TextView(this).apply{text="Nova Keyboard";textSize=28f}); box.addView(TextView(this).apply{text="English • বাংলা Avro • UniJoy\nSwipe the spacebar to switch modes.";textSize=16f}); box.addView(Button(this).apply{text="1. Enable Nova Keyboard";setOnClickListener{startActivity(Intent(Settings.ACTION_INPUT_METHOD_SETTINGS))}}); box.addView(Button(this).apply{text="2. Choose Nova Keyboard";setOnClickListener{(getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager).showInputMethodPicker()}});setContentView(box)}}
