package dev.kkucharski.mikrusmanager.ui.start

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import dev.kkucharski.mikrusmanager.R
import dev.kkucharski.mikrusmanager.domain.model.RecyclingServer
import dev.kkucharski.mikrusmanager.domain.model.RecyclingStatus
import dev.kkucharski.mikrusmanager.ui.AppLinks
import dev.kkucharski.mikrusmanager.ui.components.PrimaryButton
import dev.kkucharski.mikrusmanager.ui.components.ScreenHeader
import dev.kkucharski.mikrusmanager.ui.components.SectionCard
import dev.kkucharski.mikrusmanager.ui.openUrl
import dev.kkucharski.mikrusmanager.ui.rememberAppContainer
import dev.kkucharski.mikrusmanager.ui.theme.MikrusBorder
import dev.kkucharski.mikrusmanager.ui.theme.MikrusDanger
import dev.kkucharski.mikrusmanager.ui.theme.MikrusGreen
import dev.kkucharski.mikrusmanager.ui.theme.MikrusMuted
import dev.kkucharski.mikrusmanager.ui.theme.MikrusOrange
import dev.kkucharski.mikrusmanager.ui.theme.MikrusSurface2
import dev.kkucharski.mikrusmanager.ui.theme.MikrusTextStrong
import dev.kkucharski.mikrusmanager.ui.theme.MikrusWarning

@Composable
fun StartScreen(onMenu: () -> Unit) {
    val container = rememberAppContainer()
    val viewModel: StartViewModel = viewModel(
        factory = viewModelFactory {
            initializer { StartViewModel(container.appContext, container.recyclingRepository) }
        },
    )
    val state by viewModel.state.collectAsStateWithLifecycle()
    val context = LocalContext.current

    Column(
        Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
    ) {
        ScreenHeader(title = stringResource(R.string.recycling_title), onMenu = onMenu)
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            SectionCard(title = stringResource(R.string.recycling_info_title)) {
                Text(
                    text = stringResource(R.string.recycling_info_body),
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Justify,
                )
                Spacer(Modifier.height(12.dp))
                PrimaryButton(
                    onClick = { openUrl(context, AppLinks.RECYCLING) },
                    modifier = Modifier.fillMaxWidth(),
                ) { Text(stringResource(R.string.recycling_open)) }
            }

            SectionCard(
                title = stringResource(R.string.recycling_available_title),
                trailing = {
                    TextButton(onClick = { viewModel.refresh() }) {
                        Text(stringResource(R.string.common_refresh))
                    }
                },
            ) {
                when {
                    state.loading -> Text(
                        text = stringResource(R.string.recycling_loading),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    state.error != null -> Text(
                        text = stringResource(R.string.recycling_error, state.error.orEmpty()),
                        color = MikrusDanger,
                        style = MaterialTheme.typography.labelSmall,
                    )
                    state.servers.isEmpty() && state.loaded -> Text(
                        text = stringResource(R.string.recycling_empty),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    else -> {
                        Spacer(Modifier.height(2.dp))
                        state.servers.forEach { server ->
                            RecyclingItem(server)
                            Spacer(Modifier.height(8.dp))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun RecyclingItem(server: RecyclingServer) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        color = MikrusSurface2,
        border = BorderStroke(1.dp, MikrusBorder),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = server.id,
                        style = MaterialTheme.typography.bodyLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    server.version?.let {
                        Text(
                            text = "  $it",
                            style = MaterialTheme.typography.bodyLarge,
                            fontWeight = FontWeight.SemiBold,
                            color = MikrusOrange,
                        )
                    }
                }
                server.params?.let {
                    Text(
                        text = it,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            server.daysLeft?.let { rawDays ->
                val days = rawDays.toIntOrNull()
                Text(
                    text = if (days != null) {
                        pluralStringResource(R.plurals.recycling_days_count, days, days)
                    } else {
                        stringResource(R.string.recycling_days, rawDays)
                    },
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.padding(end = 10.dp),
                )
            }
            StatusBadge(server.statusKind)
        }
    }
}

/**
 * Znaczek statusu z `recykling.txt`: **wolny** (zielony), **opłacany** (pomarańczowy),
 * zablokowany (ostrzegawczy) i **nieznany → znak zapytania** (gdy źródło doda nowy status,
 * którego jeszcze nie znamy — nie zgadujemy).
 */
@Composable
private fun StatusBadge(status: RecyclingStatus) {
    val color = when (status) {
        RecyclingStatus.FREE -> MikrusGreen
        RecyclingStatus.PAID -> MikrusOrange
        RecyclingStatus.LOCKED -> MikrusWarning
        RecyclingStatus.UNKNOWN -> MikrusMuted
    }
    Surface(
        shape = RoundedCornerShape(100.dp),
        color = color.copy(alpha = 0.16f),
        border = BorderStroke(1.dp, color.copy(alpha = 0.5f)),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
        ) {
            Text(
                text = status.icon,
                fontSize = 16.sp,
            )
            Spacer(Modifier.width(6.dp))
            Text(
                text = stringResource(status.labelRes),
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.SemiBold,
                color = color,
            )
        }
    }
}
