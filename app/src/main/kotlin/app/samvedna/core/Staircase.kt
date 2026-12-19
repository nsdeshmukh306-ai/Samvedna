package app.samvedna.core

import kotlin.math.exp
import kotlin.math.ln
import kotlin.math.sqrt

/** Why a test ended. */
enum class Finish { RESOLVED, ABOVE_RANGE, BELOW_RANGE, ROUND_LIMIT, MOVEMENT }

/**
 * Bayesian staircase. It holds a belief about the person's threshold, updates it after each answer,
 * and picks the next strength that is expected to teach it the most.
 */
class Staircase {
    private val thresholds = DoubleArray(145) { -60 + it * 0.5 }
    private var belief = DoubleArray(thresholds.size) { 1.0 / thresholds.size }

    var realRounds = 0
        private set

    val estimateDb: Double
        get() = sumOver { i -> belief[i] * thresholds[i] }

    val spreadDb: Double
        get() {
            val mean = estimateDb
            return sqrt(sumOver { i -> belief[i] * (thresholds[i] - mean) * (thresholds[i] - mean) })
        }

    /** Chance that the person cannot feel even the strongest pulse. */
    val aboveRange: Double
        get() = sumOver { i -> if (thresholds[i] > STRONGEST_DB) belief[i] else 0.0 }

    /** Chance that the person can feel even the weakest pulse. */
    val belowRange: Double
        get() = sumOver { i -> if (thresholds[i] < WEAKEST_DB) belief[i] else 0.0 }

    fun nextLevel(): Int = Strength.LEVELS.minBy { expectedEntropy(it) }

    fun answer(level: Int, felt: Boolean) {
        belief = updated(level, felt).second
        realRounds++
    }

    fun finish(): Finish? = when {
        realRounds < 6 -> null
        aboveRange >= 0.95 -> Finish.ABOVE_RANGE
        belowRange >= 0.95 -> Finish.BELOW_RANGE
        realRounds >= 12 && spreadDb <= 2.0 -> Finish.RESOLVED
        realRounds >= 30 -> Finish.ROUND_LIMIT
        else -> null
    }

    private fun expectedEntropy(level: Int): Double {
        val (yesChance, afterYes) = updated(level, true)
        val (noChance, afterNo) = updated(level, false)
        return yesChance * entropy(afterYes) + noChance * entropy(afterNo)
    }

    /** The chance of this answer, and the belief after hearing it. */
    private fun updated(level: Int, felt: Boolean): Pair<Double, DoubleArray> {
        val db = Strength.toDb(level)
        val joint = DoubleArray(belief.size) { i ->
            val yes = yesChance(db, thresholds[i])
            belief[i] * if (felt) yes else 1 - yes
        }
        val chance = joint.sum()
        return chance to DoubleArray(joint.size) { joint[it] / chance }
    }

    private fun entropy(p: DoubleArray) = -p.sumOf { if (it > 0) it * ln(it) else 0.0 }

    private inline fun sumOver(term: (Int) -> Double): Double {
        var sum = 0.0
        for (i in thresholds.indices) sum += term(i)
        return sum
    }

    companion object {
        private const val SLOPE_DB = 2.0
        private const val GUESS = 0.10
        private const val SLIP = 0.05
        private val STRONGEST_DB = Strength.toDb(Strength.STRONGEST)
        val WEAKEST_DB = Strength.toDb(1)

        /** Chance of "I felt it" at strength [db] for someone whose threshold is [thresholdDb]. */
        fun yesChance(db: Double, thresholdDb: Double): Double =
            GUESS + (1 - GUESS - SLIP) / (1 + exp(-(db - thresholdDb) / SLOPE_DB))
    }
}
