package app.samvedna.ui

import android.content.Context
import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import app.samvedna.R
import app.samvedna.core.HistoryStore
import app.samvedna.core.Round
import app.samvedna.core.TestResult
import app.samvedna.run.Setup
import java.io.File

/** Which screen is open. It is not saved, so that a half-finished test never comes back by itself. */
private sealed interface Screen {
    data object Home : Screen
    class Preparing(val person: String) : Screen
    class Testing(val setup: Setup) : Screen
    class Showing(val result: TestResult, val rounds: List<Round>, val back: Screen) : Screen
    class History(val from: TestResult) : Screen
    data object PhoneCheck : Screen
    data object About : Screen
}

/** [onAnswerKey] gets what to do with the key of an earphone or camera remote, or null when no test is running. */
@Composable
fun App(onAnswerKey: (((Long) -> Unit)?) -> Unit) {
    val context = LocalContext.current
    val store = remember { HistoryStore(File(context.filesDir, "results.csv")) }
    var results by remember { mutableStateOf(store.all()) }
    var screen by remember { mutableStateOf<Screen>(Screen.Home) }

    val open = screen
    val goBack = { screen = if (open is Screen.Showing) open.back else Screen.Home }
    BackHandler(enabled = open != Screen.Home, onBack = goBack)
    when (open) {
        Screen.Home -> HomeScreen(
            results,
            onStart = { screen = Screen.Preparing(ME) },
            onResult = { screen = Screen.Showing(it, emptyList(), Screen.Home) },
            onHistory = { screen = Screen.History(results.last()) },
            onPhoneCheck = { screen = Screen.PhoneCheck },
            onAbout = { screen = Screen.About },
        )
        is Screen.Preparing -> SetupScreen(
            people = (listOf(ME, open.person) + results.map { it.person }).distinct(),
            firstPerson = open.person,
            onBack = goBack,
        ) { screen = Screen.Testing(it) }
        is Screen.Testing -> TestScreen(open.setup, onAnswerKey, onStop = goBack) { result, rounds ->
            store.add(result)
            results = store.all()
            screen = Screen.Showing(results.last(), rounds, Screen.Home)
        }
        is Screen.Showing -> ResultScreen(
            open.result,
            open.rounds,
            earlier = results.takeWhile { it != open.result },
            onBack = goBack,
        ) { screen = Screen.Preparing(open.result.person) }
        is Screen.History -> HistoryScreen(
            results,
            open.from,
            onBack = goBack,
            onResult = { screen = Screen.Showing(it, emptyList(), Screen.History(it)) },
            onShare = { share(context, store) },
            onDelete = {
                store.clear()
                sharedCopy(context).delete()
                results = emptyList()
                screen = Screen.Home
            },
        )
        Screen.PhoneCheck -> PhoneCheckScreen(onBack = goBack)
        Screen.About -> AboutScreen(onBack = goBack)
    }
}

/** What another app gets to read when the person shares the results. */
private fun sharedCopy(context: Context) = File(context.cacheDir, "shared/samvedna-results.csv")

/** Hands a copy of all results to the app that the person picks, such as mail or a spreadsheet. */
private fun share(context: Context, store: HistoryStore) {
    val copy = sharedCopy(context).also { it.parentFile?.mkdirs() }
    store.copyForSpreadsheet(copy)
    val send = Intent(Intent.ACTION_SEND)
        .setType("text/csv")
        .putExtra(Intent.EXTRA_STREAM, FileProvider.getUriForFile(context, "${context.packageName}.files", copy))
        .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    context.startActivity(Intent.createChooser(send, null))
}

@Composable
fun AboutScreen(onBack: () -> Unit) {
    Page(stringResource(R.string.about), onBack) {
        for ((title, text) in listOf(
            R.string.about_safe to R.string.about_safe_text,
            R.string.about_does to R.string.about_does_text,
            R.string.about_not to R.string.about_not_text,
            R.string.about_data to R.string.about_data_text,
        )) {
            Column(Modifier.padding(bottom = 12.dp), Arrangement.spacedBy(6.dp)) {
                Title(stringResource(title))
                Text(stringResource(text), style = MaterialTheme.typography.bodyLarge)
            }
        }
        Note(stringResource(R.string.not_a_diagnosis))
    }
}
