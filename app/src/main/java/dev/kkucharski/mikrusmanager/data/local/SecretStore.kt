package dev.kkucharski.mikrusmanager.data.local

import android.content.Context
import android.content.SharedPreferences
import android.util.Log
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Klucze API per profil w EncryptedSharedPreferences (Keystore).
 * Klucz nigdy nie trafia do repozytorium ani do logów.
 *
 * **Magazyn otwiera się leniwie, a każda operacja idzie na `Dispatchers.IO`.** Otwarcie pliku rozmawia
 * z Keystore, a każdy odczyt odszyfrowuje wartość (AES-GCM) — wcześniej działo się to w konstruktorze
 * `AppContainer`, czyli na **wątku głównym w `MikrusApp.onCreate`**, a odczyty kluczy leciały na
 * dyspozytorze wołającego (najczęściej `Dispatchers.Main` z `viewModelScope`). Teraz pierwsze użycie
 * klucza otwiera magazyn już na wątku IO.
 */
@Suppress("DEPRECATION")
class SecretStore(context: Context) : SecretStorage {

    private val appContext = context.applicationContext

    /** Tworzony przy pierwszym użyciu — i to użycie jest już w `withContext(Dispatchers.IO)`. */
    private val prefs: SharedPreferences by lazy { openOrRecreate(appContext) }

    override suspend fun putApiKey(id: Long, key: String): Unit = withContext(Dispatchers.IO) {
        prefs.edit().putString(keyFor(id), key).apply()
    }

    override suspend fun getApiKey(id: Long): String? = withContext(Dispatchers.IO) {
        prefs.getString(keyFor(id), null)
    }

    override suspend fun removeApiKey(id: Long): Unit = withContext(Dispatchers.IO) {
        prefs.edit().remove(keyFor(id)).apply()
    }

    private fun keyFor(id: Long) = "api_key_$id"

    private companion object {
        const val FILE_NAME = "mikrus_secrets"
        const val TAG = "MikrusSecrets"

        /**
         * Otwiera magazyn kluczy, a gdy plik istnieje, ale nie da się go odszyfrować — usuwa go i zakłada
         * od nowa. Chodzi przede wszystkim o **przywrócenie kopii na innym urządzeniu**: klucz główny
         * Keystore zostaje na starym telefonie, więc `EncryptedSharedPreferences.create` kończy się
         * wyjątkiem, a że magazyn powstaje w `AppContainer` (czyli w `MikrusApp.onCreate`),
         * **bez tego zabezpieczenia aplikacja nie wstaje**.
         *
         * Utrata kluczy jest odtwarzalna: użytkownik wpisuje je ponownie (dashboard sam o nie poprosi,
         * bo brak klucza prowadzi do okna „Podaj klucz API”). Backup i tak nie ma prawa przenosić klucza API —
         * plik wykluczamy też w `res/xml/backup_rules.xml` i `res/xml/data_extraction_rules.xml`.
         */
        fun openOrRecreate(context: Context): SharedPreferences = try {
            create(context)
        } catch (e: Exception) {
            Log.w(TAG, "Nie mogę odszyfrować magazynu kluczy — zakładam nowy (klucze trzeba wpisać ponownie)", e)
            context.deleteSharedPreferences(FILE_NAME)
            create(context)
        }

        private fun create(context: Context): SharedPreferences =
            EncryptedSharedPreferences.create(
                context,
                FILE_NAME,
                MasterKey.Builder(context).setKeyScheme(MasterKey.KeyScheme.AES256_GCM).build(),
                EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
                EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM,
            )
    }
}
