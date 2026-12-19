package app.samvedna.core

import kotlin.math.log10
import kotlin.math.sqrt

enum class Outcome { STEADY, CHECK, REPEAT, BASELINE }

enum class Reason { SYMPTOMS, QUALITY, ABOVE_RANGE, ROSE, NO_BASELINE, WITHIN_USUAL }

/** The one next step. [riseDb] is how far the threshold is above the person's usual one, when that can be compared. */
class Advice(val outcome: Outcome, val reason: Reason, val riseDb: Double?)

/** A threshold that rose this much above the usual one needs a check. It means a buzz twice as strong. */
const val RISE_LIMIT_DB = 6.0

/** Prototype rules. They have not been clinically validated. */
fun advise(result: TestResult, earlier: List<TestResult>): Advice {
    if (result.symptoms) return Advice(Outcome.CHECK, Reason.SYMPTOMS, null)
    if (!result.quality.reliable) return Advice(Outcome.REPEAT, Reason.QUALITY, null)
    if (result.finish == Finish.ABOVE_RANGE) return Advice(Outcome.CHECK, Reason.ABOVE_RANGE, null)

    val start = startingPoint(result, earlier)
    val usual = usualDb(start) ?: return Advice(Outcome.BASELINE, Reason.NO_BASELINE, null)
    val rise = result.comparableDb - usual
    val doubt = sqrt(result.spreadDb.squared() + start.map { it.spreadDb }.median().squared())
    val rose = rise >= RISE_LIMIT_DB && rise > 2 * doubt
    return if (rose) Advice(Outcome.CHECK, Reason.ROSE, rise) else Advice(Outcome.STEADY, Reason.WITHIN_USUAL, rise)
}

/**
 * The first five good results that can be compared with [result]. Not the latest five: then a slow loss of
 * feeling would quietly become the new normal.
 */
fun startingPoint(result: TestResult, earlier: List<TestResult>): List<TestResult> = earlier.filter {
    it.person == result.person && it.site == result.site && it.frequencyHz == result.frequencyHz &&
        (it.strongest == null) == (result.strongest == null) &&
        it.quality.reliable && it.finish != Finish.ABOVE_RANGE
}.take(5)

/** The usual [comparableDb] of a starting point, or null while there are fewer than two good results. */
fun usualDb(start: List<TestResult>): Double? = if (start.size < 2) null else start.map { it.comparableDb }.median()

/** Decibels relative to 1 m/s² when the vibration was measured, so a softer surface does not look like a change. */
val TestResult.comparableDb: Double
    get() = thresholdDb + if (strongest != null) 20 * log10(strongest) else 0.0

private fun Double.squared() = this * this

private fun List<Double>.median(): Double {
    val sorted = sorted()
    return (sorted[(size - 1) / 2] + sorted[size / 2]) / 2
}
