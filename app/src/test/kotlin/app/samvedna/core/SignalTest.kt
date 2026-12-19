package app.samvedna.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin

class SignalTest {
    private val start = 2_000_000_000L
    private val end = start + 500_000_000L

    /**
     * One second before the pulse to 1.5 seconds after its start: gravity, sensor noise of 0.02 m/s² on each axis,
     * and [motion] in m/s², given the time in seconds from the pulse start.
     */
    private fun recording(rateHz: Int = 500, motion: (Double) -> Double): Samples {
        val random = java.util.Random(7)
        val count = rateHz * 5 / 2
        val times = LongArray(count) { start - 1_000_000_000L + it * 1_000_000_000L / rateHz }
        fun axis(gravity: Double, share: Double) = FloatArray(count) {
            (gravity + share * motion((times[it] - start) / 1e9) + 0.02 * random.nextGaussian()).toFloat()
        }
        return Samples(times, axis(0.3, 0.6), axis(0.1, 0.0), axis(9.8, 0.8))
    }

    private fun buzz(hz: Double, rms: Double) = { t: Double ->
        if (t in 0.0..0.5) rms * 1.4142 * sin(2 * PI * hz * t) else 0.0
    }

    private fun check(samples: Samples, played: Boolean = true, expected: Double? = null, until: Long = end) =
        checkRound(samples, start, until, played, expected)!!

    @Test
    fun measuresThePulseAndItsFrequency() {
        for (hz in listOf(80.0, 170.0)) {
            val check = check(recording(motion = buzz(hz, 0.7)))
            assertEquals(SignalVerdict.OK, check.verdict)
            assertEquals("strength at $hz Hz", 0.7, check.vibration, 0.04)
            assertEquals(hz, check.frequencyHz, 1.0)
        }
    }

    @Test
    fun measuresAPulseWeakerThanTheSensorNoise() {
        assertEquals(0.03, check(recording(motion = buzz(170.0, 0.03))).vibration, 0.01)
    }

    @Test
    fun seesAPulseThatIsTooFastForASlowSensor() {
        assertEquals(0.7, check(recording(rateHz = 200, motion = buzz(170.0, 0.7))).vibration, 0.1)
    }

    @Test
    fun theKnockOfAnAnswerIsLeftOut() {
        val samples = recording { t -> buzz(170.0, 0.7)(t) + if (t > 0.3) 5 * exp(-(t - 0.3) / 0.01) else 0.0 }
        assertEquals(0.7, check(samples, until = start + 250_000_000L).vibration, 0.07)
    }

    @Test
    fun tiltingThePhoneCountsAsMovement() {
        val check = check(recording { t -> (t / 0.3).coerceIn(0.0, 1.0) })
        assertEquals(SignalVerdict.MOVED, check.verdict)
    }

    @Test
    fun swayingBeforeThePulseCountsAsMovement() {
        val check = check(recording { t -> if (t < 0) 0.6 * sin(2 * PI * 3 * t) else 0.0 })
        assertEquals(SignalVerdict.MOVED, check.verdict)
    }

    @Test
    fun aBuzzInASilentRoundIsAStrayVibration() {
        assertEquals(SignalVerdict.STRAY_VIBRATION, check(recording(motion = buzz(170.0, 0.7)), played = false).verdict)
    }

    @Test
    fun aQuietSilentRoundIsFine() {
        val check = check(recording { 0.0 }, played = false)
        assertEquals(SignalVerdict.OK, check.verdict)
        assertTrue("${check.vibration}", check.vibration < 0.02)
    }

    @Test
    fun aPulseThatDidNotArriveIsWeak() {
        assertEquals(SignalVerdict.WEAK, check(recording(motion = buzz(170.0, 0.2)), expected = 2.0).verdict)
    }

    @Test
    fun aPulseFarStrongerThanExpectedIsAStrayVibration() {
        assertEquals(SignalVerdict.STRAY_VIBRATION, check(recording(motion = buzz(170.0, 2.0)), expected = 0.2).verdict)
    }

    @Test
    fun noReadingsMeansNoCheck() {
        val none = Samples(LongArray(0), FloatArray(0), FloatArray(0), FloatArray(0))
        assertNull(checkRound(none, start, end, true, null))
        assertNull(restingZ(none))
    }

    @Test
    fun knowsWhichWayUpARestingPhoneLies() {
        assertEquals(9.8, restingZ(recording { 0.0 })!!, 0.1)
    }

    @Test
    fun aPhoneInTheHandIsNotResting() {
        assertNull(restingZ(recording { t -> 0.6 * sin(2 * PI * 3 * t) }))
    }
}
