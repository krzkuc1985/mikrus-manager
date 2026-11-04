package dev.kkucharski.mikrusmanager.ui.widgetconfig

import android.appwidget.AppWidgetManager
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.kkucharski.mikrusmanager.R
import dev.kkucharski.mikrusmanager.domain.model.WidgetMetric
import dev.kkucharski.mikrusmanager.domain.model.isFrogServer
import dev.kkucharski.mikrusmanager.ui.UiTags
import dev.kkucharski.mikrusmanager.ui.components.PrimaryButton
import dev.kkucharski.mikrusmanager.ui.components.ScreenHeader
import dev.kkucharski.mikrusmanager.ui.rememberAppContainer
import dev.kkucharski.mikrusmanager.ui.theme.MikrusTheme
import dev.kkucharski.mikrusmanager.ui.theme.MikrusBorder
import dev.kkucharski.mikrusmanager.ui.theme.MikrusOrange
import dev.kkucharski.mikrusmanager.widget.WidgetConfig
import dev.kkucharski.mikrusmanager.widget.WidgetRefreshWork
import dev.kkucharski.mikrusmanager.widget.WidgetScheduler
import dev.kkucharski.mikrusmanager.widget.WidgetStore
import dev.kkucharski.mikrusmanager.widget.WidgetTitle
import dev.kkucharski.mikrusmanager.widget.hasWidgetServerName
import dev.kkucharski.mikrusmanager.widget.titleRes

class WidgetConfigActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val appWidgetId = intent?.getIntExtra(
            AppWidgetManager.EXTRA_APPWIDGET_ID,
            AppWidgetManager.INVALID_APPWIDGET_ID,
        ) ?: AppWidgetManager.INVALID_APPWIDGET_ID

        setResult(RESULT_CANCELED)
        // Wczytujemy obecną konfigurację: launcher pozwala wejść w ustawienia już dodanego widgetu
        // (Android 12+ „Edytuj”), a wtedy trzeba pokazać to, co jest zapisane, a nie domyślne.
        val existing = WidgetStore(this).getConfig(appWidgetId)
        setContent {
            MikrusTheme {
                WidgetConfigScreen(
                    initial = existing,
                    onCancel = { finish() },
                    onSave = { profileId, srv, interval, metrics, title ->
                        val store = WidgetStore(this)
                        // Zmiana serwera: stara migawka (nazwa, RAM, dysk) nie może ani na chwilę
                        // pojawić się na widżecie nowego serwera.
                        val serverChanged = existing != null &&
                            (existing.srv != srv || existing.profileId != profileId)
                        if (serverChanged) store.clearSnapshot(appWidgetId)
                        store.saveConfig(
                            id = appWidgetId,
                            profileId = profileId,
                            srv = srv,
                            intervalSeconds = interval,
                            metrics = metrics,
                            title = title,
                        )
                        WidgetScheduler.schedule(this)
                        // Pobranie danych + (w `WidgetUpdater`) druga próba przerenderowania,
                        // bo tuż po dodaniu widgetu pierwsze `update()` Glance potrafi przepaść.
                        WidgetRefreshWork.runOnce(this)
                        setResult(
                            RESULT_OK,
                            Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId),
                        )
                        finish()
                    },
                )
            }
        }
    }
}

// Widget odświeża się tylko w dwóch rytmach: 15 i 30 min (mniej zapytań do API — widget ma
// pokazywać tendencję, nie konkurować z aplikacją). Na żądanie jest przycisk ↻ na widgecie.
private val INTERVAL_OPTIONS = listOf(900, 1800)

private val TITLE_OPTIONS = listOf(WidgetTitle.SERVER_ID, WidgetTitle.SERVER_NAME)

private fun intervalLabel(seconds: Int): String =
    if (seconds >= 60) "${seconds / 60} min" else "$seconds s"

/** Techniczne nazwy pól — celowo bez tłumaczenia (tak samo brzmią w API i w panelu). */
private fun WidgetTitle.fieldName(): String = when (this) {
    WidgetTitle.SERVER_ID -> "server_id"
    WidgetTitle.SERVER_NAME -> "server_name"
}

@Composable
private fun WidgetConfigScreen(
    initial: WidgetConfig?,
    onCancel: () -> Unit,
    onSave: (Long, String, Int, Int, WidgetTitle) -> Unit,
) {
    val container = rememberAppContainer()
    val profiles by container.profileRepository.profiles.collectAsStateWithLifecycle(initialValue = emptyList())
    // Frog nie ma dostępu do API, więc nie da się go monitorować — nie pokazujemy go na liście.
    val selectable = profiles.filterNot { isFrogServer(it.srv) }
    var selected by remember { mutableStateOf(initial?.profileId) }
    var interval by remember { mutableIntStateOf(initial?.intervalSeconds ?: 900) }
    // Nagłówek: domyślnie `server_id` (stabilny, krótki). `server_name` to nazwa z panelu.
    var title by remember { mutableStateOf(initial?.title ?: WidgetTitle.SERVER_ID) }
    // Co pokazywać na widgecie — użytkownik może zostawić np. tylko RAM, dysk i amfetaminę,
    // dzięki czemu pierścienie są większe i czytelniejsze.
    var metrics by remember {
        mutableStateOf(
            WidgetMetric.fromMask(initial?.metrics ?: WidgetMetric.ALL).toSet(),
        )
    }
    // Nazwa (`server_name`) jest zapisana jako alias profilu przy imporcie. Bez niej
    // wybór `server_name` nie ma czego pokazać — zostaje `server_id`.
    val selectedProfile = selected?.let { id -> selectable.firstOrNull { it.id == id } }
    val hasServerName = hasWidgetServerName(selectedProfile)
    val effectiveTitle = if (hasServerName) title else WidgetTitle.SERVER_ID

    LaunchedEffect(selectedProfile?.id, hasServerName) {
        // Profil bez nazwy nie może zostać z zapisanym wcześniej `server_name`
        // (np. po edycji widgetu albo po usunięciu aliasu).
        if (selectedProfile != null && !hasServerName) title = WidgetTitle.SERVER_ID
    }

    LaunchedEffect(selectable, initial) {
        // Lista serwerów wczytuje się asynchronicznie — na starcie jest pusta i wtedy NIE wolno
        // nadpisywać wyboru (skasowałoby to profil wczytany z konfiguracji widgetu).
        if (selectable.isEmpty()) return@LaunchedEffect
        val current = selected
        if (current != null) {
            val selectedProfile = selectable.firstOrNull { it.id == current }
            // Zachowujemy wybór tylko wtedy, gdy profil nadal istnieje i — dla widgetu
            // już powiązanego — jego `srv` zgadza się z zapisaną konfiguracją.
            // Nie naprawiamy niezgodności automatycznie innym profilem.
            val srvMatches = initial?.profileId == null || selectedProfile?.srv == initial.srv
            if (selectedProfile == null || !srvMatches) selected = null
        }
        // Nowy i stary widget bez `profileId` startują bez zaznaczenia — użytkownik
        // musi jawnie wskazać profil. Nie wybieramy „pierwszego” ani „jedynego” profilu.
    }

    Column(
        Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
    ) {
        ScreenHeader(
            title = stringResource(R.string.widget_config_title),
            subtitle = stringResource(R.string.widget_config_subtitle),
            onBack = onCancel,
        )
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (selectable.isEmpty()) {
                Text(
                    text = stringResource(R.string.widget_config_empty),
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                PrimaryButton(
                    onClick = onCancel,
                    modifier = Modifier.fillMaxWidth(),
                ) { Text(stringResource(R.string.common_close)) }
            } else {
                Text(
                    text = stringResource(R.string.widget_config_server),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.secondary,
                )
                val duplicateSrvs = selectable.groupBy { it.srv }
                    .filterValues { it.size > 1 }
                    .keys
                selectable.forEach { profile ->
                    val isSelected = profile.id == selected
                    // `server_id` jako główny tekst, `server_name` w nawiasie — spójnie z listą serwerów.
                    val shownLabel = widgetServerLabel(profile, duplicateSrv = profile.srv in duplicateSrvs)
                    Surface(
                        onClick = { selected = profile.id },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag(UiTags.widgetConfigServer(profile.id)),
                        shape = RoundedCornerShape(12.dp),
                        color = if (isSelected) MikrusOrange.copy(alpha = 0.16f) else MaterialTheme.colorScheme.surfaceVariant,
                        border = BorderStroke(1.dp, if (isSelected) MikrusOrange else MikrusBorder),
                    ) {
                        Text(
                            text = shownLabel,
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.padding(12.dp),
                        )
                    }
                }

                Spacer(Modifier.height(4.dp))
                Text(
                    text = stringResource(R.string.widget_config_interval),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.secondary,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    INTERVAL_OPTIONS.forEach { option ->
                        val isSelected = option == interval
                        Surface(
                            onClick = { interval = option },
                            shape = RoundedCornerShape(100.dp),
                            color = if (isSelected) MikrusOrange.copy(alpha = 0.18f) else MaterialTheme.colorScheme.surfaceVariant,
                            border = BorderStroke(1.dp, if (isSelected) MikrusOrange else MikrusBorder),
                        ) {
                            Text(
                                text = intervalLabel(option),
                                color = if (isSelected) MikrusOrange else MaterialTheme.colorScheme.onSurfaceVariant,
                                style = MaterialTheme.typography.bodyLarge,
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
                            )
                        }
                    }
                }

                // Dwie krótkie linie: dłuższa etykieta nie ściska przełączników, a całość
                // nadal zajmuje ~50 dp (wcześniej dwie pełnoszerokie opcje z opisem ~140 dp).
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = stringResource(R.string.widget_config_title_label),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.secondary,
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        TITLE_OPTIONS.forEach { option ->
                            val enabled = option == WidgetTitle.SERVER_ID || hasServerName
                            val isSelected = option == effectiveTitle
                            Surface(
                                onClick = { if (enabled) title = option },
                                enabled = enabled,
                                shape = RoundedCornerShape(100.dp),
                                color = when {
                                    isSelected -> MikrusOrange.copy(alpha = 0.18f)
                                    !enabled -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f)
                                    else -> MaterialTheme.colorScheme.surfaceVariant
                                },
                                border = BorderStroke(
                                    1.dp,
                                    when {
                                        isSelected -> MikrusOrange
                                        !enabled -> MikrusBorder.copy(alpha = 0.4f)
                                        else -> MikrusBorder
                                    },
                                ),
                                modifier = Modifier.testTag(
                                    when (option) {
                                        WidgetTitle.SERVER_ID -> UiTags.WIDGET_TITLE_SERVER_ID
                                        WidgetTitle.SERVER_NAME -> UiTags.WIDGET_TITLE_SERVER_NAME
                                    },
                                ),
                            ) {
                                Text(
                                    text = option.fieldName(),
                                    color = when {
                                        isSelected -> MikrusOrange
                                        !enabled -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.38f)
                                        else -> MaterialTheme.colorScheme.onSurfaceVariant
                                    },
                                    style = MaterialTheme.typography.bodyMedium,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                )
                            }
                        }
                    }
                    if (selectedProfile != null && !hasServerName) {
                        Text(
                            text = stringResource(R.string.widget_config_title_no_name),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }

                Text(
                    text = stringResource(R.string.widget_config_metrics),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.secondary,
                )
                WidgetMetric.entries.forEach { metric ->
                    val checked = metric in metrics
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                metrics = if (checked) {
                                    // Ostatni pierścień zostaje zaznaczony — widget bez ani jednego
                                    // wskaźnika nie ma sensu.
                                    if (metrics.size > 1) metrics - metric else metrics
                                } else {
                                    metrics + metric
                                }
                            },
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Checkbox(checked = checked, onCheckedChange = null)
                        Text(
                            text = stringResource(metric.titleRes()),
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                }
                Text(
                    text = stringResource(R.string.widget_config_metrics_hint),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Justify,
                )

                Spacer(Modifier.height(8.dp))
                PrimaryButton(
                    onClick = {
                        val profile = selected?.let { id -> selectable.firstOrNull { it.id == id } }
                        if (profile != null) {
                            onSave(profile.id, profile.srv, interval, WidgetMetric.maskOf(metrics), effectiveTitle)
                        }
                    },
                    enabled = selected != null && metrics.isNotEmpty(),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        stringResource(
                            // Ten sam ekran obsługuje „Edytuj” z launchera (Android 12+),
                            // więc przycisk nie może kłamać, że dodaje nowy widget.
                            if (initial != null) R.string.widget_config_save else R.string.widget_config_add,
                        ),
                    )
                }
                TextButton(onClick = onCancel, modifier = Modifier.fillMaxWidth()) {
                    Text(stringResource(R.string.common_cancel))
                }
            }
        }
    }
}
