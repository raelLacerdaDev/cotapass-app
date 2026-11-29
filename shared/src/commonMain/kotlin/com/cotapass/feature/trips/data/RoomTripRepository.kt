package com.cotapass.feature.trips.data

import com.cotapass.core.database.TripDao
import com.cotapass.core.platform.ReceiptPhotos
import com.cotapass.feature.trips.domain.Trip
import com.cotapass.feature.trips.domain.TripRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map

internal class RoomTripRepository(
    private val tripDao: TripDao,
    private val photos: ReceiptPhotos,
) : TripRepository {
    override fun observeAll(): Flow<List<Trip>> = flow {
        photos.collectOrphans()
        emitAll(tripDao.observeAll().map { entities -> entities.map { it.toDomain() } })
    }

    override suspend fun insert(trip: Trip) {
        trip.validateForWrite()
        tripDao.insert(trip.toEntity())
    }

    override suspend fun update(trip: Trip): Boolean {
        trip.validateForWrite()
        return tripDao.update(trip.toEntity()) > 0
    }

    override suspend fun delete(id: String): Boolean = photos.mutate { tripDao.deleteById(id) > 0 }
}
