package dev.kkucharski.mikrusmanager.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import dev.kkucharski.mikrusmanager.ui.theme.MikrusBorder

/**
 * Pierścień postępu wspólny dla kółek w nagłówku dashboardu (odświeżanie i amfetamina).
 *
 * Rysujemy **tor** w [trackColor] i łuk od godziny 12. z zaokrągloną końcówką — dzięki temu
 * oba przyciski mają identyczny styl, a różnią się tylko kolorem i wypełnieniem.
 *
 * @param diameter zewnętrzna średnica pierścienia (nie całego przycisku)
 * @param fraction 0..1 — ile łuku wypełnić; `null` = sam tor (stan bez limitu czasu)
 */
@Composable
fun ProgressRing(
    fraction: Float?,
    color: Color,
    diameter: Dp,
    modifier: Modifier = Modifier,
    trackColor: Color = MikrusBorder,
    strokeWidth: Dp = 2.5.dp,
) {
    Canvas(modifier.size(diameter)) {
        val stroke = strokeWidth.toPx()
        drawCircle(color = trackColor, style = Stroke(width = stroke))
        val f = fraction?.coerceIn(0f, 1f)
        if (f != null && f > 0f) {
            drawArc(
                color = color,
                startAngle = -90f,
                sweepAngle = 360f * f,
                useCenter = false,
                style = Stroke(width = stroke, cap = StrokeCap.Round),
            )
        }
    }
}
