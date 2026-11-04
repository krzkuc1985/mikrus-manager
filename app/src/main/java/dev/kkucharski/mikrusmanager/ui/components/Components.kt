package dev.kkucharski.mikrusmanager.ui.components

import android.annotation.SuppressLint

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import dev.kkucharski.mikrusmanager.ui.theme.MikrusBorder
import dev.kkucharski.mikrusmanager.ui.theme.MikrusDanger
import dev.kkucharski.mikrusmanager.ui.theme.MikrusGreen
import dev.kkucharski.mikrusmanager.ui.theme.MikrusOrange
import dev.kkucharski.mikrusmanager.ui.theme.MikrusSurface
import dev.kkucharski.mikrusmanager.ui.theme.MikrusSurface2
import dev.kkucharski.mikrusmanager.ui.theme.MikrusWarning

fun progressColor(percent: Int): Color = when {
    percent >= 85 -> MikrusDanger
    percent >= 60 -> MikrusWarning
    else -> MikrusGreen
}

@SuppressLint("ModifierParameter")
@Composable
fun SectionCard(
    title: String? = null,
    modifier: Modifier = Modifier,
    trailing: @Composable (() -> Unit)? = null,
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier),
        shape = RoundedCornerShape(16.dp),
        color = MikrusSurface,
        border = BorderStroke(1.dp, MikrusBorder),
    ) {
        Column(Modifier.padding(16.dp)) {
            if (title != null || trailing != null) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (title != null) {
                        Text(
                            text = title.uppercase(),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.secondary,
                            modifier = Modifier.weight(1f),
                        )
                    } else {
                        Box(Modifier.weight(1f))
                    }
                    trailing?.invoke()
                }
                Spacer(Modifier.height(10.dp))
            }
            content()
        }
    }
}

@Composable
fun ResourceBar(percent: Int, modifier: Modifier = Modifier) {
    val clamped = percent.coerceIn(0, 100)
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(8.dp)
            .clip(RoundedCornerShape(100.dp))
            .background(MikrusSurface2),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth(clamped / 100f)
                .fillMaxHeight()
                .clip(RoundedCornerShape(100.dp))
                .background(progressColor(clamped)),
        )
    }
}

/**
 * Pasek pamięci RAM. Bez bonusu (amfetaminy) wygląda jak dotychczas (kolory progowe).
 * Przy amfetaminie skala jest przeskalowana do pamięci z bonusem, a samo wypełnienie
 * jest zielone do pamięci standardowej i pomarańczowe powyżej.
 */
@Composable
fun MemoryBar(
    baseMb: Long,
    bonusMb: Long,
    usedMb: Long,
    modifier: Modifier = Modifier,
) {
    val total = (baseMb + bonusMb).coerceAtLeast(1L)

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(8.dp)
            .clip(RoundedCornerShape(100.dp))
            .background(MikrusSurface2),
    ) {
        if (bonusMb <= 0L) {
            val clamped = ((usedMb * 100) / total).toInt().coerceIn(0, 100)
            Box(
                modifier = Modifier
                    .fillMaxWidth(clamped / 100f)
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(100.dp))
                    .background(progressColor(clamped)),
            )
        } else {
            val usedClamped = usedMb.coerceIn(0L, total).toFloat()
            val usedFraction = (usedClamped / total).coerceIn(0f, 1f)
            val greenBytes = minOf(usedMb, baseMb).coerceAtLeast(0L).toFloat()
            val orangeBytes = (usedMb - baseMb).coerceAtLeast(0L).toFloat()
            val greenShare = if (usedClamped > 0f) greenBytes / usedClamped else 0f
            val orangeShare = if (usedClamped > 0f) orangeBytes / usedClamped else 0f

            Row(
                Modifier
                    .fillMaxWidth(usedFraction)
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(100.dp)),
            ) {
                if (greenShare > 0f) {
                    Box(Modifier.weight(greenShare).fillMaxHeight().background(MikrusGreen))
                }
                if (orangeShare > 0f) {
                    Box(Modifier.weight(orangeShare).fillMaxHeight().background(MikrusOrange))
                }
            }
        }
    }
}

@SuppressLint("ModifierParameter")
@Composable
fun StatRow(
    label: String,
    value: String,
    percent: Int? = null,
    modifier: Modifier = Modifier,
) {
    Column(modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.weight(1f),
            )
            Text(
                text = value,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurface,
            )
        }
        if (percent != null) {
            Spacer(Modifier.height(6.dp))
            ResourceBar(percent)
        }
    }
}


@Composable
fun StatusPill(
    text: String,
    color: Color,
    modifier: Modifier = Modifier,
    maxLines: Int = 1,
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(100.dp),
        color = color.copy(alpha = 0.14f),
        border = BorderStroke(1.dp, color.copy(alpha = 0.5f)),
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            color = color,
            maxLines = maxLines,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
        )
    }
}
