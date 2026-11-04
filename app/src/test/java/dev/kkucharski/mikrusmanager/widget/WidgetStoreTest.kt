package dev.kkucharski.mikrusmanager.widget

import android.content.SharedPreferences
import dev.kkucharski.mikrusmanager.domain.model.ServerProfile
import dev.kkucharski.mikrusmanager.domain.model.WidgetSnapshot
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class WidgetStoreTest {

    private lateinit var prefs: FakePrefs
    private lateinit var store: WidgetStore

    @Before
    fun setUp() {
        prefs = FakePrefs()
        store = WidgetStore(prefs)
    }

    @Test
    fun `nowy widget zapisuje profileId i srv`() {
        store.saveConfig(id = 1, profileId = 42L, srv = "srv1", intervalSeconds = 900)

        val config = store.getConfig(1)
        assertEquals(42L, config?.profileId)
        assertEquals("srv1", config?.srv)
    }

    @Test
    fun `domyslnie naglowek widgetu to server_id`() {
        store.saveConfig(id = 9, profileId = 1L, srv = "srvx", intervalSeconds = 900)

        assertEquals(WidgetTitle.SERVER_ID, store.getConfig(9)?.title)
    }

    @Test
    fun `wybor server_name jest zapisywany per widget`() {
        store.saveConfig(
            id = 10,
            profileId = 1L,
            srv = "srvx",
            intervalSeconds = 900,
            title = WidgetTitle.SERVER_NAME,
        )
        store.saveConfig(id = 11, profileId = 2L, srv = "srvy", intervalSeconds = 900)

        assertEquals(WidgetTitle.SERVER_NAME, store.getConfig(10)?.title)
        assertEquals(WidgetTitle.SERVER_ID, store.getConfig(11)?.title)
    }

    @Test
    fun `stary widget bez zapisanego naglowka dostaje server_id`() {
        // Tak wygląda konfiguracja sprzed dodania wyboru nazwy.
        prefs.edit().putString("srv_12", "srv1").putInt("int_12", 900).apply()

        assertEquals(WidgetTitle.SERVER_ID, store.getConfig(12)?.title)
    }

    @Test
    fun `nieznana wartosc naglowka nie psuje konfiguracji`() {
        prefs.edit().putString("srv_13", "srv1").putString("lbl_13", "COŚ-DZIWNEGO").apply()

        val config = store.getConfig(13)
        assertEquals("srv1", config?.srv)
        assertEquals(WidgetTitle.SERVER_ID, config?.title)
    }

    @Test
    fun `stary widget bez profileId jest czytany jako legacy`() {
        prefs.edit().putString("srv_2", "srv1").putInt("int_2", 900).apply()

        val config = store.getConfig(2)
        assertNull(config?.profileId)
        assertEquals("srv1", config?.srv)
    }

    @Test
    fun `jawny wybor profilu zapisuje profileId bez utraty konfiguracji`() {
        prefs.edit().putString("srv_3", "srv1").putInt("int_3", 1800).apply()

        // Tak wygląda zapis po świadomym wskazaniu profilu w konfiguratorze.
        store.saveConfig(id = 3, profileId = 7L, srv = "srv1", intervalSeconds = 1800)

        val config = store.getConfig(3)
        assertEquals(7L, config?.profileId)
        assertEquals("srv1", config?.srv)
        assertEquals(1800, config?.intervalSeconds)
    }

    @Test
    fun `po zapisie profileId widget rozwiazuje sie na wybrany profil`() {
        store.saveConfig(id = 8, profileId = 21L, srv = "srv1", intervalSeconds = 900)

        val result = resolveWidgetProfile(
            store.getConfig(8)!!,
            listOf(
                ServerProfile(id = 20, srv = "srv1"),
                ServerProfile(id = 21, srv = "srv1"),
            ),
        )

        assertTrue(result is WidgetProfileResolution.Bound)
        assertEquals(21L, (result as WidgetProfileResolution.Bound).profile.id)
    }

    @Test
    fun `widgetsForProfile zwraca tylko widgety danego profilu`() {
        store.saveConfig(4, 10L, "srv1", 900)
        store.saveConfig(5, 11L, "srv1", 900)

        assertEquals(listOf(4), store.widgetsForProfile(10L))
        assertTrue(store.widgetsForProfile(99L).isEmpty())
    }

    @Test
    fun `clearSnapshot usuwa dane ale zostawia konfiguracje`() {
        store.saveConfig(6, 12L, "srv1", 900)
        store.saveSnapshot(6, WidgetSnapshot(name = "srv1", updatedAt = 1L))

        store.clearSnapshot(6)

        assertNotNull(store.getConfig(6))
        assertEquals(12L, store.getConfig(6)?.profileId)
        assertNull(store.getSnapshot(6))
    }

    @Test
    fun `clearSnapshot nie rusza wspolnych danych serwera o srv konczacym sie id`() {
        // `pro_<srv>` i `baseRam_<srv>` są wspólne dla profili — sufiks `_6` nie może ich skasować.
        store.saveConfig(6, 12L, "host_6", 900)
        store.saveSnapshot(6, WidgetSnapshot(name = "host_6", updatedAt = 1L))
        store.savePro("host_6", pro = true)
        store.saveBaseRam("host_6", 2048)

        store.clearSnapshot(6)

        assertEquals(true, store.getPro("host_6"))
        assertEquals(2048, store.getBaseRam("host_6"))
        assertNull(store.getSnapshot(6))
    }

    @Test
    fun `remove usuwa caly widget`() {
        store.saveConfig(7, 13L, "srv1", 900)
        store.saveSnapshot(7, WidgetSnapshot(name = "srv1", updatedAt = 1L))

        store.remove(7)

        assertNull(store.getConfig(7))
        assertNull(store.getSnapshot(7))
        assertTrue(store.allIds().isEmpty())
    }

    /** Minimalny, deterministyczny fake SharedPreferences (bez Androida). */
    private class FakePrefs : SharedPreferences {
        private val values = HashMap<String, Any?>()

        override fun getAll(): MutableMap<String, *> = HashMap(values)
        override fun getString(key: String?, defValue: String?): String? = values[key] as? String ?: defValue
        @Suppress("UNCHECKED_CAST")
        override fun getStringSet(key: String?, defValues: MutableSet<String>?): MutableSet<String>? =
            (values[key] as? Set<String>)?.toMutableSet() ?: defValues
        override fun getInt(key: String?, defValue: Int): Int = values[key] as? Int ?: defValue
        override fun getLong(key: String?, defValue: Long): Long = values[key] as? Long ?: defValue
        override fun getFloat(key: String?, defValue: Float): Float = values[key] as? Float ?: defValue
        override fun getBoolean(key: String?, defValue: Boolean): Boolean = values[key] as? Boolean ?: defValue
        override fun contains(key: String?): Boolean = values.containsKey(key)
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

            override fun putString(key: String?, value: String?) = also { changes[key.orEmpty()] = value }
            override fun putStringSet(key: String?, values: MutableSet<String>?) =
                also { changes[key.orEmpty()] = values?.toSet() }
            override fun putInt(key: String?, value: Int) = also { changes[key.orEmpty()] = value }
            override fun putLong(key: String?, value: Long) = also { changes[key.orEmpty()] = value }
            override fun putFloat(key: String?, value: Float) = also { changes[key.orEmpty()] = value }
            override fun putBoolean(key: String?, value: Boolean) = also { changes[key.orEmpty()] = value }
            override fun remove(key: String?) = also { removals += key.orEmpty() }
            override fun clear() = also { clear = true }
            override fun commit(): Boolean {
                if (clear) values.clear()
                removals.forEach(values::remove)
                values.putAll(changes)
                return true
            }
            override fun apply() {
                commit()
            }
        }
    }
}
