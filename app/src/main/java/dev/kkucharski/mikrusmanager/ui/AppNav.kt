package dev.kkucharski.mikrusmanager.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.NavigationDrawerItem
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import kotlinx.coroutines.launch
import dev.kkucharski.mikrusmanager.R
import dev.kkucharski.mikrusmanager.ui.addserver.AddServerScreen
import dev.kkucharski.mikrusmanager.ui.components.RecyclingMenuIcon
import dev.kkucharski.mikrusmanager.ui.components.ServersMenuIcon
import dev.kkucharski.mikrusmanager.ui.components.SettingsMenuIcon
import dev.kkucharski.mikrusmanager.ui.dashboard.DashboardScreen
import dev.kkucharski.mikrusmanager.ui.privacy.PrivacyScreen
import dev.kkucharski.mikrusmanager.ui.servers.ServersScreen
import dev.kkucharski.mikrusmanager.ui.settings.SettingsScreen
import dev.kkucharski.mikrusmanager.ui.start.StartScreen
import dev.kkucharski.mikrusmanager.ui.theme.MikrusOrange
import dev.kkucharski.mikrusmanager.ui.theme.MikrusSurface

object Routes {
    const val SERVERS = "servers"
    const val ADD_SERVER = "add_server"
    const val DASHBOARD = "dashboard"
    const val RECYCLING = "recycling"
    const val SETTINGS = "settings"
    const val PRIVACY = "privacy"
}

@Composable
fun AppScaffold(
    startOnDashboard: Boolean = false,
    startRoute: String? = null,
    startSrv: String? = null,
    startProfileId: Long? = null,
    startSrvEvent: Int = 0,
) {
    val container = rememberAppContainer()
    val navController = rememberNavController()
    val drawerState = rememberDrawerState(DrawerValue.Closed)
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route
    val openMenu: () -> Unit = { scope.launch { drawerState.open() } }

    val profiles by container.profileRepository.profiles.collectAsStateWithLifecycle(initialValue = null)
    val activeProfile by container.profileRepository.activeProfile.collectAsStateWithLifecycle(initialValue = null)

    // Deep-link z widgetu (`start_srv` + `start_profile_id`): profil wskazanego serwera ustawia
    // efekt poniżej. Dopóki to nie nastąpi, **nie wchodzimy na dashboard** — inaczej dashboard zdążyłby pobrać dane (3 zapytania
    // z limitu API) serwera, który za chwilę przestanie być aktywny, i zrobiłby to dwa razy.
    // Gdy wskazanego serwera nie ma w aplikacji, nie czekamy — pokazujemy to, co jest aktywne.
    val deepLinkProfile = profiles?.let { resolveDeepLinkProfile(it, startSrv, startProfileId) }
    val hasDeepLink = startSrv != null || startProfileId != null
    val waitingForDeepLink = hasDeepLink &&
        (profiles == null || (deepLinkProfile != null && activeProfile?.id != deepLinkProfile.id))

    // Start: ekran serwerów (przycisk „Dodaj serwer” + notatka o wsparciu), gdy nie ma jeszcze żadnego serwera.
    val initialRoute: String? = startRoute
        ?: when {
            waitingForDeepLink -> null
            hasDeepLink -> Routes.DASHBOARD
            startOnDashboard -> Routes.DASHBOARD
            profiles == null -> null
            else -> Routes.SERVERS
        }

    // Start destination ustalamy **raz**. Wcześniej `initialRoute` mógł wrócić do `null`
    // (np. przy deep-linku z widgetu, gdy aktywny profil jeszcze się nie przełączył) i podmieniał
    // cały NavHost na pusty Box — stąd czarny ekran z działającym bocznym menu.
    var navStartRoute by rememberSaveable { mutableStateOf<String?>(null) }
    LaunchedEffect(initialRoute) {
        if (navStartRoute == null && initialRoute != null) {
            navStartRoute = initialRoute
        }
    }

    // Graf nawigacji jest gotowy dopiero po pierwszym ustawieniu NavHost. Osobny stan
    // pozwala efektowi deep-linku poczekać, ale nie uruchamiać go ponownie przy każdej
    // zmianie ekranu (np. po wejściu w Ustawienia).
    var navGraphReady by remember { mutableStateOf(false) }
    LaunchedEffect(backStackEntry) {
        if (!navGraphReady && backStackEntry?.destination != null) {
            navGraphReady = true
        }
    }

    // Każde kliknięcie widgetu ma osobny `startSrvEvent`. Zapisujemy obsłużone zdarzenie,
    // żeby obrót ekranu / rekompozycja nie przenosiły użytkownika z powrotem na dashboard.
    var handledDeepLinkEvent by rememberSaveable { mutableStateOf(-1) }

    // Klik w widget: ustaw dany serwer jako aktywny (gdy profile się wczytają).
    LaunchedEffect(
        startSrvEvent,
        startSrv,
        startProfileId,
        profiles,
        navStartRoute,
        navGraphReady,
    ) {
        val list = profiles ?: return@LaunchedEffect
        if (startSrv == null && startProfileId == null) return@LaunchedEffect
        if (startSrvEvent == handledDeepLinkEvent) return@LaunchedEffect
        val profile = resolveDeepLinkProfile(list, startSrv, startProfileId) ?: return@LaunchedEffect
        container.profileRepository.setActive(profile.id)
        // Przy zimnym starcie z widgetu NavHost może jeszcze nie mieć ustawionego grafu.
        // Bez tej osłony `navigate()` rzuca IllegalArgumentException i system pokazuje
        // „Aplikacja została zamknięta z powodu błędu”.
        if (!navGraphReady || navController.currentDestination == null) return@LaunchedEffect
        // Kolejne kliknięcie w widget (aplikacja już działa): przejdź na dashboard wskazanego
        // serwera. Bez tego zostawał dashboard poprzedniego VPS.
        if (navStartRoute != null &&
            navController.currentDestination?.route != Routes.DASHBOARD
        ) {
            navController.navigate(Routes.DASHBOARD) {
                popUpTo(Routes.SERVERS) { inclusive = false }
                launchSingleTop = true
            }
        }
        handledDeepLinkEvent = startSrvEvent
    }

    fun navigateTo(route: String) {
        scope.launch {
            // Najpierw domykamy drawer (bez animacji), potem zmieniamy ekran. Wcześniej nawigacja
            // i zamykanie szuflady szły równolegle — przy wolnym klatkowaniu zostawała czarna
            // warstwa/scrim, a treść pojawiała się dopiero po ponownym otwarciu menu.
            drawerState.snapTo(DrawerValue.Closed)
            if (navController.currentDestination?.route == route) return@launch
            navController.navigate(route) {
                // Zostawiamy SERVERS jako kotwicę stosu. Wcześniejsze `inclusive = true` usuwało
                // również ekran serwerów i przy deep-linku z widgetu zostawiało pusty stos.
                popUpTo(Routes.SERVERS) { inclusive = false }
                launchSingleTop = true
            }
        }
    }

    ModalNavigationDrawer(
        drawerState = drawerState,
        drawerContent = {
            ModalDrawerSheet(
                modifier = Modifier.width(280.dp),
                drawerContainerColor = MikrusSurface,
            ) {
                Column(
                    Modifier
                        .statusBarsPadding()
                        .padding(horizontal = 20.dp, vertical = 16.dp),
                ) {
                    Text(
                        text = stringResource(R.string.app_name),
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }
                NavigationDrawerItem(
                    label = { Text(stringResource(R.string.nav_servers)) },
                    icon = { ServersMenuIcon() },
                    selected = currentRoute == Routes.SERVERS,
                    onClick = { navigateTo(Routes.SERVERS) },
                    modifier = Modifier.padding(horizontal = 12.dp),
                )
                NavigationDrawerItem(
                    label = { Text(stringResource(R.string.nav_recycling)) },
                    icon = { RecyclingMenuIcon() },
                    selected = currentRoute == Routes.RECYCLING,
                    onClick = { navigateTo(Routes.RECYCLING) },
                    modifier = Modifier.padding(horizontal = 12.dp),
                )
                NavigationDrawerItem(
                    label = { Text(stringResource(R.string.nav_settings)) },
                    icon = { SettingsMenuIcon() },
                    selected = currentRoute == Routes.SETTINGS,
                    onClick = { navigateTo(Routes.SETTINGS) },
                    modifier = Modifier.padding(horizontal = 12.dp),
                )
                Spacer(Modifier.weight(1f))
                Column(Modifier.padding(20.dp)) {
                    val footerStyle = MaterialTheme.typography.bodyMedium.copy(lineHeight = 18.sp)
                    Text(
                        text = stringResource(R.string.nav_disclaimer_title),
                        style = footerStyle,
                        fontWeight = FontWeight.Medium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.height(4.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = stringResource(R.string.nav_disclaimer_prefix),
                            style = footerStyle,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Row(
                            modifier = Modifier
                                .clickable { openUrl(context, AppLinks.REFERRAL) }
                                .padding(horizontal = 4.dp, vertical = 2.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = "mikr.us",
                                style = footerStyle,
                                color = MikrusOrange,
                                fontWeight = FontWeight.SemiBold,
                            )
                            Spacer(Modifier.width(4.dp))
                            Text(
                                text = "\u2197",
                                style = footerStyle,
                                color = MikrusOrange,
                            )
                        }
                    }
                }
            }
        },
    ) {
        val start = navStartRoute
        if (start == null) {
            Box(
                Modifier
                    .fillMaxSize()
                    .background(MaterialTheme.colorScheme.background),
                contentAlignment = Alignment.Center,
            ) {
                CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
            }
        } else {
            NavHost(navController = navController, startDestination = start) {
                composable(Routes.SERVERS) {
                    ServersScreen(
                        onAddServer = { navController.navigate(Routes.ADD_SERVER) },
                        onOpenDashboard = { navController.navigate(Routes.DASHBOARD) },
                        onMenu = openMenu,
                    )
                }
                composable(Routes.ADD_SERVER) {
                    AddServerScreen(
                        onBack = { navController.popBackStack() },
                        onDone = {
                            navController.navigate(Routes.SERVERS) {
                                popUpTo(Routes.SERVERS) { inclusive = true }
                                launchSingleTop = true
                            }
                        },
                    )
                }
                composable(Routes.DASHBOARD) {
                    DashboardScreen(
                        onMenu = openMenu,
                        onLeaveWithoutKey = {
                            navController.navigate(Routes.SERVERS) {
                                popUpTo(Routes.SERVERS) { inclusive = false }
                                launchSingleTop = true
                            }
                        },
                    )
                }
                composable(Routes.RECYCLING) {
                    StartScreen(onMenu = openMenu)
                }
                composable(Routes.SETTINGS) {
                    SettingsScreen(
                        onMenu = openMenu,
                        onPrivacy = { navController.navigate(Routes.PRIVACY) },
                    )
                }
                composable(Routes.PRIVACY) {
                    PrivacyScreen(onBack = { navController.popBackStack() })
                }
            }
        }
    }
}
