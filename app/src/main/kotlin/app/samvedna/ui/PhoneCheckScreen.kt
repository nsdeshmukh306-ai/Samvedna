package app.samvedna.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import app.samvedna.R
import app.samvedna.core.Response
import app.samvedna.core.SignalCheck
import app.samvedna.core.Site
import app.samvedna.device.Motor
import app.samvedna.device.TestPhone
import app.samvedna.run.Setup
import app.samvedna.run.measure

/** What the phone found out about its own motor and motion sensor. */
class PhoneReport(val readingsPerSecond: Int, val pulses: List<Pair<Int, SignalCheck>>)

/** Plays ten pulses and measures each one, to show whether this phone can run the test and how well. */
@Composable
fun PhoneCheckScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val motor = remember { Motor(context) }
    var runs by remember { mutableIntStateOf(0) }
    var busy by remember { mutableStateOf(false) }
    var report by remember { mutableStateOf<PhoneReport?>(null) }

    LaunchedEffect(runs) {
        if (runs == 0) return@LaunchedEffect
        val setup = Setup(ME, Site.RIGHT_FINGER, symptoms = false, byVoice = false, frequencyHz = 0)
        val phone = TestPhone(context, setup) { "" }
        busy = true
        phone.start {}
        try {
            val pulses = LEVELS.mapNotNull { level -> phone.measure(level)?.let { level to it } }
            val now = phone.nowNs()
            report = PhoneReport(phone.readings(now - 1_000_000_000, now).timesNs.size, pulses)
        } finally {
            phone.stop()
            busy = false
        }
    }
    PhoneCheckContent(motor.canSetStrength, motor.ownFrequencyHz, motor.canPlay80Hz, report, busy, onBack) { runs++ }
}

@Composable
fun PhoneCheckContent(
    canSetStrength: Boolean,
    ownFrequencyHz: Float?,
    canPlay80Hz: Boolean,
    report: PhoneReport?,
    busy: Boolean,
    onBack: () -> Unit,
    onMeasure: () -> Unit,
) {
    val locale = LocalResources.current.locale()
    val button = @Composable {
        BigButton(stringResource(if (busy) R.string.measuring else R.string.measure), enabled = !busy, onClick = onMeasure)
    }
    Page(stringResource(R.string.check_phone), onBack, button) {
        Text(stringResource(R.string.phone_intro), style = MaterialTheme.typography.bodyLarge)
        val strongest = report?.pulses?.firstOrNull { it.first == Response.STRONGEST_LEVEL }?.second
        val seen = strongest != null && Response.measured(report.pulses) != null
        if (!canSetStrength) {
            Warning(stringResource(R.string.cannot_test))
        } else if (report != null) {
            if (seen) {
                Row(horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.CenterVertically) {
                    OutcomeBadge(OutcomeLook.STEADY)
                    Text(stringResource(R.string.phone_ok), Modifier.weight(1f), style = MaterialTheme.typography.titleLarge)
                }
            } else {
                Warning(stringResource(R.string.phone_unseen))
            }
        }
        Panel {
            fun answer(yes: Boolean) = if (yes) R.string.yes else R.string.no
            Fact(stringResource(R.string.phone_strength), stringResource(answer(canSetStrength)))
            val frequencyHz = if (seen) strongest?.frequencyHz else ownFrequencyHz?.toDouble()
            if (frequencyHz != null) Fact(stringResource(R.string.phone_frequency), "%.0f Hz".format(locale, frequencyHz))
            Fact(stringResource(R.string.phone_80_hz), stringResource(answer(canPlay80Hz)))
            if (report != null) {
                Fact(stringResource(R.string.phone_sensor), stringResource(R.string.phone_rate, report.readingsPerSecond))
            }
            if (strongest != null) {
                Fact(stringResource(R.string.detail_strongest), "%.2f m/s²".format(locale, strongest.vibration))
            }
        }
        if (report != null && seen) {
            Panel {
                Title(stringResource(R.string.phone_sweep))
                SweepChart(report.pulses.map { (level, check) -> level to check.vibration })
            }
        }
    }
}

private val LEVELS = listOf(255, 180, 128, 90, 64, 45, 32, 23, 16, 8)
