package dev.kkucharski.mikrusmanager.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.material3.LocalContentColor
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.unit.dp

/**
 * Ikony pozycji menu („Serwery”, „Recykling”, „Ustawienia”).
 *
 * Rysowane wektorowo (`Canvas`) — spójne z pozostałymi glifami aplikacji i bez dodatkowych zależności
 * (np. `material-icons-extended`). Kolor biorą z [LocalContentColor], więc same dopasowują się do
 * stanu pozycji (wybrana / nie).
 */

@Composable
fun ServersMenuIcon(modifier: Modifier = Modifier) {
    val color = LocalContentColor.current
    Canvas(modifier.size(22.dp)) {
        val stroke = 1.7.dp.toPx()
        val w = size.width
        val h = size.height
        val shelfH = h * 0.28f
        val radius = CornerRadius(3.dp.toPx())

        // Dwie „półki” serwera (rack).
        drawRoundRect(
            color = color,
            topLeft = Offset(w * 0.12f, h * 0.17f),
            size = Size(w * 0.76f, shelfH),
            cornerRadius = radius,
            style = Stroke(stroke),
        )
        drawRoundRect(
            color = color,
            topLeft = Offset(w * 0.12f, h * 0.55f),
            size = Size(w * 0.76f, shelfH),
            cornerRadius = radius,
            style = Stroke(stroke),
        )
        // Dioda + linia „danych” na każdej półce.
        val dot = 1.4.dp.toPx()
        drawCircle(color, dot, Offset(w * 0.28f, h * 0.31f))
        drawCircle(color, dot, Offset(w * 0.28f, h * 0.69f))
        drawLine(color, Offset(w * 0.45f, h * 0.31f), Offset(w * 0.74f, h * 0.31f), stroke, StrokeCap.Round)
        drawLine(color, Offset(w * 0.45f, h * 0.69f), Offset(w * 0.74f, h * 0.69f), stroke, StrokeCap.Round)
    }
}

@Composable
fun RecyclingMenuIcon(modifier: Modifier = Modifier) {
    val color = LocalContentColor.current
    Canvas(modifier.size(22.dp)) {
        val stroke = 1.8.dp.toPx()
        val pad = stroke
        val diameter = size.minDimension - pad * 2
        val topLeft = Offset(pad, pad)
        val arcSize = Size(diameter, diameter)

        // Dwa łuki tworzące cykl (z przerwami na groty).
        drawArc(color, 0f, 132f, false, topLeft, arcSize, style = Stroke(stroke, cap = StrokeCap.Round))
        drawArc(color, 180f, 132f, false, topLeft, arcSize, style = Stroke(stroke, cap = StrokeCap.Round))

        // Grot na końcu każdego łuku — wskazuje kierunek cyklu.
        arrowHeadAt(132f, diameter, color)
        arrowHeadAt(312f, diameter, color)
    }
}

/** Grot strzałki na okręgu, obrócony o [angleDeg] (0° = godzina 3, zgodnie z `drawArc`). */
private fun DrawScope.arrowHeadAt(angleDeg: Float, diameter: Float, color: Color) {
    val radius = diameter / 2f
    val head = 3.6.dp.toPx()
    rotate(degrees = angleDeg, pivot = center) {
        val tipX = center.x + radius
        val tipY = center.y
        val path = Path().apply {
            moveTo(tipX + head * 0.2f, tipY)
            lineTo(tipX - head, tipY - head * 0.85f)
            lineTo(tipX - head, tipY + head * 0.85f)
            close()
        }
        drawPath(path, color)
    }
}

@Composable
fun SettingsMenuIcon(modifier: Modifier = Modifier) {
    val color = LocalContentColor.current
    Canvas(modifier.size(22.dp)) {
        val stroke = 1.7.dp.toPx()
        val w = size.width
        val h = size.height
        val knob = 2.3.dp.toPx()
        val rows = listOf(0.28f to 0.34f, 0.50f to 0.68f, 0.72f to 0.44f)
        rows.forEach { (y, knobX) ->
            drawLine(color, Offset(w * 0.14f, h * y), Offset(w * 0.86f, h * y), stroke, StrokeCap.Round)
            drawCircle(color, knob, Offset(w * knobX, h * y))
        }
    }
}
