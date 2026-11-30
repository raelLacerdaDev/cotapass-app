package com.cotapass.feature.receipts.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.cotapass.core.platform.MAX_RECEIPT_PHOTO_BYTES
import com.cotapass.feature.receipts.domain.Receipt
import com.cotapass.feature.receipts.domain.ReceiptClassification
import com.cotapass.feature.receipts.domain.ReceiptCurrency
import com.cotapass.feature.receipts.domain.ReceiptRepository
import com.cotapass.feature.receipts.domain.ReceiptScanner
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch

enum class ScannerPhase {
    PICK_PHOTO, READING, REVIEW, SAVING, SAVED,
}

data class ReceiptScannerState(
    val phase: ScannerPhase = ScannerPhase.PICK_PHOTO,
    val photoRevision: Int = 0,
    val merchant: String = "",
    val originalAmount: String = "",
    val currency: ReceiptCurrency = ReceiptCurrency.USD,
    val usdAmount: String = "",
    val classification: ReceiptClassification = ReceiptClassification.QUOTA,
    val purchaseDay: Long,
    val error: String? = null,
) {
    val isBusy: Boolean
        get() = phase == ScannerPhase.READING || phase == ScannerPhase.SAVING || phase == ScannerPhase.SAVED

    val canReview: Boolean
        get() = phase == ScannerPhase.REVIEW || phase == ScannerPhase.SAVING || phase == ScannerPhase.SAVED
}

sealed interface ReceiptScannerEvent {
    data class PhotoSelected(val bytes: ByteArray) : ReceiptScannerEvent
    data object ImportFailed : ReceiptScannerEvent
    data object CancelReading : ReceiptScannerEvent
    data class MerchantChanged(val value: String) : ReceiptScannerEvent
    data class AmountChanged(val value: String) : ReceiptScannerEvent
    data class CurrencyChanged(val value: ReceiptCurrency) : ReceiptScannerEvent
    data class UsdAmountChanged(val value: String) : ReceiptScannerEvent
    data class ClassificationChanged(val value: ReceiptClassification) : ReceiptScannerEvent
    data class DateChanged(val day: Long) : ReceiptScannerEvent
    data object Save : ReceiptScannerEvent
}

sealed interface ReceiptScannerEffect {
    data class Saved(val receiptId: String) : ReceiptScannerEffect
}

class ReceiptScannerViewModel internal constructor(
    private val tripId: String,
    initialCurrency: String,
    todayEpochDay: Long,
    private val repository: ReceiptRepository,
    private val scanner: ReceiptScanner,
) : ViewModel() {
    private val mutableState = MutableStateFlow(
        ReceiptScannerState(
            currency = ReceiptCurrency.entries.firstOrNull { it.code == initialCurrency } ?: ReceiptCurrency.USD,
            purchaseDay = todayEpochDay,
        ),
    )
    val state: StateFlow<ReceiptScannerState> = mutableState.asStateFlow()
    private val effectChannel = Channel<ReceiptScannerEffect>(Channel.BUFFERED)
    val effects: Flow<ReceiptScannerEffect> = effectChannel.receiveAsFlow()
    private var photo: ByteArray? = null
    private var scanJob: Job? = null

    fun photoBytes(): ByteArray? = photo?.copyOf()

    fun onEvent(event: ReceiptScannerEvent) {
        val current = mutableState.value
        if (event == ReceiptScannerEvent.CancelReading && current.phase == ScannerPhase.READING) {
            scanJob?.cancel()
            mutableState.value = current.copy(
                phase = ScannerPhase.REVIEW,
                error = "Leitura cancelada. Preencha os campos manualmente.",
            )
            return
        }
        if (current.isBusy) return
        val draft = current.copy(error = null)
        if (event is ReceiptScannerEvent.PhotoSelected) {
            scan(event.bytes, draft)
            return
        }
        if (event == ReceiptScannerEvent.ImportFailed) {
            mutableState.value = draft.copy(error = "Não foi possível abrir a foto. Selecione uma imagem de até 12 MB.")
            return
        }
        if (!draft.canReview) return

        mutableState.value = when (event) {
            is ReceiptScannerEvent.MerchantChanged -> draft.copy(merchant = event.value)
            is ReceiptScannerEvent.AmountChanged -> draft.copy(originalAmount = event.value, usdAmount = "")
            is ReceiptScannerEvent.CurrencyChanged -> draft.copy(currency = event.value, usdAmount = "")
            is ReceiptScannerEvent.UsdAmountChanged -> draft.copy(usdAmount = event.value)
            is ReceiptScannerEvent.ClassificationChanged -> draft.copy(classification = event.value)
            ReceiptScannerEvent.CancelReading -> return
            is ReceiptScannerEvent.DateChanged -> draft.copy(purchaseDay = event.day)
            ReceiptScannerEvent.Save -> {
                save(draft)
                return
            }
        }
    }

    private fun scan(bytes: ByteArray, draft: ReceiptScannerState) {
        if (bytes.isEmpty() || bytes.size > MAX_RECEIPT_PHOTO_BYTES) {
            onEvent(ReceiptScannerEvent.ImportFailed)
            return
        }
        val selected = bytes.copyOf()
        photo = selected
        val reading = draft.copy(
            phase = ScannerPhase.READING,
            photoRevision = draft.photoRevision + 1,
            merchant = "",
            originalAmount = "",
            usdAmount = "",
            classification = ReceiptClassification.QUOTA,
        )
        mutableState.value = reading
        scanJob = viewModelScope.launch {
            try {
                val suggestion = scanner.scan(selected, reading.currency)
                ensureActive()
                val message = when {
                    suggestion.merchantName.isBlank() && suggestion.originalAmountText.isBlank() ->
                        "Não foi possível sugerir os dados da nota. Preencha os campos manualmente."
                    suggestion.merchantName.isBlank() || suggestion.originalAmountText.isBlank() ->
                        "Confira a sugestão e preencha os campos que faltam."
                    else -> null
                }
                mutableState.value = reading.copy(
                    phase = ScannerPhase.REVIEW,
                    merchant = suggestion.merchantName,
                    originalAmount = suggestion.originalAmountText,
                    error = message,
                )
            } catch (error: CancellationException) {
                throw error
            } catch (_: Exception) {
                ensureActive()
                mutableState.value = reading.copy(
                    phase = ScannerPhase.REVIEW,
                    error = "A leitura da foto falhou. Preencha os campos manualmente.",
                )
            }
        }
    }

    private fun save(draft: ReceiptScannerState) {
        val selected = photo ?: return
        val receipt = try {
            draft.toReceipt(tripId)
        } catch (error: IllegalArgumentException) {
            mutableState.value = draft.copy(error = error.message)
            return
        }

        mutableState.value = draft.copy(phase = ScannerPhase.SAVING)
        viewModelScope.launch {
            try {
                repository.insert(receipt, selected)
                mutableState.value = draft.copy(phase = ScannerPhase.SAVED)
                effectChannel.send(ReceiptScannerEffect.Saved(receipt.id))
            } catch (error: CancellationException) {
                throw error
            } catch (_: Exception) {
                mutableState.value = draft.copy(error = "Não foi possível gravar a nota. Confira a viagem e tente novamente.")
            }
        }
    }
}

private fun ReceiptScannerState.toReceipt(tripId: String): Receipt {
    val amount = parseMinorUnits(originalAmount, currency.fractionDigits)
    require(amount != null) {
        if (currency.fractionDigits == 0) "Informe o valor original em ienes inteiros."
        else "Informe um valor original positivo com até duas casas decimais."
    }
    val usd = if (currency == ReceiptCurrency.USD) amount else parseMinorUnits(usdAmount, 2)
    require(usd != null) { "Informe o equivalente em USD com até duas casas decimais." }
    return Receipt(
        tripId = tripId,
        merchantName = merchant.trim(),
        originalAmountMinor = amount,
        originalCurrencyCode = currency.code,
        convertedAmountUsdCents = usd,
        classification = classification,
        purchasedOnEpochDay = purchaseDay,
    ).also { it.validateForWrite() }
}

private val decimalAmount = Regex("([0-9]+)(?:[,.]([0-9]{1,2}))?")

internal fun parseMinorUnits(input: String, digits: Int): Long? {
    val parts = decimalAmount.matchEntire(input.trim())?.groupValues ?: return null
    val fraction = parts[2]
    if (fraction.length > digits) return null
    val scaled = parts[1].trimStart('0') + fraction.padEnd(digits, '0')
    return scaled.toLongOrNull()?.takeIf { it > 0 }
}
