package dev.kkucharski.mikrusmanager.widget

import dev.kkucharski.mikrusmanager.domain.model.ServerProfile
import dev.kkucharski.mikrusmanager.domain.model.WidgetSnapshot
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Nagłówek widgetu: wybór `server_id` / `server_name` z konfiguratora.
 * Wybrane źródło ma pierwszeństwo, ale nagłówek nigdy nie może zniknąć.
 */
class WidgetTitleTest {

    private fun snapshot(name: String) = WidgetSnapshot(name = name, updatedAt = 1L)

    @Test
    fun `domyslnie pokazuje server_id`() {
        assertEquals(
            "srv25",
            widgetTitleText(WidgetTitle.SERVER_ID, "srv25", snapshot("Moj serwer")),
        )
    }

    @Test
    fun `wybrana nazwa pokazuje server_name`() {
        assertEquals(
            "Moj serwer",
            widgetTitleText(WidgetTitle.SERVER_NAME, "srv25", snapshot("Moj serwer")),
        )
    }

    @Test
    fun `brak nazwy wraca do server_id`() {
        assertEquals("srv25", widgetTitleText(WidgetTitle.SERVER_NAME, "srv25", snapshot("   ")))
        assertEquals("srv25", widgetTitleText(WidgetTitle.SERVER_NAME, "srv25", null))
    }

    @Test
    fun `brak server_id wraca do nazwy`() {
        assertEquals(
            "Moj serwer",
            widgetTitleText(WidgetTitle.SERVER_ID, null, snapshot("Moj serwer")),
        )
        assertEquals(
            "Moj serwer",
            widgetTitleText(WidgetTitle.SERVER_ID, "  ", snapshot("Moj serwer")),
        )
    }

    @Test
    fun `brak obu zrodel daje bezpieczny naglowek`() {
        assertEquals("Mikrus", widgetTitleText(WidgetTitle.SERVER_ID, null, null))
        assertEquals("Mikrus", widgetTitleText(WidgetTitle.SERVER_NAME, null, null))
        assertEquals("Mikrus", widgetTitleText(WidgetTitle.SERVER_NAME, "", snapshot("")))
    }

    @Test
    fun `wybor server_name jest dostepny tylko gdy profil ma nazwe`() {
        assertTrue(hasWidgetServerName(ServerProfile(1, "srv25", "Moj serwer")))
        assertFalse(hasWidgetServerName(ServerProfile(2, "srv25")))
        assertFalse(hasWidgetServerName(ServerProfile(3, "srv25", "   ")))
        assertFalse(hasWidgetServerName(null))
    }
}
