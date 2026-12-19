package app.samvedna.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.hypot
import kotlin.math.log10
import kotlin.random.Random
import kotlin.random.asJavaRandom

/**
 * Runs whole tests on simulated people whose true threshold is known, on a simulated phone.
 * Each person guesses "yes" 5% of the time and misses a clear pulse 2% of the time.
 */
class SimulatedPersonTest {
    private class Person(val thresholdDb: Double, val slopeDb: Double) {
        /** [db] is the vibration that arrived, or null in a silent round. */
        fun saysFelt(db: Double?, random: Random): Boolean {
            val chance = if (db == null) 0.05 else 0.05 + 0.93 / (1 + exp(-(db - thresholdDb) / slopeDb))
            return random.nextDouble() < chance
        }
    }

    private val strongest = 5.0

    /** What the motion sensor reports: pulses differ by up to 3%, and sensor noise adds at a random phase. */
    private fun measured(vibration: Double, random: Random): SignalCheck {
        val noise = random.asJavaRandom()
        val pulse = vibration * (0.97 + 0.06 * random.nextDouble())
        val seen = hypot(pulse + 0.003 * noise.nextGaussian(), 0.003 * noise.nextGaussian())
        return SignalCheck(SignalVerdict.OK, seen, noise = 0.008, shift = 0.0, frequencyHz = 170.0)
    }

    /** One whole test. [coupling] is the share of the vibration that gets through in each round. */
    private fun run(person: Person, random: Random, coupling: (Int) -> Double = { 1.0 }): TestResult {
        val pulses = Response.CALIBRATION_LEVELS.map { it to measured(strongest * it / 255, random) }
        val session = TestSession(Response.measured(pulses)!!, random)
        while (session.finish == null) {
            val plan = session.next()
            if (plan.silent) {
                session.record(plan, person.saysFelt(null, random), measured(0.0, random))
            } else {
                val vibration = strongest * plan.step.level / 255 * coupling(session.rounds.size)
                val felt = person.saysFelt(20 * log10(vibration / strongest), random)
                session.record(plan, felt, measured(vibration, random))
            }
        }
        return session.result(0, 60, "Me", Site.RIGHT_FINGER, 0, false)
    }

    private fun List<Double>.median() = sorted()[size / 2]

    @Test
    fun findsKnownThresholdsInAboutAMinutesWorthOfRounds() {
        for (slope in listOf(1.2, 2.0, 3.5)) for (threshold in listOf(-45.0, -35.0, -25.0, -15.0, -5.0)) {
            val random = Random((threshold * 10 + slope * 100).toInt())
            val runs = List(200) { run(Person(threshold, slope), random) }
            val errors = runs.filter { it.finish == Finish.RESOLVED || it.finish == Finish.ROUND_LIMIT }
                .map { it.thresholdDb - threshold }
            val label = "threshold $threshold dB, slope $slope dB"
            assertTrue("$label: only ${errors.size} of 200 measured", errors.size >= 170)
            assertEquals("$label: median error", 0.0, errors.median(), 1.0)
            val ninetieth = errors.map { abs(it) }.sorted()[errors.size * 9 / 10]
            assertTrue("$label: 90% of errors within $ninetieth dB", ninetieth <= 5.0)
            val rounds = runs.map { (it.realRounds + it.silentRounds).toDouble() }.median()
            assertTrue("$label: median $rounds rounds", rounds <= 24)
            println("%-34s error median %+.1f, 90%% within %.1f dB, %.0f rounds".format(label, errors.median(), ninetieth, rounds))
        }
    }

    @Test
    fun someoneWhoCannotFeelTheStrongestPulseIsReportedAboveTheRange() {
        val random = Random(3)
        val above = List(200) { run(Person(thresholdDb = 20.0, slopeDb = 2.0), random) }.count { it.finish == Finish.ABOVE_RANGE }
        assertTrue("$above of 200", above >= 196)
    }

    @Test
    fun pressingHarderHalfwayDoesNotChangeTheResult() {
        val random = Random(4)
        val errors = List(200) {
            run(Person(thresholdDb = -20.0, slopeDb = 2.0), random) { round -> if (round < 8) 1.0 else 0.6 }.thresholdDb + 20.0
        }
        assertEquals(0.0, errors.median(), 1.0)
    }

    @Test
    fun anHonestPersonIsRarelyAskedToRepeat() {
        val random = Random(5)
        val repeats = List(500) { run(Person(thresholdDb = -25.0, slopeDb = 2.0), random) }.count { !it.quality.reliable }
        assertTrue("$repeats of 500", repeats <= 35)
    }
}
