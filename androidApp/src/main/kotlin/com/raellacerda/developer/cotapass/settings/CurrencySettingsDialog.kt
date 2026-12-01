package com.raellacerda.developer.cotapass.settings

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import com.raellacerda.developer.cotapass.trips.SheetDate
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.cotapass.feature.settings.domain.DisplayCurrency
import com.cotapass.feature.settings.ui.CurrencySettingsEffect
import com.cotapass.feature.settings.ui.CurrencySettingsEvent
import com.cotapass.feature.settings.ui.CurrencySettingsViewModel
import com.raellacerda.developer.cotapass.trips.SheetField
import com.raellacerda.developer.cotapass.trips.SheetChoices
import com.raellacerda.developer.cotapass.trips.NightSkySheet
import com.raellacerda.developer.cotapass.trips.PickTripDate
import com.raellacerda.developer.cotapass.trips.TripNotice
import com.raellacerda.developer.cotapass.trips.formatTripDate
import com.raellacerda.developer.cotapass.trips.todayEpochDay

@Composable
internal fun CurrencySettingsDialog(model: CurrencySettingsViewModel, onClose: () -> Unit) {
    val state by model.state.collectAsStateWithLifecycle()
    var pickingDate by rememberSaveable { mutableStateOf(false) }
    val close by rememberUpdatedState(onClose)

    LaunchedEffect(model) {
        model.effects.collect {
            when (it) {
                CurrencySettingsEffect.Saved -> close()
            }
        }
    }

    NightSkySheet("Moeda e PTAX", "Cancelar", onClose, state.isSaving) {
        when {
            state.isLoading -> CircularProgressIndicator()
            state.loadError != null -> {
                TripNotice(requireNotNull(state.loadError), isError = true)
                TextButton(onClick = { model.onEvent(CurrencySettingsEvent.Retry) }) { Text("Tentar novamente") }
            }
            else -> {
                SheetChoices("Moeda de exibição", DisplayCurrency.entries, state.currency, !state.isSaving,
                    { when (it) {
                        DisplayCurrency.BRL -> "R$ · Real"
                        DisplayCurrency.USD -> "US$ · Dólar"
                        DisplayCurrency.EUR -> "€ · Euro"
                    } }) { model.onEvent(CurrencySettingsEvent.CurrencyChanged(it)) }
                SheetField("Cotação manual · reais por US$ 1", state.rateInput, "Ex.: 5,65",
                    !state.isSaving, KeyboardOptions(keyboardType = KeyboardType.Decimal)) {
                    model.onEvent(CurrencySettingsEvent.RateChanged(it))
                }
                Text("A PTAX oficial tem prioridade quando disponível.", style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                SheetDate(state.referenceEpochDay?.let { "Referência · ${formatTripDate(it)}" } ?: "Selecionar data de referência",
                    !state.isSaving) { pickingDate = true }
                if (state.rateInput.isNotEmpty() || state.referenceEpochDay != null) {
                    TextButton(
                        onClick = { model.onEvent(CurrencySettingsEvent.ClearQuote) },
                        enabled = !state.isSaving,
                    ) { Text("Remover cotação") }
                }

                SheetField("Taxa manual · euros por US$ 1 (opcional)", state.eurRateInput, "Ex.: 0,92",
                    !state.isSaving, KeyboardOptions(keyboardType = KeyboardType.Decimal)) {
                    model.onEvent(CurrencySettingsEvent.EurRateChanged(it))
                }
                state.error?.let { TripNotice(it, isError = true) }
            }
        }
        Button(
            modifier = Modifier.fillMaxWidth(),
            onClick = { model.onEvent(CurrencySettingsEvent.Save(todayEpochDay())) },
            enabled = !state.isSaving && !state.isLoading && state.loadError == null,
        ) { Text(if (state.isSaving) "Salvando…" else "Salvar ajustes") }
    }

    if (pickingDate) {
        PickTripDate(
            initialDay = state.referenceEpochDay ?: todayEpochDay(),
            onDismiss = { pickingDate = false },
            onChoose = { day ->
                model.onEvent(CurrencySettingsEvent.DateChanged(day))
                pickingDate = false
            },
        )
    }
}
