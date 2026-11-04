package dev.kkucharski.mikrusmanager.ui.servers

import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import dev.kkucharski.mikrusmanager.R
import dev.kkucharski.mikrusmanager.domain.model.ServerInfo
import dev.kkucharski.mikrusmanager.domain.model.ServerProfile
import dev.kkucharski.mikrusmanager.domain.model.ServerStatus
import dev.kkucharski.mikrusmanager.domain.model.WidgetAmfetaminaState
import dev.kkucharski.mikrusmanager.domain.model.isFrogServer
import dev.kkucharski.mikrusmanager.ui.AppLinks
import dev.kkucharski.mikrusmanager.ui.UiTags
import dev.kkucharski.mikrusmanager.ui.components.AddServerButton
import dev.kkucharski.mikrusmanager.ui.components.GestureHintCard
import dev.kkucharski.mikrusmanager.ui.components.HostStatusPill
import dev.kkucharski.mikrusmanager.ui.components.PrimaryButton
import dev.kkucharski.mikrusmanager.ui.components.ScreenHeader
import dev.kkucharski.mikrusmanager.ui.components.SectionCard
import dev.kkucharski.mikrusmanager.ui.components.serverSubtitle
import dev.kkucharski.mikrusmanager.ui.components.serversGestureSteps
import dev.kkucharski.mikrusmanager.ui.openUrl
import dev.kkucharski.mikrusmanager.ui.rememberAppContainer
import dev.kkucharski.mikrusmanager.ui.sound.FrogCroak
import dev.kkucharski.mikrusmanager.ui.theme.MikrusDanger
import dev.kkucharski.mikrusmanager.ui.theme.MikrusGold
import dev.kkucharski.mikrusmanager.ui.theme.MikrusOrange
import dev.kkucharski.mikrusmanager.ui.theme.MikrusMuted
import dev.kkucharski.mikrusmanager.ui.theme.MikrusWarning
import dev.kkucharski.mikrusmanager.util.TimeFormats

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ServersScreen(
    onAddServer: () -> Unit,
    onOpenDashboard: () -> Unit,
    onMenu: () -> Unit = {},
) {
    val container = rememberAppContainer()
    val viewModel: ServersViewModel = viewModel(
        factory = viewModelFactory {
            initializer {
                ServersViewModel(
                    container.profileRepository,
                    container.serverRepository,
                    container.serverDataStore,
                    container.sectionCache,
                    container.amfetaminaStore,
                    container.statusStore,
                    container.statusRepository,
                    container.settingsRepository,
                    container.appContext,
                )
            }
        },
    )
    val state by viewModel.state.collectAsStateWithLifecycle()
    val context = androidx.compose.ui.platform.LocalContext.current
    var deleteTarget by remember { mutableStateOf<ServerProfile?>(null) }
    // Animowana podpowiedź — pokazujemy raz (do zamknięcia „✕”).
    var showHint by remember { mutableStateOf(!container.hintStore.serversHintDismissed) }

    // Powrót z dashboardu: klucz mógł zostać tam dopisany (albo zmieniony) — odświeżamy znaczki.
    LaunchedEffect(Unit) { viewModel.refreshKeyInfo() }

    // Profil bez klucza API nie pobierze danych - oznaczamy go na liście (dopiero po odczytaniu kluczy).
    // Profil, którego klucza nie udało się odczytać (stan nieznany), nie dostaje badge'a „brak klucza”.
    val missingKeyIds = remember(
        state.apiKeyInfoLoaded,
        state.profiles,
        state.apiKeyedIds,
        state.apiKeyUnknownIds,
    ) {
        missingKeyProfileIds(
            loaded = state.apiKeyInfoLoaded,
            profiles = state.profiles,
            keyedIds = state.apiKeyedIds,
            unknownIds = state.apiKeyUnknownIds,
        )
    }

    Column(
        Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
    ) {
        ScreenHeader(
            title = stringResource(R.string.nav_servers),
            onMenu = onMenu,
            actions = { AddServerButton { onAddServer() } },
        )
        ReorderableServers(
            profiles = state.profiles,
            activeId = state.activeId,
            infoByProfileId = state.infoByProfileId,
            extrasByProfileId = state.extrasByProfileId,
            statusBySrv = state.statusBySrv,
            hostBySrv = state.hostBySrv,
            refreshing = state.refreshing,
            missingKeyIds = missingKeyIds,
            onRefresh = { viewModel.refresh() },
            onOpen = { profile ->
                if (isFrogServer(profile.srv)) {
                    // Żart: Frog nie ma API — zamiast dashboardu dostajesz rechot. 🐸
                    FrogCroak.play(context)
                    Toast.makeText(
                        context,
                        R.string.servers_frog_toast,
                        Toast.LENGTH_LONG,
                    ).show()
                } else {
                    // Nawigacja dopiero po zapisaniu aktywnego profilu — dashboard
                    // nie może wystartować z poprzednim serwerem.
                    viewModel.activate(profile.id) { onOpenDashboard() }
                }
            },
            onRequestDelete = { deleteTarget = it },
            onMove = { from, to -> viewModel.move(from, to) },
            onReferral = { openUrl(context, AppLinks.REFERRAL) },
            showHint = showHint,
            onDismissHint = {
                showHint = false
                container.hintStore.serversHintDismissed = true
            },
        )
    }

    deleteTarget?.let { target ->
        val hasKey = target.id in state.apiKeyedIds
        val shared = state.sharedKeyCount[target.id] ?: 0
        val sharedSuffix = if (shared > 0) {
            stringResource(
                R.string.servers_delete_shared,
                pluralStringResource(R.plurals.servers_count, shared, shared),
            )
        } else {
            ""
        }
        val confirmSuffix = stringResource(R.string.servers_delete_confirm_q)
        val body = if (hasKey) {
            stringResource(R.string.servers_delete_has_key, target.srv) + sharedSuffix + confirmSuffix
        } else {
            stringResource(R.string.servers_delete_plain, target.srv) + confirmSuffix
        }
        AlertDialog(
            onDismissRequest = { deleteTarget = null },
            title = { Text(stringResource(R.string.servers_delete_title)) },
            text = { Text(body, textAlign = TextAlign.Justify) },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.delete(target.id)
                    deleteTarget = null
                }) { Text(stringResource(R.string.common_delete)) }
            },
            dismissButton = {
                TextButton(onClick = { deleteTarget = null }) { Text(stringResource(R.string.common_cancel)) }
            },
        )
    }
}

/**
 * Lista serwerów z ręczną kolejnością: długie przytrzymanie + przeciągnięcie.
 * Gdy przeciągany element mija środek sąsiada, następuje zamiana miejscami.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ReorderableServers(
    profiles: List<ServerProfile>,
    activeId: Long?,
    infoByProfileId: Map<Long, ServerInfo>,
    extrasByProfileId: Map<Long, ServerExtras>,
    statusBySrv: Map<String, ServerStatus>,
    hostBySrv: Map<String, String>,
    refreshing: Boolean,
    missingKeyIds: Set<Long>,
    onRefresh: () -> Unit,
    onOpen: (ServerProfile) -> Unit,
    onRequestDelete: (ServerProfile) -> Unit,
    onMove: (Int, Int) -> Unit,
    onReferral: () -> Unit,
    showHint: Boolean,
    onDismissHint: () -> Unit,
) {
    val listState = rememberLazyListState()
    var draggingId by remember { mutableStateOf<Long?>(null) }
    var dragOffset by remember { mutableFloatStateOf(0f) }
    val duplicateSrvs = remember(profiles) {
        profiles.groupBy { it.srv }
            .filterValues { it.size > 1 }
            .keys
    }

    PullToRefreshBox(
        isRefreshing = refreshing,
        onRefresh = onRefresh,
        modifier = Modifier.fillMaxSize(),
    ) {
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // Na samej górze listy: krótka notatka o wspieraniu aplikacji linkiem polecającym.
            item(key = "referral") {
                ReferralNote(onClick = onReferral)
            }

            if (profiles.isEmpty()) {
                item(key = "empty") {
                    Text(
                        text = stringResource(R.string.servers_empty),
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = serversEmptyTextAlign,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 8.dp),
                    )
                }
            } else {
                if (showHint) {
                    item(key = "hint") {
                        GestureHintCard(
                            steps = serversGestureSteps(),
                            mockTitle = stringResource(R.string.gesture_mock_server),
                            mockSubtitle = stringResource(R.string.gesture_mock_subtitle),
                            onDismiss = onDismissHint,
                        )
                    }
                }
                itemsIndexed(profiles, key = { _, profile -> profile.id }) { _, profile ->
                    val isDragging = draggingId == profile.id
                    Box(
                        modifier = Modifier
                            .zIndex(if (isDragging) 1f else 0f)
                            .graphicsLayer { translationY = if (isDragging) dragOffset else 0f }
                            .pointerInput(profiles) {
                                detectDragGesturesAfterLongPress(
                                    onDragStart = {
                                        draggingId = profile.id
                                        dragOffset = 0f
                                    },
                                    onDragEnd = {
                                        draggingId = null
                                        dragOffset = 0f
                                    },
                                    onDragCancel = {
                                        draggingId = null
                                        dragOffset = 0f
                                    },
                                    onDrag = { change, amount ->
                                        change.consume()
                                        dragOffset += amount.y
                                        val id = draggingId ?: return@detectDragGesturesAfterLongPress
                                        val layout = listState.layoutInfo.visibleItemsInfo
                                        val dragged = layout.firstOrNull { it.key == id }
                                            ?: return@detectDragGesturesAfterLongPress
                                        val center = dragged.offset + dragOffset + dragged.size / 2f
                                        val target = layout.firstOrNull {
                                            it.key != id && center >= it.offset && center <= it.offset + it.size
                                        } ?: return@detectDragGesturesAfterLongPress
                                        val from = profiles.indexOfFirst { it.id == id }
                                        val to = profiles.indexOfFirst { it.id == target.key }
                                        if (from >= 0 && to >= 0 && from != to) {
                                            onMove(from, to)
                                            dragOffset += (dragged.offset - target.offset)
                                        }
                                    },
                                )
                            },
                    ) {
                        SwipeToDeleteServer(
                            profile = profile,
                            isActive = profile.id == activeId,
                            info = infoByProfileId[profile.id],
                            extras = extrasByProfileId[profile.id],
                            status = statusBySrv[profile.srv],
                            host = hostBySrv[profile.srv],
                            duplicateSrv = profile.srv in duplicateSrvs,
                            // Frog nie ma API i nie da się wejść w jego dashboard, więc nie prosimy przy nim o klucz.
                            hasApiKey = hasVerifiedApiKey(profile, missingKeyIds),
                            onOpen = { onOpen(profile) },
                            onRequestDelete = { onRequestDelete(profile) },
                        )
                    }
                }
            }
        }
    }
}

/**
 * Krótka notatka nad listą: co daje link polecający + **wyraźny przycisk**.
 * Karta też jest klikalna, ale akcję pokazujemy wprost, bo nie każdy się domyśli.
 */
@Composable
private fun ReferralNote(onClick: () -> Unit) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(16.dp),
        color = MikrusOrange.copy(alpha = 0.10f),
        border = BorderStroke(1.dp, MikrusOrange.copy(alpha = 0.45f)),
    ) {
        Column(Modifier.padding(horizontal = 16.dp, vertical = 14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "\uD83D\uDC9A",
                    fontSize = 24.sp,
                )
                Spacer(Modifier.width(10.dp))
                Text(
                    text = stringResource(R.string.servers_referral_title).uppercase(),
                    style = MaterialTheme.typography.labelSmall,
                    color = MikrusOrange,
                    modifier = Modifier.weight(1f),
                )
            }
            Spacer(Modifier.height(8.dp))
            // Pełna szerokość karty — tekst nie „zawija się” w wąskiej kolumnie i jest kompletny.
            Text(
                text = stringResource(R.string.servers_referral_body),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.fillMaxWidth(),
                textAlign = TextAlign.Justify,
            )
            Spacer(Modifier.height(12.dp))
            // Wyraźny przycisk — nie trzeba się domyślać, że karta jest klikalna.
            PrimaryButton(
                onClick = onClick,
                modifier = Modifier.fillMaxWidth(),
            ) { Text(stringResource(R.string.servers_referral_button)) }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SwipeToDeleteServer(
    profile: ServerProfile,
    isActive: Boolean,
    info: ServerInfo?,
    extras: ServerExtras?,
    status: ServerStatus?,
    host: String?,
    duplicateSrv: Boolean,
    hasApiKey: Boolean,
    onOpen: () -> Unit,
    onRequestDelete: () -> Unit,
) {
    val dismissState = rememberSwipeToDismissBoxState(
        confirmValueChange = { value ->
            if (value == SwipeToDismissBoxValue.EndToStart) {
                onRequestDelete()
            }
            // Zawsze wracamy na miejsce — usunięcie potwierdzamy w dialogu.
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
                    text = stringResource(R.string.common_delete),
                    color = MikrusDanger,
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.SemiBold,
                )
            }
        },
    ) {
        ServerCard(
            profile = profile,
            isActive = isActive,
            info = info,
            extras = extras,
            status = status,
            host = host,
            duplicateSrv = duplicateSrv,
            hasApiKey = hasApiKey,
            onOpen = onOpen,
        )
    }
}

/** Mały piorun rysowany wektorowo (emoji ignoruje kolor). */
@Composable
private fun BoltIcon(
    color: Color,
    modifier: Modifier = Modifier,
    contentDescription: String? = null,
) {
    Canvas(
        modifier = modifier
            .size(15.dp)
            .then(
                if (contentDescription != null) {
                    Modifier.semantics { this.contentDescription = contentDescription }
                } else {
                    Modifier
                },
            ),
    ) {
        val w = size.width
        val h = size.height
        val path = Path().apply {
            moveTo(w * 0.58f, 0f)
            lineTo(0f, h * 0.60f)
            lineTo(w * 0.44f, h * 0.60f)
            lineTo(w * 0.20f, h)
            lineTo(w, h * 0.42f)
            lineTo(w * 0.52f, h * 0.42f)
            close()
        }
        drawPath(path, color)
    }
}

/**
 * Kompaktowe oznaczenie „serwer bez klucza API”: żółta kłódka w kółku.
 *
 * Wielkość kółka jest **taka sama jak wysokość pigułki statusu** (`StatusPill`:
 * `lineHeight` stylu `labelSmall` + 2 × 4 dp paddingu) — przy domyślnej skali czcionki
 * to 16 dp + 8 dp = **24 dp**, a przy powiększonej skali rośnie razem z pigułką,
 * więc wiersz z `server_id` pozostaje wyrównany.
 * Dotknięcie robi to samo co dotknięcie karty (dashboard poprosi o klucz API);
 * cała karta jest klikalna, więc mniejszy obszar dotykowy nie utrudnia akcji.
 * Czytniki ekranu odczytują [contentDescription].
 */
@Composable
private fun NoApiKeyBadge(
    clickLabel: String,
    contentDescription: String,
    onClick: () -> Unit,
) {
    val fontScale = LocalDensity.current.fontScale
    val pillHeight = (MaterialTheme.typography.labelSmall.lineHeight.value * fontScale).dp + 8.dp
    Box(
        modifier = Modifier
            .size(pillHeight)
            .clip(CircleShape)
            .background(MikrusWarning.copy(alpha = 0.18f))
            .border(1.dp, MikrusWarning.copy(alpha = 0.45f), CircleShape)
            .clickable(onClickLabel = clickLabel, onClick = onClick)
            .semantics(mergeDescendants = true) {
                this.contentDescription = contentDescription
                role = Role.Button
            },
        contentAlignment = Alignment.Center,
    ) {
        PadlockIcon(color = MikrusWarning, modifier = Modifier.size(pillHeight * 0.625f))
    }
}

/**
 * Nowoczesna, masywna kłódka: gruby pałąk z nóżkami, zaokrąglony korpus i kapsułkowa dziurka
 * (wycięta przez `EvenOdd`). Rysowana wektorowo, w kolorze motywu.
 */
@Composable
private fun PadlockIcon(color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier) {
        val w = size.width
        val h = size.height
        val stroke = size.minDimension * 0.13f
        val shackleLeft = w * 0.30f
        val shackleRight = w * 0.70f
        val shackleTop = h * 0.10f
        val shackleMid = h * 0.30f

        // Pałąk: górny łuk + dwie nóżki schodzące do korpusu.
        drawArc(
            color = color,
            startAngle = 180f,
            sweepAngle = 180f,
            useCenter = false,
            topLeft = Offset(shackleLeft, shackleTop),
            size = Size(shackleRight - shackleLeft, (shackleMid - shackleTop) * 2f),
            style = Stroke(width = stroke, cap = StrokeCap.Round),
        )
        drawLine(
            color = color,
            start = Offset(shackleLeft, shackleMid),
            end = Offset(shackleLeft, h * 0.50f),
            strokeWidth = stroke,
            cap = StrokeCap.Round,
        )
        drawLine(
            color = color,
            start = Offset(shackleRight, shackleMid),
            end = Offset(shackleRight, h * 0.50f),
            strokeWidth = stroke,
            cap = StrokeCap.Round,
        )

        // Korpus z kapsułkową dziurką na klucz (EvenOdd wycina otwór).
        val body = Path().apply {
            fillType = PathFillType.EvenOdd
            addRoundRect(
                RoundRect(
                    left = w * 0.16f,
                    top = h * 0.48f,
                    right = w * 0.84f,
                    bottom = h * 0.95f,
                    radiusX = w * 0.15f,
                    radiusY = w * 0.15f,
                ),
            )
            addRoundRect(
                RoundRect(
                    left = w * 0.42f,
                    top = h * 0.58f,
                    right = w * 0.58f,
                    bottom = h * 0.82f,
                    radiusX = w * 0.08f,
                    radiusY = w * 0.08f,
                ),
            )
        }
        drawPath(body, color)
    }
}

/**
 * Identyfikatory profili bez potwierdzonego klucza API (do oznaczenia na liście).
 *
 * - przed pierwszym odczytem kluczy (`loaded = false`) nic nie oznaczamy,
 * - profil z odczytanym kluczem nie jest oznaczany,
 * - błąd odczytu (`unknownIds`) nie może udawać braku klucza.
 */
internal fun missingKeyProfileIds(
    loaded: Boolean,
    profiles: List<ServerProfile>,
    keyedIds: Set<Long>,
    unknownIds: Set<Long>,
): Set<Long> = if (!loaded) {
    emptySet()
} else {
    profiles.map { it.id }
        .filterNot { it in keyedIds || it in unknownIds }
        .toSet()
}

/** Czy profil ma potwierdzony klucz API; Frog nie potrzebuje klucza, więc nie dostaje oznaczenia. */
internal fun hasVerifiedApiKey(profile: ServerProfile, missingKeyIds: Set<Long>): Boolean =
    isFrogServer(profile.srv) || profile.id !in missingKeyIds

/**
 * Główny tekst karty — zawsze `server_id`. Gdy kilka profili wskazuje ten sam `srv`,
 * dopisujemy `#profileId`, żeby wpisy były rozróżnialne (bez zmiany układu i kolejności listy).
 */
internal fun serverCardTitle(profile: ServerProfile, duplicateSrv: Boolean): String =
    if (duplicateSrv) "${profile.srv} · #${profile.id}" else profile.srv

@Composable
private fun ServerCard(
    profile: ServerProfile,
    isActive: Boolean,
    info: ServerInfo?,
    extras: ServerExtras?,
    status: ServerStatus?,
    host: String?,
    duplicateSrv: Boolean,
    hasApiKey: Boolean,
    onOpen: () -> Unit,
) {
    // Nazwa z API (alias lub `/info`) — wyświetlana jako druga linia pod `server_id`.
    val name = serverSubtitle(profile, profile.srv, info)
    // Żaba i piorun amfetaminy — wspólne dla obu wariantów.
    val stateIcons: @Composable () -> Unit = {
        if (isFrogServer(profile.srv)) {
            Text(
                text = " \uD83D\uDC38",
                style = MaterialTheme.typography.titleMedium,
            )
        }
        when (extras?.amfetaminaState) {
            WidgetAmfetaminaState.ACTIVE ->
                BoltIcon(
                    color = MikrusGold,
                    modifier = Modifier.padding(start = 6.dp),
                    contentDescription = stringResource(R.string.amf_state_active),
                )
            WidgetAmfetaminaState.COOLDOWN ->
                BoltIcon(
                    color = MikrusMuted,
                    modifier = Modifier.padding(start = 6.dp),
                    contentDescription = stringResource(R.string.amf_state_cooldown),
                )
            else -> Unit
        }
    }

    SectionCard(
        onClick = onOpen,
        modifier = Modifier.testTag(UiTags.serverCard(profile.id)),
    ) {
        // `server_id` jest zawsze głównym tekstem karty (ten sam format w obu wariantach).
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                modifier = Modifier.weight(1f),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = serverCardTitle(profile, duplicateSrv),
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
                if (!hasApiKey) {
                    Spacer(Modifier.width(4.dp))
                    NoApiKeyBadge(
                        clickLabel = stringResource(R.string.servers_no_key),
                        contentDescription = stringResource(R.string.servers_no_key_a11y),
                        onClick = onOpen,
                    )
                }
                stateIcons()
            }
            // Status po prawej, w tym samym wierszu co `server_id` i klucz.
            if (!isFrogServer(profile.srv) && host != null) {
                Spacer(Modifier.width(8.dp))
                HostStatusPill(status = status ?: ServerStatus.UNKNOWN, host = host)
            }
        }
        // Nazwa z API pod identyfikatorem — standardowy styl danych pomocniczych.
        if (name != null) {
            Text(
                text = name,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }

        if (info != null) {
            Spacer(Modifier.height(8.dp))
            // Pokazujemy tylko dane, które naprawdę mamy (bez „0”/„?” udających pomiar).
            if (info.ramMb != null && info.diskGb != null) {
                val ram = info.ramMb.toString() + " MB"
                val diskBase = info.diskGb.toString() + " GB"
                val storageGb = extras?.storageGb
                val specsLine = stringResource(R.string.server_ram_disk, ram, diskBase)
                val specs = buildAnnotatedString {
                    append(specsLine)
                    if (storageGb != null) {
                        withStyle(SpanStyle(color = MikrusOrange, fontWeight = FontWeight.SemiBold)) {
                            append(" +$storageGb")
                        }
                    }
                }
                Text(
                    text = specs,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            info.expires?.let {
                Text(
                    // Frog jest darmowy — nie ma abonamentu, jest tylko „aktywny”.
                    text = if (isFrogServer(profile.srv)) {
                        stringResource(
                            R.string.server_active_until,
                            TimeFormats.withoutSeconds(it) ?: it,
                        )
                    } else {
                        stringResource(R.string.server_vps_paid_until, TimeFormats.withoutSeconds(it) ?: it)
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            extras?.storageExpires?.let {
                Text(
                    text = stringResource(R.string.server_storage_paid_until, TimeFormats.withoutSeconds(it) ?: it),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}
