package dev.kkucharski.mikrusmanager.data.remote

import okhttp3.ResponseBody
import dev.kkucharski.mikrusmanager.data.remote.dto.DbInfoDto
import dev.kkucharski.mikrusmanager.data.remote.dto.DomainDto
import dev.kkucharski.mikrusmanager.data.remote.dto.LogEntryDto
import dev.kkucharski.mikrusmanager.data.remote.dto.ServerInfoDto
import dev.kkucharski.mikrusmanager.data.remote.dto.ServerSummaryDto
import dev.kkucharski.mikrusmanager.data.remote.dto.StatsDto
import retrofit2.Response
import retrofit2.http.Field
import retrofit2.http.FormUrlEncoded
import retrofit2.http.Headers
import retrofit2.http.POST

/**
 * Kontrakt API api.mikr.us. POST, klucz w nagłówku Authorization, nazwa serwera w polu `srv`.
 * Limit: 5 requestów / 10 s. Wszystkie metody zwracają [Response], aby jednolicie mapować błędy.
 */
interface MikrusApi {

    @FormUrlEncoded
    @POST("info")
    suspend fun info(@Field("srv") srv: String): Response<ServerInfoDto>

    @FormUrlEncoded
    @POST("serwery")
    suspend fun servers(@Field("srv") srv: String): Response<List<ServerSummaryDto>>

    @FormUrlEncoded
    @POST("stats")
    suspend fun stats(@Field("srv") srv: String): Response<StatsDto>

    @FormUrlEncoded
    @POST("porty")
    suspend fun ports(@Field("srv") srv: String): Response<List<Int>>

    @FormUrlEncoded
    @POST("cloud")
    suspend fun cloud(@Field("srv") srv: String): Response<ResponseBody>

    /** Bez pól `port`/`domain` zwraca aktualnie przypisane domeny (odczyt): `[{"name":"..."}]`. */
    @FormUrlEncoded
    @POST("domain")
    suspend fun domain(@Field("srv") srv: String): Response<List<DomainDto>>

    @Headers("X-Mikrus-Priority: user")
    @FormUrlEncoded
    @POST("db")
    suspend fun databases(@Field("srv") srv: String): Response<DbInfoDto>

    @FormUrlEncoded
    @POST("logs")
    suspend fun logs(@Field("srv") srv: String): Response<List<LogEntryDto>>

    @Headers("X-Mikrus-Priority: user")
    @FormUrlEncoded
    @POST("restart")
    suspend fun restart(@Field("srv") srv: String): Response<ResponseBody>

    @Headers("X-Mikrus-Priority: user")
    @FormUrlEncoded
    @POST("amfetamina")
    suspend fun amfetamina(@Field("srv") srv: String): Response<ResponseBody>
}
