package com.cotapass.feature.trips.ui

import org.koin.core.parameter.parametersOf
import org.koin.mp.KoinPlatform

object TripsViewModels {
    fun list(): TripsListViewModel = KoinPlatform.getKoin().get()

    fun form(entryMode: TripEntryMode): NewTripViewModel = KoinPlatform.getKoin().get { parametersOf(entryMode) }
}
