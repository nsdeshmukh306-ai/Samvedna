package app.samvedna.core

import kotlin.math.log10
import kotlin.random.Random

/** What to do in the next round. The [step] is ignored when the round is [silent]. */
class RoundPlan(val silent: Boolean, val step: Step)

/** A round that counted. [db] is the strength that reached the person, or null in a silent round. */
class Round(val db: Double?, val felt: Boolean)

/** One test from its first round to its result. Rounds spoiled by movement or a stray vibration are repeated. */
class TestSession(private val response: Response, random: Random) {
    private val staircase = Staircase(response.steps)
    private val schedule = SilentSchedule(random)
    private val counted = mutableListOf<Round>()
    private var spoiled: RoundPlan? = null
    private var offsetDb = 0.0

    val rounds: List<Round> get() = counted
    var repeats = 0
        private set

    val finish: Finish?
        get() {
            if (repeats > MAX_REPEATS) return Finish.MOVEMENT
            val finish = staircase.finish()
            return when {
                finish != Finish.ROUND_LIMIT -> finish
                staircase.aboveRange >= 0.5 -> Finish.ABOVE_RANGE
                staircase.belowRange >= 0.5 -> Finish.BELOW_RANGE
                else -> finish
            }
        }

    fun next(): RoundPlan = spoiled ?: RoundPlan(schedule.nextIsSilent(), staircase.nextStep(offsetDb))

    /** [check] is null when the motion sensor could not judge the round. */
    fun record(plan: RoundPlan, felt: Boolean, check: SignalCheck?) {
        if (check != null && check.verdict != SignalVerdict.OK) {
            spoiled = plan
            repeats++
            return
        }
        spoiled = null
        val db = if (plan.silent) null else delivered(plan.step, check)
        counted += Round(db, felt)
        if (db != null) staircase.answer(db, felt)
    }

    /**
     * The strength the sensor measured. When a pulse is too weak to measure, the calibrated strength is corrected
     * by the last measured difference, because a foot that presses harder weakens every pulse.
     */
    private fun delivered(step: Step, check: SignalCheck?): Double {
        val strongest = response.strongest
        if (strongest != null && check != null && check.vibration >= 5 * check.noise) {
            offsetDb = 20 * log10(check.vibration / strongest) - step.db
        }
        return step.db + offsetDb
    }

    fun result(timeMs: Long, seconds: Int, person: String, site: Site, frequencyHz: Int, symptoms: Boolean): TestResult {
        val finish = checkNotNull(finish) { "The test is not finished" }
        return TestResult(
            timeMs = timeMs,
            person = person,
            site = site,
            frequencyHz = frequencyHz,
            finish = finish,
            thresholdDb = when (finish) {
                Finish.ABOVE_RANGE -> response.steps.last().db
                Finish.BELOW_RANGE -> response.steps.first().db
                else -> staircase.estimateDb
            },
            spreadDb = staircase.spreadDb,
            strongest = response.strongest,
            realRounds = counted.count { it.db != null },
            silentRounds = counted.count { it.db == null },
            falseAnswers = counted.count { it.db == null && it.felt },
            repeats = repeats,
            seconds = seconds,
            symptoms = symptoms,
        )
    }

    private companion object {
        const val MAX_REPEATS = 10
    }
}
