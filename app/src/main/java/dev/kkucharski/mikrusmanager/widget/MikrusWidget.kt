package dev.kkucharski.mikrusmanager.widget

import android.app.LocaleManager
import android.appwidget.AppWidgetManager
import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import androidx.core.net.toUri
import android.graphics.Bitmap
import android.os.Build
import android.util.Log
import androidx.compose.runtime.Composable
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.LocalSize
import androidx.glance.action.Action
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.background
import androidx.glance.currentState
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.layout.width
import androidx.glance.semantics.contentDescription
import androidx.glance.semantics.semantics
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import dev.kkucharski.mikrusmanager.MainActivity
import dev.kkucharski.mikrusmanager.R
import dev.kkucharski.mikrusmanager.domain.model.ServerStatus
import dev.kkucharski.mikrusmanager.domain.model.WidgetAmfetaminaState
import dev.kkucharski.mikrusmanager.domain.model.WidgetMetric
import dev.kkucharski.mikrusmanager.domain.model.WidgetSnapshot
import dev.kkucharski.mikrusmanager.domain.model.amfetaminaDisplay
import dev.kkucharski.mikrusmanager.ui.widgetconfig.WidgetConfigActivity
import dev.kkucharski.mikrusmanager.ui.theme.MikrusDanger
import dev.kkucharski.mikrusmanager.ui.theme.MikrusGreen
import dev.kkucharski.mikrusmanager.ui.theme.MikrusInfo
import dev.kkucharski.mikrusmanager.ui.theme.MikrusMuted
import dev.kkucharski.mikrusmanager.ui.theme.MikrusOrangeBright
import dev.kkucharski.mikrusmanager.ui.theme.MikrusSurface
import dev.kkucharski.mikrusmanager.ui.theme.MikrusTextStrong
import dev.kkucharski.mikrusmanager.ui.theme.MikrusWarning

class MikrusWidget : GlanceAppWidget() {

    // `Exact` = kompozycja dostaje **prawdziwy** rozmiar komórki z pulpitu (`LocalSize.current`).
    //
    // Wcześniej było `Responsive(180x58, 250x120)` i launcher wybierał ZAWSZE mniejszy wariant
    // (180x58), a rozciągał tylko tło: zawartość rysowała się w rozmiarach wariantu „compact”
    // i wisiała w lewym-górnym rogu wielkiej karty (pierścienie po 28 dp w karcie 360 dp).
    // Pomiar na zrzucie: przycisk `compact` 32 dp = 84 px (1:1 przy 420 dpi), padding 12 dp =
    // 31,5 px — czyli zero skalowania, po prostu zły wariant.
    override val sizeMode: SizeMode = SizeMode.Exact

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val appWidgetId = runCatching {
            GlanceAppWidgetManager(context).getAppWidgetId(id)
        }.getOrNull()
        val store = WidgetStore(context)

        // Samonaprawa: nie mamy czego pokazać (świeży widget, po restarcie pulpitu, po aktualizacji
        // aplikacji) → sami zlecamy pobranie danych, zamiast czekać, aż użytkownik trafi w ↻.
        if (appWidgetId != null &&
            store.getConfig(appWidgetId) != null &&
            store.getSnapshot(appWidgetId) == null &&
            store.claimSelfHeal(appWidgetId)
        ) {
            Log.d(TAG, "provideGlance: brak danych — zlecam odświeżenie (widgetId=$appWidgetId)")
            WidgetRefreshWork.runOnce(context)
        }

        // Język bierzemy z ustawień **aplikacji**, a nie z tego, jaki akurat ma proces. Kontekst liczymy
        // raz na odświeżenie, a nie w `provideContent`: kompozycja odpala się przy każdym przerysowaniu
        // (zmiana stanu, rozmiaru), a `localizedContext` tworzy nowy `Context` razem z `Resources`.
        val uiContext = localizedContext(context)

        provideContent {
            // Stan widgetu czytamy **w kompozycji** i subskrybujemy go: zapis znacznika z
            // `WidgetUpdater` (`updateAppWidgetState`) przerysowuje widget nawet wtedy, gdy sesja
            // Glance już żyje. Sama metoda `GlanceAppWidget.update()` bywa tam po cichu ignorowana
            // przez WorkManager (`wasOpen=false`) — wtedy widget zostawał na starym stanie.
            val tick = currentState(WIDGET_STATE_TICK) ?: 0L
            // Dane też czytamy w kompozycji, a nie raz przy starcie sesji — dzięki temu każde
            // przerysowanie pokazuje to, co jest w magazynie.
            val config = appWidgetId?.let { store.getConfig(it) }
            val srv = config?.srv
            val snapshot = appWidgetId?.let { store.getSnapshot(it) }
            val notice = appWidgetId?.let { store.getNotice(it) }
            val compact = LocalSize.current.height < 90.dp
            Log.d(
                TAG,
                "compose: widgetId=$appWidgetId size=${LocalSize.current} compact=$compact " +
                    "tick=$tick srv=$srv snapshot=${snapshot != null} notice=$notice " +
                    "storage=${snapshot?.storageTotalGb} metrics=${config?.metrics}",
            )
            WidgetContent(
                context = uiContext,
                appWidgetId = appWidgetId,
                profileId = config?.profileId,
                srv = srv,
                snapshot = snapshot,
                notice = notice,
                compact = compact,
                metricsMask = config?.metrics ?: WidgetMetric.ALL,
                title = config?.title ?: WidgetTitle.SERVER_ID,
                // Zmieniający się tick jest **wejściem** kompozycji — bez tego Compose pomijał
                // `WidgetContent` (te same dane migawki), a licznik amfetaminy stał w miejscu.
                tick = tick,
            )
        }
    }

    private companion object {
        const val TAG = "MikrusWidget"
    }
}

/**
 * Klucz w stanie Glance widgetu. Każdy zapis danych podbija tę wartość i tym samym przerysowuje
 * widget — to jedyny wyzwalacz, który działa także wtedy, gdy `GlanceAppWidget.update()`
 * nie przebije się przez harmonogram WorkManagera.
 */
internal val WIDGET_STATE_TICK = longPreferencesKey("dataTick")

/**
 * Kontekst z językiem ustawionym dla **aplikacji** (język per-app: Ustawienia → Aplikacje →
 * MIKR.US Manager → Język), a nie z językiem systemu.
 *
 * Widget komponuje się także wtedy, gdy proces aplikacji nie ma na wierzchu żadnej aktywności.
 * Bez tego podpisy potrafiły migać między „Gotowa” i „Ready” zależnie od tego, czy użytkownik
 * właśnie był w aplikacji — a to ten sam widget na tym samym pulpicie.
 */
private fun localizedContext(context: Context): Context {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return context
    val locales = context.getSystemService(LocaleManager::class.java)
        ?.getApplicationLocales(context.packageName)
        ?: return context
    // Pusta lista = brak języka per-app → zostaje język systemu.
    if (locales.isEmpty) return context
    val configuration = Configuration(context.resources.configuration)
    configuration.setLocales(locales)
    return context.createConfigurationContext(configuration)
}

@Composable
private fun WidgetContent(
    context: Context,
    appWidgetId: Int?,
    profileId: Long?,
    srv: String?,
    snapshot: WidgetSnapshot?,
    notice: WidgetNotice?,
    compact: Boolean,
    metricsMask: Int,
    title: WidgetTitle,
    tick: Long,
) {
    // Rozmiary liczone z **faktycznej** wielkości widgetu (`SizeMode.Exact` → komórka z pulpitu).
    val size = LocalSize.current
    val style = WidgetStyle.forSize(size)
    val horizontalPadding = style.horizontalPadding

    // Widget bez `profileId` (stary albo jeszcze nieskonfigurowany) nie może pokazywać
    // danych ani używać klucza — wymagany jest jawny wybór profilu.
    val effectiveNotice = if (profileId == null) WidgetNotice.NO_PROFILE else notice
    // Przy „serwerze usuniętym z aplikacji” stare liczby są bez znaczenia — pokazujemy wprost powód.
    // Przy pozostałych powodach (brak klucza, błąd sieci) zostawiamy ostatnie znane dane i tylko ostrzegamy.
    val noticeText: String? = when (effectiveNotice) {
        WidgetNotice.NO_KEY -> context.getString(R.string.widget_notice_no_key)
        WidgetNotice.NO_SERVER -> context.getString(R.string.widget_notice_no_server)
        WidgetNotice.NO_PROFILE -> context.getString(R.string.widget_notice_no_profile)
        WidgetNotice.API_ERROR -> context.getString(R.string.widget_notice_api_error)
        null -> null
    }
    val showReason = snapshot == null || effectiveNotice == WidgetNotice.NO_SERVER ||
        effectiveNotice == WidgetNotice.NO_PROFILE
    val hasData = snapshot != null && effectiveNotice != WidgetNotice.NO_SERVER &&
        effectiveNotice != WidgetNotice.NO_PROFILE

    // Czas z ticka przerysowania (a nie z chwili kompozycji) — tick jest wejściem kompozycji,
    // więc licznik amfetaminy odświeża się co minutę mimo niezmienionej migawki.
    val now = tick.takeIf { it > 0L } ?: System.currentTimeMillis()
    // Co pokazać: wybór użytkownika z konfiguratora (`metricsMask`), w ustalonej kolejności.
    // Storage sam z siebie znika, gdy serwer nie ma dokupionego `/storage`.
    val gauges: List<GaugeSpec> = if (
        snapshot == null || effectiveNotice == WidgetNotice.NO_SERVER ||
        effectiveNotice == WidgetNotice.NO_PROFILE
    ) {
        emptyList()
    } else {
        buildGauges(context, snapshot, WidgetMetric.fromMask(metricsMask), now)
    }
    // Najdłuższy podpis decyduje o tym, jak dużą czcionkę zmieści kolumna.
    val longestLabel = gauges.maxOfOrNull { it.info.length } ?: 10
    // Glance nie ma `FlowRow` — sami dzielimy pierścienie na rzędy (np. 5 → 3 + 2), gdy dzięki
    // temu koła wychodzą większe (wąski albo wysoki widget).
    val plan = WidgetLayout.plan(
        widthDp = (size.width - horizontalPadding * 2).value.coerceAtLeast(120f),
        heightDp = (size.height - style.paddingTop - style.refreshSize - style.headerGap -
            style.paddingBottom).value.coerceAtLeast(20f),
        count = gauges.size,
        columnGapDp = style.columnGap.value,
        rowGapDp = style.rowGap.value,
        labelDp = style.labelReserve.value,
        longestLabelChars = longestLabel,
        minRingDp = style.minRing.value,
        maxRingDp = style.maxRing.value,
        maxLabelSp = style.maxLabelSp,
    )
    val ringSize = plan.ringDp.dp
    val gaugeWidth = plan.columnDp.dp
    val labelSize = plan.labelSp.sp
    // Komunikat „brak danych” też potrzebuje rozmiaru — bierzemy środkową wartość.
    val infoSize = ((WidgetLayout.MIN_LABEL_SP + style.maxLabelSp) / 2f).sp

    Column(
        modifier = GlanceModifier
            .fillMaxSize()
            .background(ColorProvider(MikrusSurface))
            .padding(
                start = horizontalPadding,
                end = horizontalPadding,
                top = style.paddingTop,
                bottom = style.paddingBottom,
            )
            .clickable(
                actionStartActivity(
                    if (WidgetIntentData.shouldOpenConfig(profileId, effectiveNotice)) {
                        widgetConfigIntent(context, appWidgetId)
                    } else {
                        widgetIntent(context, srv, profileId)
                    },
                ),
            ),
        horizontalAlignment = Alignment.CenterHorizontally,
        // Od góry — dzięki temu nagłówek i pierścienie zaczynają się zawsze w tym samym miejscu,
        // niezależnie od tego, jak wysoki jest widget (wcześniej środek „pływał”).
        verticalAlignment = Alignment.Top,
    ) {
        Row(
            modifier = GlanceModifier.fillMaxWidth(),
            // Nazwa, godzina i przycisk ↻ mają wspólny środek w pionie (środek kółka).
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                modifier = GlanceModifier.defaultWeight(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = widgetTitleText(title, srv, snapshot),
                    style = TextStyle(
                        color = ColorProvider(MikrusTextStrong),
                        fontSize = style.nameSize,
                        fontWeight = FontWeight.Bold,
                    ),
                    modifier = GlanceModifier.defaultWeight(),
                    maxLines = 1,
                )
                // Dane są, ale nie są świeże (brak klucza / limit / brak sieci) — ostrzegamy bez
                // ukrywania tego, co już wiemy.
                if (hasData && noticeText != null) {
                    Spacer(GlanceModifier.width(5.dp))
                    Text(
                        text = "\u26A0",
                        style = TextStyle(color = ColorProvider(MikrusWarning), fontSize = style.timeSize),
                        modifier = GlanceModifier.semantics { contentDescription = noticeText },
                    )
                }
                if (hasData && snapshot.hostStatus != ServerStatus.UNKNOWN) {
                    Spacer(GlanceModifier.width(6.dp))
                    Text(
                        text = "\u25CF",
                        style = TextStyle(
                            color = ColorProvider(widgetStatusColor(snapshot.hostStatus)),
                            fontSize = style.timeSize,
                        ),
                        modifier = GlanceModifier.semantics {
                            contentDescription = context.getString(snapshot.hostStatus.labelRes())
                        },
                    )
                    if (!compact) {
                        Spacer(GlanceModifier.width(3.dp))
                        Text(
                            text = context.getString(snapshot.hostStatus.labelRes()),
                            style = TextStyle(
                                color = ColorProvider(widgetStatusColor(snapshot.hostStatus)),
                                fontSize = style.timeSize,
                                fontWeight = FontWeight.Bold,
                            ),
                            maxLines = 1,
                        )
                    }
                }
                if (hasData) {
                    snapshot.updatedAt.takeIf { it > 0 }?.let { updatedAt ->
                        Spacer(GlanceModifier.width(6.dp))
                        Text(
                            text = timeShort(updatedAt),
                            style = TextStyle(color = ColorProvider(MikrusMuted), fontSize = style.timeSize),
                            maxLines = 1,
                        )
                    }
                }
            }
            Spacer(GlanceModifier.width(if (compact) 6.dp else 10.dp))
            Box(
                modifier = GlanceModifier
                    .size(style.refreshSize)
                    .cornerRadius(style.refreshSize / 2)
                    .background(ColorProvider(MikrusOrangeBright.copy(alpha = 0.20f)))
                    .semantics {
                        contentDescription = context.getString(R.string.widget_refresh)
                    }
                    .clickable(actionRunCallback<WidgetRefreshCallback>()),
                contentAlignment = Alignment.Center,
            ) {
                Image(
                    provider = ImageProvider(WidgetGaugeRenderer.refreshIcon()),
                    contentDescription = null,
                    modifier = GlanceModifier.size(style.refreshIconSize),
                )
            }
        }

        Spacer(GlanceModifier.height(style.headerGap))

        if (showReason || gauges.isEmpty()) {
            // Zamiast pustki — konkret: brak klucza / serwer usunięty / trwa pobieranie.
            // Osobny przypadek: dane są, ale wybrane pierścienie nic nie dają (np. zaznaczony
            // tylko „Storage”, a serwer go nie dokupił) — wtedy podpowiadamy, co zmienić.
            Text(
                text = noticeText
                    ?: if (gauges.isEmpty()) {
                        context.getString(R.string.widget_no_gauges)
                    } else {
                        context.getString(R.string.widget_loading)
                    },
                style = TextStyle(color = ColorProvider(MikrusMuted), fontSize = infoSize),
                maxLines = 2,
            )
        } else {
            var gaugeIndex = 0
            plan.rows.forEachIndexed { rowIndex, countInRow ->
                if (rowIndex > 0) Spacer(GlanceModifier.height(style.rowGap))
                Row(
                    modifier = GlanceModifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    repeat(countInRow) { columnIndex ->
                        if (columnIndex > 0) Spacer(GlanceModifier.width(style.columnGap))
                        val spec = gauges[gaugeIndex++]
                        Gauge(
                            spec = spec,
                            width = gaugeWidth,
                            ringSize = ringSize,
                            labelSize = labelSize,
                            showLabel = plan.showLabels,
                            clickAction = if (spec.action) {
                                actionRunCallback<WidgetAmfetaminaCallback>()
                            } else {
                                null
                            },
                        )
                    }
                }
            }
        }
    }
}

/**
 * Podpis przycisku amfetaminy. Gdy aktywna/cooldown pokazujemy czas w **minutach**
 * (np. „28 min”, „360 min”); stan niesie kolor pierścienia.
 */
private fun ServerStatus.labelRes(): Int = when (this) {
    ServerStatus.OK -> R.string.status_ok
    ServerStatus.ALERT -> R.string.status_alert
    ServerStatus.CRITICAL -> R.string.status_critical
    ServerStatus.MAINTENANCE -> R.string.status_maintenance
    ServerStatus.UNKNOWN -> R.string.status_unknown
}

private fun widgetStatusColor(status: ServerStatus): Color = when (status) {
    ServerStatus.OK -> MikrusGreen
    ServerStatus.ALERT -> MikrusWarning
    ServerStatus.CRITICAL -> MikrusDanger
    ServerStatus.MAINTENANCE -> MikrusInfo
    ServerStatus.UNKNOWN -> MikrusMuted
}

private fun amfetaminaLabel(
    context: android.content.Context,
    state: dev.kkucharski.mikrusmanager.domain.model.WidgetAmfetaminaState,
    remainingSec: Int?,
): String {
    val minutes = remainingSec?.coerceAtLeast(0)?.let { (it + 59) / 60 }
    return when (state) {
        dev.kkucharski.mikrusmanager.domain.model.WidgetAmfetaminaState.READY ->
            context.getString(dev.kkucharski.mikrusmanager.R.string.amf_state_ready)
        dev.kkucharski.mikrusmanager.domain.model.WidgetAmfetaminaState.ACTIVE ->
            minutes?.let { "$it min" } ?: context.getString(dev.kkucharski.mikrusmanager.R.string.amf_state_active)
        dev.kkucharski.mikrusmanager.domain.model.WidgetAmfetaminaState.COOLDOWN ->
            minutes?.let { "$it min" } ?: context.getString(dev.kkucharski.mikrusmanager.R.string.amf_state_cooldown)
    }
}

/**
 * Jeden pierścień do narysowania: tytuł (dla czytnika ekranu), podpis pod kołem i bitmapa.
 * [action] = pierścień amfetaminy (klikalny, aktywuje turbo).
 */
private data class GaugeSpec(
    val title: String,
    val info: String,
    val bitmap: Bitmap,
    val action: Boolean = false,
)

/** Tytuł pierścienia w zasobach — używany też w konfiguratorze widgetu (checkboxy). */
internal fun WidgetMetric.titleRes(): Int = when (this) {
    WidgetMetric.RAM -> R.string.widget_ram
    WidgetMetric.DISK -> R.string.widget_disk
    WidgetMetric.STORAGE -> R.string.widget_storage
    WidgetMetric.LOAD -> R.string.widget_load
    WidgetMetric.AMFETAMINA -> R.string.widget_amfetamina
}

/**
 * Buduje listę pierścieni w ustalonej kolejności, tylko te wybrane przez użytkownika.
 * Storage znika, gdy serwer nie ma dokupionego `/storage` — pusty, wiecznie zerowy pierścień
 * tylko myli.
 */
private fun buildGauges(
    context: Context,
    snapshot: WidgetSnapshot,
    metrics: List<WidgetMetric>,
    now: Long,
): List<GaugeSpec> {
    // Licznik liczony **lokalnie** z absolutnych znaczników — tick co minutę przerysowuje widget.
    val amfDisplay = snapshot.amfetaminaDisplay(now)
    val amfPending = snapshot.amfetaminaPending &&
        amfDisplay.state == WidgetAmfetaminaState.READY
    val amfUiState = if (amfPending) WidgetAmfetaminaState.COOLDOWN else amfDisplay.state
    val amfTotal = amfDisplay.totalSec
    val amfRemaining = amfDisplay.remainingSec
    val amfFraction = if (!amfPending && amfRemaining != null && amfTotal != null && amfTotal > 0) {
        amfRemaining.toFloat() / amfTotal
    } else {
        null
    }
    val amfLabel = if (amfPending) {
        context.getString(R.string.amf_state_pending)
    } else {
        amfetaminaLabel(context, amfUiState, amfRemaining)
    }

    return metrics.mapNotNull { metric ->
        when (metric) {
            WidgetMetric.RAM -> GaugeSpec(
                context.getString(WidgetMetric.RAM.titleRes()),
                WidgetGaugeRenderer.ramInfo(snapshot.ramUsedMb, snapshot.ramTotalMb),
                WidgetGaugeRenderer.ram(snapshot.ramPercent, amfUiState),
            )
            WidgetMetric.DISK -> GaugeSpec(
                context.getString(WidgetMetric.DISK.titleRes()),
                WidgetGaugeRenderer.diskInfo(snapshot.diskUsedGb, snapshot.diskTotalGb),
                WidgetGaugeRenderer.disk(snapshot.diskPercent),
            )
            WidgetMetric.STORAGE -> if (snapshot.storageTotalGb == null) {
                null
            } else {
                GaugeSpec(
                    context.getString(WidgetMetric.STORAGE.titleRes()),
                    WidgetGaugeRenderer.storageInfo(snapshot.storageUsedGb, snapshot.storageTotalGb),
                    WidgetGaugeRenderer.storage(snapshot.storagePercent),
                )
            }
            WidgetMetric.LOAD -> GaugeSpec(
                context.getString(WidgetMetric.LOAD.titleRes()),
                WidgetGaugeRenderer.cpuInfo(snapshot.load1, snapshot.load5, snapshot.load15),
                WidgetGaugeRenderer.cpu(snapshot.load1, snapshot.load5, snapshot.load15),
            )
            WidgetMetric.AMFETAMINA -> GaugeSpec(
                context.getString(WidgetMetric.AMFETAMINA.titleRes()),
                amfLabel,
                WidgetGaugeRenderer.amfetaminaButton(amfUiState, amfFraction),
                action = true,
            )
        }
    }
}

@Composable
private fun Gauge(
    spec: GaugeSpec,
    width: androidx.compose.ui.unit.Dp,
    ringSize: androidx.compose.ui.unit.Dp,
    labelSize: androidx.compose.ui.unit.TextUnit,
    showLabel: Boolean,
    clickAction: Action? = null,
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = GlanceModifier.width(width),
    ) {
        val imageModifier = GlanceModifier.size(ringSize).let { base ->
            if (clickAction != null) base.clickable(clickAction) else base
        }
        Image(
            provider = ImageProvider(spec.bitmap),
            contentDescription = spec.title,
            modifier = imageModifier,
        )
        if (showLabel) {
            Spacer(GlanceModifier.height(2.dp))
            Text(
                text = spec.info,
                style = TextStyle(color = ColorProvider(MikrusMuted), fontSize = labelSize),
                maxLines = 1,
            )
        }
    }
}

private fun timeShort(epochMs: Long): String =
    dev.kkucharski.mikrusmanager.util.TimeFormats.hourMinute(epochMs)

/** Intent otwierający konfigurator widgetu (np. gdy trzeba wskazać profil ponownie). */
private fun widgetConfigIntent(context: Context, appWidgetId: Int?): Intent =
    Intent(context, WidgetConfigActivity::class.java).apply {
        if (appWidgetId != null) {
            // `filterEquals` ignoruje extras — bez unikalnego `data` dwa widgety dzieliłyby PendingIntent.
            data = WidgetIntentData.config(appWidgetId).toUri()
            putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId)
        }
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }

/** Intent otwierający aplikację na dashboardzie monitorowanego serwera. */
private fun widgetIntent(context: Context, srv: String?, profileId: Long?): Intent =
    Intent(context, MainActivity::class.java).apply {
        // Osobne namespace dla profilu i starego `srv` — `profileId = 1` i `srv = "1"`
        // nie mogą wskazywać tej samej intencji.
        WidgetIntentData.dashboard(profileId, srv)?.let { data = it.toUri() }
        if (!srv.isNullOrBlank()) putExtra(MainActivity.EXTRA_START_SRV, srv)
        if (profileId != null) putExtra(MainActivity.EXTRA_START_PROFILE_ID, profileId)
    }
