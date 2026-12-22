package de.healthbuddy.app

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import java.util.Locale

/** Liest Texte auf Deutsch vor und meldet, wann es fertig ist. */
class Speaker(context: Context) : TextToSpeech.OnInitListener {
    private val main = Handler(Looper.getMainLooper())
    private val tts = TextToSpeech(context.applicationContext, this)
    private var ready = false
    private val pending = mutableMapOf<String, () -> Unit>()
    private var counter = 0

    override fun onInit(status: Int) {
        ready = status == TextToSpeech.SUCCESS
        if (ready) {
            tts.language = Locale.GERMANY
            tts.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                override fun onStart(utteranceId: String?) = Unit
                override fun onDone(utteranceId: String?) = finish(utteranceId)
                @Deprecated("Deprecated in Java")
                override fun onError(utteranceId: String?) = finish(utteranceId)
            })
        }
    }

    private fun finish(id: String?) {
        val cb = synchronized(pending) { pending.remove(id) } ?: return
        main.post(cb)
    }

    /** Spricht [text]; [onDone] läuft danach auf dem Haupt-Thread (sofort, wenn TTS fehlt). */
    fun speak(text: String, onDone: () -> Unit = {}) {
        if (!ready) {
            main.post(onDone)
            return
        }
        val id = "u${counter++}"
        synchronized(pending) { pending[id] = onDone }
        tts.speak(text, TextToSpeech.QUEUE_FLUSH, null, id)
    }

    fun shutdown() {
        tts.stop()
        tts.shutdown()
    }

    companion object {
        private val YES = listOf("ja", "jawohl", "genau", "klar", "ok", "okay", "passt", "eintragen", "yes", "jo", "jep")
        private val NO = listOf("nein", "nee", "ne", "abbrechen", "falsch", "nicht", "stopp")

        /** true = ja, false = nein, null = nicht verstanden. */
        fun parseYesNo(text: String): Boolean? {
            val words = text.lowercase().split(' ', ',', '.', '!').filter { it.isNotBlank() }
            return when {
                words.any { it in NO } -> false
                words.any { it in YES } -> true
                else -> null
            }
        }
    }
}
