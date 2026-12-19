package app.samvedna.ui

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** Every text colour here has at least 4.5:1 contrast on its own "Mist" background and on white. */
object Palette {
    val Ink = Color(0xFF0E1726)
    val InkSoft = Color(0xFF475569)
    val Blue = Color(0xFF2457D6)
    val BlueDeep = Color(0xFF12337F)
    val BlueMist = Color(0xFFE6EDFC)
    val Coral = Color(0xFFB3322A)
    val CoralMist = Color(0xFFFDE9E7)
    val Amber = Color(0xFF855507)
    val AmberMist = Color(0xFFFFF3DB)
    val Teal = Color(0xFF0B6A63)
    val TealMist = Color(0xFFE1F3F0)
    val Paper = Color(0xFFF5F7FB)
    val Line = Color(0xFFD6DEEA)
}

private val colors = lightColorScheme(
    primary = Palette.Blue,
    onPrimary = Color.White,
    primaryContainer = Palette.BlueMist,
    onPrimaryContainer = Palette.BlueDeep,
    background = Palette.Paper,
    onBackground = Palette.Ink,
    surface = Color.White,
    onSurface = Palette.Ink,
    onSurfaceVariant = Palette.InkSoft,
    surfaceContainerLow = Color.White,
    outline = Palette.Line,
    error = Palette.Coral,
)

/** Large by default: many people who need this test are older or have diabetes-related eye changes. */
private val type = Typography(
    displaySmall = TextStyle(fontSize = 34.sp, lineHeight = 42.sp, fontWeight = FontWeight.Bold),
    headlineSmall = TextStyle(fontSize = 26.sp, lineHeight = 34.sp, fontWeight = FontWeight.Bold),
    titleLarge = TextStyle(fontSize = 22.sp, lineHeight = 30.sp, fontWeight = FontWeight.SemiBold),
    titleMedium = TextStyle(fontSize = 19.sp, lineHeight = 26.sp, fontWeight = FontWeight.SemiBold),
    bodyLarge = TextStyle(fontSize = 19.sp, lineHeight = 28.sp),
    bodyMedium = TextStyle(fontSize = 18.sp, lineHeight = 26.sp),
    labelLarge = TextStyle(fontSize = 20.sp, lineHeight = 26.sp, fontWeight = FontWeight.SemiBold),
    labelMedium = TextStyle(fontSize = 15.sp, lineHeight = 20.sp, fontWeight = FontWeight.Medium),
)

private val shapes = Shapes(
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(20.dp),
    large = RoundedCornerShape(28.dp),
)

@Composable
fun SamvednaTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = colors, typography = type, shapes = shapes) {
        CompositionLocalProvider(LocalContentColor provides Palette.Ink, content = content)
    }
}
