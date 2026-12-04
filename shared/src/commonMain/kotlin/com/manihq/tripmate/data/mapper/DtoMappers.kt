package com.manihq.tripmate.data.mapper

import com.manihq.tripmate.data.remote.DestinationDto
import com.manihq.tripmate.database.DestinationEntityQueries
import com.manihq.tripmate.domain.model.Destination

internal object DtoMappers {

    fun DestinationDto.toDomain(isSaved: Boolean = false): Destination = Destination(
        id = id,
        name = name.trim(),
        country = country.trim(),
        description = description,
        imageUrl = imageUrl,
        latitude = latitude,
        longitude = longitude,
        rating = rating.coerceIn(0.0, 5.0),
        tags = tags,
        bestSeason = bestSeason,
        isSaved = isSaved,
    )

    /** Insert-or-update that never deletes the existing row (see DestinationEntity.sq). Call inside a transaction. */
    fun DestinationEntityQueries.upsert(dto: DestinationDto, updatedAt: Long) {
        val tags = EntityMappers.encodeList(dto.tags)
        val rating = dto.rating.coerceIn(0.0, 5.0)
        insertOrIgnore(
            id = dto.id,
            name = dto.name.trim(),
            country = dto.country.trim(),
            description = dto.description,
            image_url = dto.imageUrl,
            latitude = dto.latitude,
            longitude = dto.longitude,
            rating = rating,
            tags = tags,
            best_season = dto.bestSeason,
            updated_at = updatedAt,
        )
        update(
            name = dto.name.trim(),
            country = dto.country.trim(),
            description = dto.description,
            imageUrl = dto.imageUrl,
            latitude = dto.latitude,
            longitude = dto.longitude,
            rating = rating,
            tags = tags,
            bestSeason = dto.bestSeason,
            updatedAt = updatedAt,
            id = dto.id,
        )
    }
}
