package app.samvedna.core

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

/** Motion sensor readings in m/s², oldest first. */
class Samples(val timesNs: LongArray, val x: FloatArray, val y: FloatArray, val z: FloatArray)

enum class SignalVerdict { OK, MOVED, STRAY_VIBRATION, WEAK }

/** What the motion sensor saw in one round. [vibration] and [noise] are m/s² rms. */
data class SignalCheck(
    val verdict: SignalVerdict,
    val vibration: Double,
    val noise: Double,
    /** How far the steady pull of gravity moved, in m/s². It changes when the phone tilts. */
    val shift: Double,
    val frequencyHz: Double,
)

/**
 * Compares a pulse with the quiet moment just before it. [expected] is the vibration this pulse should give, or null
 * when that is not known. Returns null when the sensor gave too few readings to judge.
 */
fun checkRound(
    samples: Samples,
    pulseStartNs: Long,
    pulseEndNs: Long,
    pulsePlayed: Boolean,
    expected: Double?,
): SignalCheck? {
    val before = samples.indicesBetween(pulseStartNs - 380 * MS, pulseStartNs - 30 * MS)
    // The motor needs about 60 ms to reach full strength.
    val during = samples.indicesBetween(pulseStartNs + 60 * MS, pulseEndNs - 10 * MS)
    if (before.count() < MIN_READINGS || during.count() < MIN_READINGS) return null

    val quiet = Excerpt(samples, before)
    val pulse = Excerpt(samples, during)
    val (vibration, frequencyHz) = pulse.strongestTone()
    val noise = quiet.strongestTone().first
    val shift = sqrt((0..2).sumOf { (pulse.means[it] - quiet.means[it]).let { d -> d * d } })

    val strayLimit = when {
        !pulsePlayed -> 0.1
        expected != null -> 3 * expected + 0.1
        else -> Double.MAX_VALUE
    }
    val verdict = when {
        shift > 0.4 || quiet.sway > 0.3 -> SignalVerdict.MOVED
        vibration > max(strayLimit, 4 * noise) -> SignalVerdict.STRAY_VIBRATION
        pulsePlayed && expected != null && expected > max(0.1, 4 * noise) && vibration < 0.3 * expected -> SignalVerdict.WEAK
        else -> SignalVerdict.OK
    }
    return SignalCheck(verdict, vibration, noise, shift, frequencyHz)
}

/**
 * The pull of gravity through the screen: about +9.8 m/s² when the phone lies on its back and -9.8 when it lies on its
 * screen. Returns null while the phone is moving, or when there are too few readings.
 */
fun restingZ(samples: Samples): Double? {
    if (samples.timesNs.size < MIN_READINGS) return null
    val excerpt = Excerpt(samples, samples.timesNs.indices)
    return if (excerpt.sway < 0.3) excerpt.means[2] else null
}

private const val MS = 1_000_000L
private const val MIN_READINGS = 10

private fun Samples.indicesBetween(fromNs: Long, toNs: Long): IntRange {
    val first = timesNs.indexOfFirst { it >= fromNs }
    val last = timesNs.indexOfLast { it <= toNs }
    return if (first < 0 || last < first) IntRange.EMPTY else first..last
}

/** A short stretch of readings, ready for frequency analysis. */
private class Excerpt(samples: Samples, range: IntRange) {
    private val seconds = range.map { (samples.timesNs[it] - samples.timesNs[range.first]) / 1e9 }.toDoubleArray()
    private val axes = listOf(samples.x, samples.y, samples.z).map { axis -> range.map { axis[it].toDouble() } }

    /** Average pull on each axis. */
    val means = axes.map { it.average() }

    /** How much the phone swung around during this stretch, in m/s² rms. */
    val sway = sqrt((0..2).sumOf { a -> axes[a].sumOf { (it - means[a]) * (it - means[a]) } / seconds.size })

    // Fade the stretch in and out (Hann window) so slow movement does not leak into the vibration band.
    private val fade = DoubleArray(seconds.size) { sin(PI * seconds[it] / seconds.last()).let { s -> s * s } }
    private val fadeSum = fade.sum()
    private val faded = axes.map { axis ->
        val mean = axis.indices.sumOf { fade[it] * axis[it] } / fadeSum
        DoubleArray(axis.size) { fade[it] * (axis[it] - mean) }
    }

    /** The strongest vibration from 20 Hz up: its size in m/s² rms, and its frequency. */
    fun strongestTone(): Pair<Double, Double> {
        val highest = min((seconds.size - 1) / seconds.last() / 2, 400.0)
        val coarse = scan(20.0, highest, 2.0)
        return scan(max(20.0, coarse.second - 2), min(highest, coarse.second + 2), 0.5)
    }

    private fun scan(fromHz: Double, toHz: Double, stepHz: Double): Pair<Double, Double> =
        generateSequence(fromHz) { it + stepHz }.takeWhile { it <= toHz }.map { rmsAt(it) to it }.maxBy { it.first }

    private fun rmsAt(hz: Double): Double {
        val cosine = DoubleArray(seconds.size) { cos(2 * PI * hz * seconds[it]) }
        val sine = DoubleArray(seconds.size) { sin(2 * PI * hz * seconds[it]) }
        val power = faded.sumOf { axis ->
            var c = 0.0
            var s = 0.0
            for (i in axis.indices) {
                c += axis[i] * cosine[i]
                s += axis[i] * sine[i]
            }
            c * c + s * s
        }
        return sqrt(2 * power) / fadeSum
    }
}
