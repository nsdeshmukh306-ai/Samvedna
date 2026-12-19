package app.samvedna.core

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.log10
import kotlin.math.max
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Hears a short word such as "haan". It notices any voice; it does not recognise the word.
 * Sound comes in as frames of 20 ms.
 */
class VoiceDetector(sampleRate: Int) {
    private val rumbleFilter = HighPass(300.0, sampleRate)
    private var learned: MutableList<Double>? = null
    private var limitDb: Double? = null
    private var loudFrames = 0
    private var answered = false

    fun startLearning() {
        learned = mutableListOf()
    }

    /** Places the limit halfway between the room and the voice it just heard. Returns false when no voice stood out. */
    fun finishLearning(): Boolean {
        val levels = checkNotNull(learned) { "Learning was not started" }
        learned = null
        limitDb = null
        if (levels.size < 5 * WORD_FRAMES) return false
        val room = levels.sorted()[levels.size / 5]
        val voice = levels.windowed(WORD_FRAMES) { it.min() }.max()
        if (voice - room < 10) return false
        limitDb = (voice + room) / 2
        return true
    }

    fun listenAfresh() {
        loudFrames = 0
        answered = false
    }

    /** Returns true once, when a voice has lasted 120 ms since [listenAfresh]. */
    fun hears(frame: ShortArray): Boolean {
        val level = loudnessDb(frame)
        learned?.add(level)
        val limit = limitDb ?: return false
        loudFrames = if (level > limit) loudFrames + 1 else max(0, loudFrames - 1)
        if (answered || loudFrames < WORD_FRAMES) return false
        answered = true
        return true
    }

    private fun loudnessDb(frame: ShortArray): Double =
        10 * log10(frame.sumOf { rumbleFilter.next(it.toDouble()).let { y -> y * y } } / frame.size + 1)

    private companion object {
        /** 120 ms: longer than a knock, shorter than any word. */
        const val WORD_FRAMES = 6
    }
}

/** Second-order Butterworth filter. It takes out the hum of the motor, fans and traffic. */
private class HighPass(cutoffHz: Double, sampleRate: Int) {
    private val w = 2 * PI * cutoffHz / sampleRate
    private val alpha = sin(w) / sqrt(2.0)
    private val gain = (1 + cos(w)) / 2 / (1 + alpha)
    private val a1 = -2 * cos(w) / (1 + alpha)
    private val a2 = (1 - alpha) / (1 + alpha)
    private var x1 = 0.0
    private var x2 = 0.0
    private var y1 = 0.0
    private var y2 = 0.0

    fun next(x: Double): Double {
        val y = gain * (x - 2 * x1 + x2) - a1 * y1 - a2 * y2
        x2 = x1
        x1 = x
        y2 = y1
        y1 = y
        return y
    }
}
