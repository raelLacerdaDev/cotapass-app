package com.cotapass.feature.trips.ui

import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory

class IosTripsScope(initialEntryMode: TripEntryMode) {
    private val store = ViewModelStore()
    private val provider = ViewModelProvider.create(
        store = store,
        factory = viewModelFactory {
            initializer { TripsViewModels.list() }
            initializer { TripsViewModels.form(initialEntryMode) }
        },
    )

    fun list(): TripsListViewModel = provider[TripsListViewModel::class]

    fun form(): NewTripViewModel = provider[NewTripViewModel::class]

    fun close() {
        store.clear()
    }
}
