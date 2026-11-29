package com.cotapass.feature.trips.di

import com.cotapass.feature.trips.data.RoomTripRepository
import com.cotapass.feature.trips.domain.TripRepository
import com.cotapass.feature.trips.ui.NewTripViewModel
import com.cotapass.feature.trips.ui.TripEntryMode
import com.cotapass.feature.trips.ui.TripsListViewModel
import org.koin.dsl.module

internal val tripsModule = module {
    single<TripRepository> { RoomTripRepository(get(), get()) }
    factory { TripsListViewModel(get()) }
    factory { (entryMode: TripEntryMode) -> NewTripViewModel(get(), entryMode) }
}
