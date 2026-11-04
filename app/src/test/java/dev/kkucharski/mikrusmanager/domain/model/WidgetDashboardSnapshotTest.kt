package dev.kkucharski.mikrusmanager.domain.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Migawka widgetu budowana z danych dashboardu. Dashboard i widget dzielą tę samą bazę
 * `/info` + `/stats`, więc mapowanie musi dać identyczne wartości bez sięgania do sieci.
 */
class WidgetDashboardSnapshotTest {

    private val now = 1_700_000_000_000L
    private val gib = 1024L * 1024L * 1024L

    private val stats = ServerStats(
        ram = RamUsage(totalMb = 1280, usedMb = 742, availableMb = 537),
        disk = DiskUsage(totalBytes = 15 * gib, usedBytes = 5 * gib, mount = "/"),
        disks = listOf(
            DiskUsage(totalBytes = 15 * gib, usedBytes = 5 * gib, mount = "/"),
            DiskUsage(totalBytes = 123 * gib, usedBytes = 2 * gib, mount = "/storage"),
        ),
        uptime = UptimeInfo(raw = "", load1 = 12.5, load5 = 10.0, load15 = 8.5),
    )

    @Test
    fun `mapuje zasoby i czas aktualizacji`() {
        val snapshot = widgetSnapshotFromDashboard(
            fallbackName = "alias",
            info = ServerInfo(
                serverId = "srv1",
                serverName = "Moj serwer",
                ramMb = 1280,
                isPro = true,
            ),
            stats = stats,
            amfetamina = AmfetaminaStatus(),
            hostStatus = ServerStatus.OK,
            hostName = "srv43",
            updatedAt = now - 30_000L,
            now = now,
        )

        assertEquals("Moj serwer", snapshot.name)
        assertEquals(57, snapshot.ramPercent)
        assertEquals(742L, snapshot.ramUsedMb)
        assertEquals(1280L, snapshot.ramTotalMb)
        assertEquals(33, snapshot.diskPercent)
        assertEquals(1, snapshot.storagePercent)
        assertEquals(12.5, snapshot.load1!!, 0.001)
        assertEquals(ServerStatus.OK, snapshot.hostStatus)
        assertEquals("srv43", snapshot.hostName)
        assertEquals(now - 30_000L, snapshot.updatedAt)
        assertTrue(snapshot.isPro!!)
    }

    @Test
    fun `bez info korzysta z aliasu a bez nazwy z srv`() {
        val noName = widgetSnapshotFromDashboard(
            fallbackName = "srv1",
            info = ServerInfo(serverId = "srv1", serverName = "  "),
            stats = stats,
            amfetamina = AmfetaminaStatus(),
            now = now,
        )
        assertEquals("srv1", noName.name)

        val alias = widgetSnapshotFromDashboard(
            fallbackName = "alias",
            info = null,
            stats = null,
            amfetamina = AmfetaminaStatus(),
            now = now,
        )
        assertEquals("alias", alias.name)
        assertNull(alias.ramPercent)
        assertNull(alias.diskPercent)
    }

    @Test
    fun `aktywna amfetamina ma licznik i projekcje RAM`() {
        val snapshot = widgetSnapshotFromDashboard(
            fallbackName = "srv1",
            info = ServerInfo(serverId = "srv1", ramMb = 1280),
            stats = stats,
            amfetamina = AmfetaminaStatus(
                isActive = true,
                canActivate = false,
                activeUntilEpochMs = now + 10 * 60_000L,
                nextAvailableEpochMs = now + 6 * 60 * 60_000L,
                cooldownHours = 6,
            ),
            now = now,
        )

        assertEquals(WidgetAmfetaminaState.ACTIVE, snapshot.amfetaminaState)
        assertEquals(600, snapshot.amfetaminaRemainingSec)
        assertEquals(30 * 60, snapshot.amfetaminaTotalSec)
        assertEquals(6 * 3600, snapshot.amfetaminaCooldownTotalSec)
        assertEquals(now + 10 * 60_000L, snapshot.amfetaminaActiveUntilMs)
        assertEquals(now + 6 * 60 * 60_000L, snapshot.amfetaminaAvailableAtMs)
        // /stats jeszcze nie widzi bonusu — widget pokazuje 1280 + 512 MB.
        assertEquals(1792L, snapshot.ramTotalMb)
    }

    @Test
    fun `cooldown ma licznik do ponownej aktywacji`() {
        val snapshot = widgetSnapshotFromDashboard(
            fallbackName = "srv1",
            info = ServerInfo(serverId = "srv1"),
            stats = stats,
            amfetamina = AmfetaminaStatus(
                isActive = false,
                canActivate = false,
                activeUntilEpochMs = now - 60_000L,
                nextAvailableEpochMs = now + 60 * 60_000L,
                cooldownHours = 4,
            ),
            now = now,
        )

        assertEquals(WidgetAmfetaminaState.COOLDOWN, snapshot.amfetaminaState)
        assertEquals(3600, snapshot.amfetaminaRemainingSec)
        assertEquals(4 * 3600, snapshot.amfetaminaTotalSec)
    }

    @Test
    fun `gotowa amfetamina nie ma licznika`() {
        val snapshot = widgetSnapshotFromDashboard(
            fallbackName = "srv1",
            info = ServerInfo(serverId = "srv1"),
            stats = stats,
            amfetamina = AmfetaminaStatus(isActive = false, canActivate = true),
            now = now,
        )

        assertEquals(WidgetAmfetaminaState.READY, snapshot.amfetaminaState)
        assertNull(snapshot.amfetaminaRemainingSec)
        assertNull(snapshot.amfetaminaTotalSec)
    }

    @Test
    fun `aktywacja w toku jest przenoszona do widgetu`() {
        val snapshot = widgetSnapshotFromDashboard(
            fallbackName = "srv1",
            info = ServerInfo(serverId = "srv1"),
            stats = stats,
            amfetamina = AmfetaminaStatus(
                isActive = true,
                canActivate = false,
                activeUntilEpochMs = now + 10 * 60_000L,
                activating = true,
            ),
            now = now,
        )

        assertTrue(snapshot.amfetaminaPending)
    }
}
