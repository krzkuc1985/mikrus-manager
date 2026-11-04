package dev.kkucharski.mikrusmanager.data.local

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Kolejność sekcji pulpitu jest trzymana jako lista **wszystkich** kluczy (także ukrytych),
 * a gest przeciągania operuje na widocznych kartach. Przenoszenie musi więc iść po kluczach,
 * nie po indeksach widocznej listy.
 */
class DashboardConfigOrderTest {

    private val order = listOf("resources", "ports", "domains", "cloud", "logs")

    @Test
    fun `przenosi wlasciwy klucz mimo ukrytej sekcji`() {
        // `domains` jest ukryte, ale nadal zajmuje miejsce w pełnej kolejności.
        val moved = moveSectionKey(order, fromKey = "cloud", toKey = "resources")

        assertEquals(listOf("cloud", "resources", "ports", "domains", "logs"), moved)
        assertEquals(
            listOf("cloud", "resources", "ports", "logs"),
            moved.filter { it != "domains" },
        )
    }

    @Test
    fun `przenosi w dol`() {
        assertEquals(
            listOf("ports", "domains", "cloud", "logs", "resources"),
            moveSectionKey(order, fromKey = "resources", toKey = "logs"),
        )
    }

    @Test
    fun `nie zmienia przy nieznanym lub tym samym kluczu`() {
        assertEquals(order, moveSectionKey(order, fromKey = "cloud", toKey = "missing"))
        assertEquals(order, moveSectionKey(order, fromKey = "cloud", toKey = "cloud"))
    }

    @Test
    fun `histereza - w gore nie cofa swiezej zamiany`() {
        // Po przeniesieniu `logs` przed `resources` cel jest już pod przeciąganą kartą.
        val after = moveSectionKey(order, fromKey = "logs", toKey = "resources")
        assertEquals(listOf("logs", "resources", "ports", "domains", "cloud"), after)
        assertFalse(shouldMoveSection(after, fromKey = "logs", toKey = "resources", direction = -1))
        assertTrue(shouldMoveSection(after, fromKey = "logs", toKey = "resources", direction = 1))
    }

    @Test
    fun `w gore pozwala tylko na cele wyzej`() {
        assertTrue(shouldMoveSection(order, fromKey = "ports", toKey = "resources", direction = -1))
        assertFalse(shouldMoveSection(order, fromKey = "resources", toKey = "ports", direction = -1))
        assertFalse(shouldMoveSection(order, fromKey = "ports", toKey = "resources", direction = 0))
    }
}
