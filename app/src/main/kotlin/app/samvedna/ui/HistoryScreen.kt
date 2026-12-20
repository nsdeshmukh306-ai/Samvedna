package app.samvedna.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import app.samvedna.R
import app.samvedna.core.TestResult
import app.samvedna.core.startingPoint
import app.samvedna.core.usualDb

/** The past results of one person at one place, and how they changed. It opens at the person and place of [from]. */
@Composable
fun HistoryScreen(
    results: List<TestResult>,
    from: TestResult,
    onBack: () -> Unit,
    onResult: (TestResult) -> Unit,
    onShare: () -> Unit,
    onDelete: () -> Unit,
) {
    val resources = LocalResources.current
    var person by remember { mutableStateOf(from.person) }
    var site by remember { mutableStateOf(from.site) }
    var deleting by remember { mutableStateOf(false) }

    Page(stringResource(R.string.past_results), onBack) {
        val shown = results.filter { it.person == person && it.site == site }
        val last = shown.lastOrNull()
        if (last == null) {
            Note(stringResource(R.string.no_results))
            return@Page
        }
        val people = results.map { it.person }.distinct().sortedByDescending { it == ME }
        if (people.size > 1) {
            Options(people, person, { personName(it, resources) }) { chosen ->
                person = chosen
                site = results.last { it.person == chosen }.site
            }
        }
        val sites = results.filter { it.person == person }.map { it.site }.distinct().sorted()
        if (sites.size > 1) Options(sites, site, { resources.getString(siteName(it)) }) { site = it }

        // Only good results that were measured in the same way belong on one line.
        val comparable = shown.filter {
            it.quality.reliable && it.frequencyHz == last.frequencyHz && (it.strongest == null) == (last.strongest == null)
        }
        if (comparable.size > 1) {
            Panel {
                Title(stringResource(R.string.trend_title))
                TrendChart(comparable, usualDb(startingPoint(last, shown.dropLast(1))))
            }
        }
        Surface(shape = MaterialTheme.shapes.large) {
            Column {
                shown.asReversed().forEachIndexed { index, result ->
                    if (index > 0) HorizontalDivider(color = Palette.Line)
                    ResultRow(result, earlier = results.subList(0, results.indexOf(result))) { onResult(result) }
                }
            }
        }
        QuietButton(stringResource(R.string.share), onClick = onShare)
        TextButton({ deleting = true }, Modifier.fillMaxWidth().heightIn(min = 56.dp)) {
            Text(stringResource(R.string.delete_all), color = Palette.Coral, style = MaterialTheme.typography.labelLarge)
        }
    }
    if (deleting) {
        AlertDialog(
            onDismissRequest = { deleting = false },
            text = { Text(stringResource(R.string.delete_question), style = MaterialTheme.typography.bodyLarge) },
            confirmButton = {
                TextButton({ deleting = false; onDelete() }) {
                    Text(stringResource(R.string.delete), color = Palette.Coral, style = MaterialTheme.typography.labelLarge)
                }
            },
            dismissButton = {
                TextButton({ deleting = false }) {
                    Text(stringResource(R.string.keep), style = MaterialTheme.typography.labelLarge)
                }
            },
            containerColor = Color.White,
        )
    }
}

@Composable
private fun <T> Options(all: List<T>, chosen: T?, name: (T) -> String, onChoose: (T) -> Unit) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        for (option in all) Choice(name(option), option == chosen) { onChoose(option) }
    }
}
