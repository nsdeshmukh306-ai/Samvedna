package app.samvedna.device

import android.annotation.SuppressLint
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import kotlin.concurrent.thread

/** Passes microphone sound on in frames of 20 ms, on its own thread. The sound is never kept. */
class Microphone(private val onFrame: (ShortArray) -> Unit) {
    @Volatile
    private var running = false

    /** The caller makes sure that the person has allowed the microphone. */
    @SuppressLint("MissingPermission")
    fun start() {
        val format = AudioFormat.ENCODING_PCM_16BIT
        val smallest = AudioRecord.getMinBufferSize(RATE, AudioFormat.CHANNEL_IN_MONO, format)
        val size = maxOf(smallest, 8 * FRAME)
        val record = AudioRecord(MediaRecorder.AudioSource.VOICE_RECOGNITION, RATE, AudioFormat.CHANNEL_IN_MONO, format, size)
        if (record.state != AudioRecord.STATE_INITIALIZED) return // Another app holds the microphone.
        running = true
        thread(name = "microphone") {
            val frame = ShortArray(FRAME)
            record.startRecording()
            while (running && record.read(frame, 0, FRAME) == FRAME) onFrame(frame)
            record.release()
        }
    }

    fun stop() {
        running = false
    }

    companion object {
        const val RATE = 16_000
        private const val FRAME = RATE / 50
    }
}
