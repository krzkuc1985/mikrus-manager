package dev.kkucharski.mikrusmanager.ui.servers

import androidx.compose.ui.text.style.TextAlign
import org.junit.Assert.assertEquals
import org.junit.Test

/** Komunikat pustej listy ma być wyjustowany, a nie wyśrodkowany. */
class ServersEmptyStateTest {

    @Test
    fun `pusty komunikat jest wyjustowany`() {
        assertEquals(TextAlign.Justify, serversEmptyTextAlign)
        assertEquals(false, serversEmptyTextAlign == TextAlign.Center)
    }
}
