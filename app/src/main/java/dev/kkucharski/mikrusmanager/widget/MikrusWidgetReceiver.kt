package dev.kkucharski.mikrusmanager.widget

import android.content.Context
import android.util.Log
import androidx.glance.GlanceId
import androidx.glance.action.ActionParameters
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.action.ActionCallback
import kotlinx.coroutines.flow.first
import dev.kkucharski.mikrusmanager.MikrusApp
import dev.kkucharski.mikrusmanager.domain.model.AmfetaminaOptimistic
import dev.kkucharski.mikrusmanager.domain.model.WidgetAmfetaminaState
import dev.kkucharski.mikrusmanager.domain.model.amfetaminaDisplay
import dev.kkucharski.mikrusmanager.domain.repository.ApiKeyRead
import dev.kkucharski.mikrusmanager.domain.repository.ProfileRepository
import dev.kkucharski.mikrusmanager.domain.repository.readApiKey
import dev.kkucharski.mikrusmanager.domain.usecase.ActivationResult

class MikrusWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = MikrusWidget()

    override fun onDeleted(context: Context, appWidgetIds: IntArray) {
        val store = WidgetStore(context)
        appWidgetIds.forEach { store.remove(it) }
        WidgetScheduler.schedule(context)
        super.onDeleted(context, appWidgetIds)
    }
}

/** Akcja „odśwież” z widgetu — uruchamia jednorazowe pobranie danych. */
class WidgetRefreshCallback : ActionCallback {
    override suspend fun onAction(
        context: Context,
        glanceId: GlanceId,
        parameters: ActionParameters,
    ) {
        WidgetRefreshWork.runOnce(context)
    }
}

/**
 * Akcja „amfetamina” z widgetu — aktywuje ją, gdy jest **gotowa** (nie aktywna, nie cooldown),
 * potem odświeża widget, żeby pokazać nowy stan.
 */
class WidgetAmfetaminaCallback : ActionCallback {
    override suspend fun onAction(
        context: Context,
        glanceId: GlanceId,
        parameters: ActionParameters,
    ) {
        val app = context.applicationContext as? MikrusApp ?: return
        val appWidgetId = runCatching {
            GlanceAppWidgetManager(context).getAppWidgetId(glanceId)
        }.getOrNull()
        val store = WidgetStore(context)
        val config = appWidgetId?.let { store.getConfig(it) }
        val snapshot = appWidgetId?.let { store.getSnapshot(it) }
        // Stan liczony lokalnie z absolutnych znaczników — po cooldownie widget pokazuje „gotowa”,
        // nawet jeśli `/info` (i zapisany stan) nie zdążyło się jeszcze odświeżyć.
        val localState = snapshot?.amfetaminaDisplay()?.state
        Log.d(
            "MikrusWidget",
            "Amfetamina tap: id=$appWidgetId srv=${config?.srv} stored=${snapshot?.amfetaminaState} local=$localState",
        )

        var activated = false
        if (config != null && snapshot != null && localState == WidgetAmfetaminaState.READY &&
            snapshot.amfetaminaPending.not()
        ) {
            val profiles = app.container.profileRepository.profiles.first()
            val resolution = resolveWidgetProfile(config, profiles)
            val profile = when (resolution) {
                is WidgetProfileResolution.Bound -> resolution.profile
                WidgetProfileResolution.NeedsConfiguration -> {
                    // Stary widget bez profileId — bez klucza i bez operacji na VPS.
                    appWidgetId?.let { store.saveNotice(it, WidgetNotice.NO_PROFILE) }
                    WidgetUpdater.render(context.applicationContext)
                    return
                }
                WidgetProfileResolution.NoProfile -> {
                    appWidgetId?.let { store.saveNotice(it, WidgetNotice.NO_SERVER) }
                    WidgetUpdater.render(context.applicationContext)
                    return
                }
                WidgetProfileResolution.Mismatch -> {
                    // Nie zgadujemy innego profilu po srv i nie wysyłamy żądania API.
                    appWidgetId?.let { store.saveNotice(it, WidgetNotice.NO_PROFILE) }
                    WidgetUpdater.render(context.applicationContext)
                    return
                }
            }
            val key = widgetActionApiKey(app.container.profileRepository, profile.id)
            if (key != null) {
                val isPro = store.getPro(profile.srv) ?: false
                val activation = app.container.activateAmfetamina(profile.srv, isPro, key)
                Log.d("MikrusWidget", "Amfetamina result: $activation")
                if (activation is ActivationResult.Success) {
                    activation.activation.status
                        ?.let { app.container.amfetaminaNotifier.schedule(profile.srv, it) }
                    WidgetUpdater.applyOptimisticActivation(
                        context.applicationContext,
                        profile.id,
                        profile.srv,
                        activation.activation.startMs,
                        activation.activation.cooldownMs,
                    )
                    // Korekta po oknie potwierdzenia: jeśli panel nie przyjął, `/info` to wycofa.
                    WidgetRefreshWork.runReconcileLater(
                        context.applicationContext,
                        delaySeconds = AmfetaminaOptimistic.CONFIRM_WINDOW_MS / 1000L,
                    )
                    activated = true
                }
            } else {
                // Brak klucza **albo** błąd jego odczytu — w obu przypadkach nie ruszamy VPS.
                Log.d("MikrusWidget", "Amfetamina: brak zweryfikowanego klucza dla ${config.srv}")
            }
        }
        if (activated && appWidgetId != null) {
            // Natychmiast pokaż stan „w toku” — bez czekania na sieć.
            WidgetUpdater.renderOne(context.applicationContext, appWidgetId)
        } else {
            WidgetUpdater.update(context.applicationContext, force = true)
        }
    }
}

/**
 * Klucz do akcji widgetu. `null` = **nie wolno wykonać operacji**: brak klucza albo błąd
 * jego odczytu (stan nieznany). Dzięki temu akcja nigdy nie rusza VPS niezweryfikowanym
 * kluczem, a `CancellationException` (anulowanie pracy widgetu) leci dalej.
 */
internal suspend fun widgetActionApiKey(repository: ProfileRepository, profileId: Long): String? =
    (readApiKey(repository, profileId) as? ApiKeyRead.Value)?.key
