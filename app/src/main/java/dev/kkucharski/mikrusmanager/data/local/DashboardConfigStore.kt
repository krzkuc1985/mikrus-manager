package dev.kkucharski.mikrusmanager.data.local

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import dev.kkucharski.mikrusmanager.domain.model.DashboardSection

/** Konfiguracja pulpitu dla jednego serwera: kolejność sekcji + wyłączone. */
@Serializable
data class ServerDashboardConfig(
    val order: List<String> = DashboardSection.defaultOrder(),
    val disabled: Set<String> = emptySet(),
) {
    /** Sekcje do pokazania (kolejność wg użytkownika, bez wyłączonych, bez przypiętego PLAN). */
    fun visible(): List<DashboardSection> =
        order.mapNotNull { DashboardSection.byKey(it) }
            .filter { it != DashboardSection.PLAN && it.key !in disabled }
}

/**
 * Przenosi sekcję po kluczach. Funkcja czysta — testowalna bez Androida.
 * Gdy któregoś klucza brakuje, zwraca listę bez zmian.
 */
internal fun moveSectionKey(order: List<String>, fromKey: String, toKey: String): List<String> {
    val from = order.indexOf(fromKey)
    val to = order.indexOf(toKey)
    if (from < 0 || to < 0 || from == to) return order
    val result = order.toMutableList()
    val item = result.removeAt(from)
    result.add(to, item)
    return result
}

/**
 * Czy w danym kierunku można wykonać zamianę? `-1` = w górę, `1` = w dół.
 *
 * To jest histereza przeciwko „odbijaniu”: po przeniesieniu karty w górę cel ląduje pod nią,
 * a palec wciąż jest nad jego środkiem. Bez sprawdzenia kierunku gest zamieniałby kartę z powrotem
 * w każdej kolejnej klatce (seria przeskoków, finalnie „Zasoby” na górze).
 */
internal fun shouldMoveSection(
    order: List<String>,
    fromKey: String,
    toKey: String,
    direction: Int,
): Boolean {
    if (direction == 0) return false
    val from = order.indexOf(fromKey)
    val to = order.indexOf(toKey)
    if (from < 0 || to < 0 || from == to) return false
    return if (direction < 0) to < from else to > from
}

/**
 * Personalizacja pulpitu **per serwer** (kolejność + widoczność sekcji).
 * Sekcja „Serwer” (PLAN) jest przypięta i nie występuje w tym magazynie.
 */
class DashboardConfigStore(context: Context) {

    private val prefs = context.applicationContext
        .getSharedPreferences("mikrus_dashboard_config", Context.MODE_PRIVATE)
    private val json = Json { ignoreUnknownKeys = true }

    private val _config = MutableStateFlow(load())
    val config: StateFlow<Map<String, ServerDashboardConfig>> = _config.asStateFlow()

    fun forServer(srv: String?): ServerDashboardConfig =
        srv?.let { _config.value[it] } ?: ServerDashboardConfig()

    fun setEnabled(srv: String, section: DashboardSection, enabled: Boolean) {
        val current = forServer(srv)
        val disabled = if (enabled) current.disabled - section.key else current.disabled + section.key
        update(srv, current.copy(disabled = disabled))
    }

    /**
     * Przenosi sekcję po **kluczach**, a nie indeksach widocznej listy. W `order` zostają też
     * sekcje ukryte, więc indeks z `visible()` nie odpowiada indeksowi w pełnej liście — wcześniej
     * przeciągnięcie karty potrafiło przesunąć inną (ukrytą) sekcję i „zasoby” zostawały na górze.
     */
    fun moveByKey(srv: String, fromKey: String, toKey: String) {
        val current = forServer(srv)
        val order = moveSectionKey(current.order, fromKey, toKey)
        if (order == current.order) return
        update(srv, current.copy(order = order))
    }

    fun reset(srv: String) {
        _config.value = _config.value - srv
        persist()
    }

    private fun update(srv: String, config: ServerDashboardConfig) {
        _config.value = _config.value + (srv to config)
        persist()
    }

    private fun load(): Map<String, ServerDashboardConfig> =
        prefs.getString(KEY, null)
            ?.let { runCatching { json.decodeFromString<Map<String, ServerDashboardConfig>>(it) }.getOrNull() }
            ?: emptyMap()

    private fun persist() {
        prefs.edit().putString(KEY, json.encodeToString(_config.value)).apply()
    }

    private companion object {
        const val KEY = "config_json"
    }
}
