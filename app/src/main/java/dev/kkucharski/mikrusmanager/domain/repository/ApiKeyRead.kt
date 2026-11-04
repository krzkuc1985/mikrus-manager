package dev.kkucharski.mikrusmanager.domain.repository

import kotlinx.coroutines.CancellationException

/**
 * Wynik odczytu klucza API z [ProfileRepository].
 *
 * Rozróżnienie jest istotne: **błąd odczytu nie jest brakiem klucza**.
 * - [Value] z `key = null` to potwierdzony brak klucza (profil go nie ma),
 * - [Unknown] oznacza, że odczyt się nie powiódł (uszkodzony wpis, błąd odszyfrowania,
 *   `IOException`), więc nie wiemy, czy klucz istnieje.
 *
 * W stanie [Unknown] nie wolno pokazywać okna „Podaj klucz API”, oznaczać profilu jako
 * pozbawionego klucza ani wykonywać zapytań sieciowych z niezweryfikowanym kluczem.
 */
sealed interface ApiKeyRead {

    /** Odczyt udany; [key] = `null`, gdy profil naprawdę nie ma zapisanego klucza. */
    data class Value(val key: String?) : ApiKeyRead

    /** Odczyt nieudany — stan nieznany (nie jest to brak klucza). */
    data object Unknown : ApiKeyRead
}

/**
 * Bezpieczny odczyt klucza: **nie połyka anulowania** i nie udaje braku klucza.
 *
 * `CancellationException` leci dalej (anulowanie właściciela operacji to nie błąd odczytu),
 * a pozostałe wyjątki sekretu są mapowane na [ApiKeyRead.Unknown]. Wyjątek nie zawiera klucza,
 * a my go nie logujemy.
 */
suspend fun readApiKey(repository: ProfileRepository, profileId: Long): ApiKeyRead = try {
    ApiKeyRead.Value(repository.getApiKey(profileId))
} catch (cancelled: CancellationException) {
    throw cancelled
} catch (_: Exception) {
    ApiKeyRead.Unknown
}
