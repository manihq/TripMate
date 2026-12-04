package com.manihq.tripmate.data.remote

import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.request.get
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class DestinationDto(
    val id: String,
    val name: String,
    val country: String,
    val description: String = "",
    @SerialName("image_url") val imageUrl: String = "",
    val latitude: Double,
    val longitude: Double,
    val rating: Double = 0.0,
    val tags: List<String> = emptyList(),
    @SerialName("best_season") val bestSeason: String = "",
)

@Serializable
data class DestinationPageDto(
    val items: List<DestinationDto>,
    val total: Int = items.size,
)

/** HTTP contract for the future destination discovery service. */
interface ApiService {
    suspend fun fetchDestinations(): DestinationPageDto
}

class KtorApiService(private val client: HttpClient) : ApiService {
    override suspend fun fetchDestinations(): DestinationPageDto = client.get("destinations").body()
}
