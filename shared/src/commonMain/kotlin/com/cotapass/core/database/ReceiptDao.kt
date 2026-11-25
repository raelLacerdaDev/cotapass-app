package com.cotapass.core.database

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
internal interface ReceiptDao {
    @Insert
    suspend fun insert(receipt: ReceiptEntity)

    @Update
    suspend fun update(receipt: ReceiptEntity): Int

    @Delete
    suspend fun delete(receipt: ReceiptEntity): Int

    @Query("SELECT * FROM receipts WHERE tripId = :tripId ORDER BY purchasedOnEpochDay DESC, id DESC")
    fun observeByTripId(tripId: String): Flow<List<ReceiptEntity>>
}
