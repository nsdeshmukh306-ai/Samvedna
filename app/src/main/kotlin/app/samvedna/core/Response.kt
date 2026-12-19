package app.samvedna.core

import kotlin.math.log10
import kotlin.math.min
import kotlin.math.pow

/** One strength the motor can play. [db] is its vibration in decibels relative to the strongest pulse. */
class Step(val level: Int, val db: Double)

/**
 * How strongly this phone shakes at each motor level (1 to 255). It is measured just before every test, because
 * phones differ, and so do surfaces and the pressure of a foot.
 */
class Response private constructor(
    /** Vibration of the strongest pulse in m/s² rms, or null when the motion sensor could not measure it. */
    val strongest: Double?,
    private val points: List<Step>,
    private val lowestLevel: Int,
) {
    /** Strengths at least 1 dB apart, weakest first. The strongest is always the last one. */
    val steps: List<Step> = buildList {
        for (level in lowestLevel..STRONGEST_LEVEL) {
            val db = db(level)
            if (isEmpty() || db - last().db >= 1.0) add(Step(level, db))
        }
        if (last().level != STRONGEST_LEVEL) add(Step(STRONGEST_LEVEL, db(STRONGEST_LEVEL)))
    }

    /**
     * Reads between the measured points. Below the weakest one it keeps following the same slope. With one point
     * there is no slope, so then it trusts the motor to follow its setting.
     */
    fun db(level: Int): Double {
        val upper = points.indexOfFirst { it.level >= level }.coerceAtLeast(1)
        val a = points[upper - 1]
        val b = points.getOrNull(upper) ?: return settingDb(level)
        val slope = (b.db - a.db) / (settingDb(b.level) - settingDb(a.level))
        return a.db + slope * (settingDb(level) - settingDb(a.level))
    }

    fun vibration(level: Int): Double? = strongest?.let { it * 10.0.pow(db(level) / 20) }

    companion object {
        const val STRONGEST_LEVEL = 255

        /** Played before every test, about 10 dB apart. */
        val CALIBRATION_LEVELS = listOf(255, 81, 26, 8, 3)

        private fun settingDb(level: Int) = 20 * log10(level / STRONGEST_LEVEL.toDouble())

        /** For phones whose motion sensor cannot see the motor: trust the motor to follow its setting. */
        fun assumed() = Response(null, listOf(1, STRONGEST_LEVEL).map { Step(it, settingDb(it)) }, lowestLevel = 1)

        /** Returns null when even the strongest pulse was not clearly measured. */
        fun measured(pulses: List<Pair<Int, SignalCheck>>): Response? {
            val strongest = pulses.first { it.first == STRONGEST_LEVEL }.second
            if (strongest.vibration < 0.3 || strongest.vibration < 10 * strongest.noise) return null

            val points = ArrayDeque(listOf(Step(STRONGEST_LEVEL, 0.0)))
            var lowestLevel = 1
            for ((level, check) in pulses.filter { it.first != STRONGEST_LEVEL }.sortedByDescending { it.first }) {
                val stronger = points.first()
                if (check.vibration >= 3 * check.noise) {
                    points.addFirst(Step(level, min(stronger.db, 20 * log10(check.vibration / strongest.vibration))))
                } else {
                    // Too weak to measure. If it should have been clear, the motor does not run this low.
                    val expected = strongest.vibration * 10.0.pow(stronger.db / 20) * level / stronger.level
                    if (expected > 6 * check.noise) lowestLevel = stronger.level
                    break
                }
            }
            return Response(strongest.vibration, points, lowestLevel)
        }
    }
}
