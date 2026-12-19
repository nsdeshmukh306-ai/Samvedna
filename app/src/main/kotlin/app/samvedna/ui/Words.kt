package app.samvedna.ui

import android.content.res.Resources
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.ui.graphics.Color
import app.samvedna.R
import app.samvedna.core.Advice
import app.samvedna.core.Outcome
import app.samvedna.core.QualityIssue
import app.samvedna.core.Reason
import app.samvedna.core.Site
import app.samvedna.core.TestResult
import app.samvedna.run.Stage
import java.text.DateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.pow

/** Stored with the results of the phone's owner. Screens show it as "Me" in the language of the app. */
const val ME = "me"

fun personName(person: String, resources: Resources): String = if (person == ME) resources.getString(R.string.me) else person

@StringRes
fun siteName(site: Site): Int = when (site) {
    Site.RIGHT_FINGER -> R.string.right_finger
    Site.LEFT_FINGER -> R.string.left_finger
    Site.RIGHT_FOOT -> R.string.right_foot
    Site.LEFT_FOOT -> R.string.left_foot
}

/** The guidance for a stage, both shown and spoken. */
@StringRes
fun stageWords(stage: Stage, site: Site, byVoice: Boolean): Int = when (stage) {
    Stage.PLACING -> when (site) {
        Site.RIGHT_FINGER -> R.string.stage_place_right_finger
        Site.LEFT_FINGER -> R.string.stage_place_left_finger
        else -> R.string.stage_place_foot
    }
    Stage.RESTING_FOOT -> if (site == Site.RIGHT_FOOT) R.string.stage_rest_right_foot else R.string.stage_rest_left_foot
    Stage.ANSWER_CHECK -> if (byVoice) R.string.stage_voice_check else R.string.stage_button_check
    Stage.NO_ANSWER -> if (byVoice) R.string.stage_cannot_hear else R.string.stage_no_button
    Stage.CALIBRATING -> R.string.stage_calibrating
    Stage.CANNOT_MEASURE -> R.string.stage_cannot_measure
    Stage.PRACTICE -> when {
        byVoice -> R.string.stage_practice_voice
        site.isFoot -> R.string.stage_practice_remote
        else -> R.string.stage_practice_tap
    }
    Stage.PRACTICE_AGAIN -> R.string.stage_practice_again
    Stage.ROUNDS -> R.string.stage_rounds
    Stage.KEEP_STILL -> if (site.isFoot) R.string.stage_keep_still_foot else R.string.stage_keep_still_finger
    Stage.FINISHED -> if (site.isFoot) R.string.stage_finished_foot else R.string.stage_finished_finger
}

/** How an outcome looks and what it says. */
enum class OutcomeLook(
    @StringRes val title: Int,
    @StringRes val action: Int,
    @DrawableRes val icon: Int,
    val ink: Color,
    val mist: Color,
) {
    STEADY(R.string.steady, R.string.steady_action, R.drawable.ic_steady, Palette.Teal, Palette.TealMist),
    CHECK_FOOT(R.string.check, R.string.check_action_foot, R.drawable.ic_check, Palette.Coral, Palette.CoralMist),
    CHECK_FINGER(R.string.check, R.string.check_action_finger, R.drawable.ic_check, Palette.Coral, Palette.CoralMist),
    REPEAT(R.string.repeat, R.string.repeat_action, R.drawable.ic_repeat, Palette.Amber, Palette.AmberMist),
    BASELINE(R.string.baseline, R.string.baseline_action, R.drawable.ic_start, Palette.BlueDeep, Palette.BlueMist),
}

fun outcomeLook(outcome: Outcome, site: Site): OutcomeLook = when (outcome) {
    Outcome.STEADY -> OutcomeLook.STEADY
    Outcome.CHECK -> if (site.isFoot) OutcomeLook.CHECK_FOOT else OutcomeLook.CHECK_FINGER
    Outcome.REPEAT -> OutcomeLook.REPEAT
    Outcome.BASELINE -> OutcomeLook.BASELINE
}

/** Why the app gives this advice, in one or two sentences. */
fun reasonWords(result: TestResult, advice: Advice, resources: Resources): String = when (advice.reason) {
    Reason.SYMPTOMS -> resources.getString(R.string.reason_symptoms)
    Reason.ABOVE_RANGE -> resources.getString(R.string.reason_above_range)
    Reason.ROSE -> {
        val times = 10.0.pow(checkNotNull(advice.riseDb) / 20)
        resources.getString(R.string.reason_rose, String.format(resources.locale(), "%.1f", times))
    }
    Reason.WITHIN_USUAL -> resources.getString(R.string.reason_usual)
    Reason.NO_BASELINE -> resources.getString(R.string.reason_no_baseline)
    Reason.QUALITY -> result.quality.issues.joinToString(" ") {
        resources.getString(
            when (it) {
                QualityIssue.GUESSING -> R.string.reason_guessing
                QualityIssue.UNCERTAIN -> R.string.reason_uncertain
                QualityIssue.MOVEMENT -> R.string.reason_movement
            },
        )
    }
}

/** A strength in decibels as a share of the strongest buzz, such as 9%. */
fun share(db: Double, resources: Resources): String {
    val percent = (100 * 10.0.pow(db / 20)).coerceAtMost(100.0)
    return String.format(resources.locale(), if (percent < 9.95) "%.1f%%" else "%.0f%%", percent)
}

fun dateTime(timeMs: Long, resources: Resources): String =
    DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT, resources.locale()).format(Date(timeMs))

fun Resources.locale(): Locale = configuration.locales[0]
