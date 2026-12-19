package app.samvedna.ui

import android.Manifest
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.AudioManager
import android.provider.Settings
import android.speech.tts.TextToSpeech
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts.RequestPermission
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import app.samvedna.R
import app.samvedna.core.Site
import app.samvedna.device.Guide
import app.samvedna.device.Motor
import app.samvedna.run.Setup
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** Three short steps before a test: what to test, two safety questions, and how to sit and answer. */
@Composable
fun SetupScreen(people: List<String>, firstPerson: String, onBack: () -> Unit, onBegin: (Setup) -> Unit) {
    val context = LocalContext.current
    val motor = remember { Motor(context) }
    var step by remember { mutableIntStateOf(0) }
    var person by remember { mutableStateOf(firstPerson) }
    var site by remember { mutableStateOf(Site.RIGHT_FINGER) }
    var wound by remember { mutableStateOf<Boolean?>(null) }
    var symptoms by remember { mutableStateOf<Boolean?>(null) }
    var byVoice by remember { mutableStateOf<Boolean?>(false) }
    var microphoneDenied by remember { mutableStateOf(false) }
    var at80Hz by remember { mutableStateOf(false) }

    val askMicrophone = rememberLauncherForActivityResult(RequestPermission()) { allowed ->
        if (allowed) byVoice = true
        microphoneDenied = !allowed
    }
    val goBack: () -> Unit = { if (step == 0) onBack() else step-- }
    BackHandler(onBack = goBack)

    when (step) {
        0 -> WhereStep(people, person, { person = it }, motor.canSetStrength, goBack) { chosen ->
            site = chosen
            wound = null
            // Nobody can tap the screen under a foot, so there the person has to choose.
            byVoice = if (chosen.isFoot) null else false
            step = 1
        }
        1 -> QuestionsStep(wound, symptoms, { wound = it }, { symptoms = it }, goBack) { step = 2 }
        else -> ReadyStep(
            person = person,
            site = site,
            byVoice = byVoice,
            warnings = {
                if (microphoneDenied) Warning(stringResource(R.string.voice_denied))
                GuideWarnings()
            },
            onVoice = { chosen ->
                val permission = Manifest.permission.RECORD_AUDIO
                when {
                    !chosen -> byVoice = false
                    ContextCompat.checkSelfPermission(context, permission) == PackageManager.PERMISSION_GRANTED -> byVoice = true
                    else -> askMicrophone.launch(permission)
                }
            },
            at80Hz = at80Hz.takeIf { motor.canPlay80Hz },
            on80Hz = { at80Hz = it },
            onBack = goBack,
        ) {
            onBegin(Setup(person, site, symptoms == true, byVoice == true, frequencyHz = if (at80Hz) 80 else 0))
        }
    }
}

@Composable
fun WhereStep(
    people: List<String>,
    person: String,
    onPerson: (String) -> Unit,
    canTest: Boolean,
    onBack: () -> Unit,
    onSite: (Site) -> Unit,
) {
    val resources = LocalResources.current
    var adding by remember { mutableStateOf(false) }
    Page(stringResource(R.string.where_title), onBack) {
        if (!canTest) {
            Warning(stringResource(R.string.cannot_test))
            return@Page
        }
        for (row in listOf(listOf(Site.LEFT_FOOT, Site.RIGHT_FOOT), listOf(Site.LEFT_FINGER, Site.RIGHT_FINGER))) {
            Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(14.dp)) {
                for (site in row) {
                    Choice(stringResource(siteName(site)), false, Modifier.weight(1f), { SitePicture(site, 96.dp) }) { onSite(site) }
                }
            }
        }
        Title(stringResource(R.string.who_title))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            for (name in (people + person).distinct()) {
                Choice(personName(name, resources), name == person) { onPerson(name) }
            }
            Choice(stringResource(R.string.someone_else), false) { adding = true }
        }
    }
    if (adding) {
        var name by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { adding = false },
            title = { Text(stringResource(R.string.someone_else)) },
            text = {
                OutlinedTextField(
                    name,
                    // The results file separates its columns with commas, and spreadsheets read "=" as a formula.
                    onValueChange = { typed -> name = typed.filterNot { it in ",\"=+@\n\t" }.take(24) },
                    label = { Text(stringResource(R.string.person_hint)) },
                    singleLine = true,
                )
            },
            confirmButton = {
                TextButton(onClick = { onPerson(name.trim()); adding = false }, enabled = name.isNotBlank()) {
                    Text(stringResource(R.string.next), style = MaterialTheme.typography.labelLarge)
                }
            },
            containerColor = Color.White,
        )
    }
}

@Composable
fun QuestionsStep(
    wound: Boolean?,
    symptoms: Boolean?,
    onWound: (Boolean) -> Unit,
    onSymptoms: (Boolean) -> Unit,
    onBack: () -> Unit,
    onNext: () -> Unit,
) {
    Page(stringResource(R.string.questions_title), onBack) {
        Question(stringResource(R.string.ask_wound), wound, onWound)
        if (wound == true) Warning(stringResource(R.string.wound_stop))
        Question(stringResource(R.string.ask_symptoms), symptoms, onSymptoms)
        BigButton(stringResource(R.string.next), enabled = wound == false && symptoms != null, onClick = onNext)
    }
}

@Composable
private fun Question(text: String, answer: Boolean?, onAnswer: (Boolean) -> Unit) {
    Panel {
        Text(text, style = MaterialTheme.typography.titleMedium)
        Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(12.dp)) {
            Choice(stringResource(R.string.no), answer == false, Modifier.weight(1f)) { onAnswer(false) }
            Choice(stringResource(R.string.yes), answer == true, Modifier.weight(1f)) { onAnswer(true) }
        }
    }
}

@Composable
fun ReadyStep(
    person: String,
    site: Site,
    byVoice: Boolean?,
    warnings: @Composable () -> Unit,
    onVoice: (Boolean) -> Unit,
    at80Hz: Boolean?,
    on80Hz: (Boolean) -> Unit,
    onBack: () -> Unit,
    onBegin: () -> Unit,
) {
    val steps = if (site.isFoot) {
        listOf(R.string.ready_foot_1, R.string.ready_foot_2, R.string.ready_foot_3)
    } else {
        listOf(R.string.ready_finger_1, R.string.ready_finger_2, R.string.ready_finger_3)
    }.map { stringResource(it) }
    Page(stringResource(R.string.ready_title), onBack) {
        Note("${stringResource(siteName(site))} · ${personName(person, LocalResources.current)}")
        Panel {
            if (site.isFoot) FootPicture() else FingerPicture(left = site == Site.LEFT_FINGER)
            steps.forEachIndexed { index, text ->
                Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    Surface(Modifier.size(34.dp), CircleShape, Palette.BlueMist) {
                        Column(verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
                            Text("${index + 1}", color = Palette.BlueDeep, style = MaterialTheme.typography.titleMedium)
                        }
                    }
                    Text(text, Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
                }
            }
            ListenButton(steps.joinToString(" "))
        }
        if (site.isFoot) Warning(stringResource(R.string.never_stand))

        Title(stringResource(R.string.answer_title))
        val button = stringResource(if (site.isFoot) R.string.answer_remote else R.string.answer_tap)
        val voice = stringResource(R.string.answer_voice)
        // Under a foot the screen cannot be touched, so there the voice comes first.
        for (isVoice in if (site.isFoot) listOf(true, false) else listOf(false, true)) {
            Choice(if (isVoice) voice else button, byVoice == isVoice, Modifier.fillMaxWidth()) { onVoice(isVoice) }
        }
        if (byVoice == true) Note(stringResource(R.string.voice_note))
        if (at80Hz != null) {
            Title(stringResource(R.string.frequency_title))
            Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), Arrangement.spacedBy(12.dp)) {
                val half = Modifier.weight(1f).fillMaxHeight()
                Choice(stringResource(R.string.frequency_own), !at80Hz, half) { on80Hz(false) }
                Choice(stringResource(R.string.frequency_80), at80Hz, half) { on80Hz(true) }
            }
        }
        warnings()
        BigButton(stringResource(R.string.begin), enabled = byVoice != null, onClick = onBegin)
    }
}

@Composable
fun Warning(text: String, content: @Composable () -> Unit = {}) {
    Panel(color = Palette.CoralMist) {
        Text(text, color = Palette.Coral, style = MaterialTheme.typography.titleMedium)
        content()
    }
}

/** In the foot test nobody can see the screen, so it matters that the guide can be heard. */
@Composable
private fun GuideWarnings() {
    val context = LocalContext.current
    var muted by remember { mutableStateOf(false) }
    var speaks by remember { mutableStateOf(true) }
    val scope = rememberCoroutineScope()
    // Also on the way back from the settings, where a voice may have been added.
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        scope.launch {
            val guide = Guide(context)
            try {
                speaks = guide.canSpeak()
            } finally {
                guide.close()
            }
        }
    }
    LaunchedEffect(Unit) {
        val audio = context.getSystemService(AudioManager::class.java)
        while (true) {
            muted = audio.getStreamVolume(AudioManager.STREAM_MUSIC) == 0
            delay(500)
        }
    }
    if (!speaks) {
        NoVoiceWarning()
    } else if (muted) {
        Warning(stringResource(R.string.sound_off))
    }
}

@Composable
fun NoVoiceWarning() {
    val context = LocalContext.current
    Warning(stringResource(R.string.no_speech)) {
        QuietButton(stringResource(R.string.open_speech_settings)) { openVoiceSettings(context) }
    }
}

/** Opens the list of voices to add. Not every phone has that page, so it goes to the nearest one there is. */
private fun openVoiceSettings(context: Context) {
    for (page in listOf(TextToSpeech.Engine.ACTION_INSTALL_TTS_DATA, "com.android.settings.TTS_SETTINGS", Settings.ACTION_SETTINGS)) {
        try {
            return context.startActivity(Intent(page))
        } catch (_: ActivityNotFoundException) {
            // On to the next one.
        }
    }
}
