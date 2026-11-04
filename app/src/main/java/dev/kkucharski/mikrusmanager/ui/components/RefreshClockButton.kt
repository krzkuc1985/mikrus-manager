package dev.kkucharski.mikrusmanager.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.kkucharski.mikrusmanager.ui.theme.MikrusGold
import dev.kkucharski.mikrusmanager.ui.theme.MikrusMuted
import dev.kkucharski.mikrusmanager.ui.theme.MikrusOrangeBright

/**
 * Przełącznik trybu odświeżania w formie zegara — **ten sam kształt co przycisk amfetaminy**:
 * wypełnione kółko z delikatną obwódką, a w nim pierścień postępu.
 * - automatyczny: pomarańczowy pierścień + liczba sekund do odświeżenia,
 * - ręczny: **szary** pierścień + symbol pauzy (automat wstrzymany), bez licznika.
 *
 * W trybie ręcznym nie ma już strzałki „pull-to-refresh”.
 */
@Composable
fun RefreshClockButton(
    isAutomatic: Boolean,
    secondsRemaining: Int?,
    fraction: Float,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    size: Dp = 48.dp,
) {
    val ringColor = if (isAutomatic) MikrusOrangeBright else MikrusMuted
    val f = fraction.coerceIn(0f, 1f)

    Surface(
        onClick = onClick,
        shape = CircleShape,
        color = ringColor.copy(alpha = 0.16f),
        border = BorderStroke(1.dp, ringColor.copy(alpha = 0.5f)),
        modifier = modifier.size(size),
    ) {
        Box(contentAlignment = Alignment.Center) {
            ProgressRing(
                fraction = f,
                color = ringColor,
                diameter = size - 8.dp,
            )
            if (isAutomatic) {
                // W automacie pokazujemy, ile sekund zostało do odświeżenia (większe, pogrubione).
                Text(
                    text = secondsRemaining?.toString() ?: "\u2014",
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                    color = ringColor,
                )
            } else {
                // Tryb ręczny: szara pauza zamiast strzałki w dół.
                PauseGlyph(color = ringColor, modifier = Modifier.size(16.dp))
            }
        }
    }
}

/** Symbol pauzy — automatyczne odświeżanie jest wstrzymane. */
@Composable
private fun PauseGlyph(color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier) {
        val stroke = 2.4.dp.toPx()
        val w = size.width
        val h = size.height
        drawLine(
            color = color,
            start = Offset(w * 0.38f, h * 0.28f),
            end = Offset(w * 0.38f, h * 0.72f),
            strokeWidth = stroke,
            cap = StrokeCap.Round,
        )
        drawLine(
            color = color,
            start = Offset(w * 0.62f, h * 0.28f),
            end = Offset(w * 0.62f, h * 0.72f),
            strokeWidth = stroke,
            cap = StrokeCap.Round,
        )
    }
}

/** Gwiazdka przy nazwie użytkownika/serwera: złota dla PRO, szara bez PRO. */
@Composable
fun ProStar(isPro: Boolean, modifier: Modifier = Modifier) {
    Text(
        text = "\u2605",
        color = if (isPro) MikrusGold else MikrusMuted,
        style = androidx.compose.ui.text.TextStyle(
            fontSize = 22.sp,
            platformStyle = androidx.compose.ui.text.PlatformTextStyle(includeFontPadding = false),
        ),
        modifier = modifier,
    )
}
