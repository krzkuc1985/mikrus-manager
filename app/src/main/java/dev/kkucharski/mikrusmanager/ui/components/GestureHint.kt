package dev.kkucharski.mikrusmanager.ui.components

import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import dev.kkucharski.mikrusmanager.R
import dev.kkucharski.mikrusmanager.ui.theme.MikrusBorder
import dev.kkucharski.mikrusmanager.ui.theme.MikrusDanger
import dev.kkucharski.mikrusmanager.ui.theme.MikrusOrange
import dev.kkucharski.mikrusmanager.ui.theme.MikrusSurface2

/** Rodzaj prezentowanego gestu (decyduje o animacji miniatury). */
enum class GestureKind { TAP, DRAG, SWIPE }

/** Pojedynczy krok podpowiedzi: rodzaj gestu + tytuł + krótki opis. */
data class GestureStep(val kind: GestureKind, val title: String, val desc: String)

/** Standardowe kroki dla listy serwerów. */
@Composable
fun serversGestureSteps(): List<GestureStep> = listOf(
    GestureStep(GestureKind.TAP, stringResource(R.string.gesture_tap), stringResource(R.string.gesture_open_dashboard)),
    GestureStep(GestureKind.DRAG, stringResource(R.string.gesture_drag), stringResource(R.string.gesture_reorder)),
    GestureStep(GestureKind.SWIPE, stringResource(R.string.gesture_swipe_left), stringResource(R.string.gesture_delete_server)),
)

/** Standardowe kroki dla dashboardu (sekcje/statystyki). */
@Composable
fun dashboardGestureSteps(): List<GestureStep> = listOf(
    GestureStep(GestureKind.SWIPE, stringResource(R.string.gesture_swipe_left), stringResource(R.string.gesture_hide_section)),
    GestureStep(GestureKind.DRAG, stringResource(R.string.gesture_drag), stringResource(R.string.gesture_reorder)),
    GestureStep(GestureKind.TAP, stringResource(R.string.gesture_tap), stringResource(R.string.gesture_section_actions)),
)

/**
 * Animowana podpowiedź „Jak korzystać”.
 *
 * Na miniaturze karty (sekcji/serwera) w pętli pokazujemy kolejne gesty — z podpisem i kropkami kroków.
 * Używana na liście serwerów, na dashboardzie i (w formie okna) w Ustawieniach.
 *
 * @param onDismiss gdy podane, w nagłówku pojawia się „✕” zamykający podpowiedź.
 * @param footer opcjonalna linia podpowiedzi pod animacją.
 */
@Composable
fun GestureHintCard(
    steps: List<GestureStep>,
    mockTitle: String,
    mockSubtitle: String,
    modifier: Modifier = Modifier,
    cardTitle: String = stringResource(R.string.common_how_to_use),
    swipeLabel: String = stringResource(R.string.common_delete),
    footer: String? = null,
    onDismiss: (() -> Unit)? = null,
) {
    var step by remember { mutableIntStateOf(0) }
    LaunchedEffect(steps) {
        step = 0
        while (true) {
            delay(STEP_DURATION_MS)
            step = (step + 1) % steps.size
        }
    }

    val kind = steps[step].kind
    val swipe = kind == GestureKind.SWIPE
    val drag = kind == GestureKind.DRAG

    val cardX by animateFloatAsState(if (swipe) -54f else 0f, tween(620), label = "cardX")
    val cardY by animateFloatAsState(if (drag) -12f else 0f, tween(620), label = "cardY")
    val cardScale by animateFloatAsState(if (kind == GestureKind.TAP) 0.93f else 1f, tween(420), label = "cardScale")
    val fingerX by animateFloatAsState(if (swipe) 12f else 78f, tween(620), label = "fingerX")
    val fingerY by animateFloatAsState(if (drag) 26f else 42f, tween(620), label = "fingerY")
    val dangerAlpha by animateFloatAsState(if (swipe) 1f else 0f, tween(320), label = "dangerAlpha")

    SectionCard(
        title = cardTitle,
        modifier = modifier,
        trailing = onDismiss?.let { dismiss -> { DismissButton(dismiss) } },
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            GestureDemo(cardX, cardY, cardScale, fingerX, fingerY, dangerAlpha, mockTitle, mockSubtitle, swipeLabel)
            Spacer(Modifier.width(16.dp))
            Column(Modifier.weight(1f)) {
                Crossfade(targetState = step, animationSpec = tween(240), label = "gestureLabel") { current ->
                    Column {
                        Text(
                            text = steps[current].title,
                            style = MaterialTheme.typography.titleSmall,
                            color = MikrusOrange,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Text(
                            text = steps[current].desc,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
        Spacer(Modifier.height(12.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.Center,
        ) {
            steps.indices.forEach { index ->
                Box(
                    Modifier
                        .padding(horizontal = 3.dp)
                        .size(if (index == step) 8.dp else 6.dp)
                        .clip(CircleShape)
                        .background(if (index == step) MikrusOrange else MikrusSurface2),
                )
            }
        }
        if (footer != null) {
            Spacer(Modifier.height(10.dp))
            Text(
                text = footer,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun DismissButton(onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .size(28.dp)
            .clip(CircleShape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = "\u2715",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/** Miniatura karty z animowanym „wskaźnikiem dotyku” — ilustruje gest. */
@Composable
private fun GestureDemo(
    cardX: Float,
    cardY: Float,
    cardScale: Float,
    fingerX: Float,
    fingerY: Float,
    dangerAlpha: Float,
    mockTitle: String,
    mockSubtitle: String,
    swipeLabel: String,
) {
    Box(Modifier.width(136.dp).height(66.dp).clipToBounds()) {
        // Czerwone tło z akcją („Usuń”/„Ukryj”) — odsłaniane przy przesunięciu karty w lewo.
        if (dangerAlpha > 0.01f) {
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .clip(RoundedCornerShape(12.dp))
                    .background(MikrusDanger.copy(alpha = 0.16f * dangerAlpha)),
                contentAlignment = Alignment.CenterEnd,
            ) {
                Text(
                    text = swipeLabel,
                    style = MaterialTheme.typography.labelSmall,
                    color = MikrusDanger,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(end = 14.dp),
                )
            }
        }

        // Miniatura karty.
        Box(
            modifier = Modifier
                .matchParentSize()
                .offset(x = cardX.dp, y = cardY.dp)
                .scale(cardScale)
                .clip(RoundedCornerShape(12.dp))
                .background(MikrusSurface2)
                .border(1.dp, MikrusBorder, RoundedCornerShape(12.dp)),
        ) {
            Column(Modifier.padding(horizontal = 12.dp, vertical = 10.dp)) {
                Text(
                    text = mockTitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    fontWeight = FontWeight.SemiBold,
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = mockSubtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        // „Wskaźnik dotyku”.
        Box(
            modifier = Modifier
                .offset(x = fingerX.dp, y = fingerY.dp)
                .size(22.dp)
                .clip(CircleShape)
                .background(Color.White.copy(alpha = 0.20f))
                .border(1.5.dp, Color.White.copy(alpha = 0.85f), CircleShape),
        )
    }
}

private const val STEP_DURATION_MS = 2_600L
