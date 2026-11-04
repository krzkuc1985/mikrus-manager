package dev.kkucharski.mikrusmanager.testing

import android.content.SharedPreferences
import java.util.concurrent.ConcurrentHashMap

/**
 * Wątkowo bezpieczny fake `SharedPreferences` — tylko to, czego używa `ServerDataStore`.
 * `apply()` zapisuje od razu do mapy (tak jak pamięciowa warstwa Androida).
 */
internal class FakeSharedPreferences : SharedPreferences {

    private val values = ConcurrentHashMap<String, Any?>()
    private val lock = Any()

    override fun getAll(): MutableMap<String, *> = synchronized(lock) { HashMap(values) }

    override fun getString(key: String?, defValue: String?): String? =
        synchronized(lock) { values[key] as? String ?: defValue }

    @Suppress("UNCHECKED_CAST")
    override fun getStringSet(key: String?, defValues: MutableSet<String>?): MutableSet<String>? =
        synchronized(lock) { (values[key] as? Set<String>)?.toMutableSet() ?: defValues }

    override fun getInt(key: String?, defValue: Int): Int =
        synchronized(lock) { values[key] as? Int ?: defValue }

    override fun getLong(key: String?, defValue: Long): Long =
        synchronized(lock) { values[key] as? Long ?: defValue }

    override fun getFloat(key: String?, defValue: Float): Float =
        synchronized(lock) { values[key] as? Float ?: defValue }

    override fun getBoolean(key: String?, defValue: Boolean): Boolean =
        synchronized(lock) { values[key] as? Boolean ?: defValue }

    override fun contains(key: String?): Boolean = synchronized(lock) { values.containsKey(key) }

    override fun edit(): SharedPreferences.Editor = Editor()

    override fun registerOnSharedPreferenceChangeListener(
        listener: SharedPreferences.OnSharedPreferenceChangeListener?,
    ) = Unit

    override fun unregisterOnSharedPreferenceChangeListener(
        listener: SharedPreferences.OnSharedPreferenceChangeListener?,
    ) = Unit

    private inner class Editor : SharedPreferences.Editor {

        private val changes = HashMap<String, Any?>()
        private val removals = HashSet<String>()
        private var clear = false

        override fun putString(key: String?, value: String?): SharedPreferences.Editor =
            also { changes[key.orEmpty()] = value }

        override fun putStringSet(
            key: String?,
            values: MutableSet<String>?,
        ): SharedPreferences.Editor = also { changes[key.orEmpty()] = values?.toSet() }

        override fun putInt(key: String?, value: Int): SharedPreferences.Editor =
            also { changes[key.orEmpty()] = value }

        override fun putLong(key: String?, value: Long): SharedPreferences.Editor =
            also { changes[key.orEmpty()] = value }

        override fun putFloat(key: String?, value: Float): SharedPreferences.Editor =
            also { changes[key.orEmpty()] = value }

        override fun putBoolean(key: String?, value: Boolean): SharedPreferences.Editor =
            also { changes[key.orEmpty()] = value }

        override fun remove(key: String?): SharedPreferences.Editor =
            also { removals += key.orEmpty() }

        override fun clear(): SharedPreferences.Editor = also { clear = true }

        override fun commit(): Boolean {
            synchronized(lock) {
                if (clear) values.clear()
                removals.forEach(values::remove)
                values.putAll(changes)
            }
            return true
        }

        override fun apply() {
            commit()
        }
    }
}
