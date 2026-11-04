package dev.kkucharski.mikrusmanager.data.local

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import dev.kkucharski.mikrusmanager.domain.model.DashboardSection

/** Widoczne sekcje pulpitu: kolejność użytkownika minus wyłączone, bez przypiętego PLAN. */
class ServerDashboardConfigTest {

    @Test
    fun `domyslna konfiguracja pokazuje wszystkie konfigurowalne sekcje`() {
        val visible = ServerDashboardConfig().visible()
        assertEquals(DashboardSection.defaultOrder(), visible.map { it.key })
        assertFalse(DashboardSection.PLAN in visible)
    }

    @Test
    fun `zachowuje kolejnosc uzytkownika`() {
        val config = ServerDashboardConfig(order = listOf("logs", "resources", "ports"))
        assertEquals(
            listOf(DashboardSection.LOGS, DashboardSection.RESOURCES, DashboardSection.PORTS),
            config.visible(),
        )
    }

    @Test
    fun `wyłączone sekcje nie sa pokazywane`() {
        val config = ServerDashboardConfig(
            order = listOf("resources", "ports", "logs"),
            disabled = setOf("ports", "logs"),
        )
        assertEquals(listOf(DashboardSection.RESOURCES), config.visible())
    }

    @Test
    fun `nieznane klucze sa pomijane`() {
        val config = ServerDashboardConfig(order = listOf("resources", "cos-nowego", "logs"))
        assertEquals(
            listOf(DashboardSection.RESOURCES, DashboardSection.LOGS),
            config.visible(),
        )
    }

    @Test
    fun `plan nie da sie dodac przez konfiguracje`() {
        val config = ServerDashboardConfig(order = listOf("plan", "resources"))
        assertTrue(DashboardSection.PLAN !in config.visible())
        assertEquals(listOf(DashboardSection.RESOURCES), config.visible())
    }
}
