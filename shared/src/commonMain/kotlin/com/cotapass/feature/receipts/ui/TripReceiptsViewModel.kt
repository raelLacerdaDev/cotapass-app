package com.cotapass.feature.receipts.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.cotapass.feature.receipts.domain.Receipt
import com.cotapass.feature.receipts.domain.ReceiptCurrency
import com.cotapass.feature.receipts.domain.ReceiptRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class ReceiptListItem(
    val id: String,
    val merchant: String,
    val amountLabel: String,
    val classificationLabel: String,
    val purchaseDay: Long,
    val hasPhoto: Boolean,
)

data class TripReceiptsState(
    val receipts: List<ReceiptListItem> = emptyList(),
    val isLoading: Boolean = true,
    val loadError: String? = null,
    val deletingId: String? = null,
    val deleteError: String? = null,
)

class TripReceiptsViewModel internal constructor(
    private val tripId: String,
    private val repository: ReceiptRepository,
) : ViewModel() {
    private val mutableState = MutableStateFlow(TripReceiptsState())
    val state: StateFlow<TripReceiptsState> = mutableState.asStateFlow()
    private var observation: Job? = null

    init {
        retry()
    }

    fun retry() {
        observation?.cancel()
        mutableState.update { it.copy(isLoading = true, loadError = null) }
        observation = viewModelScope.launch {
            try {
                repository.observeByTrip(tripId).collect { receipts ->
                    mutableState.update {
                        it.copy(receipts = receipts.map(Receipt::toListItem), isLoading = false)
                    }
                }
            } catch (error: CancellationException) {
                throw error
            } catch (_: Exception) {
                mutableState.update { it.copy(isLoading = false, loadError = "Não foi possível carregar as notas.") }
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
    val text = originalAmountMinor.toString()
    val digits = text.removePrefix("-").padStart(fractionDigits + 1, '0')
    val amount = if (fractionDigits == 0) digits else "${digits.dropLast(fractionDigits)},${digits.takeLast(fractionDigits)}"
    val sign = if (originalAmountMinor < 0) "-" else ""
    return ReceiptListItem(
        id = id,
        merchant = merchantName,
        amountLabel = "$originalCurrencyCode $sign$amount",
        classificationLabel = classification.label,
        purchaseDay = purchasedOnEpochDay,
        hasPhoto = imagePath != null,
    )
}
