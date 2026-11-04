package dev.kkucharski.mikrusmanager.ui.widgetconfig

import dev.kkucharski.mikrusmanager.domain.model.ServerProfile
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * Lista w konfiguratorze widgetu: `server_id` jest głównym tekstem, `server_name`
 * trafia w nawias. Dzięki temu wybór serwera wygląda tak samo jak w aplikacji.
 */
class WidgetServerLabelTest {

    @Test
    fun `server_id z nazwa w nawiasie`() {
        val profile = ServerProfile(1, "srv25", "Moj serwer")

        assertEquals("srv25 (Moj serwer)", widgetServerLabel(profile, duplicateSrv = false))
    }

    @Test
    fun `brak nazwy zostawia samo server_id`() {
        val profile = ServerProfile(2, "srv25")

        assertEquals("srv25", widgetServerLabel(profile, duplicateSrv = false))
        assertEquals(
            "srv25",
            widgetServerLabel(ServerProfile(3, "srv25", "   "), duplicateSrv = false),
        )
    }

    @Test
    fun `nazwa rowna server_id nie jest powielana`() {
        val profile = ServerProfile(4, "srv25", "srv25")

        assertEquals("srv25", widgetServerLabel(profile, duplicateSrv = false))
    }

    @Test
    fun `duplikat srv dostaje identyfikator profilu`() {
        val profile = ServerProfile(7, "srv25", "Moj serwer")

        assertEquals("srv25 (Moj serwer) · #7", widgetServerLabel(profile, duplicateSrv = true))
    }
}
