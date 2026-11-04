package dev.kkucharski.mikrusmanager

import dev.kkucharski.mikrusmanager.domain.model.AmfetaminaOptimistic
import dev.kkucharski.mikrusmanager.domain.model.AmfetaminaStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Po HTTP 200 z `/amfetamina` uznajemy, że działa — panel potwierdza asynchronicznie (do 3 min).
 * Test pilnuje okna [AmfetaminaOptimistic.CONFIRM_WINDOW_MS] i czasu życia stanu.
 */
class AmfetaminaOptimisticTest {

    private val start = 1_700_000_000_000L

    @Test
    fun `status is active right after start`() {
        val status = AmfetaminaOptimistic.status(start, AmfetaminaStatus.COOLDOWN_MS, start + 1_000)!!
        assertTrue(status.isActive)
        assertFalse(status.canActivate)
        assertEquals(start + AmfetaminaStatus.ACTIVE_DURATION_MS, status.activeUntilEpochMs)
        assertEquals(start + AmfetaminaStatus.COOLDOWN_MS, status.nextAvailableEpochMs)
    }

    @Test
    fun `status disappears after 30 minutes`() {
        assertNull(
            AmfetaminaOptimistic.status(
                start,
                AmfetaminaStatus.COOLDOWN_MS,
                start + AmfetaminaStatus.ACTIVE_DURATION_MS,
            ),
        )
    }

    @Test
    fun `confirm window covers async panel activation`() {
        assertTrue(AmfetaminaOptimistic.withinConfirmWindow(start, start + 3 * 60_000))
        assertFalse(AmfetaminaOptimistic.withinConfirmWindow(start, start + 4 * 60_000))
    }

    @Test
    fun `pro cooldown produces 4 hour cooldown`() {
        val status = AmfetaminaOptimistic.status(start, AmfetaminaStatus.PRO_COOLDOWN_MS, start)!!
        assertEquals(4, status.cooldownHours)
        assertEquals(start + AmfetaminaStatus.PRO_COOLDOWN_MS, status.nextAvailableEpochMs)
    }
}
