package app.samvedna.core

import org.junit.Assert.assertEquals
import org.junit.Test
import kotlin.random.Random

class SilentScheduleTest {
    @Test
    fun everyThreeRoundsHoldOneSilentRoundAtAVaryingPosition() {
        val schedule = SilentSchedule(Random(1))
        val positions = List(40) {
            val block = List(3) { schedule.nextIsSilent() }
            assertEquals("silent rounds in a block of three", 1, block.count { it })
            block.indexOf(true)
        }
        assertEquals(setOf(0, 1, 2), positions.toSet())
    }
}
