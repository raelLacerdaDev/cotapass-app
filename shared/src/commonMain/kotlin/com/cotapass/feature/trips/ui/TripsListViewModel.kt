package com.cotapass.feature.trips.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.cotapass.feature.trips.domain.TravelMode
import com.cotapass.feature.trips.domain.Trip
import com.cotapass.feature.trips.domain.TripRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class TripEntryMode(val label: String) {
    AIR("Aérea"),
    LAND("Terrestre"),
}

data class TripListItem(
    val id: String,
    val title: String,
    val destination: String,
    val entryMode: TripEntryMode,
    val startsOnEpochDay: Long,
    val endsOnEpochDay: Long?,
    val currencyCode: String,
)

data class TripsListState(
    val trips: List<TripListItem> = emptyList(),
    val query: String = "",
    val isLoading: Boolean = true,
    val loadError: String? = null,
    val deleteError: String? = null,
    val deletingId: String? = null,
) {
    val visibleTrips: List<TripListItem>
        get() {
            val term = query.trim()
            if (term.isEmpty()) return trips
            return trips.filter { trip ->
                trip.title.contains(term, ignoreCase = true) ||
                    trip.destination.contains(term, ignoreCase = true)
            }
        }
}

class TripsListViewModel internal constructor(private val repository: TripRepository) : ViewModel() {
    private val mutableState = MutableStateFlow(TripsListState())
    val state: StateFlow<TripsListState> = mutableState.asStateFlow()
    private var observation: Job? = null

    init {
        retry()
    }

    fun search(query: String) {
        mutableState.update { it.copy(query = query) }
    }

    fun retry() {
        observation?.cancel()
        mutableState.update { it.copy(isLoading = true, loadError = null) }
        observation = viewModelScope.launch {
            try {
                repository.observeAll().collect { trips ->
                    mutableState.update { it.copy(trips = trips.map(Trip::toListItem), isLoading = false) }
                }
            } catch (error: CancellationException) {
                throw error
            } catch (_: Exception) {
                mutableState.update {
                    it.copy(isLoading = false, loadError = "Não foi possível carregar as viagens.")
                }
            }
        }
    }

    fun delete(id: String) {
        if (mutableState.value.deletingId != null) return
        mutableState.update { it.copy(deletingId = id, deleteError = null) }
        viewModelScope.launch {
            try {
                repository.delete(id)
            } catch (error: CancellationException) {
                throw error
            } catch (_: Exception) {
                mutableState.update { it.copy(deleteError = "Não foi possível excluir a viagem.") }
            } finally {
                mutableState.update { it.copy(deletingId = null) }
            }
        }
    }
}

private fun Trip.toListItem() = TripListItem(
    id = id,
    title = title,
    destination = destination,
    entryMode = when (travelMode) {
        TravelMode.AIR -> TripEntryMode.AIR
        TravelMode.LAND -> TripEntryMode.LAND
    },
    startsOnEpochDay = startsOnEpochDay,
    endsOnEpochDay = endsOnEpochDay,
    currencyCode = baseCurrencyCode,
)
