package app.samvedna.core

import kotlin.math.exp
import kotlin.math.ln
import kotlin.math.sqrt

/** Why a test ended. */
enum class Finish { RESOLVED, ABOVE_RANGE, BELOW_RANGE, ROUND_LIMIT, MOVEMENT }

/**
 * Bayesian staircase. It holds a belief about the person's threshold, updates it after each answer,
 * and picks the next strength that is expected to teach it the most. Strengths are in decibels
 * relative to the phone's strongest pulse.
 */
class Staircase(private val steps: List<Step>) {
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
        get() = sumOver { i -> if (thresholds[i] > steps.last().db) belief[i] else 0.0 }

    /** Chance that the person can feel even the weakest pulse. */
    val belowRange: Double
        get() = sumOver { i -> if (thresholds[i] < steps.first().db) belief[i] else 0.0 }

    /** [offsetDb] is how much stronger or weaker than calibrated the pulses are arriving at the moment. */
    fun nextStep(offsetDb: Double = 0.0): Step = steps.minBy { expectedEntropy(it.db + offsetDb) }

    fun answer(db: Double, felt: Boolean) {
        belief = updated(db, felt).second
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

    private fun expectedEntropy(db: Double): Double {
        val (yesChance, afterYes) = updated(db, true)
        val (noChance, afterNo) = updated(db, false)
        return yesChance * entropy(afterYes) + noChance * entropy(afterNo)
    }

    /** The chance of this answer, and the belief after hearing it. */
    private fun updated(db: Double, felt: Boolean): Pair<Double, DoubleArray> {
        val joint = DoubleArray(belief.size) { i ->
            val yes = GUESS + (1 - GUESS - SLIP) / (1 + exp(-(db - thresholds[i]) / SLOPE_DB))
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

    private companion object {
        // Assumed for everyone: how gradually feeling fades in, how often people guess, how often they slip.
        const val SLOPE_DB = 2.0
        const val GUESS = 0.10
        const val SLIP = 0.05
    }
}
