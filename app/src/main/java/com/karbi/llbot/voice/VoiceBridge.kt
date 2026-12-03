package com.karbi.llbot.voice

import android.content.Context
import android.speech.tts.TextToSpeech
import java.util.Locale

/**
 * Audio layer attached to the front and back of Native Karbi LL-Bot.
 * Plugs into Android SpeechRecognizer / TextToSpeech, teacher-recorded clips,
 * or an offline sherpa-onnx engine in future iterations.
 */
class VoiceBridge(context: Context) {
    private var tts: TextToSpeech? = null
    private var ready = false

    init {
        tts = TextToSpeech(context.applicationContext) { status ->
            if (status == TextToSpeech.SUCCESS) {
                tts?.language = Locale.US
                ready = true
            }
        }
    }

    fun speakEnglish(text: String) {
        if (ready) {
            tts?.speak(text, TextToSpeech.QUEUE_FLUSH, null, "karbi_llbot_en")
        }
    }

    fun shutdown() {
        tts?.stop()
        tts?.shutdown()
    }
}
