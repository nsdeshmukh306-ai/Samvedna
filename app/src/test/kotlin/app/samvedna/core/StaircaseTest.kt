package app.samvedna.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class StaircaseTest {
    private fun runWith(answer: () -> Boolean): Staircase {
        val staircase = Staircase()
        var guard = 0
        while (staircase.finish() == null && guard++ < 100) staircase.answer(staircase.nextLevel(), answer())
        return staircase
    }

    @Test
    fun startsWithNoOpinion() {
        val staircase = Staircase()
        assertEquals(-24.0, staircase.estimateDb, 0.1)
        assertTrue("spread ${staircase.spreadDb}", staircase.spreadDb > 20)
        assertNull(staircase.finish())
    }

    @Test
    fun feltPulseLowersTheEstimateAndMissedPulseRaisesIt() {
        val felt = Staircase().apply { answer(level = 40, felt = true) }
        val missed = Staircase().apply { answer(level = 40, felt = false) }
        assertTrue("felt ${felt.estimateDb}", felt.estimateDb < -25)
        assertTrue("missed ${missed.estimateDb}", missed.estimateDb > -23)
    }

    @Test
    fun neverFeelingAnythingEndsAboveTheRange() {
        val staircase = runWith { false }
        assertEquals(Finish.ABOVE_RANGE, staircase.finish())
        assertTrue("${staircase.realRounds} rounds", staircase.realRounds in 6..30)
    }

    @Test
    fun feelingEverythingEndsBelowTheRange() {
        val staircase = runWith { true }
        assertEquals(Finish.BELOW_RANGE, staircase.finish())
        assertTrue("${staircase.realRounds} rounds", staircase.realRounds in 6..30)
    }

    @Test
    fun randomAnswersStillStopAfterThirtyRealRounds() {
        repeat(50) { seed ->
            val random = Random(seed)
            val staircase = runWith { random.nextBoolean() }
            assertTrue("seed $seed: ${staircase.realRounds}", staircase.finish() != null && staircase.realRounds <= 30)
        }
    }
}
