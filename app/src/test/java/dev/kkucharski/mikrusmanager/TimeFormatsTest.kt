package dev.kkucharski.mikrusmanager

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import dev.kkucharski.mikrusmanager.util.TimeFormats

class TimeFormatsTest {

    @Test
    fun `usuwa sekundy z dat z API`() {
        assertEquals("2029-01-06 21:33", TimeFormats.withoutSeconds("2029-01-06 21:33:08"))
        assertEquals("2026-10-29T10:56Z", TimeFormats.withoutSeconds("2026-10-29T10:56:02Z"))
    }

    @Test
    fun `nie rusza dat bez sekund`() {
        assertEquals("2029-01-06 21:33", TimeFormats.withoutSeconds("2029-01-06 21:33"))
        assertEquals("21:33", TimeFormats.withoutSeconds("21:33"))
    }

    @Test
    fun `puste wartosci zostaja puste`() {
        assertNull(TimeFormats.withoutSeconds(null))
        assertNull(TimeFormats.withoutSeconds(""))
        assertNull(TimeFormats.withoutSeconds("   "))
    }
}
