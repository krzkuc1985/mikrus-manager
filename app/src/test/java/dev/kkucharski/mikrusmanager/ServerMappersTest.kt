package dev.kkucharski.mikrusmanager

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import dev.kkucharski.mikrusmanager.data.mapper.toDomain
import dev.kkucharski.mikrusmanager.data.remote.dto.ServerInfoDto
import dev.kkucharski.mikrusmanager.data.remote.dto.ServerSummaryDto

class ServerMappersTest {

    @Test
    fun `info maps numeric strings and pro flag`() {
        val dto = ServerInfoDto(
            serverId = "xavier657",
            expires = "2029-01-06 21:33:08",
            paramRam = "1280",
            paramDisk = "15",
            mikrusPro = "nie",
        )
        val domain = dto.toDomain()
        assertEquals("xavier657", domain.serverId)
        assertEquals(1280, domain.ramMb)
        assertEquals(15, domain.diskGb)
        assertFalse(domain.isPro)
    }

    @Test
    fun `info detects pro and tolerates nulls`() {
        val domain = ServerInfoDto(serverId = "srv1", paramRam = null, paramDisk = null, mikrusPro = "tak").toDomain()
        assertNull(domain.ramMb)
        assertNull(domain.diskGb)
        assertTrue(domain.isPro)
    }

    @Test
    fun `summary maps without pro flag`() {
        val domain = ServerSummaryDto(serverId = "f3742", paramRam = "256", paramDisk = "10").toDomain()
        assertEquals(256, domain.ramMb)
        assertEquals(10, domain.diskGb)
        assertFalse(domain.isPro)
    }
}
