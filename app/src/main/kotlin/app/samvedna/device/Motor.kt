package app.samvedna.device

import android.content.Context
import android.media.AudioAttributes
import android.os.Build
import android.os.VibrationAttributes
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import app.samvedna.run.PULSE_MS

/** The vibration motor of this phone. */
class Motor(context: Context) {
    private val vibrator: Vibrator = if (Build.VERSION.SDK_INT >= 31) {
        context.getSystemService(VibratorManager::class.java).defaultVibrator
    } else {
        context.getSystemService(Vibrator::class.java)
    }

    /** Some phones can only switch the motor on and off. The test cannot work on those. */
    val canSetStrength: Boolean = vibrator.hasVibrator() && vibrator.hasAmplitudeControl()

    /** The motor's own frequency as the phone reports it, or null when it does not say. */
    val ownFrequencyHz: Float? = if (Build.VERSION.SDK_INT >= 34) vibrator.resonantFrequency.takeIf { it > 0 } else null

    /** Needs Android 16, and a motor that is strong enough that far from its own frequency. */
    val canPlay80Hz: Boolean = Build.VERSION.SDK_INT >= 36 && vibrator.areEnvelopeEffectsSupported() &&
        (vibrator.frequencyProfile?.getOutputAccelerationGs(80f) ?: 0f) >= 0.1f

    /** Starts one pulse. [level] is 1 to 255. [frequencyHz] is 0 for the motor's own frequency. */
    fun play(level: Int, frequencyHz: Int) {
        val effect = if (frequencyHz > 0 && Build.VERSION.SDK_INT >= 36) {
            val hz = frequencyHz.toFloat()
            VibrationEffect.WaveformEnvelopeBuilder()
                .setInitialFrequencyHz(hz)
                .addControlPoint(level / 255f, hz, RAMP_MS)
                .addControlPoint(level / 255f, hz, PULSE_MS - 2 * RAMP_MS)
                .addControlPoint(0f, hz, RAMP_MS)
                .build()
        } else {
            VibrationEffect.createOneShot(PULSE_MS, level)
        }
        // Alarm vibrations also play in silent mode, in battery saver and with touch feedback switched off.
        if (Build.VERSION.SDK_INT >= 33) {
            vibrator.vibrate(effect, VibrationAttributes.createForUsage(VibrationAttributes.USAGE_ALARM))
        } else {
            @Suppress("DEPRECATION")
            vibrator.vibrate(effect, AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ALARM).build())
        }
    }

    fun stop() = vibrator.cancel()

    private companion object {
        const val RAMP_MS = 20L
    }
}
