package dev.kkucharski.mikrusmanager.domain.session

import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DashboardSessionTest {

    @Test
    fun `apiKey nie moze byc pusty`() {
        try {
            DashboardSession(generation = 1, profileId = 1, srv = "srv1", apiKey = "  ")
            throw AssertionError("Oczekiwano IllegalArgumentException")
        } catch (_: IllegalArgumentException) {
            // oczekiwane
        }
    }

    @Test
    fun `toString nie ujawnia klucza`() {
        val key = "TAJNY-KLUCZ-123"
        val text = DashboardSession(1, 2, "srv1", key).toString()

        assertFalse(text.contains(key))
        assertTrue(text.contains("apiKey=REDACTED"))
    }
}

class DashboardSessionGuardTest {

    @Test
    fun `A B A daje rozne generation`() {
        val guard = DashboardSessionGuard()
        val a1 = guard.begin(1, "srv1", "KEY-A")
        val b = guard.begin(2, "srv2", "KEY-B")
        val a2 = guard.begin(1, "srv1", "KEY-A")

        assertNotEquals(a1.generation, a2.generation)
        assertNotEquals(a1.generation, b.generation)
        assertFalse(guard.isCurrent(a1))
        assertFalse(guard.isCurrent(b))
        assertTrue(guard.isCurrent(a2))
    }

    @Test
    fun `invalidate uniewaznia sesje i nastepna sesja ma nowe generation`() {
        val guard = DashboardSessionGuard()
        val first = guard.begin(1, "srv1", "KEY-A")
        guard.invalidate()

        assertFalse(guard.isCurrent(first))
        val second = guard.begin(1, "srv1", "KEY-A")
        assertNotEquals(first.generation, second.generation)
        assertTrue(guard.isCurrent(second))
    }

    @Test
    fun `brak klucza nie tworzy sesji`() {
        val guard = DashboardSessionGuard()
        try {
            guard.begin(1, "srv1", " ")
            throw AssertionError("Oczekiwano IllegalArgumentException")
        } catch (_: IllegalArgumentException) {
            // oczekiwane
        }
    }
}
