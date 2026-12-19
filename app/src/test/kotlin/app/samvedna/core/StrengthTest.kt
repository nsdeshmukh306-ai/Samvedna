package app.samvedna.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class StrengthTest {
    @Test
    fun strongestLevelIsZeroDb() {
        assertEquals(0.0, Strength.toDb(255), 1e-9)
    }

    @Test
    fun halfLevelIsAboutSixDbBelowStrongest() {
        assertEquals(-5.99, Strength.toDb(128), 0.01)
    }

    @Test
    fun fractionIsTheInverseOfDb() {
        assertEquals(128 / 255.0, Strength.toFraction(Strength.toDb(128)), 1e-9)
    }

    @Test
    fun levelsSpanTheRangeInStepsOfAtLeastOneDb() {
        val levels = Strength.LEVELS
        assertEquals(1, levels.first())
        assertEquals(Strength.STRONGEST, levels.last())
        levels.zipWithNext { weaker, stronger ->
            val step = Strength.toDb(stronger) - Strength.toDb(weaker)
            assertTrue("$weaker to $stronger is $step dB", step >= 1.0 - 1e-9 || stronger == Strength.STRONGEST)
        }
    }
}
