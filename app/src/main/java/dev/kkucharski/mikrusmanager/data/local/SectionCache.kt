package dev.kkucharski.mikrusmanager.data.local

import android.content.Context
import androidx.core.content.edit
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import dev.kkucharski.mikrusmanager.domain.model.CacheTtl
import dev.kkucharski.mikrusmanager.domain.model.CloudService

/** Trwały podgląd sekcji sieciowych dashboardu; świeże dane i tak nadpisują go po API. */
@Serializable
data class CachedSections(
    val ports: List<Int> = emptyList(),
    val domains: List<String> = emptyList(),
    val cloud: List<CloudService> = emptyList(),
    val at: Long = 0L,
)

/**
 * Cache `/porty`, `/domain` i `/cloud` **per profil i serwer**. Ten sam `srv` może wystąpić
 * w dwóch profilach (np. po ponownym dodaniu z innym kluczem), a `/cloud` jest przypisane
 * do konta — dlatego sam `srv` nie wystarcza do identyfikacji tych danych.
 */
class SectionCache(context: Context) {

    private val prefs = context.applicationContext
        .getSharedPreferences(PREFS, Context.MODE_PRIVATE)
    private val json = Json { ignoreUnknownKeys = true; explicitNulls = false }

    fun get(profileId: Long, srv: String): CachedSections? {
        val data = read(profileId, srv) ?: return null
        if (System.currentTimeMillis() - data.at > CacheTtl.SECTIONS_MS) return null
        return data
    }

    fun putPorts(profileId: Long, srv: String, ports: List<Int>) =
        update(profileId, srv) { it.copy(ports = ports) }

    fun putDomains(profileId: Long, srv: String, domains: List<String>) =
        update(profileId, srv) { it.copy(domains = domains) }

    fun putCloud(profileId: Long, srv: String, cloud: List<CloudService>) =
        update(profileId, srv) { it.copy(cloud = cloud) }

    fun remove(profileId: Long, srv: String) {
        prefs.edit { remove(key(profileId, srv)) }
    }

    private fun update(profileId: Long, srv: String, transform: (CachedSections) -> CachedSections) {
        val next = transform(read(profileId, srv) ?: CachedSections())
            .copy(at = System.currentTimeMillis())
        prefs.edit { putString(key(profileId, srv), json.encodeToString(next)) }
    }

    private fun read(profileId: Long, srv: String): CachedSections? =
        prefs.getString(key(profileId, srv), null)
            ?.let { runCatching { json.decodeFromString<CachedSections>(it) }.getOrNull() }

    private fun key(profileId: Long, srv: String) = "sections_${profileId}_$srv"

    private companion object {
        const val PREFS = "mikrus_sections"
    }
}
