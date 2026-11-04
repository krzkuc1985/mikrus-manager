package dev.kkucharski.mikrusmanager.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import dev.kkucharski.mikrusmanager.ui.theme.MikrusDanger
import dev.kkucharski.mikrusmanager.ui.theme.MikrusOrangeBright

/** Akcja w górnym pasku dashboardu: otwórz WebSSH (terminal). */
@Composable
fun WebSshButton(modifier: Modifier = Modifier, size: Dp = 48.dp, onClick: () -> Unit) {
    TopIconButton(color = MikrusOrangeBright, onClick = onClick, modifier = modifier, size = size) {
        TerminalGlyph(it)
    }
}

/** Akcja w górnym pasku dashboardu: restart serwera (wymaga autoryzacji + potwierdzenia). */
@Composable
fun RestartButton(modifier: Modifier = Modifier, size: Dp = 48.dp, onClick: () -> Unit) {
    TopIconButton(color = MikrusDanger, onClick = onClick, modifier = modifier, size = size) {
        RestartGlyph(it)
    }
}

/** Akcja w górnym pasku dashboardu: dane dostępowe do baz (wymaga autoryzacji). */
@Composable
fun DatabasesButton(modifier: Modifier = Modifier, size: Dp = 48.dp, onClick: () -> Unit) {
    TopIconButton(color = MikrusOrangeBright, onClick = onClick, modifier = modifier, size = size) {
        DatabaseGlyph(it)
    }
}

/** Akcja w górnym pasku: dodaj serwer (＋) — ten sam styl co przyciski dashboardu. */
@Composable
fun AddServerButton(modifier: Modifier = Modifier, size: Dp = 48.dp, onClick: () -> Unit) {
    TopIconButton(color = MikrusOrangeBright, onClick = onClick, modifier = modifier, size = size) {
        PlusGlyph(it)
    }
}

@Composable
private fun TopIconButton(
    color: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    size: Dp,
    content: @Composable (Color) -> Unit,
) {
    Surface(
        onClick = onClick,
        shape = CircleShape,
        color = color.copy(alpha = 0.16f),
        border = BorderStroke(1.dp, color.copy(alpha = 0.5f)),
        modifier = modifier.size(size),
    ) {
        Box(contentAlignment = Alignment.Center) { content(color) }
    }
}

/** Plus (dodaj serwer). */
@Composable
private fun PlusGlyph(color: Color) {
    Canvas(Modifier.size(20.dp)) {
        val stroke = 2.2.dp.toPx()
        val w = size.width
        val h = size.height
        drawLine(color, Offset(w / 2f, h * 0.16f), Offset(w / 2f, h * 0.84f), stroke, StrokeCap.Round)
        drawLine(color, Offset(w * 0.16f, h / 2f), Offset(w * 0.84f, h / 2f), stroke, StrokeCap.Round)
    }
}

/** Terminal: ramka + „>_" (symbol SSH). */
@Composable
private fun TerminalGlyph(color: Color) {
    Canvas(Modifier.size(20.dp)) {
        val stroke = 1.8.dp.toPx()
        val w = size.width
        val h = size.height
        drawRoundRect(
            color = color,
            topLeft = Offset(w * 0.05f, h * 0.18f),
            size = Size(w * 0.9f, h * 0.64f),
            cornerRadius = CornerRadius(3.dp.toPx()),
            style = Stroke(width = stroke),
        )
        drawLine(color, Offset(w * 0.22f, h * 0.40f), Offset(w * 0.34f, h * 0.50f), stroke, StrokeCap.Round)
        drawLine(color, Offset(w * 0.34f, h * 0.50f), Offset(w * 0.22f, h * 0.60f), stroke, StrokeCap.Round)
        drawLine(color, Offset(w * 0.46f, h * 0.60f), Offset(w * 0.68f, h * 0.60f), stroke, StrokeCap.Round)
    }
}

/** Baza danych (cylinder). */
@Composable
private fun DatabaseGlyph(color: Color) {
    Canvas(Modifier.size(20.dp)) {
        val stroke = 1.7.dp.toPx()
        val w = size.width
        val h = size.height
        val rx = w * 0.34f
        val ry = h * 0.13f
        val cx = w / 2f
        val top = h * 0.16f
        val bottom = h * 0.84f
        drawOval(
            color = color,
            topLeft = Offset(cx - rx, top - ry),
            size = Size(rx * 2, ry * 2),
            style = Stroke(width = stroke),
        )
        drawLine(color, Offset(cx - rx, top), Offset(cx - rx, bottom), stroke)
        drawLine(color, Offset(cx + rx, top), Offset(cx + rx, bottom), stroke)
        drawArc(
            color = color,
            startAngle = 0f,
            sweepAngle = 180f,
            useCenter = false,
            topLeft = Offset(cx - rx, bottom - ry),
            size = Size(rx * 2, ry * 2),
            style = Stroke(width = stroke),
        )
        drawArc(
            color = color,
            startAngle = 0f,
            sweepAngle = 180f,
            useCenter = false,
            topLeft = Offset(cx - rx, h * 0.5f - ry),
            size = Size(rx * 2, ry * 2),
            style = Stroke(width = stroke),
        )
    }
}

/** Strzałka cykliczna (restart). */
@Composable
private fun RestartGlyph(color: Color) {
    Canvas(Modifier.size(20.dp)) {
        val stroke = 1.9.dp.toPx()
        val pad = stroke / 2 + 1.dp.toPx()
        val diameter = size.minDimension - pad * 2
        drawArc(
            color = color,
            startAngle = -55f,
            sweepAngle = 285f,
            useCenter = false,
            topLeft = Offset(pad, pad),
            size = Size(diameter, diameter),
            style = Stroke(width = stroke, cap = StrokeCap.Round),
        )
        // Grot strzałki na początku łuku.
        val cx = pad + diameter / 2
        val cy = pad + diameter / 2
        val r = diameter / 2
        val rad = Math.toRadians(-55.0)
        val ax = cx + (r * Math.cos(rad)).toFloat()
        val ay = cy + (r * Math.sin(rad)).toFloat()
        val ah = 3.6.dp.toPx()
        val path = Path().apply {
            moveTo(ax - ah * 0.4f, ay - ah)
            lineTo(ax + ah, ay - ah * 0.1f)
            lineTo(ax - ah * 0.1f, ay + ah * 0.9f)
            close()
        }
        drawPath(path, color)
    }
}
