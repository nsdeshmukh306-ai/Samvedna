package app.samvedna.device

import android.content.Context
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.delay
import kotlinx.coroutines.withTimeoutOrNull
import java.util.Locale

/** Speaks the guidance aloud in the language of the app, with the phone's own speech engine. */
class Guide(context: Context) {
    private val language = context.resources.configuration.locales[0].language
    private val ready = CompletableDeferred<Boolean>()

    @Volatile
    private var spoken = CompletableDeferred<Unit>()

    private val engine: TextToSpeech = TextToSpeech(context.applicationContext) { status ->
        ready.complete(status == TextToSpeech.SUCCESS && prepare())
    }

    private fun prepare(): Boolean {
        engine.setSpeechRate(0.9f)
        engine.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
            override fun onStart(utteranceId: String) = Unit
            override fun onDone(utteranceId: String) {
                spoken.complete(Unit)
            }

            @Deprecated("Deprecated in Java")
            override fun onError(utteranceId: String) {
                spoken.complete(Unit)
            }
        })
        // Both use the same script, so a Hindi voice can read Marathi on a phone without a Marathi voice.
        val choices = if (language == "mr") listOf("mr", "hi") else listOf(language)
        return choices.any { engine.setLanguage(Locale.forLanguageTag("$it-IN")) >= TextToSpeech.LANG_AVAILABLE }
    }

    /** False when this phone has no voice for the language. */
    suspend fun canSpeak(): Boolean = withTimeoutOrNull(5_000) { ready.await() } ?: false

    /** Returns when the text has been said. Without a voice, it returns after enough time to read the text. */
    suspend fun say(text: String) {
        val readingMs = 1_000L + 60 * text.length
        spoken = CompletableDeferred()
        if (canSpeak() && engine.speak(text, TextToSpeech.QUEUE_FLUSH, null, "guide") == TextToSpeech.SUCCESS) {
            withTimeoutOrNull(3 * readingMs) { spoken.await() }
            delay(200) // The last syllable is still on its way to the speaker.
        } else {
            delay(readingMs)
        }
    }

    fun close() = engine.shutdown()
}
