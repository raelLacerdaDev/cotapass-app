package com.cotapass.core.database

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
internal interface TripDao {
    @Insert
    suspend fun insert(trip: TripEntity)

    @Update
    suspend fun update(trip: TripEntity): Int

    @Delete
    suspend fun delete(trip: TripEntity): Int

    @Query("DELETE FROM trips WHERE id = :id")
    suspend fun deleteById(id: String): Int

    @Query("SELECT * FROM trips ORDER BY startsOnEpochDay DESC, id DESC")
    fun observeAll(): Flow<List<TripEntity>>
}
