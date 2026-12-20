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
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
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

/** Short steps before a test, with one thing to do on each: the place, two safety questions, how to answer, how to sit. */
@Composable
fun SetupScreen(people: List<String>, firstPerson: String, onBack: () -> Unit, onBegin: (Setup) -> Unit) {
    val context = LocalContext.current
    val motor = remember { Motor(context) }
    var step by remember { mutableIntStateOf(0) }
    var person by remember { mutableStateOf(firstPerson) }
    var site by remember { mutableStateOf(Site.RIGHT_FINGER) }
    var wound by remember { mutableStateOf<Boolean?>(null) }
    var symptoms by remember { mutableStateOf<Boolean?>(null) }
    var byVoice by remember { mutableStateOf(false) }
    var microphoneDenied by remember { mutableStateOf(false) }
    var at80Hz by remember { mutableStateOf(false) }

    fun answerBy(voice: Boolean) {
        byVoice = voice
        microphoneDenied = false
        step = 3
    }
    val askMicrophone = rememberLauncherForActivityResult(RequestPermission()) { allowed ->
        if (allowed) answerBy(voice = true) else microphoneDenied = true
    }
    val goBack: () -> Unit = { if (step == 0) onBack() else step-- }
    BackHandler(onBack = goBack)

    when (step) {
        0 -> WhereStep(people, person, { person = it }, motor.canSetStrength, goBack) { chosen ->
            site = chosen
            wound = null
            step = 1
        }
        1 -> QuestionsStep(wound, symptoms, { wound = it }, { symptoms = it }, goBack) { step = 2 }
        2 -> AnswerStep(site.isFoot, microphoneDenied, goBack) { voice ->
            val permission = Manifest.permission.RECORD_AUDIO
            if (voice && ContextCompat.checkSelfPermission(context, permission) != PackageManager.PERMISSION_GRANTED) {
                askMicrophone.launch(permission)
            } else {
                answerBy(voice)
            }
        }
        else -> ReadyStep(person, site, { GuideWarnings() }, at80Hz.takeIf { motor.canPlay80Hz }, { at80Hz = it }, goBack) {
            onBegin(Setup(person, site, symptoms == true, byVoice, frequencyHz = if (at80Hz) 80 else 0))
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
            Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), Arrangement.spacedBy(12.dp)) {
                for (site in row) SiteTile(site, Modifier.weight(1f).fillMaxHeight()) { onSite(site) }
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
private fun SiteTile(site: Site, modifier: Modifier, onClick: () -> Unit) {
    Column(
        modifier
            .clip(MaterialTheme.shapes.large)
            .background(Color.White)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 20.dp),
        Arrangement.spacedBy(14.dp),
        Alignment.CenterHorizontally,
    ) {
        SitePicture(site, 100.dp)
        Text(stringResource(siteName(site)), style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center)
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
    Page(
        stringResource(R.string.questions_title),
        onBack,
        button = { BigButton(stringResource(R.string.next), enabled = wound == false && symptoms != null, onClick = onNext) },
    ) {
        Question(stringResource(R.string.ask_wound), wound, onWound)
        if (wound == true) Warning(stringResource(R.string.wound_stop))
        Question(stringResource(R.string.ask_symptoms), symptoms, onSymptoms)
    }
}

@Composable
private fun Question(text: String, answer: Boolean?, onAnswer: (Boolean) -> Unit) {
    Column(Modifier.padding(bottom = 16.dp), Arrangement.spacedBy(16.dp)) {
        Text(text, style = MaterialTheme.typography.titleLarge)
        Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(12.dp)) {
            Choice(stringResource(R.string.no), answer == false, Modifier.weight(1f)) { onAnswer(false) }
            Choice(stringResource(R.string.yes), answer == true, Modifier.weight(1f)) { onAnswer(true) }
        }
    }
}

/** Under a foot the screen cannot be touched, so there the voice comes first and a button of earphones second. */
@Composable
fun AnswerStep(isFoot: Boolean, microphoneDenied: Boolean, onBack: () -> Unit, onVoice: (Boolean) -> Unit) {
    Page(stringResource(R.string.answer_title), onBack) {
        if (microphoneDenied) Warning(stringResource(R.string.voice_denied))
        for (voice in listOf(isFoot, !isFoot)) {
            when {
                voice -> Way(R.drawable.ic_mic, R.string.answer_voice, R.string.voice_note) { onVoice(true) }
                isFoot -> Way(R.drawable.ic_headset, R.string.answer_remote) { onVoice(false) }
                else -> Way(R.drawable.ic_touch, R.string.answer_tap) { onVoice(false) }
            }
        }
    }
}

@Composable
private fun Way(@DrawableRes icon: Int, @StringRes title: Int, @StringRes note: Int? = null, onClick: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.large)
            .background(Color.White)
            .clickable(role = Role.Button, onClick = onClick)
            .heightIn(min = 112.dp)
            .padding(20.dp),
        Arrangement.spacedBy(20.dp),
        Alignment.CenterVertically,
    ) {
        Icon(painterResource(icon), contentDescription = null, Modifier.size(40.dp), tint = Palette.Blue)
        Column(Modifier.weight(1f), Arrangement.spacedBy(4.dp)) {
            Text(stringResource(title), style = MaterialTheme.typography.titleLarge)
            if (note != null) Note(stringResource(note))
        }
    }
}

@Composable
fun ReadyStep(
    person: String,
    site: Site,
    warnings: @Composable () -> Unit,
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
    Page(
        stringResource(R.string.ready_title),
        onBack,
        button = {
            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                // It stands at the button, so that nobody starts a foot test without seeing it.
                if (site.isFoot) {
                    Text(
                        stringResource(R.string.never_stand),
                        Modifier.fillMaxWidth(),
                        color = Palette.Coral,
                        style = MaterialTheme.typography.titleMedium,
                        textAlign = TextAlign.Center,
                    )
                }
                BigButton(stringResource(R.string.begin), onClick = onBegin)
            }
        },
        action = { ListenButton(steps.joinToString(" "), warns = false) },
    ) {
        Note("${stringResource(siteName(site))}, ${personName(person, LocalResources.current)}")
        warnings()
        if (site.isFoot) FootPicture() else FingerPicture(left = site == Site.LEFT_FINGER)
        steps.forEachIndexed { index, text ->
            Row {
                Text(
                    "${index + 1}",
                    Modifier.alignByBaseline().widthIn(min = 36.dp),
                    color = Palette.Blue,
                    style = MaterialTheme.typography.headlineSmall,
                )
                Text(text, Modifier.weight(1f).alignByBaseline(), style = MaterialTheme.typography.bodyLarge)
            }
        }
        if (at80Hz != null) {
            Title(stringResource(R.string.frequency_title))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Choice(stringResource(R.string.frequency_own), !at80Hz) { on80Hz(false) }
                Choice(stringResource(R.string.frequency_80), at80Hz) { on80Hz(true) }
            }
        }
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
