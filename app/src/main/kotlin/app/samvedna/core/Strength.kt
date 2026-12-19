package app.samvedna.core

import kotlin.math.log10
import kotlin.math.pow

/** Vibration strength as a motor level (1 to 255), written in decibels relative to the strongest level. */
object Strength {
    const val STRONGEST = 255

    /** Levels at least 1 dB apart, weakest first. The strongest is always the last one. */
    val LEVELS: List<Int> = buildList {
        add(1)
        for (level in 2 until STRONGEST) {
            if (toDb(level) - toDb(last()) >= 1.0) add(level)
        }
        add(STRONGEST)
    }

    fun toDb(level: Int): Double = 20 * log10(level / STRONGEST.toDouble())

    fun toFraction(db: Double): Double = 10.0.pow(db / 20)
}
