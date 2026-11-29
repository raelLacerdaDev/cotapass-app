package com.cotapass.feature.receipts.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.cotapass.feature.receipts.domain.Receipt
import com.cotapass.feature.receipts.domain.ReceiptClassification
import com.cotapass.feature.receipts.domain.ReceiptCurrency
import com.cotapass.feature.receipts.domain.ReceiptFiltersRepository
import com.cotapass.feature.receipts.domain.SavedReceiptFilter
import com.cotapass.feature.receipts.domain.ReceiptRepository
import com.cotapass.feature.settings.domain.SettingsRepository
import com.cotapass.feature.trips.domain.TravelMode
import com.cotapass.feature.trips.ui.TripEntryMode
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class ReceiptListItem(
    val id: String,
    val merchant: String,
    val amountLabel: String,
    val classificationLabel: String,
    val purchaseDay: Long,
    val hasPhoto: Boolean,
    val classification: ReceiptClassification,
    val usdCents: Long,
    val currencyCode: String,
)

enum class ReceiptFilterMode(val label: String) {
    ALL("Todas"), QUOTA("Na cota"), PERSONAL("Uso pessoal"),
}

data class TripReceiptsState(
    val receipts: List<ReceiptListItem> = emptyList(),
    val isLoading: Boolean = true,
    val loadError: String? = null,
    val deletingId: String? = null,
    val deleteError: String? = null,
    val quota: QuotaSummary? = null,
    val quotaError: String? = null,
    val query: String = "",
    val filterMode: ReceiptFilterMode = ReceiptFilterMode.ALL,
    val savedFilters: List<SavedReceiptFilter> = emptyList(),
    val activeFilterId: String? = null,
    val filterError: String? = null,
) {
    val activeFilter: SavedReceiptFilter? get() = savedFilters.firstOrNull { it.id == activeFilterId }

    val visibleReceipts: List<ReceiptListItem>
        get() {
            val term = query.trim()
            val filter = activeFilter
            return receipts.filter { item ->
                item.matches(term) && if (filter != null) {
                    item.matches(filter.keyword) && (filter.minimumUsdCents?.let { item.usdCents >= it } ?: true)
                } else when (filterMode) {
                    ReceiptFilterMode.ALL -> true
                    ReceiptFilterMode.QUOTA -> item.classification == ReceiptClassification.QUOTA
                    ReceiptFilterMode.PERSONAL -> item.classification == ReceiptClassification.PERSONAL_USE_EXEMPT
                }
            }
        }
}

class TripReceiptsViewModel internal constructor(
    private val tripId: String,
    entryMode: TripEntryMode,
    private val repository: ReceiptRepository,
    private val settings: SettingsRepository,
    private val filters: ReceiptFiltersRepository,
) : ViewModel() {
    private val mutableState = MutableStateFlow(TripReceiptsState())
    val state: StateFlow<TripReceiptsState> = mutableState.asStateFlow()
    private var observation: Job? = null
    private val mode = if (entryMode == TripEntryMode.AIR) TravelMode.AIR else TravelMode.LAND

    init {
        retry()
    }

    fun retry() {
        observation?.cancel()
        mutableState.update { it.copy(isLoading = true, loadError = null) }
        observation = viewModelScope.launch {
            try {
                combine(repository.observeByTrip(tripId), settings.preferences, filters.filters) { receipts, prefs, saved ->
                    val quota = try {
                        buildQuotaSummary(mode, receipts, prefs)
                    } catch (_: IllegalArgumentException) {
                        null
                    }
                    TripReceiptsState(
                        receipts = receipts.map(Receipt::toListItem),
                        isLoading = false,
                        quota = quota,
                        quotaError = if (quota == null) "Não foi possível calcular a cota com os valores registrados." else null,
                        savedFilters = saved,
                    )
                }.collect { snapshot ->
                    mutableState.update {
                        it.copy(
                            receipts = snapshot.receipts,
                            isLoading = false,
                            quota = snapshot.quota,
                            quotaError = snapshot.quotaError,
                            savedFilters = snapshot.savedFilters,
                        )
                    }
                }
            } catch (error: CancellationException) {
                throw error
            } catch (_: Exception) {
                mutableState.update { it.copy(isLoading = false, loadError = "Não foi possível carregar as notas.") }
            }
        }
    }

    fun search(value: String) {
        mutableState.update { it.copy(query = value) }
    }

    fun selectMode(mode: ReceiptFilterMode) {
        mutableState.update { it.copy(filterMode = mode, activeFilterId = null, filterError = null) }
    }

    fun selectCustom(id: String) {
        mutableState.update { it.copy(filterMode = ReceiptFilterMode.ALL, activeFilterId = id, filterError = null) }
    }

    fun deleteFilter(id: String) {
        viewModelScope.launch {
            try {
                filters.delete(id)
                mutableState.update { if (it.activeFilterId == id) it.copy(activeFilterId = null, filterError = null) else it }
            } catch (error: CancellationException) {
                throw error
            } catch (_: Exception) {
                mutableState.update { it.copy(filterError = "Não foi possível excluir o filtro.") }
            }
        }
    }

    fun delete(id: String) {
        if (mutableState.value.deletingId != null) return
        mutableState.update { it.copy(deletingId = id, deleteError = null) }
        viewModelScope.launch {
            try {
                repository.delete(tripId, id)
            } catch (error: CancellationException) {
                throw error
            } catch (_: Exception) {
                mutableState.update { it.copy(deleteError = "Não foi possível excluir a nota.") }
            } finally {
                mutableState.update { it.copy(deletingId = null) }
            }
        }
    }

    suspend fun loadPhoto(id: String): ByteArray? = try {
        repository.readPhoto(tripId, id)
    } catch (error: CancellationException) {
        throw error
    } catch (_: Exception) {
        null
    }
}

private fun Receipt.toListItem(): ReceiptListItem {
    val fractionDigits = ReceiptCurrency.entries.firstOrNull { it.code == originalCurrencyCode }?.fractionDigits ?: 2
    return ReceiptListItem(
        id = id,
        merchant = merchantName,
        amountLabel = formatMoney(originalCurrencyCode, originalAmountMinor, fractionDigits),
        classificationLabel = classification.label,
        purchaseDay = purchasedOnEpochDay,
        hasPhoto = imagePath != null,
        classification = classification,
        usdCents = convertedAmountUsdCents,
        currencyCode = originalCurrencyCode,
    )
}

private fun ReceiptListItem.matches(term: String): Boolean =
    merchant.contains(term, ignoreCase = true) ||
        classificationLabel.contains(term, ignoreCase = true) ||
        currencyCode.contains(term, ignoreCase = true)
