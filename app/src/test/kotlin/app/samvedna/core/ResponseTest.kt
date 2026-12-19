package app.samvedna.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.log10
import kotlin.math.max

class ResponseTest {
    /** The calibration pulses of a phone whose motor gives [motor] m/s² at each level. */
    private fun pulses(noise: Double = 0.008, motor: (Int) -> Double) = Response.CALIBRATION_LEVELS.map {
        it to SignalCheck(SignalVerdict.OK, motor(it), noise, shift = 0.0, frequencyHz = 170.0)
    }

    private fun assertWellSpaced(steps: List<Step>) {
        assertEquals(255, steps.last().level)
        steps.zipWithNext { weaker, stronger ->
            val gap = stronger.db - weaker.db
            assertTrue("level ${weaker.level} to ${stronger.level} is $gap dB", gap >= 1.0 - 1e-9 || stronger.level == 255)
        }
    }

    @Test
    fun withoutMeasurementsStrengthFollowsTheMotorLevel() {
        val response = Response.assumed()
        assertEquals(0.0, response.db(255), 1e-9)
        assertEquals(-5.99, response.db(128), 0.01)
        assertEquals(1, response.steps.first().level)
        assertNull(response.strongest)
        assertWellSpaced(response.steps)
    }

    @Test
    fun aMotorThatFollowsItsSettingIsMeasuredThatWay() {
        val response = Response.measured(pulses { 6.0 * it / 255 })!!
        assertEquals(6.0, response.strongest!!, 1e-9)
        assertEquals(3.01, response.vibration(128)!!, 0.01)
        for (level in listOf(1, 5, 40, 200)) assertEquals(Response.assumed().db(level), response.db(level), 0.01)
    }

    @Test
    fun aMotorWithAFloorStartsAtThatFloor() {
        val response = Response.measured(pulses { max(6.0 * it / 255, 0.5) })!!
        assertEquals(20 * log10(0.5 / 6.0), response.steps.first().db, 0.5)
        assertWellSpaced(response.steps)
    }

    @Test
    fun aMotorThatStallsIsUsedOnlyWhereItRuns() {
        val response = Response.measured(pulses { if (it >= 60) 6.0 * it / 255 else 0.0 })!!
        assertTrue("starts at level ${response.steps.first().level}", response.steps.first().level >= 60)
    }

    @Test
    fun whenOnlyTheStrongestPulseIsMeasuredTheOthersFollowTheMotorLevel() {
        val response = Response.measured(pulses(noise = 0.03) { if (it == 255) 0.36 else 0.0 })!!
        assertEquals(-9.96, response.db(81), 0.01)
        assertWellSpaced(response.steps)
    }

    @Test
    fun aPhoneThatBarelyShakesCannotBeMeasured() {
        assertNull(Response.measured(pulses { 0.1 * it / 255 }))
    }
}
