package com.manihq.tripmate.data.datasource

import com.manihq.tripmate.core.AppError
import com.manihq.tripmate.core.NetworkErrorKind
import com.manihq.tripmate.data.local.SeedData
import com.manihq.tripmate.data.remote.ApiService
import com.manihq.tripmate.data.remote.DestinationDto
import com.manihq.tripmate.data.remote.NetworkResult
import com.manihq.tripmate.data.remote.safeApiCall
import kotlinx.coroutines.delay

/** Source of destinations from outside the device. The repository stores whatever this returns. */
interface DestinationRemoteDataSource {
    suspend fun fetchDestinations(): NetworkResult<List<DestinationDto>>
}

/** Real implementation, used when an API base URL is configured. */
class KtorDestinationRemoteDataSource(private val api: ApiService) : DestinationRemoteDataSource {
    override suspend fun fetchDestinations(): NetworkResult<List<DestinationDto>> =
        safeApiCall { api.fetchDestinations().items }
}

/**
 * Stand-in used while no destination API exists. It serves the bundled catalogue after a short delay so
 * the refresh flow (loading state, upsert, error handling) runs exactly as it would against a server.
 * It is clearly a fake: it never touches the network.
 */
class FakeDestinationRemoteDataSource(
    private val latencyMillis: Long = 600,
    private val failWith: NetworkErrorKind? = null,
) : DestinationRemoteDataSource {
    override suspend fun fetchDestinations(): NetworkResult<List<DestinationDto>> {
        delay(latencyMillis)
        failWith?.let { return NetworkResult.Error(AppError.Network(it)) }
        return NetworkResult.Success(SeedData.destinations)
    }
}
