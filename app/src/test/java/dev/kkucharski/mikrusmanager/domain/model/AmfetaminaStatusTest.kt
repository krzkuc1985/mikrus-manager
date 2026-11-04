package dev.kkucharski.mikrusmanager.domain.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Lokalne przeliczanie stanu amfetaminy na bieżącą chwilę. Dashboard i widget odświeżają
 * licznik bez API, więc `at()` musi poprawnie przechodzić ACTIVE → COOLDOWN → READY.
 */
class AmfetaminaStatusTest {

    private val now = 1_700_000_000_000L
    private val activeUntil = now + 10 * 60_000L
    private val nextAvailable = now + 6 * 60 * 60_000L

    private fun status(
        isActive: Boolean = true,
        canActivate: Boolean = false,
        activeUntilMs: Long? = activeUntil,
        nextAvailableMs: Long? = nextAvailable,
    ) = AmfetaminaStatus(
        isActive = isActive,
        canActivate = canActivate,
        activeUntilEpochMs = activeUntilMs,
        nextAvailableEpochMs = nextAvailableMs,
    )

    @Test
    fun `aktywna przed koncem nie wymaga kopii`() {
        val current = status()
        assertSame(current, current.at(now))
    }

    @Test
    fun `po koncu aktywnosci przechodzi w cooldown`() {
        val after = status().at(activeUntil + 1)
        assertFalse(after.isActive)
        assertFalse(after.canActivate)
    }

    @Test
    fun `po cooldownie mozna aktywowac ponownie`() {
        val after = status().at(nextAvailable + 1)
        assertFalse(after.isActive)
        assertTrue(after.canActivate)
    }

    @Test
    fun `brak znacznika konca zachowuje wczesniejsze flagi`() {
        val current = status(activeUntilMs = null, nextAvailableMs = null)
        val after = current.at(now)
        assertSame(current, after)
        assertTrue(after.isActive)
        assertFalse(after.canActivate)
    }

    @Test
    fun `brak konca aktywnosci ale znany cooldown konczy sie lokalnie`() {
        val current = status(activeUntilMs = null)
        assertFalse(current.at(nextAvailable - 1).canActivate)
        assertTrue(current.at(nextAvailable + 1).canActivate)
    }

    @Test
    fun `nieaktywna bez znacznikow nie odblokowuje sie sama`() {
        val current = status(
            isActive = false,
            canActivate = false,
            activeUntilMs = null,
            nextAvailableMs = null,
        )
        assertSame(current, current.at(now))
    }

    @Test
    fun `stan aktywny z przeszlym cooldownem dalej jest aktywny`() {
        val after = status(nextAvailableMs = now - 1).at(now)
        assertTrue(after.isActive)
        assertFalse(after.canActivate)
        assertEquals(activeUntil, after.activeUntilEpochMs)
    }
}
