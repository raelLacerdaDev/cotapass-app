package com.cotapass.feature.receipts.data

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import com.cotapass.feature.receipts.domain.ReceiptFiltersRepository
import com.cotapass.feature.receipts.domain.SavedReceiptFilter
import kotlinx.coroutines.flow.map

internal class DataStoreReceiptFilters(private val store: DataStore<Preferences>) : ReceiptFiltersRepository {
    override val filters = store.data.map { preferences ->
        preferences[ids].orEmpty().mapNotNull { id ->
            val name = preferences[nameKey(id)] ?: return@mapNotNull null
            SavedReceiptFilter(id, name, preferences[keywordKey(id)].orEmpty(), preferences[minimumKey(id)])
        }.sortedWith(compareBy({ it.name.lowercase() }, { it.id }))
    }

    override suspend fun add(filter: SavedReceiptFilter) {
        store.edit { preferences ->
            val id = filter.id
            preferences[ids] = preferences[ids].orEmpty() + id
            preferences[nameKey(id)] = filter.name
            preferences[keywordKey(id)] = filter.keyword
            val minimum = filter.minimumUsdCents
            if (minimum == null) preferences.remove(minimumKey(id)) else preferences[minimumKey(id)] = minimum
        }
    }

    override suspend fun delete(id: String) {
        store.edit { preferences ->
            preferences[ids] = preferences[ids].orEmpty() - id
            preferences.remove(nameKey(id))
            preferences.remove(keywordKey(id))
            preferences.remove(minimumKey(id))
        }
    }

    private companion object {
        val ids = stringSetPreferencesKey("receipt_filter_ids")
        fun nameKey(id: String) = stringPreferencesKey("receipt_filter_name_$id")
        fun keywordKey(id: String) = stringPreferencesKey("receipt_filter_keyword_$id")
        fun minimumKey(id: String) = longPreferencesKey("receipt_filter_min_usd_$id")
    }
}
