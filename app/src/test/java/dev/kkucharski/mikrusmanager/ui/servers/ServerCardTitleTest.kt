package dev.kkucharski.mikrusmanager.ui.servers

import dev.kkucharski.mikrusmanager.domain.model.ServerInfo
import dev.kkucharski.mikrusmanager.domain.model.ServerProfile
import dev.kkucharski.mikrusmanager.ui.components.serverDisplayName
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * Główny tekst karty to zawsze `server_id`; nazwa z API (`server_name` / alias) jest osobną linią
 * pod identyfikatorem. Dwa profile wskazujące ten sam `srv` muszą być rozróżnialne.
 */
class ServerCardTitleTest {

    @Test
    fun `unikalny srv nie dostaje sufiksu profilu`() {
        val profile = ServerProfile(7, "srv7", "Moj serwer")
        assertEquals("srv7", serverCardTitle(profile, duplicateSrv = false))
    }

    @Test
    fun `duplikat srv dostaje identyfikator profilu`() {
        val a = ServerProfile(1, "srv7", "Moj serwer")
        val b = ServerProfile(2, "srv7", "Moj serwer")

        assertEquals("srv7 · #1", serverCardTitle(a, duplicateSrv = true))
        assertEquals("srv7 · #2", serverCardTitle(b, duplicateSrv = true))
        assertNotEquals(
            serverCardTitle(a, duplicateSrv = true),
            serverCardTitle(b, duplicateSrv = true),
        )
    }

    @Test
    fun `nazwa z API jest druga linia a nie tytulem`() {
        val withAlias = ServerProfile(3, "srv3", "TestVPS")
        val withInfo = ServerProfile(4, "srv4")
        val info = ServerInfo("srv4", serverName = "Z panelu")

        assertEquals("srv3", serverCardTitle(withAlias, duplicateSrv = false))
        assertEquals("TestVPS", serverDisplayName(withAlias, null))
        assertEquals("srv4", serverCardTitle(withInfo, duplicateSrv = false))
        assertEquals("Z panelu", serverDisplayName(withInfo, info))
    }

    @Test
    fun `brak nazwy daje pusta druga linie`() {
        val profile = ServerProfile(5, "srv5")

        assertNull(serverDisplayName(profile, null))
        assertNull(serverDisplayName(profile, ServerInfo("srv5", serverName = "   ")))
        assertEquals("srv5", serverCardTitle(profile, duplicateSrv = false))
        assertEquals("srv5 · #5", serverCardTitle(profile, duplicateSrv = true))
    }

    @Test
    fun `nazwa 12 znakow jest zwracana w calosci`() {
        val profile = ServerProfile(9, "srv9", "patryk102abc")

        assertEquals("patryk102abc", serverDisplayName(profile, null))
        assertEquals("srv9", serverCardTitle(profile, duplicateSrv = false))
    }
}
