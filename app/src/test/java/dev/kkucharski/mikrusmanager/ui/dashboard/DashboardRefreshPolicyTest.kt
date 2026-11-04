package dev.kkucharski.mikrusmanager.ui.dashboard

import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * Pull-to-refresh: w trybie manualnym liczy się tylko cooldown ręczny, a w automatycznym
 * nie wolno wyprzedzić zaplanowanego odświeżenia. Reguła musi być wspólna dla zegara i gestu.
 */
class DashboardRefreshPolicyTest {

    @Test
    fun `manualny bez cooldownu pozwala odswiezyc od razu`() {
        assertEquals(
            0,
            pullRefreshRemainingSec(
                autoRefreshEnabled = false,
                manualReadyInSec = null,
                secondsUntilAutoRefresh = 40,
            ),
        )
    }

    @Test
    fun `manualny respektuje cooldown reczny`() {
        assertEquals(
            40,
            pullRefreshRemainingSec(
                autoRefreshEnabled = false,
                manualReadyInSec = 40,
                secondsUntilAutoRefresh = null,
            ),
        )
    }

    @Test
    fun `automatyczny bierze pozniejszy z dwoch terminow`() {
        assertEquals(
            40,
            pullRefreshRemainingSec(
                autoRefreshEnabled = true,
                manualReadyInSec = 10,
                secondsUntilAutoRefresh = 40,
            ),
        )
        assertEquals(
            40,
            pullRefreshRemainingSec(
                autoRefreshEnabled = true,
                manualReadyInSec = 40,
                secondsUntilAutoRefresh = 10,
            ),
        )
    }

    @Test
    fun `automatyczny bez zaplanowanego terminu korzysta z cooldownu`() {
        assertEquals(
            7,
            pullRefreshRemainingSec(
                autoRefreshEnabled = true,
                manualReadyInSec = 7,
                secondsUntilAutoRefresh = null,
            ),
        )
    }

    @Test
    fun `brak wartosci oznacza gotowosc`() {
        assertEquals(
            0,
            pullRefreshRemainingSec(
                autoRefreshEnabled = true,
                manualReadyInSec = null,
                secondsUntilAutoRefresh = null,
            ),
        )
    }
}
