package app.samvedna.ui

import androidx.activity.compose.LocalActivity
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import app.samvedna.R

/** The space at the left and right edge of every screen. */
val Edge = 24.dp

/**
 * A screen with a back arrow, a title and at most one main [button], which always stays in the same place at the bottom.
 * A smaller [action] can stand opposite the arrow. The rest scrolls, because many people set large text on their phone.
 */
@Composable
fun Page(
    title: String,
    onBack: () -> Unit,
    button: (@Composable () -> Unit)? = null,
    action: @Composable () -> Unit = {},
    content: @Composable ColumnScope.() -> Unit,
) {
    val scroll = rememberScrollState()
    Column(Modifier.fillMaxSize().background(Palette.Paper).safeDrawingPadding()) {
        Column(Modifier.weight(1f).verticalScroll(scroll).padding(horizontal = Edge)) {
            Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                BackButton(onBack)
                action()
            }
            Text(title, Modifier.semantics { heading() }, style = MaterialTheme.typography.headlineSmall)
            Column(Modifier.padding(vertical = 20.dp), Arrangement.spacedBy(20.dp), content = content)
        }
        if (button != null) Footer(scroll, button)
    }
}

/** Its arrow stands exactly above the text of the screen. */
@Composable
fun BackButton(onBack: () -> Unit) {
    IconButton(onBack, Modifier.offset(x = (-20).dp).size(64.dp)) {
        Icon(painterResource(R.drawable.ic_back), stringResource(R.string.back), tint = LocalContentColor.current)
    }
}

/** The place of the main button. A thin line shows when there is more to read above it. */
@Composable
fun Footer(scroll: ScrollState, button: @Composable () -> Unit) {
    HorizontalDivider(color = if (scroll.canScrollForward) Palette.Line else Color.Transparent)
    Box(Modifier.padding(horizontal = Edge, vertical = 16.dp)) { button() }
}

@Composable
fun Title(text: String) = Text(text, Modifier.semantics { heading() }, style = MaterialTheme.typography.titleLarge)

@Composable
fun Note(text: String, modifier: Modifier = Modifier) =
    Text(text, modifier, color = Palette.InkSoft, style = MaterialTheme.typography.bodyMedium)

@Composable
fun BigButton(text: String, modifier: Modifier = Modifier, enabled: Boolean = true, onClick: () -> Unit) {
    val colors = ButtonDefaults.buttonColors(disabledContainerColor = Palette.Line, disabledContentColor = Palette.InkSoft)
    Button(onClick, modifier.fillMaxWidth().heightIn(min = 64.dp), enabled, CircleShape, colors) {
        Text(text, style = MaterialTheme.typography.labelLarge, textAlign = TextAlign.Center)
    }
}

@Composable
fun QuietButton(text: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val colors = ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = Palette.Ink)
    Button(onClick, modifier.fillMaxWidth().heightIn(min = 64.dp), shape = CircleShape, colors = colors) {
        Text(text, style = MaterialTheme.typography.labelLarge, textAlign = TextAlign.Center)
    }
}

@Composable
fun Panel(modifier: Modifier = Modifier, color: Color = Color.White, content: @Composable ColumnScope.() -> Unit) {
    Surface(modifier.fillMaxWidth(), MaterialTheme.shapes.large, color, contentColor = Palette.Ink) {
        Column(Modifier.padding(20.dp), Arrangement.spacedBy(12.dp), content = content)
    }
}

/** One of several options. The chosen one turns from white to black. */
@Composable
fun Choice(text: String, chosen: Boolean, modifier: Modifier = Modifier, onChoose: () -> Unit) {
    Box(
        modifier
            .clip(CircleShape)
            .background(if (chosen) Palette.Ink else Color.White)
            .selectable(chosen, role = Role.RadioButton, onClick = onChoose)
            .heightIn(min = 56.dp)
            .padding(horizontal = 24.dp, vertical = 12.dp),
        Alignment.Center,
    ) {
        Text(
            text,
            color = if (chosen) Color.White else Palette.Ink,
            style = MaterialTheme.typography.titleMedium,
            textAlign = TextAlign.Center,
        )
    }
}

/** A line of text that opens something. [turn] turns its arrow, in degrees. */
@Composable
fun MenuRow(text: String, modifier: Modifier = Modifier, turn: Float = 0f, onClick: () -> Unit) {
    Column {
        HorizontalDivider(color = Palette.Line)
        Row(
            modifier.fillMaxWidth().clickable(role = Role.Button, onClick = onClick).heightIn(min = 64.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(text, Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
            Icon(painterResource(R.drawable.ic_next), contentDescription = null, Modifier.rotate(turn), tint = Palette.InkSoft)
        }
    }
}

/** A label on the left and its value on the right. */
@Composable
fun Fact(label: String, value: String) {
    Row(Modifier.fillMaxWidth().semantics(mergeDescendants = true) {}, Arrangement.spacedBy(16.dp)) {
        Note(label, Modifier.weight(1f))
        Text(value, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium, textAlign = TextAlign.End)
    }
}

/** Makes the clock and the other system signs white while a screen with a dark top is open. */
@Composable
fun WhiteSystemSigns(bottomToo: Boolean) {
    val window = LocalActivity.current?.window ?: return
    DisposableEffect(window, bottomToo) {
        val bars = WindowCompat.getInsetsController(window, window.decorView)
        bars.isAppearanceLightStatusBars = false
        bars.isAppearanceLightNavigationBars = !bottomToo
        onDispose {
            bars.isAppearanceLightStatusBars = true
            bars.isAppearanceLightNavigationBars = true
        }
    }
}
