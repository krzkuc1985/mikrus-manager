package dev.kkucharski.mikrusmanager.data.remote.interceptor

import okhttp3.Interceptor
import okhttp3.Response

/**
 * Dodaje **konkretny** klucz API w nagłówku `Authorization` (zgodnie z dokumentacją api.mikr.us).
 * Klient jest budowany per klucz przez `NetworkFactory.createFor`, więc nie ma już globalnego
 * ani dynamicznego źródła klucza.
 */
class AuthInterceptor(private val apiKey: String) : Interceptor {

    init {
        require(apiKey.isNotBlank()) { "AuthInterceptor wymaga niepustego klucza API" }
    }

    override fun intercept(chain: Interceptor.Chain): Response =
        chain.proceed(
            chain.request().newBuilder()
                .header("Authorization", apiKey)
                .build(),
        )
}
