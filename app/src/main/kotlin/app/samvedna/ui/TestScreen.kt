package app.samvedna.ui

import android.content.Context
import android.os.SystemClock
import android.view.WindowManager
import androidx.activity.compose.LocalActivity
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import app.samvedna.R
import app.samvedna.core.Round
import app.samvedna.core.Site
import app.samvedna.core.TestResult
import app.samvedna.device.TestPhone
import app.samvedna.run.Setup
import app.samvedna.run.Stage
import app.samvedna.run.TestRunner

/** Joins the real phone to the runner for one test. */
private class LiveTest(private val context: Context, private val setup: Setup) {
    val phone = TestPhone(context, setup) { stage -> words(stage) }
    val runner = TestRunner(phone, setup)

    private fun words(stage: Stage): String = context.getString(stageWords(stage, setup.site, runner.byVoice))

    /** Touches and keys report their time in milliseconds since start-up, without the time the phone slept. */
    fun answer(uptimeMs: Long) {
        val agoNs = (SystemClock.uptimeMillis() - uptimeMs) * 1_000_000
        runner.answer(phone.nowNs() - agoNs)
    }
}

@Composable
fun TestScreen(
    setup: Setup,
    onAnswerKey: (((Long) -> Unit)?) -> Unit,
    onStop: () -> Unit,
    onDone: (TestResult, List<Round>) -> Unit,
) {
    val context = LocalContext.current
    val window = LocalActivity.current?.window
    val live = remember { LiveTest(context, setup) }
    val stage by live.runner.stage.collectAsState()
    val progress by live.runner.progress.collectAsState()

    DisposableEffect(Unit) {
        live.phone.start(live.runner::answer)
        onAnswerKey(live::answer)
        window?.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        onDispose {
            live.phone.stop()
            onAnswerKey(null)
            window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
    }
    LaunchedEffect(Unit) {
        val result = live.runner.run(System::currentTimeMillis)
        onDone(result, live.runner.rounds)
    }
    // A test cannot go on behind another app or with the screen off.
    LifecycleEventEffect(Lifecycle.Event.ON_STOP) { onStop() }

    TestContent(stage, progress, setup.site, live.runner.byVoice, live.runner::finger, live::answer, live.runner::decide, onStop)
}

/** Nothing here may change during a round, or it would give away whether a buzz was played. */
@Composable
fun TestContent(
    stage: Stage,
    progress: Float,
    site: Site,
    byVoice: Boolean,
    onFinger: (Boolean) -> Unit,
    onAnswer: (Long) -> Unit,
    onDecide: (Boolean) -> Unit,
    onStop: () -> Unit,
) {
    Column(
        Modifier.fillMaxSize().background(Palette.Paper).safeDrawingPadding().padding(horizontal = 20.dp, vertical = 8.dp),
        Arrangement.spacedBy(16.dp),
        Alignment.CenterHorizontally,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            LinearProgressIndicator(
                { progress },
                Modifier.weight(1f).heightIn(min = 10.dp),
                color = Palette.Blue,
                trackColor = Palette.BlueMist,
                drawStopIndicator = {},
            )
            TextButton(onStop, Modifier.padding(start = 12.dp).heightIn(min = 56.dp)) {
                Text(stringResource(R.string.stop), color = Palette.Coral, style = MaterialTheme.typography.labelLarge)
            }
        }
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()), Arrangement.spacedBy(20.dp, Alignment.CenterVertically)) {
            Text(
                stringResource(stageWords(stage, site, byVoice)),
                Modifier.fillMaxWidth(),
                style = MaterialTheme.typography.titleLarge,
                textAlign = TextAlign.Center,
            )
            when (stage) {
                Stage.NO_ANSWER -> if (byVoice) {
                    Decision(R.string.hint_hear, R.string.use_button, onDecide)
                } else {
                    Decision(R.string.hint_button, goOn = null, onDecide)
                }
                Stage.CANNOT_MEASURE -> Decision(R.string.hint_measure, R.string.without_measuring, onDecide)
                else -> if (site.isFoot) FootPicture()
            }
        }
        val deciding = stage == Stage.NO_ANSWER || stage == Stage.CANNOT_MEASURE
        if (!site.isFoot && !deciding) {
            FingerSpot(onFinger)
            if (byVoice) VoiceReminder() else AnswerButton(onAnswer)
        }
    }
}

@Composable
private fun Decision(hint: Int, goOn: Int?, onDecide: (Boolean) -> Unit) {
    Note(stringResource(hint), Modifier.fillMaxWidth())
    BigButton(stringResource(R.string.try_again)) { onDecide(true) }
    if (goOn != null) QuietButton(stringResource(goOn)) { onDecide(false) }
}

/** Where the tested finger rests for the whole test. */
@Composable
private fun FingerSpot(onFinger: (Boolean) -> Unit) {
    var touched by remember { mutableStateOf(false) }
    DisposableEffect(Unit) { onDispose { onFinger(false) } }
    Box(
        Modifier
            .padding(26.dp)
            .size(148.dp)
            .drawBehind {
                for (i in 1..2) {
                    drawCircle(Palette.Blue.copy(alpha = 0.3f / i), size.width / 2 + (12 * i).dp.toPx(), style = Stroke(2.dp.toPx()))
                }
                drawCircle(if (touched) Color(0xFFB9C9EC) else Palette.BlueMist)
                drawCircle(Palette.Blue, style = Stroke(4.dp.toPx()))
            }
            .pointerInput(Unit) {
                awaitEachGesture {
                    awaitFirstDown()
                    touched = true
                    onFinger(true)
                    do {
                        val event = awaitPointerEvent()
                    } while (event.changes.any { it.pressed })
                    touched = false
                    onFinger(false)
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        Text(
            stringResource(R.string.finger_here),
            color = Palette.BlueDeep,
            style = MaterialTheme.typography.titleMedium,
            textAlign = TextAlign.Center,
        )
    }
}

/** It reacts the same way to every touch, also to one that comes at the wrong moment. */
@Composable
private fun AnswerButton(onAnswer: (Long) -> Unit) {
    var pressed by remember { mutableStateOf(false) }
    Surface(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 190.dp)
            .pointerInput(Unit) {
                awaitEachGesture {
                    onAnswer(awaitFirstDown().uptimeMillis)
                    pressed = true
                    do {
                        val event = awaitPointerEvent()
                    } while (event.changes.any { it.pressed })
                    pressed = false
                }
            },
        MaterialTheme.shapes.large,
        color = if (pressed) Palette.BlueDeep else Palette.Blue,
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(stringResource(R.string.felt_it), color = Color.White, style = MaterialTheme.typography.headlineSmall)
        }
    }
}

@Composable
private fun VoiceReminder() {
    Surface(
        Modifier.fillMaxWidth().heightIn(min = 120.dp),
        MaterialTheme.shapes.large,
        color = Palette.BlueMist,
        border = BorderStroke(1.dp, Palette.Blue),
    ) {
        Column(Modifier.padding(16.dp), Arrangement.spacedBy(8.dp, Alignment.CenterVertically), Alignment.CenterHorizontally) {
            Icon(painterResource(R.drawable.ic_mic), contentDescription = null, Modifier.size(36.dp), tint = Palette.BlueDeep)
            Text(stringResource(R.string.answer_voice), color = Palette.BlueDeep, style = MaterialTheme.typography.headlineSmall)
        }
    }
}
