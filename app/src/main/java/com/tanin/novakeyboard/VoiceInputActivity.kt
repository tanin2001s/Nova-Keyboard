package com.tanin.novakeyboard

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import android.speech.RecognizerIntent
import android.widget.Toast
import java.util.Locale

/**
 * Uses the device's installed speech-recognition provider and returns the
 * recognized text to the keyboard service through a package-scoped broadcast.
 */
class VoiceInputActivity : Activity() {
    companion object {
        const val ACTION_VOICE_RESULT = "com.tanin.novakeyboard.VOICE_RESULT"
        const val EXTRA_TEXT = "recognized_text"
        const val EXTRA_LANGUAGE = "recognition_language"
        private const val REQUEST_SPEECH = 731
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val language = intent.getStringExtra(EXTRA_LANGUAGE) ?: Locale.getDefault().toLanguageTag()
        val speechIntent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, language)
            putExtra(RecognizerIntent.EXTRA_PROMPT, if (language.startsWith("bn")) "বাংলায় বলুন" else "Speak to type")
            putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 3)
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, false)
        }
        try {
            startActivityForResult(speechIntent, REQUEST_SPEECH)
        } catch (_: Exception) {
            Toast.makeText(this, "No speech recognition app is available on this device.", Toast.LENGTH_LONG).show()
            finish()
        }
    }

    @Deprecated("The system speech recognizer returns its result through this activity.")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == REQUEST_SPEECH && resultCode == RESULT_OK) {
            val recognized = data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
                ?.firstOrNull()?.trim().orEmpty()
            if (recognized.isNotEmpty()) {
                sendBroadcast(
                    Intent(ACTION_VOICE_RESULT)
                        .setPackage(packageName)
                        .putExtra(EXTRA_TEXT, recognized)
                )
            }
        }
        finish()
    }
}
