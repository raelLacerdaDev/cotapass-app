package com.cotapass.feature.settings.data

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import com.cotapass.feature.settings.domain.OfficialPtaxQuote
import com.cotapass.feature.settings.domain.OfficialPtaxRepository
import kotlinx.datetime.LocalDate
import kotlin.time.Clock
import kotlin.time.Instant

internal class DataStoreOfficialPtaxRepository(
    private val store: DataStore<Preferences>,
    private val source: PtaxClosingSource,
    private val now: () -> Instant = Clock.System::now,
) : OfficialPtaxRepository {
    override suspend fun refresh(requestedEpochDay: Long): OfficialPtaxQuote? {
        val closing = source.closingOnOrBefore(LocalDate.fromEpochDays(requestedEpochDay)) ?: return null
        val quote = OfficialPtaxQuote(closing.rateScaled, closing.referenceDay.toEpochDays(), now().toEpochMilliseconds())
        store.edit { preferences ->
            preferences[OFFICIAL_RATE] = quote.brlPerUsdTimesTenThousand
            preferences[OFFICIAL_DAY] = quote.referenceEpochDay
            preferences[OFFICIAL_UPDATED_AT] = quote.updatedAtEpochMillis
        }
        return quote
    }
}

internal fun Preferences.officialPtaxQuote(): OfficialPtaxQuote? {
    val rate = this[OFFICIAL_RATE]?.takeIf { it > 0 } ?: return null
    val day = this[OFFICIAL_DAY] ?: return null
    val updatedAt = this[OFFICIAL_UPDATED_AT] ?: return null
    return OfficialPtaxQuote(rate, day, updatedAt)
}

private val OFFICIAL_RATE = longPreferencesKey("official_ptax_rate_scaled")
private val OFFICIAL_DAY = longPreferencesKey("official_ptax_reference_epoch_day")
private val OFFICIAL_UPDATED_AT = longPreferencesKey("official_ptax_updated_at_epoch_millis")
