package app.samvedna.core

import kotlin.math.log10
import kotlin.math.sqrt

enum class Outcome { STEADY, CHECK, REPEAT, BASELINE }

enum class Reason { SYMPTOMS, QUALITY, ABOVE_RANGE, ROSE, NO_BASELINE, WITHIN_USUAL }

/** The one next step. [riseDb] is how far the threshold is above the person's usual one, when that can be compared. */
class Advice(val outcome: Outcome, val reason: Reason, val riseDb: Double?)

/** Prototype rules. They have not been clinically validated. */
fun advise(result: TestResult, earlier: List<TestResult>): Advice {
    if (result.symptoms) return Advice(Outcome.CHECK, Reason.SYMPTOMS, null)
    if (!result.quality.reliable) return Advice(Outcome.REPEAT, Reason.QUALITY, null)
    if (result.finish == Finish.ABOVE_RANGE) return Advice(Outcome.CHECK, Reason.ABOVE_RANGE, null)

    val usual = startingPoint(result, earlier)
    if (usual.size < 2) return Advice(Outcome.BASELINE, Reason.NO_BASELINE, null)
    val rise = result.comparableDb - usual.map { it.comparableDb }.median()
    val doubt = sqrt(result.spreadDb.squared() + usual.map { it.spreadDb }.median().squared())
    val rose = rise >= 6 && rise > 2 * doubt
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

/** Decibels relative to 1 m/s² when the vibration was measured, so a softer surface does not look like a change. */
private val TestResult.comparableDb: Double
    get() = thresholdDb + if (strongest != null) 20 * log10(strongest) else 0.0

private fun Double.squared() = this * this

private fun List<Double>.median(): Double {
    val sorted = sorted()
    return (sorted[(size - 1) / 2] + sorted[size / 2]) / 2
}
