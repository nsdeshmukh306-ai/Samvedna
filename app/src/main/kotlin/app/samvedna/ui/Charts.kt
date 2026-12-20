package app.samvedna.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.samvedna.R
import app.samvedna.core.Finish
import app.samvedna.core.RISE_LIMIT_DB
import app.samvedna.core.Round
import app.samvedna.core.TestResult
import app.samvedna.core.comparableDb
import java.text.SimpleDateFormat
import java.util.Date

/** Every round in order: how strong it was, and whether it was felt. Silent rounds have a line of their own below. */
@Composable
fun RoundChart(rounds: List<Round>, thresholdDb: Double?) {
    val locale = LocalResources.current.locale()
    val measurer = rememberTextMeasurer()
    val description = stringResource(R.string.rounds_title)
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Canvas(Modifier.fillMaxWidth().height(230.dp).semantics { contentDescription = description }) {
            val left = 52.dp.toPx()
            val right = size.width - 8.dp.toPx()
            val top = 14.dp.toPx()
            val silentY = size.height - 10.dp.toPx()
            val bottom = silentY - 30.dp.toPx()
            val lowest = minOf(rounds.mapNotNull { it.db }.minOrNull() ?: 0.0, -40.0) - 2
            fun y(db: Double) = (top + (bottom - top) * (db.coerceAtMost(0.0) / lowest)).toFloat()
            fun x(index: Int) = left + 10.dp.toPx() + (right - left - 18.dp.toPx()) * index / maxOf(1, rounds.size - 1)

            for ((db, percent) in listOf(0.0 to 100, -20.0 to 10, -40.0 to 1)) {
                drawLine(Palette.Line, Offset(left, y(db)), Offset(right, y(db)), 1.dp.toPx())
                label(measurer, String.format(locale, "%d%%", percent), Offset(left - 8.dp.toPx(), y(db)), alignEnd = true)
            }
            if (thresholdDb != null) referenceLine(y(thresholdDb), left, right)
            rounds.forEachIndexed { index, round ->
                val db = round.db
                when {
                    db != null -> dot(Offset(x(index), y(db)), Palette.Blue, filled = round.felt)
                    round.felt -> dot(Offset(x(index), silentY), Palette.Coral, filled = true)
                    else -> dot(Offset(x(index), silentY), Palette.InkSoft, filled = false, radius = 3.dp)
                }
            }
        }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(18.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Key(stringResource(R.string.legend_felt)) { dot(center, Palette.Blue, filled = true) }
            Key(stringResource(R.string.legend_not_felt)) { dot(center, Palette.Blue, filled = false) }
            if (thresholdDb != null) {
                Key(stringResource(R.string.detail_threshold)) { referenceLine(center.y, 0f, size.width) }
            }
            Key(stringResource(R.string.legend_silent)) { dot(center, Palette.InkSoft, filled = false, radius = 3.dp) }
            Key(stringResource(R.string.legend_false)) { dot(center, Palette.Coral, filled = true) }
        }
    }
}

/** Results of one person at one place, oldest first. Higher means that they needed a stronger buzz. */
@Composable
fun TrendChart(results: List<TestResult>, usualDb: Double?) {
    val locale = LocalResources.current.locale()
    val measurer = rememberTextMeasurer()
    val description = stringResource(R.string.trend_title)
    val usualLabel = stringResource(R.string.trend_usual)
    val limitLabel = stringResource(R.string.trend_limit)
    val up = stringResource(R.string.trend_up)
    val down = stringResource(R.string.trend_down)
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Canvas(Modifier.fillMaxWidth().height(250.dp).semantics { contentDescription = description }) {
            val labelWidth = if (usualDb == null) 0 else measurer.measure(usualLabel, LabelStyle).size.width
            val left = labelWidth + 16.dp.toPx()
            val right = size.width - 10.dp.toPx()
            val top = 34.dp.toPx()
            val bottom = size.height - 58.dp.toPx()
            val shown = results.map { it.comparableDb } + listOfNotNull(usualDb, usualDb?.plus(RISE_LIMIT_DB))
            val high = shown.max() + 3
            val low = shown.min() - 3
            fun y(db: Double) = (top + (bottom - top) * ((high - db) / (high - low))).toFloat()
            fun x(index: Int) =
                if (results.size == 1) (left + right) / 2 else left + (right - left) * index / (results.size - 1)

            label(measurer, "↑ $up", Offset(0f, 10.dp.toPx()))
            label(measurer, "↓ $down", Offset(0f, bottom + 16.dp.toPx()))
            if (usualDb != null) {
                referenceLine(y(usualDb), 0f, size.width)
                label(measurer, usualLabel, Offset(0f, y(usualDb) + 12.dp.toPx()))
                referenceLine(y(usualDb + RISE_LIMIT_DB), 0f, size.width)
                label(measurer, limitLabel, Offset(0f, y(usualDb + RISE_LIMIT_DB) - 12.dp.toPx()))
            }
            val points = results.mapIndexed { index, result -> Offset(x(index), y(result.comparableDb)) }
            line(points)
            points.forEachIndexed { index, point ->
                if (results[index].finish == Finish.ABOVE_RANGE) triangle(point) else dot(point, Palette.Blue, filled = true)
            }
            val day = SimpleDateFormat("d MMM", locale)
            val dateY = size.height - 10.dp.toPx()
            label(measurer, day.format(Date(results.first().timeMs)), Offset(0f, dateY))
            if (results.size > 1) {
                label(measurer, day.format(Date(results.last().timeMs)), Offset(size.width, dateY), alignEnd = true)
            }
        }
        if (results.any { it.finish == Finish.ABOVE_RANGE }) {
            Key(stringResource(R.string.weakest_above)) { triangle(center) }
        }
    }
}

/** The vibration that the motion sensor measured at each motor setting. Settings are 1 to 255. */
@Composable
fun SweepChart(points: List<Pair<Int, Double>>) {
    val locale = LocalResources.current.locale()
    val measurer = rememberTextMeasurer()
    val description = stringResource(R.string.phone_sweep)
    val xLabel = stringResource(R.string.phone_sweep_x)
    Canvas(Modifier.fillMaxWidth().height(230.dp).semantics { contentDescription = description }) {
        val left = 44.dp.toPx()
        val right = size.width - 18.dp.toPx()
        val top = 34.dp.toPx()
        val bottom = size.height - 50.dp.toPx()
        val strongest = points.maxOf { it.second }
        val step = listOf(0.1, 0.2, 0.5, 1.0, 2.0, 5.0, 10.0, 20.0, 50.0).first { strongest / it <= 4 }
        val highest = step * kotlin.math.ceil(strongest / step)
        fun y(vibration: Double) = (bottom - (bottom - top) * vibration / highest).toFloat()
        fun x(level: Int) = left + (right - left) * level / 255

        label(measurer, "m/s²", Offset(0f, 10.dp.toPx()))
        for (i in 0..(highest / step).toInt()) {
            val value = i * step
            drawLine(Palette.Line, Offset(left, y(value)), Offset(right, y(value)), 1.dp.toPx())
            val digits = if (step < 1) "%.1f" else "%.0f"
            label(measurer, String.format(locale, digits, value), Offset(left - 8.dp.toPx(), y(value)), alignEnd = true)
        }
        for (percent in listOf(0, 50, 100)) {
            label(measurer, String.format(locale, "%d%%", percent), Offset(x(255 * percent / 100), bottom + 14.dp.toPx()), centred = true)
        }
        label(measurer, xLabel, Offset((left + right) / 2, size.height - 10.dp.toPx()), centred = true)
        val dots = points.sortedBy { it.first }.map { (level, vibration) -> Offset(x(level), y(vibration)) }
        line(dots)
        dots.forEach { dot(it, Palette.Blue, filled = true) }
    }
}

private val LabelStyle = TextStyle(Palette.InkSoft, 15.sp, fontFamily = Anek)

/** One entry of a legend: the mark, and its meaning in normal text colour. */
@Composable
private fun Key(text: String, mark: DrawScope.() -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
        Canvas(Modifier.size(14.dp)) { mark() }
        Text(text, color = Palette.InkSoft, style = MaterialTheme.typography.labelMedium)
    }
}

/** Every point has a white ring, so that points stay apart where they overlap. */
private fun DrawScope.dot(at: Offset, color: Color, filled: Boolean, radius: Dp = 5.dp) {
    drawCircle(Color.White, radius.toPx() + 2.dp.toPx(), at)
    if (filled) {
        drawCircle(color, radius.toPx(), at)
    } else {
        drawCircle(color, radius.toPx() - 1.dp.toPx(), at, style = Stroke(2.dp.toPx()))
    }
}

/** Marks a result above the range of the phone: the true value lies somewhere higher. */
private fun DrawScope.triangle(at: Offset) {
    val r = 7.dp.toPx()
    val path = Path().apply {
        moveTo(at.x, at.y - r)
        lineTo(at.x + r, at.y + r * 0.75f)
        lineTo(at.x - r, at.y + r * 0.75f)
        close()
    }
    drawPath(path, Color.White, style = Stroke(4.dp.toPx(), join = StrokeJoin.Round))
    drawPath(path, Palette.Coral)
}

private fun DrawScope.line(points: List<Offset>) {
    points.zipWithNext { a, b -> drawLine(Palette.Blue, a, b, 2.dp.toPx(), StrokeCap.Round) }
}

private fun DrawScope.referenceLine(y: Float, left: Float, right: Float) {
    val dashes = PathEffect.dashPathEffect(floatArrayOf(6.dp.toPx(), 4.dp.toPx()))
    drawLine(Palette.InkSoft, Offset(left, y), Offset(right, y), 1.5.dp.toPx(), pathEffect = dashes)
}

private fun DrawScope.label(
    measurer: TextMeasurer,
    text: String,
    at: Offset,
    alignEnd: Boolean = false,
    centred: Boolean = false,
) {
    val layout = measurer.measure(text, LabelStyle)
    val shift = when {
        alignEnd -> layout.size.width.toFloat()
        centred -> layout.size.width / 2f
        else -> 0f
    }
    drawText(layout, topLeft = Offset(at.x - shift, at.y - layout.size.height / 2))
}
