package com.manihq.tripmate.data.local

import com.manihq.tripmate.data.remote.DestinationDto
import com.manihq.tripmate.domain.model.ActivityCategory
import com.manihq.tripmate.domain.model.Currency
import com.manihq.tripmate.domain.model.ExpenseCategory

/**
 * Realistic bundled content: the destination catalogue (also served by the fake remote data source) and
 * a few sample trips so a fresh install isn't empty. Trip dates are relative to the install day.
 */
object SeedData {

    private fun unsplash(id: String) = "https://images.unsplash.com/photo-$id?auto=format&fit=crop&w=1200&q=80"

    val destinations: List<DestinationDto> = listOf(
        DestinationDto("kyoto", "Kyoto", "Japan", "Former imperial capital of wooden machiya houses, 1,600 temples and quiet Zen gardens. Walk the lantern-lit lanes of Higashiyama at dusk and catch the maples in Arashiyama.", unsplash("1493976040374-85c8e12f0c0e"), 35.0116, 135.7681, 4.9, listOf("culture", "food", "temples"), "Mar–May, Oct–Nov"),
        DestinationDto("paris", "Paris", "France", "Boulevards, bistros and world-class museums. Picnic on the Champ de Mars, browse the bouquinistes along the Seine and end the night in Le Marais.", unsplash("1502602898657-3e91760cbb34"), 48.8566, 2.3522, 4.8, listOf("city", "culture", "food"), "Apr–Jun, Sep–Oct"),
        DestinationDto("santorini", "Santorini", "Greece", "Whitewashed villages clinging to a volcanic caldera above the Aegean. Famous for sunsets in Oia, black-sand beaches and crisp Assyrtiko wine.", unsplash("1570077188670-e3a8d69ac5ff"), 36.3932, 25.4615, 4.8, listOf("beach", "romance", "views"), "May–Oct"),
        DestinationDto("bali", "Bali", "Indonesia", "Rice terraces, surf breaks and water temples. Base yourself in Ubud for culture and wellness, then head south for beach clubs and Uluwatu cliffs.", unsplash("1537996194471-e657df975ab4"), -8.3405, 115.0920, 4.7, listOf("beach", "nature", "wellness"), "Apr–Oct"),
        DestinationDto("new-york", "New York City", "United States", "Five boroughs of skyline, street food and Broadway lights. Walk the High Line, ride the ferry to Brooklyn and lose an afternoon at the Met.", unsplash("1496442226666-8d4d0e62e6e9"), 40.7128, -74.0060, 4.7, listOf("city", "food", "nightlife"), "Apr–Jun, Sep–Nov"),
        DestinationDto("iceland", "South Iceland", "Iceland", "Moss-covered canyons, black beaches and roaring waterfalls along the Ring Road. Chase the northern lights in winter or the midnight sun in summer.", unsplash("1504893524553-b855bce32c67"), 63.8710, -18.0340, 4.8, listOf("nature", "adventure", "roadtrip"), "Jun–Aug, Sep–Mar for auroras"),
        DestinationDto("machu-picchu", "Machu Picchu", "Peru", "The 15th-century Inca citadel above the Urubamba valley. Hike the classic Inca Trail or take the scenic train from Cusco through the Sacred Valley.", unsplash("1587595431973-160d0d94add1"), -13.1631, -72.5450, 4.9, listOf("adventure", "history", "nature"), "May–Sep"),
        DestinationDto("lauterbrunnen", "Lauterbrunnen", "Switzerland", "A glacial valley of 72 waterfalls framed by sheer limestone walls. Cable cars climb to car-free Mürren and Wengen with views of the Jungfrau.", unsplash("1530122037265-a5f1f91d3b99"), 46.5935, 7.9091, 4.8, listOf("nature", "hiking", "mountains"), "Jun–Sep, Dec–Mar"),
        DestinationDto("dubai", "Dubai", "United Arab Emirates", "Futuristic skyline meets old souks and desert dunes. Watch the city from the Burj Khalifa, wander Al Fahidi and camp under the stars.", unsplash("1512453979798-5ea266f8880c"), 25.2048, 55.2708, 4.6, listOf("city", "luxury", "desert"), "Nov–Mar"),
        DestinationDto("cape-town", "Cape Town", "South Africa", "Table Mountain above two oceans. Drive Chapman's Peak, meet the penguins at Boulders Beach and taste your way through Stellenbosch.", unsplash("1580060839134-75a5edca2e99"), -33.9249, 18.4241, 4.7, listOf("nature", "food", "roadtrip"), "Nov–Mar"),
        DestinationDto("rome", "Rome", "Italy", "Three thousand years of history on every corner. Toss a coin in the Trevi, climb the Spanish Steps and eat cacio e pepe in Trastevere.", unsplash("1552832230-c0197dd311b5"), 41.9028, 12.4964, 4.8, listOf("culture", "history", "food"), "Apr–Jun, Sep–Oct"),
        DestinationDto("sydney", "Sydney", "Australia", "Harbour city of golden beaches and bold architecture. Walk Bondi to Coogee, catch a show at the Opera House and ferry to Manly.", unsplash("1506973035872-a4ec16b8e8d9"), -33.8688, 151.2093, 4.7, listOf("city", "beach"), "Sep–Nov, Mar–May"),
        DestinationDto("marrakech", "Marrakech", "Morocco", "Spice-scented souks, riads with tiled courtyards and the Atlas Mountains on the horizon. Jemaa el-Fnaa comes alive at sunset.", unsplash("1597212618440-806262de4f6b"), 31.6295, -7.9811, 4.6, listOf("culture", "food", "markets"), "Mar–May, Sep–Nov"),
        DestinationDto("banff", "Banff", "Canada", "Turquoise glacial lakes and Rocky Mountain peaks. Paddle Moraine Lake at sunrise, drive the Icefields Parkway and soak in the hot springs.", unsplash("1503614472-8c93d56e92ce"), 51.1784, -115.5708, 4.9, listOf("nature", "mountains", "hiking"), "Jun–Sep, Dec–Mar"),
        DestinationDto("jaipur", "Jaipur", "India", "The Pink City of palaces and forts. Watch the light hit the Hawa Mahal, explore Amber Fort and shop for block-printed textiles in the bazaars.", unsplash("1477587458883-47145ed94245"), 26.9124, 75.7873, 4.6, listOf("culture", "history", "markets"), "Oct–Mar"),
        DestinationDto("lisbon", "Lisbon", "Portugal", "Seven hills of pastel tiles, yellow trams and fado bars. Eat pastéis de nata in Belém and watch the sunset from a miradouro.", unsplash("1585208798174-6cedd86e019a"), 38.7223, -9.1393, 4.7, listOf("city", "food", "culture"), "Mar–Jun, Sep–Oct"),
        DestinationDto("london", "London", "United Kingdom", "Royal parks, free museums and a pub on every corner. Cross Tower Bridge, browse Borough Market and catch a West End show.", unsplash("1513635269975-59663e0ac1ad"), 51.5072, -0.1276, 4.6, listOf("city", "culture", "history"), "May–Sep"),
        DestinationDto("tokyo", "Tokyo", "Japan", "Neon, tradition and the best food city on earth. Ride the Yamanote line from Shibuya's scramble to Asakusa's temples and Shinjuku's tiny bars.", unsplash("1540959733332-eab4deabeeaf"), 35.6762, 139.6503, 4.9, listOf("city", "food", "nightlife"), "Mar–May, Oct–Nov"),
    )

    data class SeedTrip(
        val id: String,
        val title: String,
        val description: String,
        val destinationId: String,
        val destination: String,
        val startOffsetDays: Int,
        val durationDays: Int,
        val budgetMajor: Double,
        val currency: Currency,
        val travelers: List<String>,
        val activities: List<SeedActivity>,
        val expenses: List<SeedExpense>,
    )

    data class SeedActivity(
        val dayIndex: Int,
        val title: String,
        val location: String,
        val startMinute: Int?,
        val endMinute: Int?,
        val category: ActivityCategory,
        val description: String = "",
    )

    data class SeedExpense(
        val title: String,
        val amountMajor: Double,
        val currency: Currency,
        val category: ExpenseCategory,
        val paidBy: String,
        val dayOffsetFromStart: Int,
        val splitBetween: List<String> = emptyList(),
    )

    private fun hm(hour: Int, minute: Int = 0) = hour * 60 + minute

    val trips: List<SeedTrip> = listOf(
        SeedTrip(
            id = "seed-trip-kyoto",
            title = "Autumn in Kyoto",
            description = "Temples, tea houses and the maple season with the family.",
            destinationId = "kyoto",
            destination = "Kyoto, Japan",
            startOffsetDays = 21,
            durationDays = 5,
            budgetMajor = 450_000.0,
            currency = Currency.JPY,
            travelers = listOf("You", "Aarav", "Meera"),
            activities = listOf(
                SeedActivity(0, "Check in at Hoshinoya ryokan", "Arashiyama", hm(15), hm(16), ActivityCategory.LODGING),
                SeedActivity(0, "Kaiseki dinner", "Gion Karyo", hm(19), hm(21), ActivityCategory.FOOD, "Ten-course seasonal menu. Booked for 3."),
                SeedActivity(1, "Fushimi Inari at sunrise", "Fushimi Inari Taisha", hm(6, 30), hm(9), ActivityCategory.SIGHTSEEING, "Go early to walk the torii gates before the crowds."),
                SeedActivity(1, "Nishiki Market lunch crawl", "Nishiki Market", hm(12), hm(13, 30), ActivityCategory.FOOD),
                SeedActivity(1, "Kiyomizu-dera and Sannenzaka", "Higashiyama", hm(15), hm(18), ActivityCategory.SIGHTSEEING),
                SeedActivity(2, "Bamboo grove and Tenryu-ji", "Arashiyama", hm(8), hm(11), ActivityCategory.SIGHTSEEING),
                SeedActivity(2, "Tea ceremony", "Camellia Garden", hm(14), hm(15), ActivityCategory.ACTIVITY),
                SeedActivity(3, "Day trip to Nara", "Nara Park", hm(9), hm(17), ActivityCategory.TRANSPORT, "JR Nara line, 45 minutes from Kyoto Station."),
                SeedActivity(4, "Shinkansen to Tokyo", "Kyoto Station", hm(11), hm(13, 15), ActivityCategory.TRANSPORT),
            ),
            expenses = listOf(
                SeedExpense("Ryokan deposit", 120_000.0, Currency.JPY, ExpenseCategory.ACCOMMODATION, "You", -30),
                SeedExpense("Return flights", 1_150.0, Currency.USD, ExpenseCategory.TRANSPORT, "Aarav", -45),
                SeedExpense("Tea ceremony booking", 9_000.0, Currency.JPY, ExpenseCategory.ACTIVITIES, "Meera", -10),
            ),
        ),
        SeedTrip(
            id = "seed-trip-lisbon",
            title = "Lisbon long weekend",
            description = "Trams, tiles and far too many pastéis de nata.",
            destinationId = "lisbon",
            destination = "Lisbon, Portugal",
            startOffsetDays = -40,
            durationDays = 4,
            budgetMajor = 1_400.0,
            currency = Currency.EUR,
            travelers = listOf("You", "Aarav"),
            activities = listOf(
                SeedActivity(0, "Tram 28 through Alfama", "Martim Moniz", hm(10), hm(11, 30), ActivityCategory.TRANSPORT),
                SeedActivity(0, "Fado night", "Clube de Fado", hm(21), hm(23), ActivityCategory.ACTIVITY),
                SeedActivity(1, "Belém tower and Jerónimos", "Belém", hm(9, 30), hm(13), ActivityCategory.SIGHTSEEING),
                SeedActivity(1, "Pastéis de Belém", "Rua de Belém 84", hm(13), hm(13, 45), ActivityCategory.FOOD),
                SeedActivity(2, "Day trip to Sintra", "Pena Palace", hm(8, 30), hm(18), ActivityCategory.SIGHTSEEING),
                SeedActivity(3, "Time Out Market brunch", "Cais do Sodré", hm(11), hm(12, 30), ActivityCategory.FOOD),
            ),
            expenses = listOf(
                SeedExpense("Apartment in Chiado", 520.0, Currency.EUR, ExpenseCategory.ACCOMMODATION, "You", -20),
                SeedExpense("Flights", 260.0, Currency.EUR, ExpenseCategory.TRANSPORT, "Aarav", -35),
                SeedExpense("Fado dinner", 96.0, Currency.EUR, ExpenseCategory.FOOD, "Aarav", 0),
                SeedExpense("Sintra train + Pena tickets", 64.0, Currency.EUR, ExpenseCategory.ACTIVITIES, "You", 2),
                SeedExpense("Seafood at Ramiro", 88.5, Currency.EUR, ExpenseCategory.FOOD, "You", 2),
                SeedExpense("Azulejo tiles", 42.0, Currency.EUR, ExpenseCategory.SHOPPING, "Aarav", 3, listOf("Aarav")),
            ),
        ),
        SeedTrip(
            id = "seed-trip-bali",
            title = "Bali with friends",
            description = "Ubud rice terraces, a surf lesson and a villa in Canggu.",
            destinationId = "bali",
            destination = "Bali, Indonesia",
            startOffsetDays = 75,
            durationDays = 8,
            budgetMajor = 2_400.0,
            currency = Currency.USD,
            travelers = listOf("You", "Meera", "Kabir", "Isha"),
            activities = listOf(
                SeedActivity(0, "Airport pickup to Ubud", "Ngurah Rai Airport", hm(14), hm(16), ActivityCategory.TRANSPORT),
                SeedActivity(1, "Tegallalang rice terraces", "Tegallalang", hm(7), hm(10), ActivityCategory.SIGHTSEEING),
                SeedActivity(2, "Mount Batur sunrise trek", "Kintamani", hm(3, 30), hm(10), ActivityCategory.ACTIVITY),
                SeedActivity(4, "Surf lesson", "Batu Bolong Beach", hm(8), hm(10), ActivityCategory.ACTIVITY),
                SeedActivity(5, "Uluwatu temple and Kecak dance", "Uluwatu", hm(17), hm(19, 30), ActivityCategory.SIGHTSEEING),
            ),
            expenses = listOf(
                SeedExpense("Villa in Canggu (4 nights)", 880.0, Currency.USD, ExpenseCategory.ACCOMMODATION, "Kabir", -50),
            ),
        ),
    )
}
