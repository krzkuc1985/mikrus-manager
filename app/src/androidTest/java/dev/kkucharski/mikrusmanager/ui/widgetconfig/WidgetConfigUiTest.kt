package dev.kkucharski.mikrusmanager.ui.widgetconfig

import android.appwidget.AppWidgetManager
import android.content.Intent
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.ComposeTestRule
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import dev.kkucharski.mikrusmanager.MikrusApp
import dev.kkucharski.mikrusmanager.domain.model.ServerProfile
import dev.kkucharski.mikrusmanager.domain.repository.ProfileRepository
import dev.kkucharski.mikrusmanager.ui.UiTags
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Konfigurator widgetu: `server_name` wolno wybrać tylko wtedy, gdy profil ma nazwę.
 * Dla serwera bez nazwy przycisk jest nieaktywny, a wybór zostaje na `server_id`.
 */
@RunWith(AndroidJUnit4::class)
class WidgetConfigUiTest {

    @get:Rule
    val compose: ComposeTestRule = createEmptyComposeRule()

    private lateinit var app: MikrusApp
    private lateinit var repository: ProfileRepository
    private var scenario: ActivityScenario<WidgetConfigActivity>? = null

    private lateinit var named: ServerProfile
    private lateinit var unnamed: ServerProfile

    @Before
    fun setUp() {
        app = ApplicationProvider.getApplicationContext()
        repository = app.container.profileRepository

        runBlocking {
            repository.profiles.first().forEach { repository.removeProfile(it.id) }
            named = repository.addProfile("srvn", "Nazwa testowa", "KEY-NAMED")
            unnamed = repository.addProfile("srvu", "", "KEY-UNNAMED")
            repository.setActive(named.id)

            scenario = ActivityScenario.launch(
                Intent(app, WidgetConfigActivity::class.java)
                    .putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, 4242),
            )
        }
        compose.waitUntil(15_000) {
            compose.onAllNodesWithTag(UiTags.widgetConfigServer(unnamed.id))
                .fetchSemanticsNodes().isNotEmpty()
        }
    }

    @After
    fun tearDown() {
        scenario?.close()
    }

    @Test
    fun serwer_bez_nazwy_blokuje_wybor_server_name() {
        compose.onNodeWithTag(UiTags.widgetConfigServer(unnamed.id)).performClick()

        compose.onNodeWithTag(UiTags.WIDGET_TITLE_SERVER_NAME).assertIsNotEnabled()
        compose.onNodeWithTag(UiTags.WIDGET_TITLE_SERVER_ID).assertIsEnabled()
    }

    @Test
    fun serwer_z_nazwa_pozwala_wybrac_server_name() {
        compose.onNodeWithTag(UiTags.widgetConfigServer(named.id)).performClick()

        compose.onNodeWithTag(UiTags.WIDGET_TITLE_SERVER_NAME).assertIsEnabled()
        compose.onNodeWithTag(UiTags.WIDGET_TITLE_SERVER_ID).assertIsEnabled()
    }
}
