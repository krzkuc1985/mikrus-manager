package dev.kkucharski.mikrusmanager.data.repository

import java.util.concurrent.TimeUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import dev.kkucharski.mikrusmanager.data.parser.RecyclingParser
import dev.kkucharski.mikrusmanager.domain.model.RecyclingServer
import dev.kkucharski.mikrusmanager.domain.repository.RecyclingRepository

/**
 * Publiczna lista z `https://mikr.us/recykling.txt` — bez logowania i bez captchy.
 * (Kupno nadal odbywa się na stronie, przez przeglądarkę.)
 */
class RecyclingRepositoryImpl(
    private val url: String = DEFAULT_URL,
) : RecyclingRepository {

    private val client = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .build()

    override suspend fun fetch(): Result<List<RecyclingServer>> = withContext(Dispatchers.IO) {
        runCatching {
            val request = Request.Builder()
                .url(url)
                .header("User-Agent", "mikr.us-monitor-app")
                .build()
            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) error("HTTP ${response.code}")
                RecyclingParser.parse(response.body.string())
            }
        }
    }

    companion object {
        const val DEFAULT_URL = "https://mikr.us/recykling.txt"
    }
}
