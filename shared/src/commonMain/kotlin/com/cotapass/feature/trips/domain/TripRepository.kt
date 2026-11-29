package com.cotapass.feature.trips.domain

import kotlinx.coroutines.flow.Flow

internal interface TripRepository {
    fun observeAll(): Flow<List<Trip>>

    suspend fun insert(trip: Trip)

    suspend fun update(trip: Trip): Boolean

    suspend fun delete(id: String): Boolean
}
