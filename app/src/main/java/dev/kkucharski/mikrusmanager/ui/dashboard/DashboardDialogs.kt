package dev.kkucharski.mikrusmanager.ui.dashboard

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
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
import dev.kkucharski.mikrusmanager.domain.model.DashboardSection
import dev.kkucharski.mikrusmanager.domain.model.DatabaseCredential
import dev.kkucharski.mikrusmanager.domain.model.isFrogServer
import dev.kkucharski.mikrusmanager.ui.AppLinks
import dev.kkucharski.mikrusmanager.ui.UiTags
import dev.kkucharski.mikrusmanager.ui.auth.rememberDeviceAuth
import dev.kkucharski.mikrusmanager.ui.components.DatabasesButton
import dev.kkucharski.mikrusmanager.ui.components.GestureHintCard
import dev.kkucharski.mikrusmanager.ui.components.MemoryBar
import dev.kkucharski.mikrusmanager.ui.components.ProStar
import dev.kkucharski.mikrusmanager.ui.components.RefreshClockButton
import dev.kkucharski.mikrusmanager.ui.components.RestartButton
import dev.kkucharski.mikrusmanager.ui.components.ScreenHeader
import dev.kkucharski.mikrusmanager.ui.components.SectionCard
import dev.kkucharski.mikrusmanager.ui.components.StatRow
import dev.kkucharski.mikrusmanager.ui.components.StatusPill
import dev.kkucharski.mikrusmanager.ui.components.WebSshButton
import dev.kkucharski.mikrusmanager.ui.components.dashboardGestureSteps
import dev.kkucharski.mikrusmanager.ui.components.serverSubtitle
import dev.kkucharski.mikrusmanager.ui.openUrl
import dev.kkucharski.mikrusmanager.ui.rememberAppContainer
import dev.kkucharski.mikrusmanager.ui.theme.MikrusDanger
import dev.kkucharski.mikrusmanager.ui.theme.MikrusGreen
import dev.kkucharski.mikrusmanager.ui.theme.MikrusOrange
import dev.kkucharski.mikrusmanager.ui.theme.MikrusOrangeBright
import dev.kkucharski.mikrusmanager.ui.theme.MikrusTextStrong
import dev.kkucharski.mikrusmanager.ui.theme.MikrusWarning
import dev.kkucharski.mikrusmanager.util.TimeFormats

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ServerDetailsDialog(state: DashboardUiState, onClose: () -> Unit) {
    val serverId = state.profile?.srv
    // Nazwa z API (alias lub `/info`) — druga linia pod `server_id`, jak na liście serwerów.
    val name = serverSubtitle(state.profile, serverId, state.info)
    val amf = state.amfetamina
    val amfStateRes = when {
        amf.activating && !amf.isActive -> R.string.amf_state_pending
        amf.isActive -> R.string.amf_state_active
        !amf.canActivate -> R.string.amf_state_cooldown
        else -> R.string.amf_state_ready
    }
    val ram = state.info?.ramMb?.let { "$it MB" }
    val disk = state.info?.diskGb?.let { "$it GB" }
    val hasSubscription = state.info?.expires != null || state.info?.expiresStorage != null
    val hasActivity = state.stats?.uptime?.uptimeText != null || state.info?.lastLogPanel != null
    val hasAmf = amf.activeUntilEpochMs != null ||
        amf.lastActivationEpochMs != null ||
        amf.nextAvailableEpochMs != null

    AlertDialog(
        onDismissRequest = onClose,
        shape = RoundedCornerShape(24.dp),
        containerColor = MaterialTheme.colorScheme.surface,
        title = {
            Text(
                text = stringResource(R.string.dash_details_title),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
            )
        },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                // Nagłówek: nazwa serwera, PRO/żabka.
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(Modifier.padding(14.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = serverId ?: "-",
                                style = MaterialTheme.typography.titleLarge,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f, fill = false),
                            )
                            ProStar(state.info?.isPro == true, modifier = Modifier.padding(start = 6.dp))
                            if (isFrogServer(serverId)) {
                                Text(
                                    text = " \uD83D\uDC38",
                                    style = MaterialTheme.typography.titleMedium,
                                    modifier = Modifier.padding(start = 2.dp),
                                )
                            }
                        }
                        if (name != null) {
                            Text(
                                text = name,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }

                DetailSection(stringResource(R.string.dash_plan)) {
                    DetailRow(stringResource(R.string.dash_ram), ram ?: "\u2014")
                    DetailRow(stringResource(R.string.dash_disk), disk ?: "\u2014")
                }

                if (hasSubscription) {
                    DetailSection(stringResource(R.string.dash_details_subscription)) {
                        state.info?.expires?.let {
                            DetailRow(
                                stringResource(R.string.dash_subscription_until),
                                TimeFormats.withoutSeconds(it) ?: it,
                            )
                        }
                        state.info?.expiresStorage?.let {
                            DetailRow(
                                stringResource(R.string.dash_storage_until),
                                TimeFormats.withoutSeconds(it) ?: it,
                            )
                        }
                    }
                }

                if (hasActivity) {
                    DetailSection(stringResource(R.string.dash_details_activity)) {
                        state.stats?.uptime?.uptimeText?.let {
                            DetailRow(stringResource(R.string.dash_uptime), it)
                        }
                        state.info?.lastLogPanel?.let {
                            DetailRow(
                                stringResource(R.string.dash_last_login),
                                TimeFormats.withoutSeconds(it) ?: it,
                            )
                        }
                    }
                }

                if (hasAmf) {
                    DetailSection(stringResource(R.string.dash_details_amfetamina)) {
                        DetailRow(stringResource(R.string.dash_status), stringResource(amfStateRes))
                        amf.activeUntilEpochMs?.let {
                            DetailRow(stringResource(R.string.dash_amf_active_until), dateTimeOf(it))
                        }
                        amf.lastActivationEpochMs?.let {
                            DetailRow(stringResource(R.string.dash_amf_last), dateTimeOf(it))
                        }
                        amf.nextAvailableEpochMs?.let {
                            DetailRow(stringResource(R.string.dash_amf_next_available), dateTimeOf(it))
                        }
                    }
                }

                state.lastUpdatedEpochMs?.let { ts ->
                    Spacer(Modifier.height(14.dp))
                    Text(
                        text = stringResource(R.string.dash_updated, timeOf(ts)),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        },
        confirmButton = { TextButton(onClick = onClose) { Text(stringResource(R.string.common_close)) } },
    )
}

/** Sekcja szczegółów: mały nagłówek, subtelna linia i rzędy etykieta → wartość. */
@Composable
private fun DetailSection(title: String, content: @Composable ColumnScope.() -> Unit) {
    Spacer(Modifier.height(16.dp))
    Text(
        text = title.uppercase(),
        style = MaterialTheme.typography.labelSmall,
        color = MikrusOrange,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = 0.8.sp,
    )
    Spacer(Modifier.height(2.dp))
    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f))
    Column(content = content)
}

@Composable
internal fun DetailRow(label: String, value: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 5.dp),
        verticalAlignment = Alignment.Top,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(1f),
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.End,
            modifier = Modifier.weight(1.05f),
        )
    }
}

/**
 * Prośba o klucz API — pokazywana, gdy serwer nie ma zapisanego klucza (np. świeżo wykupiony)
 * albo gdy API odrzuciło klucz (HTTP 403). Klucz weryfikujemy zapytaniem `/info` przed zapisem.
 */
@Composable
internal fun ApiKeyDialog(
    dialog: ApiKeyDialogState,
    onDismiss: () -> Unit,
    onSubmit: (String) -> Unit,
) {
    val context = LocalContext.current
    var key by remember(dialog.srv) { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = { if (!dialog.verifying) onDismiss() },
        modifier = Modifier.testTag(UiTags.API_KEY_DIALOG),
        title = { Text(stringResource(R.string.key_dialog_title)) },
        text = {
            Column {
                Text(
                    text = stringResource(
                        if (dialog.reason == ApiKeyDialogState.Reason.REJECTED) {
                            R.string.key_dialog_rejected
                        } else {
                            R.string.key_dialog_missing
                        },
                        dialog.srv,
                    ),
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Justify,
                )
                Spacer(Modifier.height(12.dp))
                OutlinedTextField(
                    value = key,
                    onValueChange = { key = it.trim() },
                    label = { Text(stringResource(R.string.key_dialog_field)) },
                    placeholder = { Text(stringResource(R.string.key_dialog_hint)) },
                    singleLine = true,
                    enabled = !dialog.verifying,
                    isError = dialog.error != null,
                    visualTransformation = PasswordVisualTransformation(),
                    modifier = Modifier.fillMaxWidth(),
                )
                dialog.error?.let { message ->
                    Spacer(Modifier.height(6.dp))
                    Text(message, style = MaterialTheme.typography.labelSmall, color = MikrusDanger)
                }
                Spacer(Modifier.height(10.dp))
                TextButton(
                    onClick = { openUrl(context, AppLinks.API_PANEL) },
                    contentPadding = PaddingValues(0.dp),
                ) {
                    Text(
                        text = stringResource(R.string.key_dialog_panel),
                        style = MaterialTheme.typography.labelSmall,
                        color = MikrusOrange,
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onSubmit(key) },
                enabled = key.isNotBlank() && !dialog.verifying,
            ) {
                Text(
                    stringResource(
                        if (dialog.verifying) R.string.key_dialog_verifying else R.string.key_dialog_save,
                    ),
                )
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                enabled = !dialog.verifying,
                modifier = Modifier.testTag(UiTags.API_KEY_LATER),
            ) {
                Text(stringResource(R.string.key_dialog_later))
            }
        },
    )
}

@Composable
internal fun DatabasesDialog(items: List<DatabaseCredential>, onClose: () -> Unit) {
    AlertDialog(
        onDismissRequest = onClose,
        shape = RoundedCornerShape(24.dp),
        containerColor = MaterialTheme.colorScheme.surface,
        title = {
            Text(
                text = stringResource(R.string.dash_db_title),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
            )
        },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                if (items.isEmpty()) {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            text = stringResource(R.string.dash_db_none),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(16.dp),
                        )
                    }
                } else {
                    items.forEachIndexed { index, db ->
                        if (index > 0) Spacer(Modifier.height(10.dp))
                        DatabaseRow(db, revealed = true)
                    }
                }
                Spacer(Modifier.height(14.dp))
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MikrusWarning.copy(alpha = 0.10f),
                    border = BorderStroke(1.dp, MikrusWarning.copy(alpha = 0.25f)),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = stringResource(R.string.dash_db_auto_close),
                        style = MaterialTheme.typography.labelSmall,
                        color = MikrusWarning,
                        modifier = Modifier.padding(12.dp),
                    )
                }
            }
        },
        confirmButton = { TextButton(onClick = onClose) { Text(stringResource(R.string.common_close)) } },
    )
}

/** Karta jednej bazy: typ/host oraz login, hasło i nazwa bazy w czytelnych wierszach. */
@Composable
internal fun DatabaseRow(db: DatabaseCredential, revealed: Boolean) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(14.dp)) {
            Text(
                text = db.type,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
                fontWeight = FontWeight.SemiBold,
            )
            db.host?.let {
                Text(
                    text = it,
                    style = MaterialTheme.typography.labelSmall,
                    color = MikrusOrange,
                )
            }
            Spacer(Modifier.height(6.dp))
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f))
            CredentialRow(
                label = stringResource(R.string.dash_db_login),
                value = db.login ?: "\u2014",
                monospace = true,
            )
            CredentialRow(
                label = stringResource(R.string.dash_db_password),
                value = if (revealed) (db.password ?: "\u2014") else "\u2022\u2022\u2022\u2022\u2022\u2022\u2022\u2022",
                valueColor = if (revealed) MikrusGreen else MaterialTheme.colorScheme.onSurfaceVariant,
                monospace = true,
            )
            db.database?.let {
                CredentialRow(
                    label = stringResource(R.string.dash_db_name),
                    value = it,
                    monospace = true,
                )
            }
        }
    }
}

@Composable
private fun CredentialRow(
    label: String,
    value: String,
    valueColor: Color = MaterialTheme.colorScheme.onSurface,
    monospace: Boolean = false,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.Top,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(1f),
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium,
            color = valueColor,
            textAlign = TextAlign.End,
            fontFamily = if (monospace) FontFamily.Monospace else FontFamily.Default,
            modifier = Modifier.weight(1.6f),
        )
    }
}
