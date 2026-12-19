package app.samvedna.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.samvedna.R
import app.samvedna.core.Finish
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
    val resources = LocalResources.current
    val advice = advise(result, earlier)
    val look = outcomeLook(advice.outcome, result.site)
    Page(stringResource(siteName(result.site)), onBack) {
        Text(
            "${personName(result.person, resources)} · ${dateTime(result.timeMs, resources)}",
            color = Palette.InkSoft,
            style = MaterialTheme.typography.bodyMedium,
        )
        Panel(color = look.mist) {
            Row(horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically) {
                OutcomeBadge(look)
                Text(stringResource(look.title), color = look.ink, style = MaterialTheme.typography.displaySmall)
            }
            val action = stringResource(look.action)
            val reason = reasonWords(result, advice, resources)
            Text(action, style = MaterialTheme.typography.titleLarge)
            Text(reason, style = MaterialTheme.typography.bodyLarge)
            ListenButton("${stringResource(look.title)}. $action $reason")
        }
        val reliable = result.quality.reliable
        if (reliable) WeakestBuzz(result, usualDb = advice.riseDb?.let { result.thresholdDb - it })
        Panel {
            Title(stringResource(R.string.quality_title))
            Text(stringResource(R.string.quality_value, result.quality.score), style = MaterialTheme.typography.titleMedium)
            Fact(stringResource(R.string.quality_false), stringResource(R.string.count_of, result.falseAnswers, result.silentRounds))
            Fact(stringResource(R.string.quality_repeats), "%d".format(resources.locale(), result.repeats))
        }
        if (rounds.isNotEmpty()) {
            Panel {
                Title(stringResource(R.string.rounds_title))
                Note(stringResource(R.string.rounds_note))
                RoundChart(rounds, result.thresholdDb.takeIf { reliable && result.inRange })
            }
        }
        Measurements(result)
        Note(stringResource(R.string.not_a_diagnosis))
        BigButton(stringResource(R.string.test_again), onClick = onAgain)
    }
}

/** The threshold in plain words, and its place between the weakest and the strongest buzz of this phone. */
@Composable
private fun WeakestBuzz(result: TestResult, usualDb: Double?) {
    val resources = LocalResources.current
    Panel {
        Title(stringResource(R.string.weakest_title))
        val words = when (result.finish) {
            Finish.ABOVE_RANGE -> stringResource(R.string.weakest_above)
            Finish.BELOW_RANGE -> stringResource(R.string.weakest_below)
            else -> stringResource(R.string.weakest_value, share(result.thresholdDb, resources))
        }
        Text(words, style = MaterialTheme.typography.titleMedium)
        if (result.inRange) {
            val low = share(result.thresholdDb - 2 * result.spreadDb, resources)
            val high = share(result.thresholdDb + 2 * result.spreadDb, resources)
            Note(stringResource(R.string.weakest_range, low, high))
        }
        Scale(result, usualDb)
    }
}

@Composable
private fun Scale(result: TestResult, usualDb: Double?) {
    val measurer = rememberTextMeasurer()
    val now = stringResource(R.string.marker_now)
    val usual = stringResource(R.string.marker_usual)
    Canvas(Modifier.fillMaxWidth().height(104.dp)) {
        val edge = 14.dp.toPx()
        val bar = 14.dp.toPx()
        val top = size.height / 2 - bar / 2
        fun x(db: Double) = (edge + (size.width - 2 * edge) * ((db + LOWEST_DB) / LOWEST_DB).coerceIn(0.0, 1.0)).toFloat()
        drawRoundRect(
            Brush.horizontalGradient(listOf(Palette.BlueMist, Color(0xFF9DB8F2))),
            Offset(0f, top), Size(size.width, bar), CornerRadius(bar / 2),
        )
        fun marker(db: Double, text: String, color: Color, above: Boolean) {
            val at = Offset(x(db), size.height / 2)
            drawCircle(Color.White, 12.dp.toPx(), at)
            drawCircle(color, 9.dp.toPx(), at)
            val layout = measurer.measure(text, TextStyle(Palette.Ink, 15.sp, FontWeight.SemiBold))
            val left = (at.x - layout.size.width / 2).coerceIn(0f, size.width - layout.size.width)
            val gap = 14.dp.toPx()
            drawText(layout, topLeft = Offset(left, if (above) at.y - gap - layout.size.height else at.y + gap))
        }
        if (usualDb != null) marker(usualDb, usual, Palette.InkSoft, above = false)
        if (result.finish == Finish.ABOVE_RANGE) beyond(top, bar) else marker(result.thresholdDb, now, Palette.Blue, above = true)
    }
    Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween) {
        Text(stringResource(R.string.scale_weak), color = Palette.InkSoft, style = MaterialTheme.typography.labelMedium)
        Text(stringResource(R.string.scale_strong), color = Palette.InkSoft, style = MaterialTheme.typography.labelMedium)
    }
}

/** An arrow that leaves the scale on the right: the limit lies beyond what this phone can play. */
private fun DrawScope.beyond(top: Float, bar: Float) {
    val y = top + bar / 2
    val tip = size.width
    val arm = 12.dp.toPx()
    drawLine(Palette.Coral, Offset(tip - 4 * arm, y), Offset(tip, y), 4.dp.toPx())
    drawLine(Palette.Coral, Offset(tip - arm, y - arm), Offset(tip, y), 4.dp.toPx())
    drawLine(Palette.Coral, Offset(tip - arm, y + arm), Offset(tip, y), 4.dp.toPx())
}

/** The numbers for a doctor or a researcher. */
@Composable
private fun Measurements(result: TestResult) {
    val locale = LocalResources.current.locale()
    fun vibration(value: Double) = (if (value < 1) "%.3f m/s²" else "%.2f m/s²").format(locale, value)
    Panel {
        Title(stringResource(R.string.details_title))
        if (result.inRange && result.quality.reliable) {
            val db = "%.1f dB".format(locale, result.thresholdDb)
            val measured = result.thresholdVibration?.let { "${vibration(it)}\n$db" } ?: db
            Fact(stringResource(R.string.detail_threshold), measured)
            Fact(stringResource(R.string.detail_uncertainty), "± %.1f dB".format(locale, result.spreadDb))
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

/** Reads [text] aloud for people who prefer listening to reading. */
@Composable
fun ListenButton(text: String) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var guide by remember { mutableStateOf<Guide?>(null) }
    var noVoice by remember { mutableStateOf(false) }
    DisposableEffect(Unit) { onDispose { guide?.close() } }
    TextButton(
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
        Modifier.heightIn(min = 52.dp),
    ) {
        Column(Modifier.padding(end = 10.dp)) {
            Icon(painterResource(R.drawable.ic_sound), contentDescription = null, Modifier.size(28.dp), tint = Palette.Blue)
        }
        Text(stringResource(R.string.listen), color = Palette.Blue, style = MaterialTheme.typography.labelLarge)
    }
    if (noVoice) NoVoiceWarning()
}

/** The left end of the scale: 50 dB below the strongest buzz, weaker than any phone motor can play steadily. */
private const val LOWEST_DB = 50.0
