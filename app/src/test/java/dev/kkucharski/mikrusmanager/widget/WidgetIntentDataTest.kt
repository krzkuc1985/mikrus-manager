package dev.kkucharski.mikrusmanager.widget

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * `PendingIntent` porównuje intencje przez `filterEquals()`, które ignoruje extras.
 * Tożsamość musi więc wynikać z `data` — z osobnym namespace dla profilu i `srv`.
 */
class WidgetIntentDataTest {

    @Test
    fun `profileId i srv o tej samej wartosci nie koliduja`() {
        val byProfile = WidgetIntentData.dashboard(profileId = 1L, srv = "1")
        val bySrv = WidgetIntentData.dashboard(profileId = null, srv = "1")

        assertNotEquals(byProfile, bySrv)
        assertTrue(byProfile!!.contains("/dashboard/profile/1"))
        assertTrue(bySrv!!.contains("/dashboard/srv/1"))
    }

    @Test
    fun `rozne profile maja rozne dane intencji`() {
        val first = WidgetIntentData.dashboard(1L, "srv1")
        val second = WidgetIntentData.dashboard(2L, "srv1")

        assertNotEquals(first, second)
    }

    @Test
    fun `rozne stare widgety z tym samym srv maja ta sama intencje`() {
        // To jest oczekiwane: stary widget nie ma profileId, więc jego tożsamość to srv.
        val first = WidgetIntentData.dashboard(null, "srv1")
        val second = WidgetIntentData.dashboard(null, "srv1")

        assertEquals(first, second)
    }

    @Test
    fun `konfiguratory roznych widgetow nie koliduja`() {
        assertNotEquals(WidgetIntentData.config(1), WidgetIntentData.config(2))
        assertEquals("mikrusmanager://widget-config/7", WidgetIntentData.config(7))
    }

    @Test
    fun `dashboard i konfigurator maja osobne namespace`() {
        val dashboard = WidgetIntentData.dashboard(1L, "1")
        val config = WidgetIntentData.config(1)

        assertNotEquals(dashboard, config)
    }

    @Test
    fun `srv ze znakami specjalnymi jest kodowany`() {
        val data = WidgetIntentData.dashboard(null, "srv/1 x")

        assertTrue(data!!.contains("srv%2F1%20x"))
    }

    @Test
    fun `brak profilu i srv nie tworzy danych intencji`() {
        assertEquals(null, WidgetIntentData.dashboard(null, null))
        assertEquals(null, WidgetIntentData.dashboard(null, "  "))
    }

    @Test
    fun `legacy widget bez profileId zawsze otwiera konfigurator`() {
        assertTrue(WidgetIntentData.shouldOpenConfig(profileId = null, notice = null))
        assertTrue(WidgetIntentData.shouldOpenConfig(profileId = null, notice = WidgetNotice.API_ERROR))
    }

    @Test
    fun `powiazany widget otwiera dashboard a nie konfigurator`() {
        assertFalse(WidgetIntentData.shouldOpenConfig(profileId = 1L, notice = null))
        assertFalse(WidgetIntentData.shouldOpenConfig(profileId = 1L, notice = WidgetNotice.NO_KEY))
    }

    @Test
    fun `stany wymagajace rekonfiguracji otwieraja konfigurator`() {
        assertTrue(WidgetIntentData.shouldOpenConfig(1L, WidgetNotice.NO_PROFILE))
        assertTrue(WidgetIntentData.shouldOpenConfig(1L, WidgetNotice.NO_SERVER))
    }
}
