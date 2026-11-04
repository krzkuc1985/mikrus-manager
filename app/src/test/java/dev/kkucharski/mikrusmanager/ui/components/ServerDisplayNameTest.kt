package dev.kkucharski.mikrusmanager.ui.components

import dev.kkucharski.mikrusmanager.domain.model.ServerInfo
import dev.kkucharski.mikrusmanager.domain.model.ServerProfile
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * Wspólna logika nagłówka serwera (lista + dashboard): główna linia to `server_id`,
 * a druga linia to nazwa z API — tylko gdy różni się od identyfikatora.
 */
class ServerDisplayNameTest {

    @Test
    fun `alias z importu wygrywa z nazwa z info`() {
        val profile = ServerProfile(1, "srv1", "Moj serwer")
        val info = ServerInfo("srv1", serverName = "Z panelu")

        assertEquals("Moj serwer", serverDisplayName(profile, info))
        assertEquals("Moj serwer", serverSubtitle(profile, "srv1", info))
    }

    @Test
    fun `pusty alias korzysta z nazwy z info`() {
        val profile = ServerProfile(2, "srv2", "   ")

        assertEquals("Z panelu", serverDisplayName(profile, ServerInfo("srv2", serverName = "Z panelu")))
        assertEquals("Z panelu", serverSubtitle(profile, "srv2", ServerInfo("srv2", serverName = "Z panelu")))
    }

    @Test
    fun `brak profilu i brak info daje brak drugiej linii`() {
        assertNull(serverDisplayName(null, null))
        assertNull(serverSubtitle(null, "srv3", null))
    }

    @Test
    fun `brak profilu ale info z nazwa daje druga linie`() {
        // Dashboard może mieć chwilowo `profile == null`, a `/info` już wczytane.
        assertEquals("Z panelu", serverDisplayName(null, ServerInfo("srv4", serverName = "Z panelu")))
        assertEquals("Z panelu", serverSubtitle(null, "srv4", ServerInfo("srv4", serverName = "Z panelu")))
    }

    @Test
    fun `nazwa rowna server_id nie jest powielana`() {
        val profile = ServerProfile(5, "srv5", "srv5")

        assertEquals("srv5", serverDisplayName(profile, null))
        assertNull(serverSubtitle(profile, "srv5", null))
    }

    @Test
    fun `nazwa rozna od server_id trafia do drugiej linii`() {
        val profile = ServerProfile(6, "srv6", "TestVPS")

        assertEquals("TestVPS", serverSubtitle(profile, "srv6", null))
    }
}
