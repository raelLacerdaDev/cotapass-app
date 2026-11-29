package com.cotapass.feature.trips.data

import com.cotapass.core.database.TripEntity
import com.cotapass.feature.trips.domain.TravelMode
import com.cotapass.feature.trips.domain.Trip
import com.cotapass.core.database.TravelMode as StoredTravelMode

internal fun TripEntity.toDomain(): Trip = Trip(
    id = id,
    title = title,
    destination = destination,
    travelMode = when (travelMode) {
        StoredTravelMode.AIR -> TravelMode.AIR
        StoredTravelMode.LAND -> TravelMode.LAND
    },
    startsOnEpochDay = startsOnEpochDay,
    endsOnEpochDay = endsOnEpochDay,
    baseCurrencyCode = baseCurrencyCode,
)

internal fun Trip.toEntity(): TripEntity = TripEntity(
    id = id,
    title = title,
    destination = destination,
    travelMode = when (travelMode) {
        TravelMode.AIR -> StoredTravelMode.AIR
        TravelMode.LAND -> StoredTravelMode.LAND
    },
    startsOnEpochDay = startsOnEpochDay,
    endsOnEpochDay = endsOnEpochDay,
    baseCurrencyCode = baseCurrencyCode,
)
