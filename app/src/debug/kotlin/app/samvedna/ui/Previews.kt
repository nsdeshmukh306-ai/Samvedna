package app.samvedna.ui

import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview
import app.samvedna.core.Finish
import app.samvedna.core.Round
import app.samvedna.core.SignalCheck
import app.samvedna.core.SignalVerdict
import app.samvedna.core.Site
import app.samvedna.core.TestResult
import app.samvedna.run.Stage

// Made-up results, to look at the screens without a phone. They are not in the released app.

private const val PHONE = "spec:width=400dp,height=880dp,dpi=400"
private const val LONG = "spec:width=400dp,height=1250dp,dpi=400"
private const val SMALL = "spec:width=340dp,height=640dp,dpi=320"

private const val DAY = 86_400_000L

private fun result(day: Int, db: Double, site: Site = Site.RIGHT_FINGER, person: String = ME) = TestResult(
    timeMs = 1_797_660_000_000 + day * DAY, person = person, site = site, frequencyHz = 0, finish = Finish.RESOLVED,
    thresholdDb = db, spreadDb = 1.6, strongest = 5.2, realRounds = 14, silentRounds = 6, falseAnswers = 1,
    repeats = 1, seconds = 74, symptoms = false,
)

private val steady = listOf(-24.1, -22.8, -23.6, -25.0, -23.1, -22.4).mapIndexed { i, db -> result(i * 30, db) }
private val rising = steady + listOf(-20.3, -17.9, -14.6).mapIndexed { i, db -> result(180 + i * 30, db) }
private val above = result(300, 0.0, Site.LEFT_FOOT).copy(finish = Finish.ABOVE_RANGE, falseAnswers = 0)
private val guessing = result(301, -31.0).copy(falseAnswers = 4, spreadDb = 4.2, repeats = 3)
private val guessed = List(20) { i -> if (i % 3 == 2) Round(null, i != 5 && i != 11) else Round(-6.0 - 1.5 * i, i % 5 != 4) }

private val rounds = listOf(
    Round(-6.0, true), Round(-18.0, true), Round(null, false), Round(-30.0, false), Round(-24.0, true),
    Round(null, false), Round(-28.0, false), Round(-25.0, false), Round(-21.0, true), Round(null, true),
    Round(-23.0, true), Round(-26.0, false), Round(null, false), Round(-22.0, true), Round(-24.0, false),
    Round(-23.0, true), Round(null, false), Round(-25.0, false), Round(-22.5, true), Round(null, false),
)

@Preview(device = PHONE)
@Composable
fun HomeFirst() = SamvednaTheme { HomeScreen(emptyList(), {}, {}, {}, {}, {}) }

@Preview(device = "spec:width=400dp,height=1100dp,dpi=400")
@Composable
fun HomeLater() = SamvednaTheme { HomeScreen(rising, {}, {}, {}, {}, {}) }

@Preview(device = PHONE)
@Composable
fun Where() = SamvednaTheme { WhereStep(listOf(ME, "P1"), ME, {}, true, {}) {} }

@Preview(device = PHONE)
@Composable
fun Questions() = SamvednaTheme { QuestionsStep(false, null, {}, {}, {}) {} }

@Preview(device = PHONE)
@Composable
fun QuestionsWound() = SamvednaTheme { QuestionsStep(true, null, {}, {}, {}) {} }

@Preview(device = PHONE)
@Composable
fun AnswerFinger() = SamvednaTheme { AnswerStep(isFoot = false, microphoneDenied = false, {}) {} }

@Preview(device = PHONE)
@Composable
fun AnswerFoot() = SamvednaTheme { AnswerStep(isFoot = true, microphoneDenied = true, {}) {} }

@Preview(device = PHONE)
@Composable
fun ReadyFinger() = SamvednaTheme { ReadyStep(ME, Site.RIGHT_FINGER, {}, null, {}, {}) {} }

@Preview(device = "spec:width=400dp,height=1200dp,dpi=400")
@Composable
fun ReadyFoot() = SamvednaTheme { ReadyStep("P1", Site.LEFT_FOOT, {}, false, {}, {}) {} }

@Preview(device = PHONE)
@Composable
fun TestingFinger() = SamvednaTheme { TestContent(Stage.ROUNDS, 0.35f, Site.RIGHT_FINGER, false, {}, {}, {}) {} }

@Preview(device = PHONE)
@Composable
fun TestingVoice() = SamvednaTheme { TestContent(Stage.ANSWER_CHECK, 0f, Site.LEFT_FINGER, true, {}, {}, {}) {} }

@Preview(device = PHONE)
@Composable
fun TestingFoot() = SamvednaTheme { TestContent(Stage.PLACING, 0f, Site.LEFT_FOOT, true, {}, {}, {}) {} }

@Preview(device = PHONE)
@Composable
fun TestingUnmeasured() = SamvednaTheme { TestContent(Stage.CANNOT_MEASURE, 0f, Site.RIGHT_FINGER, false, {}, {}, {}) {} }

@Preview(device = SMALL)
@Composable
fun TestingSmall() = SamvednaTheme { TestContent(Stage.ROUNDS, 0.35f, Site.RIGHT_FINGER, false, {}, {}, {}) {} }

@Preview(device = SMALL)
@Composable
fun TestingSmallUnmeasured() =
    SamvednaTheme { TestContent(Stage.CANNOT_MEASURE, 0f, Site.RIGHT_FINGER, false, {}, {}, {}) {} }

@Preview(device = LONG)
@Composable
fun ResultBaseline() = SamvednaTheme { ResultScreen(steady[0], rounds, emptyList(), {}) {} }

@Preview(device = LONG)
@Composable
fun ResultSteady() = SamvednaTheme { ResultScreen(steady.last(), rounds, steady.dropLast(1), {}) {} }

@Preview(device = LONG)
@Composable
fun ResultCheck() = SamvednaTheme { ResultScreen(rising.last(), emptyList(), rising.dropLast(1), {}) {} }

@Preview(device = "spec:width=400dp,height=1500dp,dpi=400")
@Composable
fun ResultDetails() = SamvednaTheme { Details(steady.last(), rounds) }

@Preview(device = LONG)
@Composable
fun ResultAbove() = SamvednaTheme { ResultScreen(above, emptyList(), emptyList(), {}) {} }

@Preview(device = LONG)
@Composable
fun ResultRepeat() = SamvednaTheme { ResultScreen(guessing, guessed, steady, {}) {} }

@Preview(device = LONG)
@Composable
fun History() = SamvednaTheme {
    HistoryScreen(listOf(result(-5, -21.0, Site.LEFT_FOOT, "P1")) + above.copy(timeMs = 0) + rising, rising.last(), {}, {}, {}) {}
}

@Preview(device = "spec:width=400dp,height=1200dp,dpi=400")
@Composable
fun PhoneCheck() = SamvednaTheme {
    val pulses = listOf(255, 180, 128, 90, 64, 45, 32, 23, 16, 8).map { level ->
        level to SignalCheck(SignalVerdict.OK, 6.4 * level / 255, 0.01, 0.0, 168.0)
    }
    PhoneCheckContent(true, null, false, PhoneReport(412, pulses), false, {}) {}
}

@Preview(device = "spec:width=400dp,height=1200dp,dpi=400")
@Composable
fun About() = SamvednaTheme { AboutScreen {} }

// The longest screens again, in Hindi and Marathi.

@Preview(device = "spec:width=400dp,height=1100dp,dpi=400", locale = "hi")
@Composable
fun HindiHome() = HomeLater()

@Preview(device = PHONE, locale = "hi")
@Composable
fun HindiAnswerFoot() = AnswerFoot()

@Preview(device = "spec:width=400dp,height=1300dp,dpi=400", locale = "hi")
@Composable
fun HindiReadyFoot() = ReadyFoot()

@Preview(device = SMALL, locale = "hi")
@Composable
fun HindiTestingSmall() = TestingSmall()

@Preview(device = SMALL, locale = "hi")
@Composable
fun HindiTestingSmallUnmeasured() = TestingSmallUnmeasured()

@Preview(device = LONG, locale = "hi")
@Composable
fun HindiResultCheck() = ResultCheck()

@Preview(device = LONG, locale = "hi")
@Composable
fun HindiHistory() = History()

@Preview(device = "spec:width=400dp,height=1100dp,dpi=400", locale = "mr")
@Composable
fun MarathiHome() = HomeLater()

@Preview(device = PHONE, locale = "mr")
@Composable
fun MarathiAnswerFoot() = AnswerFoot()

@Preview(device = "spec:width=400dp,height=1300dp,dpi=400", locale = "mr")
@Composable
fun MarathiReadyFoot() = ReadyFoot()

@Preview(device = SMALL, locale = "mr")
@Composable
fun MarathiTestingSmall() = TestingSmall()

@Preview(device = LONG, locale = "mr")
@Composable
fun MarathiResultSteady() = ResultSteady()

@Preview(device = LONG, locale = "mr")
@Composable
fun MarathiHistory() = History()
