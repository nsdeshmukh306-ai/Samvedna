package app.samvedna.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.sin

class VoiceDetectorTest {
    private val rate = 16_000
    private val detector = VoiceDetector(rate)
    private val random = java.util.Random(3)
    private var time = 0

    /** Plays [ms] of sound over quiet room noise. Returns how many answers were heard. */
    private fun play(ms: Int, sound: (Double) -> Double = { 0.0 }): Int = (0 until ms / 20).count {
        val frame = ShortArray(rate / 50) {
            val t = time++ / rate.toDouble()
            (sound(t) + 20 * random.nextGaussian()).toInt().toShort()
        }
        detector.hears(frame)
    }

    /** A long vowel: a 140 Hz voice whose overtones are strongest around 700 Hz. */
    private fun voice(size: Double = 1_500.0) = { t: Double ->
        (1..20).sumOf { n -> size * exp(-abs(140.0 * n - 700) / 400) * sin(2 * PI * 140 * n * t + n) }
    }

    private fun hum(size: Double) = { t: Double -> size * sin(2 * PI * 170 * t) }

    private fun learnVoice(): Boolean {
        detector.startLearning()
        play(1_200)
        play(350, voice())
        play(1_000)
        return detector.finishLearning()
    }

    @Test
    fun hearsAWordOnce() {
        assertTrue(learnVoice())
        detector.listenAfresh()
        assertEquals("quiet", 0, play(1_000))
        assertEquals("a quieter haan", 1, play(350, voice(700.0)))
        assertEquals("one answer for each time it listens", 0, play(350, voice()))
        detector.listenAfresh()
        assertEquals("the next round", 1, play(350, voice()))
    }

    @Test
    fun aKnockIsNotAVoice() {
        assertTrue(learnVoice())
        detector.listenAfresh()
        assertEquals(0, play(40) { 8_000 * random.nextGaussian() } + play(500))
    }

    @Test
    fun theHumOfTheMotorIsNotAVoice() {
        assertTrue(learnVoice())
        detector.listenAfresh()
        assertEquals(0, play(500, hum(400.0)))
    }

    @Test
    fun soundFromBeforeItListenedAfreshDoesNotCount() {
        assertTrue(learnVoice())
        detector.listenAfresh()
        play(80, voice())
        detector.listenAfresh()
        assertEquals("the end of a word", 0, play(80, voice()) + play(500))
        detector.listenAfresh()
        assertEquals("most of a word", 1, play(200, voice()))
    }

    @Test
    fun learnsNothingFromARoomWithoutAVoice() {
        for (sound in listOf({ _: Double -> 0.0 }, hum(3_000.0), { _: Double -> 500 * random.nextGaussian() })) {
            detector.startLearning()
            play(2_500, sound)
            assertFalse(detector.finishLearning())
        }
        detector.listenAfresh()
        assertEquals("it does not guess what a voice is", 0, play(350, voice()))
    }
}
