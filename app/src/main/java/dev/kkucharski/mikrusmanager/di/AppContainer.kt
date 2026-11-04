package dev.kkucharski.mikrusmanager.di

import android.content.Context
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import dev.kkucharski.mikrusmanager.data.local.AmfetaminaStore
import dev.kkucharski.mikrusmanager.data.local.DashboardConfigStore
import dev.kkucharski.mikrusmanager.data.local.DashboardModeStore
import dev.kkucharski.mikrusmanager.data.local.HintStore
import dev.kkucharski.mikrusmanager.data.local.ProfileStore
import dev.kkucharski.mikrusmanager.data.local.RecyclingSeenStore
import dev.kkucharski.mikrusmanager.data.local.SecretStore
import dev.kkucharski.mikrusmanager.data.local.SectionCache
import dev.kkucharski.mikrusmanager.data.local.ServerDataStore
import dev.kkucharski.mikrusmanager.data.local.SettingsStore
import dev.kkucharski.mikrusmanager.data.local.StatusStore
import dev.kkucharski.mikrusmanager.data.remote.NetworkFactory
import dev.kkucharski.mikrusmanager.data.repository.ProfileRepositoryImpl
import dev.kkucharski.mikrusmanager.data.repository.RecyclingRepositoryImpl
import dev.kkucharski.mikrusmanager.data.repository.ServerRepositoryImpl
import dev.kkucharski.mikrusmanager.data.repository.SettingsRepositoryImpl
import dev.kkucharski.mikrusmanager.data.repository.StatusRepository
import dev.kkucharski.mikrusmanager.domain.repository.ProfileRepository
import dev.kkucharski.mikrusmanager.domain.repository.RecyclingRepository
import dev.kkucharski.mikrusmanager.domain.repository.ServerRepository
import dev.kkucharski.mikrusmanager.domain.repository.SettingsRepository
import dev.kkucharski.mikrusmanager.domain.usecase.ActivateAmfetaminaUseCase
import dev.kkucharski.mikrusmanager.domain.usecase.LoadDatabasesUseCase
import dev.kkucharski.mikrusmanager.domain.usecase.LoadInfoUseCase
import dev.kkucharski.mikrusmanager.domain.usecase.LoadLogsUseCase
import dev.kkucharski.mikrusmanager.domain.usecase.LoadStatsUseCase
import dev.kkucharski.mikrusmanager.domain.usecase.RestartServerUseCase
import dev.kkucharski.mikrusmanager.worker.AmfetaminaNotifier
import dev.kkucharski.mikrusmanager.worker.RecyclingWork
import dev.kkucharski.mikrusmanager.worker.StatusWork
import dev.kkucharski.mikrusmanager.widget.WidgetScheduler
import dev.kkucharski.mikrusmanager.widget.WidgetUpdater

/**
 * Ręczny kontener DI (Hilt dopiero po potwierdzeniu zgodności KSP z Kotlinem 2.4.x).
 */
class AppContainer(context: Context) {

    /** Kontekst aplikacji — używany też do tłumaczonych komunikatów w ViewModelach. */
    val appContext = context.applicationContext
    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    private val network = NetworkFactory()
    private val profileStore = ProfileStore(appContext)
    private val secretStore = SecretStore(appContext)
    private val settingsStore = SettingsStore(appContext)

    val profileRepository: ProfileRepository = ProfileRepositoryImpl(profileStore, secretStore)
    val serverDataStore = ServerDataStore(appContext)
    val serverRepository: ServerRepository = ServerRepositoryImpl(network, serverDataStore)
    val settingsRepository: SettingsRepository = SettingsRepositoryImpl(settingsStore)
    val recyclingRepository: RecyclingRepository = RecyclingRepositoryImpl()
    val recyclingSeenStore = RecyclingSeenStore(appContext)
    val dashboardModeStore = DashboardModeStore(appContext)
    val dashboardConfigStore = DashboardConfigStore(appContext)
    val sectionCache = SectionCache(appContext)
    val amfetaminaStore = AmfetaminaStore(appContext)
    val hintStore = HintStore(appContext)
    val amfetaminaNotifier = AmfetaminaNotifier(appContext)
    val statusStore = StatusStore(appContext)
    val statusRepository = StatusRepository(statusStore, StatusRepository.createApi())

    /** Use case’y — logika poza ViewModelami (testowalna, bez Androida). */
    val loadInfo = LoadInfoUseCase(serverRepository)
    val loadStats = LoadStatsUseCase(serverRepository)
    val loadLogs = LoadLogsUseCase(serverRepository)
    val activateAmfetamina = ActivateAmfetaminaUseCase(serverRepository, amfetaminaStore)
    val restartServer = RestartServerUseCase(serverRepository)
    val loadDatabases = LoadDatabasesUseCase(serverRepository)

    init {
        // Harmonogram odświeżania widgetów (interwał per widget, 15 s–15 min).
        // Świeży refresh uruchamiamy przy wyjściu z aplikacji (MainActivity.onStop) — mniej kolizji z API.
        WidgetScheduler.schedule(appContext)

        // Harmonogram sprawdzania recyklingu zgodnie z ustawieniami.
        appScope.launch {
            var lastStatusMonitoring: Boolean? = null
            settingsRepository.settings.collect { settings ->
                if (settings.recyclingNotificationsEnabled) {
                    RecyclingWork.schedule(appContext)
                } else {
                    RecyclingWork.cancel(appContext)
                }
                if (settings.recyclingReminderEnabled && settings.recyclingReminderLeads.isNotEmpty()) {
                    RecyclingWork.scheduleReminders(appContext, settings.recyclingReminderLeads)
                } else {
                    RecyclingWork.cancelReminders(appContext)
                }
                if (settings.statusMonitoringEnabled) {
                    StatusWork.schedule(appContext)
                } else {
                    StatusWork.cancel(appContext)
                }
                // Zmiana widoczności statusu musi od razu przerysować widgety.
                if (lastStatusMonitoring != settings.statusMonitoringEnabled) {
                    lastStatusMonitoring = settings.statusMonitoringEnabled
                    WidgetUpdater.refreshStatuses(appContext)
                }
            }
        }
    }
}
