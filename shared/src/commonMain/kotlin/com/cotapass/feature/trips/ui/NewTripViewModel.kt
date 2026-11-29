package com.cotapass.feature.trips.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.cotapass.feature.trips.domain.TravelMode
import com.cotapass.feature.trips.domain.Trip
import com.cotapass.feature.trips.domain.TripRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch

enum class TripCurrency {
    USD, EUR, GBP, JPY;

    val code: String get() = name
}

data class NewTripState(
    val title: String = "",
    val destination: String = "",
    val entryMode: TripEntryMode = TripEntryMode.AIR,
    val currency: TripCurrency = TripCurrency.USD,
    val startsOnEpochDay: Long? = null,
    val endsOnEpochDay: Long? = null,
    val isSaving: Boolean = false,
    val error: String? = null,
)

sealed interface NewTripEvent {
    data class TitleChanged(val value: String) : NewTripEvent
    data class DestinationChanged(val value: String) : NewTripEvent
    data class EntryModeChanged(val value: TripEntryMode) : NewTripEvent
    data class CurrencyChanged(val value: TripCurrency) : NewTripEvent
    data class StartDateChanged(val epochDay: Long) : NewTripEvent
    data class EndDateChanged(val epochDay: Long?) : NewTripEvent
    data object Save : NewTripEvent
}

sealed interface NewTripEffect {
    data class Saved(val tripId: String) : NewTripEffect
}

class NewTripViewModel internal constructor(
    private val repository: TripRepository,
    initialEntryMode: TripEntryMode = TripEntryMode.AIR,
) : ViewModel() {
    private val mutableState = MutableStateFlow(NewTripState(entryMode = initialEntryMode))
    val state: StateFlow<NewTripState> = mutableState.asStateFlow()
    private val effectChannel = Channel<NewTripEffect>(Channel.BUFFERED)
    val effects: Flow<NewTripEffect> = effectChannel.receiveAsFlow()

    fun onEvent(event: NewTripEvent) {
        val current = mutableState.value
        if (current.isSaving) return
        val draft = current.copy(error = null)
        mutableState.value = when (event) {
            is NewTripEvent.TitleChanged -> draft.copy(title = event.value)
            is NewTripEvent.DestinationChanged -> draft.copy(destination = event.value)
            is NewTripEvent.EntryModeChanged -> draft.copy(entryMode = event.value)
            is NewTripEvent.CurrencyChanged -> draft.copy(currency = event.value)
            is NewTripEvent.StartDateChanged -> draft.copy(startsOnEpochDay = event.epochDay)
            is NewTripEvent.EndDateChanged -> draft.copy(endsOnEpochDay = event.epochDay)
            NewTripEvent.Save -> {
                save(draft)
                return
            }
        }
    }

    private fun save(draft: NewTripState) {
        val start = draft.startsOnEpochDay
        if (start == null) {
            mutableState.value = draft.copy(error = "Selecione a data de início da viagem.")
            return
        }
        val trip = Trip(
            title = draft.title.trim(),
            destination = draft.destination.trim(),
            travelMode = when (draft.entryMode) {
                TripEntryMode.AIR -> TravelMode.AIR
                TripEntryMode.LAND -> TravelMode.LAND
            },
            startsOnEpochDay = start,
            endsOnEpochDay = draft.endsOnEpochDay,
            baseCurrencyCode = draft.currency.code,
        )
        mutableState.value = draft.copy(isSaving = true)
        viewModelScope.launch {
            try {
                repository.insert(trip)
                effectChannel.send(NewTripEffect.Saved(trip.id))
            } catch (error: CancellationException) {
                throw error
            } catch (error: IllegalArgumentException) {
                mutableState.value = draft.copy(error = error.message)
            } catch (_: Exception) {
                mutableState.value = draft.copy(error = "Não foi possível salvar a viagem. Tente novamente.")
            }
        }
    }
}
