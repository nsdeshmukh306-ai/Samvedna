package app.samvedna.core

import kotlin.random.Random

/** One round in every group of three has no vibration, at a random position, so guessing shows up. */
class SilentSchedule(private val random: Random) {
    private var position = 0
    private var silentPosition = 0

    fun nextIsSilent(): Boolean {
        if (position == 0) silentPosition = random.nextInt(GROUP)
        val silent = position == silentPosition
        position = (position + 1) % GROUP
        return silent
    }

    private companion object {
        const val GROUP = 3
    }
}
