package com.cotapass.feature.trips.di

import com.cotapass.feature.trips.data.RoomTripRepository
import com.cotapass.feature.trips.domain.TripRepository
import org.koin.dsl.module

internal val tripsModule = module {
    single<TripRepository> { RoomTripRepository(get()) }
}
