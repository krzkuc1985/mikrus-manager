package dev.kkucharski.mikrusmanager.data.repository

import dev.kkucharski.mikrusmanager.domain.model.ServerStatus
import dev.kkucharski.mikrusmanager.domain.model.StatusItem
import dev.kkucharski.mikrusmanager.domain.model.StatusSnapshot
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ServerStatusTest {

    @Test
    fun `mapuje kody statusu z API`() {
        assertEquals(ServerStatus.OK, ServerStatus.fromApi(0))
        assertEquals(ServerStatus.ALERT, ServerStatus.fromApi(1))
        assertEquals(ServerStatus.CRITICAL, ServerStatus.fromApi(2))
        assertEquals(ServerStatus.MAINTENANCE, ServerStatus.fromApi(4))
        assertEquals(ServerStatus.UNKNOWN, ServerStatus.fromApi(99))
        assertEquals(ServerStatus.UNKNOWN, ServerStatus.fromApi(null))
    }

    @Test
    fun `rozpoznaje host tylko z mikrusowego redirectu`() {
        assertEquals("srv43", StatusRepository.hostFromLocation("https://srv43.mikr.us/"))
        assertEquals("pro01", StatusRepository.hostFromLocation("https://pro01.mikr.us/"))
        assertNull(StatusRepository.hostFromLocation("https://evil.example.com/"))
        assertNull(StatusRepository.hostFromLocation(null))
        assertNull(StatusRepository.hostFromLocation("https://srv43.mikr.us.evil.com/"))
    }

    @Test
    fun `snapshot mapuje nazwy bez wielkosci liter i oznacza problem`() {
        val snapshot = StatusSnapshot(
            items = listOf(
                StatusItem("srv43", "server", 1),
                StatusItem("Cytrus", "service", 0),
            ),
        )
        assertEquals(ServerStatus.ALERT, snapshot.byName["srv43"]?.status)
        assertEquals(ServerStatus.OK, snapshot.byName["cytrus"]?.status)
        assertTrue(snapshot.byName["srv43"]!!.status.isProblem)
        assertFalse(snapshot.byName["cytrus"]!!.status.isProblem)
    }
}
