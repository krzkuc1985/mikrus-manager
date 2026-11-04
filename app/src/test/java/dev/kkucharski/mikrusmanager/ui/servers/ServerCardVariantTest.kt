package dev.kkucharski.mikrusmanager.ui.servers

import dev.kkucharski.mikrusmanager.domain.model.ServerInfo
import dev.kkucharski.mikrusmanager.domain.model.ServerProfile
import dev.kkucharski.mikrusmanager.ui.components.serverDisplayName
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Warianty górnej części karty serwera (logika — bez kompozycji UI).
 *
 * Projekt nie ma testów Compose (JVM-only, bez Robolectric/instrumentacji), więc testujemy
 * czyste decyzje używane przez kartę: główny tekst (`serverCardTitle`), nazwę z API
 * (`serverDisplayName`) i obecność ikony klucza (`hasVerifiedApiKey`).
 */
class ServerCardVariantTest {

    @Test
    fun `A - brak nazwy i brak klucza - server_id jako tytul i ikona klucza`() {
        val profile = ServerProfile(1, "srv1")
        val missing = missingKeyProfileIds(true, listOf(profile), emptySet(), emptySet())

        assertNull("Brak nazwy — brak drugiej linii", serverDisplayName(profile, null))
        assertEquals("srv1", serverCardTitle(profile, duplicateSrv = false))
        assertFalse("Bez klucza ikona musi być widoczna", hasVerifiedApiKey(profile, missing))
    }

    @Test
    fun `B - nazwa w drugiej linii pod identyfikatorem, brak klucza`() {
        val profile = ServerProfile(2, "patryk102", "TestVPS")

        assertEquals("patryk102", serverCardTitle(profile, duplicateSrv = false))
        assertEquals("TestVPS", serverDisplayName(profile, null))
        assertFalse(hasVerifiedApiKey(profile, missingKeyIds = setOf(2L)))
    }

    @Test
    fun `B - nazwa pochodzi z info gdy alias jest pusty`() {
        val profile = ServerProfile(3, "srv3")
        val info = ServerInfo("srv3", serverName = "Z panelu")

        assertEquals("srv3", serverCardTitle(profile, duplicateSrv = false))
        assertEquals("Z panelu", serverDisplayName(profile, info))
    }

    @Test
    fun `pusta lub biala nazwa nie tworzy drugiej linii`() {
        val aliasBlank = ServerProfile(4, "srv4", "   ")
        val infoBlank = ServerProfile(5, "srv5")

        assertNull(serverDisplayName(aliasBlank, null))
        assertNull(serverDisplayName(infoBlank, ServerInfo("srv5", serverName = "  ")))
        assertEquals("srv4", serverCardTitle(aliasBlank, duplicateSrv = false))
        assertEquals("srv5", serverCardTitle(infoBlank, duplicateSrv = false))
    }

    @Test
    fun `C - nazwa z przypisanym kluczem nie dostaje ikony`() {
        val profile = ServerProfile(6, "patryk102", "TestVPS")

        assertEquals("TestVPS", serverDisplayName(profile, null))
        assertTrue(hasVerifiedApiKey(profile, missingKeyIds = emptySet()))
    }

    @Test
    fun `D - brak nazwy z przypisanym kluczem nie dostaje ikony`() {
        val profile = ServerProfile(7, "xavier657")

        assertNull(serverDisplayName(profile, null))
        assertTrue(hasVerifiedApiKey(profile, missingKeyIds = emptySet()))
    }

    @Test
    fun `E - nazwa 12 znakow jest pelna w drugiej linii`() {
        val profile = ServerProfile(8, "patryk102", "patryk102abc")

        assertEquals("patryk102abc", serverDisplayName(profile, null))
        assertEquals("patryk102", serverCardTitle(profile, duplicateSrv = false))
    }

    @Test
    fun `Frog nie dostaje ikony klucza mimo braku sekretu`() {
        // `f3742` to serwer Frog — nie ma API, więc nie prosimy o klucz.
        val frog = ServerProfile(9, "f3742")
        val missing = missingKeyProfileIds(true, listOf(frog), emptySet(), emptySet())

        assertNull(serverDisplayName(frog, null))
        assertEquals("f3742", serverCardTitle(frog, duplicateSrv = false))
        assertTrue(hasVerifiedApiKey(frog, missing))
    }
}
