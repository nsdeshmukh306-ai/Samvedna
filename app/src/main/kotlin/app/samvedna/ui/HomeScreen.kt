package app.samvedna.ui

import androidx.appcompat.app.AppCompatDelegate
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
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
    Column(
        Modifier
            .fillMaxSize()
            .background(Palette.Paper)
            .safeDrawingPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Languages()
        Hero(onStart)
        results.lastOrNull()?.let { last ->
            Title(stringResource(R.string.last_result))
            ResultRow(last, earlier = results.dropLast(1)) { onResult(last) }
            MenuRow(stringResource(R.string.past_results), onHistory)
        }
        MenuRow(stringResource(R.string.check_phone), onPhoneCheck)
        MenuRow(stringResource(R.string.about), onAbout)
        Note(stringResource(R.string.not_a_diagnosis))
    }
}

/** Each language is written in its own script, so that people can find theirs. */
@Composable
private fun Languages() {
    val current = LocalResources.current.locale().language
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        for ((tag, name) in listOf("en" to "English", "hi" to "हिन्दी", "mr" to "मराठी")) {
            val chosen = tag == current
            Box(
                Modifier
                    .clip(CircleShape)
                    .background(if (chosen) Palette.BlueDeep else Color.Transparent)
                    .selectable(chosen, role = Role.RadioButton) {
                        AppCompatDelegate.setApplicationLocales(LocaleListCompat.forLanguageTags(tag))
                    }
                    .heightIn(min = 48.dp)
                    .padding(horizontal = 18.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(name, color = if (chosen) Color.White else Palette.Ink, style = MaterialTheme.typography.bodyMedium)
            }
        }
    }
}

@Composable
private fun Hero(onStart: () -> Unit) {
    Box(Modifier.fillMaxWidth().clip(MaterialTheme.shapes.large).background(Palette.BlueDeep)) {
        Canvas(Modifier.matchParentSize()) {
            val touch = Offset(size.width * 0.86f, 62.dp.toPx())
            drawCircle(Color.White, 8.dp.toPx(), touch)
            for (i in 1..6) {
                drawCircle(Color.White.copy(alpha = 0.5f / i), (8 + 20 * i).dp.toPx(), touch, style = Stroke(2.5.dp.toPx()))
            }
        }
        Column(Modifier.padding(24.dp), Arrangement.spacedBy(10.dp)) {
            Text(stringResource(R.string.app_name_devanagari), color = Color.White, style = MaterialTheme.typography.displaySmall)
            Text(stringResource(R.string.app_name), color = Color.White, style = MaterialTheme.typography.titleLarge)
            Text(
                stringResource(R.string.tagline),
                Modifier.padding(top = 12.dp, bottom = 6.dp),
                color = Color.White,
                style = MaterialTheme.typography.bodyLarge,
            )
            Button(
                onStart,
                Modifier.fillMaxWidth().heightIn(min = 72.dp),
                shape = MaterialTheme.shapes.medium,
                colors = ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = Palette.BlueDeep),
            ) {
                Text(stringResource(R.string.start_test), style = MaterialTheme.typography.titleLarge)
            }
            Text(
                stringResource(R.string.start_test_note),
                color = Color.White.copy(alpha = 0.9f),
                style = MaterialTheme.typography.bodyMedium,
            )
        }
    }
}

@Composable
private fun MenuRow(text: String, onClick: () -> Unit) {
    Panel(Modifier.clip(MaterialTheme.shapes.medium).clickable(role = Role.Button, onClick = onClick)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(text, Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
            Icon(painterResource(R.drawable.ic_next), contentDescription = null, tint = Palette.InkSoft)
        }
    }
}

/** One past result: what was tested, when, and the outcome. */
@Composable
fun ResultRow(result: TestResult, earlier: List<TestResult>, onClick: () -> Unit) {
    val resources = LocalResources.current
    val look = outcomeLook(advise(result, earlier).outcome, result.site)
    Panel(Modifier.clip(MaterialTheme.shapes.medium).clickable(role = Role.Button, onClick = onClick)) {
        Row(horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically) {
            OutcomeBadge(look)
            Column(Modifier.weight(1f)) {
                Text(stringResource(look.title), color = look.ink, style = MaterialTheme.typography.titleMedium)
                Text(
                    "${stringResource(siteName(result.site))} · ${personName(result.person, resources)}",
                    style = MaterialTheme.typography.bodyMedium,
                )
                Text(dateTime(result.timeMs, resources), color = Palette.InkSoft, style = MaterialTheme.typography.labelMedium)
            }
            Icon(painterResource(R.drawable.ic_next), contentDescription = null, tint = Palette.InkSoft)
        }
    }
}

@Composable
fun OutcomeBadge(look: OutcomeLook, modifier: Modifier = Modifier) {
    Box(modifier.size(48.dp).clip(CircleShape).background(look.ink), contentAlignment = Alignment.Center) {
        Icon(painterResource(look.icon), contentDescription = null, tint = Color.White)
    }
}
