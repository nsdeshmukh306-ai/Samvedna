package app.samvedna.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs
import kotlin.math.exp
import kotlin.random.Random

/**
 * Runs the whole adaptive test against simulated people whose true threshold is known.
 * Each person guesses "yes" 5% of the time and misses a clear pulse 2% of the time.
 */
class SimulatedPersonTest {
    private class Person(val thresholdDb: Double, val slopeDb: Double, val guess: Double = 0.05, val slip: Double = 0.02) {
        /** [levelDb] is null in a silent round. */
        fun saysFelt(levelDb: Double?, random: Random): Boolean {
            val chance = if (levelDb == null) guess
            else guess + (1 - guess - slip) / (1 + exp(-(levelDb - thresholdDb) / slopeDb))
            return random.nextDouble() < chance
        }
    }

    private class Run(val finish: Finish, val estimateDb: Double, val rounds: Int)

    private fun run(person: Person, random: Random): Run {
        val staircase = Staircase()
        val schedule = SilentSchedule(random)
        var rounds = 0
        while (staircase.finish() == null && rounds < 200) {
            rounds++
            if (schedule.nextIsSilent()) {
                person.saysFelt(null, random)
            } else {
                val level = staircase.nextLevel()
                staircase.answer(level, person.saysFelt(Strength.toDb(level), random))
            }
        }
        return Run(staircase.finish()!!, staircase.estimateDb, rounds)
    }

    @Test
    fun findsKnownThresholdsInAboutAMinutesWorthOfRounds() {
        for (slope in listOf(1.2, 2.0, 3.5)) for (threshold in listOf(-45.0, -35.0, -25.0, -15.0, -5.0)) {
            val random = Random((threshold * 10 + slope * 100).toInt())
            val runs = List(200) { run(Person(threshold, slope), random) }
            val errors = runs.filter { it.finish == Finish.RESOLVED || it.finish == Finish.ROUND_LIMIT }
                .map { it.estimateDb - threshold }.sorted()
            val label = "threshold $threshold dB, slope $slope dB"
            assertTrue("$label: only ${errors.size} of 200 measured", errors.size >= 180)
            assertEquals("$label: median error", 0.0, errors[errors.size / 2], 1.0)
            val ninetieth = errors.map { abs(it) }.sorted()[errors.size * 9 / 10]
            assertTrue("$label: 90% of errors within $ninetieth dB", ninetieth <= 5.0)
            val medianRounds = runs.map { it.rounds }.sorted()[100]
            assertTrue("$label: median $medianRounds rounds", medianRounds <= 24)
        }
    }

    @Test
    fun someoneWhoCannotFeelTheStrongestPulseIsReportedAboveTheRange() {
        val random = Random(3)
        val runs = List(200) { run(Person(thresholdDb = 20.0, slopeDb = 2.0), random) }
        val above = runs.count { it.finish == Finish.ABOVE_RANGE }
        assertTrue("$above of 200", above >= 196)
    }
}
