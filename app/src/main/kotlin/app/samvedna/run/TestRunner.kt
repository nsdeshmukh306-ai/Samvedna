package app.samvedna.run

import app.samvedna.core.Response
import app.samvedna.core.Round
import app.samvedna.core.Samples
import app.samvedna.core.SignalCheck
import app.samvedna.core.SignalVerdict
import app.samvedna.core.Site
import app.samvedna.core.TestResult
import app.samvedna.core.TestSession
import app.samvedna.core.checkRound
import app.samvedna.core.restingZ
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.math.min
import kotlin.random.Random

/** What the test is doing. Each stage has its own words on the screen and its own spoken guidance. */
enum class Stage {
    PLACING, RESTING_FOOT, ANSWER_CHECK, NO_ANSWER, CALIBRATING, CANNOT_MEASURE, PRACTICE, PRACTICE_AGAIN, ROUNDS, KEEP_STILL, FINISHED
}

/** What a test needs from the phone it runs on. Times are in nanoseconds since the phone was switched on. */
interface Phone {
    fun nowNs(): Long

    /** Starts one pulse of [PULSE_MS] and returns at once. */
    fun play(level: Int)

    fun readings(fromNs: Long, toNs: Long): Samples

    /** Gives the spoken guidance for a stage, and returns when it has been said. */
    suspend fun say(stage: Stage)

    /** Learns how loud this person's voice is from here. Returns false when no voice was heard. */
    suspend fun hearsVoice(): Boolean

    /** Forgets what was heard so far, so that the sound of the motor does not count as an answer. */
    fun listenAfresh()
}

/** [frequencyHz] is 0 for the motor's own frequency. */
class Setup(val person: String, val site: Site, val symptoms: Boolean, val byVoice: Boolean, val frequencyHz: Int)

const val PULSE_MS = 500L

/** The motor needs a moment to stop, and the last readings need a moment to arrive. */
private const val SETTLE_MS = 60L

private const val MS = 1_000_000L

/** Plays one pulse and measures it, up to three times when the phone moves. */
suspend fun Phone.measure(level: Int): SignalCheck? {
    repeat(3) {
        delay(450)
        val startNs = nowNs()
        play(level)
        delay(PULSE_MS + SETTLE_MS)
        val check = check(startNs, startNs + PULSE_MS * MS, pulsePlayed = true, expected = null)
        if (check?.verdict == SignalVerdict.OK) return check
    }
    return null
}

private fun Phone.check(startNs: Long, endNs: Long, pulsePlayed: Boolean, expected: Double?): SignalCheck? =
    checkRound(readings(startNs - 400 * MS, endNs), startNs, endNs, pulsePlayed, expected)

/**
 * Runs one whole test: placing the phone, measuring its motor, a practice buzz, and then the rounds.
 * Nothing on the way tells a silent round from a real one.
 */
class TestRunner(private val phone: Phone, private val setup: Setup, private val random: Random = Random.Default) {
    private val currentStage = MutableStateFlow(Stage.PLACING)
    val stage: StateFlow<Stage> = currentStage

    private val currentProgress = MutableStateFlow(0f)
    val progress: StateFlow<Float> = currentProgress

    /** The rounds that counted so far. */
    val rounds: List<Round> get() = session?.rounds.orEmpty()

    /** Turns false when the phone cannot hear the person and they choose a button instead. */
    var byVoice = setup.byVoice
        private set

    private val answers = Channel<Long>(Channel.UNLIMITED)
    private val decisions = Channel<Boolean>(Channel.CONFLATED)
    private var session: TestSession? = null
    private var fingerOnScreen = false
    private var fingerLifted = false

    /** The person says they felt a buzz. It counts only when it comes at the right moment. */
    fun answer(timeNs: Long) {
        answers.trySend(timeNs)
    }

    /** The tested finger was put on the screen, or lifted. */
    fun finger(onScreen: Boolean) {
        fingerOnScreen = onScreen
        if (!onScreen) fingerLifted = true
    }

    /** The person's choice at [Stage.NO_ANSWER] and [Stage.CANNOT_MEASURE]: try again, or go on without. */
    fun decide(tryAgain: Boolean) {
        decisions.trySend(tryAgain)
    }

    suspend fun run(clockMs: () -> Long): TestResult {
        putInPlace()
        checkAnswer()
        val startNs = phone.nowNs()
        val response = calibrate()
        practise()
        enter(Stage.ROUNDS)
        val session = TestSession(response, random).also { this.session = it }
        while (session.finish == null) playRound(session, response)
        val seconds = ((phone.nowNs() - startNs) / 1_000_000_000L).toInt()
        enter(Stage.FINISHED)
        return session.result(clockMs(), seconds, setup.person, setup.site, setup.frequencyHz, setup.symptoms)
    }

    private suspend fun enter(stage: Stage) {
        currentStage.value = stage
        phone.say(stage)
    }

    /** Waits for the person's choice. Once it is made, the rest of the spoken guidance is skipped. */
    private suspend fun ask(stage: Stage): Boolean = coroutineScope {
        val guidance = launch { enter(stage) }
        decisions.receive().also { guidance.cancel() }
    }

    private suspend fun putInPlace() {
        waitUntilInPlace(Stage.PLACING)
        if (setup.site.isFoot) {
            enter(Stage.RESTING_FOOT)
            delay(3_000)
            if (!inPlace()) waitUntilInPlace(Stage.KEEP_STILL)
        }
    }

    /** Gives the guidance for [stage] again every ten seconds until the phone lies still in its place. */
    private suspend fun waitUntilInPlace(stage: Stage) {
        while (true) {
            enter(stage)
            repeat(40) {
                if (inPlace()) return
                delay(250)
            }
        }
    }

    /** A foot rests on the back of the phone, so then the screen faces down. A finger rests on the screen. */
    private fun inPlace(): Boolean {
        val now = phone.nowNs()
        val z = restingZ(phone.readings(now - 1_000 * MS, now)) ?: return false
        return if (setup.site.isFoot) z < -8 else z > 8 && fingerOnScreen
    }

    /**
     * A voice or a button that does not reach the phone would look like lost feeling, so the person tries it first.
     * The button on the screen needs no check.
     */
    private suspend fun checkAnswer() {
        while (byVoice || setup.site.isFoot) {
            repeat(2) {
                while (answers.tryReceive().isSuccess) Unit // Only a press from now on counts.
                enter(Stage.ANSWER_CHECK)
                val arrived = if (byVoice) phone.hearsVoice() else withTimeoutOrNull(6_000) { answers.receive() } != null
                if (arrived) return
            }
            val tryAgain = ask(Stage.NO_ANSWER)
            if (!tryAgain) byVoice = false
            putInPlace()
        }
    }

    private suspend fun calibrate(): Response {
        while (true) {
            enter(Stage.CALIBRATING)
            val pulses = Response.CALIBRATION_LEVELS.mapNotNull { level -> phone.measure(level)?.let { level to it } }
            val complete = pulses.size == Response.CALIBRATION_LEVELS.size
            val response = if (complete) Response.measured(pulses) else null
            if (response != null) return response
            val tryAgain = ask(Stage.CANNOT_MEASURE)
            putInPlace()
            if (!tryAgain) return Response.assumed()
        }
    }

    /** One buzz at full strength, explained once more when there is no answer. Some people will not feel it at all. */
    private suspend fun practise() {
        for (stage in listOf(Stage.PRACTICE, Stage.PRACTICE_AGAIN)) {
            enter(stage)
            if (buzz(Response.STRONGEST_LEVEL).second != null) return
        }
    }

    private suspend fun playRound(session: TestSession, response: Response) {
        val plan = session.next()
        val level = if (plan.silent) null else plan.step.level
        val (startNs, answerNs) = buzz(level)
        // An answer knocks the phone, so look only at what came before it.
        val endNs = min(startNs + PULSE_MS * MS, (answerNs ?: Long.MAX_VALUE) - 60 * MS)
        val check = if (fingerLifted && !setup.site.isFoot) {
            SignalCheck(SignalVerdict.MOVED, vibration = 0.0, noise = 0.0, shift = 0.0, frequencyHz = 0.0)
        } else {
            phone.check(startNs, endNs, pulsePlayed = !plan.silent, expected = level?.let(response::vibration))
        }
        session.record(plan, felt = answerNs != null, check)
        currentProgress.value = min(session.rounds.size, 19) / 20f
        if (session.finish == null && check != null && check.verdict != SignalVerdict.OK) {
            delay(1_000) // The pulse itself must not look like movement.
            if (!inPlace()) waitUntilInPlace(Stage.KEEP_STILL)
            currentStage.value = Stage.ROUNDS
        }
    }

    /**
     * Waits a moment, plays a pulse (none when [level] is null) and waits for an answer.
     * Returns when the pulse started, and when the answer came.
     */
    private suspend fun buzz(level: Int?): Pair<Long, Long?> {
        fingerLifted = !fingerOnScreen
        delay(random.nextLong(900, 2100))
        while (answers.tryReceive().isSuccess) Unit // These came too early to be about this pulse.
        val startNs = phone.nowNs()
        if (level != null) phone.play(level)
        delay(PULSE_MS + SETTLE_MS)
        phone.listenAfresh()
        // Nobody reacts within 150 ms. A voice cannot be told from the sound of the motor while it runs.
        val earliestNs = startNs + (if (byVoice) PULSE_MS else 150) * MS
        val answerNs = withTimeoutOrNull(1_500) { answers.receiveAsFlow().first { it >= earliestNs } }
        return startNs to answerNs
    }
}

