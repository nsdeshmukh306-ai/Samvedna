package app.samvedna.device

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.Handler
import android.os.HandlerThread
import android.os.SystemClock
import app.samvedna.core.Samples
import kotlin.math.abs

/** Keeps the latest accelerometer readings, taken as fast as the phone allows. */
class MotionSensor(context: Context) : SensorEventListener {
    private val manager = context.getSystemService(SensorManager::class.java)
    private var thread: HandlerThread? = null

    private val times = LongArray(SIZE)
    private val axes = Array(3) { FloatArray(SIZE) }
    private var count = 0
    private var offsetNs = 0L

    fun start() {
        val sensor = manager.getDefaultSensor(Sensor.TYPE_ACCELEROMETER) ?: return
        val thread = HandlerThread("motion").also { it.start() }
        manager.registerListener(this, sensor, SensorManager.SENSOR_DELAY_FASTEST, Handler(thread.looper))
        this.thread = thread
    }

    fun stop() {
        manager.unregisterListener(this)
        thread?.quitSafely()
        thread = null
    }

    @Synchronized
    override fun onSensorChanged(event: SensorEvent) {
        // A few phones count sensor time from another moment than the system clock. The first reading can be an old one,
        // so a reading that is much fresher corrects the difference.
        val late = SystemClock.elapsedRealtimeNanos() - event.timestamp
        if (count == 0 || late < offsetNs - 1_000_000_000L) offsetNs = if (abs(late) > 1_000_000_000L) late else 0
        val i = count % SIZE
        times[i] = event.timestamp + offsetNs
        for (axis in 0..2) axes[axis][i] = event.values[axis]
        count++
    }

    override fun onAccuracyChanged(sensor: Sensor, accuracy: Int) = Unit

    /** The readings between two moments, oldest first. The last 8192 are kept: about 16 seconds at 500 a second. */
    @Synchronized
    fun readings(fromNs: Long, toNs: Long): Samples {
        val kept = (maxOf(0, count - SIZE) until count).map { it % SIZE }.filter { times[it] in fromNs..toNs }
        fun axis(values: FloatArray) = FloatArray(kept.size) { values[kept[it]] }
        return Samples(LongArray(kept.size) { times[kept[it]] }, axis(axes[0]), axis(axes[1]), axis(axes[2]))
    }

    private companion object {
        const val SIZE = 8192
    }
}
