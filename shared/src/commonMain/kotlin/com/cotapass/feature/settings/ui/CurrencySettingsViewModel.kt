package com.cotapass.feature.settings.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.cotapass.feature.settings.domain.DisplayCurrency
import com.cotapass.feature.settings.domain.ManualPtaxQuote
import com.cotapass.feature.settings.domain.SettingsRepository
import com.cotapass.feature.settings.domain.formatExchangeRate
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch

data class CurrencySettingsState(
    val currency: DisplayCurrency = DisplayCurrency.BRL,
    val rateInput: String = "",
    val eurRateInput: String = "",
    val referenceEpochDay: Long? = null,
    val isLoading: Boolean = true,
    val loadError: String? = null,
    val isSaving: Boolean = false,
    val error: String? = null,
)

sealed interface CurrencySettingsEvent {
    data class CurrencyChanged(val value: DisplayCurrency) : CurrencySettingsEvent
    data class EurRateChanged(val value: String) : CurrencySettingsEvent
    data class RateChanged(val value: String) : CurrencySettingsEvent
    data class DateChanged(val epochDay: Long) : CurrencySettingsEvent
    data object ClearQuote : CurrencySettingsEvent
    data object Retry : CurrencySettingsEvent
    data class Save(val todayEpochDay: Long) : CurrencySettingsEvent
}

sealed interface CurrencySettingsEffect {
    data object Saved : CurrencySettingsEffect
}

class CurrencySettingsViewModel internal constructor(private val repository: SettingsRepository) : ViewModel() {
    private val mutableState = MutableStateFlow(CurrencySettingsState())
    val state: StateFlow<CurrencySettingsState> = mutableState.asStateFlow()
    private val effectChannel = Channel<CurrencySettingsEffect>(Channel.BUFFERED)
    val effects: Flow<CurrencySettingsEffect> = effectChannel.receiveAsFlow()

    init {
        load()
    }

    fun onEvent(event: CurrencySettingsEvent) {
        val current = mutableState.value
        if (current.isLoading || current.isSaving) return
        if (event == CurrencySettingsEvent.Retry) {
            if (current.loadError != null) load()
            return
        }
        if (current.loadError != null) return

        val draft = current.copy(error = null)
        mutableState.value = when (event) {
            is CurrencySettingsEvent.CurrencyChanged -> draft.copy(currency = event.value)
            is CurrencySettingsEvent.EurRateChanged -> draft.copy(eurRateInput = event.value)
            is CurrencySettingsEvent.RateChanged -> draft.copy(rateInput = event.value)
            is CurrencySettingsEvent.DateChanged -> draft.copy(referenceEpochDay = event.epochDay)
            CurrencySettingsEvent.ClearQuote -> draft.copy(rateInput = "", referenceEpochDay = null)
            CurrencySettingsEvent.Retry -> return
            is CurrencySettingsEvent.Save -> {
                save(draft, event.todayEpochDay)
                return
            }
        }
    }

    private fun load() {
        mutableState.value = CurrencySettingsState()
        viewModelScope.launch {
            try {
                val saved = repository.preferences.first()
                mutableState.value = CurrencySettingsState(
                    currency = saved.displayCurrency,
                    rateInput = saved.manualPtax?.rateText.orEmpty(),
                    eurRateInput = saved.eurPerUsdTimesTenThousand?.formatExchangeRate().orEmpty(),
                    referenceEpochDay = saved.manualPtax?.referenceEpochDay,
                    isLoading = false,
                )
            } catch (error: CancellationException) {
                throw error
            } catch (_: Exception) {
                mutableState.value = CurrencySettingsState(isLoading = false, loadError = "Não foi possível carregar a cotação.")
            }
        }
    }

    private fun save(draft: CurrencySettingsState, todayEpochDay: Long) {
        val (quote, eurRate) = try {
            draft.parseQuote(todayEpochDay) to draft.eurRateInput.trim().takeIf { it.isNotEmpty() }?.let { input ->
                requireNotNull(parseScaledRate(input)) {
                    "Informe uma taxa EUR por USD positiva com até quatro casas decimais."
                }
            }
        } catch (error: IllegalArgumentException) {
            mutableState.value = draft.copy(error = error.message)
            return
        }

        mutableState.value = draft.copy(isSaving = true)
        viewModelScope.launch {
            try {
                repository.saveExchange(draft.currency, quote, eurRate)
                effectChannel.send(CurrencySettingsEffect.Saved)
            } catch (error: CancellationException) {
                throw error
            } catch (_: Exception) {
                mutableState.value = draft.copy(error = "Não foi possível salvar a moeda e a cotação.")
            }
        }
    }
}

private val ratePattern = Regex("([0-9]+)(?:[,.]([0-9]{1,4}))?")

private fun CurrencySettingsState.parseQuote(todayEpochDay: Long): ManualPtaxQuote? {
    val input = rateInput.trim()
    if (input.isEmpty() && referenceEpochDay == null) return null
    val scaledRate = requireNotNull(parseScaledRate(input)) {
        "Informe uma cotação positiva com até quatro casas decimais."
    }
    val day = requireNotNull(referenceEpochDay) { "Selecione a data de referência da cotação." }
    require(day <= todayEpochDay) { "A data de referência não pode estar no futuro." }
    return ManualPtaxQuote(scaledRate, day)
}


private fun parseScaledRate(input: String): Long? {
    val parts = ratePattern.matchEntire(input)?.groupValues ?: return null
    return (parts[1].trimStart('0') + parts[2].padEnd(4, '0')).toLongOrNull()?.takeIf { it > 0 }
}
