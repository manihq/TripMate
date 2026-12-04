package com.manihq.tripmate.data.remote

import co.touchlab.kermit.Logger
import com.manihq.tripmate.core.AppError
import com.manihq.tripmate.core.NetworkErrorKind
import io.ktor.client.HttpClient
import io.ktor.client.engine.HttpClientEngine
import io.ktor.client.plugins.HttpRequestTimeoutException
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.plugins.ResponseException
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.plugins.defaultRequest
import io.ktor.client.plugins.logging.LogLevel
import io.ktor.client.plugins.logging.Logging
import io.ktor.serialization.ContentConvertException
import io.ktor.serialization.kotlinx.json.json
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import kotlin.coroutines.cancellation.CancellationException

/**
 * API configuration supplied by each app at startup (Android: BuildConfig from local.properties,
 * iOS: Info.plist from an xcconfig). Nothing here is hard-coded; a blank [baseUrl] means "offline mode"
 * and the fake data source is used instead.
 */
data class ApiConfig(
    val baseUrl: String = "",
    val apiKey: String = "",
    val enableLogging: Boolean = false,
) {
    val isConfigured: Boolean get() = baseUrl.isNotBlank()
}

/** Outcome of a single HTTP call, before it is mapped to domain types. */
sealed class NetworkResult<out T> {
    data class Success<out T>(val data: T) : NetworkResult<T>()
    data class Error(val error: AppError) : NetworkResult<Nothing>()
}

object HttpClientFactory {
    val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
        explicitNulls = false
    }

    fun create(engine: HttpClientEngine, config: ApiConfig): HttpClient = HttpClient(engine) {
        expectSuccess = true
        install(ContentNegotiation) { json(json) }
        install(HttpTimeout) {
            requestTimeoutMillis = 15_000
            connectTimeoutMillis = 10_000
        }
        if (config.enableLogging) {
            install(Logging) {
                level = LogLevel.INFO
                logger = object : io.ktor.client.plugins.logging.Logger {
                    override fun log(message: String) = Logger.withTag("Http").d { message }
                }
            }
        }
        defaultRequest {
            if (config.isConfigured) url(config.baseUrl.trimEnd('/') + "/")
            if (config.apiKey.isNotBlank()) headers.append("X-Api-Key", config.apiKey)
        }
    }
}

/** Centralised mapping from transport exceptions to [AppError.Network] / [AppError.Serialization]. */
suspend fun <T> safeApiCall(block: suspend () -> T): NetworkResult<T> = try {
    NetworkResult.Success(block())
} catch (e: CancellationException) {
    throw e
} catch (e: HttpRequestTimeoutException) {
    NetworkResult.Error(AppError.Network(NetworkErrorKind.TIMEOUT, e))
} catch (e: ResponseException) {
    val kind = if (e.response.status.value >= 500) NetworkErrorKind.SERVER else NetworkErrorKind.CLIENT
    NetworkResult.Error(AppError.Network(kind, e))
} catch (e: SerializationException) {
    NetworkResult.Error(AppError.Serialization(e))
} catch (e: ContentConvertException) {
    // Ktor wraps kotlinx.serialization failures in JsonConvertException.
    NetworkResult.Error(AppError.Serialization(e))
} catch (e: Exception) {
    // Engine-specific I/O failures (UnknownHostException, NSURLErrorDomain...) all mean "can't reach the server".
    Logger.withTag("Http").w(e) { "Network call failed" }
    NetworkResult.Error(AppError.Network(NetworkErrorKind.NO_CONNECTION, e))
}
