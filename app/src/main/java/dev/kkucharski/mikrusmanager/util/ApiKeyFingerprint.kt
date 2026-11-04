package dev.kkucharski.mikrusmanager.util

import java.security.MessageDigest

/**
 * Jedna, wspólna implementacja **odcisku klucza API**: `SHA-256(apiKey)` w postaci hex.
 *
 * Odcisk jest używany jako znacznik autoryzacyjny cache (`ServerDataStore`, `ApiCache`,
 * `NetworkFactory`): pozwala stwierdzić, że dane zostały pobrane **tym samym** kluczem, bez
 * przechowywania samego sekretu.
 *
 * Zasady:
 * - odcisk liczymy z **dokładnej** wartości klucza (bez `trim`, bez zmiany wielkości liter),
 * - pusty/biały klucz nie ma odcisku (`null`) — nie ma wtedy żadnego zaufanego cache,
 * - **nie logujemy** ani klucza, ani odcisku.
 */
object ApiKeyFingerprint {

    /** Odcisk klucza albo `null`, gdy klucza brak (pusty/biały). */
    fun of(apiKey: String?): String? {
        val key = apiKey?.takeIf { it.isNotBlank() } ?: return null
        return sha256(key)
    }

    /** `SHA-256` w postaci małych liter hex. */
    fun sha256(value: String): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(value.toByteArray(Charsets.UTF_8))
        return digest.joinToString("") { "%02x".format(it.toInt() and 0xFF) }
    }
}
