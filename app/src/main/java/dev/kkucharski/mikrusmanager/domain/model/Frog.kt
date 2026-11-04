package dev.kkucharski.mikrusmanager.domain.model

/**
 * Serwery „Frog” to darmowe VPS-y Mikrusa o nazwie `f<ID>` (np. `f3742`).
 * Nie mają dostępu do API (`/info` zwraca 400), więc można na nich zrobić… niewiele. 🐸
 * Patrz: https://wiki.mikr.us/frog/
 */
fun isFrogServer(srv: String?): Boolean =
    srv != null && Regex("(?i)^f\\d+$").matches(srv.trim())
