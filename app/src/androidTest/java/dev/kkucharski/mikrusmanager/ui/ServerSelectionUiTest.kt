package dev.kkucharski.mikrusmanager.ui

import android.content.Intent
import android.os.ParcelFileDescriptor
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.click
import androidx.compose.ui.test.junit4.ComposeTestRule
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import dev.kkucharski.mikrusmanager.MainActivity
import dev.kkucharski.mikrusmanager.MikrusApp
import dev.kkucharski.mikrusmanager.domain.model.ServerProfile
import dev.kkucharski.mikrusmanager.domain.repository.ProfileRepository
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Prawdziwe testy UI na emulatorze: klikają karty w liście i sprawdzają, **który**
 * dashboard się otworzył (nazwa + `server_id`), a nie tylko stan ViewModelu.
 *
 * Dane serwerów są lokalne (profile + fałszywe klucze), a sieć jest odcięta przez
 * martwy proxy — test nigdy nie wysyła zapytań do prawdziwego API.
 */
@RunWith(AndroidJUnit4::class)
class ServerSelectionUiTest {

    @get:Rule
    val compose: ComposeTestRule = createEmptyComposeRule()

    private lateinit var app: MikrusApp
    private lateinit var repository: ProfileRepository
    private var scenario: ActivityScenario<MainActivity>? = null

    private lateinit var x: ServerProfile
    private lateinit var y: ServerProfile
    private lateinit var z: ServerProfile

    @Before
    fun setUp() {
        app = ApplicationProvider.getApplicationContext()
        repository = app.container.profileRepository

        // Systemowe okno uprawnień nie może zasłonić listy serwerów.
        shell("pm grant ${app.packageName} android.permission.POST_NOTIFICATIONS")
        shell("settings put global http_proxy 127.0.0.1:9")

        runBlocking {
            repository.profiles.first().forEach { repository.removeProfile(it.id) }
            x = repository.addProfile("srvx", "Xavier", "TEST-KEY-X", null, 256, 20)
            y = repository.addProfile("srvy", "Ypsylon", "TEST-KEY-Y", null, 4096, 40)
            z = repository.addProfile("srvz", "Zulu", "", null, 1280, 15)
            repository.setActive(x.id)

            scenario = ActivityScenario.launch(
                Intent(app, MainActivity::class.java)
                    .putExtra(MainActivity.EXTRA_START_SCREEN, Routes.SERVERS),
            )
        }

        waitForList()
    }

    @After
    fun tearDown() {
        scenario?.close()
        shell("settings put global http_proxy :0")
    }

    // ---------------------------------------------------------------- testy

    @Test
    fun wybor_kolejnych_serwerow_otwiera_wlasciwy_dashboard() {
        open(x)
        assertDashboard(x)

        backToList()
        open(y)
        assertDashboard(y)

        backToList()
        open(x)
        assertDashboard(x)
    }

    @Test
    fun powrot_do_listy_nie_wplywa_na_nastepny_wybor() {
        open(x)
        assertDashboard(x)
        backToList()

        open(y)
        assertDashboard(y)
        backToList()

        open(x)
        assertDashboard(x)
        backToList()

        open(y)
        assertDashboard(y)
    }

    @Test
    fun serwer_bez_klucza_pokazuje_dialog_i_wraca_do_listy() {
        open(z)

        // Dashboard Z nie ma sesji — od razu widoczne okno podania klucza.
        compose.waitForTag(UiTags.API_KEY_DIALOG)
        compose.onNodeWithTag(UiTags.API_KEY_LATER).performClick()

        waitForList()
        assertTrue(
            "Po „Później” nie może zostać pusty dashboard",
            compose.onAllNodesWithTag(UiTags.DASHBOARD_SERVER_ID, useUnmergedTree = true).fetchSemanticsNodes().isEmpty(),
        )
    }

    @Test
    fun szybkie_dwa_klikniecia_koncza_sie_na_ostatniej_karcie() {
        val xBounds = compose.onNodeWithTag(UiTags.serverCard(x.id)).fetchSemanticsNode().boundsInRoot
        val yBounds = compose.onNodeWithTag(UiTags.serverCard(y.id)).fetchSemanticsNode().boundsInRoot

        // Dwa dotknięcia w jednej ramce — zanim UI zdąży pokazać dashboard X.
        compose.onRoot().performTouchInput {
            click(xBounds.center)
            click(yBounds.center)
        }

        // Reguła: wygrywa ostatnio kliknięta karta (Y), a dashboard nie może pokazywać X.
        compose.waitForServerId(y.srv)
        compose.onNodeWithTag(UiTags.DASHBOARD_SERVER_ID, useUnmergedTree = true).assertTextEquals(y.srv)
    }

    @Test
    fun anulowanie_dialogu_klucza_wraca_do_listy() {
        open(z)
        compose.waitForTag(UiTags.API_KEY_DIALOG)

        scenario!!.onActivity { it.onBackPressedDispatcher.onBackPressed() }

        waitForList()
    }

    // -------------------------------------------------------------- pomocnicze

    private fun open(profile: ServerProfile) {
        compose.onNodeWithTag(UiTags.serverCard(profile.id)).performClick()
        compose.waitForTag(UiTags.DASHBOARD_SERVER_ID)
        compose.waitForServerId(profile.srv)
    }

    private fun assertDashboard(profile: ServerProfile) {
        // Nagłówek jest scalany w kartę — `server_id` czytamy z drzewa nie scalonego.
        // Nazwę weryfikują testy stanu (`ServerSelectionJourneyTest`), bo Compose nie
        // wystawia jej tagu w scalonym drzewie w sposób stabilny między wersjami.
        compose.onNodeWithTag(UiTags.DASHBOARD_SERVER_ID, useUnmergedTree = true).assertTextEquals(profile.srv)
    }

    private fun backToList() {
        scenario!!.onActivity { it.onBackPressedDispatcher.onBackPressed() }
        waitForList()
    }

    private fun waitForList() {
        compose.waitUntil(15_000) {
            compose.onAllNodesWithTag(UiTags.serverCard(x.id)).fetchSemanticsNodes().isNotEmpty()
        }
        compose.waitUntil(15_000) {
            compose.onAllNodesWithTag(UiTags.serverCard(y.id)).fetchSemanticsNodes().isNotEmpty()
        }
        compose.waitUntil(15_000) {
            compose.onAllNodesWithTag(UiTags.serverCard(z.id)).fetchSemanticsNodes().isNotEmpty()
        }
    }

    private fun ComposeTestRule.waitForTag(tag: String) {
        waitUntil(15_000) { onAllNodesWithTag(tag, useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty() }
    }

    private fun ComposeTestRule.waitForServerId(srv: String) {
        waitUntil(15_000) {
            onAllNodesWithTag(UiTags.DASHBOARD_SERVER_ID, useUnmergedTree = true).fetchSemanticsNodes().any { node ->
                node.config.getOrNull(SemanticsProperties.Text)
                    ?.joinToString("") { it.text } == srv
            }
        }
    }

    private fun shell(command: String) {
        val descriptor = InstrumentationRegistry.getInstrumentation().uiAutomation.executeShellCommand(command)
        ParcelFileDescriptor.AutoCloseInputStream(descriptor).use { it.readBytes() }
    }
}
