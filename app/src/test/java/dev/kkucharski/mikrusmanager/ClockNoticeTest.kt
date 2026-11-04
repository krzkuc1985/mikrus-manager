package dev.kkucharski.mikrusmanager

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import dev.kkucharski.mikrusmanager.ui.dashboard.clockNotice

class ClockNoticeTest {

    // Szablony są w zasobach (values/values-en); tutaj wstawiamy polską wersję,
    // żeby sprawdzić samo podstawianie wartości.
    private val cooldownTemplate =
        "Limit API (5/10 s). Ostatnia aktualizacja: %1\$s. Odświeżenie możliwe za %2\$d s."
    private val nextTemplate =
        "Ostatnia aktualizacja: %1\$s. Następne odświeżenie za %2\$d s. Maksymalna częstotliwość: co %3\$d s."

    @Test
    fun `countdown message contains last update, next refresh and max frequency`() {
        val message = clockNotice(
            remainingSec = 25,
            isCooldown = false,
            refreshIntervalSec = 30,
            lastUpdatedLabel = "10:19:06",
            cooldownTemplate = cooldownTemplate,
            nextTemplate = nextTemplate,
        )
        assertTrue(message.contains("10:19:06"))
        assertTrue(message.contains("25 s"))
        assertTrue(message.contains("co 30 s"))
    }

    @Test
    fun `api limit message mentions cooldown`() {
        val message = clockNotice(
            remainingSec = 4,
            isCooldown = true,
            refreshIntervalSec = 30,
            lastUpdatedLabel = "10:19:06",
            cooldownTemplate = cooldownTemplate,
            nextTemplate = nextTemplate,
        )
        assertEquals(
            "Limit API (5/10 s). Ostatnia aktualizacja: 10:19:06. Odświeżenie możliwe za 4 s.",
            message,
        )
    }
}
