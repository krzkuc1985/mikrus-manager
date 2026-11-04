package dev.kkucharski.mikrusmanager

import org.junit.Assert.assertEquals
import org.junit.Test
import dev.kkucharski.mikrusmanager.domain.model.RecyclingStatus

class RecyclingStatusTest {

    @Test
    fun `wolny to status darmowy`() {
        assertEquals(RecyclingStatus.FREE, RecyclingStatus.from("wolny"))
        assertEquals(RecyclingStatus.FREE, RecyclingStatus.from("Wolny "))
        assertEquals(RecyclingStatus.FREE, RecyclingStatus.from("odblokowany"))
    }

    @Test
    fun `oplacany to status oplacony`() {
        assertEquals(RecyclingStatus.PAID, RecyclingStatus.from("opłacany"))
        assertEquals(RecyclingStatus.PAID, RecyclingStatus.from("oplacany"))
        assertEquals(RecyclingStatus.PAID, RecyclingStatus.from("OPŁACONY"))
        assertEquals(RecyclingStatus.PAID, RecyclingStatus.from("paid"))
    }

    @Test
    fun `zablokowany ma wlasny status`() {
        assertEquals(RecyclingStatus.LOCKED, RecyclingStatus.from("zablokowany"))
        assertEquals(RecyclingStatus.LOCKED, RecyclingStatus.from("zajęty"))
    }

    @Test
    fun `nieznany status nie jest zgadywany i dostaje znak zapytania`() {
        val unknown = RecyclingStatus.from("cos-nowego")
        assertEquals(RecyclingStatus.UNKNOWN, unknown)
        assertEquals("\u2753", unknown.icon)
        assertEquals(RecyclingStatus.UNKNOWN, RecyclingStatus.from(null))
        assertEquals(RecyclingStatus.UNKNOWN, RecyclingStatus.from(""))
    }

    @Test
    fun `kazdy znany status ma inny znaczek`() {
        val icons = RecyclingStatus.entries.map { it.icon }
        assertEquals(icons.size, icons.toSet().size)
    }
}
