package dev.kkucharski.mikrusmanager.data.remote.interceptor

import java.security.MessageDigest
import okhttp3.Interceptor
import okhttp3.Response

/**
 * Limiter ruchu do api.mikr.us — **per klucz API**.
 *
 * **Zakres limitu API (zmierzony 2026-10-17): 5 zapytań / 10 s PER KLUCZ.** Nie per IP i nie per konto panelu —
 * wyczerpany klucz `srv1` dostaje `429`, a klucz `srv2` (to samo konto, ten sam publiczny IP, ta sama
 * sekunda) odpowiada `200`. Trafienie w cache serwera (60 s) **też zużywa slot**, więc do limitu liczy się każde
 * żądanie, które faktycznie wyszło do sieci. Szczegóły: `.opencode/skills/mikrus-api/references/response-fields.md`
 * → „Zasięg limitu tempa”.
 *
 * Skoro budżet należy do klucza, licznik jest **osobny dla każdego klucza**: odświeżanie serwera A nie dławi
 * serwera B. Wcześniej był jeden licznik na proces, więc przy trzech monitorowanych serwerach marnowało się
 * ok. 2/3 dostępnego budżetu (widoczne jako czekanie do 10 s w `acquire` i „wiszące” odświeżenia).
 *
 * - **Wszystkie** zapytania (także akcje użytkownika) liczą się do twardego limitu API — dzięki temu
 *   nie łapiemy `429`, gdy np. dashboard wystrzeli 4 zapytania, a chwilę wcześniej poleciał `ping`.
 * - **Tło** (odświeżanie, widget) trzyma się dodatkowo 3/10 s **na klucz**, zostawiając w oknie miejsce
 *   na akcję użytkownika (amfetamina, restart, DB), żeby nie czekała, gdy jest wolne.
 * - **Akcje użytkownika** mają priorytet: nie czekają za kolejką tła, ale nadal respektują limit API
 *   (czekanie jest lepsze niż `429`, bo zużyty błąd i tak opóźnia kolejne zapytania).
 *
 * Klucz API jest argumentem `acquire`, ale do pamięci trafia **wyłącznie jego skrót SHA-256** ([keyHash]),
 * a mapa wpisów ma ograniczenie rozmiaru ([MAX_KEYS]) i czyszczenie wpisów bez aktywnych slotów.
 */
class ApiRateLimiter(
    private val maxTotal: Int = MAX_TOTAL,
    private val maxBackground: Int = MAX_BACKGROUND,
    private val windowMs: Long = WINDOW_MS,
    private val maxKeys: Int = MAX_KEYS,
    private val now: () -> Long = System::currentTimeMillis,
    private val sleep: (Long) -> Unit = { Thread.sleep(it) },
) {

    private class Slot(val at: Long, val background: Boolean)

    private class KeyState {
        /** Terminy zapytań, które wyszły w bieżącym oknie (najstarsze z przodu). */
        val slots = ArrayDeque<Slot>()
        var lastUsedAt = 0L
    }

    private val lock = Any()

    /** Skrót klucza API → stan licznika. Trzymamy skróty, nie klucze (klucz to sekret). */
    private val states = HashMap<String, KeyState>()

    /**
     * Blokuje wywołującego, dopóki wysłanie kolejnego zapytania **z tym kluczem** nie będzie dozwolone.
     * `key` to surowy klucz API (nagłówek `Authorization`); w pamięci ląduje tylko z niego skrót.
     */
    fun acquire(key: String, priority: Boolean = false) {
        val keyHash = keyHash(key)
        while (true) {
            // Blokadę trzymamy tylko na czas sprawdzenia/modyfikacji stanu — NIE na czas snu.
            // Dzięki temu zapytania priorytetowe (akcje użytkownika) nie czekają za śpiącym wątkiem tła,
            // a zapytania innych kluczy nie czekają w ogóle.
            val waitMs = synchronized(lock) {
                val state = stateFor(keyHash)
                val nowMs = now()
                prune(state, nowMs)
                val backgrounds = state.slots.count { it.background }
                if (isAllowed(state, priority, backgrounds)) {
                    state.slots.addLast(Slot(nowMs, background = !priority))
                    state.lastUsedAt = nowMs
                    return
                }
                (readyAt(state, priority, backgrounds) - nowMs + MARGIN_MS).coerceAtLeast(1L)
            }
            if (waitMs > 0) {
                try {
                    sleep(waitMs)
                } catch (e: InterruptedException) {
                    Thread.currentThread().interrupt()
                    return
                }
            }
        }
    }

    /** Liczba śledzonych kluczy (diagnostyka i testy — mapa nie może rosnąć bez ograniczenia). */
    internal fun trackedKeys(): Int = synchronized(lock) { states.size }

    private fun stateFor(keyHash: String): KeyState = states[keyHash] ?: run {
        if (states.size >= maxKeys) evict()
        KeyState().also { states[keyHash] = it }
    }

    /** Zapytania starsze niż okno przestają zajmować slot. */
    private fun prune(state: KeyState, nowMs: Long) {
        while (state.slots.isNotEmpty() && nowMs - state.slots.first().at >= windowMs) {
            state.slots.removeFirst()
        }
    }

    private fun isAllowed(state: KeyState, priority: Boolean, backgrounds: Int): Boolean {
        if (state.slots.size >= maxTotal) return false
        // Tło nie zjada rezerwy dla akcji użytkownika.
        return priority || backgrounds < maxBackground
    }

    /**
     * Moment, w którym zapytanie przejdzie: liczymy, ile najstarszych wpisów musi wygasnąć, żeby zwolnić slot
     * (dla limitu całkowitego i dla rezerwy tła). Dzięki temu wystarczy jedno obudzenie na wypadek.
     */
    private fun readyAt(state: KeyState, priority: Boolean, backgrounds: Int): Long {
        var ready = 0L
        val needTotal = state.slots.size - maxTotal + 1
        if (needTotal > 0) ready = state.slots.elementAt(needTotal - 1).at + windowMs
        if (!priority) {
            val needBackground = backgrounds - maxBackground + 1
            if (needBackground > 0) ready = maxOf(ready, nthBackgroundAt(state, needBackground) + windowMs)
        }
        return ready
    }

    private fun nthBackgroundAt(state: KeyState, n: Int): Long {
        var seen = 0
        for (slot in state.slots) {
            if (slot.background && ++seen == n) return slot.at
        }
        return 0L
    }

    /**
     * Zwalnia miejsce w mapie: najpierw wpisy bez aktywnych slotów (ich budżet i tak jest pełny),
     * a gdy nadal brakuje miejsca — najdawniej użyty klucz (LRU). Realnie nie powinno się zdarzyć,
     * bo kluczy jest tyle, ile monitorowanych serwerów.
     */
    private fun evict() {
        val nowMs = now()
        val empty = mutableListOf<String>()
        states.forEach { (keyHash, state) ->
            prune(state, nowMs)
            if (state.slots.isEmpty()) empty += keyHash
        }
        empty.forEach { states.remove(it) }
        if (states.size < maxKeys) return
        states.minByOrNull { it.value.lastUsedAt }?.let { states.remove(it.key) }
    }

    companion object {
        /** Limit API na jeden klucz w oknie (zmierzone: dokładnie 5 żądań, szóste → `429`). */
        const val MAX_TOTAL = 5

        /** Zapas dla tła **na klucz**: tyle najwyżej zapytań nie-priorytetowych w oknie (2 sloty zostają wolne). */
        const val MAX_BACKGROUND = 3

        const val WINDOW_MS = 10_000L

        /** Górny limit śledzonych kluczy — kluczy jest tyle, ile serwerów; to tylko zabezpieczenie mapy. */
        const val MAX_KEYS = 16

        /** Zapas po wygaśnięciu slotu: API liczy okno po swojemu, więc nie strzelamy w jego granicę. */
        private const val MARGIN_MS = 150L

        /** Nagłówek oznaczający zapytanie priorytetowe (akcja użytkownika). Nie wysyłamy go do API. */
        const val PRIORITY_HEADER = "X-Mikrus-Priority"
        const val PRIORITY_USER = "user"

        /** Nagłówek z kluczem API (ustawia go [AuthInterceptor]). */
        const val AUTHORIZATION_HEADER = "Authorization"

        private const val HEX = "0123456789abcdef"

        /**
         * Skrót klucza API używany jako klucz mapy liczników. Klucz API to sekret — nie trzymamy go
         * w pamięci ani nie logujemy, a mapa operuje wyłącznie na skrócie.
         */
        internal fun keyHash(rawKey: String): String {
            val digest = MessageDigest.getInstance("SHA-256").digest(rawKey.toByteArray(Charsets.UTF_8))
            val hex = StringBuilder(digest.size * 2)
            for (byte in digest) {
                val value = byte.toInt()
                hex.append(HEX[(value shr 4) and 0xF])
                hex.append(HEX[value and 0xF])
            }
            return hex.toString()
        }

        /** Wspólny limiter procesu: budżet należy do klucza, więc licznik musi być jeden dla wszystkich klientów. */
        val shared: ApiRateLimiter by lazy { ApiRateLimiter() }
    }
}

/** Przepuszcza żądanie dopiero, gdy limiter dla **jego klucza API** na to pozwala. */
class RateLimitInterceptor(
    private val limiter: ApiRateLimiter = ApiRateLimiter.shared,
) : Interceptor {

    override fun intercept(chain: Interceptor.Chain): Response {
        val request = chain.request()
        val priority = request.header(ApiRateLimiter.PRIORITY_HEADER) == ApiRateLimiter.PRIORITY_USER
        // Nagłówek priorytetu jest naszą sprawą wewnętrzną — do api.mikr.us nie jedzie.
        val outgoing = request.newBuilder().removeHeader(ApiRateLimiter.PRIORITY_HEADER).build()
        val key = outgoing.header(ApiRateLimiter.AUTHORIZATION_HEADER).orEmpty()
        limiter.acquire(key, priority)
        return chain.proceed(outgoing)
    }
}
