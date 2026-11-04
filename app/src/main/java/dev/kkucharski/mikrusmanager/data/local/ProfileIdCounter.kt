package dev.kkucharski.mikrusmanager.data.local

/** Przestrzeń identyfikatorów profili została wyczerpana. */
class ProfileIdExhaustedException : IllegalStateException(
    "Wyczerpano przestrzeń identyfikatorów profili (Long.MAX_VALUE).",
)

/**
 * Czysta logika licznika ID — wydzielona, żeby dało się ją przetestować bez Androida/DataStore.
 *
 * Licznik jest typu `Long` i nigdy nie może się zawinąć do wartości ujemnej. Ostatni
 * dopuszczalny przydzielony identyfikator to `Long.MAX_VALUE - 1`; po nim zgłaszany jest
 * kontrolowany [ProfileIdExhaustedException].
 */
internal object ProfileIdAllocator {

    fun next(storedNextId: Long?, maxExistingId: Long): Long {
        val stored = storedNextId?.takeIf { it > 0L }
        if (stored == Long.MAX_VALUE || maxExistingId >= Long.MAX_VALUE - 1L) {
            throw ProfileIdExhaustedException()
        }
        val next = maxOf(stored ?: 0L, maxExistingId + 1L)
        if (next <= 0L || next >= Long.MAX_VALUE) {
            throw ProfileIdExhaustedException()
        }
        return next
    }

    /** Wartość licznika po ID; nasyca się na `Long.MAX_VALUE`, nigdy nie zawija. */
    fun after(id: Long): Long = if (id >= Long.MAX_VALUE) Long.MAX_VALUE else id + 1L
}
