package com.cotapass.feature.trips.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.cotapass.feature.receipts.ui.formatEditorialUsd
import com.cotapass.feature.receipts.ui.formatMoney
import com.cotapass.feature.settings.domain.AppPreferences
import com.cotapass.feature.settings.domain.DisplayCurrency
import com.cotapass.feature.trips.domain.TripQuota
import com.cotapass.feature.trips.domain.convertUsdCents
import com.cotapass.feature.trips.domain.TravelMode
import com.cotapass.feature.trips.domain.Trip
import com.cotapass.feature.trips.domain.TripRepository
import com.cotapass.feature.trips.domain.quotaLimitUsdCents
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlin.math.roundToInt
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class TripEntryMode(val label: String) {
    AIR("Aérea"),
    LAND("Terrestre"),
}

data class TripCardQuota(
    val used: String,
    val limit: String,
    val remainder: String,
    val convertedUsed: String?,
    val convertedTax: String?,
    val excessFraction: Double,
)

data class TripListItem(
    val id: String,
    val title: String,
    val destination: String,
    val entryMode: TripEntryMode,
    val startsOnEpochDay: Long,
    val endsOnEpochDay: Long?,
    val currencyCode: String,
    val quotaProgress: Double = 0.0,
    val quotaExceeded: Boolean = false,
    val quotaCard: TripCardQuota? = null,
    val usagePercent: Long? = null,
) {
    val coverArt: TripCover? get() = cover
    val quotaProgressLabel: String get() = "${usagePercent ?: (quotaProgress * 100).roundToInt()}%"
}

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

class TripsListViewModel internal constructor(
    private val repository: TripRepository,
    private val quotaUsage: Flow<Map<String, Double>> = flowOf(emptyMap()),
    private val preferences: Flow<AppPreferences> = flowOf(AppPreferences()),
) : ViewModel() {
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
                combine(repository.observeAll(), quotaUsage, preferences) { trips, usage, prefs ->
                    trips.map { trip -> trip.toListItem(usage[trip.id]?.toLong() ?: 0L, prefs) }
                }.collect { trips ->
                    mutableState.update { it.copy(trips = trips, isLoading = false) }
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

private fun Trip.toListItem(usedCents: Long, preferences: AppPreferences): TripListItem {
    val limit = travelMode.quotaLimitUsdCents
    val quota = TripQuota(limit, usedCents, 0)
    val ratio = usedCents.toDouble() / limit
    return TripListItem(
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
        quotaProgress = ratio.coerceIn(0.0, 1.0),
        quotaExceeded = quota.excess > 0,
        quotaCard = TripCardQuota(
            used = formatEditorialUsd(usedCents),
            limit = formatEditorialUsd(limit).removeSuffix(".00"),
            remainder = formatEditorialUsd(if (quota.excess > 0) quota.excess else quota.available),
            convertedUsed = preferences.cardConversion(usedCents),
            convertedTax = preferences.cardConversion(quota.estimatedTax),
            excessFraction = if (usedCents == 0L) 0.0 else quota.excess.toDouble() / usedCents,
        ),
        usagePercent = kotlin.math.round(ratio * 100).toLong(),
    )
}

private fun AppPreferences.cardConversion(cents: Long): String? {
    val (rate, symbol) = when (displayCurrency) {
        DisplayCurrency.BRL -> brlRate to "R$"
        DisplayCurrency.EUR -> eurPerUsdTimesTenThousand to "€"
        DisplayCurrency.USD -> return null
    }
    return rate?.let { runCatching { formatMoney(symbol, convertUsdCents(cents, it), 2) }.getOrNull() }
}
