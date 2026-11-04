package dev.kkucharski.mikrusmanager.data.repository

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * Wykrywanie hosta VPS na podstawie redirectu `http://<srv>.mikrus.xyz/`.
 * Mapowanie musi przyjmować tylko własne domeny `*.mikr.us` — inaczej obcy redirect
 * mógłby podmienić status serwera.
 */
class StatusHostDetectionTest {

    @Test
    fun `wyciaga hosta z poprawnego adresu`() {
        assertEquals("srv43", StatusRepository.hostFromLocation("https://srv43.mikr.us/"))
        assertEquals("srv43", StatusRepository.hostFromLocation("http://srv43.mikr.us"))
    }

    @Test
    fun `ignoruje sciezke port i query`() {
        assertEquals(
            "srv43",
            StatusRepository.hostFromLocation("https://srv43.mikr.us:8443/panel?x=1#frag"),
        )
    }

    @Test
    fun `normalizuje wielkosc liter`() {
        assertEquals("srv43", StatusRepository.hostFromLocation("https://SRV43.MIKR.US/"))
    }

    @Test
    fun `przyjmuje myslnik w nazwie hosta`() {
        assertEquals("srv-43", StatusRepository.hostFromLocation("https://srv-43.mikr.us/"))
    }

    @Test
    fun `odrzuca obce domeny`() {
        assertNull(StatusRepository.hostFromLocation("https://example.com/"))
        assertNull(StatusRepository.hostFromLocation("https://mikr.us/"))
    }

    @Test
    fun `odrzuca domene podszywajaca sie pod mikr us`() {
        assertNull(StatusRepository.hostFromLocation("https://srv43.mikr.us.evil.com/"))
        assertNull(StatusRepository.hostFromLocation("https://srv43.mikr.us@evil.com/"))
    }

    @Test
    fun `odrzuca brak adresu i nieparsowalny tekst`() {
        assertNull(StatusRepository.hostFromLocation(null))
        assertNull(StatusRepository.hostFromLocation(""))
        assertNull(StatusRepository.hostFromLocation("to nie jest adres"))
    }
}
