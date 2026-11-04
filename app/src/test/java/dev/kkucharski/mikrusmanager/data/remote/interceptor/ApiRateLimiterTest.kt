package dev.kkucharski.mikrusmanager.data.remote.interceptor

import java.io.IOException
import java.net.ProtocolException
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Limiter per klucz API: budżet 5/10 s należy do klucza (zmierzone 2026-10-17), a tło ma dodatkowo 3/10 s.
 *
 * Czas jest wstrzykiwany, więc testy nie śpią — `sleep` przesuwa zegar, dzięki czemu widać, **czy i kiedy**
 * limiter pozwolił wysłać zapytanie. Każdy test kończy się sprawdzeniem, że zegar nie ruszył (nic nie czekało)
 * albo że ruszył o pełne okno.
 */
class ApiRateLimiterTest {

    private var clock = 0L
    private val seen = mutableListOf<Request>()

    private fun limiter(maxKeys: Int = ApiRateLimiter.MAX_KEYS) = ApiRateLimiter(
        maxKeys = maxKeys,
        now = { clock },
        sleep = { clock += it },
    )

    private fun assertNoWaiting() =
        assertEquals("limiter nie powinien kazać czekać", 0L, clock)

    private fun assertWaitedAtLeastWindow() =
        assertTrue("limiter musi poczekać na zwolnienie slotu (zegar: $clock)", clock >= ApiRateLimiter.WINDOW_MS)

    // --- sedno pomiaru: budżet należy do klucza, nie do procesu ---

    @Test
    fun `piec akcji uzytkownika z jednego klucza przechodzi bez czekania`() {
        val limiter = limiter()

        repeat(ApiRateLimiter.MAX_TOTAL) { limiter.acquire("klucz-A", priority = true) }

        assertNoWaiting()
    }

    @Test
    fun `szoste zapytanie z tego samego klucza czeka pelne okno`() {
        val limiter = limiter()
        repeat(ApiRateLimiter.MAX_TOTAL) { limiter.acquire("klucz-A", priority = true) }

        limiter.acquire("klucz-A", priority = true)

        assertWaitedAtLeastWindow()
    }

    @Test
    fun `inny klucz nie czeka za wyczerpanym kluczem`() {
        val limiter = limiter()
        repeat(ApiRateLimiter.MAX_TOTAL) { limiter.acquire("klucz-A", priority = true) }

        limiter.acquire("klucz-B", priority = true)

        assertNoWaiting()
    }

    @Test
    fun `dwa klucze maja po piec slotow niezaleznie`() {
        val limiter = limiter()

        repeat(ApiRateLimiter.MAX_TOTAL) { limiter.acquire("klucz-A", priority = true) }
        repeat(ApiRateLimiter.MAX_TOTAL) { limiter.acquire("klucz-B", priority = true) }

        assertNoWaiting()
    }

    @Test
    fun `po oknie budzet wraca bez czekania`() {
        val limiter = limiter()
        repeat(ApiRateLimiter.MAX_TOTAL) { limiter.acquire("klucz-A", priority = true) }

        clock += ApiRateLimiter.WINDOW_MS
        limiter.acquire("klucz-A", priority = true)

        assertEquals("slot zwolnił się sam, bez dodatkowego czekania", ApiRateLimiter.WINDOW_MS, clock)
    }

    // --- rezerwa tła: 3 z 5 slotów, dwa zostają dla akcji użytkownika ---

    @Test
    fun `tlo dostaje trzy sloty, czwarte zapytanie czeka`() {
        val limiter = limiter()

        repeat(ApiRateLimiter.MAX_BACKGROUND) { limiter.acquire("klucz-A", priority = false) }
        assertNoWaiting()

        limiter.acquire("klucz-A", priority = false)

        assertWaitedAtLeastWindow()
    }

    @Test
    fun `akcja uzytkownika wchodzi w rezerwe tla bez czekania`() {
        val limiter = limiter()
        repeat(ApiRateLimiter.MAX_BACKGROUND) { limiter.acquire("klucz-A", priority = false) }

        repeat(ApiRateLimiter.MAX_TOTAL - ApiRateLimiter.MAX_BACKGROUND) { limiter.acquire("klucz-A", priority = true) }

        assertNoWaiting()
    }

    @Test
    fun `tlo nie przekracza twardego limitu klucza`() {
        val limiter = limiter()
        repeat(ApiRateLimiter.MAX_TOTAL) { limiter.acquire("klucz-A", priority = true) }

        limiter.acquire("klucz-A", priority = false)

        assertWaitedAtLeastWindow()
    }

    @Test
    fun `po wygasnieciu tla akcja uzytkownika i tlo maja znow miejsce`() {
        val limiter = limiter()
        repeat(ApiRateLimiter.MAX_TOTAL) { limiter.acquire("klucz-A", priority = true) }

        clock += ApiRateLimiter.WINDOW_MS
        repeat(ApiRateLimiter.MAX_BACKGROUND) { limiter.acquire("klucz-A", priority = false) }

        assertEquals("pełny budżet po oknie", ApiRateLimiter.WINDOW_MS, clock)
    }

    // --- mapa liczników ---

    @Test
    fun `liczba sledzonych kluczy jest ograniczona`() {
        val limiter = limiter(maxKeys = 2)

        repeat(10) { limiter.acquire("klucz-$it") }

        assertTrue("mapa nie może rosnąć bez ograniczenia", limiter.trackedKeys() <= 2)
    }

    @Test
    fun `skrot klucza nie zawiera klucza i rozni sie miedzy kluczami`() {
        val key = "tajny-klucz-xavier657"
        val hash = ApiRateLimiter.keyHash(key)

        assertFalse("skrót nie może zawierać klucza", hash.contains(key))
        assertFalse("skrót nie może zawierać fragmentu klucza", hash.contains("tajny"))
        assertEquals("skrót tego samego klucza jest stały", hash, ApiRateLimiter.keyHash(key))
        assertFalse(hash == ApiRateLimiter.keyHash("inny-klucz"))
        assertEquals("SHA-256 w hex", 64, hash.length)
    }

    // --- okablowanie interceptora: klucz z nagłówka, nasz nagłówek nie jedzie do API ---

    /**
     * Klient, który zatrzymuje łańcuch **przed** siecią (wewnętrzny interceptor rzuca `ProtocolException`,
     * którego OkHttp nie ponawia), więc test nie wykonuje żadnego żądania HTTP, a mimo to widzi żądanie,
     * jakie limiter przepuścił dalej.
     */
    private fun client(limiter: ApiRateLimiter): OkHttpClient = OkHttpClient.Builder()
        .retryOnConnectionFailure(false)
        .addInterceptor(RateLimitInterceptor(limiter))
        .addInterceptor { chain ->
            seen += chain.request()
            throw ProtocolException("przerwane na potrzeby testu")
        }
        .build()

    private fun call(client: OkHttpClient, key: String, priority: Boolean = false) {
        val builder = Request.Builder()
            .url("http://127.0.0.1:1/info")
            .header(ApiRateLimiter.AUTHORIZATION_HEADER, key)
            .post(ByteArray(0).toRequestBody())
        if (priority) builder.header(ApiRateLimiter.PRIORITY_HEADER, ApiRateLimiter.PRIORITY_USER)
        try {
            client.newCall(builder.build()).execute().close()
        } catch (e: IOException) {
            // oczekiwane: łańcuch przerwany zanim cokolwiek poszło do sieci
        }
    }

    @Test
    fun `interceptor liczy budzet z naglowka Authorization osobno dla kazdego klucza`() {
        val limiter = limiter()
        val client = client(limiter)

        // Tło serwera A wyczerpuje swoją rezerwę (3/10 s)…
        repeat(ApiRateLimiter.MAX_BACKGROUND) { call(client, key = "klucz-A") }
        assertNoWaiting()

        // …ale serwer B ma własny budżet, więc jego odświeżenie nie czeka.
        call(client, key = "klucz-B")

        assertNoWaiting()
        assertEquals("każde zapytanie przeszło przez limiter", ApiRateLimiter.MAX_BACKGROUND + 1, seen.size)
    }

    @Test
    fun `interceptor rozpoznaje naglowek priorytetu`() {
        val limiter = limiter()
        val client = client(limiter)

        repeat(ApiRateLimiter.MAX_BACKGROUND) { call(client, key = "klucz-A") }
        repeat(ApiRateLimiter.MAX_TOTAL - ApiRateLimiter.MAX_BACKGROUND) {
            call(client, key = "klucz-A", priority = true)
        }
        assertNoWaiting()

        call(client, key = "klucz-A") // tło: nie ma już miejsca (5/5 w oknie)

        assertWaitedAtLeastWindow()
    }

    @Test
    fun `interceptor zdejmuje naglowek priorytetu przed wyslaniem`() {
        val client = client(limiter())

        call(client, key = "klucz-A", priority = true)

        val outgoing = seen.last()
        assertNull("nasz nagłówek nie może lecieć do api.mikr.us", outgoing.header(ApiRateLimiter.PRIORITY_HEADER))
        assertEquals("klucz API zostaje w nagłówku Authorization", "klucz-A", outgoing.header("Authorization"))
    }
}
