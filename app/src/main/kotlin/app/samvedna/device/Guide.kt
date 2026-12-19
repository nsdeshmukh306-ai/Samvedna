package app.samvedna.device

import android.content.Context
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.speech.tts.Voice
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.delay
import kotlinx.coroutines.withTimeoutOrNull
import java.util.Locale

/** Speaks the guidance aloud in the language of the app, with a voice that is stored on the phone. */
class Guide(context: Context) {
    private val language = context.resources.configuration.locales[0].language
    private val ready = CompletableDeferred<Boolean>()

    /** Gets false when the engine could not say the text. */
    @Volatile
    private var spoken = CompletableDeferred<Boolean>()

    private val engine: TextToSpeech = TextToSpeech(context.applicationContext) { status ->
        ready.complete(status == TextToSpeech.SUCCESS && prepare())
    }

    private fun prepare(): Boolean {
        engine.setSpeechRate(0.9f)
        engine.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
            override fun onStart(utteranceId: String) = Unit
            override fun onDone(utteranceId: String) {
                spoken.complete(true)
            }

            @Deprecated("Deprecated in Java")
            override fun onError(utteranceId: String) {
                spoken.complete(false)
            }
        })
        // Both use the same script, so a Hindi voice can read Marathi on a phone without a Marathi voice.
        val choices = if (language == "mr") listOf("mr", "hi") else listOf(language)
        // An online voice would send the words to a server, and stay silent without internet.
        val stored = engine.voices.orEmpty().filter {
            !it.isNetworkConnectionRequired && TextToSpeech.Engine.KEY_FEATURE_NOT_INSTALLED !in it.features
        }
        val voice = choices.firstNotNullOfOrNull { choice ->
            stored.filter { it.speaks(choice) }.maxWithOrNull(compareBy({ it.locale.country in INDIA }, { it.quality }, { it.name }))
        }
        return voice != null && engine.setVoice(voice) == TextToSpeech.SUCCESS
    }

    /** Some engines name a language with two letters, others with three. */
    private fun Voice.speaks(language: String): Boolean =
        locale.language == language || locale.language == Locale.forLanguageTag(language).isO3Language

    /** False when this phone has no voice for the language. */
    suspend fun canSpeak(): Boolean = withTimeoutOrNull(5_000) { ready.await() } ?: false

    /** Returns when the text has been said. Without a voice, it returns after enough time to read the text. */
    suspend fun say(text: String) {
        val readingMs = 1_000L + 60 * text.length
        spoken = CompletableDeferred()
        val started = canSpeak() && engine.speak(text, TextToSpeech.QUEUE_FLUSH, null, "guide") == TextToSpeech.SUCCESS
        if (started && withTimeoutOrNull(3 * readingMs) { spoken.await() } != false) {
            delay(200) // The last syllable is still on its way to the speaker.
        } else {
            delay(readingMs)
        }
    }

    fun close() = engine.shutdown()

    private companion object {
        val INDIA = setOf("IN", "IND")
    }
}
