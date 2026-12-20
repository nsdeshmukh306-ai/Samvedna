package app.samvedna.ui

import androidx.appcompat.app.AppCompatDelegate
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.os.LocaleListCompat
import app.samvedna.R
import app.samvedna.core.TestResult
import app.samvedna.core.advise

@Composable
fun HomeScreen(
    results: List<TestResult>,
    onStart: () -> Unit,
    onResult: (TestResult) -> Unit,
    onHistory: () -> Unit,
    onPhoneCheck: () -> Unit,
    onAbout: () -> Unit,
) {
    BoxWithConstraints(Modifier.fillMaxSize().background(Palette.Paper).safeDrawingPadding()) {
        Column(
            Modifier.verticalScroll(rememberScrollState()).heightIn(min = maxHeight).padding(horizontal = Edge),
            Arrangement.SpaceBetween,
        ) {
            Column {
                Languages()
                Row(Modifier.padding(top = 12.dp).semantics(mergeDescendants = true) { heading() }, Arrangement.spacedBy(12.dp)) {
                    Text(
                        stringResource(R.string.app_name_devanagari),
                        Modifier.alignByBaseline(),
                        style = MaterialTheme.typography.displaySmall,
                    )
                    Note(stringResource(R.string.app_name), Modifier.alignByBaseline())
                }
                Text(stringResource(R.string.tagline), color = Palette.InkSoft, style = MaterialTheme.typography.bodyLarge)
            }
            StartButton(onStart)
            Column {
                results.lastOrNull()?.let { last ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Note(stringResource(R.string.last_result), Modifier.weight(1f))
                        TextButton(onHistory, contentPadding = PaddingValues(0.dp)) {
                            Text(stringResource(R.string.past_results), style = MaterialTheme.typography.titleMedium)
                        }
                    }
                    Surface(Modifier.padding(bottom = 12.dp), MaterialTheme.shapes.large) {
                        ResultRow(last, earlier = results.dropLast(1)) { onResult(last) }
                    }
                }
                MenuRow(stringResource(R.string.check_phone), onClick = onPhoneCheck)
                MenuRow(stringResource(R.string.about), onClick = onAbout)
            }
        }
    }
}

/** Each language is written in its own script, so that people can find theirs. The chosen one is black and underlined. */
@Composable
private fun Languages() {
    val current = LocalResources.current.locale().language
    FlowRow(horizontalArrangement = Arrangement.spacedBy(24.dp)) {
        for ((tag, name) in listOf("en" to "English", "hi" to "हिन्दी", "mr" to "मराठी")) {
            val chosen = tag == current
            Box(
                Modifier
                    .selectable(chosen, role = Role.RadioButton) {
                        AppCompatDelegate.setApplicationLocales(LocaleListCompat.forLanguageTags(tag))
                    }
                    .drawBehind {
                        val y = size.height - 8.dp.toPx()
                        if (chosen) drawLine(Palette.Ink, Offset(0f, y), Offset(size.width, y), 2.dp.toPx())
                    }
                    .heightIn(min = 56.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(name, color = if (chosen) Palette.Ink else Palette.InkSoft, style = MaterialTheme.typography.titleMedium)
            }
        }
    }
}

/** The touch point of the logo, with its ripples. It is the one thing to press here, so it is hard to miss. */
@Composable
private fun StartButton(onStart: () -> Unit) {
    val wave by rememberInfiniteTransition().animateFloat(0f, 1f, infiniteRepeatable(tween(2400, easing = LinearEasing)))
    // It grows with the size of the letters that the person has set.
    val width = maxOf(200.dp, with(LocalDensity.current) { 170.sp.toDp() })
    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            Modifier
                .padding(vertical = 60.dp)
                .drawBehind {
                    for (i in 0 until RIPPLES) {
                        val way = (i + wave) / RIPPLES
                        val radius = size.minDimension / 2 + way * 60.dp.toPx()
                        drawCircle(Palette.Blue.copy(alpha = 0.6f * (1 - way)), radius, style = Stroke(1.5.dp.toPx()))
                    }
                }
                .size(width)
                .clip(CircleShape)
                .background(Palette.Blue)
                .clickable(role = Role.Button, onClick = onStart)
                .padding(16.dp),
            Alignment.Center,
        ) {
            Text(
                stringResource(R.string.start_test),
                color = Color.White,
                style = MaterialTheme.typography.headlineSmall,
                textAlign = TextAlign.Center,
            )
        }
        Note(stringResource(R.string.start_test_note), Modifier.padding(bottom = 20.dp))
    }
}

private const val RIPPLES = 3

/** One past result: what was tested, when, and the outcome. */
@Composable
fun ResultRow(result: TestResult, earlier: List<TestResult>, onClick: () -> Unit) {
    val resources = LocalResources.current
    val look = outcomeLook(advise(result, earlier).outcome, result.site)
    Row(
        Modifier.fillMaxWidth().clickable(role = Role.Button, onClick = onClick).padding(horizontal = 20.dp, vertical = 16.dp),
        Arrangement.spacedBy(16.dp),
        Alignment.CenterVertically,
    ) {
        OutcomeBadge(look)
        Column(Modifier.weight(1f)) {
            Text(stringResource(look.title), style = MaterialTheme.typography.titleMedium)
            Text(
                "${stringResource(siteName(result.site))}, ${personName(result.person, resources)}",
                style = MaterialTheme.typography.bodyMedium,
            )
            Text(dateTime(result.timeMs, resources), color = Palette.InkSoft, style = MaterialTheme.typography.labelMedium)
        }
        Icon(painterResource(R.drawable.ic_next), contentDescription = null, tint = Palette.InkSoft)
    }
}

/** The sign of an outcome. [onColor] is for a place that already has the colour of the outcome. */
@Composable
fun OutcomeBadge(look: OutcomeLook, onColor: Boolean = false) {
    Box(Modifier.size(48.dp).clip(CircleShape).background(if (onColor) Color.White else look.ink), Alignment.Center) {
        Icon(painterResource(look.icon), contentDescription = null, tint = if (onColor) look.ink else Color.White)
    }
}
