package com.cotapass.feature.receipts.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.cotapass.feature.receipts.domain.Receipt
import com.cotapass.feature.receipts.domain.ReceiptClassification
import com.cotapass.feature.receipts.domain.ReceiptRepository
import com.cotapass.feature.trips.domain.TravelMode
import com.cotapass.feature.trips.domain.calculateTripQuota
import com.cotapass.feature.trips.ui.TripEntryMode
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class ReceiptQuotaImpact(
    val beforeUsed: String,
    val afterUsed: String,
    val beforeTax: String,
    val afterTax: String,
)

data class ReceiptDetailState(
    val receipt: ReceiptListItem? = null,
    val selected: ReceiptClassification? = null,
    val impact: ReceiptQuotaImpact? = null,
    val hasChanges: Boolean = false,
    val isLoading: Boolean = true,
    val loadError: String? = null,
    val isWorking: Boolean = false,
    val confirmDelete: Boolean = false,
    val message: String? = null,
    val actionError: String? = null,
)

sealed interface ReceiptDetailEvent {
    data class ClassificationChanged(val value: ReceiptClassification) : ReceiptDetailEvent
    data object Save : ReceiptDetailEvent
    data object RequestDelete : ReceiptDetailEvent
    data object CancelDelete : ReceiptDetailEvent
    data object ConfirmDelete : ReceiptDetailEvent
    data object Retry : ReceiptDetailEvent
}

sealed interface ReceiptDetailEffect {
    data object Deleted : ReceiptDetailEffect
}

class ReceiptDetailViewModel internal constructor(
    private val tripId: String,
    private val receiptId: String,
    mode: TripEntryMode,
    private val repository: ReceiptRepository,
) : ViewModel() {
    private val travelMode = when (mode) {
        TripEntryMode.AIR -> TravelMode.AIR
        TripEntryMode.LAND -> TravelMode.LAND
    }
    private val mutableState = MutableStateFlow(ReceiptDetailState())
    val state = mutableState.asStateFlow()
    private val channel = Channel<ReceiptDetailEffect>(Channel.BUFFERED)
    val effects = channel.receiveAsFlow()

    private var receipts = emptyList<Receipt>()
    private var draft: ReceiptClassification? = null
    private var observation: Job? = null

    init { observe() }

    fun onEvent(event: ReceiptDetailEvent) {
        val current = state.value
        if (current.isWorking) return
        when (event) {
            ReceiptDetailEvent.Retry -> observe()
            is ReceiptDetailEvent.ClassificationChanged -> if (current.receipt != null) {
                draft = event.value
                render(current.copy(message = null, actionError = null))
            }
            ReceiptDetailEvent.Save -> if (current.hasChanges) {
                val classification = requireNotNull(current.selected)
                write("Não foi possível salvar a classificação.") {
                    check(repository.reclassify(tripId, receiptId, classification))
                    receipts = receipts.map { if (it.id == receiptId) it.copy(classification = classification) else it }
                    draft = null
                    render(state.value.copy(message = "Classificação salva."))
                }
            }
            ReceiptDetailEvent.RequestDelete -> if (current.receipt != null) {
                mutableState.update { it.copy(confirmDelete = true) }
            }
            ReceiptDetailEvent.CancelDelete -> mutableState.update { it.copy(confirmDelete = false) }
            ReceiptDetailEvent.ConfirmDelete -> if (current.confirmDelete) {
                write("Não foi possível excluir a nota.") {
                    repository.delete(tripId, receiptId)
                    channel.send(ReceiptDetailEffect.Deleted)
                }
            }
        }
    }

    suspend fun loadPhoto(): ByteArray? = try {
        repository.readPhoto(tripId, receiptId)
    } catch (error: CancellationException) {
        throw error
    } catch (_: Exception) {
        null
    }

    private fun observe() {
        observation?.cancel()
        mutableState.update { it.copy(isLoading = true, loadError = null) }
        observation = viewModelScope.launch {
            try {
                repository.observeByTrip(tripId).collect { snapshot ->
                    receipts = snapshot
                    render(state.value.copy(isLoading = false))
                }
            } catch (error: CancellationException) {
                throw error
            } catch (_: Exception) {
                mutableState.update { it.copy(isLoading = false, receipt = null, loadError = "Não foi possível carregar a nota.") }
            }
        }
    }

    private fun render(current: ReceiptDetailState) {
        val receipt = receipts.firstOrNull { it.id == receiptId }
        val selected = receipt?.let { draft ?: it.classification }
        val changed = receipt != null && selected != receipt.classification
        val impact = if (receipt != null && selected != null) {
            quotaImpact(travelMode, receipts, receipt, selected)
        } else {
            null
        }
        mutableState.value = current.copy(
            receipt = receipt?.toListItem(),
            selected = selected,
            hasChanges = changed,
            impact = impact,
        )
    }

    private fun write(errorMessage: String, operation: suspend () -> Unit) {
        mutableState.update { it.copy(isWorking = true, confirmDelete = false, actionError = null, message = null) }
        viewModelScope.launch {
            try {
                operation()
            } catch (error: CancellationException) {
                throw error
            } catch (_: Exception) {
                mutableState.update { it.copy(actionError = errorMessage) }
            } finally {
                mutableState.update { it.copy(isWorking = false) }
            }
        }
    }
}

internal fun quotaImpact(
    mode: TravelMode,
    receipts: List<Receipt>,
    target: Receipt,
    selected: ReceiptClassification,
): ReceiptQuotaImpact? = try {
    val before = calculateTripQuota(mode, receipts)
    val after = if (selected == target.classification) before else calculateTripQuota(
        mode, receipts.map { if (it.id == target.id) it.copy(classification = selected) else it },
    )
    ReceiptQuotaImpact(
        beforeUsed = formatMoney("US$", before.subjectToQuota, 2),
        afterUsed = formatMoney("US$", after.subjectToQuota, 2),
        beforeTax = formatMoney("US$", before.estimatedTax, 2),
        afterTax = formatMoney("US$", after.estimatedTax, 2),
    )
} catch (_: IllegalArgumentException) {
    null
}
