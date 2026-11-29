package com.cotapass.feature.receipts.domain

import kotlinx.coroutines.flow.Flow

data class SavedReceiptFilter(
    val id: String,
    val name: String,
    val keyword: String,
    val minimumUsdCents: Long?,
)

internal interface ReceiptFiltersRepository {
    val filters: Flow<List<SavedReceiptFilter>>

    suspend fun add(filter: SavedReceiptFilter)

    suspend fun delete(id: String)
}
