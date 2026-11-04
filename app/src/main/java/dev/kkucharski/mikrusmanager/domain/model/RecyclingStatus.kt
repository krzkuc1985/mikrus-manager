package dev.kkucharski.mikrusmanager.domain.model

import androidx.annotation.StringRes
import dev.kkucharski.mikrusmanager.R

/**
 * Status serwera w recyklingu (`recykling.txt` → pole `status=...`).
 *
 * Na dziś (2026-10-16) źródło używa **dwóch** statusów: `wolny` i `opłacany`. Wszystko inne
 * traktujemy jako [UNKNOWN] — w UI dostaje znak zapytania, żeby nie udawać, że wiemy więcej,
 * niż wiemy. Nowe statusy dodajemy tutaj, gdy pojawią się w źródle.
 */
enum class RecyclingStatus(
    /** Etykieta w UI (PL/EN przez zasoby). */
    @StringRes val labelRes: Int,
    /** Znaczek graficzny (emoji — nie wymaga assetów i działa w każdym motywie). */
    val icon: String,
) {
    /** Można kupić. */
    FREE(R.string.recycling_status_free, "\uD83D\uDD13"),

    /** Ktoś już kupił / opłaca abonament. */
    PAID(R.string.recycling_status_paid, "\uD83D\uDCB0"),

    /** Zablokowany na chwilę (np. trwa zakup lub zwolnienie slotu). */
    LOCKED(R.string.recycling_status_locked, "\uD83D\uDD12"),

    /** Nieznany/nowy status — świadomy znak zapytania. */
    UNKNOWN(R.string.recycling_status_unknown, "\u2753"),
    ;

    companion object {
        /**
         * Tolerancyjne mapowanie surowego tekstu ze źródła (wielkość liter, polskie znaki,
         * synonimy). Nieznane wartości → [UNKNOWN].
         */
        fun from(raw: String?): RecyclingStatus {
            val key = raw?.let(::normalize) ?: return UNKNOWN
            if (key.isEmpty()) return UNKNOWN
            return when (key) {
                "wolny", "wolne", "odblokowany", "dostepny", "free", "available" -> FREE
                "oplacany", "oplacony", "zaplacony", "paid" -> PAID
                "zablokowany", "zajety", "zarezerwowany", "locked", "taken" -> LOCKED
                else -> UNKNOWN
            }
        }

        /** Sprowadza tekst ze źródła do postaci bez polskich znaków i bez zbędnych spacji. */
        private fun normalize(raw: String): String = raw.trim()
            .lowercase()
            .map {
                when (it) {
                    'ą' -> 'a'
                    'ć' -> 'c'
                    'ę' -> 'e'
                    'ł' -> 'l'
                    'ń' -> 'n'
                    'ó' -> 'o'
                    'ś' -> 's'
                    'ź' -> 'z'
                    'ż' -> 'z'
                    else -> it
                }
            }
            .joinToString("")
    }
}
