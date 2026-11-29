package com.cotapass.feature.trips.ui

import androidx.lifecycle.viewModelScope
import com.cotapass.feature.trips.domain.TravelMode
import com.cotapass.feature.trips.domain.Trip
import com.cotapass.feature.trips.domain.TripRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class TripsViewModelsTest {
    @Test
    fun formPreservesDraftOnValidationAndSavesOnlyOnce() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        val repository = MemoryTrips()
        val form = NewTripViewModel(repository, initialEntryMode = TripEntryMode.LAND)
        try {
            assertEquals(TripEntryMode.LAND, form.state.value.entryMode)
            form.onEvent(NewTripEvent.Save)
            assertNotNull(form.state.value.error)
            form.onEvent(NewTripEvent.TitleChanged("  Férias  "))
            form.onEvent(NewTripEvent.DestinationChanged("Assunção"))
            form.onEvent(NewTripEvent.StartDateChanged(20_000))
            form.onEvent(NewTripEvent.EndDateChanged(19_999))
            form.onEvent(NewTripEvent.Save)
            runCurrent()
            assertNotNull(form.state.value.error)
            assertEquals("  Férias  ", form.state.value.title)
            assertTrue(repository.trips.value.isEmpty())

            form.onEvent(NewTripEvent.EndDateChanged(null))
            form.onEvent(NewTripEvent.EntryModeChanged(TripEntryMode.AIR))
            form.onEvent(NewTripEvent.CurrencyChanged(TripCurrency.EUR))
            form.onEvent(NewTripEvent.Save)
            form.onEvent(NewTripEvent.Save)
            assertTrue(form.state.value.isSaving)
            runCurrent()

            val saved = repository.trips.value.single()
            assertEquals(NewTripEffect.Saved(saved.id), form.effects.first())
            assertEquals("Férias", saved.title)
            assertEquals(TravelMode.AIR, saved.travelMode)
            assertEquals("EUR", saved.baseCurrencyCode)
        } finally {
            form.viewModelScope.cancel()
            Dispatchers.resetMain()
        }
    }

    @Test
    fun listSearchesByTitleAndDestinationAndReflectsDeletion() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        val repository = MemoryTrips()
        val list = TripsListViewModel(repository)
        try {
            runCurrent()
            assertFalse(list.state.value.isLoading)
            assertTrue(list.state.value.trips.isEmpty())

            val trip = Trip("Férias", "Assunção", TravelMode.LAND, 20_000, null, "USD")
            repository.insert(trip)
            runCurrent()

            list.search(" FÉRIAS ")
            assertEquals(trip.id, list.state.value.visibleTrips.single().id)
            list.search("assunção")
            assertEquals(trip.id, list.state.value.visibleTrips.single().id)
            list.search("Lima")
            assertTrue(list.state.value.visibleTrips.isEmpty())
            assertEquals(trip.id, list.state.value.trips.single().id)

            list.search("")
            list.delete(trip.id)
            assertEquals(trip.id, list.state.value.deletingId)
            runCurrent()
            assertTrue(list.state.value.trips.isEmpty())
            assertEquals(null, list.state.value.deletingId)
        } finally {
            list.viewModelScope.cancel()
            Dispatchers.resetMain()
        }
    }

    private class MemoryTrips : TripRepository {
        val trips = MutableStateFlow<List<Trip>>(emptyList())

        override fun observeAll() = trips

        override suspend fun insert(trip: Trip) {
            trip.validateForWrite()
            trips.value += trip
        }

        override suspend fun update(trip: Trip): Boolean = error("Operação fora do teste.")

        override suspend fun delete(id: String): Boolean {
            val previous = trips.value
            trips.value = previous.filterNot { it.id == id }
            return trips.value.size < previous.size
        }
    }
}
