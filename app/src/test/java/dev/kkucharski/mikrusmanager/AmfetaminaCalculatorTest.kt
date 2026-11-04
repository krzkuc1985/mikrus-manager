package dev.kkucharski.mikrusmanager

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import dev.kkucharski.mikrusmanager.data.parser.AmfetaminaCalculator
import dev.kkucharski.mikrusmanager.domain.model.LogEntry

class AmfetaminaCalculatorTest {

    private val base = AmfetaminaCalculator.parseEpochMs("2026-08-31 10:22:02")!!

    private fun logs(vararg entries: LogEntry) = entries.toList()

    private val amfetaminaLog = LogEntry(
        id = "3567",
        task = "amfetamina",
        whenCreated = "2026-08-31 10:21:30",
        whenDone = "2026-08-31 10:22:02",
        output = "== AMFETAMINA ==\nDorzucilem dodatkowe 512MB RAM",
    )

    @Test
    fun `active within 30 minutes`() {
        val status = AmfetaminaCalculator.status(logs(amfetaminaLog), now = base + 10 * 60_000)
        assertTrue(status.isActive)
        assertFalse(status.canActivate)
        assertTrue(status.activeUntilEpochMs != null)
    }

    @Test
    fun `cooldown after active window but before 6h`() {
        val status = AmfetaminaCalculator.status(logs(amfetaminaLog), now = base + 40 * 60_000)
        assertFalse(status.isActive)
        assertFalse(status.canActivate)
        assertTrue(status.nextAvailableEpochMs != null)
    }

    @Test
    fun `available after 6 hours`() {
        val status = AmfetaminaCalculator.status(logs(amfetaminaLog), now = base + 7 * 60 * 60_000)
        assertFalse(status.isActive)
        assertTrue(status.canActivate)
        assertNull(status.nextAvailableEpochMs)
        assertEquals(6, status.cooldownHours)
    }

    @Test
    fun `pro account shortens cooldown to 4 hours`() {
        val after3h = AmfetaminaCalculator.status(logs(amfetaminaLog), now = base + 3 * 60 * 60_000, isPro = true)
        assertFalse(after3h.isActive)
        assertFalse(after3h.canActivate)
        assertEquals(4, after3h.cooldownHours)

        val after5h = AmfetaminaCalculator.status(logs(amfetaminaLog), now = base + 5 * 60 * 60_000, isPro = true)
        assertTrue(after5h.canActivate)
    }

    @Test
    fun `no amfetamina logs means available`() {
        val status = AmfetaminaCalculator.status(
            logs(LogEntry(id = "1", task = "restart", whenCreated = null, whenDone = null, output = "OK")),
            now = base,
        )
        assertTrue(status.canActivate)
        assertFalse(status.isActive)
    }
}
