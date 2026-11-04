package dev.kkucharski.mikrusmanager.data.local

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class ProfileIdAllocatorTest {

    @Test
    fun `pusty magazyn startuje od 1`() {
        assertEquals(1L, ProfileIdAllocator.next(null, 0L))
    }

    @Test
    fun `licznik jest zrodlem prawdy gdy jest wyzszy niz max istnieje`() {
        assertEquals(10L, ProfileIdAllocator.next(10L, 3L))
    }

    @Test
    fun `brak licznika inicjalizuje sie od max istnieje plus 1`() {
        assertEquals(10L, ProfileIdAllocator.next(null, 9L))
    }

    @Test
    fun `Long MAX_VALUE jest odrzucane bez zawiniecia`() {
        assertThrows(ProfileIdExhaustedException::class.java) {
            ProfileIdAllocator.next(Long.MAX_VALUE, 0L)
        }
    }

    @Test
    fun `max istnieje blisko granicy jest odrzucane`() {
        assertThrows(ProfileIdExhaustedException::class.java) {
            ProfileIdAllocator.next(null, Long.MAX_VALUE - 1L)
        }
        assertThrows(ProfileIdExhaustedException::class.java) {
            ProfileIdAllocator.next(null, Long.MAX_VALUE)
        }
    }

    @Test
    fun `after nasyca sie i nigdy nie zawija`() {
        assertEquals(Long.MAX_VALUE, ProfileIdAllocator.after(Long.MAX_VALUE))
        assertEquals(Long.MAX_VALUE, ProfileIdAllocator.after(Long.MAX_VALUE - 1L))
        assertEquals(5L, ProfileIdAllocator.after(4L))
    }
}
