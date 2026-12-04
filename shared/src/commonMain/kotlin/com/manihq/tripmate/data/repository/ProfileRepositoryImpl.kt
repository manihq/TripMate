package com.manihq.tripmate.data.repository

import app.cash.sqldelight.coroutines.asFlow
import app.cash.sqldelight.coroutines.mapToList
import com.manihq.tripmate.core.AppResult
import com.manihq.tripmate.core.DispatcherProvider
import com.manihq.tripmate.data.local.dbCall
import com.manihq.tripmate.data.local.mapDatabaseErrors
import com.manihq.tripmate.database.TripMateDatabase
import com.manihq.tripmate.domain.model.Currency
import com.manihq.tripmate.domain.model.ThemeMode
import com.manihq.tripmate.domain.model.UserProfile
import com.manihq.tripmate.domain.repository.ProfileRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

/** Stores the profile as key/value rows in PreferenceEntity. */
class ProfileRepositoryImpl(
    private val database: TripMateDatabase,
    private val dispatchers: DispatcherProvider,
) : ProfileRepository {

    private val queries = database.preferenceEntityQueries

    override fun observeProfile(): Flow<UserProfile> =
        queries.selectAll().asFlow().mapToList(dispatchers.io)
            .map { rows -> rows.associate { it.pref_key to it.pref_value }.toProfile() }
            .distinctUntilChanged()
            .mapDatabaseErrors()

    override suspend fun updateProfile(transform: (UserProfile) -> UserProfile): AppResult<UserProfile> =
        dbCall(dispatchers.io) {
            database.transactionWithResult {
                val current = queries.selectAll().executeAsList().associate { it.pref_key to it.pref_value }.toProfile()
                val updated = transform(current).let { it.copy(name = it.name.trim().take(MAX_NAME_LENGTH)) }
                queries.put(KEY_NAME, updated.name)
                queries.put(KEY_CURRENCY, updated.homeCurrency.code)
                queries.put(KEY_THEME, updated.themeMode.name)
                queries.put(KEY_NOTIFICATIONS, updated.notificationsEnabled.toString())
                queries.put(KEY_ONBOARDED, updated.hasCompletedOnboarding.toString())
                updated
            }
        }

    private fun Map<String, String>.toProfile() = UserProfile(
        name = this[KEY_NAME].orEmpty(),
        homeCurrency = this[KEY_CURRENCY]?.let(Currency::fromCode) ?: Currency.USD,
        themeMode = ThemeMode.entries.firstOrNull { it.name == this[KEY_THEME] } ?: ThemeMode.SYSTEM,
        notificationsEnabled = this[KEY_NOTIFICATIONS]?.toBooleanStrictOrNull() ?: false,
        hasCompletedOnboarding = this[KEY_ONBOARDED]?.toBooleanStrictOrNull() ?: false,
    )

    companion object {
        const val MAX_NAME_LENGTH = 40
        private const val KEY_NAME = "profile_name"
        private const val KEY_CURRENCY = "profile_currency"
        private const val KEY_THEME = "profile_theme"
        private const val KEY_NOTIFICATIONS = "profile_notifications"
        private const val KEY_ONBOARDED = "profile_onboarded"
    }
}
