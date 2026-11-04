package dev.kkucharski.mikrusmanager.ui.addserver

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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import dev.kkucharski.mikrusmanager.R
import dev.kkucharski.mikrusmanager.domain.model.ServerInfo
import dev.kkucharski.mikrusmanager.ui.components.GhostButton
import dev.kkucharski.mikrusmanager.ui.components.PrimaryButton
import dev.kkucharski.mikrusmanager.ui.components.ScreenHeader
import dev.kkucharski.mikrusmanager.ui.components.SectionCard
import dev.kkucharski.mikrusmanager.ui.components.StatusPill
import dev.kkucharski.mikrusmanager.ui.rememberAppContainer
import dev.kkucharski.mikrusmanager.ui.theme.MikrusDanger
import dev.kkucharski.mikrusmanager.ui.theme.MikrusGreen
import dev.kkucharski.mikrusmanager.ui.theme.MikrusOrange
import dev.kkucharski.mikrusmanager.util.TimeFormats

@Composable
fun AddServerScreen(
    onBack: () -> Unit,
    onDone: () -> Unit,
) {
    val container = rememberAppContainer()
    val viewModel: AddServerViewModel = viewModel(
        factory = viewModelFactory {
            initializer {
                AddServerViewModel(
                    container.appContext,
                    container.serverRepository,
                    container.profileRepository,
                    container.statusRepository,
                )
            }
        },
    )
    val state by viewModel.state.collectAsStateWithLifecycle()

    LaunchedEffect(state.saved) {
        if (state.saved) onDone()
    }

    Column(
        Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
    ) {
        ScreenHeader(title = stringResource(R.string.add_server_title), onBack = onBack)
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            OutlinedTextField(
                value = state.srv,
                onValueChange = viewModel::onSrv,
                label = { Text(stringResource(R.string.add_server_srv)) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            OutlinedTextField(
                value = state.apiKey,
                onValueChange = viewModel::onApiKey,
                label = { Text(stringResource(R.string.add_server_key)) },
                singleLine = true,
                visualTransformation = PasswordVisualTransformation(),
                modifier = Modifier.fillMaxWidth(),
            )

            GhostButton(
                onClick = viewModel::testConnection,
                enabled = state.canTest,
                modifier = Modifier.fillMaxWidth(),
            ) {
                if (state.testing) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        strokeWidth = 2.dp,
                        color = MikrusOrange,
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(stringResource(R.string.add_server_testing))
                } else {
                    Text(stringResource(R.string.add_server_test))
                }
            }

            state.testResult?.let { info ->
                SectionCard {
                    Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                        StatusPill(stringResource(R.string.add_server_connected), MikrusGreen)
                    }
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = stringResource(
                            R.string.add_server_plan,
                            (info.ramMb ?: "?").toString(),
                            (info.diskGb ?: "?").toString(),
                        ),
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    info.expires?.let {
                        Text(
                            text = stringResource(R.string.add_server_subscription_until, TimeFormats.withoutSeconds(it) ?: it),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }

            if (state.accountServers.isNotEmpty()) {
                SectionCard(title = stringResource(R.string.add_server_account_title)) {
                    Text(
                        text = pluralStringResource(
                            R.plurals.add_server_account_hint,
                            state.accountServers.size,
                            state.accountServers.size,
                        ),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Justify,
                    )
                    Spacer(Modifier.height(8.dp))
                    state.accountServers.forEach { server ->
                        Text(
                            // Na liście konta pokazujemy tylko `server_id` i parametry —
                            // `server_name` bywa długi i nie pomaga w wyborze serwera.
                            text = accountServerRowText(server),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                    Spacer(Modifier.height(10.dp))
                    PrimaryButton(
                        onClick = viewModel::addAllFromAccount,
                        enabled = !state.addingAll,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            stringResource(
                                if (state.addingAll) R.string.add_server_adding else R.string.add_server_add_all,
                            ),
                        )
                    }
                }
            }

            state.error?.let { message ->
                Text(message, color = MikrusDanger, style = MaterialTheme.typography.bodyLarge)
            }

            PrimaryButton(
                onClick = viewModel::save,
                enabled = state.canSave,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(stringResource(if (state.saving) R.string.add_server_saving else R.string.add_server_save))
            }
        }
    }
}

/** Wiersz listy „serwery na koncie”: wyłącznie `server_id` i parametry (bez `server_name`). */
internal fun accountServerRowText(server: ServerInfo): String =
    "${server.serverId}  \u00b7  ${server.ramMb ?: "?"} MB / ${server.diskGb ?: "?"} GB"
