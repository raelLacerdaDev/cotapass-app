package com.cotapass.feature.trips.di

import com.cotapass.core.database.ReceiptCategory
import com.cotapass.core.database.ReceiptDao
import com.cotapass.feature.settings.domain.SettingsRepository
import com.cotapass.feature.trips.data.RoomTripRepository
import com.cotapass.feature.trips.domain.TripRepository
import com.cotapass.feature.trips.ui.NewTripViewModel
import com.cotapass.feature.trips.ui.TripEntryMode
import com.cotapass.feature.trips.ui.TripsListViewModel
import kotlinx.coroutines.flow.map
import org.koin.dsl.module

internal val tripsModule = module {
    single<TripRepository> { RoomTripRepository(get(), get()) }
    factory {
        val usage = get<ReceiptDao>().observeQuotaTotals(ReceiptCategory.QUOTA)
            .map { rows -> rows.associate { it.tripId to it.cents } }
        TripsListViewModel(get(), usage, get<SettingsRepository>().preferences)
    }
    factory { (entryMode: TripEntryMode) -> NewTripViewModel(get(), entryMode) }
}
