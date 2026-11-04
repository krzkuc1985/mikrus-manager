package dev.kkucharski.mikrusmanager.widget

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import java.util.concurrent.TimeUnit

/** Odświeżenie widgetów: ręczne (akcja „↻”), przy wyjściu z aplikacji albo samo przerenderowanie. */
class WidgetRefreshWorker(
    appContext: Context,
    params: WorkerParameters,
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        if (inputData.getBoolean(KEY_RENDER_ONLY, false)) {
            WidgetUpdater.render(applicationContext)
        } else {
            WidgetUpdater.update(applicationContext, force = inputData.getBoolean(KEY_FORCE, true))
        }
        return Result.success()
    }

    companion object {
        const val KEY_FORCE = "force"
        const val KEY_RENDER_ONLY = "renderOnly"
    }
}

object WidgetRefreshWork {

    private const val FETCH_ONCE = "widget_fetch_once"
    private const val RENDER_ONCE = "widget_render_once"
    private const val RECONCILE_ONCE = "widget_reconcile_once"

    /**
     * [delaySeconds] > 0 opóźnia start — używane przy wyjściu z aplikacji, żeby odświeżenie widgetu
     * nie konkurowało o limit API z ewentualnym ponownym wejściem na dashboard/listę.
     *
     * [force] = true (domyślnie, przycisk ↻ na widgecie) pobiera dane **teraz**, nawet gdy migawka
     * jest jeszcze świeża. Przy wyjściu z aplikacji dajemy `force = false` — widget odświeży się
     * tylko, gdy jego interwał minął, czyli nie zjada limitu API bez powodu.
     */
    fun runOnce(context: Context, delaySeconds: Long = 0, force: Boolean = true) {
        val builder = OneTimeWorkRequestBuilder<WidgetRefreshWorker>()
            .setInputData(workDataOf(WidgetRefreshWorker.KEY_FORCE to force))
        if (delaySeconds > 0) builder.setInitialDelay(delaySeconds, TimeUnit.SECONDS)
        WorkManager.getInstance(context).enqueueUniqueWork(FETCH_ONCE, ExistingWorkPolicy.REPLACE, builder.build())
    }

    /**
     * Korekta po optymistycznej aktywacji amfetaminy. **Osobna nazwa** pracy, żeby
     * `ExistingWorkPolicy.REPLACE` z [runOnce] (np. `MainActivity.onStop`) nie anulowało korekty.
     * Wymusza pobranie danych, więc `/info` rozstrzygnie: potwierdzone ACTIVE albo wycofanie.
     */
    fun runReconcileLater(context: Context, delaySeconds: Long = 240) {
        val request = OneTimeWorkRequestBuilder<WidgetRefreshWorker>()
            .setInputData(workDataOf(WidgetRefreshWorker.KEY_FORCE to true))
            .setInitialDelay(delaySeconds, TimeUnit.SECONDS)
            .build()
        WorkManager.getInstance(context)
            .enqueueUniqueWork(RECONCILE_ONCE, ExistingWorkPolicy.REPLACE, request)
    }

    /**
     * Druga szansa na pokazanie danych: **przerenderowanie bez sieci**. Wołane chwilę po dodaniu
     * widgetu / odświeżeniu po aktualizacji apki, bo pierwsze `GlanceAppWidget.update()` może zostać
     * zignorowane (sesja Glance zamyka się bez kompozycji — patrz `WidgetUpdater.render`).
     */
    fun runRenderLater(context: Context, delaySeconds: Long = 8) {
        val request = OneTimeWorkRequestBuilder<WidgetRefreshWorker>()
            .setInputData(workDataOf(WidgetRefreshWorker.KEY_RENDER_ONLY to true))
            .setInitialDelay(delaySeconds, TimeUnit.SECONDS)
            .build()
        WorkManager.getInstance(context).enqueueUniqueWork(RENDER_ONCE, ExistingWorkPolicy.REPLACE, request)
    }
}
