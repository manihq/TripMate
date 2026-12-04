package com.manihq.tripmate.data

import com.manihq.tripmate.core.AppError
import com.manihq.tripmate.core.NetworkErrorKind
import com.manihq.tripmate.data.datasource.KtorDestinationRemoteDataSource
import com.manihq.tripmate.data.mapper.DtoMappers.toDomain
import com.manihq.tripmate.data.remote.ApiConfig
import com.manihq.tripmate.data.remote.DestinationPageDto
import com.manihq.tripmate.data.remote.HttpClientFactory
import com.manihq.tripmate.data.remote.KtorApiService
import com.manihq.tripmate.data.remote.NetworkResult
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs

class NetworkTest {

    private val json = """
        {"items":[{"id":"kyoto","name":" Kyoto ","country":"Japan","image_url":"https://example.com/k.jpg",
        "latitude":35.0,"longitude":135.7,"rating":7.5,"tags":["culture"],"best_season":"Autumn","unknown_field":true}]}
    """.trimIndent()

    private fun dataSource(status: HttpStatusCode, body: String, onRequest: (String, String?) -> Unit = { _, _ -> }) =
        KtorDestinationRemoteDataSource(
            KtorApiService(
                HttpClientFactory.create(
                    MockEngine { request ->
                        onRequest(request.url.toString(), request.headers["X-Api-Key"])
                        respond(body, status, headersOf(HttpHeaders.ContentType, "application/json"))
                    },
                    ApiConfig(baseUrl = "https://api.example.com/v1", apiKey = "test-key"),
                ),
            ),
        )

    @Test
    fun dtoDecodingIgnoresUnknownFieldsAndUsesDefaults() {
        val page = HttpClientFactory.json.decodeFromString(DestinationPageDto.serializer(), json)
        val dto = page.items.single()
        assertEquals("Autumn", dto.bestSeason)
        assertEquals("", dto.description)
        assertEquals(1, page.total)

        val domain = dto.toDomain()
        assertEquals("Kyoto", domain.name)
        assertEquals(5.0, domain.rating) // clamped to 0..5
    }

    @Test
    fun successfulResponseIsParsedAndUsesConfiguredBaseUrlAndKey() = runTest {
        var url = ""
        var key: String? = null
        val result = dataSource(HttpStatusCode.OK, json) { u, k -> url = u; key = k }.fetchDestinations()

        val success = assertIs<NetworkResult.Success<*>>(result)
        assertEquals(1, (success.data as List<*>).size)
        assertEquals("https://api.example.com/v1/destinations", url)
        assertEquals("test-key", key)
    }

    @Test
    fun serverErrorsMapToServerKind() = runTest {
        val result = dataSource(HttpStatusCode.ServiceUnavailable, "{}").fetchDestinations()
        val error = assertIs<AppError.Network>(assertIs<NetworkResult.Error>(result).error)
        assertEquals(NetworkErrorKind.SERVER, error.kind)
    }

    @Test
    fun clientErrorsMapToClientKind() = runTest {
        val result = dataSource(HttpStatusCode.NotFound, "{}").fetchDestinations()
        val error = assertIs<AppError.Network>(assertIs<NetworkResult.Error>(result).error)
        assertEquals(NetworkErrorKind.CLIENT, error.kind)
    }

    @Test
    fun malformedJsonMapsToSerializationError() = runTest {
        val result = dataSource(HttpStatusCode.OK, """{"items": "nope"}""").fetchDestinations()
        assertIs<AppError.Serialization>(assertIs<NetworkResult.Error>(result).error)
    }
}
