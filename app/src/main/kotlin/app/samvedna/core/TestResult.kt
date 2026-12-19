package app.samvedna.core

import kotlin.math.pow
import kotlin.math.roundToInt

enum class Site(val isFoot: Boolean) { RIGHT_FINGER(false), LEFT_FINGER(false), RIGHT_FOOT(true), LEFT_FOOT(true) }

enum class QualityIssue { GUESSING, UNCERTAIN, MOVEMENT }

data class Quality(val score: Int, val issues: Set<QualityIssue>) {
    val reliable: Boolean get() = issues.isEmpty()
}

/** What one test measured. Decibels are relative to the strongest pulse of that test. */
data class TestResult(
    val timeMs: Long,
    val person: String,
    val site: Site,
    /** 0 when the motor ran at its own frequency. */
    val frequencyHz: Int,
    val finish: Finish,
    /** The strongest pulse when [finish] is ABOVE_RANGE, the weakest when it is BELOW_RANGE. */
    val thresholdDb: Double,
    val spreadDb: Double,
    /** Vibration of the strongest pulse in m/s² rms, or null when the motion sensor could not measure it. */
    val strongest: Double?,
    val realRounds: Int,
    val silentRounds: Int,
    val falseAnswers: Int,
    val repeats: Int,
    val seconds: Int,
    val symptoms: Boolean,
) {
    /** True when the test found a threshold inside what the phone can play. */
    val inRange: Boolean get() = finish == Finish.RESOLVED || finish == Finish.ROUND_LIMIT

    /** The weakest vibration the person could feel, in m/s² rms. */
    val thresholdVibration: Double? get() = strongest?.let { it * 10.0.pow(thresholdDb / 20) }

    val quality: Quality
        get() {
            val issues = buildSet {
                if (falseAnswers >= 2 && falseAnswers * 4 > silentRounds) add(QualityIssue.GUESSING)
                if (inRange && spreadDb > 3.5) add(QualityIssue.UNCERTAIN)
                if (finish == Finish.MOVEMENT) add(QualityIssue.MOVEMENT)
            }
            val doubt = if (inRange) (spreadDb - 2).coerceIn(0.0, 3.0) else 0.0
            val score = 100 - minOf(15 * falseAnswers, 60) - minOf(5 * repeats, 30) - (10 * doubt).roundToInt()
            return Quality(score.coerceAtLeast(0), issues)
        }
}
