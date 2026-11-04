package dev.kkucharski.mikrusmanager.data.session

import kotlinx.coroutines.flow.MutableStateFlow

/**
 * Współdzielony stan aktywnego konta (PRO + przydomek serwera z `/info`),
 * aktualizowany przez dashboard i czytany m.in. przez menu (szufladę).
 */
object ProfileStatus {
    val activeIsPro = MutableStateFlow(false)

    /** Przydomek serwera (`server_name` z `/info`), np. "michu". */
    val activeServerName = MutableStateFlow<String?>(null)

    fun setPro(isPro: Boolean) {
        activeIsPro.value = isPro
    }

    fun setServerName(name: String?) {
        activeServerName.value = name
    }
}
