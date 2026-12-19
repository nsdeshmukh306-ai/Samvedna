package app.samvedna.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AdviceTest {
    private fun result(
        db: Double = -20.0,
        spread: Double = 1.5,
        finish: Finish = Finish.RESOLVED,
        person: String = "Me",
        site: Site = Site.RIGHT_FOOT,
        frequencyHz: Int = 0,
        strongest: Double? = 5.0,
        silent: Int = 6,
        falseAnswers: Int = 0,
        repeats: Int = 0,
        symptoms: Boolean = false,
    ) = TestResult(
        timeMs = 0, person = person, site = site, frequencyHz = frequencyHz, finish = finish, thresholdDb = db,
        spreadDb = spread, strongest = strongest, realRounds = 12, silentRounds = silent, falseAnswers = falseAnswers,
        repeats = repeats, seconds = 60, symptoms = symptoms,
    )

    private val usual = listOf(result(), result())

    private fun assertAdvice(outcome: Outcome, reason: Reason, now: TestResult, earlier: List<TestResult> = usual) {
        val advice = advise(now, earlier)
        assertEquals(outcome to reason, advice.outcome to advice.reason)
    }

    @Test
    fun aCleanTestScoresOneHundred() = assertEquals(100, result().quality.score)

    @Test
    fun everyProblemLowersTheScore() {
        assertEquals(85, result(falseAnswers = 1).quality.score)
        assertEquals(90, result(repeats = 2).quality.score)
        assertEquals(90, result(spread = 3.0).quality.score)
    }

    @Test
    fun oneSlipIsForgivenButGuessingIsNot() {
        assertTrue(result(falseAnswers = 1).quality.reliable)
        assertTrue(result(falseAnswers = 2, silent = 10).quality.reliable)
        assertEquals(setOf(QualityIssue.GUESSING), result(falseAnswers = 2).quality.issues)
    }

    @Test
    fun anUnclearEstimateIsNotReliable() {
        assertEquals(setOf(QualityIssue.UNCERTAIN), result(spread = 4.0, finish = Finish.ROUND_LIMIT).quality.issues)
        assertTrue("no estimate to be unsure about", result(spread = 4.0, finish = Finish.ABOVE_RANGE).quality.reliable)
        assertFalse(result(finish = Finish.MOVEMENT).quality.reliable)
    }

    @Test
    fun symptomsLeadToACheckEvenWhenTheTestWentBadly() =
        assertAdvice(Outcome.CHECK, Reason.SYMPTOMS, result(symptoms = true, falseAnswers = 5))

    @Test
    fun aPoorTestIsRepeated() = assertAdvice(Outcome.REPEAT, Reason.QUALITY, result(db = -5.0, falseAnswers = 3))

    @Test
    fun notFeelingTheStrongestPulseLeadsToACheck() =
        assertAdvice(Outcome.CHECK, Reason.ABOVE_RANGE, result(db = 0.0, finish = Finish.ABOVE_RANGE), earlier = emptyList())

    @Test
    fun theFirstTwoGoodResultsAreAStartingPoint() {
        assertAdvice(Outcome.BASELINE, Reason.NO_BASELINE, result(), earlier = emptyList())
        assertAdvice(Outcome.BASELINE, Reason.NO_BASELINE, result(), earlier = listOf(result()))
    }

    @Test
    fun aSmallChangeIsSteady() = assertAdvice(Outcome.STEADY, Reason.WITHIN_USUAL, result(db = -18.0))

    @Test
    fun needingTwiceTheVibrationLeadsToACheck() = assertAdvice(Outcome.CHECK, Reason.ROSE, result(db = -12.0))

    @Test
    fun aRiseInsideTheUncertaintyIsSteady() = assertAdvice(
        Outcome.STEADY, Reason.WITHIN_USUAL,
        now = result(db = -14.0, spread = 3.5),
        earlier = listOf(result(spread = 3.5), result(spread = 3.5)),
    )

    @Test
    fun slowWorseningIsStillCaught() = assertAdvice(
        Outcome.CHECK, Reason.ROSE,
        now = result(db = -13.0),
        earlier = listOf(-20.0, -20.5, -19.5, -20.0, -20.0, -18.0, -17.0, -16.0, -15.0, -14.0).map { result(db = it) },
    )

    @Test
    fun onlyTheSamePersonPlaceAndFrequencyAreCompared() {
        for (other in listOf(result(person = "Aai"), result(site = Site.LEFT_FOOT), result(frequencyHz = 80), result(strongest = null))) {
            assertAdvice(Outcome.BASELINE, Reason.NO_BASELINE, result(), earlier = listOf(other, other, other))
        }
    }

    @Test
    fun poorResultsAreNotPartOfTheUsualResult() {
        val poor = result(db = -2.0, falseAnswers = 4)
        assertAdvice(Outcome.BASELINE, Reason.NO_BASELINE, result(), earlier = listOf(poor, poor, result()))
    }

    @Test
    fun aSofterSurfaceIsNotMistakenForLostFeeling() =
        // Half the vibration gets through, so the same feeling needs a setting 6 dB higher.
        assertAdvice(Outcome.STEADY, Reason.WITHIN_USUAL, result(db = -13.0, strongest = 2.5))

    @Test
    fun feelingTheWeakestPulseCountsAsAStartingPoint() {
        val finest = result(db = -48.0, finish = Finish.BELOW_RANGE)
        assertAdvice(Outcome.STEADY, Reason.WITHIN_USUAL, finest, earlier = listOf(finest, finest))
        assertAdvice(Outcome.CHECK, Reason.ROSE, result(db = -30.0), earlier = listOf(finest, finest))
    }
}
