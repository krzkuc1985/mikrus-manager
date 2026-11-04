package dev.kkucharski.mikrusmanager.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import dev.kkucharski.mikrusmanager.R
import dev.kkucharski.mikrusmanager.domain.model.ServerStatus
import dev.kkucharski.mikrusmanager.ui.theme.MikrusDanger
import dev.kkucharski.mikrusmanager.ui.theme.MikrusGreen
import dev.kkucharski.mikrusmanager.ui.theme.MikrusInfo
import dev.kkucharski.mikrusmanager.ui.theme.MikrusMuted
import dev.kkucharski.mikrusmanager.ui.theme.MikrusWarning

/**
 * Pigułka statusu hosta VPS — identyczna na liście serwerów i w dashboardzie.
 * Format: `● W normie · srv25`.
 */
@Composable
fun HostStatusPill(
    status: ServerStatus,
    host: String,
    modifier: Modifier = Modifier,
) {
    if (host.isBlank()) return
    StatusPill(
        text = "\u25CF ${stringResource(statusLabelRes(status))} \u00B7 $host",
        color = statusColor(status),
        modifier = modifier,
    )
}

private fun statusLabelRes(status: ServerStatus): Int = when (status) {
    ServerStatus.OK -> R.string.status_ok
    ServerStatus.ALERT -> R.string.status_alert
    ServerStatus.CRITICAL -> R.string.status_critical
    ServerStatus.MAINTENANCE -> R.string.status_maintenance
    ServerStatus.UNKNOWN -> R.string.status_unknown
}

private fun statusColor(status: ServerStatus): Color = when (status) {
    ServerStatus.OK -> MikrusGreen
    ServerStatus.ALERT -> MikrusWarning
    ServerStatus.CRITICAL -> MikrusDanger
    ServerStatus.MAINTENANCE -> MikrusInfo
    ServerStatus.UNKNOWN -> MikrusMuted
}
