package dev.kkucharski.mikrusmanager.ui.addserver

import dev.kkucharski.mikrusmanager.domain.model.ServerInfo
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Lista „serwery na koncie” pokazuje tylko `server_id` i parametry, nigdy `server_name`. */
class AddServerAccountRowTest {

    @Test
    fun `wiersz zawiera id i parametry bez nazwy serwera`() {
        val server = ServerInfo(
            serverId = "patryk102",
            serverName = "Bardzo dluga nazwa z panelu",
            ramMb = 4096,
            diskGb = 40,
        )

        val row = accountServerRowText(server)

        assertTrue(row.startsWith("patryk102"))
        assertTrue(row.contains("4096 MB / 40 GB"))
        assertFalse("server_name nie może trafić na listę", row.contains("Bardzo dluga nazwa"))
    }

    @Test
    fun `brak parametrow daje czytelne placeholdery`() {
        assertEquals("srv1  \u00b7  ? MB / ? GB", accountServerRowText(ServerInfo("srv1")))
    }
}
