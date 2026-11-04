package dev.kkucharski.mikrusmanager.notifications

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * Rozwinięcie powiadomienia recyklingu pokazuje RAM i dysk. Źródło podaje rozmiary w różnych
 * wariantach (`4096M`, `40G`, `512 MB`), a użytkownik ma zobaczyć jednolity zapis.
 */
class RecyclingNotificationFormatTest {

    @Test
    fun `skraca zapis bez spacji`() {
        assertEquals("4096 MB", Notifications.formatSize("4096M"))
        assertEquals("40 GB", Notifications.formatSize("40G"))
        assertEquals("1 TB", Notifications.formatSize("1T"))
        assertEquals("2048 KB", Notifications.formatSize("2048K"))
        assertEquals("2048 MB", Notifications.formatSize("2048MB"))
    }

    @Test
    fun `dopuszcza spacje i przycina je`() {
        assertEquals("512 MB", Notifications.formatSize("512 MB"))
        assertEquals("25 GB", Notifications.formatSize("  25GB  "))
    }

    @Test
    fun `zapis z pelnym sufiksem zostaje bez zmian`() {
        assertEquals("4096 MB", Notifications.formatSize("4096 MB"))
        assertEquals("40 GB", Notifications.formatSize("40 GB"))
    }

    @Test
    fun `brak jednostki zostawia sama liczbe`() {
        assertEquals("25", Notifications.formatSize("25"))
    }

    @Test
    fun `tekst bez cyfr zostaje bez zmian`() {
        assertEquals("brak", Notifications.formatSize("brak"))
    }

    @Test
    fun `puste wartosci daja null`() {
        assertNull(Notifications.formatSize(null))
        assertNull(Notifications.formatSize(""))
        assertNull(Notifications.formatSize("   "))
    }
}
