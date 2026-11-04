package dev.kkucharski.mikrusmanager

import dev.kkucharski.mikrusmanager.domain.model.ServerDataSnapshot
import dev.kkucharski.mikrusmanager.domain.model.ServerInfo
import dev.kkucharski.mikrusmanager.domain.model.ServerStats
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Wspólna baza `/info` + `/stats`: dane są „świeże” przez 60 s (tyle samo co cache API),
 * a etykieta „Aktualizacja” bierze najstarszy znacznik z dwóch odczytów.
 */
class ServerDataSnapshotTest {

    private val now = 1_700_000_000_000L

    @Test
    fun `dane sa swieze do 60 s`() {
        val snapshot = ServerDataSnapshot(
            info = ServerInfo(serverId = "x"),
            stats = ServerStats(),
            infoAt = now,
            statsAt = now,
        )
        assertTrue(snapshot.isInfoFresh(now + 59_000))
        assertTrue(snapshot.isStatsFresh(now + 59_000))
        assertFalse(snapshot.isInfoFresh(now + 61_000))
    }

    @Test
    fun `brak danych nie jest swiezy`() {
        val snapshot = ServerDataSnapshot(infoAt = now, statsAt = now)
        assertFalse(snapshot.isInfoFresh(now))
        assertFalse(snapshot.isStatsFresh(now))
    }

    @Test
    fun `dataAt to najstarszy znacznik`() {
        val snapshot = ServerDataSnapshot(infoAt = now, statsAt = now + 10_000)
        assertEquals(now, snapshot.dataAt!!)
    }
}
