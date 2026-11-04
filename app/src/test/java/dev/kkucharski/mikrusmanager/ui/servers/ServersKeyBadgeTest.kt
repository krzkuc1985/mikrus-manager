package dev.kkucharski.mikrusmanager.ui.servers

import dev.kkucharski.mikrusmanager.domain.model.ServerProfile
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Warunki pokazywania ikony klucza na karcie serwera (logika — bez kompozycji UI).
 *
 * Infrastruktura projektu nie ma testów Compose (JVM-only, bez Robolectric/instrumentacji),
 * więc testujemy czystą decyzję używaną przez kartę: `hasVerifiedApiKey(missingKeyProfileIds(...))`.
 */
class ServersKeyBadgeTest {

    private val profile = ServerProfile(1, "srv1")

    @Test
    fun `profil bez klucza jest oznaczony ikona`() {
        val missing = missingKeyProfileIds(
            loaded = true,
            profiles = listOf(profile),
            keyedIds = emptySet(),
            unknownIds = emptySet(),
        )
        assertEquals(setOf(1L), missing)
        assertFalse(hasVerifiedApiKey(profile, missing))
    }

    @Test
    fun `profil z kluczem nie jest oznaczony`() {
        val missing = missingKeyProfileIds(
            loaded = true,
            profiles = listOf(profile),
            keyedIds = setOf(1L),
            unknownIds = emptySet(),
        )
        assertTrue(missing.isEmpty())
        assertTrue(hasVerifiedApiKey(profile, missing))
    }

    @Test
    fun `frog nie dostaje ikony klucza`() {
        val frog = ServerProfile(3, "f1001")
        assertTrue(hasVerifiedApiKey(frog, missingKeyIds = setOf(3L)))
    }

    @Test
    fun `przed odczytem kluczy nic nie jest oznaczone`() {
        val missing = missingKeyProfileIds(
            loaded = false,
            profiles = listOf(profile),
            keyedIds = emptySet(),
            unknownIds = emptySet(),
        )
        assertTrue(missing.isEmpty())
        assertTrue(hasVerifiedApiKey(profile, missing))
    }

    @Test
    fun `blad odczytu klucza nie udaje braku klucza`() {
        val missing = missingKeyProfileIds(
            loaded = true,
            profiles = listOf(profile),
            keyedIds = emptySet(),
            unknownIds = setOf(1L),
        )
        assertTrue(missing.isEmpty())
        assertTrue(hasVerifiedApiKey(profile, missing))
    }
}
