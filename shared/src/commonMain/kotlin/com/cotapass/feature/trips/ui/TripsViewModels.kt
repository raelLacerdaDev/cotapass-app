package com.cotapass.feature.trips.ui

import org.koin.mp.KoinPlatform

object TripsViewModels {
    fun list(): TripsListViewModel = KoinPlatform.getKoin().get()

    fun form(): NewTripViewModel = KoinPlatform.getKoin().get()
}
