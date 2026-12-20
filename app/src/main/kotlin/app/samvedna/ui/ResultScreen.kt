package app.samvedna.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.windowInsetsTopHeight
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.collapse
import androidx.compose.ui.semantics.expand
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.samvedna.R
import app.samvedna.core.Advice
import app.samvedna.core.Finish
import app.samvedna.core.Outcome
import app.samvedna.core.Round
import app.samvedna.core.TestResult
import app.samvedna.core.advise
import app.samvedna.device.Guide
import kotlinx.coroutines.launch

/** One result with its one next step. [rounds] is empty for results from the history. */
@Composable
fun ResultScreen(
    result: TestResult,
    rounds: List<Round>,
    earlier: List<TestResult>,
    onBack: () -> Unit,
    onAgain: () -> Unit,
) {
    val advice = advise(result, earlier)
    val look = outcomeLook(advice.outcome, result.site)
    val mustRepeat = advice.outcome == Outcome.REPEAT
    val scroll = rememberScrollState()
    val sides = Modifier.windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal)).padding(horizontal = Edge)
    var details by remember { mutableStateOf(false) }
    WhiteSystemSigns(bottomToo = false)
    Column(Modifier.fillMaxSize().background(Palette.Paper)) {
        // The strip behind the clock keeps its colour when the page scrolls.
        Box(Modifier.fillMaxWidth().background(look.ink).windowInsetsTopHeight(WindowInsets.safeDrawing))
        Column(Modifier.weight(1f).verticalScroll(scroll)) {
            Surface(Modifier.fillMaxWidth(), color = look.ink, contentColor = Color.White) {
                Answer(result, advice, look, sides, onBack)
            }
            Column(sides.padding(vertical = 28.dp), Arrangement.spacedBy(28.dp)) {
                if (result.quality.reliable) WeakestBuzz(result, usualDb = advice.riseDb?.let { result.thresholdDb - it })
                Column {
                    val fold = Modifier.semantics {
                        if (details) collapse { details = false; true } else expand { details = true; true }
                    }
                    MenuRow(stringResource(R.string.details), fold, turn = if (details) 270f else 90f) { details = !details }
                    if (details) Details(result, rounds)
                }
                Note(stringResource(R.string.not_a_diagnosis))
                if (!mustRepeat) QuietButton(stringResource(R.string.test_again), onClick = onAgain)
            }
        }
        Column(Modifier.windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal + WindowInsetsSides.Bottom))) {
            Footer(scroll) {
                if (mustRepeat) {
                    BigButton(stringResource(R.string.test_again), onClick = onAgain)
                } else {
                    BigButton(stringResource(R.string.done), onClick = onBack)
                }
            }
        }
    }
}

/** The outcome, what to do now, and why. */
@Composable
private fun Answer(result: TestResult, advice: Advice, look: OutcomeLook, sides: Modifier, onBack: () -> Unit) {
    val resources = LocalResources.current
    val title = stringResource(look.title)
    val action = stringResource(look.action)
    val reason = reasonWords(result, advice, resources)
    Column(sides.padding(bottom = 28.dp), Arrangement.spacedBy(12.dp)) {
        BackButton(onBack)
        Text(
            "${stringResource(siteName(result.site))}, ${personName(result.person, resources)}\n${dateTime(result.timeMs, resources)}",
            style = MaterialTheme.typography.bodyMedium,
        )
        Row(
            Modifier.semantics(mergeDescendants = true) { heading() },
            Arrangement.spacedBy(16.dp),
            Alignment.CenterVertically,
        ) {
            OutcomeBadge(look, onColor = true)
            Text(title, style = MaterialTheme.typography.displaySmall)
        }
        Text(action, style = MaterialTheme.typography.titleLarge)
        Text(reason, style = MaterialTheme.typography.bodyLarge)
        ListenButton("$title. $action $reason")
    }
}

/** The threshold as one figure, and its place between the weakest and the strongest buzz of this phone. */
@Composable
private fun WeakestBuzz(result: TestResult, usualDb: Double?) {
    val resources = LocalResources.current
    Column {
        Title(stringResource(R.string.weakest_title))
        when (result.finish) {
            Finish.ABOVE_RANGE -> Text(stringResource(R.string.weakest_above), style = MaterialTheme.typography.bodyLarge)
            Finish.BELOW_RANGE -> Text(stringResource(R.string.weakest_below), style = MaterialTheme.typography.bodyLarge)
            else -> Column(Modifier.semantics(mergeDescendants = true) {}) {
                Text(share(result.thresholdDb, resources), style = MaterialTheme.typography.displaySmall)
                Text(stringResource(R.string.weakest_of), style = MaterialTheme.typography.bodyLarge)
            }
        }
        Scale(result, usualDb)
    }
}

@Composable
private fun Scale(result: TestResult, usualDb: Double?) {
    val measurer = rememberTextMeasurer()
    val now = stringResource(R.string.marker_now)
    val usual = stringResource(R.string.marker_usual)
    val style = TextStyle(Palette.Ink, 16.sp, FontWeight.Medium, fontFamily = Anek)
    val twoLines = with(LocalDensity.current) { (2 * measurer.measure(now, style).size.height).toDp() }
    Canvas(Modifier.padding(top = 14.dp).fillMaxWidth().height(twoLines + 44.dp)) {
        val middle = size.height / 2
        val bar = 6.dp.toPx()
        val edge = 11.dp.toPx()
        fun x(db: Double) = (edge + (size.width - 2 * edge) * ((db + LOWEST_DB) / LOWEST_DB).coerceIn(0.0, 1.0)).toFloat()
        drawLine(Palette.Line, Offset(bar / 2, middle), Offset(size.width - bar / 2, middle), bar, StrokeCap.Round)
        fun label(db: Double, text: String, above: Boolean) {
            val layout = measurer.measure(text, style)
            val left = (x(db) - layout.size.width / 2).coerceIn(0f, size.width - layout.size.width)
            val gap = 14.dp.toPx()
            drawText(layout, topLeft = Offset(left, if (above) middle - gap - layout.size.height else middle + gap))
        }
        if (usualDb != null) {
            val arm = 13.dp.toPx()
            drawLine(Palette.InkSoft, Offset(x(usualDb), middle - arm), Offset(x(usualDb), middle + arm), 3.dp.toPx(), StrokeCap.Round)
            label(usualDb, usual, above = false)
        }
        if (result.finish == Finish.ABOVE_RANGE) {
            beyond(middle)
        } else {
            val at = Offset(x(result.thresholdDb), middle)
            drawCircle(Palette.Paper, edge, at)
            drawCircle(Palette.Blue, 8.dp.toPx(), at)
            label(result.thresholdDb, now, above = true)
        }
    }
    Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween) {
        Text(stringResource(R.string.scale_weak), color = Palette.InkSoft, style = MaterialTheme.typography.labelMedium)
        Text(stringResource(R.string.scale_strong), color = Palette.InkSoft, style = MaterialTheme.typography.labelMedium)
    }
}

/** An arrow that leaves the scale on the right: the limit lies beyond what this phone can play. */
private fun DrawScope.beyond(y: Float) {
    val tip = size.width
    val arm = 12.dp.toPx()
    drawLine(Palette.Coral, Offset(tip - 4 * arm, y), Offset(tip, y), 4.dp.toPx())
    drawLine(Palette.Coral, Offset(tip - arm, y - arm), Offset(tip, y), 4.dp.toPx())
    drawLine(Palette.Coral, Offset(tip - arm, y + arm), Offset(tip, y), 4.dp.toPx())
}

/** For a doctor, a researcher or a curious person: how good the test was, every round, and the numbers. */
@Composable
fun Details(result: TestResult, rounds: List<Round>) {
    val locale = LocalResources.current.locale()
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Panel {
            Title(stringResource(R.string.quality_title))
            Text(stringResource(R.string.quality_value, result.quality.score), style = MaterialTheme.typography.titleMedium)
            Fact(stringResource(R.string.quality_false), stringResource(R.string.count_of, result.falseAnswers, result.silentRounds))
            Fact(stringResource(R.string.quality_repeats), "%d".format(locale, result.repeats))
        }
        if (rounds.isNotEmpty()) {
            Panel {
                Title(stringResource(R.string.rounds_title))
                Note(stringResource(R.string.rounds_note))
                RoundChart(rounds, result.thresholdDb.takeIf { result.quality.reliable && result.inRange })
            }
        }
        Measurements(result)
    }
}

@Composable
private fun Measurements(result: TestResult) {
    val resources = LocalResources.current
    val locale = resources.locale()
    fun vibration(value: Double) = (if (value < 1) "%.3f m/s²" else "%.2f m/s²").format(locale, value)
    Panel {
        Title(stringResource(R.string.details_title))
        if (result.inRange && result.quality.reliable) {
            val db = "%.1f dB".format(locale, result.thresholdDb)
            val measured = result.thresholdVibration?.let { "${vibration(it)}\n$db" } ?: db
            Fact(stringResource(R.string.detail_threshold), measured)
            Fact(stringResource(R.string.detail_uncertainty), "± %.1f dB".format(locale, result.spreadDb))
            val low = share(result.thresholdDb - 2 * result.spreadDb, resources)
            val high = share(result.thresholdDb + 2 * result.spreadDb, resources)
            Note(stringResource(R.string.weakest_range, low, high))
        }
        val strongest = result.strongest
        Fact(
            stringResource(R.string.detail_strongest),
            if (strongest == null) stringResource(R.string.detail_unmeasured) else vibration(strongest),
        )
        if (result.frequencyHz > 0) Fact(stringResource(R.string.detail_frequency), "%d Hz".format(locale, result.frequencyHz))
        Fact(stringResource(R.string.detail_rounds), "%d + %d".format(locale, result.realRounds, result.silentRounds))
        Fact(stringResource(R.string.detail_time), stringResource(R.string.seconds, result.seconds))
    }
}

/** Reads [text] aloud for people who prefer listening to reading. A screen that already says when there is no voice turns off [warns]. */
@Composable
fun ListenButton(text: String, warns: Boolean = true) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var guide by remember { mutableStateOf<Guide?>(null) }
    var noVoice by remember { mutableStateOf(false) }
    DisposableEffect(Unit) { onDispose { guide?.close() } }
    val color = LocalContentColor.current
    Button(
        onClick = {
            val speaker = guide ?: Guide(context).also { guide = it }
            scope.launch {
                noVoice = !speaker.canSpeak()
                if (noVoice) {
                    // The next tap looks again, because a voice may have been added.
                    speaker.close()
                    guide = null
                } else {
                    speaker.say(text)
                }
            }
        },
        Modifier.heightIn(min = 56.dp),
        shape = CircleShape,
        colors = ButtonDefaults.buttonColors(containerColor = color.copy(alpha = 0.1f), contentColor = color),
    ) {
        Icon(painterResource(R.drawable.ic_sound), contentDescription = null, Modifier.size(28.dp))
        Text(stringResource(R.string.listen), Modifier.padding(start = 10.dp), style = MaterialTheme.typography.titleMedium)
    }
    if (noVoice && warns) NoVoiceWarning()
}

/** The left end of the scale: 50 dB below the strongest buzz, weaker than any phone motor can play steadily. */
private const val LOWEST_DB = 50.0
