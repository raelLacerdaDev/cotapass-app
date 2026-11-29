package com.cotapass.feature.receipts.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.cotapass.feature.receipts.domain.ReceiptFiltersRepository
import com.cotapass.feature.receipts.domain.SavedReceiptFilter
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch
import kotlin.uuid.Uuid

data class NewReceiptFilterState(
    val name: String = "",
    val keyword: String = "",
    val minimumUsd: String = "",
    val isSaving: Boolean = false,
    val error: String? = null,
)

sealed interface NewReceiptFilterEvent {
    data class NameChanged(val value: String) : NewReceiptFilterEvent
    data class KeywordChanged(val value: String) : NewReceiptFilterEvent
    data class MinimumChanged(val value: String) : NewReceiptFilterEvent
    data object Save : NewReceiptFilterEvent
}

sealed interface NewReceiptFilterEffect {
    data class Saved(val id: String) : NewReceiptFilterEffect
}

class NewReceiptFilterViewModel internal constructor(private val repository: ReceiptFiltersRepository) : ViewModel() {
    private val mutableState = MutableStateFlow(NewReceiptFilterState())
    val state = mutableState.asStateFlow()
    private val channel = Channel<NewReceiptFilterEffect>(Channel.BUFFERED)
    val effects = channel.receiveAsFlow()

    fun onEvent(event: NewReceiptFilterEvent) {
        val current = mutableState.value
        if (current.isSaving) return
        val draft = current.copy(error = null)
        mutableState.value = when (event) {
            is NewReceiptFilterEvent.NameChanged -> draft.copy(name = event.value)
            is NewReceiptFilterEvent.KeywordChanged -> draft.copy(keyword = event.value)
            is NewReceiptFilterEvent.MinimumChanged -> draft.copy(minimumUsd = event.value)
            NewReceiptFilterEvent.Save -> {
                save(draft)
                return
            }
        }
    }

    private fun save(draft: NewReceiptFilterState) {
        val name = draft.name.trim()
        val keyword = draft.keyword.trim()
        val minimum = parseMinorUnits(draft.minimumUsd, 2)
        val error = when {
            name.isBlank() -> "Dê um nome ao filtro."
            draft.minimumUsd.isNotBlank() && minimum == null -> "Informe um valor mínimo em USD maior que zero, com até duas casas decimais."
            keyword.isBlank() && minimum == null -> "Informe uma palavra-chave ou um valor mínimo em USD."
            else -> null
        }
        if (error != null) {
            mutableState.value = draft.copy(error = error)
            return
        }

        mutableState.value = draft.copy(isSaving = true)
        viewModelScope.launch {
            try {
                val filter = SavedReceiptFilter(Uuid.random().toString(), name, keyword, minimum)
                repository.add(filter)
                channel.send(NewReceiptFilterEffect.Saved(filter.id))
            } catch (exception: CancellationException) {
                throw exception
            } catch (_: Exception) {
                mutableState.value = draft.copy(error = "Não foi possível salvar o filtro. Tente novamente.")
            }
        }
    }
}
