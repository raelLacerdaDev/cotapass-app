package com.cotapass.core.database

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

internal data class ReceiptQuotaTotal(val tripId: String, val cents: Double)

@Dao
internal interface ReceiptDao {
    @Insert
    suspend fun insert(receipt: ReceiptEntity)

    @Update
    suspend fun update(receipt: ReceiptEntity): Int

    @Delete
    suspend fun delete(receipt: ReceiptEntity): Int

    @Query("SELECT * FROM receipts WHERE tripId = :tripId AND id = :id")
    suspend fun findByTripAndId(tripId: String, id: String): ReceiptEntity?

    @Query("UPDATE receipts SET category = :category WHERE tripId = :tripId AND id = :id")
    suspend fun updateCategory(tripId: String, id: String, category: ReceiptCategory): Int

    @Query("DELETE FROM receipts WHERE tripId = :tripId AND id = :id")
    suspend fun deleteByTripAndId(tripId: String, id: String): Int

    @Query("SELECT imagePath FROM receipts WHERE imagePath IS NOT NULL")
    suspend fun photoPaths(): List<String>

    @Query("SELECT tripId, TOTAL(convertedAmountUsdCents) AS cents FROM receipts WHERE category = :category GROUP BY tripId")
    fun observeQuotaTotals(category: ReceiptCategory): Flow<List<ReceiptQuotaTotal>>

    @Query("SELECT * FROM receipts WHERE tripId = :tripId ORDER BY purchasedOnEpochDay DESC, id DESC")
    fun observeByTripId(tripId: String): Flow<List<ReceiptEntity>>
}
