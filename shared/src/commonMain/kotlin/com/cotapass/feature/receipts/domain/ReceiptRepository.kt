package com.cotapass.feature.receipts.domain

import kotlinx.coroutines.flow.Flow

internal interface ReceiptRepository {
    fun observeByTrip(tripId: String): Flow<List<Receipt>>

    suspend fun insert(receipt: Receipt, photo: ByteArray)

    suspend fun reclassify(tripId: String, id: String, classification: ReceiptClassification): Boolean

    suspend fun delete(tripId: String, id: String): Boolean

    suspend fun readPhoto(tripId: String, id: String): ByteArray?
}
