package app.samvedna.device

import android.content.Context
import android.os.SystemClock
import app.samvedna.core.Samples
import app.samvedna.core.VoiceDetector
import app.samvedna.run.Phone
import app.samvedna.run.Setup
import app.samvedna.run.Stage
import kotlinx.coroutines.delay

/** The real phone: motor, motion sensor, speaker and microphone working together. */
class TestPhone(context: Context, private val setup: Setup, private val words: (Stage) -> String) : Phone {
    private val motor = Motor(context)
    private val motion = MotionSensor(context)
    private val guide = Guide(context)
    private val voice = VoiceDetector(Microphone.RATE)
    private var microphone: Microphone? = null

    /** [onVoice] gets the time of every answer that was spoken. */
    fun start(onVoice: (Long) -> Unit) {
        motion.start()
        if (setup.byVoice) {
            microphone = Microphone { frame ->
                if (synchronized(voice) { voice.hears(frame) }) onVoice(nowNs())
            }.also { it.start() }
        }
    }

    fun stop() {
        motor.stop()
        motion.stop()
        microphone?.stop()
        guide.close()
    }

    override fun nowNs() = SystemClock.elapsedRealtimeNanos()

    override fun play(level: Int) = motor.play(level, setup.frequencyHz)

    override fun readings(fromNs: Long, toNs: Long): Samples = motion.readings(fromNs, toNs)

    override suspend fun say(stage: Stage) = guide.say(words(stage))

    override suspend fun hearsVoice(): Boolean {
        synchronized(voice) { voice.startLearning() }
        delay(3_000)
        return synchronized(voice) { voice.finishLearning() }
    }

    override fun listenAfresh() = synchronized(voice) { voice.listenAfresh() }
}
