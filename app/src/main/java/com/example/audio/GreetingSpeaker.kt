package com.example.audio

import android.content.Context
import android.speech.tts.TextToSpeech
import java.util.Locale

class GreetingSpeaker(context: Context) {
    private var tts: TextToSpeech? = null
    private var ready = false
    private var pendingText: String? = null

    init {
        tts = TextToSpeech(context.applicationContext) { status ->
            if (status == TextToSpeech.SUCCESS) {
                val engine = tts ?: return@TextToSpeech
                val egResult = engine.setLanguage(Locale("ar", "EG"))
                if (egResult == TextToSpeech.LANG_MISSING_DATA || egResult == TextToSpeech.LANG_NOT_SUPPORTED) {
                    engine.setLanguage(Locale("ar"))
                }
                ready = true
                pendingText?.let { text ->
                    pendingText = null
                    engine.speak(text, TextToSpeech.QUEUE_FLUSH, null, "moratabi_greeting")
                }
            }
        }
    }

    fun speak(text: String) {
        if (ready) {
            tts?.speak(text, TextToSpeech.QUEUE_FLUSH, null, "moratabi_greeting")
        } else {
            pendingText = text
        }
    }

    fun shutdown() {
        pendingText = null
        ready = false
        runCatching {
            tts?.stop()
            tts?.shutdown()
        }
        tts = null
    }
}
