package dev.kkucharski.mikrusmanager

import dev.kkucharski.mikrusmanager.domain.model.AmfetaminaStatus
import dev.kkucharski.mikrusmanager.domain.model.WidgetAmfetaminaState
import dev.kkucharski.mikrusmanager.domain.model.WidgetSnapshot
import dev.kkucharski.mikrusmanager.domain.model.amfetaminaDisplay
import dev.kkucharski.mikrusmanager.domain.model.amfetaminaPhaseEndMs
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * Lokalny licznik amfetaminy: stan i pozostały czas wynikają z absolutnych znaczników,
 * więc widget nie musi pytać API, żeby odjąć minuty.
 */
class AmfetaminaDisplayTest {

    private val now = 1_700_000_000_000L
    private val activeUntil = now + 10 * 60_000L
    private val availableAt = now + 6 * 60 * 60_000L

    private fun snapshot(
        activeUntilMs: Long? = activeUntil,
        availableAtMs: Long? = availableAt,
        state: WidgetAmfetaminaState = WidgetAmfetaminaState.ACTIVE,
        remainingSec: Int? = 600,
    ) = WidgetSnapshot(
        name = "x",
        amfetaminaState = state,
        amfetaminaRemainingSec = remainingSec,
        amfetaminaTotalSec = 6 * 3600,
        amfetaminaCooldownTotalSec = 6 * 3600,
        amfetaminaActiveUntilMs = activeUntilMs,
        amfetaminaAvailableAtMs = availableAtMs,
    )

    @Test
    fun `aktywna - licznik z activeUntil`() {
        val display = snapshot().amfetaminaDisplay(now)
        assertEquals(WidgetAmfetaminaState.ACTIVE, display.state)
        assertEquals(600, display.remainingSec)
        assertEquals((AmfetaminaStatus.ACTIVE_DURATION_MS / 1000L).toInt(), display.totalSec)
    }

    @Test
    fun `po koncu aktywnosci przechodzi w cooldown bez API`() {
        val display = snapshot().amfetaminaDisplay(activeUntil + 1_000L)
        assertEquals(WidgetAmfetaminaState.COOLDOWN, display.state)
        assertEquals(((availableAt - activeUntil - 1_000L) / 1000L).toInt(), display.remainingSec)
        assertEquals(6 * 3600, display.totalSec)
    }

    @Test
    fun `po cooldownie jest gotowa`() {
        val display = snapshot().amfetaminaDisplay(availableAt + 1_000L)
        assertEquals(WidgetAmfetaminaState.READY, display.state)
        assertNull(display.remainingSec)
        assertNull(display.totalSec)
    }

    @Test
    fun `stara migawka bez znacznikow korzysta z zapisanych sekund`() {
        val display = snapshot(activeUntilMs = null, availableAtMs = null).amfetaminaDisplay(now)
        assertEquals(WidgetAmfetaminaState.ACTIVE, display.state)
        assertEquals(600, display.remainingSec)
    }

    @Test
    fun `brak availableAt - cooldown liczony z dlugosci cooldownu`() {
        val snapshot = snapshot(availableAtMs = null)
        val fallbackEnd = activeUntil - AmfetaminaStatus.ACTIVE_DURATION_MS + 6 * 60 * 60_000L
        val display = snapshot.amfetaminaDisplay(activeUntil + 1_000L)
        assertEquals(WidgetAmfetaminaState.COOLDOWN, display.state)
        assertEquals(((fallbackEnd - activeUntil - 1_000L) / 1000L).toInt(), display.remainingSec)
        assertEquals(6 * 3600, display.totalSec)
    }

    @Test
    fun `phaseEnd prowadzi przez active i cooldown`() {
        val snapshot = snapshot(availableAtMs = null)
        assertEquals(activeUntil, snapshot.amfetaminaPhaseEndMs(now))
        val fallbackEnd = activeUntil - AmfetaminaStatus.ACTIVE_DURATION_MS + 6 * 60 * 60_000L
        assertEquals(fallbackEnd, snapshot.amfetaminaPhaseEndMs(activeUntil + 1_000L))
        assertNull(snapshot.amfetaminaPhaseEndMs(fallbackEnd + 1_000L))
    }
}
