package dev.kkucharski.mikrusmanager

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import dev.kkucharski.mikrusmanager.data.parser.RecyclingParser

class RecyclingParserTest {

    @Test
    fun `empty response yields no servers`() {
        assertEquals(0, RecyclingParser.parse("").size)
    }

    @Test
    fun `message about empty base yields no servers`() {
        assertEquals(0, RecyclingParser.parse("Baza jest aktualnie pusta").size)
        assertEquals(0, RecyclingParser.parse("Wygląda na to, że aktualnie nie ma żadnego serwera").size)
    }

    @Test
    fun `parses real recykling line with dni and status`() {
        val server = RecyclingParser.parse("karol136;3.5;4096M/40G;dni=100;status=wolny").first()
        assertEquals("karol136", server.id)
        assertEquals("3.5", server.version)
        assertEquals("4096M", server.ram)
        assertEquals("40G", server.disk)
        assertEquals("100", server.daysLeft)
        assertEquals("wolny", server.status)
        assertEquals("karol136 \u00b7 3.5 \u00b7 4096 MB / 40 GB \u00b7 100 dni \u00b7 wolny", server.summary)
    }

    @Test
    fun `parses whitespace separated line with parameters`() {
        val server = RecyclingParser.parse("adam123 3.0 2048MB / 25GB 364").first()
        assertEquals("adam123", server.id)
        assertEquals("3.0", server.version)
        assertEquals("2048MB", server.ram)
        assertEquals("25GB", server.disk)
        assertEquals("364", server.daysLeft)
        assertEquals("adam123 \u00b7 3.0 \u00b7 2048 MB / 25 GB \u00b7 364 dni", server.summary)
    }

    @Test
    fun `parses delimiter separated line`() {
        val server = RecyclingParser.parse("konrad197;2.1;1024MB / 10GB;94").first()
        assertEquals("konrad197", server.id)
        assertEquals("2.1", server.version)
        assertEquals("1024MB", server.ram)
        assertEquals("10GB", server.disk)
        assertEquals("94", server.daysLeft)
    }

    @Test
    fun `handles multiple lines`() {
        val text = "karol136;3.5;4096M/40G;dni=100;status=wolny\nkonrad197;2.1;1024MB/10GB;dni=94;status=wolny"
        val servers = RecyclingParser.parse(text)
        assertEquals(2, servers.size)
        assertEquals("karol136", servers[0].id)
        assertEquals("konrad197", servers[1].id)
        assertEquals("100", servers[0].daysLeft)
    }

    @Test
    fun `line without days still parses`() {
        val server = RecyclingParser.parse("frog01 1.0 256MB / 3GB").first()
        assertEquals("frog01", server.id)
        assertNull(server.daysLeft)
    }
}
