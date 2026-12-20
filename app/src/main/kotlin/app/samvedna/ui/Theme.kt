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
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.samvedna.R

/**
 * Cool greys and one blue, which marks what to press. Text in these colours has at least 4.5:1 contrast on [Paper] and
 * on white, and white text has it on every dark colour here.
 */
object Palette {
    val Ink = Color(0xFF0B0C0E)
    val InkSoft = Color(0xFF555B66)
    val Blue = Color(0xFF1F2DE6)
    val BlueDeep = Color(0xFF151F9F)

    /** The same blue for the dark test screen. */
    val BlueBright = Color(0xFF3F5BFF)
    val Coral = Color(0xFFB0261C)
    val CoralMist = Color(0xFFFBE6E3)
    val Amber = Color(0xFF875000)
    val Teal = Color(0xFF0A665A)
    val Paper = Color(0xFFEEF0F3)
    val Line = Color(0xFFD3D7DE)
}

/**
 * Both typefaces have Latin and Devanagari letters. Gotu is for names, titles and large figures. The files of Anek have
 * less room below the letters than the original, which had lifted the words in buttons out of the middle.
 */
private val Gotu = FontFamily(Font(R.font.gotu))
val Anek = FontFamily(Font(R.font.anek_regular), Font(R.font.anek_medium, FontWeight.Medium))

private val colors = lightColorScheme(
    primary = Palette.Blue,
    onPrimary = Color.White,
    background = Palette.Paper,
    onBackground = Palette.Ink,
    surface = Color.White,
    onSurface = Palette.Ink,
    onSurfaceVariant = Palette.InkSoft,
    outline = Palette.InkSoft,
    error = Palette.Coral,
)

/** Large by default: many people who need this test are older or have diabetes-related eye changes. */
private val type = Typography(
    displaySmall = TextStyle(fontFamily = Gotu, fontSize = 42.sp, lineHeight = 54.sp),
    headlineSmall = TextStyle(fontFamily = Gotu, fontSize = 30.sp, lineHeight = 40.sp),
    titleLarge = TextStyle(fontFamily = Anek, fontSize = 23.sp, lineHeight = 31.sp, fontWeight = FontWeight.Medium),
    titleMedium = TextStyle(fontFamily = Anek, fontSize = 20.sp, lineHeight = 28.sp, fontWeight = FontWeight.Medium),
    bodyLarge = TextStyle(fontFamily = Anek, fontSize = 20.sp, lineHeight = 29.sp),
    bodyMedium = TextStyle(fontFamily = Anek, fontSize = 18.sp, lineHeight = 26.sp),
    labelLarge = TextStyle(fontFamily = Anek, fontSize = 21.sp, lineHeight = 28.sp, fontWeight = FontWeight.Medium),
    labelMedium = TextStyle(fontFamily = Anek, fontSize = 16.sp, lineHeight = 22.sp),
)

private val shapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(24.dp),
)

@Composable
fun SamvednaTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = colors, typography = type, shapes = shapes) {
        CompositionLocalProvider(LocalContentColor provides Palette.Ink, content = content)
    }
}

/** White on black, for the test itself. */
@Composable
fun NightTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = MaterialTheme.colorScheme.copy(primary = Palette.BlueBright)) {
        CompositionLocalProvider(LocalContentColor provides Color.White, content = content)
    }
}
