package dev.kkucharski.mikrusmanager.ui.settings

import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.os.PowerManager
import android.provider.Settings
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import dev.kkucharski.mikrusmanager.BuildConfig
import dev.kkucharski.mikrusmanager.R
import dev.kkucharski.mikrusmanager.data.local.HintStore
import dev.kkucharski.mikrusmanager.domain.model.AppSettings
import dev.kkucharski.mikrusmanager.ui.AppLinks
import dev.kkucharski.mikrusmanager.ui.components.GestureHintCard
import dev.kkucharski.mikrusmanager.ui.components.GestureStep
import dev.kkucharski.mikrusmanager.ui.components.GhostButton
import dev.kkucharski.mikrusmanager.ui.components.ScreenHeader
import dev.kkucharski.mikrusmanager.ui.components.SectionCard
import dev.kkucharski.mikrusmanager.ui.components.dashboardGestureSteps
import dev.kkucharski.mikrusmanager.ui.components.serversGestureSteps
import dev.kkucharski.mikrusmanager.ui.openUrl
import dev.kkucharski.mikrusmanager.ui.rememberAppContainer
import dev.kkucharski.mikrusmanager.ui.theme.MikrusBorder
import dev.kkucharski.mikrusmanager.ui.theme.MikrusGreen
import dev.kkucharski.mikrusmanager.ui.theme.MikrusOrange
import dev.kkucharski.mikrusmanager.ui.theme.MikrusWarning

@Composable
fun SettingsScreen(onMenu: () -> Unit, onPrivacy: () -> Unit = {}) {
    val container = rememberAppContainer()
    val viewModel: SettingsViewModel = viewModel(
        factory = viewModelFactory {
            initializer { SettingsViewModel(container.settingsRepository) }
        },
    )
    val settings by viewModel.settings.collectAsStateWithLifecycle()

    Column(
        Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
    ) {
        ScreenHeader(title = stringResource(R.string.settings_title), onMenu = onMenu)
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            StatusSettingsCard(settings, viewModel)
            RecyclingSettingsCard(settings, viewModel)
            HowToUseCard(container.hintStore)
            WidgetBatteryCard()
            AboutCard(onPrivacy = onPrivacy)
        }
    }
}

@Composable
private fun StatusSettingsCard(
    settings: AppSettings,
    viewModel: SettingsViewModel,
) {
    SectionCard(title = stringResource(R.string.settings_status_title)) {
        ToggleRow(
            label = stringResource(R.string.settings_status_toggle),
            checked = settings.statusMonitoringEnabled,
            onCheckedChange = viewModel::setStatusMonitoring,
        )
        Text(
            text = stringResource(R.string.settings_status_info),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Justify,
        )
        if (settings.statusMonitoringEnabled) {
            Spacer(Modifier.height(10.dp))
            ToggleRow(
                label = stringResource(R.string.settings_status_notifications_toggle),
                checked = settings.statusNotificationsEnabled,
                onCheckedChange = viewModel::setStatusNotifications,
            )
            Spacer(Modifier.height(10.dp))
            Text(
                text = stringResource(R.string.settings_status_fixed_interval),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun WidgetBatteryCard() {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var ignoringBattery by remember { mutableStateOf(true) }
    var powerSave by remember { mutableStateOf(false) }

    fun refresh() {
        val powerManager = context.getSystemService(PowerManager::class.java)
        ignoringBattery = powerManager?.isIgnoringBatteryOptimizations(context.packageName) == true
        powerSave = powerManager?.isPowerSaveMode == true
    }

    LaunchedEffect(Unit) { refresh() }
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) refresh()
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val healthy = ignoringBattery && !powerSave
    val statusText = when {
        powerSave -> stringResource(R.string.settings_battery_power_save)
        !ignoringBattery -> stringResource(R.string.settings_battery_restricted)
        else -> stringResource(R.string.settings_battery_ok)
    }

    SectionCard(title = stringResource(R.string.settings_battery_title)) {
        Text(
            text = stringResource(R.string.settings_battery_info),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Justify,
        )
        Spacer(Modifier.height(8.dp))
        Text(
            text = statusText,
            style = MaterialTheme.typography.bodyMedium,
            color = if (healthy) MikrusGreen else MikrusWarning,
        )
        TextButton(
            onClick = {
                val intents = listOf(
                    Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS),
                    Intent(
                        Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                        Uri.parse("package:${context.packageName}"),
                    ),
                )
                intents.firstOrNull { it.resolveActivity(context.packageManager) != null }
                    ?.let { context.startActivity(it) }
            },
        ) {
            Text(stringResource(R.string.settings_battery_open), color = MikrusOrange)
        }
    }
}

@Composable
private fun HowToUseCard(hintStore: HintStore) {
    var preview by remember { mutableStateOf<GesturePreview?>(null) }
    var dismissed by remember {
        mutableStateOf(hintStore.serversHintDismissed && hintStore.dashboardHintDismissed)
    }
    // Kroki liczymy tutaj (poza lambdą onClick, która nie jest kontekstem @Composable).
    val serverSteps = serversGestureSteps()
    val dashboardSteps = dashboardGestureSteps()
    val deleteLabel = stringResource(R.string.common_delete)
    val hideLabel = stringResource(R.string.common_hide)
    val hiddenSectionsFooter = stringResource(R.string.gesture_hidden_sections_footer)
    val mockSubtitle = stringResource(R.string.gesture_mock_subtitle)
    val mockServer = stringResource(R.string.gesture_mock_server)
    // Tytuł makiety sekcji — liczony poza lambdą onClick (nie jest kontekstem @Composable).
    val resourcesTitle = stringResource(R.string.section_resources).uppercase()

    SectionCard(title = stringResource(R.string.settings_howto_title)) {
        if (dismissed) {
            // Podpowiedzi już wyłączone — nie zaśmiecamy Ustawień podglądami; zostaje jedna akcja.
            Text(
                text = stringResource(R.string.settings_howto_disabled),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            TextButton(
                onClick = {
                    hintStore.reset()
                    dismissed = false
                },
            ) {
                Text(stringResource(R.string.settings_howto_restore), color = MikrusOrange)
            }
        } else {
            Text(
                text = stringResource(R.string.settings_howto_info),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Justify,
            )
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                GhostButton(
                    onClick = {
                        preview = GesturePreview(
                            steps = serverSteps,
                            mockTitle = mockServer,
                            mockSubtitle = mockSubtitle,
                            swipeLabel = deleteLabel,
                            footer = null,
                        )
                    },
                    modifier = Modifier.weight(1f),
                ) { Text(stringResource(R.string.settings_howto_servers_short)) }
                GhostButton(
                    onClick = {
                        preview = GesturePreview(
                            steps = dashboardSteps,
                            mockTitle = resourcesTitle,
                            mockSubtitle = mockSubtitle,
                            swipeLabel = hideLabel,
                            footer = hiddenSectionsFooter,
                        )
                    },
                    modifier = Modifier.weight(1f),
                ) { Text(stringResource(R.string.settings_howto_dashboard_short)) }
            }
        }
    }

    preview?.let { p ->
        AlertDialog(
            onDismissRequest = { preview = null },
            confirmButton = {
                TextButton(onClick = { preview = null }) { Text(stringResource(R.string.common_close)) }
            },
            title = { Text(stringResource(R.string.common_how_to_use)) },
            text = {
                GestureHintCard(
                    steps = p.steps,
                    mockTitle = p.mockTitle,
                    mockSubtitle = p.mockSubtitle,
                    swipeLabel = p.swipeLabel,
                    footer = p.footer,
                )
            },
        )
    }
}

/** Dane do podglądu animacji w oknie ustawień. */
private data class GesturePreview(
    val steps: List<GestureStep>,
    val mockTitle: String,
    val mockSubtitle: String,
    val swipeLabel: String,
    val footer: String?,
)

@Composable
private fun AboutCard(onPrivacy: () -> Unit) {
    val context = LocalContext.current
    SectionCard(title = stringResource(R.string.settings_about_title)) {
        Text(
            text = stringResource(R.string.settings_about_unofficial),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Justify,
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = stringResource(R.string.settings_about_free),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Justify,
        )
        Spacer(Modifier.height(10.dp))
        Text(
            text = stringResource(R.string.settings_about_developer),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            text = stringResource(R.string.settings_about_email),
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.SemiBold,
            color = MikrusOrange,
            modifier = Modifier
                .padding(top = 2.dp)
                .clickable { openUrl(context, "mailto:${AppLinks.DEVELOPER_EMAIL}") },
        )
        Spacer(Modifier.height(8.dp))
        Text(
            text = stringResource(
                R.string.settings_about_version,
                BuildConfig.VERSION_NAME,
                BuildConfig.VERSION_CODE,
            ),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        TextButton(onClick = onPrivacy) {
            Text(stringResource(R.string.settings_about_privacy), color = MikrusOrange)
        }
    }
}

@Composable
private fun ToggleRow(label: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f),
        )
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
