package app.samvedna.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class TestSessionTest {
    private val response = Response.measured(
        Response.CALIBRATION_LEVELS.map { it to check(SignalVerdict.OK, 5.0 * it / 255) },
    )!!

    private fun check(verdict: SignalVerdict, vibration: Double) =
        SignalCheck(verdict, vibration, noise = 0.008, shift = 0.0, frequencyHz = 170.0)

    private fun TestSession.play(felt: (RoundPlan) -> Boolean): TestSession {
        while (finish == null) {
            val plan = next()
            record(plan, felt(plan), check(SignalVerdict.OK, if (plan.silent) 0.0 else response.vibration(plan.step.level)!!))
        }
        return this
    }

    private fun TestSession.result() =
        result(timeMs = 0, seconds = 60, person = "Me", site = Site.RIGHT_FOOT, frequencyHz = 0, symptoms = false)

    @Test
    fun aRoundWhereThePhoneMovedIsRepeatedAndNotCounted() {
        val session = TestSession(response, Random(1))
        val plan = session.next()
        session.record(plan, felt = false, check = check(SignalVerdict.MOVED, 0.0))
        assertSame(plan, session.next())
        assertEquals(0, session.rounds.size)
        assertEquals(1, session.repeats)
    }

    @Test
    fun aStrayBuzzInASilentRoundIsNotAFalseAnswer() {
        val session = TestSession(response, Random(1))
        while (true) {
            val plan = session.next()
            if (plan.silent) {
                session.record(plan, felt = true, check = check(SignalVerdict.STRAY_VIBRATION, 1.0))
                break
            }
            session.record(plan, felt = true, check = check(SignalVerdict.OK, 1.0))
        }
        assertTrue(session.rounds.none { it.db == null })
    }

    @Test
    fun tooMuchMovementEndsTheTest() {
        val session = TestSession(response, Random(1))
        repeat(10) { session.record(session.next(), false, check(SignalVerdict.MOVED, 0.0)) }
        assertNull(session.finish)
        session.record(session.next(), false, check(SignalVerdict.MOVED, 0.0))
        assertEquals(Finish.MOVEMENT, session.finish)
        assertEquals(setOf(QualityIssue.MOVEMENT), session.result().quality.issues)
    }

    @Test
    fun sayingYesToEverythingCountsAsGuessing() {
        repeat(20) { seed ->
            val result = TestSession(response, Random(seed)).play { true }.result()
            assertTrue("seed $seed", QualityIssue.GUESSING in result.quality.issues)
        }
    }

    @Test
    fun feelingNothingEndsAboveTheRange() {
        repeat(20) { seed ->
            val result = TestSession(response, Random(seed)).play { false }.result()
            assertEquals(Finish.ABOVE_RANGE, result.finish)
            assertTrue("seed $seed", result.quality.reliable)
        }
    }

    @Test
    fun feelingEverythingHonestlyEndsBelowTheRangeAtTheWeakestPulse() {
        val result = TestSession(response, Random(1)).play { !it.silent }.result()
        assertEquals(Finish.BELOW_RANGE, result.finish)
        assertEquals(response.steps.first().db, result.thresholdDb, 1e-9)
    }

    @Test
    fun usesTheVibrationThatArrivedNotTheOneAskedFor() {
        val session = TestSession(response, Random(1))
        var plan = session.next()
        while (plan.silent) {
            session.record(plan, false, null)
            plan = session.next()
        }
        session.record(plan, true, check(SignalVerdict.OK, response.vibration(plan.step.level)!! / 2))
        assertEquals(plan.step.db - 6.02, session.rounds.last().db!!, 0.01)
    }

    @Test
    fun withoutASensorTheRequestedStrengthIsUsed() {
        val session = TestSession(Response.assumed(), Random(1))
        while (session.rounds.none { it.db != null }) {
            val plan = session.next()
            session.record(plan, true, null)
            if (!plan.silent) assertEquals(plan.step.db, session.rounds.last().db!!, 1e-9)
        }
    }
}
