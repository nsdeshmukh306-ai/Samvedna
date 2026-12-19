package app.samvedna.run

import app.samvedna.core.Finish
import app.samvedna.core.QualityIssue
import app.samvedna.core.Samples
import app.samvedna.core.Site
import app.samvedna.core.TestResult
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.currentTime
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.PI
import kotlin.math.log10
import kotlin.math.sin
import kotlin.random.Random

/** Whole tests on a pretend phone in virtual time: a two-minute test takes a moment. */
@OptIn(ExperimentalCoroutinesApi::class)
class TestRunnerTest {
    /** Lies still and shakes at 170 Hz when its motor plays. [strongest] is the vibration at full strength, in m/s² rms. */
    private class PretendPhone(
        private val scope: TestScope,
        private val strongest: Double,
        private val faceDown: Boolean,
        private val hearsVoice: Boolean,
        private val onPulse: PretendPhone.(vibration: Double) -> Unit,
    ) : Phone {
        lateinit var runner: TestRunner
        var buttonWorks = true
        val stages = mutableListOf<Stage>()
        private val pulses = mutableListOf<Pair<Long, Int>>()
        private val noise = java.util.Random(1)

        override fun nowNs() = 10_000_000_000L + scope.currentTime * 1_000_000L

        override fun play(level: Int) {
            pulses += nowNs() to level
            onPulse(strongest * level / 255)
        }

        override fun readings(fromNs: Long, toNs: Long): Samples {
            val times = (fromNs / 2_000_000L..toNs / 2_000_000L).map { it * 2_000_000L }.toLongArray()
            fun axis(gravity: Double, share: Double) = FloatArray(times.size) { i ->
                val shake = pulses.filter { (start, _) -> times[i] in start..start + 500_000_000L }
                    .sumOf { (start, level) -> strongest * level / 255 * 1.4142 * sin(2 * PI * 170 * (times[i] - start) / 1e9) }
                (gravity + share * shake + 0.02 * noise.nextGaussian()).toFloat()
            }
            return Samples(times, axis(0.0, 0.6), axis(0.0, 0.0), axis(if (faceDown) -9.8 else 9.8, 0.8))
        }

        override suspend fun say(stage: Stage) {
            stages += stage
            if (stage == Stage.ANSWER_CHECK && buttonWorks) answerAfter(4_000)
            delay(3_000)
        }

        override suspend fun hearsVoice() = hearsVoice

        override fun listenAfresh() = Unit

        fun answerAfter(ms: Long) {
            scope.backgroundScope.launch { delay(ms); runner.answer(nowNs()) }
        }
    }

    private fun TestScope.phone(
        strongest: Double = 5.0,
        site: Site = Site.RIGHT_FINGER,
        byVoice: Boolean = false,
        hearsVoice: Boolean = true,
        seed: Int = 1,
        onPulse: PretendPhone.(vibration: Double) -> Unit = {},
    ) = PretendPhone(this, strongest, faceDown = site == Site.RIGHT_FOOT, hearsVoice, onPulse).also {
        val setup = Setup(person = "me", site = site, symptoms = false, byVoice = byVoice, frequencyHz = 0)
        it.runner = TestRunner(it, setup, Random(seed))
        it.runner.finger(onScreen = true)
    }

    private suspend fun PretendPhone.run(): TestResult = runner.run(clockMs = { 0 })

    @Test
    fun aCarefulPersonGetsTheirThresholdInUnderTwoMinutes() = runTest {
        for (seed in 1..10) {
            val phone = phone(seed = seed) { vibration -> if (vibration >= 0.5) answerAfter(350) }
            val result = phone.run()
            assertTrue("$result", result.inRange)
            assertEquals(20 * log10(0.5 / 5.0), result.thresholdDb, 2.5)
            assertEquals(5.0, result.strongest!!, 0.3)
            assertEquals(0, result.falseAnswers + result.repeats)
            assertTrue("${result.seconds} seconds", result.seconds < 120)
            assertFalse("the pulses are not mistaken for movement", Stage.KEEP_STILL in phone.stages)
        }
    }

    @Test
    fun tappingAllTheTimeCountsAsGuessing() = runTest {
        val phone = phone()
        backgroundScope.launch { while (true) { delay(700); phone.runner.answer(phone.nowNs()) } }
        assertTrue(QualityIssue.GUESSING in phone.run().quality.issues)
    }

    @Test
    fun neverAnsweringEndsAboveTheRange() = runTest {
        val phone = phone()
        assertEquals(Finish.ABOVE_RANGE, phone.run().finish)
        assertTrue("the practice is explained twice", Stage.PRACTICE_AGAIN in phone.stages)
    }

    @Test
    fun anAnswerTooFastToBeRealDoesNotCount() = runTest {
        assertEquals(Finish.ABOVE_RANGE, phone { answerAfter(100) }.run().finish)
    }

    @Test
    fun aWordSpokenOverTheBuzzDoesNotCount() = runTest {
        val foot = Site.RIGHT_FOOT
        assertEquals(Finish.ABOVE_RANGE, phone(site = foot, byVoice = true) { answerAfter(300) }.run().finish)
        assertTrue(phone(site = foot, byVoice = true) { if (it >= 0.5) answerAfter(900) }.run().inRange)
    }

    @Test
    fun liftingTheFingerRepeatsTheRound() = runTest {
        val phone = phone { vibration -> if (vibration >= 0.5) answerAfter(350) }
        launch {
            phone.runner.progress.first { it > 0.2f }
            phone.runner.finger(onScreen = false)
            delay(5_000)
            phone.runner.finger(onScreen = true)
        }
        val result = phone.run()
        assertTrue("${result.repeats} repeats", result.repeats >= 1)
        assertTrue(result.inRange)
    }

    @Test
    fun progressGrowsTheSameInSilentAndRealRounds() = runTest {
        val phone = phone { vibration -> if (vibration >= 0.5) answerAfter(350) }
        val seen = mutableListOf<Float>()
        backgroundScope.launch { phone.runner.progress.collect { seen += it } }
        val result = phone.run()
        val rounds = result.realRounds + result.silentRounds
        assertEquals("one step for every round", minOf(rounds, 19), seen.distinct().size - 1)
    }

    @Test
    fun aMotorThatCannotBeMeasuredIsTheUsersCall() = runTest {
        val phone = phone(strongest = 0.0)
        launch {
            phone.runner.stage.first { it == Stage.CANNOT_MEASURE }
            phone.runner.decide(tryAgain = false)
        }
        assertNull(phone.run().strongest)
    }

    @Test
    fun aChoiceDoesNotWaitForTheSpokenGuidance() = runTest {
        val phone = phone(strongest = 0.0)
        val test = async { phone.run() }
        phone.runner.stage.first { it == Stage.CANNOT_MEASURE }
        delay(500) // The phone speaks for three seconds.
        phone.runner.decide(tryAgain = false)
        delay(100)
        assertEquals(Stage.PLACING, phone.runner.stage.value)
        assertNull(test.await().strongest)
    }

    @Test
    fun aVoiceThatIsNotHeardCanBeReplacedByAButton() = runTest {
        val phone = phone(site = Site.RIGHT_FOOT, byVoice = true, hearsVoice = false) { if (it >= 0.5) answerAfter(300) }
        launch {
            phone.runner.stage.first { it == Stage.NO_ANSWER }
            phone.runner.decide(tryAgain = false)
        }
        assertTrue("answers during the buzz count again", phone.run().inRange)
    }

    @Test
    fun aFootTestWaitsForAButtonThatReachesThePhone() = runTest {
        // Bluetooth earphones, say. Someone who feels every buzz would be told that they feel none.
        val phone = phone(site = Site.RIGHT_FOOT) { if (it >= 0.5) answerAfter(300) }
        phone.buttonWorks = false
        val test = async { phone.run() }
        phone.runner.stage.first { it == Stage.NO_ANSWER }
        delay(60_000)
        assertFalse(Stage.CALIBRATING in phone.stages)

        phone.buttonWorks = true
        phone.runner.decide(tryAgain = true)
        assertTrue(test.await().inRange)
    }

    @Test
    fun aFootTestWaitsUntilThePhoneLiesFaceDown() = runTest {
        // This phone lies face up, so the test must not start.
        val phone = PretendPhone(this, 5.0, faceDown = false, hearsVoice = true) {}
        phone.runner = TestRunner(phone, Setup("me", Site.LEFT_FOOT, false, true, 0), Random(1))
        val test = backgroundScope.launch { phone.run() }
        delay(60_000)
        assertTrue(test.isActive)
        assertFalse(Stage.CALIBRATING in phone.stages)
    }
}
