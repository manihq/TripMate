package com.manihq.tripmate.data.mapper

import com.manihq.tripmate.database.DestinationEntity
import com.manihq.tripmate.database.ExpenseEntity
import com.manihq.tripmate.database.ItineraryEntity
import com.manihq.tripmate.database.SavedPlaceEntity
import com.manihq.tripmate.database.TripEntity
import com.manihq.tripmate.domain.model.ActivityCategory
import com.manihq.tripmate.domain.model.Currency
import com.manihq.tripmate.domain.model.Destination
import com.manihq.tripmate.domain.model.Expense
import com.manihq.tripmate.domain.model.ExpenseCategory
import com.manihq.tripmate.domain.model.ItineraryItem
import com.manihq.tripmate.domain.model.Money
import com.manihq.tripmate.domain.model.PlaceCategory
import com.manihq.tripmate.domain.model.SavedPlace
import com.manihq.tripmate.domain.model.Trip
import com.manihq.tripmate.domain.model.TripStatus
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalTime
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.builtins.serializer
import kotlinx.serialization.json.Json

/** Conversions between SQLDelight rows and domain models. Storage formats are documented in the .sq files. */
internal object EntityMappers {

    private val json = Json { ignoreUnknownKeys = true }
    private val stringList = ListSerializer(String.serializer())

    fun encodeList(values: List<String>): String = json.encodeToString(stringList, values)

    fun decodeList(raw: String): List<String> =
        if (raw.isBlank()) emptyList() else json.decodeFromString(stringList, raw)

    fun LocalDate.toStored(): Long = toEpochDays().toLong()
    fun Long.toLocalDate(): LocalDate = LocalDate.fromEpochDays(toInt())

    fun LocalTime.toStoredMinute(): Long = (hour * 60 + minute).toLong()
    fun Long.toLocalTime(): LocalTime = LocalTime(hour = (this / 60).toInt(), minute = (this % 60).toInt())

    /** Unknown codes can only come from a newer app version's data; fall back rather than crash. */
    fun currencyOf(code: String): Currency = Currency.fromCode(code) ?: Currency.USD

    inline fun <reified E : Enum<E>> enumOrDefault(name: String, default: E): E =
        enumValues<E>().firstOrNull { it.name == name } ?: default

    fun TripEntity.toDomain(today: LocalDate): Trip {
        val start = start_date.toLocalDate()
        val end = end_date.toLocalDate()
        return Trip(
            id = id,
            title = title,
            description = description,
            destination = destination,
            destinationId = destination_id,
            startDate = start,
            endDate = end,
            coverImage = cover_image,
            totalBudget = Money(total_budget_minor, currencyOf(currency)),
            travelers = decodeList(travelers),
            status = TripStatus.resolve(start, end, today),
            createdAt = created_at,
        )
    }

    fun ItineraryEntity.toDomain(): ItineraryItem = ItineraryItem(
        id = id,
        tripId = trip_id,
        title = title,
        description = description,
        location = location,
        date = date.toLocalDate(),
        startTime = start_minute?.toLocalTime(),
        endTime = end_minute?.toLocalTime(),
        category = enumOrDefault(category, ActivityCategory.OTHER),
        notes = notes,
        orderIndex = order_index.toInt(),
    )

    fun ExpenseEntity.toDomain(): Expense = Expense(
        id = id,
        tripId = trip_id,
        title = title,
        amount = Money(amount_minor, currencyOf(currency)),
        category = enumOrDefault(category, ExpenseCategory.OTHER),
        paidBy = paid_by,
        date = date.toLocalDate(),
        notes = notes,
        splitBetween = decodeList(split_between),
        createdAt = created_at,
    )

    fun DestinationEntity.toDomain(isSaved: Boolean): Destination = Destination(
        id = id,
        name = name,
        country = country,
        description = description,
        imageUrl = image_url,
        latitude = latitude,
        longitude = longitude,
        rating = rating,
        tags = decodeList(tags),
        bestSeason = best_season,
        isSaved = isSaved,
    )

    fun SavedPlaceEntity.toDomain(): SavedPlace = SavedPlace(
        id = id,
        destinationId = destination_id,
        name = name,
        location = location,
        category = enumOrDefault(category, PlaceCategory.CITY),
        savedAt = saved_at,
    )
}
