package app.samvedna.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.samvedna.core.Site

private val Skin = Color(0xFFC98D67)
private val Nail = Color(0xFFEBC4A9)
private val Cloth = Color(0xFFB9C9EC)

/** The hand or foot of a site, seen from above, with the tested part in blue. */
@Composable
fun SitePicture(site: Site, size: Dp = 84.dp) {
    Canvas(Modifier.size(size)) {
        val mirrored = site == Site.LEFT_FINGER || site == Site.LEFT_FOOT
        scale(if (mirrored) -1f else 1f, 1f) {
            scale(this.size.width / 100, pivot = Offset.Zero) { if (site.isFoot) foot() else hand() }
        }
    }
}

/** A right hand in a box of 100 by 100. */
private fun DrawScope.hand() {
    fun finger(x: Float, tip: Float, color: Color) =
        drawLine(color, Offset(x, 62f), Offset(x, tip), strokeWidth = 12f, cap = StrokeCap.Round)
    val rest = Cloth
    drawLine(rest, Offset(34f, 82f), Offset(13f, 58f), strokeWidth = 13f, cap = StrokeCap.Round)
    finger(48.5f, 14f, rest)
    finger(62.5f, 20f, rest)
    finger(76f, 33f, rest)
    drawRoundRect(rest, Offset(28f, 52f), Size(54f, 44f), CornerRadius(17f))
    finger(34.5f, 20f, Palette.Blue)
}

/** A right foot in a box of 100 by 100. */
private fun DrawScope.foot() {
    val sole = Path().apply {
        moveTo(27f, 42f)
        cubicTo(27f, 29f, 44f, 24f, 56f, 27f)
        cubicTo(70f, 30f, 77f, 40f, 75f, 52f)
        cubicTo(73f, 66f, 71f, 74f, 70f, 84f)
        cubicTo(69f, 95f, 60f, 98f, 54f, 98f)
        cubicTo(45f, 98f, 38f, 93f, 39f, 82f)
        cubicTo(40f, 70f, 28f, 58f, 27f, 42f)
        close()
    }
    drawPath(sole, Palette.Blue)
    drawOval(Palette.Blue, Offset(24f, 3f), Size(19f, 23f))
    drawCircle(Palette.Blue, 6.2f, Offset(50.5f, 13f))
    drawCircle(Palette.Blue, 5.5f, Offset(62.5f, 15.5f))
    drawCircle(Palette.Blue, 5f, Offset(72.5f, 21f))
    drawCircle(Palette.Blue, 4.5f, Offset(80f, 29f))
}

/** The phone on a folded cloth: one finger rests on the circle, the other hand taps the button. */
@Composable
fun FingerPicture(left: Boolean) {
    Picture {
        scale(if (left) -1f else 1f, 1f) {
            scale(size.width / 340, pivot = Offset.Zero) {
                val seam = PathEffect.dashPathEffect(floatArrayOf(7f, 5f))
                drawRoundRect(Cloth, Offset(9f, 9f), Size(322f, 182f), CornerRadius(12f), style = Stroke(1.5f, pathEffect = seam))
                drawRoundRect(Palette.Ink, Offset(118f, 18f), Size(104f, 164f), CornerRadius(16f))
                drawRoundRect(Color.White, Offset(123f, 23f), Size(94f, 154f), CornerRadius(12f))
                ripples(Offset(170f, 74f))
                drawCircle(Palette.BlueMist, 22f, Offset(170f, 74f))
                drawCircle(Palette.Blue, 22f, Offset(170f, 74f), style = Stroke(3f))
                drawRoundRect(Palette.Blue, Offset(131f, 126f), Size(78f, 42f), CornerRadius(12f))
                finger(Offset(380f, 140f), Offset(176f, 77f))
                finger(Offset(-40f, 207f), Offset(152f, 150f))
            }
        }
    }
}

/** A foot from the side, resting on a phone that lies face down on a folded cloth. */
@Composable
fun FootPicture() {
    Picture {
        scale(size.width / 340, pivot = Offset.Zero) {
            drawRect(Cloth, Offset(0f, 182f), Size(340f, 18f))
            drawRoundRect(Color.White, Offset(62f, 169f), Size(216f, 15f), CornerRadius(7f))
            drawRoundRect(Palette.Ink, Offset(82f, 158f), Size(176f, 12f), CornerRadius(5f))
            for (i in 1..3) {
                val color = Palette.Blue.copy(alpha = 1f - 0.27f * i)
                for (side in listOf(-1, 1)) {
                    val x = 170f + side * (96f + 12f * i)
                    val bend = side * 7f
                    val wave = Path().apply { moveTo(x, 152f - 2 * i); quadraticTo(x + bend, 163f, x, 174f + 2 * i) }
                    drawPath(wave, color, style = Stroke(3.5f, cap = StrokeCap.Round))
                }
            }
            val foot = Path().apply {
                moveTo(112f, 0f)
                lineTo(112f, 84f)
                cubicTo(112f, 102f, 98f, 112f, 98f, 134f)
                cubicTo(98f, 150f, 108f, 158f, 122f, 158f)
                lineTo(232f, 158f)
                cubicTo(248f, 158f, 252f, 146f, 244f, 137f)
                cubicTo(234f, 126f, 212f, 126f, 196f, 114f)
                cubicTo(176f, 99f, 164f, 84f, 164f, 58f)
                lineTo(164f, 0f)
                close()
            }
            drawPath(foot, Skin)
            drawOval(Nail, Offset(229f, 134f), Size(15f, 9f))
            drawRoundRect(Palette.BlueDeep, Offset(101f, -20f), Size(74f, 62f), CornerRadius(10f))
        }
    }
}

@Composable
private fun Picture(draw: DrawScope.() -> Unit) {
    val frame = Modifier.fillMaxWidth().aspectRatio(1.7f).clip(MaterialTheme.shapes.medium).background(Palette.BlueMist)
    Canvas(frame, draw)
}

private fun DrawScope.ripples(center: Offset) {
    for (i in 1..2) drawCircle(Palette.Blue.copy(alpha = 0.45f / i), 22f + 9 * i, center, style = Stroke(2.5f))
}

private fun DrawScope.finger(from: Offset, tip: Offset) {
    drawLine(Skin, from, tip, strokeWidth = 27f, cap = StrokeCap.Round)
    val direction = (from - tip) / (from - tip).getDistance()
    drawLine(Nail, tip - direction * 3f, tip + direction * 4f, strokeWidth = 14f, cap = StrokeCap.Round)
}
