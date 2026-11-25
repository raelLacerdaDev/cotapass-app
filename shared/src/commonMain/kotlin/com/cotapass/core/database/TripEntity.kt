package com.cotapass.core.database

import androidx.room.Entity
import androidx.room.PrimaryKey

internal enum class TravelMode {
    AIR,
    LAND,
}

@Entity(tableName = "trips")
internal data class TripEntity(
    @PrimaryKey val id: String,
    val title: String,
    val destination: String,
    val travelMode: TravelMode,
    val startsOnEpochDay: Long,
    val endsOnEpochDay: Long?,
    val baseCurrencyCode: String,
)
