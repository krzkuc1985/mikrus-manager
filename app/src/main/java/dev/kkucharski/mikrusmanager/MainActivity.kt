package dev.kkucharski.mikrusmanager

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.ContextCompat
import androidx.lifecycle.lifecycleScope
import java.io.File
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import org.json.JSONObject
import dev.kkucharski.mikrusmanager.notifications.Notifications
import dev.kkucharski.mikrusmanager.ui.AppScaffold
import dev.kkucharski.mikrusmanager.ui.theme.MikrusTheme
import dev.kkucharski.mikrusmanager.widget.WidgetRefreshWork

class MainActivity : ComponentActivity() {

    private val notificationPermission =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { }

    /** Serwer wskazany przez klik w widget — zmienia się też przy `onNewIntent`. */
    private var deepLinkSrv by mutableStateOf<String?>(null)

    /** Profil wskazany przez widget (nowe widgety); `null` dla starych widgetów z samym `srv`. */
    private var deepLinkProfileId by mutableStateOf<Long?>(null)

    /** Licznik zdarzeń deep-linku: ten sam widget kliknięty ponownie też ma przełączyć ekran. */
    private var deepLinkEvent by mutableIntStateOf(0)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val seeded = seedProfileFromFileIfPresent()
        val startScreen = if (BuildConfig.DEBUG) intent?.getStringExtra(EXTRA_START_SCREEN) else null
        deepLinkSrv = intent?.getStringExtra(EXTRA_START_SRV)?.takeIf { it.isNotBlank() }
        deepLinkProfileId = intent?.profileIdExtra()
        Notifications.ensureChannels(this)
        maybeRequestNotificationPermission()
        enableEdgeToEdge()
        setContent {
            MikrusTheme {
                AppScaffold(
                    startOnDashboard = seeded,
                    startRoute = startScreen,
                    startSrv = deepLinkSrv,
                    startProfileId = deepLinkProfileId,
                    startSrvEvent = deepLinkEvent,
                )
            }
        }
    }

    /**
     * Kolejne kliknięcie w widget (także innego serwera) trafia tutaj, bo aktywność działa w trybie
     * `singleTop`. Bez tego nowy intent był ignorowany i dashboard zostawał na poprzednim VPS.
     */
    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        val srv = intent.getStringExtra(EXTRA_START_SRV)?.takeIf { it.isNotBlank() }
        val profileId = intent.profileIdExtra()
        if (srv != null || profileId != null) {
            deepLinkSrv = srv
            deepLinkProfileId = profileId
            deepLinkEvent++
        }
    }

    private fun Intent.profileIdExtra(): Long? =
        getLongExtra(EXTRA_START_PROFILE_ID, 0L).takeIf { it > 0L }

    override fun onStop() {
        super.onStop()
        // Odśwież widgety przy wyjściu z aplikacji — z małym opóźnieniem, żeby nie zabrać limitu API
        // dashboardowi, gdy użytkownik szybko wróci do aplikacji. `force = false`: widget odświeży
        // się tylko, gdy minął jego interwał (15/30 min) — nie marnujemy zapytań do API.
        WidgetRefreshWork.runOnce(this, delaySeconds = 10, force = false)
    }

    private fun maybeRequestNotificationPermission() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) ==
                PackageManager.PERMISSION_GRANTED
            if (!granted) notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    /**
     * Wsparcie developerskie (tylko debug): jeśli istnieje
     * `files/seed.json` z polami { "srv": "...", "key": "...", "alias": "..." },
     * dodaje profil i otwiera dashboard. Umożliwia testy bez klawiatury emulatora.
     */
    private fun seedProfileFromFileIfPresent(): Boolean {
        if (!BuildConfig.DEBUG) return false
        return runCatching {
            val file = File(filesDir, SEED_FILE)
            if (!file.exists()) return false
            val json = JSONObject(file.readText())
            val srv = json.optString("srv").trim()
            val key = json.optString("key").trim()
            val alias = json.optString("alias").ifBlank { "Demo" }
            if (srv.isBlank() || key.isBlank()) return false

            val profiles = (application as MikrusApp).container.profileRepository
            lifecycleScope.launch {
                val existing = profiles.profiles.first().firstOrNull { it.srv == srv }
                if (existing != null) profiles.setActive(existing.id) else profiles.addProfile(srv, alias, key)
                file.delete()
            }
            true
        }.getOrDefault(false)
    }

    companion object {
        const val EXTRA_START_SCREEN = "start_screen"

        /** Nazwa serwera (srv), którego dashboard ma się otworzyć — np. z kliknięcia w widget. */
        const val EXTRA_START_SRV = "start_srv"

        /** Id profilu z widgetu — rozstrzyga duplikaty `srv` (nowe widgety). */
        const val EXTRA_START_PROFILE_ID = "start_profile_id"

        private const val SEED_FILE = "seed.json"
    }
}
