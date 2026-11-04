package dev.kkucharski.mikrusmanager.domain.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Wybór pierścieni w konfiguratorze widgetu zapisujemy jako jedną liczbę (bity). */
class WidgetMetricTest {

    @Test
    fun `all metrics survive a round trip through the mask`() {
        val mask = WidgetMetric.maskOf(WidgetMetric.entries)

        assertEquals(WidgetMetric.ALL, mask)
        assertEquals(WidgetMetric.entries.toList(), WidgetMetric.fromMask(mask))
    }

    @Test
    fun `mask keeps the order of the rings`() {
        val mask = WidgetMetric.RAM.bit or WidgetMetric.STORAGE.bit or WidgetMetric.AMFETAMINA.bit

        assertEquals(
            listOf(WidgetMetric.RAM, WidgetMetric.STORAGE, WidgetMetric.AMFETAMINA),
            WidgetMetric.fromMask(mask),
        )
    }

    @Test
    fun `empty mask means no rings at all`() {
        assertTrue(WidgetMetric.fromMask(0).isEmpty())
    }

    @Test
    fun `unknown bits are ignored`() {
        assertEquals(listOf(WidgetMetric.DISK), WidgetMetric.fromMask(WidgetMetric.DISK.bit or 4096))
    }
}
