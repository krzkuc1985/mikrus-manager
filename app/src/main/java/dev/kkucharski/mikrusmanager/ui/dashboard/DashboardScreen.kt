package dev.kkucharski.mikrusmanager.ui.dashboard

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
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
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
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
import dev.kkucharski.mikrusmanager.data.local.shouldMoveSection
import dev.kkucharski.mikrusmanager.data.parser.LogTimes
import dev.kkucharski.mikrusmanager.domain.model.DashboardSection
import dev.kkucharski.mikrusmanager.domain.model.DatabaseCredential
import dev.kkucharski.mikrusmanager.domain.model.isFrogServer
import dev.kkucharski.mikrusmanager.ui.AppLinks
import dev.kkucharski.mikrusmanager.ui.UiTags
import dev.kkucharski.mikrusmanager.ui.auth.rememberDeviceAuth
import dev.kkucharski.mikrusmanager.ui.components.DatabasesButton
import dev.kkucharski.mikrusmanager.ui.components.GestureHintCard
import dev.kkucharski.mikrusmanager.ui.components.HostStatusPill
import dev.kkucharski.mikrusmanager.ui.components.MemoryBar
import dev.kkucharski.mikrusmanager.ui.components.ProStar
import dev.kkucharski.mikrusmanager.ui.components.RefreshClockButton
import dev.kkucharski.mikrusmanager.ui.components.RestartButton
import dev.kkucharski.mikrusmanager.ui.components.ScreenHeader
import dev.kkucharski.mikrusmanager.ui.components.SectionCard
import dev.kkucharski.mikrusmanager.ui.components.StatRow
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
fun DashboardScreen(onMenu: () -> Unit = {}, onLeaveWithoutKey: () -> Unit = {}) {
    val container = rememberAppContainer()
    val viewModel: DashboardViewModel = viewModel(
        factory = viewModelFactory {
            initializer {
                DashboardViewModel(
                    container.appContext,
                    container.profileRepository,
                    container.serverRepository,
                    container.statusStore,
                    container.settingsRepository,
                    container.dashboardModeStore,
                    container.dashboardConfigStore,
                    container.sectionCache,
                    container.amfetaminaStore,
                    container.amfetaminaNotifier,
                    container.loadInfo,
                    container.loadStats,
                    container.loadLogs,
                    container.activateAmfetamina,
                    container.restartServer,
                    container.loadDatabases,
                )
            }
        },
    )
    val state by viewModel.state.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val sectionListState = rememberLazyListState()
    var draggingKey by remember { mutableStateOf<String?>(null) }
    var sectionDragOffset by remember { mutableFloatStateOf(0f) }
    // -1 = w górę, 1 = w dół. Kierunek jest histerezą: po zamianie nie cofamy jej od razu.
    var dragDirection by remember { mutableIntStateOf(0) }
    // Po zamianie czekamy jedną klatkę na przeliczenie layoutu — inaczej kolejne zdarzenie drag
    // widzi stary układ i potrafi zamienić karty z powrotem (seria przeskoków).
    var dragSwapLocked by remember { mutableStateOf(false) }

    // Teksty sekcji i snackbarów liczone w kompozycji. Czytanie ich przez LocalContext w lambdach
    // nie odświeżałoby się przy zmianie języka (lint: LocalContextGetResourceValueCall).
    val sectionLabels = DashboardSection.entries
        .map { section -> section to stringResource(section.labelRes) }
        .toMap()
    val hiddenMessages = DashboardSection.entries
        .map { section ->
            section to stringResource(R.string.dash_hidden_snackbar, sectionLabels.getValue(section))
        }
        .toMap()
    val undoLabel = stringResource(R.string.dash_undo)
    val amfPending = stringResource(R.string.dash_amf_pending)
    val activeRemaining = state.amfetaminaActiveRemainingSec
    val amfActiveMessage = if (activeRemaining != null) {
        val left = stringResource(R.string.dash_amf_active_left, shortDuration(activeRemaining))
        stringResource(R.string.dash_amf_active, left)
    } else {
        stringResource(R.string.dash_amf_active, "")
    }
    val amfCooldownMessage = stringResource(
        R.string.dash_amf_next,
        shortDuration(state.amfetaminaCooldownRemainingSec),
    )

    // Ukrycie sekcji + „Cofnij” w snackbarze.
    val hideSection: (DashboardSection) -> Unit = { section ->
        val srv = state.profile?.srv
        if (srv != null) container.dashboardConfigStore.setEnabled(srv, section, false)
        scope.launch {
            val result = snackbarHostState.showSnackbar(
                message = hiddenMessages.getValue(section),
                actionLabel = undoLabel,
                duration = SnackbarDuration.Long,
            )
            if (result == SnackbarResult.ActionPerformed && srv != null) {
                container.dashboardConfigStore.setEnabled(srv, section, true)
            }
        }
    }
    var showDbDialog by remember { mutableStateOf(false) }
    var pendingDbDialog by remember { mutableStateOf(false) }
    // Klik „Pobierz dane dostępowe” → autoryzacja → pobranie → popup.
    val requestUnlock = rememberDeviceAuth { granted ->
        if (granted) {
            pendingDbDialog = true
            viewModel.loadDatabases()
        }
    }
    var confirmRestart by remember { mutableStateOf(false) }
    var showDetails by remember { mutableStateOf(false) }
    // Animowana podpowiedź — pokazujemy raz przy pierwszym wejściu (do zamknięcia „✕”).
    var showHint by remember { mutableStateOf(!container.hintStore.dashboardHintDismissed) }

    // Restart: najpierw autoryzacja (odcisk palca / kod), a po jej przejściu — potwierdzenie.
    val requestRestartAuth = rememberDeviceAuth { granted ->
        if (granted) confirmRestart = true
    }

    LaunchedEffect(state.infoMessage) {
        state.infoMessage?.let {
            snackbarHostState.showSnackbar(it)
            viewModel.consumeInfoMessage()
        }
    }

    // Błędy (np. „Zbyt wiele requestów…”) pokazujemy jako popup, który sam znika.
    LaunchedEffect(state.error) {
        state.error?.let {
            snackbarHostState.showSnackbar(it)
            viewModel.consumeError()
        }
    }

    // Auto-odświeżanie tylko, gdy dashboard jest na wierzchu (nie pobieramy danych w tle).
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> viewModel.setForeground(true)
                Lifecycle.Event.ON_PAUSE -> viewModel.setForeground(false)
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    // Popup pojawia się po pobraniu danych (po udanej autoryzacji).
    LaunchedEffect(pendingDbDialog, state.databasesLoading, state.databasesLoaded) {
        if (pendingDbDialog && !state.databasesLoading && state.databasesLoaded) {
            showDbDialog = true
            pendingDbDialog = false
        }
    }

    // Okno z danymi DB znika automatycznie; ponowne pokazanie wymaga ponownej autoryzacji.
    LaunchedEffect(showDbDialog) {
        if (showDbDialog) {
            kotlinx.coroutines.delay(30_000)
            showDbDialog = false
        }
    }

    Box(
        Modifier
            .fillMaxSize()
            .testTag(UiTags.DASHBOARD_SCREEN),
    ) {
        Column(
            Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background),
        ) {
            ScreenHeader(
                title = stringResource(R.string.screen_dashboard),
                onMenu = onMenu,
                actions = {
                    DashboardTopActions(
                        state = state,
                        onRestart = { requestRestartAuth() },
                        onWebSsh = {
                            openUrl(context, "https://${state.profile?.srv.orEmpty()}.mikrus.cc")
                        },
                        onDatabases = { requestUnlock() },
                        onRefreshMode = { viewModel.toggleRefreshMode() },
                        onAmfetamina = {
                            when {
                                // Aktywacja zlecona, panel jeszcze nie potwierdził (do 3 minut).
                                state.amfetamina.activating && !state.amfetamina.isActive -> scope.launch {
                                    snackbarHostState.showSnackbar(amfPending)
                                }
                                // Aktywna — nie da się uruchomić ponownie; tylko krótkie powiadomienie.
                                state.amfetamina.isActive -> scope.launch {
                                    snackbarHostState.showSnackbar(amfActiveMessage)
                                }
                                // Cooldown — też tylko powiadomienie.
                                !state.amfetamina.canActivate -> scope.launch {
                                    snackbarHostState.showSnackbar(amfCooldownMessage)
                                }
                                // Można uruchomić — od razu aktywacja (bez potwierdzenia).
                                else -> viewModel.activateAmfetamina()
                            }
                        },
                    )
                },
            )

            if (state.profile == null) {
                Text(
                    text = stringResource(R.string.dash_select_server),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(24.dp),
                )
            } else {
                val srv = state.profile?.srv
                val config = state.dashboardConfig
                val visible = config.visible()
                val hidden = DashboardSection.configurable
                    .filter { it.key in config.disabled }
                    .sortedBy { sectionLabels.getValue(it).lowercase() }
                val configStore = container.dashboardConfigStore

                PullToRefreshBox(
                    isRefreshing = state.loading,
                    onRefresh = { viewModel.onPullRefresh() },
                    modifier = Modifier.fillMaxSize(),
                ) {
                    LazyColumn(
                        state = sectionListState,
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        item(key = "banners") {
                            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                state.message?.let { msg ->
                                    StateBanner(text = msg, color = MikrusGreen, onDismiss = viewModel::consumeMessage)
                                }
                            }
                        }
                        // Sekcja „Serwer” jest przypięta na górze (nie da się jej ukryć ani przestawić).
                        item(key = "plan") {
                            PlanCard(
                                state,
                                onShowDetails = { showDetails = true },
                            )
                        }
                        if (showHint) {
                            item(key = "hint") {
                                GestureHintCard(
                                    steps = dashboardGestureSteps(),
                                    mockTitle = stringResource(R.string.section_resources).uppercase(),
                                    mockSubtitle = stringResource(R.string.gesture_mock_subtitle),
                                    swipeLabel = stringResource(R.string.common_hide),
                                    footer = stringResource(R.string.gesture_hidden_sections_footer),
                                    onDismiss = {
                                        showHint = false
                                        container.hintStore.dashboardHintDismissed = true
                                    },
                                )
                            }
                        }
                        items(visible, key = { it.key }) { section ->
                            // Leniwe dociąganie sekcji sieciowych: karta pojawia się na ekranie → dopiero
                            // teraz pytamy API o `/porty`, `/domain`, `/cloud`. Kolejne przebiegi (po
                            // odświeżeniu) wracają po dane tylko, gdy lokalny cache zdążył wygasnąć.
                            LaunchedEffect(section, state.lastUpdatedEpochMs, state.coreLoaded) {
                                if (!state.coreLoaded) return@LaunchedEffect
                                viewModel.onSectionVisible(section)
                            }
                            val isDragging = draggingKey == section.key
                            Box(
                                modifier = Modifier
                                    .zIndex(if (isDragging) 1f else 0f)
                                    .graphicsLayer { translationY = if (isDragging) sectionDragOffset else 0f }
                                    .pointerInput(section.key) {
                                        detectDragGesturesAfterLongPress(
                                            onDragStart = {
                                                draggingKey = section.key
                                                sectionDragOffset = 0f
                                                dragDirection = 0
                                                dragSwapLocked = false
                                            },
                                            onDragEnd = {
                                                draggingKey = null
                                                sectionDragOffset = 0f
                                                dragDirection = 0
                                                dragSwapLocked = false
                                            },
                                            onDragCancel = {
                                                draggingKey = null
                                                sectionDragOffset = 0f
                                                dragDirection = 0
                                                dragSwapLocked = false
                                            },
                                            onDrag = { change, amount ->
                                                change.consume()
                                                sectionDragOffset += amount.y
                                                if (amount.y < -0.5f) dragDirection = -1
                                                else if (amount.y > 0.5f) dragDirection = 1

                                                val key = draggingKey
                                                    ?: return@detectDragGesturesAfterLongPress
                                                if (dragSwapLocked) return@detectDragGesturesAfterLongPress
                                                val server = srv
                                                    ?: return@detectDragGesturesAfterLongPress

                                                // Klucze, nie indeksy: `order` zawiera też sekcje ukryte.
                                                // Bierzemy kolejność ze store'a (aktualizuje się synchronicznie),
                                                // a nie z migawki kompozycji, która może być o klatkę starsza.
                                                val orderKeys = configStore.forServer(server).visible().map { it.key }
                                                val visibleKeys = orderKeys.toHashSet()
                                                if (key !in visibleKeys) return@detectDragGesturesAfterLongPress

                                                val layout = sectionListState.layoutInfo.visibleItemsInfo
                                                val dragged = layout.firstOrNull { it.key == key }
                                                    ?: return@detectDragGesturesAfterLongPress
                                                val center = dragged.offset + sectionDragOffset + dragged.size / 2f
                                                val target = layout.firstOrNull { info ->
                                                    val targetKey = info.key as? String ?: return@firstOrNull false
                                                    targetKey in visibleKeys &&
                                                        targetKey != key &&
                                                        shouldMoveSection(orderKeys, key, targetKey, dragDirection) &&
                                                        center >= info.offset &&
                                                        center <= info.offset + info.size
                                                } ?: return@detectDragGesturesAfterLongPress
                                                val targetKey = target.key as? String
                                                    ?: return@detectDragGesturesAfterLongPress

                                                configStore.moveByKey(server, key, targetKey)
                                                // Jedna zamiana na klatkę — layout zdąży przeliczyć nowe offsety.
                                                dragSwapLocked = true
                                                scope.launch {
                                                    withFrameNanos { }
                                                    dragSwapLocked = false
                                                }
                                                sectionDragOffset += (dragged.offset - target.offset)
                                            },
                                        )
                                    },
                            ) {
                                SwipeToHideSection(onHide = { hideSection(section) }) {
                                    DashboardSectionCard(
                                        section,
                                        state,
                                    )
                                }
                            }
                        }
                        if (hidden.isNotEmpty()) {
                            item(key = "hidden") {
                                HiddenSectionsCard(hidden) { section ->
                                    srv?.let { configStore.setEnabled(it, section, true) }
                                }
                            }
                        }
                    }
                }
            }
        }

        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(16.dp),
        ) { data ->
            // Snackbar można odsunąć w bok, żeby go zamknąć (oprócz automatycznego znikania).
            var offsetX by remember(data) { mutableFloatStateOf(0f) }
            Snackbar(
                snackbarData = data,
                modifier = Modifier
                    .graphicsLayer { translationX = offsetX }
                    .pointerInput(data) {
                        detectHorizontalDragGestures(
                            onDragEnd = {
                                if (kotlin.math.abs(offsetX) > 100f) data.dismiss() else offsetX = 0f
                            },
                            onHorizontalDrag = { change, dragAmount ->
                                change.consume()
                                offsetX += dragAmount
                            },
                        )
                    },
            )
        }
    }

    if (confirmRestart) {
        AlertDialog(
            onDismissRequest = { confirmRestart = false },
            title = { Text(stringResource(R.string.dash_restart_title)) },
            text = { Text(stringResource(R.string.dash_restart_text)) },
            confirmButton = {
                TextButton(onClick = {
                    confirmRestart = false
                    viewModel.restart()
                }) { Text(stringResource(R.string.dash_restart_confirm)) }
            },
            dismissButton = {
                TextButton(onClick = { confirmRestart = false }) { Text(stringResource(R.string.common_cancel)) }
            },
        )
    }

    if (showDbDialog) {
        DatabasesDialog(
            items = state.databases,
            onClose = { showDbDialog = false },
        )
    }

    if (showDetails) {
        ServerDetailsDialog(state, onClose = { showDetails = false })
    }

    state.apiKeyDialog?.let { dialog ->
        ApiKeyDialog(
            dialog = dialog,
            onDismiss = {
                // „Później”/anulowanie przy braku sesji = powrót do listy serwerów,
                // zamiast pustego dashboardu bez danych.
                if (viewModel.dismissApiKeyDialog()) onLeaveWithoutKey()
            },
            onSubmit = { viewModel.submitApiKey(it) },
        )
    }
}


@Composable
private fun StateBanner(text: String, color: Color, onDismiss: () -> Unit) {
    SectionCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(text, color = color, modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.common_ok)) }
        }
    }
}

/**
 * Etykieta w nagłówku karty „Serwer”:
 * - świeże dane: `Aktualizacja: HH:mm:ss`,
 * - dane z lokalnego cache starsze niż 60 s: `Z lokalnego cache: HH:mm` (albo `wczoraj HH:mm`),
 * - błąd odświeżania: dodatkowo trójkąt ostrzeżenia.
 */
@Composable
private fun FreshnessLabel(state: DashboardUiState) {
    val timestamp = state.lastUpdatedEpochMs ?: return
    val now = System.currentTimeMillis()
    val isCache = DashboardCachePolicy.showsCacheLabel(
        state.fromLocalCache,
        timestamp,
        now,
    )
    val stamp = if (isSameDay(timestamp, now)) {
        TimeFormats.hourMinute(timestamp)
    } else {
        stringResource(R.string.dash_yesterday_at, TimeFormats.hourMinute(timestamp))
    }
    val text = if (isCache) {
        stringResource(R.string.dash_cached, stamp)
    } else {
        stringResource(R.string.dash_updated, timeOf(timestamp))
    }
    val warning = if (isCache && state.cacheRefreshFailed) {
        stringResource(R.string.dash_cache_warning, stamp)
    } else {
        null
    }

    Row(verticalAlignment = Alignment.CenterVertically) {
        if (warning != null) {
            Text(
                text = "\u26A0",
                style = MaterialTheme.typography.labelSmall,
                color = MikrusWarning,
                modifier = Modifier.semantics { contentDescription = warning },
            )
            Spacer(Modifier.width(4.dp))
        }
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/**
 * Pasek akcji dashboardu. Szerokość jest ograniczona przez [BoxWithConstraints]; na węższych
 * ekranach zmniejszamy przyciski i skracamy etykietę amfetaminy, żeby nie nachodziły na menu.
 */
@Composable
private fun DashboardTopActions(
    state: DashboardUiState,
    onRestart: () -> Unit,
    onWebSsh: () -> Unit,
    onDatabases: () -> Unit,
    onRefreshMode: () -> Unit,
    onAmfetamina: () -> Unit,
) {
    BoxWithConstraints {
        val compact = maxWidth < 340.dp
        val buttonSize: Dp = if (compact) 44.dp else 48.dp
        val gap = if (compact) 2.dp else 6.dp
        val showAmfetaminaTime = maxWidth >= 270.dp
        Row(
            horizontalArrangement = Arrangement.spacedBy(gap),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            RestartButton(size = buttonSize, onClick = onRestart)
            WebSshButton(size = buttonSize, onClick = onWebSsh)
            DatabasesButton(size = buttonSize, onClick = onDatabases)
            RefreshClockButton(
                isAutomatic = state.autoRefreshEnabled,
                secondsRemaining = if (state.autoRefreshEnabled) {
                    state.secondsUntilAutoRefresh
                } else {
                    state.manualReadyInSec
                },
                fraction = refreshFraction(state),
                onClick = onRefreshMode,
                size = buttonSize,
            )
            AmfetaminaTopButton(
                state = state,
                onClick = onAmfetamina,
                height = buttonSize,
                showTime = showAmfetaminaTime,
            )
        }
    }
}

@Composable
private fun PlanCard(
    state: DashboardUiState,
    onShowDetails: () -> Unit,
) {
    SectionCard(onClick = onShowDetails) {
        // Nagłówek: SERWER · świeżość danych (środek).
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = stringResource(R.string.dash_server),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.secondary,
            )
            Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                FreshnessLabel(state)
            }
        }
        Spacer(Modifier.height(10.dp))

        val serverId = state.profile?.srv
        // Nazwa z API (alias lub `/info`) — druga linia pod `server_id`, jak na liście serwerów.
        val name = serverSubtitle(state.profile, serverId, state.info)
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = serverId ?: "-",
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier
                            .weight(1f, fill = false)
                            .testTag(UiTags.DASHBOARD_SERVER_ID),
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
                        modifier = Modifier.testTag(UiTags.DASHBOARD_SERVER_NAME),
                    )
                }
            }
            val host = state.host
            if (host != null) {
                Spacer(Modifier.width(8.dp))
                HostStatusPill(status = state.hostStatus, host = host)
            }
        }
        Spacer(Modifier.height(10.dp))
        val ram = state.info?.ramMb?.toString()?.plus(" MB") ?: "\u2014"
        val disk = state.info?.diskGb?.toString()?.plus(" GB") ?: "\u2014"
        Text(
            text = stringResource(R.string.dash_ram_disk, ram, disk),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurface,
        )
        Text(
            text = if (isFrogServer(serverId)) {
                stringResource(R.string.dash_frog_no_api)
            } else {
                stringResource(R.string.dash_tap_details)
            },
            style = MaterialTheme.typography.labelSmall,
            color = MikrusOrange,
        )
    }
}


@Composable
private fun DashboardSectionCard(
    section: DashboardSection,
    state: DashboardUiState,
) {
    when (section) {
        DashboardSection.RESOURCES -> ResourcesCard(state)
        DashboardSection.PORTS -> PortsCard(state)
        DashboardSection.DOMAINS -> DomainsCard(state)
        DashboardSection.CLOUD -> CloudCard(state)
        DashboardSection.LOGS -> LogsCard(state)
        DashboardSection.PLAN -> Unit
    }
}

/** Przesuni\u0119cie sekcji w lewo ukrywa j\u0105 (i wy\u0142\u0105cza pobieranie jej danych). */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SwipeToHideSection(onHide: () -> Unit, content: @Composable () -> Unit) {
    val dismissState = rememberSwipeToDismissBoxState(
        confirmValueChange = { value ->
            if (value == SwipeToDismissBoxValue.EndToStart) onHide()
            false
        },
    )
    SwipeToDismissBox(
        state = dismissState,
        enableDismissFromStartToEnd = false,
        backgroundContent = {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clip(RoundedCornerShape(16.dp))
                    .background(MikrusDanger.copy(alpha = 0.16f))
                    .padding(horizontal = 24.dp),
                contentAlignment = Alignment.CenterEnd,
            ) {
                Text(
                    text = stringResource(R.string.common_hide),
                    color = MikrusDanger,
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.SemiBold,
                )
            }
        },
    ) {
        content()
    }
}

/** Pasek ukrytych sekcji — dotkni\u0119cie przywraca j\u0105 na pulpit. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun HiddenSectionsCard(hidden: List<DashboardSection>, onRestore: (DashboardSection) -> Unit) {
    SectionCard(title = stringResource(R.string.dash_hidden_sections)) {
        Text(
            text = stringResource(R.string.dash_restore_hint),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(8.dp))
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            hidden.forEach { section ->
                Surface(
                    onClick = { onRestore(section) },
                    shape = RoundedCornerShape(100.dp),
                    color = MikrusOrange.copy(alpha = 0.14f),
                    border = BorderStroke(1.dp, MikrusOrange.copy(alpha = 0.5f)),
                ) {
                    Text(
                        // Wielkie litery — tak samo jak nagłówki sekcji na pulpicie.
                        text = "+ ${stringResource(section.labelRes).uppercase()}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MikrusOrange,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                    )
                }
            }
        }
    }
}
