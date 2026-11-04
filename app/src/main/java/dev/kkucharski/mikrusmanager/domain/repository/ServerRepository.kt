package dev.kkucharski.mikrusmanager.domain.repository

import dev.kkucharski.mikrusmanager.domain.model.ApiResult
import dev.kkucharski.mikrusmanager.domain.model.CloudService
import dev.kkucharski.mikrusmanager.domain.model.DatabaseCredential
import dev.kkucharski.mikrusmanager.domain.model.LogEntry
import dev.kkucharski.mikrusmanager.domain.model.ServerDataSnapshot
import dev.kkucharski.mikrusmanager.domain.model.ServerInfo
import dev.kkucharski.mikrusmanager.domain.model.ServerStats
import dev.kkucharski.mikrusmanager.domain.model.WidgetSnapshot

interface ServerRepository {
    /**
     * Wspólna, trwała migawka `/info` + `/stats` **dla podanego klucza API**.
     * Sekcje zapisane innym kluczem nie są zwracane (izolacja profili).
     * Zwraca `null`, gdy dla tego klucza nie ma żadnej sekcji.
     */
    fun cached(srv: String, apiKey: String): ServerDataSnapshot?

    /** Test połączenia z podanym kluczem (przed zapisaniem profilu). */
    suspend fun ping(srv: String, apiKey: String): ApiResult<ServerInfo>

    /** Jak [getInfo], ale z jawnym kluczem (np. odświeżanie listy serwerów konta). */
    suspend fun getInfoWithKey(srv: String, apiKey: String): ApiResult<ServerInfo>

    /** Lista wszystkich serwerów konta dla podanego klucza (jednym kluczem obsłużysz wszystkie). */
    suspend fun listServersWithKey(srv: String, apiKey: String): ApiResult<List<ServerInfo>>

    /** Odczyt `/stats` z jawnym kluczem (np. odczyt rozmiaru `/storage`). */
    suspend fun getStatsWithKey(srv: String, apiKey: String): ApiResult<ServerStats>

    /** Odczyt `/porty` z jawnym kluczem. */
    suspend fun getPortsWithKey(srv: String, apiKey: String): ApiResult<List<Int>>

    /** Odczyt `/domain` z jawnym kluczem. */
    suspend fun getDomainsWithKey(srv: String, apiKey: String): ApiResult<List<String>>

    /** Odczyt `/cloud` z jawnym kluczem. */
    suspend fun getCloudWithKey(srv: String, apiKey: String): ApiResult<List<CloudService>>

    /** Jak [getLogs], ale z jawnym kluczem (np. status amfetaminy na liście serwerów). */
    suspend fun getLogsWithKey(srv: String, apiKey: String): ApiResult<List<LogEntry>>

    /** Odczyt `/db` z jawnym kluczem. */
    suspend fun getDatabasesWithKey(srv: String, apiKey: String): ApiResult<List<DatabaseCredential>>

    /** `/restart` z jawnym kluczem. */
    suspend fun restartWithKey(srv: String, apiKey: String): ApiResult<String>

    /** `/amfetamina` z jawnym kluczem (akcja z widgetu dla dowolnego serwera). */
    suspend fun amfetaminaWithKey(srv: String, apiKey: String): ApiResult<String>

    /**
     * Migawka (RAM/dysk/CPU) dla widgetu — z podanym kluczem (serwer może nie być aktywny).
     * Gdy podamy [knownName]/[knownPro]/[knownBaseRam] (cache z `/info`), pomijamy zapytanie `/info`.
     */
    suspend fun getWidgetSnapshot(
        srv: String,
        apiKey: String,
        knownName: String? = null,
        knownPro: Boolean? = null,
        knownBaseRam: Int? = null,
    ): ApiResult<WidgetSnapshot>
}
