package dev.kkucharski.mikrusmanager.widget

import android.annotation.SuppressLint
import android.content.Context
import android.util.Log
import androidx.glance.appwidget.AppWidgetId
import androidx.glance.appwidget.state.updateAppWidgetState
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.first
import dev.kkucharski.mikrusmanager.MikrusApp
import dev.kkucharski.mikrusmanager.domain.model.AmfetaminaOptimistic
import dev.kkucharski.mikrusmanager.domain.model.ApiResult
import dev.kkucharski.mikrusmanager.domain.model.ServerProfile
import dev.kkucharski.mikrusmanager.domain.model.ServerStatus
import dev.kkucharski.mikrusmanager.domain.model.WidgetAmfetaminaState
import dev.kkucharski.mikrusmanager.domain.model.WidgetSnapshot
import dev.kkucharski.mikrusmanager.domain.model.withOptimisticAmfetamina
import dev.kkucharski.mikrusmanager.domain.model.withProjectedRam

/** Wspólna logika odświeżania wszystkich widgetów. */
@SuppressLint("RestrictedApi") // AppWidgetId to publiczny konstruktor Glance; lint zgłasza fałszywy alarm.
object WidgetUpdater {

    private const val TAG = "MikrusWidget"

    suspend fun update(context: Context, force: Boolean) {
        val app = context.applicationContext as? MikrusApp ?: return
        val store = WidgetStore(context)
        val ids = store.allIds()
        if (ids.isEmpty()) {
            Log.i(TAG, "update(force=$force): brak widgetów")
            return
        }

        val profiles = app.container.profileRepository.profiles.first()
        Log.i(TAG, "update(force=$force): widgety=$ids")

        for (id in ids) {
            // Jeden zepsuty widget nie może blokować pozostałych.
            try {
                refreshOne(context, app, store, id, profiles, force)
            } catch (e: CancellationException) {
                // Anulowanie (np. anulowanie zadania przez WorkManager) nie jest „nieudanym widgetem” —
                // po jego połknięciu pętla pobiegłaby dalej i marnowała limit API.
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "refresh widgetu $id nieudany: ${e.message}")
            }
        }

        // Druga szansa na przerenderowanie: `GlanceAppWidget.update()` bywa zgubione (WorkManager
        // podmienia zadanie sesji, a sesja Glance nie otwiera się — `wasOpen=false`). Znacznik stanu
        // podbity wyżej przerysowuje widget od razu, a ten zapasowy przebieg łapie resztę.
        WidgetScheduler.scheduleCountdown(context)
        WidgetRefreshWork.runRenderLater(context, delaySeconds = 20)
    }

    /**
     * Natychmiastowe odświeżenie widgetów **jednego serwera** danymi z dashboardu.
     *
     * Dashboard i widget korzystają z tej samej bazy `/info` + `/stats`, więc nie ma tu żadnego
     * zapytania do API. Bez tego widget czekałby na `onStop` i własny interwał 15/30 min, przez co
     * po ręcznym odświeżeniu dashboardu pokazywał starą godzinę i stare wartości.
     */
    suspend fun updateFromDashboard(
        context: Context,
        profileId: Long,
        srv: String,
        snapshot: WidgetSnapshot,
    ) {
        val store = WidgetStore(context)
        val ids = store.allIds()
        if (ids.isEmpty()) return

        var changed = false
        val now = System.currentTimeMillis()
        for (id in ids) {
            val config = store.getConfig(id) ?: continue
            // Widget musi być związany z tym samym profilem **i** serwerem — inaczej nie
            // nadpisujemy jego migawki danymi innego VPS.
            if (config.profileId != profileId || config.srv != srv) continue

            val current = store.getSnapshot(id)
            // Nie cofamy widgetu do starszych danych, jeśli zdążył pobrać świeższe sam.
            if (current != null && current.updatedAt > snapshot.updatedAt) continue

            snapshot.isPro?.let { store.savePro(srv, it) }
            snapshot.baseRamMb?.let { store.saveBaseRam(srv, it) }
            store.saveNotice(id, null)
            store.saveSnapshot(id, snapshot)
            if (snapshot.amfetaminaPending) {
                store.markAmfetaminaPending(id, now + AmfetaminaOptimistic.CONFIRM_WINDOW_MS)
            } else {
                store.clearAmfetaminaPending(id)
            }
            renderOne(context, id)
            changed = true
        }

        if (changed) {
            WidgetScheduler.scheduleCountdown(context)
            // Druga szansa, gdy Glance zgubi pierwszą kompozycję (jak w `update`).
            WidgetRefreshWork.runRenderLater(context, delaySeconds = 20)
            Log.d(TAG, "dashboard → widget $srv: zaktualizowano")
        }
    }

    /**
     * Przerenderowanie **bez sieci** — czyta zapisany stan i wystawia go do widgetu.
     *
     * Dwie drogi, bo pojedyncza bywa zawodna:
     * 1. `updateAppWidgetState` (znacznik `dataTick`) — przerysowuje widget, gdy sesja Glance żyje,
     * 2. `GlanceAppWidget.update()` — startuje sesję, gdy żadnej nie ma.
     */
    suspend fun render(context: Context) {
        val store = WidgetStore(context)
        val ids = store.allIds()
        if (ids.isEmpty()) return
        Log.d(TAG, "render: widgety=$ids")
        for (id in ids) {
            try {
                renderOne(context, id)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "render widgetu $id nieudany: ${e.message}")
            }
        }
    }

    /**
     * Przerysowanie jednego widgetu dwiema niezależnymi drogami: znacznik stanu (działa, gdy sesja
     * Glance żyje) oraz `update()` (startuje sesję, gdy żadnej nie ma).
     */
    suspend fun renderOne(context: Context, id: Int) {
        bumpState(context, id)
        MikrusWidget().update(context, AppWidgetId(id))
    }

    /**
     * Nakłada najnowszy status hosta na wszystkie widgety i przerysowuje je **bez sieci**.
     * Wywoływane po każdym odczycie `/api/list` przez [dev.kkucharski.mikrusmanager.worker.StatusMonitorWorker].
     */
    suspend fun refreshStatuses(context: Context) {
        val app = context.applicationContext as? MikrusApp ?: return
        val store = WidgetStore(context)
        val ids = store.allIds()
        if (ids.isEmpty()) return
        val statusStore = app.container.statusStore
        val enabled = app.container.settingsRepository.settings.first().statusMonitoringEnabled
        for (id in ids) {
            val config = store.getConfig(id) ?: continue
            val snapshot = store.getSnapshot(id) ?: continue
            val status = if (enabled) statusStore.statusFor(config.srv) else ServerStatus.UNKNOWN
            val host = if (enabled) statusStore.hostFor(config.srv) else null
            if (snapshot.hostStatus != status || snapshot.hostName != host) {
                store.saveSnapshot(id, snapshot.copy(hostStatus = status, hostName = host))
            }
            renderOne(context, id)
        }
    }

    /**
     * Podbija znacznik stanu widgetu w magazynie Glance. To on jest niezawodnym wyzwalaczem
     * przerysowania: kompozycja czyta go przez `currentState(WIDGET_STATE_TICK)`, więc zmiana
     * natychmiast odświeża widget — nawet gdy `GlanceAppWidget.update()` nie przebije się przez
     * harmonogram WorkManagera (sesja Glance żyje, ale nie jest „otwarta”).
     */
    private suspend fun bumpState(context: Context, id: Int) {
        try {
            updateAppWidgetState(context, AppWidgetId(id)) { prefs ->
                prefs[WIDGET_STATE_TICK] = System.currentTimeMillis()
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "stan Glance widgetu $id nie zapisany: ${e.message}")
        }
    }

    private suspend fun refreshOne(
        context: Context,
        app: MikrusApp,
        store: WidgetStore,
        id: Int,
        profiles: List<ServerProfile>,
        force: Boolean,
    ) {
        val config = store.getConfig(id) ?: return
        val current = store.getSnapshot(id)
        val due = force || current == null ||
            (System.currentTimeMillis() - current.updatedAt) >= (config.intervalSeconds * 1000L - 5_000L)
        if (!due) {
            Log.i(TAG, "widget $id: still fresh, skipping auto refresh")
            return
        }

        val resolution = resolveWidgetProfile(config, profiles)
        val profile = when (resolution) {
            is WidgetProfileResolution.Bound -> resolution.profile
            WidgetProfileResolution.NeedsConfiguration -> {
                // Stary widget bez `profileId` — wymagany jawny wybór użytkownika.
                saveNoticeAndRender(context, store, id, WidgetNotice.NO_PROFILE)
                return
            }
            WidgetProfileResolution.NoProfile -> {
                saveNoticeAndRender(context, store, id, WidgetNotice.NO_SERVER)
                return
            }
            WidgetProfileResolution.Mismatch -> {
                // profileId istnieje, ale wskazuje inny srv niż zapisany w widgecie —
                // nie zgadujemy i nie wysyłamy żadnego żądania API.
                saveNoticeAndRender(context, store, id, WidgetNotice.NO_PROFILE)
                return
            }
        }

        val srv = profile.srv
        val key = app.container.profileRepository.getApiKey(profile.id)
        if (key.isNullOrBlank()) {
            // Bez klucza dashboard prosi o niego — widget nie może, więc pokazuje podpowiedź.
            saveNoticeAndRender(context, store, id, WidgetNotice.NO_KEY)
            return
        }

        val name = profile.alias?.takeIf { it.isNotBlank() } ?: srv
        val snapshot = load(context, srv, key, name)
        if (snapshot == null) {
            // Sieć/API (limit, 403, brak internetu) — zostawiamy stare dane i oznaczamy je ⚠.
            saveNoticeAndRender(context, store, id, WidgetNotice.API_ERROR)
            return
        }

        val effective = effectiveWithOptimism(app, store, srv, snapshot)
        store.saveNotice(id, null)
        store.saveSnapshot(id, effective)
        // API potwierdziło aktywację — znacznik „w toku” jest już zbędny.
        if (effective.amfetaminaState == WidgetAmfetaminaState.ACTIVE) {
            store.clearAmfetaminaPending(id)
        }
        Log.d(TAG, "widget $id ($srv): migawka zapisana, przerysowuję")
        renderOne(context, id)
    }

    /**
     * Natychmiast po udanej aktywacji (HTTP 200 z `/amfetamina`): ustawia ACTIVE i projekcję RAM
     * we **wszystkich** widgetach tego serwera i przerysowuje je — **bez sieci**, żeby świeży cache
     * `/info` (do 60 s) nie cofnął świeżo postawionego stanu. Kolejne odświeżenie po oknie
     * potwierdzenia ewentualnie koryguje, jeśli panel nie przyjął aktywacji.
     */
    suspend fun applyOptimisticActivation(
        context: Context,
        profileId: Long,
        srv: String,
        startMs: Long,
        cooldownMs: Long,
    ) {
        val store = WidgetStore(context)
        val ids = store.allIds()
        if (ids.isEmpty()) return
        val now = System.currentTimeMillis()
        for (id in ids) {
            val config = store.getConfig(id) ?: continue
            // Widget musi być związany z tym samym profilem **i** serwerem — inaczej nie
            // nadpisujemy jego migawki danymi innego VPS.
            if (config.profileId != profileId || config.srv != srv) continue
            val snapshot = store.getSnapshot(id) ?: continue
            val updated = snapshot.withOptimisticAmfetamina(
                baseRamMb = snapshot.baseRamMb ?: store.getBaseRam(srv),
                startMs = startMs,
                cooldownMs = cooldownMs,
                now = now,
            )
            store.saveSnapshot(id, updated)
            store.clearAmfetaminaPending(id)
            renderOne(context, id)
        }
        WidgetScheduler.scheduleCountdown(context)
        Log.d(TAG, "optymistyczna aktywacja $srv: widgety zaktualizowane")
    }

    /**
     * Nakłada optymistyczną aktywację na dane z API:
     * - API mówi ACTIVE → potwierdzone, optymizm zbędny,
     * - w oknie potwierdzenia po 200 → pokazujemy ACTIVE mimo `NIE` z `/info`,
     * - po oknie → API koryguje stan.
     * Gdy stan jest ACTIVE, RAM dostaje projekcję +512 MB, dopóki `/stats` nie pokaże nowego totalu.
     */
    private fun effectiveWithOptimism(
        app: MikrusApp,
        store: WidgetStore,
        srv: String,
        snapshot: WidgetSnapshot,
    ): WidgetSnapshot {
        val now = System.currentTimeMillis()
        val amfStore = app.container.amfetaminaStore
        val apiActive = snapshot.amfetaminaState == WidgetAmfetaminaState.ACTIVE
        val start = amfStore.optimisticStartMs(srv)
        val baseRam = snapshot.baseRamMb ?: store.getBaseRam(srv)

        val withState = when {
            apiActive -> {
                amfStore.clearOptimistic(srv)
                snapshot
            }
            start != null && amfStore.isOptimisticFresh(srv, now) ->
                snapshot.withOptimisticAmfetamina(
                    baseRamMb = baseRam,
                    startMs = start,
                    cooldownMs = amfStore.optimisticCooldownMs(srv),
                    now = now,
                )
            else -> {
                if (start != null) amfStore.clearOptimistic(srv)
                snapshot
            }
        }
        return withState.withProjectedRam(baseRam)
    }

    /**
     * Zapisuje powód braku danych i **od razu przerenderowuje widget** — inaczej użytkownik
     * widziałby stary, nieaktualny stan (albo pustkę) i nie wiedziałby, co się stało.
     */
    private suspend fun saveNoticeAndRender(
        context: Context,
        store: WidgetStore,
        id: Int,
        notice: WidgetNotice,
    ) {
        Log.d(TAG, "widget $id: powód braku danych = $notice")
        store.saveNotice(id, notice)
        renderOne(context, id)
    }

    /**
     * Pobiera migawkę serwera: RAM/dysk/obciążenie (load 1/5/15) z `/stats` oraz nazwę, PRO
     * i **stan amfetaminy** z `/info` (`amfetamina_active` / `until` / `available_at`).
     * Bez `/exec` i bez `/logs` — dokładnie 2 zapytania, oba cache'owane przez API 60 s.
     */
    suspend fun load(context: Context, srv: String, key: String, name: String? = null): WidgetSnapshot? {
        val app = context.applicationContext as? MikrusApp ?: return null
        val store = WidgetStore(context)

        val base = (app.container.serverRepository.getWidgetSnapshot(
            srv = srv,
            apiKey = key,
            knownName = name,
            knownPro = store.getPro(srv),
            knownBaseRam = store.getBaseRam(srv),
        ) as? ApiResult.Success)?.data ?: return null

        base.isPro?.let { store.savePro(srv, it) }
        base.baseRamMb?.let { store.saveBaseRam(srv, it) }

        val statusStore = app.container.statusStore
        val statusEnabled = app.container.settingsRepository.settings.first().statusMonitoringEnabled
        return base.copy(
            hostStatus = if (statusEnabled) statusStore.statusFor(srv) else ServerStatus.UNKNOWN,
            hostName = if (statusEnabled) statusStore.hostFor(srv) else null,
        )
    }
}
