package dev.kkucharski.mikrusmanager.data.remote

import dev.kkucharski.mikrusmanager.data.remote.dto.StatusListDto
import retrofit2.Response
import retrofit2.http.GET

/** Publiczne API statusu infrastruktury — bez klucza i bez autoryzacji. */
interface StatusApi {
    @GET("api/list")
    suspend fun list(): Response<StatusListDto>
}
