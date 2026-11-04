package dev.kkucharski.mikrusmanager.domain.model

import org.junit.Assert.assertEquals
import org.junit.Test

class StatusNotificationPlanTest {

    @Test
    fun `zachowuje kolejnosc z menu i pokazuje maksymalnie trzy nazwy`() {
        val plan = StatusNotificationPlan.of(
            host = "srv25",
            serverNames = listOf("xavier657", "sklep-prod", "test-api", "demo", "staging"),
            from = ServerStatus.OK,
            to = ServerStatus.ALERT,
        )

        assertEquals(listOf("xavier657", "sklep-prod", "test-api"), plan.shownServers)
        assertEquals(2, plan.hiddenCount)
        assertEquals(5, plan.servers.size)
    }

    @Test
    fun `trzy serwery nie sa skracane`() {
        val plan = StatusNotificationPlan.of(
            "srv25",
            listOf("xavier657", "sklep-prod", "test-api"),
            ServerStatus.OK,
            ServerStatus.CRITICAL,
        )

        assertEquals(3, plan.shownServers.size)
        assertEquals(0, plan.hiddenCount)
    }

    @Test
    fun `dwunastu serwerow daje dziewiec ukrytych`() {
        val names = (1..12).map { "srv$it" }
        val plan = StatusNotificationPlan.of("srv25", names, ServerStatus.OK, ServerStatus.ALERT)

        assertEquals(3, plan.shownServers.size)
        assertEquals(9, plan.hiddenCount)
    }

    @Test
    fun `usuwa duplikaty, puste nazwy i przycina spacje`() {
        val plan = StatusNotificationPlan.of(
            " srv25 ",
            listOf("xavier657", " xavier657 ", "", "  ", "sklep-prod"),
            ServerStatus.OK,
            ServerStatus.ALERT,
        )

        assertEquals("srv25", plan.host)
        assertEquals(listOf("xavier657", "sklep-prod"), plan.servers)
    }

    @Test
    fun `mapuje przejscia na warianty tresci`() {
        assertEquals(StatusNotificationKind.OK, kindOf(ServerStatus.ALERT, ServerStatus.OK))
        assertEquals(StatusNotificationKind.UNKNOWN, kindOf(ServerStatus.OK, ServerStatus.UNKNOWN))
        assertEquals(
            StatusNotificationKind.AFTER_MAINTENANCE,
            kindOf(ServerStatus.MAINTENANCE, ServerStatus.ALERT),
        )
        assertEquals(
            StatusNotificationKind.WORSENED,
            kindOf(ServerStatus.ALERT, ServerStatus.CRITICAL),
        )
        assertEquals(
            StatusNotificationKind.WORSENED,
            kindOf(ServerStatus.MAINTENANCE, ServerStatus.CRITICAL),
        )
        assertEquals(
            StatusNotificationKind.IMPROVED,
            kindOf(ServerStatus.CRITICAL, ServerStatus.ALERT),
        )
        assertEquals(
            StatusNotificationKind.MAINTENANCE,
            kindOf(ServerStatus.CRITICAL, ServerStatus.MAINTENANCE),
        )
        assertEquals(StatusNotificationKind.ALERT, kindOf(ServerStatus.OK, ServerStatus.ALERT))
        assertEquals(
            StatusNotificationKind.CRITICAL,
            kindOf(ServerStatus.UNKNOWN, ServerStatus.CRITICAL),
        )
    }

    private fun kindOf(from: ServerStatus, to: ServerStatus): StatusNotificationKind =
        StatusNotificationPlan.of("srv25", listOf("xavier657"), from, to).kind
}
