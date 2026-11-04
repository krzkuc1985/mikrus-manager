package dev.kkucharski.mikrusmanager.data.parser

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import dev.kkucharski.mikrusmanager.domain.model.CloudService

/**
 * Tolerancyjny parser `/cloud` — dokładny kształt jest `TODO(verify)` (konto bez cloud zwraca `[]`),
 * więc czytamy luźno: nazwa z `name`/`id`/`service`/`type`, a pozostałe pola skalarne jako opis.
 */
object CloudParser {

    private val json = Json { ignoreUnknownKeys = true; isLenient = true }

    fun parse(raw: String?): List<CloudService> {
        if (raw.isNullOrBlank()) return emptyList()
        val array = runCatching { json.parseToJsonElement(raw) }.getOrNull() as? JsonArray ?: return emptyList()
        return array.mapNotNull { element ->
            val obj = element as? JsonObject ?: return@mapNotNull null
            val name = listOf("name", "id", "service", "type")
                .firstNotNullOfOrNull { key ->
                    (obj[key] as? JsonPrimitive)?.contentOrNull?.takeIf { it.isNotBlank() }
                }
                ?: ""
            val summary = obj.entries
                .filter { it.key !in setOf("name", "id", "service", "type") }
                .mapNotNull { (key, value) ->
                    (value as? JsonPrimitive)?.contentOrNull?.takeIf { it.isNotBlank() }?.let { "$key: $it" }
                }
                .joinToString(" \u00b7 ")
                .ifBlank { null }
            CloudService(name = name, summary = summary)
        }
    }
}
