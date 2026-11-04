@file:OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)

package dev.kkucharski.mikrusmanager.ui.dashboard

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import java.util.Locale
import kotlinx.coroutines.launch
import dev.kkucharski.mikrusmanager.R
import dev.kkucharski.mikrusmanager.data.parser.LogTimes
import dev.kkucharski.mikrusmanager.domain.model.AmfetaminaStatus
import dev.kkucharski.mikrusmanager.domain.model.DatabaseCredential
import dev.kkucharski.mikrusmanager.domain.model.isFrogServer
import dev.kkucharski.mikrusmanager.ui.AppLinks
import dev.kkucharski.mikrusmanager.ui.auth.rememberDeviceAuth
import dev.kkucharski.mikrusmanager.ui.components.DatabasesButton
import dev.kkucharski.mikrusmanager.ui.components.GestureHintCard
import dev.kkucharski.mikrusmanager.ui.components.MemoryBar
import dev.kkucharski.mikrusmanager.ui.components.ProStar
import dev.kkucharski.mikrusmanager.ui.components.ProgressRing
import dev.kkucharski.mikrusmanager.ui.components.RefreshClockButton
import dev.kkucharski.mikrusmanager.ui.components.RestartButton
import dev.kkucharski.mikrusmanager.ui.components.ScreenHeader
import dev.kkucharski.mikrusmanager.ui.components.SectionCard
import dev.kkucharski.mikrusmanager.ui.components.StatRow
import dev.kkucharski.mikrusmanager.ui.components.StatusPill
import dev.kkucharski.mikrusmanager.ui.components.WebSshButton
import dev.kkucharski.mikrusmanager.ui.components.dashboardGestureSteps
import dev.kkucharski.mikrusmanager.ui.openUrl
import dev.kkucharski.mikrusmanager.ui.rememberAppContainer
import dev.kkucharski.mikrusmanager.ui.theme.MikrusGreen
import dev.kkucharski.mikrusmanager.ui.theme.MikrusMuted
import dev.kkucharski.mikrusmanager.ui.theme.MikrusOrange
import dev.kkucharski.mikrusmanager.ui.theme.MikrusOrangeBright
import dev.kkucharski.mikrusmanager.ui.theme.MikrusTextStrong
import dev.kkucharski.mikrusmanager.ui.theme.MikrusWarning
import dev.kkucharski.mikrusmanager.util.TimeFormats

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ResourcesCard(state: DashboardUiState) {
    val stats = state.stats
    SectionCard(title = stringResource(R.string.dash_resources)) {
        if (stats == null) {
            Text(stringResource(R.string.dash_no_data), color = MaterialTheme.colorScheme.onSurfaceVariant)
            return@SectionCard
        }

        val ram = stats.ram
        if (ram != null) {
            val base = (state.info?.ramMb?.toLong() ?: ram.totalMb).coerceAtLeast(1L)
            val bonus = if (state.amfetamina.isActive) maxOf(512L, ram.totalMb - base).coerceAtLeast(0L) else 0L
            val totalShown = base + bonus
            Column(Modifier.fillMaxWidth()) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = stringResource(R.string.dash_ram),
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.weight(1f),
                    )
                    Text(
                        text = "${ram.usedMb} / $totalShown MB",
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }
                Spacer(Modifier.height(6.dp))
                MemoryBar(baseMb = base, bonusMb = bonus, usedMb = ram.usedMb)
                if (bonus > 0L) {
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = stringResource(R.string.dash_ram_bonus, base, bonus),
                        style = MaterialTheme.typography.labelSmall,
                        color = MikrusOrange,
                    )
                }
            }
        } else {
            Text(stringResource(R.string.dash_ram_none), color = MaterialTheme.colorScheme.onSurfaceVariant)
        }

        Spacer(Modifier.height(12.dp))
        val disk = stats.disk
        if (disk != null) {
            StatRow(
                label = stringResource(R.string.dash_disk_mount, disk.mount),
                value = "${gb(disk.usedBytes)} / ${gb(disk.totalBytes)}",
                percent = disk.usedPercent,
            )
        } else {
            Text(stringResource(R.string.dash_disk_none), color = MaterialTheme.colorScheme.onSurfaceVariant)
        }

        val extraDisks = stats.extraDisks
        if (extraDisks.isNotEmpty()) {
            Spacer(Modifier.height(14.dp))
            Text(
                text = stringResource(R.string.dash_mounted_disks),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.secondary,
            )
            Spacer(Modifier.height(6.dp))
            extraDisks.forEach { extra ->
                StatRow(
                    label = stringResource(R.string.dash_disk_mount, extra.mount),
                    value = "${gb(extra.usedBytes)} / ${gb(extra.totalBytes)}",
                    percent = extra.usedPercent,
                )
                Spacer(Modifier.height(8.dp))
            }
        }

        Spacer(Modifier.height(6.dp))
        CpuLoadRow(stats.uptime)

        if (stats.processes.isNotEmpty()) {
            Spacer(Modifier.height(14.dp))
            Text(
                text = stringResource(R.string.dash_processes),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.secondary,
            )
            Spacer(Modifier.height(6.dp))
            stats.processes.forEach { p ->
                Text(
                    text = "${p.memPercent}% · ${p.command}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
internal fun CpuLoadRow(uptime: dev.kkucharski.mikrusmanager.domain.model.UptimeInfo?) {
    Column(Modifier.fillMaxWidth()) {
        Text(
            text = stringResource(R.string.dash_load),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.secondary,
        )
        Spacer(Modifier.height(6.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            LoadItem("1 min", uptime?.load1)
            LoadItem("5 min", uptime?.load5)
            LoadItem("15 min", uptime?.load15)
        }
    }
}

@Composable
internal fun LoadItem(label: String, value: Double?) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            text = value?.let { "%.2f".format(Locale.US, it) } ?: "\u2014",
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurface,
        )
    }
}


@Composable
internal fun PortsCard(state: DashboardUiState) {
    SectionCard(title = stringResource(R.string.dash_ports)) {
        if (state.ports.isEmpty()) {
            Text("\u2014", style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurface)
        } else {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                state.ports.forEach { port ->
                    Surface(
                        shape = RoundedCornerShape(100.dp),
                        color = MikrusOrange.copy(alpha = 0.14f),
                        border = BorderStroke(1.dp, MikrusOrange.copy(alpha = 0.5f)),
                    ) {
                        Text(
                            text = port.toString(),
                            style = MaterialTheme.typography.labelSmall,
                            color = MikrusOrange,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                        )
                    }
                }
            }
        }
        Spacer(Modifier.height(6.dp))
        Text(
            text = stringResource(R.string.dash_ports_hint),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
internal fun DomainsCard(state: DashboardUiState) {
    val context = LocalContext.current
    SectionCard(title = stringResource(R.string.dash_domains)) {
        if (state.domains.isEmpty()) {
            Text("\u2014", style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurface)
        } else {
            state.domains.forEach { domain ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { openUrl(context, "https://$domain") }
                        .padding(vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = domain,
                        style = MaterialTheme.typography.bodyLarge,
                        color = MikrusOrange,
                        modifier = Modifier.weight(1f),
                    )
                    Text(text = "\u2197", color = MikrusOrange, style = MaterialTheme.typography.bodyLarge)
                }
            }
        }
    }
}

@Composable
internal fun CloudCard(state: DashboardUiState) {
    SectionCard(title = stringResource(R.string.dash_cloud)) {
        if (state.cloud.isEmpty()) {
            Text(
                text = stringResource(R.string.dash_cloud_none),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurface,
            )
        } else {
            state.cloud.forEach { service ->
                Text(
                    text = "• " + service.name.ifBlank { stringResource(R.string.cloud_service_fallback) },
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                service.summary?.let {
                    Text(
                        text = it,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}


@Composable
internal fun LogsCard(state: DashboardUiState) {
    val expandedIds = remember { mutableStateOf(emptySet<String>()) }
    SectionCard(title = stringResource(R.string.dash_logs)) {
        if (state.logs.isEmpty()) {
            Text(stringResource(R.string.dash_logs_none), color = MaterialTheme.colorScheme.onSurfaceVariant)
            return@SectionCard
        }
        state.logs.take(5).forEach { entry ->
            val expanded = entry.id in expandedIds.value
            val output = entry.output?.trim().orEmpty()
            val firstLine = output.lineSequence().firstOrNull()?.trim().orEmpty()
            val hasMore = output.lines().size > 1
            // `/logs` podaje czas w UTC — pokazujemy w strefie telefonu (inaczej godzina jest myląca).
            val stamp = LogTimes.toLocal(entry.whenDone ?: entry.whenCreated).orEmpty()

            Column(
                Modifier
                    .fillMaxWidth()
                    .clickable {
                        expandedIds.value = if (expanded) {
                            expandedIds.value - entry.id
                        } else {
                            expandedIds.value + entry.id
                        }
                    }
                    .padding(vertical = 6.dp),
            ) {
                Row {
                    Text(
                        text = entry.task ?: stringResource(R.string.dash_log_task),
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.weight(1f),
                    )
                    Text(
                        text = stamp,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                if (output.isNotBlank()) {
                    Text(
                        text = if (expanded) output else firstLine,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = if (expanded) Int.MAX_VALUE else 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (!expanded && hasMore) {
                        Text(
                            text = stringResource(R.string.dash_expand),
                            style = MaterialTheme.typography.labelSmall,
                            color = MikrusOrange,
                        )
                    }
                }
            }
        }
    }
}

@Composable
internal fun AmfetaminaTopButton(
    state: DashboardUiState,
    onClick: () -> Unit,
    height: Dp = 48.dp,
    showTime: Boolean = true,
) {
    val amf = state.amfetamina
    // Kolory jak na widżecie: gotowa = pomarańcz, aktywna = zieleń, cooldown = szary.
    val color = when {
        amf.isActive -> MikrusGreen
        amf.activating -> MikrusWarning
        !amf.canActivate -> MikrusMuted
        else -> MikrusOrangeBright
    }
    // Gotowa: sam piorun. Aktywna/cooldown: licznik minut + pierścień zużycia czasu.
    val remainingSec = when {
        amf.isActive -> state.amfetaminaActiveRemainingSec
        !amf.activating && !amf.canActivate -> state.amfetaminaCooldownRemainingSec
        else -> null
    }
    val totalSec = when {
        amf.isActive -> (AmfetaminaStatus.ACTIVE_DURATION_MS / 1000L).toInt()
        else -> (amf.cooldownHours * 3600).coerceAtLeast(1)
    }
    val fraction = remainingSec
        ?.takeIf { totalSec > 0 }
        ?.let { (it.toFloat() / totalSec).coerceIn(0f, 1f) }
    val minutes = remainingSec?.let { ((it + 59) / 60).coerceAtLeast(0) }

    Surface(
        onClick = onClick,
        shape = CircleShape,
        color = color.copy(alpha = 0.16f),
        border = BorderStroke(1.dp, color.copy(alpha = 0.5f)),
        modifier = Modifier.size(height),
    ) {
        Box(contentAlignment = Alignment.Center) {
            if (fraction != null) {
                ProgressRing(
                    fraction = fraction,
                    color = color,
                    diameter = height - 8.dp,
                )
            }
            when {
                amf.activating -> HourglassGlyph(color)
                minutes == null || !showTime -> LightningGlyph(color)
                else -> Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    Text(
                        text = minutes.toString(),
                        color = color,
                        fontSize = 14.sp,
                        lineHeight = 15.sp,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = stringResource(R.string.amf_minutes_short),
                        color = color,
                        fontSize = 8.sp,
                        lineHeight = 9.sp,
                    )
                }
            }
        }
    }
}

/** Błyskawica (amfetamina) — wektor w stylu pozostałych ikon paska. */
@Composable
private fun LightningGlyph(color: Color) {
    Canvas(Modifier.size(20.dp)) {
        val w = size.width
        val h = size.height
        val bolt = Path().apply {
            moveTo(w * 0.60f, h * 0.05f)
            lineTo(w * 0.22f, h * 0.55f)
            lineTo(w * 0.47f, h * 0.55f)
            lineTo(w * 0.40f, h * 0.95f)
            lineTo(w * 0.78f, h * 0.45f)
            lineTo(w * 0.53f, h * 0.45f)
            close()
        }
        drawPath(bolt, color)
    }
}

/** Klepsydra (cooldown / aktywacja w toku). */
@Composable
private fun HourglassGlyph(color: Color) {
    Canvas(Modifier.size(20.dp)) {
        val stroke = 1.8.dp.toPx()
        val w = size.width
        val h = size.height
        val top = Path().apply {
            moveTo(w * 0.24f, h * 0.14f)
            lineTo(w * 0.76f, h * 0.14f)
            lineTo(w * 0.50f, h * 0.50f)
            close()
        }
        val bottom = Path().apply {
            moveTo(w * 0.24f, h * 0.86f)
            lineTo(w * 0.76f, h * 0.86f)
            lineTo(w * 0.50f, h * 0.50f)
            close()
        }
        drawPath(top, color, style = Stroke(width = stroke))
        drawPath(bottom, color, style = Stroke(width = stroke))
    }
}

/** Czas amfetaminy / cooldownu — wyłącznie w minutach (np. „360 min”, nie „6 h 0 min”). */